package nox.sound.pdv;

import android.animation.ValueAnimator;
import android.app.Activity;
import android.app.NotificationManager;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.res.ColorStateList;
import android.content.res.Configuration;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.ColorFilter;
import android.graphics.LinearGradient;
import android.graphics.Outline;
import android.graphics.Paint;
import android.graphics.PixelFormat;
import android.graphics.PorterDuff;
import android.graphics.RadialGradient;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.graphics.drawable.BitmapDrawable;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.LayerDrawable;
import android.graphics.drawable.TransitionDrawable;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewTreeObserver;
import android.view.animation.AccelerateInterpolator;
import android.view.animation.LinearInterpolator;
import android.view.animation.OvershootInterpolator;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatDelegate;
import androidx.core.content.ContextCompat;
import androidx.core.graphics.ColorUtils;
import androidx.core.widget.ImageViewCompat;
import androidx.interpolator.view.animation.FastOutSlowInInterpolator;
import androidx.lifecycle.Lifecycle;
import androidx.lifecycle.LifecycleEventObserver;
import androidx.lifecycle.LifecycleOwner;
import androidx.media3.common.Player;
import androidx.media3.exoplayer.ExoPlayer;

import com.tencent.mmkv.MMKV;

import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.atomic.AtomicReference;

public class MiniPlayerController {

    public interface OnMiniPlayerListener {
        void onVisibilityChanged(boolean isVisible);
        void onPlaybackUpdated();
    }

    private static final int COVER_LIGHT_TINT = Color.parseColor("#28292C");
    private static final int PLAYBACK_NOTIFICATION_ID = 1001;
    private static final String KEY_SAVED_SONG_LIST = "saved_service_song_list_v1";
    private static final long PLAY_ATTEMPT_TIMEOUT_MS = 6000L;
    private static final long DISMISS_GUARD_MS = 1500L;

    private final Activity activity;
    private final float density;
    @Nullable
    private final OnMiniPlayerListener listener;

    private View rootLayout;
    private LinearLayout miniPlayer;
    private View cardPlayer, cardCover, cardBtnPlay, cardBtnDown;
    private TextView txtSong, txtArtist;
    private ImageView imgCover, btnDown, btnPlay;

    private Typeface fontBold = Typeface.DEFAULT_BOLD;
    private Typeface fontRegular = Typeface.DEFAULT;
    private Bitmap defaultBitmap;

    private final Handler uiHandler = new Handler(Looper.getMainLooper());
    private final Runnable syncCoverRunnable = this::syncCoverVisualsNow;
    private final AtomicReference<Intent> latestBroadcast = new AtomicReference<>(null);

    private MiniAmbientCardDrawable miniAmbientBackdrop;
    private MiniPlayButtonDrawable miniPlayDrawable;
    private Drawable prevCoverUnwrapped;
    private Boolean prevCoverLight;
    private int miniAtmosphereRequestGen = 0;

    private long playAttemptUntilMs = 0L;
    private long dismissGuardUntilMs = 0L;
    private long lastObservedPosition = -1L;
    private long positionStallSinceMs = 0L;
    private boolean isMiniBuffering = false;
    private boolean isHiding = false;
    private String lastArtKey = "";
    private int lastSongIndex = -1;

    private ViewTreeObserver.OnPreDrawListener coverPreDrawListener;
    private BroadcastReceiver miniReceiver;
    private LifecycleEventObserver lifecycleObserver;
    private boolean isReceiverRegistered = false;
    private boolean isDestroyed = false;

    public MiniPlayerController(@NonNull Activity activity) {
        this(activity, null);
    }

    public MiniPlayerController(@NonNull Activity activity, @Nullable OnMiniPlayerListener listener) {
        this.activity = activity;
        this.listener = listener;
        this.density = activity.getResources().getDisplayMetrics().density;
        init();
    }

    private void init() {
        bindViews();
        initResources();
        setupVisualsAndListeners();
        registerReceiverAndLifecycle();
        refresh();
    }

    private void bindViews() {
        rootLayout = activity.findViewById(R.id.root_layout);
        miniPlayer = activity.findViewById(R.id.mini_player);
        cardPlayer = activity.findViewById(R.id.card_player);
        cardCover = activity.findViewById(R.id.card_cover);
        cardBtnPlay = activity.findViewById(R.id.card_btn_play);
        cardBtnDown = activity.findViewById(R.id.card_btn_down);
        txtSong = activity.findViewById(R.id.txt_song);
        txtArtist = activity.findViewById(R.id.txt_artist);
        imgCover = activity.findViewById(R.id.img_cover);
        btnDown = activity.findViewById(R.id.btn_down);
        btnPlay = activity.findViewById(R.id.btn_play);

        if (cardPlayer != null) cardPlayer.setAlpha(0.98f);
        if (txtSong != null) txtSong.setSelected(true);
    }

    private void initResources() {
        try {
            fontBold = Typeface.createFromAsset(activity.getAssets(), "fonts/bold.ttf");
        } catch (Exception ignored) {}
        try {
            fontRegular = Typeface.createFromAsset(activity.getAssets(), "fonts/regular.ttf");
        } catch (Exception ignored) {}

        if (txtSong != null) txtSong.setTypeface(fontBold, Typeface.BOLD);
        if (txtArtist != null) txtArtist.setTypeface(fontRegular, Typeface.NORMAL);

        Drawable rawDefault = ContextCompat.getDrawable(activity, R.drawable.default_music_image);
        if (rawDefault instanceof BitmapDrawable) {
            defaultBitmap = ((BitmapDrawable) rawDefault).getBitmap();
        }
    }

    private void setupVisualsAndListeners() {
        miniAmbientBackdrop = new MiniAmbientCardDrawable();
        if (cardPlayer != null) cardPlayer.setBackground(miniAmbientBackdrop);

        miniPlayDrawable = new MiniPlayButtonDrawable();
        if (cardBtnPlay != null) cardBtnPlay.setBackground(miniPlayDrawable);
        else if (btnPlay != null) btnPlay.setBackground(miniPlayDrawable);

        applyDefaultMiniAtmosphere(isLightThemeActive());
        if (btnPlay != null) {
            boolean active = MusicService.isPlayerPlaying() || MusicService.isPlayerBuffering();
            btnPlay.setImageResource(active ? R.drawable.icon_pause : R.drawable.icon_play);
        }

        View.OnTouchListener bounceTouch = (v, ev) -> {
            int action = ev.getActionMasked();
            if (action == MotionEvent.ACTION_DOWN) {
                v.animate().cancel();
                v.animate().scaleX(0.92f).scaleY(0.92f).setDuration(90L).start();
            } else if (action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_CANCEL) {
                v.animate().cancel();
                v.animate().scaleX(1f).scaleY(1f).setDuration(180L)
                        .setInterpolator(new OvershootInterpolator(1.35f)).start();
            }
            return false;
        };

        View playTarget = cardBtnPlay != null ? cardBtnPlay : btnPlay;
        if (playTarget != null) {
            if (cardBtnPlay != null && btnPlay != null) btnPlay.setClickable(false);
            playTarget.setOnTouchListener(bounceTouch);
            playTarget.setOnClickListener(v -> togglePlayPause());
        }

        View downTarget = cardBtnDown != null ? cardBtnDown : btnDown;
        if (downTarget != null) {
            if (cardBtnDown != null && btnDown != null) btnDown.setClickable(false);
            downTarget.setOnTouchListener(bounceTouch);
            downTarget.setOnClickListener(v -> dismissPlayer());
        }

        View openTarget = cardPlayer != null ? cardPlayer : miniPlayer;
        if (openTarget != null) {
            if (cardPlayer != null && miniPlayer != null) miniPlayer.setClickable(false);
            openTarget.setClickable(true);
            openTarget.setFocusable(true);
            openTarget.setOnClickListener(v -> {
                if (!isActivityInvalid()) {
                    activity.startActivity(new Intent(activity, FullplayerActivity.class)
                            .setFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP));
                }
            });
        }

        if (imgCover != null) {
            coverPreDrawListener = () -> {
                if (!isDestroyed && imgCover != null) syncCoverVisualsNow();
                return true;
            };
            imgCover.getViewTreeObserver().addOnPreDrawListener(coverPreDrawListener);
        }

        syncCoverVisualsNow();
    }

    private void registerReceiverAndLifecycle() {
        miniReceiver = new BroadcastReceiver() {
            @Override
            public void onReceive(Context context, Intent intent) {
                if (isDestroyed || isActivityInvalid() || intent == null) return;

                boolean bPlaying = intent.getBooleanExtra("is_playing", false);
                boolean bBuffering = intent.getBooleanExtra("is_buffering", MusicService.isBuffering)
                        || intent.getBooleanExtra("is_loading", false);
                int bIndex = intent.hasExtra("index") ? intent.getIntExtra("index", -1) : -1;

                if (dismissGuardUntilMs > 0L) {
                    if (bPlaying || bBuffering || bIndex < 0 || System.currentTimeMillis() >= dismissGuardUntilMs) {
                        dismissGuardUntilMs = 0L;
                    } else {
                        return;
                    }
                }

                latestBroadcast.set(intent);
                if (intent.hasExtra("is_playing") && !bPlaying && !bBuffering) {
                    uiHandler.removeCallbacks(delayedTrackSwitchSpinner);
                    uiHandler.removeCallbacks(stallMonitorRunnable);
                    forceStopSpinnerAndResetAttempt();
                }
                updateMiniPlayerLogic.run();
            }
        };

        try {
            IntentFilter filter = new IntentFilter(MusicService.ACTION_UPDATE_PLAYER_UI);
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                activity.registerReceiver(miniReceiver, filter, Context.RECEIVER_NOT_EXPORTED);
            } else {
                activity.registerReceiver(miniReceiver, filter);
            }
            isReceiverRegistered = true;
        } catch (Exception ignored) {}

        if (activity instanceof LifecycleOwner) {
            lifecycleObserver = (source, event) -> {
                if (event == Lifecycle.Event.ON_RESUME) {
                    refresh();
                } else if (event == Lifecycle.Event.ON_DESTROY) {
                    destroy();
                }
            };
            ((LifecycleOwner) activity).getLifecycle().addObserver(lifecycleObserver);
        }
    }

    public void refresh() {
        if (isDestroyed || isActivityInvalid()) return;
        uiHandler.removeCallbacks(updateMiniPlayerLogic);
        uiHandler.post(updateMiniPlayerLogic);
    }

    public boolean isVisible() {
        return miniPlayer != null && miniPlayer.getVisibility() == View.VISIBLE && !isHiding;
    }

    @Nullable
    public View getMiniPlayerView() {
        return miniPlayer;
    }

    public void destroy() {
        if (isDestroyed) return;
        isDestroyed = true;
        isHiding = false;
        miniAtmosphereRequestGen++;

        if (miniPlayer != null) miniPlayer.animate().cancel();

        if (imgCover != null && coverPreDrawListener != null) {
            try {
                imgCover.getViewTreeObserver().removeOnPreDrawListener(coverPreDrawListener);
            } catch (Exception ignored) {}
            coverPreDrawListener = null;
        }

        if (isReceiverRegistered && miniReceiver != null) {
            try {
                activity.unregisterReceiver(miniReceiver);
            } catch (Exception ignored) {}
            isReceiverRegistered = false;
        }

        if (activity instanceof LifecycleOwner && lifecycleObserver != null) {
            try {
                ((LifecycleOwner) activity).getLifecycle().removeObserver(lifecycleObserver);
            } catch (Exception ignored) {}
            lifecycleObserver = null;
        }

        uiHandler.removeCallbacksAndMessages(null);
        if (miniPlayDrawable != null) miniPlayDrawable.stopAnimations();
        if (miniAmbientBackdrop != null) miniAmbientBackdrop.stopAnimations();
    }

    private void sendServiceAction(@NonNull String action) {
        try {
            activity.startService(new Intent(activity, MusicService.class).setAction(action));
        } catch (Exception ignored) {}
    }

    private void sendDismissActionSafely() {
        try {
            activity.startService(new Intent(activity, MusicService.class).setAction(MusicService.ACTION_DISMISS));
        } catch (Exception e) {
            try {
                activity.stopService(new Intent(activity, MusicService.class));
            } catch (Exception ignored) {}
            MusicService.clearSavedState(activity);
            cancelPlaybackNotificationFallback();
        }
    }

    private void clearPersistedStateDirectly() {
        try {
            PlaybackStateManager mgr = new PlaybackStateManager(activity.getApplicationContext());
            mgr.clearPlaybackState();
        } catch (Exception ignored) {}
        try {
            MMKV prefs = NoxVault.prefs(activity.getApplicationContext());
            if (prefs != null) {
                prefs.removeValueForKey(KEY_SAVED_SONG_LIST);
                prefs.sync();
            }
        } catch (Throwable ignored) {}
    }

    private void cancelPlaybackNotificationFallback() {
        try {
            NotificationManager nm = (NotificationManager) activity.getSystemService(Context.NOTIFICATION_SERVICE);
            if (nm != null) nm.cancel(PLAYBACK_NOTIFICATION_ID);
        } catch (Exception ignored) {}
    }

    private void togglePlayPause() {
        if (isDestroyed || isActivityInvalid()) return;
        dismissGuardUntilMs = 0L;

        boolean currentlyActive = MusicService.isPlayerPlaying() || MusicService.isPlayerBuffering();
        boolean nextPlaying = !currentlyActive;

        if (btnPlay != null) {
            btnPlay.setImageResource(nextPlaying ? R.drawable.icon_pause : R.drawable.icon_play);
            btnPlay.animate().cancel();
            btnPlay.setScaleX(0.76f);
            btnPlay.setScaleY(0.76f);
            btnPlay.animate().scaleX(1f).scaleY(1f).setDuration(230L)
                    .setInterpolator(new OvershootInterpolator(1.6f)).start();
        }

        if (nextPlaying) {
            playAttemptUntilMs = System.currentTimeMillis() + PLAY_ATTEMPT_TIMEOUT_MS;
            positionStallSinceMs = System.currentTimeMillis();
            ExoPlayer player = MusicService.mediaPlayer;
            boolean needsBufferingIndicator = player == null
                    || player.getPlaybackState() == Player.STATE_IDLE
                    || player.getPlaybackState() == Player.STATE_BUFFERING
                    || MusicService.isPlayerBuffering();
            if (needsBufferingIndicator) {
                setMiniBufferingState(true);
            }
            uiHandler.removeCallbacks(stallMonitorRunnable);
            uiHandler.post(stallMonitorRunnable);
        } else {
            uiHandler.removeCallbacks(delayedTrackSwitchSpinner);
            uiHandler.removeCallbacks(stallMonitorRunnable);
            forceStopSpinnerAndResetAttempt();
        }

        sendServiceAction(MusicService.ACTION_TOGGLE);
    }

    private void dismissPlayer() {
        if (isDestroyed || isActivityInvalid() || isHiding) return;
        dismissGuardUntilMs = System.currentTimeMillis() + DISMISS_GUARD_MS;
        latestBroadcast.set(null);
        uiHandler.removeCallbacks(updateMiniPlayerLogic);
        uiHandler.removeCallbacks(delayedTrackSwitchSpinner);
        uiHandler.removeCallbacks(stallMonitorRunnable);
        uiHandler.removeCallbacks(syncCoverRunnable);
        forceStopSpinnerAndResetAttempt();

        boolean serviceActive = MusicService.isServiceRunning || MusicService.mediaPlayer != null;
        clearPersistedStateDirectly();

        if (serviceActive) {
            MusicService.currentIndex = -1;
            MusicService.lastSavedPosition = 0L;
            MusicService.isBuffering = false;
            sendDismissActionSafely();
        } else {
            MusicService.clearSavedState(activity);
            cancelPlaybackNotificationFallback();
        }

        hideMiniPlayerAnimated();
        if (listener != null) listener.onPlaybackUpdated();
    }

    private boolean isActivityInvalid() {
        return activity == null || activity.isFinishing() || activity.isDestroyed();
    }

    private boolean restoreFromSavedStateIfNeeded() {
        if (MusicService.ensureStateRestored(activity)) {
            return true;
        }
        try {
            PlaybackStateManager mgr = new PlaybackStateManager(activity.getApplicationContext());
            int savedIndex = mgr.getLastIndex();
            String savedTrackKey = mgr.getLastTrackKey();
            if (savedIndex < 0 && (savedTrackKey == null || savedTrackKey.trim().isEmpty())) {
                return false;
            }
            ArrayList<HashMap<String, Object>> cached = MusicCache.getSongs(activity);
            if (cached == null || cached.isEmpty()) {
                return false;
            }

            int matchedIndex = -1;
            if (savedTrackKey != null && !savedTrackKey.trim().isEmpty()) {
                String key = savedTrackKey.trim();
                if (savedIndex >= 0 && savedIndex < cached.size() && key.equals(buildTrackKey(cached.get(savedIndex)))) {
                    matchedIndex = savedIndex;
                } else {
                    for (int i = 0; i < cached.size(); i++) {
                        if (key.equals(buildTrackKey(cached.get(i)))) {
                            matchedIndex = i;
                            break;
                        }
                    }
                }
            } else if (savedIndex >= 0 && savedIndex < cached.size()) {
                matchedIndex = savedIndex;
            }

            if (matchedIndex < 0) return false;

            MusicService.songList = new ArrayList<>(cached);
            MusicService.currentIndex = matchedIndex;
            MusicService.lastSavedPosition = Math.max(0L, mgr.getLastPositionLong());
            return true;
        } catch (Exception ignored) {
            return false;
        }
    }

    private static String buildTrackKey(@Nullable HashMap<String, Object> s) {
        if (s == null) return "";
        String vId = mapStr(s, "videoId");
        if (vId.isEmpty()) {
            try {
                vId = OnlineMusicManager.extractVideoIdFromUrl(getRawAudioPath(s));
            } catch (Exception ignored) {}
        }
        if (!vId.isEmpty()) return "vid:" + vId;
        String offlineId = mapStr(s, "offline_id");
        if (!offlineId.isEmpty()) return "off:" + offlineId;
        String rawPath = getRawAudioPath(s);
        return rawPath.isEmpty() ? "" : "path:" + rawPath;
    }

    private static String getRawAudioPath(@Nullable HashMap<String, Object> s) {
        if (s == null) return "";
        for (String k : new String[]{"stream_url", "path", "audio"}) {
            String v = mapStr(s, k);
            if (!v.isEmpty()) return v;
        }
        String vId = mapStr(s, "videoId");
        return vId.isEmpty() ? "" : "https://www.youtube.com/watch?v=" + vId;
    }

    private static String mapStr(Map<String, Object> map, String key) {
        if (map == null || map.get(key) == null) return "";
        String v = String.valueOf(map.get(key)).trim();
        return "null".equalsIgnoreCase(v) ? "" : v;
    }

    private static void applyTint(ImageView iv, int color) {
        if (iv == null) return;
        ImageViewCompat.setImageTintMode(iv, PorterDuff.Mode.SRC_IN);
        ImageViewCompat.setImageTintList(iv, ColorStateList.valueOf(color));
        iv.setColorFilter(color, PorterDuff.Mode.SRC_IN);
    }

    private boolean isLightThemeActive() {
        return isLightTheme(activity, rootLayout);
    }

    public static boolean isLightTheme(@NonNull Activity activity, @Nullable View rootLayout) {
        if (rootLayout != null && rootLayout.getBackground() instanceof ColorDrawable) {
            int bg = ((ColorDrawable) rootLayout.getBackground()).getColor();
            if (Color.alpha(bg) > 0) {
                return (0.299 * Color.red(bg) + 0.587 * Color.green(bg) + 0.114 * Color.blue(bg)) / 255.0 > 0.5;
            }
        }
        int night = AppCompatDelegate.getDefaultNightMode();
        if (night == AppCompatDelegate.MODE_NIGHT_NO) return true;
        if (night == AppCompatDelegate.MODE_NIGHT_YES) return false;
        return (activity.getResources().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK)
                != Configuration.UI_MODE_NIGHT_YES;
    }

    // ==================== Buffering & Playback Sync ====================
    private void setMiniBufferingState(boolean buffering) {
        boolean active = buffering && (MusicService.mediaPlayer != null
                || MusicService.isPlayerBuffering()
                || (lastSongIndex >= 0 && System.currentTimeMillis() < playAttemptUntilMs));
        if (isMiniBuffering == active) return;
        isMiniBuffering = active;

        if (miniPlayDrawable != null) miniPlayDrawable.setBuffering(active);
        if (btnPlay != null) {
            btnPlay.animate().cancel();
            btnPlay.animate().scaleX(active ? 0.78f : 1f).scaleY(active ? 0.78f : 1f)
                    .alpha(active ? 0.85f : 1f).setDuration(180L)
                    .setInterpolator(new FastOutSlowInInterpolator()).start();
        }
    }

    private void forceStopSpinnerAndResetAttempt() {
        playAttemptUntilMs = 0L;
        positionStallSinceMs = 0L;
        setMiniBufferingState(false);
    }

    private void hideMiniPlayerAnimated() {
        lastArtKey = "";
        lastSongIndex = -1;
        prevCoverUnwrapped = null;
        miniAtmosphereRequestGen++;
        uiHandler.removeCallbacks(delayedTrackSwitchSpinner);
        uiHandler.removeCallbacks(stallMonitorRunnable);
        uiHandler.removeCallbacks(syncCoverRunnable);
        forceStopSpinnerAndResetAttempt();
        if (btnPlay != null) btnPlay.setImageResource(R.drawable.icon_play);

        if (listener != null) listener.onVisibilityChanged(false);

        if (miniPlayer != null && miniPlayer.getVisibility() == View.VISIBLE) {
            if (isHiding) return;
            isHiding = true;
            miniPlayer.animate().cancel();
            float slideHeight = miniPlayer.getHeight() > 0 ? miniPlayer.getHeight() : (80f * density);
            miniPlayer.animate().alpha(0f).translationY(slideHeight).setDuration(250L)
                    .setInterpolator(new AccelerateInterpolator())
                    .withEndAction(() -> {
                        isHiding = false;
                        if (!isDestroyed && miniPlayer != null) {
                            miniPlayer.setVisibility(View.GONE);
                            miniPlayer.setTranslationY(0f);
                            miniPlayer.setAlpha(1f);
                        }
                    }).start();
        } else {
            isHiding = false;
        }
    }

    private final Runnable delayedTrackSwitchSpinner = () -> {
        if (isDestroyed || isActivityInvalid()) return;
        if (System.currentTimeMillis() < playAttemptUntilMs && lastSongIndex >= 0
                && (MusicService.isPlayerBuffering() || !MusicService.isPlayerPlaying())) {
            ExoPlayer player = MusicService.mediaPlayer;
            long pos = 0L;
            if (player != null) {
                try {
                    pos = Math.max(0L, player.getCurrentPosition());
                } catch (Exception ignored) {}
            }
            if (!MusicService.isPlayerPlaying() || pos <= 0L || MusicService.isPlayerBuffering()) {
                setMiniBufferingState(true);
            }
        }
    };

    private final Runnable stallMonitorRunnable = new Runnable() {
        @Override
        public void run() {
            if (isDestroyed || isActivityInvalid()) return;
            boolean playing = MusicService.isPlayerPlaying();
            boolean buf = MusicService.isPlayerBuffering();
            long now = System.currentTimeMillis();
            long expecting = playAttemptUntilMs;

            if (!playing && !buf && now >= expecting) {
                forceStopSpinnerAndResetAttempt();
                if (btnPlay != null) btnPlay.setImageResource(R.drawable.icon_play);
                return;
            }

            ExoPlayer player = MusicService.mediaPlayer;
            long pos = 0L;
            boolean suppressed = false;
            if (player != null) {
                try {
                    suppressed = player.getPlaybackSuppressionReason() != Player.PLAYBACK_SUPPRESSION_REASON_NONE;
                    pos = Math.max(0L, player.getCurrentPosition());
                } catch (Exception ignored) {}
            }

            if (suppressed && !buf) {
                positionStallSinceMs = now;
                if (isMiniBuffering) setMiniBufferingState(false);
            } else if (playing && !buf && pos > 0L && pos != lastObservedPosition) {
                lastObservedPosition = pos;
                positionStallSinceMs = now;
                playAttemptUntilMs = 0L;
                if (isMiniBuffering) setMiniBufferingState(false);
            } else if (buf) {
                positionStallSinceMs = now;
                if (!isMiniBuffering) setMiniBufferingState(true);
            } else if (now < expecting && !playing) {
                if (positionStallSinceMs == 0L) positionStallSinceMs = now;
                else if (!isMiniBuffering && (now - positionStallSinceMs) > 250L) setMiniBufferingState(true);
            } else if (playing) {
                if (positionStallSinceMs == 0L) positionStallSinceMs = now;
                else if (!isMiniBuffering && (now - positionStallSinceMs) > 600L) setMiniBufferingState(true);
            }

            uiHandler.removeCallbacks(this);
            uiHandler.postDelayed(this, 260L);
        }
    };

    private final Runnable updateMiniPlayerLogic = new Runnable() {
        @Override
        public void run() {
            if (isDestroyed || isActivityInvalid()) return;

            Intent lastIntent = latestBroadcast.getAndSet(null);

            if (dismissGuardUntilMs > 0L) {
                boolean activeNow = MusicService.isPlayerPlaying() || MusicService.isPlayerBuffering();
                boolean explicitReset = lastIntent != null && lastIntent.hasExtra("index")
                        && lastIntent.getIntExtra("index", -1) < 0;
                if (activeNow || explicitReset || System.currentTimeMillis() >= dismissGuardUntilMs) {
                    dismissGuardUntilMs = 0L;
                } else {
                    hideMiniPlayerAnimated();
                    return;
                }
            }

            boolean hasExplicitIndex = (lastIntent != null && lastIntent.hasExtra("index"));
            int index = hasExplicitIndex
                    ? lastIntent.getIntExtra("index", MusicService.currentIndex)
                    : MusicService.currentIndex;

            if (!hasExplicitIndex && !MusicService.isServiceRunning
                    && (index < 0 || MusicService.songList == null || MusicService.songList.isEmpty())) {
                if (restoreFromSavedStateIfNeeded()) {
                    index = MusicService.currentIndex;
                }
            }

            ArrayList<HashMap<String, Object>> list = (MusicService.songList != null && !MusicService.songList.isEmpty())
                    ? MusicService.songList
                    : MusicCache.getSongs(activity);

            if (list == null || index < 0 || index >= list.size()) {
                hideMiniPlayerAnimated();
                if (listener != null) listener.onPlaybackUpdated();
                return;
            }

            boolean songChanged = (index != lastSongIndex);
            boolean wasVisible = (miniPlayer != null && miniPlayer.getVisibility() == View.VISIBLE && !isHiding);
            lastSongIndex = index;

            if (miniPlayer != null && !wasVisible) {
                isHiding = false;
                miniPlayer.animate().cancel();
                float slideHeight = miniPlayer.getHeight() > 0 ? miniPlayer.getHeight() : (80f * density);
                miniPlayer.setAlpha(0f);
                miniPlayer.setTranslationY(slideHeight);
                miniPlayer.setVisibility(View.VISIBLE);
                if (listener != null) listener.onVisibilityChanged(true);
                miniPlayer.animate().alpha(1f).translationY(0f).setDuration(280L)
                        .setInterpolator(new FastOutSlowInInterpolator()).start();
            }

            HashMap<String, Object> song = list.get(index);
            if (txtSong != null) {
                txtSong.setText(mapStr(song, "title"));
                txtSong.setSelected(true);
                if (songChanged && wasVisible) {
                    txtSong.setAlpha(0.35f);
                    txtSong.setTranslationY(4f * density);
                    txtSong.animate().alpha(1f).translationY(0f).setDuration(220L).start();
                }
            }
            if (txtArtist != null) {
                txtArtist.setText(mapStr(song, "artist"));
                if (songChanged && wasVisible) {
                    txtArtist.setAlpha(0.35f);
                    txtArtist.setTranslationY(4f * density);
                    txtArtist.animate().alpha(0.78f).translationY(0f).setDuration(240L).start();
                }
            }
            if (songChanged) {
                lastObservedPosition = -1L;
                positionStallSinceMs = System.currentTimeMillis();
            }

            if (imgCover != null) {
                String artworkUrl = mapStr(song, "artwork_url");
                if (artworkUrl.isEmpty()) artworkUrl = mapStr(song, "artwork");

                long albumId = -1L;
                try {
                    albumId = Long.parseLong(mapStr(song, "album_id"));
                } catch (Exception ignored) {}

                String artKey = !artworkUrl.isEmpty() ? ("url:" + artworkUrl) : (albumId > 0L ? ("id:" + albumId) : "default");
                if (!artKey.equals(lastArtKey)) {
                    lastArtKey = artKey;
                    prevCoverUnwrapped = null;
                    if (!artworkUrl.isEmpty()) {
                        ImageLoader.loadOnlineAlbumArt(activity, artworkUrl, imgCover, R.drawable.default_music_image);
                    } else if (albumId > 0L) {
                        ImageLoader.loadAlbumArt(activity, albumId, imgCover, R.drawable.default_music_image);
                    } else {
                        imgCover.setImageResource(R.drawable.default_music_image);
                    }
                }

                syncCoverVisualsNow();
                uiHandler.removeCallbacks(syncCoverRunnable);
                uiHandler.postDelayed(syncCoverRunnable, 150L);
                uiHandler.postDelayed(syncCoverRunnable, 450L);
                uiHandler.postDelayed(syncCoverRunnable, 1100L);
            }

            boolean actualPlaying = MusicService.isPlayerPlaying();
            boolean serviceBuffering = MusicService.isPlayerBuffering();
            boolean hasPlayingExtra = (lastIntent != null && lastIntent.hasExtra("is_playing"));
            boolean hasBufferingExtra = (lastIntent != null
                    && (lastIntent.hasExtra("is_buffering") || lastIntent.hasExtra("is_loading")));
            boolean isPlaying = hasPlayingExtra ? lastIntent.getBooleanExtra("is_playing", actualPlaying) : actualPlaying;
            boolean explicitBuffering = hasBufferingExtra
                    ? (lastIntent.getBooleanExtra("is_buffering", false) || lastIntent.getBooleanExtra("is_loading", false))
                    : serviceBuffering;

            if (explicitBuffering) {
                if (isPlaying || actualPlaying) {
                    playAttemptUntilMs = 0L;
                }
                uiHandler.removeCallbacks(delayedTrackSwitchSpinner);
                setMiniBufferingState(true);
            } else if (!isPlaying && !actualPlaying) {
                uiHandler.removeCallbacks(delayedTrackSwitchSpinner);
                uiHandler.removeCallbacks(stallMonitorRunnable);
                if (hasPlayingExtra || System.currentTimeMillis() >= playAttemptUntilMs) {
                    forceStopSpinnerAndResetAttempt();
                }
            } else if (actualPlaying || (hasPlayingExtra && isPlaying)) {
                playAttemptUntilMs = 0L;
                uiHandler.removeCallbacks(delayedTrackSwitchSpinner);
                setMiniBufferingState(false);
            } else if (songChanged) {
                playAttemptUntilMs = System.currentTimeMillis() + PLAY_ATTEMPT_TIMEOUT_MS;
                uiHandler.removeCallbacks(delayedTrackSwitchSpinner);
                uiHandler.postDelayed(delayedTrackSwitchSpinner, 140L);
            } else if (System.currentTimeMillis() >= playAttemptUntilMs) {
                uiHandler.removeCallbacks(delayedTrackSwitchSpinner);
                uiHandler.removeCallbacks(stallMonitorRunnable);
                forceStopSpinnerAndResetAttempt();
            }

            if (btnPlay != null) {
                boolean showPause = isPlaying || actualPlaying || explicitBuffering
                        || (System.currentTimeMillis() < playAttemptUntilMs);
                btnPlay.setImageResource(showPause ? R.drawable.icon_pause : R.drawable.icon_play);
            }

            uiHandler.removeCallbacks(stallMonitorRunnable);
            if (actualPlaying || serviceBuffering || explicitBuffering || System.currentTimeMillis() < playAttemptUntilMs) {
                uiHandler.post(stallMonitorRunnable);
            }

            if (listener != null) listener.onPlaybackUpdated();
        }
    };

    // ==================== Artwork & Dynamic Atmosphere ====================
    private Drawable unwrapDrawable(Drawable d) {
        if (d == null) return null;
        if (d instanceof TransitionDrawable) {
            int n = ((TransitionDrawable) d).getNumberOfLayers();
            if (n > 0) return unwrapDrawable(((TransitionDrawable) d).getDrawable(n - 1));
        }
        if (d instanceof LayerDrawable) {
            int n = ((LayerDrawable) d).getNumberOfLayers();
            if (n > 0) return unwrapDrawable(((LayerDrawable) d).getDrawable(n - 1));
        }
        try {
            Object end = d.getClass().getMethod("getEnd").invoke(d);
            if (end instanceof Drawable) return unwrapDrawable((Drawable) end);
        } catch (Exception ignored) {}
        try {
            Field f = d.getClass().getDeclaredField("end");
            f.setAccessible(true);
            Object end = f.get(d);
            if (end instanceof Drawable) return unwrapDrawable((Drawable) end);
        } catch (Exception ignored) {}
        return d;
    }

    private boolean isDefaultArtworkDrawable(Drawable d) {
        Drawable target = unwrapDrawable(d);
        if (target == null) return true;
        if (target instanceof BitmapDrawable) {
            Bitmap bmp = ((BitmapDrawable) target).getBitmap();
            if (bmp == null || bmp.isRecycled()) return true;
            return defaultBitmap != null && (bmp == defaultBitmap
                    || (bmp.getWidth() == defaultBitmap.getWidth()
                    && bmp.getHeight() == defaultBitmap.getHeight()
                    && bmp.sameAs(defaultBitmap)));
        }
        return target.getIntrinsicWidth() <= 0 || target.getIntrinsicHeight() <= 0;
    }

    private void applyDefaultMiniAtmosphere(boolean isLight) {
        if (miniPlayDrawable == null || miniAmbientBackdrop == null) return;
        miniPlayDrawable.applyDefaultThemeColors();
        miniAmbientBackdrop.transitionTo(
                isLight ? 0xFFF8FAFC : 0xFF1A1D26,
                isLight ? 0xFFF1F5F9 : 0xFF10131A,
                isLight ? 0x1664748B : 0x2A1E293B,
                isLight ? 0x1A0F172A : 0x26FFFFFF
        );
        if (cardBtnDown != null) {
            GradientDrawable gd = new GradientDrawable();
            gd.setShape(GradientDrawable.OVAL);
            gd.setColor(isLight ? 0x0F0F172A : 0x16FFFFFF);
            cardBtnDown.setBackground(gd);
        }
        if (cardCover != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            int defShadow = isLight ? 0x280F172A : 0x80000000;
            cardCover.setOutlineAmbientShadowColor(defShadow);
            cardCover.setOutlineSpotShadowColor(defShadow);
        }
    }

    private void updateMiniAtmosphereFromDrawable(Drawable drawable, boolean isDefault) {
        if (miniPlayDrawable == null || miniAmbientBackdrop == null) return;
        final boolean isLight = isLightThemeActive();
        final int requestGen = ++miniAtmosphereRequestGen;

        if (drawable == null || isDefault) {
            applyDefaultMiniAtmosphere(isLight);
            return;
        }

        Drawable target = unwrapDrawable(drawable);
        Object imageSource = (target instanceof BitmapDrawable) ? ((BitmapDrawable) target).getBitmap() : target;
        if (imageSource == null || (imageSource instanceof Bitmap && ((Bitmap) imageSource).isRecycled())) {
            applyDefaultMiniAtmosphere(isLight);
            return;
        }

        ArtworkAtmosphereHelper.extractGlideAmbientColors(activity, imageSource, (top, center, bottom, gd) -> {
            if (isDestroyed || isActivityInvalid() || requestGen != miniAtmosphereRequestGen
                    || miniPlayDrawable == null || miniAmbientBackdrop == null) return;

            ArtworkAtmosphereHelper.SurfaceTheme st = ArtworkAtmosphereHelper.buildSurfaceTheme(top, center, bottom, isLight, 0);
            miniAmbientBackdrop.transitionTo(st.cardStart, st.cardEnd, st.glowColor, st.strokeColor);

            if (isLight) {
                miniPlayDrawable.setPalette(
                        ColorUtils.blendARGB(0xFF111622, st.accentColor, 0.42f),
                        0x26000000,
                        0xFFFFFFFF
                );
            } else {
                miniPlayDrawable.setPalette(
                        ColorUtils.blendARGB(0xFFFFFFFF, st.accentColor, 0.24f),
                        0x45FFFFFF,
                        ColorUtils.blendARGB(0xFF0B0F17, st.accentColor, 0.35f)
                );
            }

            if (cardBtnDown != null) {
                GradientDrawable downBg = new GradientDrawable();
                downBg.setShape(GradientDrawable.OVAL);
                downBg.setColor(isLight
                        ? ColorUtils.blendARGB(0x100F172A, st.accentColor, 0.18f)
                        : ColorUtils.blendARGB(0x18FFFFFF, st.accentColor, 0.22f));
                downBg.setStroke(Math.max(1, Math.round(0.8f * density)),
                        ColorUtils.setAlphaComponent(st.accentColor, isLight ? 44 : 58));
                cardBtnDown.setBackground(downBg);
            }

            if (cardCover != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                int shadowCol = ColorUtils.setAlphaComponent(st.accentColor, isLight ? 95 : 170);
                cardCover.setOutlineAmbientShadowColor(shadowCol);
                cardCover.setOutlineSpotShadowColor(shadowCol);
            }
        });
    }

    private void syncCoverVisualsNow() {
        if (isDestroyed || imgCover == null) return;
        Drawable cur = imgCover.getDrawable();
        Drawable unwrapped = unwrapDrawable(cur);
        boolean isLight = isLightThemeActive();

        if (unwrapped == prevCoverUnwrapped && prevCoverLight != null && prevCoverLight == isLight) return;
        prevCoverUnwrapped = unwrapped;
        prevCoverLight = isLight;

        boolean isDef = isDefaultArtworkDrawable(cur);
        if (isLight && isDef) {
            applyTint(imgCover, COVER_LIGHT_TINT);
        } else {
            ImageViewCompat.setImageTintList(imgCover, null);
            imgCover.clearColorFilter();
        }
        updateMiniAtmosphereFromDrawable(isDef ? null : cur, isDef);
    }

    // ==================== Custom Drawables ====================
    private class MiniAmbientCardDrawable extends Drawable {
        private final Paint basePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint glowPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint strokePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final RectF cardRect = new RectF();
        private final float cornerRadius = 20f * density;

        private int curStart, curEnd, curGlow, curStroke;
        private int tgtStart, tgtEnd, tgtGlow, tgtStroke;
        private int lastW = -1, lastH = -1;
        private ValueAnimator colorAnimator;

        MiniAmbientCardDrawable() {
            strokePaint.setStyle(Paint.Style.STROKE);
            strokePaint.setStrokeWidth(Math.max(1f, density));
            boolean light = isLightThemeActive();
            curStart = tgtStart = light ? 0xFFF8FAFC : 0xFF1A1D26;
            curEnd = tgtEnd = light ? 0xFFF1F5F9 : 0xFF10131A;
            curGlow = tgtGlow = light ? 0x1664748B : 0x2A1E293B;
            curStroke = tgtStroke = light ? 0x1A0F172A : 0x26FFFFFF;
        }

        void transitionTo(int nextStart, int nextEnd, int nextGlow, int nextStroke) {
            if (nextStart == tgtStart && nextEnd == tgtEnd && nextGlow == tgtGlow && nextStroke == tgtStroke) return;
            int aStart = curStart, aEnd = curEnd, aGlow = curGlow, aStroke = curStroke;
            tgtStart = nextStart;
            tgtEnd = nextEnd;
            tgtGlow = nextGlow;
            tgtStroke = nextStroke;

            if (colorAnimator != null) colorAnimator.cancel();
            colorAnimator = ValueAnimator.ofFloat(0f, 1f);
            colorAnimator.setDuration(420L).setInterpolator(new FastOutSlowInInterpolator());
            colorAnimator.addUpdateListener(anim -> {
                float f = (float) anim.getAnimatedValue();
                curStart = ColorUtils.blendARGB(aStart, tgtStart, f);
                curEnd = ColorUtils.blendARGB(aEnd, tgtEnd, f);
                curGlow = ColorUtils.blendARGB(aGlow, tgtGlow, f);
                curStroke = ColorUtils.blendARGB(aStroke, tgtStroke, f);
                rebuildShaders(getBounds().width(), getBounds().height());
                invalidateSelf();
            });
            colorAnimator.start();
        }

        void stopAnimations() {
            if (colorAnimator != null) {
                colorAnimator.cancel();
                colorAnimator = null;
            }
        }

        private void rebuildShaders(int w, int h) {
            if (w <= 0 || h <= 0) return;
            lastW = w;
            lastH = h;
            basePaint.setShader(new LinearGradient(0f, 0f, w, h, curStart, curEnd, Shader.TileMode.CLAMP));
            glowPaint.setShader(new RadialGradient(
                    w * 0.16f, h * 0.50f, Math.max(w * 0.78f, h * 1.5f),
                    new int[]{curGlow, ColorUtils.setAlphaComponent(curGlow, 0)},
                    new float[]{0f, 1f}, Shader.TileMode.CLAMP
            ));
        }

        @Override
        public void draw(@NonNull Canvas canvas) {
            Rect b = getBounds();
            if (b.width() <= 0 || b.height() <= 0) return;
            if (b.width() != lastW || b.height() != lastH || basePaint.getShader() == null) {
                rebuildShaders(b.width(), b.height());
            }
            cardRect.set(b);
            canvas.drawRoundRect(cardRect, cornerRadius, cornerRadius, basePaint);
            canvas.drawRoundRect(cardRect, cornerRadius, cornerRadius, glowPaint);

            float half = strokePaint.getStrokeWidth() * 0.5f;
            cardRect.inset(half, half);
            strokePaint.setColor(curStroke);
            canvas.drawRoundRect(cardRect, cornerRadius - half, cornerRadius - half, strokePaint);
        }

        @Override
        public void getOutline(@NonNull Outline o) {
            if (!getBounds().isEmpty()) o.setRoundRect(getBounds(), cornerRadius);
        }

        @Override
        public void setAlpha(int a) {
            basePaint.setAlpha(a);
            glowPaint.setAlpha(a);
            strokePaint.setAlpha(a);
            invalidateSelf();
        }

        @Override
        public void setColorFilter(ColorFilter cf) {
            basePaint.setColorFilter(cf);
            invalidateSelf();
        }

        @Override
        public int getOpacity() {
            return PixelFormat.TRANSLUCENT;
        }
    }

    private class MiniPlayButtonDrawable extends Drawable {
        private final Paint fillPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint strokePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint spinnerTrackPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint spinnerArcPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final RectF spinnerRect = new RectF();

        private int baseFillColor = 0xFFFFFFFF;
        private int rimStrokeColor = 0x33FFFFFF;
        private int currentIconColor = 0xFF0E121B;

        private boolean buffering = false;
        private float spinnerAlpha = 0f, spinnerAngle = 0f;
        private ValueAnimator spinAnimator, alphaAnimator;

        MiniPlayButtonDrawable() {
            strokePaint.setStyle(Paint.Style.STROKE);
            strokePaint.setStrokeWidth(density);
            spinnerTrackPaint.setStyle(Paint.Style.STROKE);
            spinnerTrackPaint.setStrokeWidth(2.1f * density);
            spinnerArcPaint.setStyle(Paint.Style.STROKE);
            spinnerArcPaint.setStrokeWidth(2.1f * density);
            spinnerArcPaint.setStrokeCap(Paint.Cap.ROUND);
            applyDefaultThemeColors();
        }

        void applyDefaultThemeColors() {
            if (isLightThemeActive()) setPalette(0xFF111622, 0x24000000, 0xFFFFFFFF);
            else setPalette(0xFFFFFFFF, 0x40FFFFFF, 0xFF0E121B);
        }

        void setPalette(int fillColor, int strokeColor, int iconColor) {
            baseFillColor = fillColor;
            rimStrokeColor = strokeColor;
            currentIconColor = iconColor;
            strokePaint.setColor(rimStrokeColor);
            applyTint(btnPlay, iconColor);
            invalidateSelf();
        }

        void setBuffering(boolean active) {
            if (buffering == active) return;
            buffering = active;

            if (alphaAnimator != null) alphaAnimator.cancel();
            alphaAnimator = ValueAnimator.ofFloat(spinnerAlpha, active ? 1f : 0f);
            alphaAnimator.setDuration(180L);
            alphaAnimator.addUpdateListener(anim -> {
                spinnerAlpha = (float) anim.getAnimatedValue();
                if (!buffering && spinnerAlpha <= 0.01f && spinAnimator != null) {
                    spinAnimator.cancel();
                    spinAnimator = null;
                }
                invalidateSelf();
            });
            alphaAnimator.start();

            if (active && (spinAnimator == null || !spinAnimator.isRunning())) {
                spinAnimator = ValueAnimator.ofFloat(0f, 360f);
                spinAnimator.setDuration(820L);
                spinAnimator.setRepeatCount(ValueAnimator.INFINITE);
                spinAnimator.setInterpolator(new LinearInterpolator());
                spinAnimator.addUpdateListener(anim -> {
                    spinnerAngle = (float) anim.getAnimatedValue();
                    invalidateSelf();
                });
                spinAnimator.start();
            }
        }

        void stopAnimations() {
            buffering = false;
            spinnerAlpha = 0f;
            if (spinAnimator != null) {
                spinAnimator.cancel();
                spinAnimator = null;
            }
            if (alphaAnimator != null) {
                alphaAnimator.cancel();
                alphaAnimator = null;
            }
            invalidateSelf();
        }

        @Override
        public void draw(@NonNull Canvas canvas) {
            Rect b = getBounds();
            if (b.width() <= 0 || b.height() <= 0) return;
            float cx = b.exactCenterX(), cy = b.exactCenterY();
            float radius = (Math.min(b.width(), b.height()) * 0.5f) - (0.5f * density);

            fillPaint.setShader(new LinearGradient(
                    0f, b.top, 0f, b.bottom, baseFillColor,
                    ColorUtils.blendARGB(baseFillColor, 0xFF000000, 0.10f), Shader.TileMode.CLAMP
            ));
            canvas.drawCircle(cx, cy, radius, fillPaint);
            canvas.drawCircle(cx, cy, radius - (0.5f * density), strokePaint);

            if (spinnerAlpha > 0.01f) {
                float spinRadius = radius - (3.2f * density);
                spinnerRect.set(cx - spinRadius, cy - spinRadius, cx + spinRadius, cy + spinRadius);
                spinnerTrackPaint.setColor(ColorUtils.setAlphaComponent(currentIconColor, Math.round(48 * spinnerAlpha)));
                spinnerArcPaint.setColor(ColorUtils.setAlphaComponent(currentIconColor, Math.round(245 * spinnerAlpha)));
                canvas.drawCircle(cx, cy, spinRadius, spinnerTrackPaint);
                canvas.drawArc(spinnerRect, spinnerAngle - 90f, 245f, false, spinnerArcPaint);
            }
        }

        @Override
        public void getOutline(@NonNull Outline o) {
            if (!getBounds().isEmpty()) o.setOval(getBounds());
        }

        @Override
        public void setAlpha(int a) {
            fillPaint.setAlpha(a);
            strokePaint.setAlpha(a);
            invalidateSelf();
        }

        @Override
        public void setColorFilter(ColorFilter cf) {
            fillPaint.setColorFilter(cf);
            invalidateSelf();
        }

        @Override
        public int getOpacity() {
            return PixelFormat.TRANSLUCENT;
        }
    }
}
