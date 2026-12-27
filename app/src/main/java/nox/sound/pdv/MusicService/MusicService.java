package nox.sound.pdv;

import android.Manifest;
import android.app.ForegroundServiceStartNotAllowedException;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.ComponentCallbacks2;
import android.content.ContentUris;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.content.pm.ServiceInfo;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.net.ConnectivityManager;
import android.net.NetworkCapabilities;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.FileObserver;
import android.os.Handler;
import android.os.Looper;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.media3.common.AudioAttributes;
import androidx.media3.common.C;
import androidx.media3.common.FlagSet;
import androidx.media3.common.ForwardingPlayer;
import androidx.media3.common.MediaItem;
import androidx.media3.common.MediaMetadata;
import androidx.media3.common.PlaybackException;
import androidx.media3.common.PlaybackParameters;
import androidx.media3.common.Player;
import androidx.media3.common.Timeline;
import androidx.media3.common.util.BitmapLoader;
import androidx.media3.datasource.DataSource;
import androidx.media3.exoplayer.DefaultLoadControl;
import androidx.media3.exoplayer.ExoPlayer;
import androidx.media3.exoplayer.LoadControl;
import androidx.media3.exoplayer.source.ProgressiveMediaSource;
import androidx.media3.exoplayer.trackselection.DefaultTrackSelector;
import androidx.media3.exoplayer.upstream.DefaultAllocator;
import androidx.media3.extractor.DefaultExtractorsFactory;
import androidx.media3.session.CommandButton;
import androidx.media3.session.DefaultMediaNotificationProvider;
import androidx.media3.session.MediaNotification;
import androidx.media3.session.MediaSession;
import androidx.media3.session.MediaSessionService;
import androidx.media3.session.SessionCommand;
import androidx.media3.session.SessionResult;

import com.bumptech.glide.Glide;
import com.bumptech.glide.load.engine.DiskCacheStrategy;
import com.bumptech.glide.request.FutureTarget;
import com.google.common.collect.ImmutableList;
import com.google.common.util.concurrent.Futures;
import com.google.common.util.concurrent.ListenableFuture;
import com.google.common.util.concurrent.SettableFuture;
import com.tencent.mmkv.MMKV;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArraySet;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;

public class MusicService extends MediaSessionService implements OnlineMusicManager.OnSongUrlUpdatedListener {

    // ==================== Public Actions & Keys ====================
    public static final String ACTION_PLAY = "ACTION_PLAY";
    public static final String ACTION_TOGGLE = "ACTION_TOGGLE";
    public static final String ACTION_NEXT = "ACTION_NEXT";
    public static final String ACTION_PREV = "ACTION_PREV";
    public static final String ACTION_DISMISS = "ACTION_DISMISS";
    public static final String ACTION_TOGGLE_REPEAT = "ACTION_TOGGLE_REPEAT";
    public static final String ACTION_TOGGLE_FAV = "ACTION_TOGGLE_FAV";

    public static final String ACTION_START_SLEEP = "com.mflow.music.ACTION_START_SLEEP";
    public static final String ACTION_STOP_SLEEP = "com.mflow.music.ACTION_STOP_SLEEP";
    public static final String ACTION_SLEEP_TICK = "com.mflow.music.ACTION_SLEEP_TICK";
    public static final String ACTION_SLEEP_FINISH = "com.mflow.music.ACTION_SLEEP_FINISH";
    public static final String EXTRA_SLEEP_TIME = "extra_sleep_time";
    public static final String ACTION_SEEK = "com.mflow.music.ACTION_SEEK";
    public static final String ACTION_SYNC_STATE = "com.mflow.music.ACTION_SYNC_STATE";
    public static final String ACTION_UPDATE_AUDIO_EFFECTS = "com.mflow.music.ACTION_UPDATE_AUDIO_EFFECTS";
    public static final String ACTION_OFFLINE_TRACKS_DELETED = "MFLOW_OFFLINE_TRACKS_DELETED";
    public static final String ACTION_OFFLINE_DOWNLOADS_UPDATED = "MFLOW_OFFLINE_DOWNLOADS_UPDATED";
    public static final String ACTION_UPDATE_PLAYER_UI = "MFLOW_UPDATE_PLAYER_UI";
    public static final String KEY_SLOWED_SONG = "key_slowed_song";

    // ==================== Internal Constants ====================
    private static final int NOTIFICATION_ID = 1001;
    private static final String NOTIFICATION_CHANNEL_ID = "nox_sound_playback";
    private static final String ACTION_QUICKBOOT_POWEROFF = "android.intent.action.QUICKBOOT_POWEROFF";
    private static final String LEGACY_PREF_NAME = "mflow_prefs";
    private static final String KEY_MIGRATED_SLOWED = "migrated_slowed_song_v1";
    private static final String KEY_SAVED_SONG_LIST = "saved_service_song_list_v1";

    private static final long HISTORY_REPORT_DELAY_MS = 6000L;
    private static final long PREWARM_DELAY_MS = 3000L;
    private static final long ADJACENT_PREWARM_BYTES = 64L * 1024L;
    private static final long SEEK_COALESCE_WINDOW_MS = 120L;
    private static final long POSITION_SAVE_INTERVAL_MS = 4000L;
    private static final long POSITION_SAVE_MIN_DELTA_MS = 1000L;
    private static final long ART_CACHE_TIMEOUT_SEC = 2L;
    private static final long ART_NETWORK_TIMEOUT_SEC = 8L;
    private static final int ART_DECODE_MAX_DIM = 512;
    private static final int ART_GLIDE_SIZE_PX = 320;
    private static final int MAX_NETWORK_RETRIES = 2;
    private static final long RETRY_DELAY_FIRST_MS = 1200L;
    private static final long RETRY_DELAY_SECOND_MS = 2800L;
    private static final long RETRY_DELAY_URL_REFRESH_MS = 400L;
    private static final long[] FOREGROUND_RETRY_DELAYS_MS = {80L, 160L, 280L, 450L, 700L, 1000L};
    private static final long FOREGROUND_GRACE_MS = 900L;
    private static final long NOTIFICATION_UPDATE_DEBOUNCE_MS = 120L;

    private static final SessionCommand CMD_TOGGLE_REPEAT = new SessionCommand(ACTION_TOGGLE_REPEAT, Bundle.EMPTY);
    private static final Uri ALBUM_ART_URI = Uri.parse("content://media/external/audio/albumart");
    private static final Handler MAIN_HANDLER = new Handler(Looper.getMainLooper());
    private static final AtomicLong SONG_LIST_SAVE_SEQ = new AtomicLong(0L);
    private static final Object SONG_LIST_IO_LOCK = new Object();

    private static final int[] QUEUE_COMMANDS = {
            Player.COMMAND_PLAY_PAUSE,
            Player.COMMAND_SEEK_IN_CURRENT_MEDIA_ITEM,
            Player.COMMAND_SEEK_TO_NEXT,
            Player.COMMAND_SEEK_TO_NEXT_MEDIA_ITEM,
            Player.COMMAND_SEEK_TO_PREVIOUS,
            Player.COMMAND_SEEK_TO_PREVIOUS_MEDIA_ITEM,
            Player.COMMAND_SET_REPEAT_MODE,
            Player.COMMAND_GET_CURRENT_MEDIA_ITEM,
            Player.COMMAND_GET_METADATA,
            Player.COMMAND_STOP
    };

    // ==================== Shared Static State ====================
    public static SleepManager sleepManager;
    public static ExoPlayer mediaPlayer;
    public static ArrayList<HashMap<String, Object>> songList = new ArrayList<>();
    public static int currentIndex = -1;
    public static int repeatMode = 0; // 0 = repeat all, 1 = repeat one
    public static long lastSavedPosition = 0L;
    public static volatile boolean isBuffering = false;
    public static volatile boolean isServiceRunning = false;
    private static volatile boolean isResolvingStream = false;

    // ==================== Instance Fields ====================
    private MediaSession mediaSession;
    private NoxForwardingPlayer sessionPlayer;
    private PlaybackStateManager stateManager;
    private OnlinePlaybackHelper playbackHelper;
    private ProgressiveMediaSource.Factory mediaSourceFactory;
    private NoxBitmapLoader bitmapLoader;
    private ExecutorService audioExecutor;
    private ExecutorService persistenceExecutor;
    private ExecutorService artworkExecutor;
    private FileObserver activeFileObserver;

    private volatile MediaMetadata currentMediaMetadata = MediaMetadata.EMPTY;
    private volatile Notification lastMedia3Notification;
    private volatile boolean isSwitchingTrack = false;
    private volatile boolean isSongListDirty = false;
    private volatile boolean isDismissing = false;
    private volatile boolean isServiceDestroyed = false;
    private volatile boolean isReleased = false;

    private volatile boolean isForegroundActive = false;
    private volatile boolean awaitingForegroundPromotion = false;
    private volatile boolean lastCreateNotificationReturned = false;
    private volatile boolean isNotificationSuppressedByStop = false;
    private volatile long lastForegroundAtMs = 0L;
    private volatile long lastNotificationDispatchMs = 0L;
    private volatile boolean lastNotificationKeepForeground = false;
    private volatile String lastNotifiedTrackKey = "";
    private boolean lastNotifiedHasQueue = false;
    private int foregroundRetryAttempt = 0;

    private boolean isFinishSongEnabled = false;
    private boolean isPendingStopForFinishSong = false;
    private boolean isTrackReadyHandled = false;
    private boolean hasReportedHistory = false;
    private boolean hasPrewarmedCurrentTrack = false;
    private boolean isSlowedPrefMigrated = false;
    private boolean isDeletedReceiverRegistered = false;
    private boolean isShutdownReceiverRegistered = false;
    private int retryCountForCurrentTrack = 0;
    private int lastPersistedIndex = -1;
    private long lastPersistedPosition = -1L;
    private long lastSeekDispatchTimeMs = 0L;

    private Runnable pendingHistoryRunnable;
    private Runnable pendingPrewarmRunnable;
    private Runnable pendingSeekRunnable;
    private Runnable pendingRetryRunnable;
    private Runnable periodicSaveRunnable;
    private Runnable foregroundRetryRunnable;
    private Runnable pendingNotificationRefreshRunnable;
    private MediaSession pendingNotificationSession;
    private boolean pendingNotificationForceForeground = false;

    private final AtomicInteger playbackGeneration = new AtomicInteger(0);

    private final BroadcastReceiver offlineTracksDeletedReceiver = new BroadcastReceiver() {
        @Override
        public void onReceive(Context context, Intent intent) {
            if (isServiceDestroyed || isDismissing || intent == null) return;
            try {
                String action = intent.getAction();
                if (ACTION_OFFLINE_TRACKS_DELETED.equals(action)) {
                    removeTracksMatching(null, toIdSet(intent.getStringArrayListExtra("deleted_ids")));
                } else if (ACTION_OFFLINE_DOWNLOADS_UPDATED.equals(action)) {
                    removeTracksMatching(null, null);
                }
            } catch (Exception ignored) {}
        }
    };

    private final BroadcastReceiver shutdownReceiver = new BroadcastReceiver() {
        @Override
        public void onReceive(Context context, Intent intent) {
            if (isServiceDestroyed || isDismissing || intent == null) return;
            String action = intent.getAction();
            if (Intent.ACTION_SHUTDOWN.equals(action) || ACTION_QUICKBOOT_POWEROFF.equals(action)) {
                savePlaybackState(true);
            }
        }
    };

    // ==================== Public Static API ====================
    public static boolean isPlayerPlaying() {
        if (isResolvingStream || mediaPlayer == null) return false;
        try {
            int state = mediaPlayer.getPlaybackState();
            return mediaPlayer.getPlayWhenReady() && (state == Player.STATE_READY || state == Player.STATE_BUFFERING);
        } catch (Exception ignored) {
            return false;
        }
    }

    public static boolean isPlayerBuffering() {
        if (isResolvingStream && isBuffering) return true;
        ExoPlayer player = mediaPlayer;
        if (player == null) return isBuffering;
        try {
            return isBuffering || (player.getPlayWhenReady() && player.getPlaybackState() == Player.STATE_BUFFERING);
        } catch (Exception ignored) {
            return isBuffering;
        }
    }

    public static boolean ensureStateRestored(@Nullable Context context) {
        if (context == null) return hasValidCurrentIndex();
        restoreQueueAndState(context.getApplicationContext(), null, false);
        return hasValidCurrentIndex();
    }

    public static void clearSavedState(@Nullable Context context) {
        SONG_LIST_SAVE_SEQ.incrementAndGet();
        currentIndex = -1;
        lastSavedPosition = 0L;
        isBuffering = false;
        isResolvingStream = false;
        songList = new ArrayList<>();
        if (context == null) return;
        Context appCtx = context.getApplicationContext();
        try { new PlaybackStateManager(appCtx).clearPlaybackState(); } catch (Throwable ignored) {}
        synchronized (SONG_LIST_IO_LOCK) {
            try {
                MMKV prefs = NoxVault.prefs(appCtx);
                if (prefs != null) {
                    prefs.removeValueForKey(KEY_SAVED_SONG_LIST);
                    prefs.sync();
                }
            } catch (Throwable ignored) {}
        }
    }

    public static Bitmap getHighResAlbumArt(Context context, HashMap<String, Object> song) {
        if (song == null || context == null) return null;
        return loadArtworkBitmap(context.getApplicationContext(), extractRemoteArtworkUrl(song), song);
    }

    // ==================== Service Lifecycle ====================
    @Override
    public void onCreate() {
        super.onCreate();
        isServiceRunning = true;
        isServiceDestroyed = false;
        isReleased = false;
        isDismissing = false;
        isResolvingStream = false;
        resetNotificationState(false);

        audioExecutor = createWorkerExecutor("NoxAudioWorker", Thread.NORM_PRIORITY);
        persistenceExecutor = createWorkerExecutor("NoxPersistence", Thread.NORM_PRIORITY - 1);
        artworkExecutor = createWorkerExecutor("NoxArtworkLoader", Thread.NORM_PRIORITY - 1);
        stateManager = new PlaybackStateManager(this);

        try {
            playbackHelper = OnlinePlaybackHelper.getSharedInstance(this);
            if (playbackHelper != null) {
                mediaSourceFactory = createOptimizedMediaSourceFactory(playbackHelper.getDataSourceFactory());
            }
        } catch (Exception ignored) {}

        ensureNotificationChannel();
        DefaultMediaNotificationProvider baseProvider = new DefaultMediaNotificationProvider.Builder(this)
                .setNotificationId(NOTIFICATION_ID)
                .setChannelId(NOTIFICATION_CHANNEL_ID)
                .build();
        baseProvider.setSmallIcon(R.drawable.default_music_image);
        setMediaNotificationProvider(new NoxNotificationProvider(baseProvider));

        restoreQueueAndState(this, stateManager, true);
        applyRestoredMetadata();
        initExoPlayerAndSession();

        if (!isDeletedReceiverRegistered) {
            isDeletedReceiverRegistered = registerReceiverCompat(
                    offlineTracksDeletedReceiver, ACTION_OFFLINE_TRACKS_DELETED, ACTION_OFFLINE_DOWNLOADS_UPDATED);
        }
        if (!isShutdownReceiverRegistered) {
            isShutdownReceiverRegistered = registerReceiverCompat(
                    shutdownReceiver, Intent.ACTION_SHUTDOWN, ACTION_QUICKBOOT_POWEROFF);
        }
        try { OnlineMusicManager.registerSongUpdateListener(this); } catch (Exception ignored) {}

        sleepManager = new SleepManager(this, new SleepManager.MediaPlayerProvider() {
            @Override public boolean isPlaying() { return isPlayerPlaying(); }
            @Override public long getCurrentPosition() { return getSafeCurrentPosition(); }
            @Override public long getDuration() { return getSafeDuration(); }
            @Override public void pauseMusic() {
                if (isFinishSongEnabled) isPendingStopForFinishSong = true;
                else if (isPlayerPlaying() || (isResolvingStream && isBuffering)) pausePlaybackSafely();
            }
        });
    }

    @Nullable
    @Override
    public MediaSession onGetSession(@NonNull MediaSession.ControllerInfo controllerInfo) {
        return mediaSession;
    }

    @Override
    public int onStartCommand(@Nullable Intent intent, int flags, int startId) {
        if (intent == null) {
            if (!hasSongs()) {
                stopSelf();
                return START_NOT_STICKY;
            }
            try {
                return super.onStartCommand(null, flags, startId);
            } catch (Throwable ignored) {
                return START_NOT_STICKY;
            }
        }

        String action;
        try {
            action = intent.getAction();
        } catch (Throwable ignored) {
            return START_NOT_STICKY;
        }
        if (action == null) {
            try {
                return super.onStartCommand(intent, flags, startId);
            } catch (Throwable ignored) {
                return START_NOT_STICKY;
            }
        }

        if (ACTION_PLAY.equals(action) || ACTION_TOGGLE.equals(action)
                || ACTION_NEXT.equals(action) || ACTION_PREV.equals(action)) {
            isDismissing = false;
            isNotificationSuppressedByStop = false;
            if (!isForegroundActive) {
                cancelForegroundRetry();
                awaitingForegroundPromotion = true;
                scheduleMedia3ForegroundRetry();
            }
        }

        try {
            switch (action) {
                case ACTION_DISMISS:
                    handleDismissAndReset();
                    return START_NOT_STICKY;
                case Intent.ACTION_MEDIA_BUTTON:
                    return super.onStartCommand(intent, flags, startId);
                case ACTION_PLAY:
                    handlePlayIntent(intent);
                    break;
                case ACTION_SEEK:
                    long seekPos = intent.getLongExtra("position", -1L);
                    if (seekPos >= 0L) seekTo(seekPos);
                    break;
                case ACTION_UPDATE_AUDIO_EFFECTS:
                    applyAudioOptimizations();
                    break;
                case ACTION_TOGGLE:
                    togglePlayPause();
                    break;
                case ACTION_NEXT:
                    retryCountForCurrentTrack = 0;
                    playNext();
                    break;
                case ACTION_PREV:
                    retryCountForCurrentTrack = 0;
                    playPrevious();
                    break;
                case ACTION_TOGGLE_REPEAT:
                    toggleRepeatMode();
                    break;
                case ACTION_TOGGLE_FAV:
                    toggleFavoriteState();
                    break;
                case ACTION_START_SLEEP:
                    isPendingStopForFinishSong = false;
                    long dur = intent.getLongExtra("duration", 0L);
                    isFinishSongEnabled = intent.getBooleanExtra("finish_current_song", false);
                    if (dur > 0L && sleepManager != null) sleepManager.start(dur);
                    break;
                case ACTION_STOP_SLEEP:
                    isPendingStopForFinishSong = false;
                    if (sleepManager != null) sleepManager.stop();
                    break;
                case ACTION_SYNC_STATE:
                    ensureStateRestored(this);
                    sendUIBroadcast();
                    boolean running = isPlayerPlaying() || isResolvingStream;
                    if (!running) releasePendingForegroundGuard(true);
                    return running ? START_STICKY : START_NOT_STICKY;
                default:
                    break;
            }
        } catch (Throwable ignored) {
            releasePendingForegroundGuard(true);
        }
        try {
            return super.onStartCommand(intent, flags, startId);
        } catch (Throwable ignored) {
            return START_NOT_STICKY;
        }
    }

    private void handlePlayIntent(@NonNull Intent intent) {
        ensureSongListRestored(this);
        int idx = intent.getIntExtra("index", currentIndex);
        String extraPath = intent.getStringExtra("path");
        if (idx >= 0 && hasSongs() && idx < songList.size()) {
            retryCountForCurrentTrack = 0;
            currentIndex = idx;
            lastSavedPosition = 0L;
            if (extraPath != null && !extraPath.trim().isEmpty()) {
                HashMap<String, Object> target = getSongAt(currentIndex);
                if (target != null && getRawAudioPath(target).isEmpty()) {
                    target.put("stream_url", extraPath.trim());
                    target.put("path", extraPath.trim());
                }
            }
            isSongListDirty = true;
            saveSongList(false);
            playSong(currentIndex, true);
        } else {
            isBuffering = false;
            releasePendingForegroundGuard(true);
            sendUIBroadcast();
        }
    }

    @Override
    public void onTaskRemoved(@Nullable Intent rootIntent) {
        if (!isDismissing) savePlaybackState(true);
        if (!isPlayerPlaying() && !(isResolvingStream && isBuffering)) stopSelf();
    }

    @Override
    public void onTrimMemory(int level) {
        super.onTrimMemory(level);
        if (level >= ComponentCallbacks2.TRIM_MEMORY_BACKGROUND) {
            if (bitmapLoader != null) bitmapLoader.clear();
            try { Glide.get(getApplicationContext()).clearMemory(); } catch (Throwable ignored) {}
        }
    }

    @Override
    public void onDestroy() {
        isServiceRunning = false;
        shutdownServiceSafely();
        super.onDestroy();
    }

    // ==================== Notification & Foreground ====================
    private void resetNotificationState(boolean suppressByStop) {
        isForegroundActive = false;
        awaitingForegroundPromotion = false;
        foregroundRetryAttempt = 0;
        lastCreateNotificationReturned = false;
        isNotificationSuppressedByStop = suppressByStop;
        lastMedia3Notification = null;
        lastNotificationDispatchMs = 0L;
        lastNotificationKeepForeground = false;
        lastNotifiedTrackKey = "";
        lastNotifiedHasQueue = false;
        pendingNotificationSession = null;
        pendingNotificationForceForeground = false;
    }

    private void clearNotificationNow() {
        cancelPendingNotificationRefresh();
        stopForegroundCompat(true);
        cancelNotification();
    }

    private boolean shouldKeepForeground(boolean startInForegroundRequired) {
        if (startInForegroundRequired || isPlayerPlaying() || (isResolvingStream && isBuffering)
                || isSwitchingTrack || (isBuffering && currentIndex >= 0)) {
            return true;
        }
        ExoPlayer player = mediaPlayer;
        if (player != null) {
            try {
                if (player.getPlayWhenReady() && player.getPlaybackState() == Player.STATE_BUFFERING) return true;
                if (isForegroundActive && (System.currentTimeMillis() - lastForegroundAtMs) < FOREGROUND_GRACE_MS
                        && currentIndex >= 0 && player.getPlayWhenReady()) {
                    return true;
                }
            } catch (Exception ignored) {}
        }
        return false;
    }

    private void ensureMediaNotificationTriggered(boolean forceForeground) {
        runOnMain(() -> {
            if (mediaSession != null && !isServiceDestroyed && !isDismissing) {
                onUpdateNotification(mediaSession, forceForeground);
            }
        });
    }

    @Override
    public void onUpdateNotification(@NonNull MediaSession session, boolean startInForegroundRequired) {
        if (isDismissing || isServiceDestroyed) {
            cancelForegroundRetry();
            clearNotificationNow();
            return;
        }
        boolean keepForeground = shouldKeepForeground(startInForegroundRequired);
        if (isSwitchingTrack && !startInForegroundRequired && !keepForeground) return;
        if (!keepForeground && (currentIndex < 0 || currentMediaMetadata == MediaMetadata.EMPTY || isNotificationSuppressedByStop)) {
            cancelPendingNotificationRefresh();
            releasePendingForegroundGuard(true);
            clearNotificationNow();
            return;
        }

        long now = System.currentTimeMillis();
        boolean urgent = startInForegroundRequired
                || (keepForeground && (!isForegroundActive || awaitingForegroundPromotion))
                || (keepForeground != lastNotificationKeepForeground);
        if (urgent || (now - lastNotificationDispatchMs) >= NOTIFICATION_UPDATE_DEBOUNCE_MS) {
            cancelPendingNotificationRefresh();
            dispatchNotificationUpdate(session, keepForeground);
            return;
        }

        pendingNotificationSession = session;
        pendingNotificationForceForeground = pendingNotificationForceForeground || keepForeground;
        if (pendingNotificationRefreshRunnable == null) {
            long waitMs = Math.max(20L, NOTIFICATION_UPDATE_DEBOUNCE_MS - (now - lastNotificationDispatchMs));
            pendingNotificationRefreshRunnable = () -> {
                pendingNotificationRefreshRunnable = null;
                MediaSession s = pendingNotificationSession;
                boolean forceFg = shouldKeepForeground(pendingNotificationForceForeground);
                pendingNotificationSession = null;
                pendingNotificationForceForeground = false;
                if (s != null && s == mediaSession && !isServiceDestroyed && !isDismissing) {
                    if (!forceFg && isNotificationSuppressedByStop) clearNotificationNow();
                    else dispatchNotificationUpdate(s, forceFg);
                }
            };
            MAIN_HANDLER.postDelayed(pendingNotificationRefreshRunnable, waitMs);
        }
    }

    private void dispatchNotificationUpdate(@NonNull MediaSession session, boolean keepForeground) {
        if (isDismissing || isServiceDestroyed || mediaSession == null || session != mediaSession) return;
        lastNotificationKeepForeground = keepForeground;
        lastCreateNotificationReturned = false;
        try {
            super.onUpdateNotification(session, keepForeground);
            if (keepForeground) {
                if (lastCreateNotificationReturned) {
                    markForegroundActive();
                    cancelForegroundRetry();
                } else if (awaitingForegroundPromotion && !isForegroundActive) {
                    scheduleMedia3ForegroundRetry();
                }
            } else {
                isForegroundActive = false;
            }
        } catch (RuntimeException e) {
            if (!keepForeground) return;
            if ((Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && e instanceof ForegroundServiceStartNotAllowedException)
                    || e instanceof SecurityException) {
                isForegroundActive = false;
                awaitingForegroundPromotion = false;
                cancelForegroundRetry();
                return;
            }
            Notification cached = lastMedia3Notification;
            if (cached != null && startForegroundWithNotification(cached)) {
                cancelForegroundRetry();
            } else if (awaitingForegroundPromotion && !isForegroundActive) {
                scheduleMedia3ForegroundRetry();
            }
        }
    }

    private void markForegroundActive() {
        isForegroundActive = true;
        awaitingForegroundPromotion = false;
        lastForegroundAtMs = System.currentTimeMillis();
    }

    private void scheduleMedia3ForegroundRetry() {
        if (isForegroundActive || isServiceDestroyed || isDismissing || !awaitingForegroundPromotion
                || foregroundRetryRunnable != null) {
            return;
        }
        if (foregroundRetryAttempt >= FOREGROUND_RETRY_DELAYS_MS.length) {
            Notification fgNotif = lastMedia3Notification != null ? lastMedia3Notification : buildFallbackNotification();
            if (fgNotif != null) startForegroundWithNotification(fgNotif);
            awaitingForegroundPromotion = false;
            return;
        }
        long delayMs = FOREGROUND_RETRY_DELAYS_MS[foregroundRetryAttempt++];
        foregroundRetryRunnable = () -> {
            foregroundRetryRunnable = null;
            if (isServiceDestroyed || isDismissing || !awaitingForegroundPromotion || isForegroundActive) return;
            if (!shouldKeepForeground(false)) {
                releasePendingForegroundGuard(true);
                return;
            }
            if (mediaSession != null) dispatchNotificationUpdate(mediaSession, true);
            else scheduleMedia3ForegroundRetry();
        };
        MAIN_HANDLER.postDelayed(foregroundRetryRunnable, delayMs);
    }

    private void releasePendingForegroundGuard(boolean removeNotification) {
        cancelForegroundRetry();
        if (awaitingForegroundPromotion && !isForegroundActive) {
            Notification fgNotif = lastMedia3Notification != null ? lastMedia3Notification : buildFallbackNotification();
            if (fgNotif != null && startForegroundWithNotification(fgNotif)) {
                stopForegroundCompat(removeNotification);
                if (removeNotification) cancelNotification();
            }
        }
        awaitingForegroundPromotion = false;
    }

    @Nullable
    @SuppressWarnings("deprecation")
    private Notification buildFallbackNotification() {
        try {
            ensureNotificationChannel();
            Notification.Builder builder = (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O)
                    ? new Notification.Builder(this, NOTIFICATION_CHANNEL_ID)
                    : new Notification.Builder(this);
            return builder
                    .setSmallIcon(R.drawable.default_music_image)
                    .setContentTitle("Nox Sound")
                    .setCategory(Notification.CATEGORY_TRANSPORT)
                    .setVisibility(Notification.VISIBILITY_PUBLIC)
                    .setOnlyAlertOnce(true)
                    .setOngoing(false)
                    .build();
        } catch (Throwable ignored) {
            return null;
        }
    }

    private boolean startForegroundWithNotification(@NonNull Notification n) {
        if (isServiceDestroyed) return false;
        try {
            ensureNotificationChannel();
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                startForeground(NOTIFICATION_ID, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK);
            } else {
                startForeground(NOTIFICATION_ID, n);
            }
            markForegroundActive();
            return true;
        } catch (Throwable t) {
            try {
                startForeground(NOTIFICATION_ID, n);
                markForegroundActive();
                return true;
            } catch (Throwable ignored) {
                return false;
            }
        }
    }

    private void ensureNotificationChannel() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return;
        try {
            NotificationManager nm = (NotificationManager) getSystemService(Context.NOTIFICATION_SERVICE);
            if (nm == null || nm.getNotificationChannel(NOTIFICATION_CHANNEL_ID) != null) return;
            NotificationChannel channel = new NotificationChannel(
                    NOTIFICATION_CHANNEL_ID, "Nox Sound Playback", NotificationManager.IMPORTANCE_LOW);
            channel.setDescription("Playback controls and now playing status");
            channel.setShowBadge(false);
            channel.enableLights(false);
            channel.enableVibration(false);
            channel.setSound(null, null);
            channel.setLockscreenVisibility(Notification.VISIBILITY_PUBLIC);
            nm.createNotificationChannel(channel);
        } catch (Throwable ignored) {}
    }

    private void stopForegroundCompat(boolean removeNotification) {
        try { stopForeground(removeNotification ? STOP_FOREGROUND_REMOVE : STOP_FOREGROUND_DETACH); } catch (Exception ignored) {}
        isForegroundActive = false;
    }

    private void cancelNotification() {
        try {
            NotificationManager nm = (NotificationManager) getSystemService(Context.NOTIFICATION_SERVICE);
            if (nm != null) nm.cancel(NOTIFICATION_ID);
        } catch (Exception ignored) {}
    }

    private final class NoxNotificationProvider implements MediaNotification.Provider {
        private final DefaultMediaNotificationProvider delegate;

        NoxNotificationProvider(@NonNull DefaultMediaNotificationProvider delegate) {
            this.delegate = delegate;
        }

        @NonNull
        @Override
        public MediaNotification createNotification(
                @NonNull MediaSession session,
                @NonNull ImmutableList<CommandButton> customLayout,
                @NonNull MediaNotification.ActionFactory actionFactory,
                @NonNull Callback onNotificationChangedCallback
        ) {
            final String reqTrackKey = lastNotifiedTrackKey;
            Callback safeCallback = updated -> {
                if (updated == null || updated.notification == null) return;
                if (isDismissing || isServiceDestroyed || !reqTrackKey.equals(lastNotifiedTrackKey)) return;
                if (isNotificationSuppressedByStop && !shouldKeepForeground(false)) return;
                sanitizeNotification(updated);
                lastMedia3Notification = updated.notification;
                try {
                    onNotificationChangedCallback.onNotificationChanged(updated);
                } catch (Throwable ignored) {}
            };
            MediaNotification mediaNotification = delegate.createNotification(session, customLayout, actionFactory, safeCallback);
            sanitizeNotification(mediaNotification);
            if (mediaNotification != null && mediaNotification.notification != null) {
                lastCreateNotificationReturned = true;
                lastMedia3Notification = mediaNotification.notification;
                lastNotificationDispatchMs = System.currentTimeMillis();
            }
            return mediaNotification;
        }

        @Override
        public boolean handleCustomCommand(@NonNull MediaSession session, @NonNull String action, @NonNull Bundle extras) {
            return delegate.handleCustomCommand(session, action, extras);
        }

        @NonNull
        @Override
        public NotificationChannelInfo getNotificationChannelInfo() {
            return delegate.getNotificationChannelInfo();
        }

        private void sanitizeNotification(@Nullable MediaNotification mediaNotification) {
            if (mediaNotification == null || mediaNotification.notification == null) return;
            Notification n = mediaNotification.notification;
            n.flags |= Notification.FLAG_ONLY_ALERT_ONCE;
            if (shouldKeepForeground(false)) {
                n.flags |= Notification.FLAG_ONGOING_EVENT;
                n.flags &= ~Notification.FLAG_AUTO_CANCEL;
            } else {
                n.flags &= ~Notification.FLAG_ONGOING_EVENT;
            }
        }
    }

    // ==================== ExoPlayer & MediaSession ====================
    private void initExoPlayerAndSession() {
        if (isServiceDestroyed) return;
        if (mediaPlayer != null && mediaSession != null) return;

        if (mediaPlayer == null) {
            boolean unmeteredWifi = isUnmeteredWifi();
            LoadControl loadControl = new DefaultLoadControl.Builder()
                    .setAllocator(new DefaultAllocator(true, C.DEFAULT_BUFFER_SEGMENT_SIZE))
                    .setBufferDurationsMs(
                            unmeteredWifi ? 4000 : 3500,
                            unmeteredWifi ? 30000 : 20000,
                            unmeteredWifi ? 500 : 800,
                            unmeteredWifi ? 1500 : 2500)
                    .setBackBuffer(5000, false)
                    .setPrioritizeTimeOverSizeThresholds(true)
                    .build();

            AudioAttributes audioAttributes = new AudioAttributes.Builder()
                    .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
                    .setUsage(C.USAGE_MEDIA)
                    .build();

            ExoPlayer.Builder builder = new ExoPlayer.Builder(this)
                    .setTrackSelector(new DefaultTrackSelector(this))
                    .setLoadControl(loadControl)
                    .setAudioAttributes(audioAttributes, true)
                    .setHandleAudioBecomingNoisy(true);
            if (mediaSourceFactory != null) builder.setMediaSourceFactory(mediaSourceFactory);

            mediaPlayer = builder.build();
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.WAKE_LOCK) == PackageManager.PERMISSION_GRANTED) {
                try { mediaPlayer.setWakeMode(C.WAKE_MODE_NETWORK); } catch (Throwable ignored) {}
            }
            applyAudioOptimizations();
            mediaPlayer.addListener(new ServicePlayerListener());
        }

        if (mediaSession == null && mediaPlayer != null) {
            try {
                sessionPlayer = new NoxForwardingPlayer(mediaPlayer);
                if (bitmapLoader == null) bitmapLoader = new NoxBitmapLoader(getApplicationContext());
                MediaSession.Builder sessionBuilder = new MediaSession.Builder(this, sessionPlayer)
                        .setCallback(new NoxSessionCallback())
                        .setBitmapLoader(bitmapLoader);

                try {
                    Intent launchIntent = getPackageManager().getLaunchIntentForPackage(getPackageName());
                    if (launchIntent != null) {
                        launchIntent.setAction(Intent.ACTION_MAIN);
                        launchIntent.addCategory(Intent.CATEGORY_LAUNCHER);
                        launchIntent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED);
                        PendingIntent pi = PendingIntent.getActivity(
                                this, 0, launchIntent, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
                        sessionBuilder.setSessionActivity(pi);
                    }
                } catch (Exception ignored) {}

                mediaSession = sessionBuilder.build();
                try { addSession(mediaSession); } catch (Exception ignored) {}
                updateSessionCustomLayout();
            } catch (Throwable ignored) {
                mediaSession = null;
                sessionPlayer = null;
            }
        }
    }

    private ProgressiveMediaSource.Factory createOptimizedMediaSourceFactory(@Nullable DataSource.Factory factory) {
        if (factory == null) return null;
        DefaultExtractorsFactory extractors = new DefaultExtractorsFactory()
                .setConstantBitrateSeekingEnabled(true)
                .setConstantBitrateSeekingAlwaysEnabled(true);
        return new ProgressiveMediaSource.Factory(factory, extractors)
                .setContinueLoadingCheckIntervalBytes(32 * 1024);
    }

    private List<CommandButton> buildCustomLayout() {
        boolean repeatOne = repeatMode == 1;
        CommandButton repeatButton = new CommandButton.Builder()
                .setDisplayName(repeatOne ? "Repeat One" : "Repeat All")
                .setSessionCommand(CMD_TOGGLE_REPEAT)
                .setIconResId(repeatOne
                        ? androidx.media3.session.R.drawable.media3_icon_repeat_one
                        : androidx.media3.session.R.drawable.media3_icon_repeat_all)
                .setEnabled(true)
                .build();
        return Collections.singletonList(repeatButton);
    }

    private void updateSessionCustomLayout() {
        if (mediaSession == null || isServiceDestroyed || isDismissing) return;
        try { mediaSession.setCustomLayout(buildCustomLayout()); } catch (Exception ignored) {}
    }

    private void toggleRepeatMode() {
        setRepeatModeInternal(repeatMode == 1 ? 0 : 1);
    }

    private void setRepeatModeInternal(int mode) {
        repeatMode = mode == 1 ? 1 : 0;
        if (stateManager != null) stateManager.saveRepeatMode(repeatMode);
        updateSessionCustomLayout();
        notifySession(false, true, false, false, false);
        if (isPlayerPlaying()) schedulePrewarmAdjacentSongs();
        sendUIBroadcast();
    }

    private void notifySession(boolean meta, boolean repeat, boolean cmds, boolean pb, boolean item) {
        if (sessionPlayer != null) sessionPlayer.notifySessionState(meta, repeat, cmds, pb, item);
    }

    private void publishTrackState(boolean startImmediately, boolean metaChanged, boolean cmdsChanged, boolean itemChanged) {
        if (!startImmediately) releasePendingForegroundGuard(false);
        savePlaybackState(false);
        notifySession(metaChanged, false, cmdsChanged, true, itemChanged);
        if (startImmediately) ensureMediaNotificationTriggered(true);
        sendUIBroadcast();
    }

    private void publishPausedState(boolean metaChanged, boolean cmdsChanged) {
        savePlaybackState(true);
        releasePendingForegroundGuard(false);
        notifySession(metaChanged, false, cmdsChanged, true, false);
        ensureMediaNotificationTriggered(false);
        sendUIBroadcast();
    }

    private final class NoxForwardingPlayer extends ForwardingPlayer {
        private final CopyOnWriteArraySet<Player.Listener> sessionListeners = new CopyOnWriteArraySet<>();
        private final ConcurrentHashMap<Player.Listener, Player.Listener> guardedMap = new ConcurrentHashMap<>();

        NoxForwardingPlayer(Player player) {
            super(player);
        }

        private boolean shouldSuppressRawEvents() {
            return isSwitchingTrack || isResolvingStream;
        }

        private Commands mergeQueueCommands(@NonNull Commands base) {
            if (!hasSongs()) return base;
            Commands.Builder builder = base.buildUpon();
            for (int cmd : QUEUE_COMMANDS) builder.add(cmd);
            return builder.build();
        }

        private boolean isQueueCommand(int command) {
            for (int cmd : QUEUE_COMMANDS) {
                if (cmd == command) return true;
            }
            return false;
        }

        @Override
        public void addListener(@NonNull Player.Listener listener) {
            if (guardedMap.containsKey(listener)) return;
            Player.Listener guarded = new GuardedPlayerListener(listener);
            if (guardedMap.putIfAbsent(listener, guarded) == null) {
                sessionListeners.add(listener);
                super.addListener(guarded);
            }
        }

        @Override
        public void removeListener(@NonNull Player.Listener listener) {
            sessionListeners.remove(listener);
            Player.Listener guarded = guardedMap.remove(listener);
            super.removeListener(guarded != null ? guarded : listener);
        }

        private final class GuardedPlayerListener implements Player.Listener {
            private final Player.Listener delegate;
            GuardedPlayerListener(Player.Listener delegate) { this.delegate = delegate; }

            @Override public void onEvents(@NonNull Player player, @NonNull Player.Events events) {
                if (!shouldSuppressRawEvents()) delegate.onEvents(NoxForwardingPlayer.this, events);
            }
            @Override public void onAvailableCommandsChanged(@NonNull Commands cmds) {
                if (!shouldSuppressRawEvents()) delegate.onAvailableCommandsChanged(mergeQueueCommands(cmds));
            }
            @Override public void onMediaMetadataChanged(@NonNull MediaMetadata meta) {
                if (!shouldSuppressRawEvents()) delegate.onMediaMetadataChanged(getMediaMetadata());
            }
            @Override public void onRepeatModeChanged(int mode) {
                if (!shouldSuppressRawEvents()) delegate.onRepeatModeChanged(getRepeatMode());
            }
            @Override public void onTimelineChanged(@NonNull Timeline t, int reason) {
                if (!shouldSuppressRawEvents()) delegate.onTimelineChanged(t, reason);
            }
            @Override public void onMediaItemTransition(@Nullable MediaItem item, int reason) {
                if (!shouldSuppressRawEvents()) delegate.onMediaItemTransition(item, reason);
            }
            @Override public void onIsLoadingChanged(boolean loading) {
                if (!shouldSuppressRawEvents()) delegate.onIsLoadingChanged(loading);
            }
            @Override public void onPlaybackStateChanged(int state) {
                if (!shouldSuppressRawEvents()) delegate.onPlaybackStateChanged(state);
            }
            @Override public void onPlayWhenReadyChanged(boolean pwr, int reason) {
                if (!shouldSuppressRawEvents()) delegate.onPlayWhenReadyChanged(pwr, reason);
            }
            @Override public void onPlaybackSuppressionReasonChanged(int reason) {
                if (!shouldSuppressRawEvents()) delegate.onPlaybackSuppressionReasonChanged(reason);
            }
            @Override public void onIsPlayingChanged(boolean playing) {
                if (!shouldSuppressRawEvents()) delegate.onIsPlayingChanged(playing);
            }
            @Override public void onShuffleModeEnabledChanged(boolean enabled) {
                if (!shouldSuppressRawEvents()) delegate.onShuffleModeEnabledChanged(enabled);
            }
            @Override public void onPlayerError(@NonNull PlaybackException error) {
                if (!shouldSuppressRawEvents()) delegate.onPlayerError(error);
            }
            @Override public void onPlayerErrorChanged(@Nullable PlaybackException error) {
                if (!shouldSuppressRawEvents()) delegate.onPlayerErrorChanged(error);
            }
            @Override public void onPositionDiscontinuity(@NonNull PositionInfo oldPos, @NonNull PositionInfo newPos, int reason) {
                if (!shouldSuppressRawEvents()) delegate.onPositionDiscontinuity(oldPos, newPos, reason);
            }
            @Override public void onPlaybackParametersChanged(@NonNull PlaybackParameters params) {
                if (!shouldSuppressRawEvents()) delegate.onPlaybackParametersChanged(params);
            }
        }

        void notifySessionState(boolean metaChanged, boolean repeatChanged, boolean cmdsChanged, boolean pbChanged, boolean itemChanged) {
            runOnMain(() -> {
                if (isServiceDestroyed || isDismissing || sessionListeners.isEmpty()) return;
                try {
                    FlagSet.Builder flags = new FlagSet.Builder();
                    if (itemChanged) {
                        flags.add(Player.EVENT_TIMELINE_CHANGED);
                        flags.add(Player.EVENT_MEDIA_ITEM_TRANSITION);
                    }
                    if (metaChanged) flags.add(Player.EVENT_MEDIA_METADATA_CHANGED);
                    if (repeatChanged) flags.add(Player.EVENT_REPEAT_MODE_CHANGED);
                    if (cmdsChanged) flags.add(Player.EVENT_AVAILABLE_COMMANDS_CHANGED);
                    if (pbChanged) {
                        flags.add(Player.EVENT_PLAYBACK_STATE_CHANGED);
                        flags.add(Player.EVENT_PLAY_WHEN_READY_CHANGED);
                        flags.add(Player.EVENT_IS_LOADING_CHANGED);
                        flags.add(Player.EVENT_IS_PLAYING_CHANGED);
                        flags.add(Player.EVENT_PLAYER_ERROR);
                    }
                    Player.Events events = new Player.Events(flags.build());
                    Timeline timeline = getCurrentTimeline();
                    MediaItem currentItem = getCurrentMediaItem();
                    MediaMetadata meta = getMediaMetadata();
                    int mode = getRepeatMode();
                    Commands cmds = getAvailableCommands();
                    int pbState = getPlaybackState();
                    boolean pwr = getPlayWhenReady();
                    boolean loading = isLoading();
                    boolean playing = isPlaying();
                    PlaybackException err = getPlayerError();

                    for (Player.Listener l : sessionListeners) {
                        try {
                            if (itemChanged) {
                                l.onTimelineChanged(timeline, Player.TIMELINE_CHANGE_REASON_PLAYLIST_CHANGED);
                                l.onMediaItemTransition(currentItem, Player.MEDIA_ITEM_TRANSITION_REASON_PLAYLIST_CHANGED);
                            }
                            if (metaChanged) l.onMediaMetadataChanged(meta);
                            if (repeatChanged) l.onRepeatModeChanged(mode);
                            if (cmdsChanged) l.onAvailableCommandsChanged(cmds);
                            if (pbChanged) {
                                l.onPlayerErrorChanged(err);
                                l.onPlaybackStateChanged(pbState);
                                l.onPlayWhenReadyChanged(pwr, Player.PLAY_WHEN_READY_CHANGE_REASON_USER_REQUEST);
                                l.onIsLoadingChanged(loading);
                                l.onIsPlayingChanged(playing);
                            }
                            l.onEvents(NoxForwardingPlayer.this, events);
                        } catch (Exception ignored) {}
                    }
                } catch (Exception ignored) {}
            });
        }

        @NonNull @Override public Commands getAvailableCommands() { return mergeQueueCommands(super.getAvailableCommands()); }
        @Override public boolean isCommandAvailable(int cmd) { return isQueueCommand(cmd) ? hasSongs() : super.isCommandAvailable(cmd); }
        @NonNull @Override public MediaMetadata getMediaMetadata() {
            return (currentMediaMetadata != null && currentMediaMetadata != MediaMetadata.EMPTY)
                    ? currentMediaMetadata : super.getMediaMetadata();
        }
        @Override public int getPlaybackState() { return (isResolvingStream && isBuffering) ? Player.STATE_BUFFERING : super.getPlaybackState(); }
        @Override public boolean getPlayWhenReady() { return (isResolvingStream && isBuffering) || super.getPlayWhenReady(); }
        @Override public boolean isPlaying() { return !(isResolvingStream && isBuffering) && super.isPlaying(); }
        @Override public boolean isLoading() { return (isResolvingStream && isBuffering) || super.isLoading(); }
        @Nullable @Override public PlaybackException getPlayerError() { return (isResolvingStream && isBuffering) ? null : super.getPlayerError(); }
        @Override public void play() { resumePlayback(); }
        @Override public void pause() { pausePlaybackSafely(); }
        @Override public void stop() { stopSongInternal(false); }
        @Override public void seekTo(long posMs) { MusicService.this.seekTo(posMs); }
        @Override public void seekTo(int idx, long posMs) { MusicService.this.seekTo(posMs); }
        @Override public void seekToNext() { retryCountForCurrentTrack = 0; playNext(); }
        @Override public void seekToNextMediaItem() { retryCountForCurrentTrack = 0; playNext(); }
        @Override public void seekToPrevious() { retryCountForCurrentTrack = 0; playPrevious(); }
        @Override public void seekToPreviousMediaItem() { retryCountForCurrentTrack = 0; playPrevious(); }
        @Override public boolean hasNextMediaItem() { return hasSongs(); }
        @Override public boolean hasPreviousMediaItem() { return hasSongs(); }
        @Override public int getNextMediaItemIndex() {
            return (hasSongs() && !super.getCurrentTimeline().isEmpty()) ? 0 : C.INDEX_UNSET;
        }
        @Override public int getPreviousMediaItemIndex() {
            return (hasSongs() && !super.getCurrentTimeline().isEmpty()) ? 0 : C.INDEX_UNSET;
        }
        @Override public long getDuration() { long d = getSafeDuration(); return d > 0L ? d : C.TIME_UNSET; }
        @Override public long getCurrentPosition() { return getLivePosition(); }
        @Override public int getRepeatMode() { return repeatMode == 1 ? Player.REPEAT_MODE_ONE : Player.REPEAT_MODE_ALL; }
        @Override public void setRepeatMode(int mode) { setRepeatModeInternal(mode == Player.REPEAT_MODE_ONE ? 1 : 0); }
    }

    private final class NoxSessionCallback implements MediaSession.Callback {
        @NonNull
        @Override
        public MediaSession.ConnectionResult onConnect(@NonNull MediaSession session, @NonNull MediaSession.ControllerInfo controller) {
            MediaSession.ConnectionResult result = MediaSession.Callback.super.onConnect(session, controller);
            return MediaSession.ConnectionResult.accept(
                    result.availableSessionCommands.buildUpon().add(CMD_TOGGLE_REPEAT).build(),
                    result.availablePlayerCommands);
        }

        @NonNull
        @Override
        public ListenableFuture<SessionResult> onCustomCommand(
                @NonNull MediaSession session, @NonNull MediaSession.ControllerInfo controller,
                @NonNull SessionCommand customCommand, @NonNull Bundle args) {
            if (ACTION_TOGGLE_REPEAT.equals(customCommand.customAction)) {
                toggleRepeatMode();
                return Futures.immediateFuture(new SessionResult(SessionResult.RESULT_SUCCESS));
            }
            return MediaSession.Callback.super.onCustomCommand(session, controller, customCommand, args);
        }

        @NonNull
        @Override
        public ListenableFuture<MediaSession.MediaItemsWithStartPosition> onPlaybackResumption(
                @NonNull MediaSession session, @NonNull MediaSession.ControllerInfo controller) {
            if (!hasSongs()) {
                restoreQueueAndState(MusicService.this, stateManager, true);
                applyRestoredMetadata();
            }
            final HashMap<String, Object> song = getSongAt(currentIndex);
            if (isServiceDestroyed || isDismissing || song == null || !isValidSong(song) || isBlockedByNoNetwork(song)) {
                return Futures.immediateFailedFuture(new IllegalStateException("No track available to resume"));
            }
            final HashMap<String, Object> songCopy = safeCopyMap(song);
            if (songCopy == null) {
                return Futures.immediateFailedFuture(new IllegalStateException("Track snapshot unavailable"));
            }

            final SettableFuture<MediaSession.MediaItemsWithStartPosition> future = SettableFuture.create();
            final int gen = playbackGeneration.get();
            final long startPos = Math.max(0L, lastSavedPosition);
            currentMediaMetadata = buildMediaMetadata(songCopy);
            lastNotifiedTrackKey = buildTrackKey(songCopy);

            boolean scheduled = executeSafely(audioExecutor, () -> {
                try {
                    if (isServiceDestroyed || isDismissing || gen != playbackGeneration.get()) {
                        future.setException(new IllegalStateException("Resumption superseded"));
                        return;
                    }
                    try { OnlineMusicManager.enrichSongFromCache(songCopy); } catch (Throwable ignored) {}
                    String playable = resolvePlayablePath(songCopy);
                    if (playable.isEmpty()) {
                        future.setException(new IllegalStateException("Unresolvable audio path"));
                        return;
                    }
                    if (isServiceDestroyed || isDismissing || gen != playbackGeneration.get()) {
                        future.setException(new IllegalStateException("Resumption superseded"));
                        return;
                    }
                    MediaMetadata enriched = buildMediaMetadata(songCopy);
                    currentMediaMetadata = enriched;
                    lastNotifiedTrackKey = buildTrackKey(songCopy);
                    future.set(new MediaSession.MediaItemsWithStartPosition(
                            Collections.singletonList(buildMediaItem(playable, enriched)), 0, startPos));
                } catch (Throwable t) {
                    future.setException(t);
                }
            });
            if (!scheduled) future.setException(new IllegalStateException("Service shutting down"));
            return future;
        }
    }

    private final class ServicePlayerListener implements Player.Listener {
        @Override
        public void onPlaybackStateChanged(int state) {
            if (isServiceDestroyed || isDismissing || isSwitchingTrack || isResolvingStream) return;
            try {
                boolean playWhenReady = mediaPlayer != null && mediaPlayer.getPlayWhenReady();
                if (state == Player.STATE_BUFFERING) {
                    isBuffering = playWhenReady;
                    if (playWhenReady) {
                        captureCurrentPositionIfValid();
                        savePlaybackState(false);
                        pauseBackgroundTrackers();
                    }
                } else if (state == Player.STATE_READY) {
                    isBuffering = false;
                    retryCountForCurrentTrack = 0;
                    cancelCallback(pendingRetryRunnable);
                    pendingRetryRunnable = null;
                    if (!isTrackReadyHandled) {
                        isTrackReadyHandled = true;
                        applyAudioOptimizations();
                    }
                    if (playWhenReady) onActivePlaybackStarted();
                    else pauseBackgroundTrackers();
                } else if (state == Player.STATE_ENDED) {
                    isBuffering = false;
                    pauseBackgroundTrackers();
                    lastSavedPosition = 0L;
                    if (isPendingStopForFinishSong) {
                        isPendingStopForFinishSong = false;
                        stopSongAndReset();
                    } else if (repeatMode == 1) {
                        playSong(currentIndex, true);
                    } else {
                        playNext();
                    }
                    return;
                } else {
                    periodicSaveRunnable = cancelCallback(periodicSaveRunnable);
                }
                sendUIBroadcast();
            } catch (Exception ignored) {}
        }

        @Override
        public void onIsPlayingChanged(boolean isPlaying) {
            if (isServiceDestroyed || isDismissing || isSwitchingTrack || isResolvingStream) return;
            if (isPlaying) {
                startPeriodicPositionSave();
            } else {
                periodicSaveRunnable = cancelCallback(periodicSaveRunnable);
                captureCurrentPositionIfValid();
                savePlaybackState(false);
            }
            sendUIBroadcast();
        }

        @Override
        public void onPlayWhenReadyChanged(boolean playWhenReady, int reason) {
            if (isServiceDestroyed || isDismissing || isSwitchingTrack || isResolvingStream || mediaPlayer == null) return;
            int state = mediaPlayer.getPlaybackState();
            if (playWhenReady) {
                if (state == Player.STATE_BUFFERING) isBuffering = true;
                else if (state == Player.STATE_READY) {
                    isBuffering = false;
                    onActivePlaybackStarted();
                }
            } else {
                isBuffering = false;
                pauseBackgroundTrackers();
                if (pendingSeekRunnable == null && state != Player.STATE_IDLE) lastSavedPosition = getSafeCurrentPosition();
                savePlaybackState(true);
            }
            sendUIBroadcast();
        }

        @Override
        public void onPlaybackSuppressionReasonChanged(int reason) {
            if (!isServiceDestroyed && !isDismissing && !isSwitchingTrack && !isResolvingStream) sendUIBroadcast();
        }

        @Override
        public void onPositionDiscontinuity(@NonNull Player.PositionInfo oldPos, @NonNull Player.PositionInfo newPos, int reason) {
            if (isServiceDestroyed || isDismissing || isSwitchingTrack || isResolvingStream) return;
            if (reason == Player.DISCONTINUITY_REASON_SEEK
                    || reason == Player.DISCONTINUITY_REASON_SEEK_ADJUSTMENT
                    || reason == Player.DISCONTINUITY_REASON_INTERNAL) {
                if (pendingSeekRunnable == null && mediaPlayer != null) lastSavedPosition = getSafeCurrentPosition();
                savePlaybackState(false);
                sendUIBroadcast();
            }
        }

        @Override
        public void onPlayerError(@NonNull PlaybackException error) {
            if (isServiceDestroyed || isDismissing) return;
            isBuffering = false;
            isResolvingStream = false;
            cancelPlaybackCallbacks();
            captureCurrentPositionIfValid();

            HashMap<String, Object> failedSong = getSongAt(currentIndex);
            if (failedSong != null) {
                boolean onlineSong = isOnlineSong(failedSong);
                if (!onlineSong && !isValidSong(failedSong)) {
                    handleActiveLocalFileDeleted(getRawAudioPath(failedSong));
                    return;
                }
                if (onlineSong) {
                    if (!isNetworkAvailable()) {
                        pauseOnRecoverableError();
                        return;
                    }
                    boolean badHttp = error.errorCode == PlaybackException.ERROR_CODE_IO_BAD_HTTP_STATUS;
                    boolean netErr = isNetworkError(error);
                    String vId = extractVideoId(failedSong);

                    if ((badHttp || !netErr) && !vId.isEmpty() && retryCountForCurrentTrack < 1) {
                        retryCountForCurrentTrack++;
                        invalidateOnlineUrl(vId);
                        scheduleRetry(playbackGeneration.get(), RETRY_DELAY_URL_REFRESH_MS);
                        return;
                    }
                    if (netErr && retryCountForCurrentTrack < MAX_NETWORK_RETRIES) {
                        retryCountForCurrentTrack++;
                        scheduleRetry(playbackGeneration.get(),
                                retryCountForCurrentTrack == 1 ? RETRY_DELAY_FIRST_MS : RETRY_DELAY_SECOND_MS);
                        return;
                    }
                    if (netErr || lastSavedPosition > 0L) {
                        pauseOnRecoverableError();
                        return;
                    }
                }
            }
            stopSongAndReset();
        }
    }

    // ==================== Playback Control ====================
    private void handleDismissAndReset() {
        Notification cached = lastMedia3Notification;
        boolean wasAwaiting = awaitingForegroundPromotion && !isForegroundActive;
        isDismissing = true;
        isServiceRunning = false;
        isNotificationSuppressedByStop = true;
        isPendingStopForFinishSong = false;
        isBuffering = false;
        isResolvingStream = false;
        currentMediaMetadata = MediaMetadata.EMPTY;
        lastPersistedIndex = -1;
        lastPersistedPosition = -1L;
        isSongListDirty = false;
        playbackGeneration.incrementAndGet();

        cancelAllPendingWork();
        clearSavedState(this);

        if (wasAwaiting) {
            Notification fgNotif = cached != null ? cached : buildFallbackNotification();
            if (fgNotif != null) startForegroundWithNotification(fgNotif);
        }
        resetNotificationState(true);
        clearNotificationNow();
        sendUIBroadcast();

        isServiceDestroyed = true;
        releaseResources();
        stopSelf();
    }

    private void playSong(int index, boolean startImmediately) {
        if (isServiceDestroyed || isDismissing) return;
        isNotificationSuppressedByStop = false;
        stopActiveFileObserver();
        cancelPlaybackCallbacks();
        isResolvingStream = false;

        if (!hasSongs()) {
            resetQueueAndStop();
            return;
        }
        final HashMap<String, Object> song = getSongAt(index);
        if (song == null) {
            if (index >= 0 && index < songList.size()) removeInvalidTrackAt(index, startImmediately, true);
            else resetQueueAndStop();
            return;
        }

        try { OnlineMusicManager.enrichSongFromCache(song); } catch (Exception ignored) {}
        if (!isValidSong(song)) {
            removeInvalidTrackAt(index, startImmediately, false);
            return;
        }

        final MediaMetadata metadata = buildMediaMetadata(song);
        currentMediaMetadata = metadata;
        String newTrackKey = buildTrackKey(song);
        boolean metaChanged = !newTrackKey.equals(lastNotifiedTrackKey);
        if (metaChanged) {
            lastMedia3Notification = null;
            lastNotificationDispatchMs = 0L;
        }
        boolean hasQueue = hasSongs();
        boolean cmdsChanged = hasQueue != lastNotifiedHasQueue;
        lastNotifiedTrackKey = newTrackKey;
        lastNotifiedHasQueue = hasQueue;

        if (isBlockedByNoNetwork(song)) {
            isBuffering = false;
            publishPausedState(metaChanged, cmdsChanged);
            return;
        }

        if (playbackHelper != null) {
            try { playbackHelper.cancelActivePrewarm(); } catch (Exception ignored) {}
        }
        if (mediaPlayer == null) initExoPlayerAndSession();
        if (mediaPlayer == null) {
            stopSongAndReset();
            return;
        }

        final int gen = playbackGeneration.incrementAndGet();
        final long startPos = lastSavedPosition;
        final String rawPath = getRawAudioPath(song);
        hasReportedHistory = false;
        hasPrewarmedCurrentTrack = false;
        isTrackReadyHandled = false;

        if (!rawPath.startsWith("http")) {
            isBuffering = startImmediately;
            isSwitchingTrack = true;
            try {
                startActiveFileObserver(rawPath, gen);
                preparePlayer(mediaPlayer, rawPath, metadata, startPos, startImmediately);
            } catch (Exception e) {
                isSwitchingTrack = false;
                stopSongAndReset();
                return;
            } finally {
                isSwitchingTrack = false;
            }
            publishTrackState(startImmediately, true, true, true);
            return;
        }

        final HashMap<String, Object> songSnapshot = safeCopyMap(song);
        if (songSnapshot == null) {
            handleAsyncPlayFailure();
            return;
        }

        isSwitchingTrack = true;
        isBuffering = startImmediately;
        isResolvingStream = true;
        try { mediaPlayer.setPlayWhenReady(false); } catch (Exception ignored) {}
        finally { isSwitchingTrack = false; }
        publishTrackState(startImmediately, metaChanged, cmdsChanged, false);

        boolean scheduled = executeSafely(audioExecutor, () -> {
            if (isServiceDestroyed || isDismissing || gen != playbackGeneration.get()) return;
            final String playable = resolvePlayablePath(songSnapshot);
            MAIN_HANDLER.post(() -> {
                if (isServiceDestroyed || isDismissing || gen != playbackGeneration.get()) return;
                if (mediaPlayer == null || playable.isEmpty()) {
                    handleAsyncPlayFailure();
                    return;
                }
                isSwitchingTrack = true;
                try {
                    preparePlayer(mediaPlayer, playable, metadata, startPos, startImmediately);
                } catch (Exception e) {
                    handleAsyncPlayFailure();
                    return;
                } finally {
                    isResolvingStream = false;
                    isSwitchingTrack = false;
                }
                notifySession(true, false, true, true, true);
                if (startImmediately) ensureMediaNotificationTriggered(true);
                sendUIBroadcast();
            });
        });

        if (!scheduled) {
            isResolvingStream = false;
            isBuffering = false;
            releasePendingForegroundGuard(false);
            notifySession(false, false, cmdsChanged, true, false);
            sendUIBroadcast();
        }
    }

    private String resolvePlayablePath(@NonNull HashMap<String, Object> song) {
        String rawPath = getRawAudioPath(song);
        if (playbackHelper != null && rawPath.startsWith("http")) {
            try {
                String resolved = playbackHelper.getPlayablePath(song);
                return resolved != null ? resolved : "";
            } catch (Throwable ignored) {
                return "";
            }
        }
        return rawPath;
    }

    private void preparePlayer(@NonNull ExoPlayer player, @NonNull String playable, @NonNull MediaMetadata metadata,
                               long startPos, boolean startImmediately) {
        applyAudioOptimizations();
        player.setMediaItem(buildMediaItem(playable, metadata), startPos > 0L ? startPos : C.TIME_UNSET);
        player.setPlayWhenReady(startImmediately);
        player.prepare();
    }

    private void handleAsyncPlayFailure() {
        isResolvingStream = false;
        isSwitchingTrack = false;
        if (lastSavedPosition > 0L || !isNetworkAvailable()) pauseOnRecoverableError();
        else stopSongAndReset();
    }

    private void removeInvalidTrackAt(int index, boolean startImmediately, boolean clampToLast) {
        if (index >= 0 && index < songList.size()) songList.remove(index);
        isSongListDirty = true;
        saveSongList(false);
        if (songList.isEmpty()) {
            resetQueueAndStop();
            return;
        }
        currentIndex = clampToLast ? Math.min(index, songList.size() - 1) : (index >= songList.size() ? 0 : index);
        if (repeatMode != 1) advanceToNextAvailableTrack(startImmediately);
        else stopSongAndReset();
    }

    private void resetQueueAndStop() {
        currentIndex = -1;
        clearSavedPlaybackState();
        stopSongAndReset();
    }

    private void scheduleRetry(int gen, long delayMs) {
        pendingRetryRunnable = cancelCallback(pendingRetryRunnable);
        isBuffering = true;
        sendUIBroadcast();
        notifySession(false, false, false, true, false);
        pendingRetryRunnable = () -> {
            pendingRetryRunnable = null;
            if (isServiceDestroyed || isDismissing || gen != playbackGeneration.get()) return;
            if (!isNetworkAvailable()) pauseOnRecoverableError();
            else playSong(currentIndex, true);
        };
        MAIN_HANDLER.postDelayed(pendingRetryRunnable, delayMs);
    }

    public void seekTo(long posMs) {
        if (isServiceDestroyed || isDismissing) return;
        final long targetPos = Math.max(0L, posMs);
        lastSavedPosition = targetPos;
        sendUIBroadcast();

        ExoPlayer player = mediaPlayer;
        if (player == null || isResolvingStream) {
            savePlaybackState(false);
            return;
        }

        long now = System.currentTimeMillis();
        pendingSeekRunnable = cancelCallback(pendingSeekRunnable);
        if (now - lastSeekDispatchTimeMs >= SEEK_COALESCE_WINDOW_MS) {
            lastSeekDispatchTimeMs = now;
            try { player.seekTo(targetPos); } catch (Exception ignored) {}
            savePlaybackState(false);
        } else {
            final int gen = playbackGeneration.get();
            pendingSeekRunnable = () -> {
                pendingSeekRunnable = null;
                if (isServiceDestroyed || isDismissing || gen != playbackGeneration.get() || mediaPlayer == null || isResolvingStream) return;
                lastSeekDispatchTimeMs = System.currentTimeMillis();
                try { mediaPlayer.seekTo(targetPos); } catch (Exception ignored) {}
                savePlaybackState(false);
            };
            MAIN_HANDLER.postDelayed(pendingSeekRunnable, SEEK_COALESCE_WINDOW_MS);
        }
    }

    private void pausePlaybackSafely() {
        if (isServiceDestroyed || isDismissing) return;
        pauseBackgroundTrackers();
        pendingRetryRunnable = cancelCallback(pendingRetryRunnable);

        if (isResolvingStream) {
            playbackGeneration.incrementAndGet();
            isResolvingStream = false;
            isBuffering = false;
            publishPausedState(false, true);
            return;
        }

        ExoPlayer player = mediaPlayer;
        if (player == null) {
            isBuffering = false;
            savePlaybackState(true);
            releasePendingForegroundGuard(false);
            sendUIBroadcast();
            return;
        }
        try {
            if (pendingSeekRunnable == null && player.getPlaybackState() != Player.STATE_IDLE) {
                lastSavedPosition = getSafeCurrentPosition();
            }
            isBuffering = false;
            player.setPlayWhenReady(false);
            savePlaybackState(true);
        } catch (Exception ignored) {}
        releasePendingForegroundGuard(false);
        ensureMediaNotificationTriggered(false);
        sendUIBroadcast();
    }

    private void resumePlayback() {
        if (isServiceDestroyed || isDismissing || (isResolvingStream && isBuffering)) return;
        isNotificationSuppressedByStop = false;
        retryCountForCurrentTrack = 0;
        pendingRetryRunnable = cancelCallback(pendingRetryRunnable);

        ensureSongListRestored(this);
        if (currentIndex == -1 && hasSongs()) restoreLastPlaybackState();

        ExoPlayer player = mediaPlayer;
        try {
            if (player == null || player.getPlaybackState() == Player.STATE_IDLE) {
                if (currentIndex != -1 && hasSongs()) playSong(currentIndex, true);
                else {
                    isBuffering = false;
                    releasePendingForegroundGuard(true);
                    sendUIBroadcast();
                }
                return;
            }
            HashMap<String, Object> song = getSongAt(currentIndex);
            if (song != null) {
                if (!isOnlineSong(song) && !isValidSong(song)) {
                    handleActiveLocalFileDeleted(getRawAudioPath(song));
                    return;
                }
                if (isBlockedByNoNetwork(song)) {
                    isBuffering = false;
                    releasePendingForegroundGuard(false);
                    sendUIBroadcast();
                    return;
                }
            }
            if (player.getPlaybackState() == Player.STATE_ENDED) {
                player.seekTo(0L);
                lastSavedPosition = 0L;
                hasReportedHistory = false;
            }
            applyAudioOptimizations();
            player.setPlayWhenReady(true);
            ensureMediaNotificationTriggered(true);
        } catch (Exception ignored) {
            isBuffering = false;
            releasePendingForegroundGuard(false);
            sendUIBroadcast();
        }
    }

    private void togglePlayPause() {
        if (isServiceDestroyed || isDismissing) return;
        isNotificationSuppressedByStop = false;
        if (isResolvingStream && isBuffering) {
            pausePlaybackSafely();
            return;
        }
        if (mediaPlayer != null && mediaPlayer.getPlaybackState() != Player.STATE_IDLE && mediaPlayer.getPlayWhenReady()) {
            pausePlaybackSafely();
        } else {
            resumePlayback();
        }
    }

    private void playNext() { skipTrack(1); }
    private void playPrevious() { skipTrack(-1); }

    private void skipTrack(int step) {
        if (isServiceDestroyed || isDismissing) return;
        isNotificationSuppressedByStop = false;
        ensureSongListRestored(this);
        if (!hasSongs()) {
            releasePendingForegroundGuard(true);
            sendUIBroadcast();
            return;
        }
        int size = songList.size();
        int baseIndex = (currentIndex < 0 || currentIndex >= size) ? (step > 0 ? -1 : 0) : currentIndex;
        int candidateIdx = findAvailableTrackIndex(baseIndex, step, 1);
        if (candidateIdx == -1) {
            stopSongAndReset();
            return;
        }
        if (size == 1 && candidateIdx == currentIndex && mediaPlayer != null
                && mediaPlayer.getPlaybackState() != Player.STATE_IDLE && mediaPlayer.getPlayerError() == null) {
            lastSavedPosition = 0L;
            hasReportedHistory = false;
            retryCountForCurrentTrack = 0;
            pendingRetryRunnable = cancelCallback(pendingRetryRunnable);
            try {
                applyAudioOptimizations();
                mediaPlayer.seekTo(0L);
                mediaPlayer.setPlayWhenReady(true);
                publishTrackState(true, false, false, false);
                return;
            } catch (Exception ignored) {}
        }
        currentIndex = candidateIdx;
        lastSavedPosition = 0L;
        playSong(currentIndex, true);
    }

    private int findAvailableTrackIndex(int startIdx, int step, int firstOffset) {
        int size = songList.size();
        for (int i = 0; i < size; i++) {
            int idx = (startIdx + step * (i + firstOffset)) % size;
            if (idx < 0) idx += size;
            HashMap<String, Object> candidate = getSongAt(idx);
            if (candidate == null) continue;
            try { OnlineMusicManager.enrichSongFromCache(candidate); } catch (Exception ignored) {}
            if (isValidSong(candidate) && !isBlockedByNoNetwork(candidate)) return idx;
        }
        return -1;
    }

    private void pauseOnRecoverableError() {
        playbackGeneration.incrementAndGet();
        cancelPlaybackCallbacks();
        isResolvingStream = false;
        isBuffering = false;
        isTrackReadyHandled = false;
        retryCountForCurrentTrack = 0;
        if (mediaPlayer != null) {
            isSwitchingTrack = true;
            try { mediaPlayer.setPlayWhenReady(false); } catch (Exception ignored) {}
            finally { isSwitchingTrack = false; }
        }
        if (!isServiceDestroyed && !isDismissing) publishPausedState(false, false);
    }

    private void stopSongAndReset() { stopSongInternal(true); }

    private void stopSongInternal(boolean resetPosition) {
        if (!resetPosition && !isResolvingStream && mediaPlayer != null) {
            try {
                if (mediaPlayer.getPlaybackState() == Player.STATE_ENDED) lastSavedPosition = 0L;
                else if (pendingSeekRunnable == null && mediaPlayer.getPlaybackState() != Player.STATE_IDLE) captureCurrentPositionIfValid();
            } catch (Exception ignored) {}
        }
        if (!resetPosition) isNotificationSuppressedByStop = true;
        lastNotifiedTrackKey = "";
        lastNotificationDispatchMs = 0L;
        playbackGeneration.incrementAndGet();
        stopActiveFileObserver();
        cancelPlaybackCallbacks();
        isResolvingStream = false;
        isBuffering = false;
        isTrackReadyHandled = false;
        retryCountForCurrentTrack = 0;
        if (resetPosition) lastSavedPosition = 0L;

        if (mediaPlayer != null) {
            isSwitchingTrack = true;
            try {
                mediaPlayer.setPlayWhenReady(false);
                mediaPlayer.stop();
                mediaPlayer.clearMediaItems();
            } catch (Exception ignored) {}
            finally { isSwitchingTrack = false; }
        }
        if (!isServiceDestroyed && !isDismissing) {
            savePlaybackState(true);
            releasePendingForegroundGuard(true);
            if (resetPosition) lastMedia3Notification = null;
            notifySession(false, false, true, true, true);
            if (!resetPosition) clearNotificationNow();
            sendUIBroadcast();
        }
    }

    // ==================== Audio, Favorites & UI Broadcast ====================
    public void applyAudioOptimizations() {
        if (mediaPlayer == null || isServiceDestroyed || isDismissing) return;
        float speed = isSlowedSongEnabled() ? 0.97f : 1.0f;
        try { mediaPlayer.setPlaybackParameters(new PlaybackParameters(speed, speed)); } catch (Exception ignored) {}
    }

    public void refreshNotificationAndUI() {
        if (isServiceDestroyed || isDismissing) return;
        updateSessionCustomLayout();
        notifySession(true, true, true, false, false);
        ensureMediaNotificationTriggered(shouldKeepForeground(false));
        sendUIBroadcast();
    }

    private boolean isSlowedSongEnabled() {
        try {
            MMKV prefs = NoxVault.prefs(getApplicationContext());
            if (prefs == null) return false;
            if (!isSlowedPrefMigrated) {
                if (!prefs.decodeBool(KEY_MIGRATED_SLOWED, false)) {
                    try {
                        SharedPreferences old = getApplicationContext().getSharedPreferences(LEGACY_PREF_NAME, MODE_PRIVATE);
                        if (old != null && old.contains(KEY_SLOWED_SONG)) {
                            prefs.encode(KEY_SLOWED_SONG, old.getBoolean(KEY_SLOWED_SONG, false));
                            old.edit().remove(KEY_SLOWED_SONG).apply();
                        }
                    } catch (Throwable ignored) {}
                    prefs.encode(KEY_MIGRATED_SLOWED, true);
                }
                isSlowedPrefMigrated = true;
            }
            return prefs.decodeBool(KEY_SLOWED_SONG, false);
        } catch (Throwable ignored) {
            return false;
        }
    }

    private void toggleFavoriteState() {
        if (isServiceDestroyed || isDismissing) return;
        final HashMap<String, Object> song = getSongAt(currentIndex);
        if (song == null) return;
        final String vId = extractVideoId(song);
        if (vId.isEmpty()) return;

        final boolean currentLiked;
        try {
            currentLiked = Boolean.TRUE.equals(song.get("is_liked")) || YouTubeAccountManager.isSongLiked(this, vId);
        } catch (Exception ignored) {
            return;
        }
        boolean targetLiked = !currentLiked;
        song.put("is_liked", targetLiked);
        try { YouTubeAccountManager.markSongLiked(this, vId, targetLiked); } catch (Exception ignored) {}
        isSongListDirty = true;
        saveSongList(false);
        sendUIBroadcast();

        try {
            if (YouTubeAccountManager.isLoggedIn(this)) {
                YouTubeAccountManager.rateSong(this, song, targetLiked, new YouTubeAccountManager.OnInnerTubeResponseListener() {
                    @Override public void onSuccess(JSONObject r) {
                        if (!isServiceDestroyed && !isDismissing) sendUIBroadcast();
                    }
                    @Override public void onError(int c, String e) {
                        song.put("is_liked", currentLiked);
                        try { YouTubeAccountManager.markSongLiked(MusicService.this, vId, currentLiked); } catch (Exception ignored) {}
                        isSongListDirty = true;
                        saveSongList(false);
                        if (!isServiceDestroyed && !isDismissing) sendUIBroadcast();
                    }
                });
            }
        } catch (Exception ignored) {}
    }

    private void invalidateOnlineUrl(String videoId) {
        try {
            if (playbackHelper != null) playbackHelper.invalidateResolvedUrl(videoId);
            OnlineMusicManager.invalidateStreamCache(videoId);
        } catch (Exception ignored) {}
    }

    private MediaItem buildMediaItem(String playable, MediaMetadata metadata) {
        if (playbackHelper != null) return playbackHelper.buildMediaItem(playable, metadata);
        Uri uri = (playable.startsWith("http") || playable.startsWith("content://") || playable.startsWith("file://"))
                ? Uri.parse(playable) : Uri.fromFile(new File(playable));
        return new MediaItem.Builder().setUri(uri).setMediaId(playable).setMediaMetadata(metadata).build();
    }

    private void sendUIBroadcast() {
        try {
            boolean active = !isServiceDestroyed && !isDismissing;
            boolean bufferingNow = active && isPlayerBuffering();
            Intent intent = new Intent(ACTION_UPDATE_PLAYER_UI).setPackage(getPackageName())
                    .putExtra("is_playing", active && isPlayerPlaying())
                    .putExtra("is_buffering", bufferingNow)
                    .putExtra("is_loading", bufferingNow)
                    .putExtra("repeat_mode", repeatMode)
                    .putExtra("position", isDismissing ? 0L : getLivePosition())
                    .putExtra("duration", isDismissing ? 0L : getSafeDuration())
                    .putExtra("index", isDismissing ? -1 : currentIndex);

            HashMap<String, Object> song = isDismissing ? null : getSongAt(currentIndex);
            if (song != null) {
                String vId = extractVideoId(song);
                boolean liked = Boolean.TRUE.equals(song.get("is_liked"));
                if (!liked && !vId.isEmpty()) {
                    try { liked = YouTubeAccountManager.isSongLiked(this, vId); } catch (Exception ignored) {}
                    if (liked) song.put("is_liked", true);
                }
                intent.putExtra("title", optString(song.get("title"), ""))
                        .putExtra("artist", optString(song.get("artist"), ""))
                        .putExtra("artwork_url", optString(song.get("artwork_url"), ""))
                        .putExtra("videoId", vId)
                        .putExtra("path", getRawAudioPath(song))
                        .putExtra("is_liked", liked);
            }
            sendBroadcast(intent);
        } catch (Exception ignored) {}
    }

    // ==================== Artwork Pipeline ====================
    private interface SampledBitmapDecoder {
        @Nullable Bitmap decode(@NonNull BitmapFactory.Options opts);
    }

    private static MediaMetadata buildMediaMetadata(@Nullable HashMap<String, Object> song) {
        MediaMetadata.Builder meta = new MediaMetadata.Builder();
        if (song == null) return meta.build();
        meta.setTitle(optString(song.get("title"), "Unknown Title"))
                .setArtist(optString(song.get("artist"), "Unknown Artist"))
                .setIsPlayable(true);
        String album = optString(song.get("album"), "");
        if (!album.isEmpty()) meta.setAlbumTitle(album);
        Uri art = resolveArtworkUri(song);
        if (art != null) meta.setArtworkUri(art);
        return meta.build();
    }

    @Nullable
    private static Uri resolveArtworkUri(@NonNull HashMap<String, Object> song) {
        try {
            Uri local = resolveLocalArtPathUri(song);
            if (local != null) return local;
            String url = extractRemoteArtworkUrl(song);
            return !url.isEmpty() ? Uri.parse(url) : parseAlbumArtUri(song);
        } catch (Exception ignored) {
            return null;
        }
    }

    @Nullable
    private static Uri resolveLocalArtPathUri(@NonNull HashMap<String, Object> song) {
        String p = optString(song.get("artwork"), "");
        if (p.isEmpty() || p.startsWith("http")) return null;
        if (p.startsWith("content://") || p.startsWith("file://")) return Uri.parse(p);
        return safeFileExists(p) ? Uri.fromFile(new File(p)) : null;
    }

    @Nullable
    private static Uri parseAlbumArtUri(@NonNull HashMap<String, Object> song) {
        String raw = optString(song.get("album_id"), "");
        if (raw.isEmpty()) return null;
        try {
            long id = Long.parseLong(raw);
            return id > 0L ? ContentUris.withAppendedId(ALBUM_ART_URI, id) : null;
        } catch (NumberFormatException ignored) {
            return null;
        }
    }

    private static String extractRemoteArtworkUrl(@NonNull HashMap<String, Object> song) {
        for (String key : new String[]{"artwork_url", "artwork", "remote_artwork"}) {
            String val = optString(song.get(key), "");
            if (val.startsWith("http")) return val;
        }
        return "";
    }

    @Nullable
    private static Bitmap loadArtworkBitmap(@NonNull Context appCtx, @NonNull String remoteUrl, @Nullable HashMap<String, Object> fallback) {
        if (!remoteUrl.isEmpty()) {
            Bitmap cached = fetchGlideBitmapCopy(appCtx, remoteUrl, true, ART_CACHE_TIMEOUT_SEC);
            if (cached != null) return cached;
        }
        if (fallback != null) {
            Uri local = resolveLocalArtPathUri(fallback);
            Bitmap bmp = local != null ? decodeBitmapFromUri(appCtx, local) : null;
            if (bmp == null) {
                Uri albumUri = parseAlbumArtUri(fallback);
                bmp = albumUri != null ? decodeBitmapFromUri(appCtx, albumUri) : null;
            }
            if (bmp != null) return bmp;
        }
        return (!remoteUrl.isEmpty() && isNetworkAvailable(appCtx))
                ? fetchGlideBitmapCopy(appCtx, remoteUrl, false, ART_NETWORK_TIMEOUT_SEC) : null;
    }

    @Nullable
    private static Bitmap decodeBitmapFromUri(@NonNull Context appCtx, @NonNull Uri uri) {
        String scheme = uri.getScheme() != null ? uri.getScheme().toLowerCase(Locale.US) : "";
        if ("file".equals(scheme) || scheme.isEmpty()) {
            String path = uri.getPath();
            return (path != null && safeFileExists(path))
                    ? decodeSampledBitmap(opts -> BitmapFactory.decodeFile(path, opts)) : null;
        }
        if ("content".equals(scheme)) {
            return decodeSampledBitmap(opts -> {
                try (InputStream is = appCtx.getContentResolver().openInputStream(uri)) {
                    return is != null ? BitmapFactory.decodeStream(is, null, opts) : null;
                } catch (Throwable ignored) {
                    return null;
                }
            });
        }
        return null;
    }

    @Nullable
    private static Bitmap decodeSampledBitmap(@NonNull SampledBitmapDecoder decoder) {
        try {
            BitmapFactory.Options opts = new BitmapFactory.Options();
            opts.inJustDecodeBounds = true;
            decoder.decode(opts);
            if (opts.outWidth <= 0 || opts.outHeight <= 0) return null;
            int sample = 1;
            while ((opts.outWidth / sample) > ART_DECODE_MAX_DIM || (opts.outHeight / sample) > ART_DECODE_MAX_DIM) sample *= 2;
            opts.inSampleSize = sample;
            opts.inJustDecodeBounds = false;
            opts.inPreferredConfig = Bitmap.Config.ARGB_8888;
            Bitmap decoded = decoder.decode(opts);
            return (decoded != null && !decoded.isRecycled()) ? decoded : null;
        } catch (Throwable ignored) {
            return null;
        }
    }

    @Nullable
    private static Bitmap copySafeBitmap(@Nullable Bitmap bmp) {
        if (bmp == null || bmp.isRecycled() || bmp.getWidth() <= 0 || bmp.getHeight() <= 0) return null;
        Bitmap.Config src = bmp.getConfig();
        Bitmap.Config target = (src != null && src != Bitmap.Config.HARDWARE) ? src : Bitmap.Config.ARGB_8888;
        try { return bmp.copy(target, false); } catch (Throwable ignored) { return null; }
    }

    @Nullable
    private static Bitmap fetchGlideBitmapCopy(Context appCtx, String url, boolean cacheOnly, long timeoutSec) {
        FutureTarget<Bitmap> future = null;
        try {
            future = cacheOnly
                    ? Glide.with(appCtx).asBitmap().load(url).diskCacheStrategy(DiskCacheStrategy.ALL).onlyRetrieveFromCache(true).submit(ART_GLIDE_SIZE_PX, ART_GLIDE_SIZE_PX)
                    : Glide.with(appCtx).asBitmap().load(url).diskCacheStrategy(DiskCacheStrategy.ALL).submit(ART_GLIDE_SIZE_PX, ART_GLIDE_SIZE_PX);
            return copySafeBitmap(future.get(timeoutSec, TimeUnit.SECONDS));
        } catch (Throwable ignored) {
            return null;
        } finally {
            if (future != null) {
                final FutureTarget<Bitmap> toClear = future;
                MAIN_HANDLER.post(() -> { try { Glide.with(appCtx).clear(toClear); } catch (Throwable ignored) {} });
            }
        }
    }

    private final class NoxBitmapLoader implements BitmapLoader {
        private final Context appCtx;
        private volatile CachedArt cachedArt;

        private final class CachedArt {
            final Uri uri;
            final Bitmap bitmap;
            CachedArt(@NonNull Uri uri, @NonNull Bitmap bitmap) {
                this.uri = uri;
                this.bitmap = bitmap;
            }
        }

        NoxBitmapLoader(@NonNull Context context) { this.appCtx = context.getApplicationContext(); }
        void clear() { cachedArt = null; }

        @Override
        public boolean supportsMimeType(@NonNull String mimeType) {
            String lower = mimeType.toLowerCase(Locale.US);
            return lower.startsWith("image/") && !"image/svg+xml".equals(lower);
        }

        @NonNull
        @Override
        public ListenableFuture<Bitmap> decodeBitmap(@NonNull byte[] data) {
            if (data.length == 0) return Futures.immediateFailedFuture(new IllegalArgumentException("Empty image data"));
            SettableFuture<Bitmap> future = SettableFuture.create();
            if (!executeSafely(artworkExecutor, () -> {
                try {
                    Bitmap bmp = decodeSampledBitmap(opts -> BitmapFactory.decodeByteArray(data, 0, data.length, opts));
                    if (bmp != null) future.set(bmp);
                    else future.setException(new IOException("Unable to decode bitmap bytes"));
                } catch (Throwable t) { future.setException(t); }
            })) {
                future.setException(new IllegalStateException("Artwork executor unavailable"));
            }
            return future;
        }

        @NonNull
        @Override
        public ListenableFuture<Bitmap> loadBitmap(@NonNull Uri uri) {
            CachedArt snap = cachedArt;
            if (snap != null && uri.equals(snap.uri)) {
                Bitmap copy = copySafeBitmap(snap.bitmap);
                if (copy != null) return Futures.immediateFuture(copy);
            }
            SettableFuture<Bitmap> future = SettableFuture.create();
            if (!executeSafely(artworkExecutor, () -> {
                try {
                    String scheme = uri.getScheme() != null ? uri.getScheme().toLowerCase(Locale.US) : "";
                    Bitmap result;
                    if ("http".equals(scheme) || "https".equals(scheme)) {
                        String url = uri.toString();
                        HashMap<String, Object> active = getSongAt(currentIndex);
                        HashMap<String, Object> fallback = (active != null && url.equals(extractRemoteArtworkUrl(active))) ? active : null;
                        result = loadArtworkBitmap(appCtx, url, fallback);
                    } else {
                        result = decodeBitmapFromUri(appCtx, uri);
                    }
                    if (result != null && !result.isRecycled()) {
                        Bitmap stored = copySafeBitmap(result);
                        if (stored != null) cachedArt = new CachedArt(uri, stored);
                        future.set(result);
                    } else {
                        future.setException(new IOException("Artwork unavailable: " + uri));
                    }
                } catch (Throwable t) { future.setException(t); }
            })) {
                future.setException(new IllegalStateException("Artwork executor unavailable"));
            }
            return future;
        }
    }

    // ==================== Timers, Prewarm & File Watching ====================
    private void onActivePlaybackStarted() {
        scheduleHistoryReport();
        startPeriodicPositionSave();
        schedulePrewarmAdjacentSongs();
    }

    private void pauseBackgroundTrackers() {
        periodicSaveRunnable = cancelCallback(periodicSaveRunnable);
        pendingHistoryRunnable = cancelCallback(pendingHistoryRunnable);
        pendingPrewarmRunnable = cancelCallback(pendingPrewarmRunnable);
    }

    private void cancelForegroundRetry() {
        foregroundRetryRunnable = cancelCallback(foregroundRetryRunnable);
        foregroundRetryAttempt = 0;
    }

    private void cancelPendingNotificationRefresh() {
        pendingNotificationRefreshRunnable = cancelCallback(pendingNotificationRefreshRunnable);
        pendingNotificationSession = null;
        pendingNotificationForceForeground = false;
    }

    private void cancelPlaybackCallbacks() {
        pauseBackgroundTrackers();
        pendingSeekRunnable = cancelCallback(pendingSeekRunnable);
        pendingRetryRunnable = cancelCallback(pendingRetryRunnable);
    }

    private void cancelAllPendingWork() {
        cancelForegroundRetry();
        cancelPendingNotificationRefresh();
        stopActiveFileObserver();
        cancelPlaybackCallbacks();
    }

    @Nullable
    private static Runnable cancelCallback(@Nullable Runnable task) {
        if (task != null) MAIN_HANDLER.removeCallbacks(task);
        return null;
    }

    private void startPeriodicPositionSave() {
        if (isServiceDestroyed || isDismissing || periodicSaveRunnable != null) return;
        periodicSaveRunnable = new Runnable() {
            @Override public void run() {
                if (isServiceDestroyed || isDismissing || !isPlayerPlaying()) {
                    periodicSaveRunnable = null;
                    return;
                }
                long pos = getLivePosition();
                if (currentIndex >= 0 && (currentIndex != lastPersistedIndex || Math.abs(pos - lastPersistedPosition) >= POSITION_SAVE_MIN_DELTA_MS)) {
                    savePlaybackState(false);
                }
                MAIN_HANDLER.postDelayed(this, POSITION_SAVE_INTERVAL_MS);
            }
        };
        MAIN_HANDLER.postDelayed(periodicSaveRunnable, POSITION_SAVE_INTERVAL_MS);
    }

    private void scheduleHistoryReport() {
        if (isServiceDestroyed || isDismissing || hasReportedHistory) return;
        pendingHistoryRunnable = cancelCallback(pendingHistoryRunnable);
        final int gen = playbackGeneration.get();
        pendingHistoryRunnable = () -> {
            if (!isServiceDestroyed && !isDismissing && gen == playbackGeneration.get() && !hasReportedHistory && isPlayerPlaying()) {
                HashMap<String, Object> song = getSongAt(currentIndex);
                if (song != null) {
                    hasReportedHistory = true;
                    try { YouTubeAccountManager.reportPlaybackHistory(MusicService.this, song); } catch (Exception ignored) {}
                }
            }
        };
        MAIN_HANDLER.postDelayed(pendingHistoryRunnable, HISTORY_REPORT_DELAY_MS);
    }

    private void schedulePrewarmAdjacentSongs() {
        if (isServiceDestroyed || isDismissing || hasPrewarmedCurrentTrack || songList == null
                || songList.size() <= 1 || playbackHelper == null || !isNetworkAvailable()) {
            return;
        }
        pendingPrewarmRunnable = cancelCallback(pendingPrewarmRunnable);
        final int gen = playbackGeneration.get();
        pendingPrewarmRunnable = () -> {
            if (!isServiceDestroyed && !isDismissing && gen == playbackGeneration.get()
                    && !hasPrewarmedCurrentTrack && isPlayerPlaying() && isNetworkAvailable()) {
                hasPrewarmedCurrentTrack = true;
                prewarmAdjacentSongs();
            }
        };
        MAIN_HANDLER.postDelayed(pendingPrewarmRunnable, PREWARM_DELAY_MS);
    }

    private void prewarmAdjacentSongs() {
        if (isServiceDestroyed || isDismissing || songList == null || songList.size() <= 1
                || playbackHelper == null || !isNetworkAvailable() || currentIndex < 0 || currentIndex >= songList.size()) {
            return;
        }
        int size = songList.size();
        int nextIdx = (currentIndex + 1) % size;
        int prevIdx = (currentIndex - 1 + size) % size;
        List<HashMap<String, Object>> targets = new ArrayList<>(2);
        for (int idx : new int[]{nextIdx, prevIdx}) {
            if (idx == currentIndex || (idx == prevIdx && prevIdx == nextIdx)) continue;
            HashMap<String, Object> c = getSongAt(idx);
            if (c == null) continue;
            try {
                OnlineMusicManager.enrichSongFromCache(c);
                if (isOnlineSong(c) && !playbackHelper.isCached(c)) targets.add(c);
            } catch (Exception ignored) {}
        }
        if (!targets.isEmpty()) {
            try { playbackHelper.prewarmSongs(targets, ADJACENT_PREWARM_BYTES); } catch (Exception ignored) {}
        }
    }

    @SuppressWarnings("deprecation")
    private void startActiveFileObserver(String localPath, int gen) {
        stopActiveFileObserver();
        if (isServiceDestroyed || isDismissing || localPath == null || localPath.isEmpty()
                || localPath.startsWith("http") || localPath.startsWith("content://")) {
            return;
        }
        final File targetFile = new File(localPath);
        if (!safeFileExists(targetFile)) return;
        int mask = FileObserver.DELETE_SELF | FileObserver.MOVE_SELF | FileObserver.ATTRIB;
        try {
            activeFileObserver = (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q)
                    ? new FileObserver(targetFile, mask) {
                        @Override public void onEvent(int e, @Nullable String p) { handleObservedFileEvent(targetFile, gen); }
                    }
                    : new FileObserver(targetFile.getAbsolutePath(), mask) {
                        @Override public void onEvent(int e, @Nullable String p) { handleObservedFileEvent(targetFile, gen); }
                    };
            activeFileObserver.startWatching();
        } catch (Exception ignored) {
            activeFileObserver = null;
        }
    }

    private void handleObservedFileEvent(File targetFile, int gen) {
        if (isServiceDestroyed || isDismissing || gen != playbackGeneration.get() || safeFileExists(targetFile)) return;
        MAIN_HANDLER.post(() -> {
            if (!isServiceDestroyed && !isDismissing && gen == playbackGeneration.get()) {
                handleActiveLocalFileDeleted(targetFile.getAbsolutePath());
            }
        });
    }

    private void stopActiveFileObserver() {
        FileObserver observer = activeFileObserver;
        activeFileObserver = null;
        if (observer != null) {
            try { observer.stopWatching(); } catch (Exception ignored) {}
        }
    }

    private void handleActiveLocalFileDeleted(String deletedPath) {
        stopActiveFileObserver();
        removeTracksMatching(deletedPath != null ? deletedPath.trim() : "", null);
    }

    private void removeTracksMatching(@Nullable String deletedPath, @Nullable HashSet<String> targetIds) {
        if (isServiceDestroyed || isDismissing || !hasSongs()) return;
        boolean wasPlaying = isPlayerPlaying() || (isResolvingStream && isBuffering);
        String normDeleted = deletedPath != null ? deletedPath.trim() : "";
        boolean hasIds = targetIds != null && !targetIds.isEmpty();
        boolean currentAffected = false, modified = false;

        try {
            for (int i = 0; i < songList.size(); i++) {
                HashMap<String, Object> track = songList.get(i);
                boolean remove;
                if (track == null) {
                    remove = true;
                } else {
                    String raw = getRawAudioPath(track);
                    boolean isLocal = !raw.isEmpty() && !raw.startsWith("http") && !raw.startsWith("content://");
                    boolean missing = isLocal && !safeFileExists(raw);
                    boolean pathMatch = !normDeleted.isEmpty() && !isOnlineSong(track) && normDeleted.equals(raw);
                    boolean idMatch = false;
                    if (hasIds) {
                        String offlineId = optString(track.get("offline_id"), "");
                        String videoId = extractVideoId(track);
                        idMatch = (!offlineId.isEmpty() && targetIds.contains(offlineId))
                                || (!videoId.isEmpty() && targetIds.contains(videoId) && (isLocal || !offlineId.isEmpty()));
                    }
                    remove = pathMatch || missing || idMatch;
                }
                if (remove) {
                    songList.remove(i);
                    modified = true;
                    if (i == currentIndex) currentAffected = true;
                    else if (i < currentIndex) currentIndex--;
                    i--;
                }
            }
        } catch (Exception ignored) {}

        if (!modified) return;
        isSongListDirty = true;
        saveSongList(false);
        if (songList.isEmpty()) {
            resetQueueAndStop();
            return;
        }
        if (currentAffected) {
            stopActiveFileObserver();
            if (currentIndex < 0 || currentIndex >= songList.size()) currentIndex = 0;
            if (repeatMode != 1) advanceToNextAvailableTrack(wasPlaying);
            else stopSongAndReset();
        } else {
            notifySession(false, false, true, false, false);
            sendUIBroadcast();
        }
    }

    private void advanceToNextAvailableTrack(boolean startPlayback) {
        if (isServiceDestroyed || isDismissing || !hasSongs()) {
            resetQueueAndStop();
            return;
        }
        int candidateIdx = findAvailableTrackIndex(Math.max(0, currentIndex), 1, 0);
        if (candidateIdx == -1) {
            stopSongAndReset();
            return;
        }
        currentIndex = candidateIdx;
        lastSavedPosition = 0L;
        playSong(currentIndex, startPlayback);
    }

    @Override
    public void onSongUrlUpdated(String videoId, String newPath, long durationSec) {
        if (videoId == null || newPath == null) return;
        MAIN_HANDLER.post(() -> {
            if (isServiceDestroyed || isDismissing || songList == null) return;
            boolean updated = false;
            try {
                for (HashMap<String, Object> s : songList) {
                    if (s == null || Boolean.TRUE.equals(s.get("is_offline_download"))) continue;
                    if (videoId.equals(optString(s.get("videoId"), ""))) {
                        s.put("stream_url", newPath);
                        s.put("path", newPath);
                        if (durationSec > 0L) s.put("duration", durationSec * 1000L);
                        updated = true;
                    }
                }
            } catch (Exception ignored) {}
            if (updated) {
                isSongListDirty = true;
                saveSongList(false);
            }
        });
    }

    // ==================== Persistence & State Restoration ====================
    private void saveSongList(boolean flushToDisk) {
        if (isDismissing || songList == null) return;
        final ArrayList<HashMap<String, Object>> snapshot;
        try {
            ArrayList<HashMap<String, Object>> ref = songList;
            snapshot = new ArrayList<>(ref.size());
            for (int i = 0; i < ref.size(); i++) {
                HashMap<String, Object> item;
                try { item = ref.get(i); } catch (IndexOutOfBoundsException ignored) { break; }
                HashMap<String, Object> copy = safeCopyMap(item);
                if (copy != null) snapshot.add(copy);
            }
        } catch (Throwable ignored) {
            return;
        }
        final long seq = SONG_LIST_SAVE_SEQ.incrementAndGet();
        final Context appCtx = getApplicationContext();
        Runnable writeTask = () -> {
            if (isDismissing || seq < SONG_LIST_SAVE_SEQ.get()) return;
            try {
                JSONArray array = new JSONArray();
                for (HashMap<String, Object> map : snapshot) {
                    JSONObject obj = new JSONObject();
                    for (Map.Entry<String, Object> e : map.entrySet()) {
                        if (e.getKey() != null && e.getValue() != null) {
                            try { obj.put(e.getKey(), e.getValue()); } catch (Throwable ignored) {}
                        }
                    }
                    array.put(obj);
                }
                final String json = array.toString();
                synchronized (SONG_LIST_IO_LOCK) {
                    if (isDismissing || seq < SONG_LIST_SAVE_SEQ.get()) return;
                    MMKV prefs = NoxVault.prefs(appCtx);
                    if (prefs != null) {
                        prefs.encode(KEY_SAVED_SONG_LIST, json);
                        if (seq == SONG_LIST_SAVE_SEQ.get()) isSongListDirty = false;
                        if (flushToDisk) prefs.sync();
                    }
                }
            } catch (Throwable ignored) {}
        };
        if (flushToDisk || !executeSafely(persistenceExecutor, writeTask)) writeTask.run();
    }

    private static void restoreQueueAndState(@NonNull Context appCtx, @Nullable PlaybackStateManager mgr, boolean force) {
        ensureSongListRestored(appCtx);
        PlaybackStateManager activeMgr = mgr != null ? mgr : new PlaybackStateManager(appCtx);
        try { repeatMode = activeMgr.getRepeatMode() == 1 ? 1 : 0; } catch (Exception ignored) { repeatMode = 0; }
        if (force || !hasValidCurrentIndex()) restoreStateInternal(activeMgr);
    }

    private static void ensureSongListRestored(@NonNull Context context) {
        if (songList == null) songList = new ArrayList<>();
        if (!songList.isEmpty()) return;
        try {
            MMKV prefs = NoxVault.prefs(context.getApplicationContext());
            if (prefs == null) return;
            String raw = prefs.decodeString(KEY_SAVED_SONG_LIST, "");
            if (raw == null || raw.isEmpty()) return;
            JSONArray array = new JSONArray(raw);
            ArrayList<HashMap<String, Object>> restored = new ArrayList<>(array.length());
            for (int i = 0; i < array.length(); i++) {
                JSONObject obj = array.optJSONObject(i);
                if (obj == null) continue;
                HashMap<String, Object> map = new HashMap<>();
                Iterator<String> keys = obj.keys();
                while (keys.hasNext()) {
                    String k = keys.next();
                    Object v = obj.opt(k);
                    if (v != null && v != JSONObject.NULL) map.put(k, v);
                }
                if (!map.isEmpty() && isValidSong(map)) restored.add(map);
            }
            if (!restored.isEmpty() && !hasSongs()) songList = restored;
        } catch (Throwable ignored) {}
    }

    private boolean hasSavedSongList() {
        try {
            MMKV prefs = NoxVault.prefs(getApplicationContext());
            return prefs != null && prefs.containsKey(KEY_SAVED_SONG_LIST);
        } catch (Throwable ignored) {
            return false;
        }
    }

    private void clearSavedPlaybackState() {
        lastPersistedIndex = -1;
        lastPersistedPosition = -1L;
        if (stateManager != null) stateManager.clearPlaybackState();
    }

    private void savePlaybackState(boolean flushToDisk) {
        if (isDismissing || stateManager == null || currentIndex < 0) return;
        try {
            long pos = Math.max(0L, getLivePosition());
            lastSavedPosition = pos;
            stateManager.savePlaybackState(currentIndex, pos, buildTrackKey(getSongAt(currentIndex)), getSafeDuration());
            lastPersistedIndex = currentIndex;
            lastPersistedPosition = pos;
            if (flushToDisk) {
                if (isSongListDirty || !hasSavedSongList()) saveSongList(true);
                stateManager.flush();
            }
        } catch (Throwable ignored) {}
    }

    private void restoreLastPlaybackState() {
        if (stateManager == null) return;
        restoreStateInternal(stateManager);
        applyRestoredMetadata();
    }

    private void applyRestoredMetadata() {
        HashMap<String, Object> current = getSongAt(currentIndex);
        if (current != null) {
            lastPersistedIndex = currentIndex;
            lastPersistedPosition = lastSavedPosition;
            currentMediaMetadata = buildMediaMetadata(current);
        } else {
            currentMediaMetadata = MediaMetadata.EMPTY;
        }
    }

    private static void restoreStateInternal(@NonNull PlaybackStateManager mgr) {
        if (!hasSongs()) {
            currentIndex = -1;
            lastSavedPosition = 0L;
            return;
        }
        try {
            int savedIndex = mgr.getLastIndex();
            String savedKey = mgr.getLastTrackKey();
            long savedPos = Math.max(0L, mgr.getLastPositionLong());
            if (savedIndex < 0 && savedKey.isEmpty()) {
                currentIndex = -1;
                lastSavedPosition = 0L;
                return;
            }
            int matched = -1;
            if (!savedKey.isEmpty()) {
                HashMap<String, Object> atSaved = getSongAt(savedIndex);
                if (atSaved != null && savedKey.equals(buildTrackKey(atSaved)) && isValidSong(atSaved)) {
                    matched = savedIndex;
                } else {
                    for (int i = 0; i < songList.size(); i++) {
                        HashMap<String, Object> item = getSongAt(i);
                        if (item != null && savedKey.equals(buildTrackKey(item)) && isValidSong(item)) {
                            matched = i;
                            break;
                        }
                    }
                }
            }
            if (matched == -1 && savedIndex >= 0 && savedIndex < songList.size() && isValidSong(getSongAt(savedIndex))) {
                matched = savedIndex;
            }
            if (matched == -1) {
                for (int i = 0; i < songList.size(); i++) {
                    if (isValidSong(getSongAt(i))) { matched = i; savedPos = 0L; break; }
                }
            }
            currentIndex = matched;
            HashMap<String, Object> current = getSongAt(currentIndex);
            if (current != null) {
                long dur = parseDuration(current.get("duration"));
                if (dur <= 0L) dur = mgr.getLastDuration();
                lastSavedPosition = (dur > 0L && savedPos >= dur - 1000L) ? 0L : Math.max(0L, savedPos);
            } else {
                lastSavedPosition = 0L;
            }
        } catch (Exception ignored) {
            currentIndex = -1;
            lastSavedPosition = 0L;
        }
    }

    // ==================== Shutdown & Cleanup ====================
    private void shutdownServiceSafely() {
        if (isServiceDestroyed) return;
        if (!isDismissing) {
            savePlaybackState(true);
            if (isSongListDirty) saveSongList(true);
        }
        isServiceDestroyed = true;
        isResolvingStream = false;
        isBuffering = false;
        isPendingStopForFinishSong = false;
        playbackGeneration.incrementAndGet();
        cancelAllPendingWork();
        sendUIBroadcast();
        releaseResources();
    }

    private void releaseResources() {
        if (isReleased) return;
        isReleased = true;
        resetNotificationState(false);
        cancelAllPendingWork();

        if (isDeletedReceiverRegistered) {
            try { unregisterReceiver(offlineTracksDeletedReceiver); } catch (Exception ignored) {}
            isDeletedReceiverRegistered = false;
        }
        if (isShutdownReceiverRegistered) {
            try { unregisterReceiver(shutdownReceiver); } catch (Exception ignored) {}
            isShutdownReceiverRegistered = false;
        }
        try { OnlineMusicManager.unregisterSongUpdateListener(this); } catch (Exception ignored) {}

        if (sleepManager != null) {
            try { sleepManager.stop(); } catch (Exception ignored) {}
            sleepManager = null;
        }
        MediaSession session = mediaSession;
        mediaSession = null;
        sessionPlayer = null;
        if (session != null) {
            try { removeSession(session); } catch (Exception ignored) {}
            try { session.release(); } catch (Exception ignored) {}
        }
        ExoPlayer player = mediaPlayer;
        mediaPlayer = null;
        if (player != null) {
            try { player.setPlayWhenReady(false); player.stop(); player.release(); } catch (Exception ignored) {}
        }
        if (playbackHelper != null) {
            try { playbackHelper.release(); } catch (Exception ignored) {}
            playbackHelper = null;
        }
        if (audioExecutor != null) {
            try { audioExecutor.shutdownNow(); } catch (Exception ignored) {}
            audioExecutor = null;
        }
        if (persistenceExecutor != null) {
            try { persistenceExecutor.shutdownNow(); } catch (Exception ignored) {}
            persistenceExecutor = null;
        }
        if (artworkExecutor != null) {
            try { artworkExecutor.shutdownNow(); } catch (Exception ignored) {}
            artworkExecutor = null;
        }
        if (bitmapLoader != null) {
            bitmapLoader.clear();
            bitmapLoader = null;
        }
    }

    // ==================== Utility Helpers ====================
    private static ExecutorService createWorkerExecutor(String name, int priority) {
        return Executors.newSingleThreadExecutor(r -> {
            Thread t = new Thread(r, name);
            t.setDaemon(true);
            t.setPriority(priority);
            return t;
        });
    }

    private boolean registerReceiverCompat(BroadcastReceiver receiver, String... actions) {
        try {
            IntentFilter filter = new IntentFilter();
            for (String action : actions) filter.addAction(action);
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                registerReceiver(receiver, filter, Context.RECEIVER_NOT_EXPORTED);
            } else {
                registerReceiver(receiver, filter);
            }
            return true;
        } catch (Exception ignored) {
            return false;
        }
    }

    private static void runOnMain(Runnable task) {
        if (Looper.myLooper() == Looper.getMainLooper()) task.run();
        else MAIN_HANDLER.post(task);
    }

    private void captureCurrentPositionIfValid() {
        if (pendingSeekRunnable != null || isResolvingStream) return;
        long pos = getSafeCurrentPosition();
        if (pos > 0L) lastSavedPosition = pos;
    }

    private long getLivePosition() {
        if (pendingSeekRunnable != null || isResolvingStream || mediaPlayer == null) return lastSavedPosition;
        try {
            return mediaPlayer.getPlaybackState() != Player.STATE_IDLE ? getSafeCurrentPosition() : lastSavedPosition;
        } catch (Exception ignored) {
            return lastSavedPosition;
        }
    }

    private long getSafeCurrentPosition() {
        if (mediaPlayer == null) return lastSavedPosition;
        try { return Math.max(0L, mediaPlayer.getCurrentPosition()); } catch (Exception ignored) { return lastSavedPosition; }
    }

    private long getSafeDuration() {
        if (mediaPlayer != null && !isResolvingStream) {
            try {
                long d = mediaPlayer.getDuration();
                if (d != C.TIME_UNSET && d > 0L) return d;
            } catch (Exception ignored) {}
        }
        HashMap<String, Object> song = getSongAt(currentIndex);
        return song != null ? parseDuration(song.get("duration")) : 0L;
    }

    private static long parseDuration(@Nullable Object value) {
        if (value == null) return 0L;
        String raw = value.toString().trim();
        if (raw.isEmpty()) return 0L;
        try { return Math.max(0L, Long.parseLong(raw)); }
        catch (NumberFormatException ignored) {
            try { return Math.max(0L, (long) Double.parseDouble(raw)); } catch (Exception ignoredAgain) { return 0L; }
        }
    }

    private static boolean isNetworkError(@Nullable PlaybackException error) {
        if (error == null) return false;
        int c = error.errorCode;
        return c == PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_FAILED
                || c == PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_TIMEOUT
                || c == PlaybackException.ERROR_CODE_IO_READ_POSITION_OUT_OF_RANGE
                || c == PlaybackException.ERROR_CODE_TIMEOUT
                || c == PlaybackException.ERROR_CODE_IO_UNSPECIFIED;
    }

    private boolean isUnmeteredWifi() {
        try {
            ConnectivityManager cm = (ConnectivityManager) getSystemService(Context.CONNECTIVITY_SERVICE);
            if (cm == null || cm.isActiveNetworkMetered()) return false;
            NetworkCapabilities cap = cm.getNetworkCapabilities(cm.getActiveNetwork());
            return cap != null && (cap.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)
                    || cap.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET));
        } catch (Exception ignored) {
            return false;
        }
    }

    private boolean isNetworkAvailable() { return isNetworkAvailable(this); }

    private static boolean isNetworkAvailable(@Nullable Context context) {
        if (context == null) return false;
        try {
            ConnectivityManager cm = (ConnectivityManager) context.getSystemService(Context.CONNECTIVITY_SERVICE);
            if (cm == null) return false;
            NetworkCapabilities cap = cm.getNetworkCapabilities(cm.getActiveNetwork());
            return cap != null && cap.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
                    && (cap.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)
                    || cap.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR)
                    || cap.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET)
                    || cap.hasTransport(NetworkCapabilities.TRANSPORT_VPN));
        } catch (Exception ignored) {
            return false;
        }
    }

    private static boolean hasSongs() { return songList != null && !songList.isEmpty(); }
    private static boolean hasValidCurrentIndex() { return currentIndex >= 0 && hasSongs() && currentIndex < songList.size(); }
    private static boolean isOnlineSong(HashMap<String, Object> s) { return s != null && getRawAudioPath(s).startsWith("http"); }

    private boolean isBlockedByNoNetwork(HashMap<String, Object> s) {
        if (!isOnlineSong(s)) return false;
        try {
            if (playbackHelper != null && playbackHelper.isCached(s)) return false;
            String vId = extractVideoId(s);
            if (!vId.isEmpty() && OnlineMusicManager.getValidCachedAudioFile(vId) != null) return false;
        } catch (Exception ignored) {}
        return !isNetworkAvailable();
    }

    private static String buildTrackKey(@Nullable HashMap<String, Object> s) {
        if (s == null) return "";
        String vId = extractVideoId(s);
        if (!vId.isEmpty()) return "vid:" + vId;
        String offlineId = optString(s.get("offline_id"), "");
        if (!offlineId.isEmpty()) return "off:" + offlineId;
        String raw = getRawAudioPath(s);
        return raw.isEmpty() ? "" : "path:" + raw;
    }

    private static String extractVideoId(HashMap<String, Object> s) {
        if (s == null) return "";
        String id = optString(s.get("videoId"), "");
        if (!id.isEmpty()) return id;
        try { return OnlineMusicManager.extractVideoIdFromUrl(getRawAudioPath(s)); } catch (Exception ignored) { return ""; }
    }

    private static String getRawAudioPath(HashMap<String, Object> s) {
        if (s == null) return "";
        for (String k : new String[]{"stream_url", "path", "audio"}) {
            String v = optString(s.get(k), "");
            if (!v.isEmpty()) return v;
        }
        String vId = optString(s.get("videoId"), "");
        return vId.isEmpty() ? "" : "https://www.youtube.com/watch?v=" + vId;
    }

    private static boolean isValidSong(@Nullable HashMap<String, Object> s) {
        if (s == null) return false;
        String p = getRawAudioPath(s);
        return !p.isEmpty() && (p.startsWith("http") || p.startsWith("content://") || safeFileExists(p));
    }

    @Nullable
    private static HashMap<String, Object> getSongAt(int index) {
        ArrayList<HashMap<String, Object>> list = songList;
        if (list == null || index < 0) return null;
        try { return index < list.size() ? list.get(index) : null; } catch (IndexOutOfBoundsException ignored) { return null; }
    }

    @Nullable
    private static HashMap<String, Object> safeCopyMap(@Nullable HashMap<String, Object> source) {
        if (source == null) return null;
        try { return new HashMap<>(source); } catch (Throwable ignored) { return null; }
    }

    private static boolean executeSafely(@Nullable ExecutorService executor, @Nullable Runnable task) {
        if (executor == null || executor.isShutdown() || task == null) return false;
        try { executor.execute(task); return true; } catch (RejectedExecutionException ignored) { return false; }
    }

    private static HashSet<String> toIdSet(@Nullable ArrayList<String> ids) {
        HashSet<String> result = new HashSet<>();
        if (ids != null) {
            for (String id : ids) {
                if (id != null && !id.trim().isEmpty()) result.add(id.trim());
            }
        }
        return result;
    }

    private static boolean safeFileExists(@Nullable String path) { return path != null && !path.isEmpty() && safeFileExists(new File(path)); }
    private static boolean safeFileExists(@Nullable File file) {
        try { return file != null && file.exists(); } catch (Exception ignored) { return false; }
    }

    private static String optString(@Nullable Object value, String fallback) {
        if (value == null) return fallback;
        String trimmed = value.toString().trim();
        return trimmed.isEmpty() ? fallback : trimmed;
    }
}
