package com.relaxify.app;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.media.AudioAttributes;
import android.media.AudioFocusRequest;
import android.media.AudioManager;
import android.net.wifi.WifiManager;
import android.os.Build;
import android.os.IBinder;
import android.os.PowerManager;
import android.support.v4.media.MediaMetadataCompat;
import android.support.v4.media.session.MediaSessionCompat;
import android.support.v4.media.session.PlaybackStateCompat;
import android.view.KeyEvent;

import androidx.annotation.Nullable;
import androidx.core.app.NotificationCompat;
import androidx.media.app.NotificationCompat.MediaStyle;

import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class RelaxifyMediaService extends Service {
    public static final String CHANNEL_ID = "relaxify_playback";
    public static final int NOTIFICATION_ID = 1001;

    public static final String ACTION_UPDATE = "com.relaxify.app.ACTION_UPDATE";
    public static final String ACTION_PLAY_PAUSE = "com.relaxify.app.ACTION_PLAY_PAUSE";
    public static final String ACTION_NEXT = "com.relaxify.app.ACTION_NEXT";
    public static final String ACTION_PREV = "com.relaxify.app.ACTION_PREV";
    public static final String ACTION_STOP = "com.relaxify.app.ACTION_STOP";

    private MediaSessionCompat mediaSession;
    private AudioManager audioManager;
    private AudioFocusRequest focusRequest;
    private PowerManager.WakeLock wakeLock;
    private WifiManager.WifiLock wifiLock;
    private final ExecutorService imgExecutor = Executors.newSingleThreadExecutor();

    private String curTitle = "Relaxify";
    private String curArtist = "";
    private String curThumbUrl = "";
    private Bitmap curArt = null;
    private boolean curPlaying = false;
    private long curPositionMs = 0;
    private long curDurationMs = 0;
    private boolean foregroundStarted = false;

    @Override
    public void onCreate() {
        super.onCreate();
        createChannel();

        mediaSession = new MediaSessionCompat(this, "RelaxifyMediaSession");
        mediaSession.setFlags(
            MediaSessionCompat.FLAG_HANDLES_MEDIA_BUTTONS |
            MediaSessionCompat.FLAG_HANDLES_TRANSPORT_CONTROLS
        );
        mediaSession.setCallback(new MediaSessionCompat.Callback() {
            @Override
            public boolean onMediaButtonEvent(Intent mediaButtonEvent) {
                if (mediaButtonEvent != null && Intent.ACTION_MEDIA_BUTTON.equals(mediaButtonEvent.getAction())) {
                    KeyEvent ke = mediaButtonEvent.getParcelableExtra(Intent.EXTRA_KEY_EVENT);
                    if (ke != null && ke.getAction() == KeyEvent.ACTION_DOWN) {
                        int code = ke.getKeyCode();
                        if (code == KeyEvent.KEYCODE_MEDIA_NEXT) {
                            RelaxifyAudioPlugin.emitMediaAction("next", -1);
                            return true;
                        } else if (code == KeyEvent.KEYCODE_MEDIA_PREVIOUS) {
                            RelaxifyAudioPlugin.emitMediaAction("prev", -1);
                            return true;
                        } else if (code == KeyEvent.KEYCODE_MEDIA_PLAY) {
                            RelaxifyAudioPlugin.emitMediaAction("play", -1);
                            return true;
                        } else if (code == KeyEvent.KEYCODE_MEDIA_PAUSE) {
                            RelaxifyAudioPlugin.emitMediaAction("pause", -1);
                            return true;
                        } else if (code == KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE || code == KeyEvent.KEYCODE_HEADSETHOOK) {
                            if (ke.getRepeatCount() == 0) {
                                RelaxifyAudioPlugin.emitMediaAction(curPlaying ? "pause" : "play", -1);
                            }
                            return true;
                        }
                    }
                }
                return super.onMediaButtonEvent(mediaButtonEvent);
            }

            @Override
            public void onPlay() {
                RelaxifyAudioPlugin.emitMediaAction("play", -1);
            }

            @Override
            public void onPause() {
                RelaxifyAudioPlugin.emitMediaAction("pause", -1);
            }

            @Override
            public void onSkipToNext() {
                RelaxifyAudioPlugin.emitMediaAction("next", -1);
            }

            @Override
            public void onSkipToPrevious() {
                RelaxifyAudioPlugin.emitMediaAction("prev", -1);
            }

            @Override
            public void onSeekTo(long pos) {
                RelaxifyAudioPlugin.emitMediaAction("seek", pos);
            }
        });
        mediaSession.setActive(true);
        audioManager = (AudioManager) getSystemService(Context.AUDIO_SERVICE);

        PowerManager pm = (PowerManager) getSystemService(Context.POWER_SERVICE);
        if (pm != null) {
            wakeLock = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "Relaxify:MediaWakeLock");
            wakeLock.setReferenceCounted(false);
        }
        WifiManager wm = (WifiManager) getApplicationContext().getSystemService(Context.WIFI_SERVICE);
        if (wm != null) {
            wifiLock = wm.createWifiLock(WifiManager.WIFI_MODE_FULL_HIGH_PERF, "Relaxify:WifiLock");
            wifiLock.setReferenceCounted(false);
        }
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        if (intent == null) return START_STICKY;
        String action = intent.getAction();
        if (ACTION_PLAY_PAUSE.equals(action)) {
            RelaxifyAudioPlugin.emitMediaAction(curPlaying ? "pause" : "play", -1);
            return START_STICKY;
        } else if (ACTION_NEXT.equals(action)) {
            RelaxifyAudioPlugin.emitMediaAction("next", -1);
            return START_STICKY;
        } else if (ACTION_PREV.equals(action)) {
            RelaxifyAudioPlugin.emitMediaAction("prev", -1);
            return START_STICKY;
        } else if (ACTION_STOP.equals(action)) {
            releaseLocks();
            stopForeground(STOP_FOREGROUND_REMOVE);
            foregroundStarted = false;
            stopSelf();
            return START_NOT_STICKY;
        }

        curTitle = intent.getStringExtra("title");
        if (curTitle == null) curTitle = "Relaxify";
        curArtist = intent.getStringExtra("artist");
        if (curArtist == null) curArtist = "";
        curPlaying = intent.getBooleanExtra("isPlaying", false);
        curPositionMs = intent.getLongExtra("positionMs", 0);
        curDurationMs = intent.getLongExtra("durationMs", 0);
        String thumb = intent.getStringExtra("thumbnail");
        if (thumb == null) thumb = "";

        if (curPlaying) acquireLocks();
        else releaseLocks();

        updateSessionAndNotification();

        if (!thumb.isEmpty() && !thumb.equals(curThumbUrl)) {
            curThumbUrl = thumb;
            loadArtAsync(thumb);
        }

        return START_STICKY;
    }

    private void acquireLocks() {
        try {
            if (wakeLock != null && !wakeLock.isHeld()) wakeLock.acquire();
            if (wifiLock != null && !wifiLock.isHeld()) wifiLock.acquire();
            if (audioManager != null) {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    if (focusRequest == null) {
                        focusRequest = new AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN)
                            .setAudioAttributes(new AudioAttributes.Builder()
                                .setUsage(AudioAttributes.USAGE_MEDIA)
                                .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                                .build())
                            .setAcceptsDelayedFocusGain(true)
                            .setOnAudioFocusChangeListener(focusChange -> {
                                if (focusChange == AudioManager.AUDIOFOCUS_LOSS || focusChange == AudioManager.AUDIOFOCUS_LOSS_TRANSIENT) {
                                    RelaxifyAudioPlugin.emitMediaAction("pause", -1);
                                }
                            })
                            .build();
                    }
                    audioManager.requestAudioFocus(focusRequest);
                } else {
                    audioManager.requestAudioFocus(null, AudioManager.STREAM_MUSIC, AudioManager.AUDIOFOCUS_GAIN);
                }
            }
        } catch (Exception ignored) {}
    }

    private void releaseLocks() {
        try {
            if (wakeLock != null && wakeLock.isHeld()) wakeLock.release();
            if (wifiLock != null && wifiLock.isHeld()) wifiLock.release();
        } catch (Exception ignored) {}
    }

    private void loadArtAsync(final String urlStr) {
        imgExecutor.execute(() -> {
            try {
                HttpURLConnection conn = (HttpURLConnection) new URL(urlStr).openConnection();
                conn.setConnectTimeout(5000);
                conn.setReadTimeout(5000);
                conn.connect();
                try (InputStream is = conn.getInputStream()) {
                    Bitmap bmp = BitmapFactory.decodeStream(is);
                    if (bmp != null && urlStr.equals(curThumbUrl)) {
                        curArt = bmp;
                        updateSessionAndNotification();
                    }
                }
            } catch (Exception ignored) {}
        });
    }

    private void updateSessionAndNotification() {
        MediaMetadataCompat.Builder meta = new MediaMetadataCompat.Builder()
            .putString(MediaMetadataCompat.METADATA_KEY_TITLE, curTitle)
            .putString(MediaMetadataCompat.METADATA_KEY_ARTIST, curArtist);
        if (curDurationMs > 0) {
            meta.putLong(MediaMetadataCompat.METADATA_KEY_DURATION, curDurationMs);
        }
        if (curArt != null) {
            meta.putBitmap(MediaMetadataCompat.METADATA_KEY_ALBUM_ART, curArt);
        }
        mediaSession.setMetadata(meta.build());

        long actions = PlaybackStateCompat.ACTION_PLAY
            | PlaybackStateCompat.ACTION_PAUSE
            | PlaybackStateCompat.ACTION_PLAY_PAUSE
            | PlaybackStateCompat.ACTION_SKIP_TO_NEXT
            | PlaybackStateCompat.ACTION_SKIP_TO_PREVIOUS
            | PlaybackStateCompat.ACTION_SEEK_TO;
        int state = curPlaying ? PlaybackStateCompat.STATE_PLAYING : PlaybackStateCompat.STATE_PAUSED;
        mediaSession.setPlaybackState(
            new PlaybackStateCompat.Builder()
                .setActions(actions)
                .setState(state, curPositionMs, curPlaying ? 1.0f : 0.0f)
                .build()
        );

        Intent openIntent = new Intent(this, MainActivity.class);
        openIntent.setFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        PendingIntent contentIntent = PendingIntent.getActivity(
            this, 0, openIntent, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE
        );

        PendingIntent prevPi = PendingIntent.getService(
            this, 1, new Intent(this, RelaxifyMediaService.class).setAction(ACTION_PREV),
            PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE
        );
        PendingIntent playPausePi = PendingIntent.getService(
            this, 2, new Intent(this, RelaxifyMediaService.class).setAction(ACTION_PLAY_PAUSE),
            PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE
        );
        PendingIntent nextPi = PendingIntent.getService(
            this, 3, new Intent(this, RelaxifyMediaService.class).setAction(ACTION_NEXT),
            PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE
        );

        Notification notif = new NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(curTitle)
            .setContentText(curArtist)
            .setLargeIcon(curArt)
            .setContentIntent(contentIntent)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setOngoing(curPlaying)
            .setOnlyAlertOnce(true)
            .addAction(android.R.drawable.ic_media_previous, "Previous", prevPi)
            .addAction(
                curPlaying ? android.R.drawable.ic_media_pause : android.R.drawable.ic_media_play,
                curPlaying ? "Pause" : "Play",
                playPausePi
            )
            .addAction(android.R.drawable.ic_media_next, "Next", nextPi)
            .setStyle(new MediaStyle()
                .setMediaSession(mediaSession.getSessionToken())
                .setShowActionsInCompactView(0, 1, 2))
            .build();

        if (!foregroundStarted || curPlaying) {
            startForeground(NOTIFICATION_ID, notif);
            foregroundStarted = true;
        } else {
            NotificationManager nm = (NotificationManager) getSystemService(Context.NOTIFICATION_SERVICE);
            if (nm != null) nm.notify(NOTIFICATION_ID, notif);
        }
    }

    private void createChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            NotificationChannel ch = new NotificationChannel(
                CHANNEL_ID,
                "Music Playback",
                NotificationManager.IMPORTANCE_LOW
            );
            ch.setDescription("Playback controls for Relaxify");
            ch.setShowBadge(false);
            NotificationManager nm = (NotificationManager) getSystemService(Context.NOTIFICATION_SERVICE);
            if (nm != null) nm.createNotificationChannel(ch);
        }
    }

    @Override
    public void onTaskRemoved(Intent rootIntent) {
        // Keep service alive only if playing; if paused, clean up
        if (!curPlaying) {
            releaseLocks();
            stopForeground(STOP_FOREGROUND_REMOVE);
            stopSelf();
        }
        super.onTaskRemoved(rootIntent);
    }

    @Override
    public void onDestroy() {
        releaseLocks();
        if (mediaSession != null) {
            mediaSession.setActive(false);
            mediaSession.release();
        }
        imgExecutor.shutdownNow();
        super.onDestroy();
    }

    @Nullable
    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }
}
