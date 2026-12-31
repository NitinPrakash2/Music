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
import org.schabi.newpipe.extractor.stream.DeliveryMethod;
import org.schabi.newpipe.extractor.stream.Stream;
import org.schabi.newpipe.extractor.stream.StreamInfo;
import org.schabi.newpipe.extractor.stream.VideoStream;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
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

    @PluginMethod
    public void updateGlassUi(PluginCall call) {
        NativeGlassOverlay overlay = MainActivity.getGlassOverlay();
        if (overlay != null) {
            boolean visible = Boolean.TRUE.equals(call.getBoolean("visible", false));
            String route = call.getString("route", "/");
            boolean navCollapsed = Boolean.TRUE.equals(call.getBoolean("navCollapsed", false));
            boolean hasTrack = Boolean.TRUE.equals(call.getBoolean("hasTrack", false));
            String title = call.getString("title", "");
            String channel = call.getString("channel", "");
            String thumbnail = call.getString("thumbnail", "");
            boolean isPlaying = Boolean.TRUE.equals(call.getBoolean("isPlaying", false));
            Double prog = call.getDouble("progress", 0.0);
            float progress = prog != null ? prog.floatValue() : 0f;
            boolean accountOpen = Boolean.TRUE.equals(call.getBoolean("accountOpen", false));
            Double accL = call.getDouble("accLeft", 0.0);
            Double accT = call.getDouble("accTop", 0.0);
            Double accR = call.getDouble("accRight", 0.0);
            Double accB = call.getDouble("accBottom", 0.0);
            String userName = call.getString("userName", "");
            String userEmail = call.getString("userEmail", "");
            overlay.updateState(
                visible, route, navCollapsed, hasTrack, title, channel, thumbnail, isPlaying, progress,
                accountOpen,
                accL != null ? accL.floatValue() : 0f,
                accT != null ? accT.floatValue() : 0f,
                accR != null ? accR.floatValue() : 0f,
                accB != null ? accB.floatValue() : 0f,
                userName, userEmail
            );
            overlay.scheduleBackdropCapture();
        }
        call.resolve();
    }

    @PluginMethod
    public void refreshGlassBackdrop(PluginCall call) {
        NativeGlassOverlay overlay = MainActivity.getGlassOverlay();
        if (overlay != null) {
            overlay.scheduleBackdropCapture();
        }
        call.resolve();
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

    private static boolean isStreamReachable(String url) {
        if (url == null || url.isEmpty()) return false;
        okhttp3.Request req = new okhttp3.Request.Builder()
            .url(url)
            .header("Range", "bytes=0-0")
            .build();
        try (okhttp3.Response resp = innertubeClient.newCall(req).execute()) {
            return resp.isSuccessful() || resp.code() == 206;
        } catch (Exception e) {
            return false;
        }
    }

    private static List<Stream> getCandidateStreams(StreamInfo info, boolean preferFallback) {
        List<Stream> candidates = new java.util.ArrayList<>();
        List<AudioStream> audioStreams = info.getAudioStreams();
        List<VideoStream> videoStreams = info.getVideoStreams();

        List<AudioStream> progressiveAudio = (audioStreams == null) ? List.of() : audioStreams.stream()
            .filter(s -> s.getContent() != null && !s.getContent().isEmpty()
                && s.isUrl()
                && s.getDeliveryMethod() == DeliveryMethod.PROGRESSIVE_HTTP)
            .toList();

        List<VideoStream> progressiveMuxed = (videoStreams == null) ? List.of() : videoStreams.stream()
            .filter(s -> !s.isVideoOnly()
                && s.getContent() != null && !s.getContent().isEmpty()
                && s.isUrl()
                && s.getDeliveryMethod() == DeliveryMethod.PROGRESSIVE_HTTP)
            .sorted(Comparator.comparingInt(VideoStream::getBitrate))
            .toList();

        if (preferFallback) {
            candidates.addAll(progressiveMuxed);
        }
        progressiveAudio.stream()
            .sorted(Comparator
                .comparingInt((AudioStream s) -> (s.getFormat() != null && "m4a".equalsIgnoreCase(s.getFormat().getSuffix())) ? 1 : 0)
                .thenComparingInt(AudioStream::getAverageBitrate)
                .reversed())
            .forEach(candidates::add);
        if (!preferFallback) {
            candidates.addAll(progressiveMuxed);
        }
        return candidates;
    }

    private static Stream pickBestPlayableStream(StreamInfo info, boolean preferFallback) {
        List<Stream> candidates = getCandidateStreams(info, preferFallback);
        for (Stream s : candidates) {
            if (isStreamReachable(s.getContent())) {
                return s;
            }
        }
        if (!candidates.isEmpty()) return candidates.get(0);
        List<AudioStream> audioStreams = info.getAudioStreams();
        if (audioStreams != null && !audioStreams.isEmpty()) {
            return audioStreams.stream()
                .filter(s -> s.getContent() != null && !s.getContent().isEmpty())
                .findFirst()
                .orElse(null);
        }
        return null;
    }

    private static final OkHttpClient innertubeClient = new OkHttpClient.Builder()
        .connectTimeout(8, java.util.concurrent.TimeUnit.SECONDS)
        .readTimeout(10, java.util.concurrent.TimeUnit.SECONDS)
        .build();

    private static CachedStream resolveViaInnerTubeIos(String videoId, boolean preferFallback) {
        try {
            JSONObject client = new JSONObject()
                .put("clientName", "IOS")
                .put("clientVersion", "20.10.4")
                .put("deviceMake", "Apple")
                .put("deviceModel", "iPhone16,2")
                .put("osName", "iPhone")
                .put("osVersion", "18.3.2.22D82")
                .put("hl", "en")
                .put("gl", "IN");
            JSONObject bodyJson = new JSONObject()
                .put("context", new JSONObject().put("client", client))
                .put("videoId", videoId)
                .put("contentCheckOk", true)
                .put("racyCheckOk", true);

            okhttp3.Request req = new okhttp3.Request.Builder()
                .url("https://www.youtube.com/youtubei/v1/player")
                .post(RequestBody.create(bodyJson.toString(), MediaType.parse("application/json")))
                .header("Content-Type", "application/json")
                .header("User-Agent", "com.google.ios.youtube/20.10.4 (iPhone16,2; U; CPU iOS 18_3_2 like Mac OS X;)")
                .build();

            try (okhttp3.Response resp = innertubeClient.newCall(req).execute()) {
                if (!resp.isSuccessful() || resp.body() == null) return null;
                JSONObject data = new JSONObject(resp.body().string());
                JSONObject playability = data.optJSONObject("playabilityStatus");
                if (playability == null || !"OK".equalsIgnoreCase(playability.optString("status"))) {
                    return null;
                }
                JSONObject streamingData = data.optJSONObject("streamingData");
                if (streamingData == null) return null;
                JSONArray adaptive = streamingData.optJSONArray("adaptiveFormats");
                if (adaptive == null || adaptive.length() == 0) return null;

                String bestMp4Url = null;
                int bestMp4Bitrate = -1;
                String bestOtherUrl = null;
                String bestOtherMime = "audio/webm";
                int bestOtherBitrate = -1;

                for (int i = 0; i < adaptive.length(); i++) {
                    JSONObject f = adaptive.optJSONObject(i);
                    if (f == null) continue;
                    String mime = f.optString("mimeType", "");
                    String url = f.optString("url", "");
                    if (!mime.startsWith("audio/") || url.isEmpty()) continue;
                    int bitrate = f.optInt("bitrate", 0);
                    String cleanMime = mime.contains(";") ? mime.substring(0, mime.indexOf(';')).trim() : mime;
                    if (cleanMime.contains("audio/mp4")) {
                        if (bitrate > bestMp4Bitrate) {
                            bestMp4Bitrate = bitrate;
                            bestMp4Url = url;
                        }
                    } else if (bitrate > bestOtherBitrate) {
                        bestOtherBitrate = bitrate;
                        bestOtherUrl = url;
                        bestOtherMime = cleanMime;
                    }
                }

                long duration = 0;
                JSONObject videoDetails = data.optJSONObject("videoDetails");
                if (videoDetails != null) {
                    duration = Long.parseLong(videoDetails.optString("lengthSeconds", "0"));
                }

                String chosenUrl = null;
                String chosenMime = "audio/mp4";
                if (preferFallback && bestOtherUrl != null) {
                    chosenUrl = bestOtherUrl;
                    chosenMime = bestOtherMime;
                } else if (bestMp4Url != null) {
                    chosenUrl = bestMp4Url;
                    chosenMime = "audio/mp4";
                } else if (bestOtherUrl != null) {
                    chosenUrl = bestOtherUrl;
                    chosenMime = bestOtherMime;
                }

                if (chosenUrl == null) return null;
                return new CachedStream(
                    chosenUrl,
                    chosenMime,
                    duration,
                    System.currentTimeMillis() + STREAM_CACHE_TTL_MS
                );
            }
        } catch (Exception ignored) {
            return null;
        }
    }

    private static volatile int localProxyPort = -1;
    private static volatile ServerSocket localProxySocket = null;

    private static synchronized int ensureLocalProxy() throws IOException {
        if (localProxyPort > 0 && localProxySocket != null && !localProxySocket.isClosed()) {
            return localProxyPort;
        }
        ServerSocket ss = new ServerSocket(0, 16, InetAddress.getByName("127.0.0.1"));
        localProxySocket = ss;
        localProxyPort = ss.getLocalPort();
        Thread acceptThread = new Thread(() -> {
            while (!ss.isClosed()) {
                try {
                    Socket client = ss.accept();
                    executor.execute(() -> handleProxyClient(client));
                } catch (IOException ignored) {
                    if (ss.isClosed()) break;
                }
            }
        }, "RelaxifyLocalProxy");
        acceptThread.setDaemon(true);
        acceptThread.start();
        return localProxyPort;
    }

    private static void handleProxyClient(Socket client) {
        try (Socket sock = client) {
            sock.setSoTimeout(15000);
            BufferedReader reader = new BufferedReader(new InputStreamReader(sock.getInputStream(), StandardCharsets.US_ASCII));
            String requestLine = reader.readLine();
            if (requestLine == null || requestLine.isEmpty()) return;

            String rangeHeader = null;
            String line;
            while ((line = reader.readLine()) != null && !line.isEmpty()) {
                if (line.regionMatches(true, 0, "Range:", 0, 6)) {
                    rangeHeader = line.substring(6).trim();
                }
            }

            String[] parts = requestLine.split(" ");
            if (parts.length < 2) return;
            String method = parts[0].toUpperCase();
            String path = parts[1];
            String videoId = null;
            int qIdx = path.indexOf('?');
            if (qIdx >= 0) {
                for (String param : path.substring(qIdx + 1).split("&")) {
                    int eq = param.indexOf('=');
                    if (eq > 0 && "v".equals(param.substring(0, eq))) {
                        videoId = URLDecoder.decode(param.substring(eq + 1), "UTF-8");
                    }
                }
            }

            OutputStream out = sock.getOutputStream();
            if ("OPTIONS".equals(method)) {
                out.write("HTTP/1.1 204 No Content\r\nAccess-Control-Allow-Origin: *\r\nAccess-Control-Allow-Headers: Range\r\nConnection: close\r\n\r\n".getBytes(StandardCharsets.US_ASCII));
                out.flush();
                return;
            }
            if (videoId == null || videoId.isEmpty()) {
                out.write("HTTP/1.1 400 Bad Request\r\nContent-Length: 0\r\nConnection: close\r\n\r\n".getBytes(StandardCharsets.US_ASCII));
                out.flush();
                return;
            }

            long reqStart = 0;
            long reqEnd = -1;
            boolean hasRange = (rangeHeader != null && rangeHeader.toLowerCase().startsWith("bytes="));
            if (hasRange) {
                String spec = rangeHeader.substring(6).split(",")[0].trim();
                int dash = spec.indexOf('-');
                if (dash >= 0) {
                    String s1 = spec.substring(0, dash).trim();
                    String s2 = spec.substring(dash + 1).trim();
                    if (!s1.isEmpty()) reqStart = Long.parseLong(s1);
                    if (!s2.isEmpty()) reqEnd = Long.parseLong(s2);
                }
            }

            final long CHUNK_SIZE = 1048576L; // 1MB chunks (max reliable IOS Range size)
            long firstChunkEnd = (reqEnd >= reqStart) ? Math.min(reqEnd, reqStart + CHUNK_SIZE - 1) : (reqStart + CHUNK_SIZE - 1);

            CachedStream cs = null;
            long totalSize = -1;
            String contentType = "audio/mp4";
            okhttp3.Response firstResp = null;

            for (int retry = 0; retry < 2; retry++) {
                try {
                    cs = resolveCachedStream(videoId, retry > 0);
                } catch (Exception e) {
                    out.write("HTTP/1.1 502 Bad Gateway\r\nContent-Length: 0\r\nConnection: close\r\n\r\n".getBytes(StandardCharsets.US_ASCII));
                    out.flush();
                    return;
                }

                okhttp3.Request firstReq = new okhttp3.Request.Builder()
                    .url(cs.url)
                    .header("User-Agent", "com.google.ios.youtube/20.10.4 (iPhone16,2; U; CPU iOS 18_3_2 like Mac OS X;)")
                    .header("Range", "bytes=" + reqStart + "-" + firstChunkEnd)
                    .build();

                okhttp3.Response resp = innertubeClient.newCall(firstReq).execute();
                if ((resp.code() == 403 || resp.code() == 410) && retry == 0) {
                    resp.close();
                    streamCache.remove(videoId);
                    continue;
                }
                if (!resp.isSuccessful() || resp.body() == null) {
                    int code = resp.code();
                    resp.close();
                    out.write(("HTTP/1.1 " + code + " Error\r\nContent-Length: 0\r\nConnection: close\r\n\r\n").getBytes(StandardCharsets.US_ASCII));
                    out.flush();
                    return;
                }
                contentType = resp.header("Content-Type", cs.mimeType != null ? cs.mimeType : "audio/mp4");
                String cr = resp.header("Content-Range");
                if (cr != null && cr.contains("/")) {
                    String totalStr = cr.substring(cr.indexOf('/') + 1).trim();
                    if (!"*".equals(totalStr)) totalSize = Long.parseLong(totalStr);
                }
                if (totalSize <= 0) {
                    String cl = resp.header("Content-Length");
                    if (cl != null) totalSize = reqStart + Long.parseLong(cl);
                }
                firstResp = resp;
                break;
            }

            if (firstResp == null || totalSize <= 0) {
                if (firstResp != null) firstResp.close();
                out.write("HTTP/1.1 502 Bad Gateway\r\nContent-Length: 0\r\nConnection: close\r\n\r\n".getBytes(StandardCharsets.US_ASCII));
                out.flush();
                return;
            }

            long targetEnd = (reqEnd >= reqStart && reqEnd < totalSize) ? reqEnd : (totalSize - 1);
            long responseLen = targetEnd - reqStart + 1;

            StringBuilder hdr = new StringBuilder();
            hdr.append("HTTP/1.1 ").append(hasRange ? "206 Partial Content" : "200 OK").append("\r\n");
            hdr.append("Content-Type: ").append(contentType).append("\r\n");
            hdr.append("Content-Length: ").append(responseLen).append("\r\n");
            if (hasRange) {
                hdr.append("Content-Range: bytes ").append(reqStart).append("-").append(targetEnd).append("/").append(totalSize).append("\r\n");
            }
            hdr.append("Accept-Ranges: bytes\r\n");
            hdr.append("Access-Control-Allow-Origin: *\r\n");
            hdr.append("Connection: close\r\n\r\n");
            out.write(hdr.toString().getBytes(StandardCharsets.US_ASCII));
            out.flush();

            if ("HEAD".equals(method)) {
                firstResp.close();
                return;
            }

            final String streamUrl = cs.url;
            // Prefetch next 1MB chunk in parallel while streaming current chunk
            long nextPrefetchStart = Math.min(targetEnd + 1, firstChunkEnd + 1);
            CompletableFuture<byte[]> nextChunkFuture = (nextPrefetchStart <= targetEnd)
                ? CompletableFuture.supplyAsync(() -> fetchChunk(streamUrl, nextPrefetchStart, Math.min(targetEnd, nextPrefetchStart + CHUNK_SIZE - 1)), executor)
                : null;

            long pos = reqStart;
            try (okhttp3.Response r0 = firstResp; InputStream in = r0.body().byteStream()) {
                byte[] buf = new byte[16384];
                int n;
                while (pos <= targetEnd && (n = in.read(buf)) != -1) {
                    int toWrite = (int) Math.min(n, targetEnd - pos + 1);
                    out.write(buf, 0, toWrite);
                    pos += toWrite;
                }
                out.flush();
            }

            while (pos <= targetEnd && nextChunkFuture != null) {
                byte[] chunkBytes = nextChunkFuture.get();
                if (chunkBytes == null || chunkBytes.length == 0) break;

                long upcomingStart = pos + chunkBytes.length;
                nextChunkFuture = (upcomingStart <= targetEnd)
                    ? CompletableFuture.supplyAsync(() -> fetchChunk(streamUrl, upcomingStart, Math.min(targetEnd, upcomingStart + CHUNK_SIZE - 1)), executor)
                    : null;

                int toWrite = (int) Math.min(chunkBytes.length, targetEnd - pos + 1);
                out.write(chunkBytes, 0, toWrite);
                out.flush();
                pos += toWrite;
            }
        } catch (Exception ignored) {}
    }

    private static byte[] fetchChunk(String url, long start, long end) {
        okhttp3.Request req = new okhttp3.Request.Builder()
            .url(url)
            .header("User-Agent", "com.google.ios.youtube/20.10.4 (iPhone16,2; U; CPU iOS 18_3_2 like Mac OS X;)")
            .header("Range", "bytes=" + start + "-" + end)
            .build();
        try (okhttp3.Response resp = innertubeClient.newCall(req).execute()) {
            if (!resp.isSuccessful() || resp.body() == null) return null;
            return resp.body().bytes();
        } catch (Exception e) {
            return null;
        }
    }

    private static CachedStream resolveCachedStream(String videoId, boolean forceRefresh) throws Exception {
        if (forceRefresh) {
            streamCache.remove(videoId);
        } else {
            CachedStream cached = streamCache.get(videoId);
            if (cached != null && cached.expiresAt > System.currentTimeMillis()) {
                return cached;
            }
        }
        CompletableFuture<CachedStream> future = inFlightStreams.computeIfAbsent(videoId, id ->
            CompletableFuture.supplyAsync(() -> {
                Exception lastErr = null;
                for (int attempt = 0; attempt < 2; attempt++) {
                    try {
                        ensureInit();
                        String ytUrl = "https://www.youtube.com/watch?v=" + id;
                        StreamInfo info = StreamInfo.getInfo(ServiceList.YouTube, ytUrl);
                        Stream best = pickBestPlayableStream(info, forceRefresh || attempt > 0);
                        if (best == null || best.getContent() == null) {
                            throw new RuntimeException("No playable audio stream found");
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
                        String msg = e.getMessage() != null ? e.getMessage() : "";
                        if (msg.contains("UNPLAYABLE") || msg.contains("not available")) {
                            break;
                        }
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
                resolveCachedStream(id, false);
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
        boolean forceRefresh = Boolean.TRUE.equals(call.getBoolean("forceRefresh", false));
        executor.execute(() -> {
            try {
                CachedStream cs = resolveCachedStream(id, forceRefresh);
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
                Stream best = pickBestPlayableStream(info, false);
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
