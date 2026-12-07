package com.relaxify.app;

import android.Manifest;
import android.app.DownloadManager;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Build;
import android.os.Environment;

import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;

import com.getcapacitor.JSObject;
import com.getcapacitor.Plugin;
import com.getcapacitor.PluginCall;
import com.getcapacitor.PluginMethod;
import com.getcapacitor.annotation.CapacitorPlugin;

import org.schabi.newpipe.extractor.NewPipe;
import org.schabi.newpipe.extractor.ServiceList;
import org.schabi.newpipe.extractor.downloader.Downloader;
import org.schabi.newpipe.extractor.downloader.Request;
import org.schabi.newpipe.extractor.downloader.Response;
import org.schabi.newpipe.extractor.exceptions.ReCaptchaException;
import org.schabi.newpipe.extractor.stream.AudioStream;
import org.schabi.newpipe.extractor.stream.StreamInfo;

import java.io.IOException;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import okhttp3.MediaType;
import okhttp3.OkHttpClient;
import okhttp3.RequestBody;
import okhttp3.ResponseBody;

@CapacitorPlugin(name = "RelaxifyAudio")
public class RelaxifyAudioPlugin extends Plugin {
    private static final ExecutorService executor = Executors.newCachedThreadPool();
    private static final ConcurrentHashMap<String, CachedStream> streamCache = new ConcurrentHashMap<>();
    private static final ConcurrentHashMap<String, CompletableFuture<CachedStream>> inFlightStreams = new ConcurrentHashMap<>();
    private static final long STREAM_CACHE_TTL_MS = 20 * 60 * 1000L;
    private static volatile boolean initialized = false;
    private static volatile java.lang.ref.WeakReference<RelaxifyAudioPlugin> activePlugin = null;

    private static class CachedStream {
        final String url;
        final String mimeType;
        final long duration;
        final long expiresAt;
        CachedStream(String url, String mimeType, long duration, long expiresAt) {
            this.url = url;
            this.mimeType = mimeType;
            this.duration = duration;
            this.expiresAt = expiresAt;
        }
    }

    @Override
    public void load() {
        super.load();
        activePlugin = new java.lang.ref.WeakReference<>(this);
    }

    public static void emitMediaAction(String action, long seekMs) {
        RelaxifyAudioPlugin plugin = activePlugin != null ? activePlugin.get() : null;
        if (plugin != null) {
            JSObject data = new JSObject();
            data.put("action", action);
            if (seekMs >= 0) data.put("seekMs", seekMs);
            plugin.notifyListeners("mediaAction", data);
        }
    }

    private void ensureNotificationPermission() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && getActivity() != null) {
            if (ContextCompat.checkSelfPermission(getContext(), Manifest.permission.POST_NOTIFICATIONS)
                    != PackageManager.PERMISSION_GRANTED) {
                ActivityCompat.requestPermissions(
                    getActivity(),
                    new String[]{Manifest.permission.POST_NOTIFICATIONS},
                    1002
                );
            }
        }
    }

    @PluginMethod
    public void updateMediaState(PluginCall call) {
        ensureNotificationPermission();
        Context ctx = getContext();
        Intent intent = new Intent(ctx, RelaxifyMediaService.class);
        intent.setAction(RelaxifyMediaService.ACTION_UPDATE);
        intent.putExtra("title", call.getString("title", "Relaxify"));
        intent.putExtra("artist", call.getString("artist", ""));
        intent.putExtra("thumbnail", call.getString("thumbnail", ""));
        intent.putExtra("isPlaying", Boolean.TRUE.equals(call.getBoolean("isPlaying", false)));
        intent.putExtra("positionMs", call.getDouble("positionMs", 0.0).longValue());
        intent.putExtra("durationMs", call.getDouble("durationMs", 0.0).longValue());
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            ctx.startForegroundService(intent);
        } else {
            ctx.startService(intent);
        }
        call.resolve();
    }

    @PluginMethod
    public void stopMediaService(PluginCall call) {
        Context ctx = getContext();
        Intent intent = new Intent(ctx, RelaxifyMediaService.class);
        intent.setAction(RelaxifyMediaService.ACTION_STOP);
        ctx.startService(intent);
        call.resolve();
    }

    private static synchronized void ensureInit() {
        if (initialized) return;
        NewPipe.init(new OkHttpDownloader());
        initialized = true;
    }

    private AudioStream pickBestAudio(List<AudioStream> streams) {
        if (streams == null || streams.isEmpty()) return null;
        return streams.stream()
            .filter(s -> s.getContent() != null && !s.getContent().isEmpty())
            .max(Comparator
                .comparingInt((AudioStream s) -> (s.getFormat() != null && "m4a".equalsIgnoreCase(s.getFormat().getSuffix())) ? 1 : 0)
                .thenComparingInt(AudioStream::getAverageBitrate))
            .orElse(streams.get(0));
    }

    private CachedStream resolveCachedStream(String videoId) throws Exception {
        CachedStream cached = streamCache.get(videoId);
        if (cached != null && cached.expiresAt > System.currentTimeMillis()) {
            return cached;
        }
        CompletableFuture<CachedStream> future = inFlightStreams.computeIfAbsent(videoId, id ->
            CompletableFuture.supplyAsync(() -> {
                Exception lastErr = null;
                for (int attempt = 0; attempt < 2; attempt++) {
                    try {
                        ensureInit();
                        String ytUrl = "https://www.youtube.com/watch?v=" + id;
                        StreamInfo info = StreamInfo.getInfo(ServiceList.YouTube, ytUrl);
                        AudioStream best = pickBestAudio(info.getAudioStreams());
                        if (best == null || best.getContent() == null) {
                            throw new RuntimeException("No audio stream found");
                        }
                        String mime = best.getFormat() != null ? best.getFormat().getMimeType() : "audio/mp4";
                        CachedStream cs = new CachedStream(
                            best.getContent(),
                            mime,
                            info.getDuration(),
                            System.currentTimeMillis() + STREAM_CACHE_TTL_MS
                        );
                        if (streamCache.size() > 60) streamCache.clear();
                        streamCache.put(id, cs);
                        return cs;
                    } catch (Exception e) {
                        lastErr = e;
                    }
                }
                throw new RuntimeException(lastErr != null ? lastErr.getMessage() : "Extraction failed", lastErr);
            }, executor)
        );
        try {
            return future.get();
        } finally {
            inFlightStreams.remove(videoId, future);
        }
    }

    @PluginMethod
    public void prewarmStream(PluginCall call) {
        String videoId = call.getString("videoId");
        if (videoId == null || videoId.trim().isEmpty()) {
            call.resolve();
            return;
        }
        String id = videoId.trim();
        executor.execute(() -> {
            try {
                resolveCachedStream(id);
            } catch (Exception ignored) {}
        });
        call.resolve();
    }

    @PluginMethod
    public void getStreamUrl(PluginCall call) {
        String videoId = call.getString("videoId");
        if (videoId == null || videoId.trim().isEmpty()) {
            call.reject("videoId is required");
            return;
        }
        String id = videoId.trim();
        executor.execute(() -> {
            try {
                CachedStream cs = resolveCachedStream(id);
                JSObject ret = new JSObject();
                ret.put("url", cs.url);
                ret.put("mimeType", cs.mimeType);
                ret.put("duration", cs.duration);
                call.resolve(ret);
            } catch (Exception e) {
                call.reject("Extraction failed: " + e.getMessage(), e);
            }
        });
    }

    @PluginMethod
    public void downloadAudio(PluginCall call) {
        String videoId = call.getString("videoId");
        String title = call.getString("title", "relaxify-track");
        if (videoId == null || videoId.trim().isEmpty()) {
            call.reject("videoId is required");
            return;
        }
        executor.execute(() -> {
            try {
                ensureInit();
                String ytUrl = "https://www.youtube.com/watch?v=" + videoId.trim();
                StreamInfo info = StreamInfo.getInfo(ServiceList.YouTube, ytUrl);
                AudioStream best = pickBestAudio(info.getAudioStreams());
                if (best == null || best.getContent() == null) {
                    call.reject("No audio stream found");
                    return;
                }

                String ext = best.getFormat() != null ? best.getFormat().getSuffix() : "m4a";
                String safeTitle = title.replaceAll("[\\\\/:*?\"<>|]", "").trim();
                if (safeTitle.isEmpty()) safeTitle = "relaxify-track";
                if (safeTitle.length() > 80) safeTitle = safeTitle.substring(0, 80);

                DownloadManager.Request req = new DownloadManager.Request(Uri.parse(best.getContent()));
                req.setTitle(safeTitle);
                req.setDescription("Downloading audio via Relaxify");
                req.setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED);
                req.setDestinationInExternalPublicDir(Environment.DIRECTORY_DOWNLOADS, safeTitle + "." + ext);

                DownloadManager dm = (DownloadManager) getContext().getSystemService(Context.DOWNLOAD_SERVICE);
                if (dm == null) {
                    call.reject("DownloadManager unavailable");
                    return;
                }
                long id = dm.enqueue(req);
                JSObject ret = new JSObject();
                ret.put("downloadId", id);
                ret.put("filename", safeTitle + "." + ext);
                call.resolve(ret);
            } catch (Exception e) {
                call.reject("Download failed: " + e.getMessage(), e);
            }
        });
    }

    private static class OkHttpDownloader extends Downloader {
        private static final String USER_AGENT = "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Safari/537.36";
        private final OkHttpClient client = new OkHttpClient.Builder().build();

        @Override
        public Response execute(Request request) throws IOException, ReCaptchaException {
            okhttp3.Request.Builder builder = new okhttp3.Request.Builder()
                .url(request.url())
                .header("User-Agent", USER_AGENT);

            for (Map.Entry<String, List<String>> entry : request.headers().entrySet()) {
                for (String val : entry.getValue()) {
                    builder.addHeader(entry.getKey(), val);
                }
            }

            if (request.dataToSend() != null) {
                builder.method(request.httpMethod(), RequestBody.create(request.dataToSend(), MediaType.parse("application/json")));
            } else if ("POST".equalsIgnoreCase(request.httpMethod())) {
                builder.post(RequestBody.create(new byte[0], null));
            } else {
                builder.method(request.httpMethod(), null);
            }

            try (okhttp3.Response res = client.newCall(builder.build()).execute()) {
                if (res.code() == 429) {
                    throw new ReCaptchaException("reCaptcha Challenge requested", request.url());
                }
                ResponseBody body = res.body();
                String bodyStr = body != null ? body.string() : "";
                return new Response(
                    res.code(),
                    res.message(),
                    res.headers().toMultimap(),
                    bodyStr,
                    res.request().url().toString()
                );
            }
        }
    }
}
