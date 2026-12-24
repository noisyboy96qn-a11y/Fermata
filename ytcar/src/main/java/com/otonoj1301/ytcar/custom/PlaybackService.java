package com.otonoj1301.ytcar.custom;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.media.AudioAttributes;
import android.media.AudioFocusRequest;
import android.media.AudioManager;
import android.os.Build;
import android.os.IBinder;
import android.view.KeyEvent;

import androidx.annotation.Nullable;
import androidx.core.app.NotificationCompat;
import androidx.media.session.MediaButtonReceiver;
import android.support.v4.media.MediaMetadataCompat;
import android.support.v4.media.session.MediaSessionCompat;
import android.support.v4.media.session.PlaybackStateCompat;

/**
 * Foreground media service for WebView playback. MediaSession commands are routed back
 * to the currently active WebView while the Activity remains alive.
 */
public final class PlaybackService extends Service {
    public static final String ACTION_UPDATE = "com.ltdat.ytcar.custom.media.UPDATE";
    public static final String ACTION_PLAY = "com.ltdat.ytcar.custom.media.PLAY";
    public static final String ACTION_PAUSE = "com.ltdat.ytcar.custom.media.PAUSE";
    public static final String ACTION_TOGGLE = "com.ltdat.ytcar.custom.media.TOGGLE";
    public static final String ACTION_NEXT = "com.ltdat.ytcar.custom.media.NEXT";
    public static final String ACTION_PREVIOUS = "com.ltdat.ytcar.custom.media.PREVIOUS";
    public static final String ACTION_SEEK = "com.ltdat.ytcar.custom.media.SEEK";
    public static final String ACTION_STOP = "com.ltdat.ytcar.custom.media.STOP";
    public static final String BROADCAST_COMMAND = "com.ltdat.ytcar.custom.media.COMMAND";
    public static final String EXTRA_TAB = "tab";
    public static final String EXTRA_COMMAND = "command";
    private static final String CHANNEL_ID = "ytcar_media";
    private static final int NOTIFICATION_ID = 4107;

    private MediaSessionCompat session;
    private String title = "YouTube";
    private String source = "YouTube";
    private long positionMs;
    private long durationMs;
    private boolean playing;
    private boolean foreground;
    private AudioManager audioManager;
    private AudioFocusRequest audioFocusRequest;
    private boolean audioFocusHeld;

    public static void update(Context context, PlayerSnapshot snapshot) {
        Intent intent = new Intent(context, PlaybackService.class).setAction(ACTION_UPDATE)
                .putExtra("tab", snapshot.tabIndex)
                .putExtra("title", snapshot.title)
                .putExtra("url", snapshot.url)
                .putExtra("position", snapshot.positionMs)
                .putExtra("duration", snapshot.durationMs)
                .putExtra("playing", snapshot.playing);
        start(context, intent);
    }

    public static void stop(Context context) {
        context.stopService(new Intent(context, PlaybackService.class));
    }

    private static void start(Context context, Intent intent) {
        if (Build.VERSION.SDK_INT >= 26) context.startForegroundService(intent);
        else context.startService(intent);
    }

    @Override
    public void onCreate() {
        super.onCreate();
        createNotificationChannel();
        audioManager = (AudioManager) getSystemService(AUDIO_SERVICE);
        audioFocusRequest = new AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN)
                .setAudioAttributes(new AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_MOVIE)
                        .build())
                .setOnAudioFocusChangeListener(this::onAudioFocusChanged)
                .setWillPauseWhenDucked(true)
                .build();
        session = new MediaSessionCompat(this, "YTCarPersonal");
        session.setFlags(MediaSessionCompat.FLAG_HANDLES_MEDIA_BUTTONS
                | MediaSessionCompat.FLAG_HANDLES_TRANSPORT_CONTROLS);
        session.setMediaButtonReceiver(MediaButtonReceiver.buildMediaButtonPendingIntent(
                this, PlaybackStateCompat.ACTION_PLAY_PAUSE));
        session.setCallback(new MediaSessionCompat.Callback() {
            @Override public void onPlay() { routeButton("play"); }
            @Override public void onPause() { routeButton("pause"); }
            @Override public void onSkipToNext() { routeButton("next"); }
            @Override public void onSkipToPrevious() { routeButton("previous"); }
            @Override public void onFastForward() { routeButton("fast_forward"); }
            @Override public void onRewind() { routeButton("rewind"); }
            @Override public void onSeekTo(long pos) {
                sendCommand(ACTION_SEEK, pos);
            }
            @Override public void onStop() { dispatch(ACTION_STOP); }

            @Override
            public boolean onMediaButtonEvent(Intent mediaButtonIntent) {
                KeyEvent event = mediaButtonIntent == null ? null
                        : mediaButtonIntent.getParcelableExtra(Intent.EXTRA_KEY_EVENT);
                if (event == null || event.getAction() != KeyEvent.ACTION_DOWN) return true;
                switch (event.getKeyCode()) {
                    case KeyEvent.KEYCODE_MEDIA_PLAY -> routeButton("play");
                    case KeyEvent.KEYCODE_MEDIA_PAUSE -> routeButton("pause");
                    case KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE,
                            KeyEvent.KEYCODE_HEADSETHOOK -> routeButton("play_pause");
                    case KeyEvent.KEYCODE_MEDIA_NEXT -> routeButton("next");
                    case KeyEvent.KEYCODE_MEDIA_PREVIOUS -> routeButton("previous");
                    case KeyEvent.KEYCODE_MEDIA_FAST_FORWARD -> routeButton("fast_forward");
                    case KeyEvent.KEYCODE_MEDIA_REWIND -> routeButton("rewind");
                    case KeyEvent.KEYCODE_MEDIA_STOP -> dispatch(ACTION_STOP);
                    default -> { return super.onMediaButtonEvent(mediaButtonIntent); }
                }
                return true;
            }
        });
        session.setActive(true);
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        String action = intent == null ? ACTION_UPDATE : intent.getAction();
        if (ACTION_STOP.equals(action)) {
            playing = false;
            publishState();
            stopForeground(true);
            foreground = false;
            if (session != null) {
                session.setActive(false);
                session.release();
                session = null;
            }
            stopSelf();
            return START_NOT_STICKY;
        }

        if (ACTION_UPDATE.equals(action) || action == null) {
            if (intent != null) {
                title = intent.getStringExtra("title");
                if (title == null || title.isEmpty()) title = "Media";
                String url = intent.getStringExtra("url");
                source = url != null && url.contains("vtvgo") ? "VTVgo" : "YouTube";
                positionMs = intent.getLongExtra("position", 0L);
                durationMs = intent.getLongExtra("duration", 0L);
                playing = intent.getBooleanExtra("playing", false);
            }
            if (playing) requestAudioFocus();
            else abandonAudioFocus();
            publishState();
            if (!foreground) {
                startForeground(NOTIFICATION_ID, buildNotification());
                foreground = true;
            } else {
                NotificationManager manager = getSystemService(NotificationManager.class);
                if (manager != null) manager.notify(NOTIFICATION_ID, buildNotification());
            }
        } else if (ACTION_PLAY.equals(action) || ACTION_PAUSE.equals(action)
                || ACTION_TOGGLE.equals(action) || ACTION_NEXT.equals(action)
                || ACTION_PREVIOUS.equals(action) || ACTION_SEEK.equals(action)) {
            Intent command = new Intent(BROADCAST_COMMAND).setPackage(getPackageName())
                    .putExtra(EXTRA_COMMAND, action);
            if (intent != null && intent.hasExtra("position"))
                command.putExtra("position", intent.getLongExtra("position", 0L));
            sendBroadcast(command);
        }
        return START_STICKY;
    }

    private void onAudioFocusChanged(int focusChange) {
        if (focusChange == AudioManager.AUDIOFOCUS_LOSS
                || focusChange == AudioManager.AUDIOFOCUS_LOSS_TRANSIENT
                || focusChange == AudioManager.AUDIOFOCUS_LOSS_TRANSIENT_CAN_DUCK) {
            dispatch(ACTION_PAUSE);
        }
    }

    private void requestAudioFocus() {
        if (audioManager == null || audioFocusRequest == null || audioFocusHeld) return;
        audioFocusHeld = audioManager.requestAudioFocus(audioFocusRequest)
                == AudioManager.AUDIOFOCUS_REQUEST_GRANTED;
    }

    private void abandonAudioFocus() {
        if (audioManager == null || audioFocusRequest == null || !audioFocusHeld) return;
        audioManager.abandonAudioFocusRequest(audioFocusRequest);
        audioFocusHeld = false;
    }

    private void routeButton(String button) {
        String mapped = getSharedPreferences(MediaButtonSettingsActivity.PREFS, MODE_PRIVATE)
                .getString(button, MediaButtonSettingsActivity.defaultAction(button));
        if (mapped == null || "none".equals(mapped)) return;
        switch (mapped) {
            case "play" -> dispatch(ACTION_PLAY);
            case "pause" -> dispatch(ACTION_PAUSE);
            case "toggle" -> dispatch(ACTION_TOGGLE);
            case "next" -> dispatch(ACTION_NEXT);
            case "previous" -> dispatch(ACTION_PREVIOUS);
            case "seek_forward" -> sendCommand(ACTION_SEEK, Math.min(
                    durationMs > 0 ? durationMs : positionMs + 10000L, positionMs + 10000L));
            case "seek_backward" -> sendCommand(ACTION_SEEK, Math.max(0L, positionMs - 10000L));
            default -> { }
        }
    }

    private void sendCommand(String action, long position) {
        Intent i = new Intent(BROADCAST_COMMAND).setPackage(getPackageName())
                .putExtra(EXTRA_COMMAND, action).putExtra("position", position);
        sendBroadcast(i);
    }

    private void dispatch(String action) {
        sendBroadcast(new Intent(BROADCAST_COMMAND).setPackage(getPackageName())
                .putExtra(EXTRA_COMMAND, action));
    }

    private void publishState() {
        if (session == null) return;
        session.setMetadata(new MediaMetadataCompat.Builder()
                .putString(MediaMetadataCompat.METADATA_KEY_TITLE, title)
                .putString(MediaMetadataCompat.METADATA_KEY_ARTIST, source)
                .putLong(MediaMetadataCompat.METADATA_KEY_DURATION, durationMs)
                .build());

        long actions = PlaybackStateCompat.ACTION_PLAY | PlaybackStateCompat.ACTION_PAUSE
                | PlaybackStateCompat.ACTION_PLAY_PAUSE | PlaybackStateCompat.ACTION_SEEK_TO
                | PlaybackStateCompat.ACTION_SKIP_TO_NEXT | PlaybackStateCompat.ACTION_SKIP_TO_PREVIOUS
                | PlaybackStateCompat.ACTION_FAST_FORWARD | PlaybackStateCompat.ACTION_REWIND
                | PlaybackStateCompat.ACTION_STOP;
        PlaybackStateCompat state = new PlaybackStateCompat.Builder()
                .setActions(actions)
                .setState(playing ? PlaybackStateCompat.STATE_PLAYING
                                : PlaybackStateCompat.STATE_PAUSED,
                        positionMs, playing ? 1f : 0f)
                .build();
        session.setPlaybackState(state);
    }

    private Notification buildNotification() {
        PendingIntent content = PendingIntent.getActivity(this, 0,
                new Intent(this, MainActivity.class),
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        PendingIntent playPause = servicePendingIntent(playing ? ACTION_PAUSE : ACTION_PLAY, 1);
        PendingIntent next = servicePendingIntent(ACTION_NEXT, 2);
        PendingIntent previous = servicePendingIntent(ACTION_PREVIOUS, 3);

        return new NotificationCompat.Builder(this, CHANNEL_ID)
                .setSmallIcon(android.R.drawable.ic_media_play)
                .setContentTitle(title)
                .setContentText(source)
                .setContentIntent(content)
                .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
                .setOnlyAlertOnce(true)
                .setOngoing(playing)
                .addAction(new NotificationCompat.Action(
                        android.R.drawable.ic_media_previous, "Previous", previous))
                .addAction(new NotificationCompat.Action(
                        playing ? android.R.drawable.ic_media_pause : android.R.drawable.ic_media_play,
                        playing ? "Pause" : "Play", playPause))
                .addAction(new NotificationCompat.Action(
                        android.R.drawable.ic_media_next, "Next", next))
                .setStyle(new androidx.media.app.NotificationCompat.MediaStyle()
                        .setMediaSession(session == null ? null : session.getSessionToken())
                        .setShowActionsInCompactView(0, 1, 2))
                .build();
    }

    private PendingIntent servicePendingIntent(String action, int requestCode) {
        Intent intent = new Intent(this, PlaybackService.class).setAction(action);
        return PendingIntent.getService(this, requestCode, intent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    }

    private void createNotificationChannel() {
        if (Build.VERSION.SDK_INT < 26) return;
        NotificationChannel channel = new NotificationChannel(
                CHANNEL_ID, "Media playback", NotificationManager.IMPORTANCE_LOW);
        channel.setDescription("Playback controls for YT Car Personal");
        NotificationManager manager = getSystemService(NotificationManager.class);
        if (manager != null) manager.createNotificationChannel(channel);
    }

    @Nullable
    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }

    @Override
    public void onDestroy() {
        abandonAudioFocus();
        if (session != null) {
            session.setActive(false);
            session.release();
            session = null;
        }
        super.onDestroy();
    }
}
