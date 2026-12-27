package nox.sound.pdv;

import android.animation.ValueAnimator;
import android.app.Activity;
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
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PixelFormat;
import android.graphics.PorterDuff;
import android.graphics.RadialGradient;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.drawable.BitmapDrawable;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.TransitionDrawable;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.util.DisplayMetrics;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewConfiguration;
import android.view.ViewGroup;
import android.view.animation.DecelerateInterpolator;
import android.view.animation.LinearInterpolator;
import android.view.animation.OvershootInterpolator;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.SeekBar;
import android.widget.Space;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatDelegate;
import androidx.constraintlayout.widget.ConstraintLayout;
import androidx.constraintlayout.widget.ConstraintSet;
import androidx.core.content.ContextCompat;
import androidx.core.graphics.ColorUtils;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.core.widget.ImageViewCompat;
import androidx.interpolator.view.animation.FastOutSlowInInterpolator;
import androidx.media3.common.C;
import androidx.media3.common.Player;
import androidx.media3.exoplayer.ExoPlayer;
import androidx.transition.ChangeBounds;
import androidx.transition.Fade;
import androidx.transition.TransitionManager;
import androidx.transition.TransitionSet;

import com.google.android.material.card.MaterialCardView;

import org.json.JSONObject;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Locale;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;

public class FullPlayerHelper {

    private final Activity activity;
    private final float density;
    private final ApplePlayerStyler appleStyler;

    private FrameLayout rootLayout;
    private LinearLayout linear2;
    private LinearLayout mTopLayout;
    private LinearLayout mHeaderStatusPill;
    private FrameLayout mMiniEqContainer;
    private TextView mHeaderStatusText;

    private ImageView btnPlay;
    private ImageView btnRepeat;
    private ImageView btnNext;
    private ImageView btnBack;
    private ImageView btnFave;
    private ImageView btnLyrics;

    private SeekBar seekBar1;
    private TextView txtPros;
    private TextView txtTime;
    private TextView txtTitle;
    private TextView txtArtist;

    private ImageView imgAlbum;
    private MaterialCardView mAlbumCardView;
    private ConstraintLayout constraintMain;
    private AppleLyricsView appleLyricsView;

    private View btnLyricsContainer;
    private View btnSleepContainer;
    private View card16;
    private View btnDownloadCard;
    private View card94;
    private View card94Fav;
    private View card93;
    private View card96;
    private View card97;
    private View card98;
    private View dockDivider;

    private Space space120;
    private Space space121;
    private Space space122;

    private Bitmap defaultBitmap;
    private final int albumGoogleDarkGray = Color.parseColor("#28292C");

    private AmbientBackdropDrawable ambientBackdrop;
    private GlassSurfaceHelper glassHelper;
    private AppleCapsuleSeekBarDrawable capsuleSeekDrawable;
    private ApplePlayButtonDrawable playButtonDrawable;
    private MiniEqualizerView miniEqualizerView;

    private ImageView artProxyView;
    private ImageView preloadNextView;
    private ImageView preloadPrevView;

    private ConstraintSet normalSet;
    private ConstraintSet lyricsSet;

    private boolean isUserTracking = false;
    private boolean isLyricsShowing = false;
    private int lastSwitchDirection = 1;
    private Boolean lastAlbumExpandedState = null;
    private int lastTrackIndex = -1;
    private String lastTrackKey = "";
    private long lastDuration = -1L;
    private long pendingSeekTarget = 0L;
    private long seekGraceUntilMs = 0L;

    private boolean userWantsPlay = false;
    private boolean isBuffering = false;
    private boolean hasRequestedServiceSync = false;
    private long lastObservedPosition = -1L;
    private long positionStallSinceMs = 0L;
    private int currentAccentColor = 0xFF64748B;
    private int atmosphereRequestGen = 0;

    private final AtomicBoolean targetPlayingState = new AtomicBoolean(false);
    private final AtomicReference<Intent> latestBroadcast = new AtomicReference<>(null);

    private final Handler seekHandler = new Handler(Looper.getMainLooper());
    private final Handler lyricsHandler = new Handler(Looper.getMainLooper());
    private final Handler artTransitionHandler = new Handler(Looper.getMainLooper());
    private final Handler bufferingHandler = new Handler(Looper.getMainLooper());

    private boolean expectingRealArtwork = false;
    private String activeArtworkKey = "";
    private Bitmap currentDisplayedBitmap;
    private BroadcastReceiver playerReceiver;
    private boolean isReceiverRegistered = false;

    public FullPlayerHelper(Activity activity) {
        this.activity = activity;
        this.density = activity.getResources().getDisplayMetrics().density;
        this.appleStyler = new ApplePlayerStyler(activity);
    }

    public void attach() {
        bindViews();
        initDefaultArtwork();
        setupVisualDrawables();
        setupResponsiveLayoutAndInsets();
        setupLyricsConstraints();
        appleStyler.applyIfEnabled(
                constraintMain,
                mAlbumCardView,
                mTopLayout,
                mHeaderStatusPill,
                card16,
                btnDownloadCard,
                activity.findViewById(R.id.mBottomDockHost),
                card93
        );
        appleStyler.updateArtwork(defaultBitmap, true);
        setupArtworkPipeline();
        setupGesturesAndTouch();
        setupControlListeners();
        registerPlayerReceiver();
        runEntranceChoreography();
        syncPlayerUI();
    }

    public void detach() {
        atmosphereRequestGen++;
        hasRequestedServiceSync = false;
        if (isReceiverRegistered && playerReceiver != null) {
            try {
                activity.unregisterReceiver(playerReceiver);
            } catch (Exception ignored) {}
            isReceiverRegistered = false;
        }
        seekHandler.removeCallbacksAndMessages(null);
        lyricsHandler.removeCallbacksAndMessages(null);
        artTransitionHandler.removeCallbacksAndMessages(null);
        bufferingHandler.removeCallbacksAndMessages(null);
        appleStyler.detach();
        if (playButtonDrawable != null) playButtonDrawable.stopAnimations();
        if (capsuleSeekDrawable != null) capsuleSeekDrawable.stopAnimations();
        if (miniEqualizerView != null) miniEqualizerView.setPlaying(false);
    }

    public int getCurrentAccentColor() {
        return currentAccentColor;
    }

    private void bindViews() {
        rootLayout = activity.findViewById(R.id.root_layout);
        linear2 = activity.findViewById(R.id.linear2);
        mTopLayout = activity.findViewById(R.id.mTopLayout);
        mHeaderStatusPill = activity.findViewById(R.id.mHeaderStatusPill);
        mMiniEqContainer = activity.findViewById(R.id.mMiniEqContainer);
        mHeaderStatusText = activity.findViewById(R.id.mHeaderStatusText);

        btnPlay = activity.findViewById(R.id.play);
        btnRepeat = activity.findViewById(R.id.repeat);
        btnNext = activity.findViewById(R.id.next);
        btnBack = activity.findViewById(R.id.back);
        btnFave = activity.findViewById(R.id.fave);
        btnLyrics = activity.findViewById(R.id.btn_lyrics);

        seekBar1 = activity.findViewById(R.id.SeekBar1);
        txtPros = activity.findViewById(R.id.pros);
        txtTime = activity.findViewById(R.id.time);
        txtTitle = activity.findViewById(R.id.titlef);
        txtArtist = activity.findViewById(R.id.artf);

        imgAlbum = activity.findViewById(R.id.mAlbumImageView);
        mAlbumCardView = activity.findViewById(R.id.mAlbumCardView);
        constraintMain = activity.findViewById(R.id.constraint_layout17);
        appleLyricsView = activity.findViewById(R.id.appleLyricsView);

        btnLyricsContainer = activity.findViewById(R.id.btn_lyrics_container);
        btnSleepContainer = activity.findViewById(R.id.cardview55);
        card16 = activity.findViewById(R.id.cardview16);
        btnDownloadCard = activity.findViewById(R.id.btn_download);
        card94 = activity.findViewById(R.id.cardview94);
        card94Fav = activity.findViewById(R.id.cardview94_fav);
        card93 = activity.findViewById(R.id.cardview93);
        card96 = activity.findViewById(R.id.cardview96);
        card97 = activity.findViewById(R.id.cardview97);
        card98 = activity.findViewById(R.id.cardview98);
        dockDivider = activity.findViewById(R.id.view124);

        space120 = activity.findViewById(R.id.space120);
        space121 = activity.findViewById(R.id.space121);
        space122 = activity.findViewById(R.id.space122);

        if (txtTitle != null) txtTitle.setSelected(true);
        if (appleLyricsView != null) {
            appleLyricsView.setVerticalFadingEdgeEnabled(true);
            appleLyricsView.setFadingEdgeLength((int) (28 * density));
        }
        if (btnLyrics != null) btnLyrics.setImageResource(R.drawable.icon_lyrics1);

        if (btnRepeat != null) {
            btnRepeat.setImageResource((MusicService.repeatMode == 1) ? R.drawable.icon_repeat_one : R.drawable.icon_repeat);
        }

        try {
            boolean playing = MusicService.isPlayerPlaying();
            targetPlayingState.set(playing);
            userWantsPlay = playing;
        } catch (Exception e) {
            targetPlayingState.set(false);
        }
    }

    private void initDefaultArtwork() {
        Drawable rawDefaultDrawable = ContextCompat.getDrawable(activity, R.drawable.default_music_image);
        defaultBitmap = (rawDefaultDrawable instanceof BitmapDrawable)
                ? ((BitmapDrawable) rawDefaultDrawable).getBitmap()
                : null;
        currentDisplayedBitmap = defaultBitmap;
        updateAlbumTint(imgAlbum, isLightThemeActive(), true);
    }

    private void setupVisualDrawables() {
        ambientBackdrop = new AmbientBackdropDrawable();
        if (rootLayout != null && !appleStyler.isAppleMode()) {
            rootLayout.setBackground(ambientBackdrop);
        }

        glassHelper = new GlassSurfaceHelper();

        capsuleSeekDrawable = new AppleCapsuleSeekBarDrawable(appleStyler.isAppleMode());
        if (seekBar1 != null) {
            if (!appleStyler.isAppleMode()) {
                seekBar1.setMinimumHeight(Math.round(24 * density));
            }
            seekBar1.setPadding(0, 0, 0, 0);
            seekBar1.setSplitTrack(false);
            seekBar1.setThumb(new ColorDrawable(Color.TRANSPARENT));
            seekBar1.setThumbOffset(0);
            seekBar1.setProgressDrawable(capsuleSeekDrawable);
        }
        capsuleSeekDrawable.setPlaying(MusicService.isPlayerPlaying() && !MusicService.isBuffering);

        playButtonDrawable = new ApplePlayButtonDrawable();
        if (card97 != null) {
            card97.setBackground(playButtonDrawable);
        }

        if (mMiniEqContainer != null && !appleStyler.isAppleMode()) {
            miniEqualizerView = new MiniEqualizerView(activity);
            mMiniEqContainer.addView(miniEqualizerView, new FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT
            ));
        }

        updateAtmosphereFromBitmap(defaultBitmap, true);
    }

    private void setupResponsiveLayoutAndInsets() {
        DisplayMetrics dm = activity.getResources().getDisplayMetrics();
        float widthDp = dm.widthPixels / density;
        float heightDp = dm.heightPixels / density;

        boolean isCompactHeight = heightDp < 650f;
        boolean isTallScreen = heightDp > 820f;
        boolean isTablet = widthDp >= 600f;

        if (!appleStyler.isAppleMode() && mAlbumCardView != null
                && mAlbumCardView.getLayoutParams() instanceof ConstraintLayout.LayoutParams) {
            ConstraintLayout.LayoutParams lp = (ConstraintLayout.LayoutParams) mAlbumCardView.getLayoutParams();
            int maxWidthDp = isTablet ? 400 : (isTallScreen ? 365 : (isCompactHeight ? 250 : 335));
            lp.matchConstraintMaxWidth = Math.round(maxWidthDp * density);
            mAlbumCardView.setLayoutParams(lp);
        }

        if (isCompactHeight || appleStyler.isAppleMode()) {
            setSpaceHeight(space120, Math.round(10 * density));
            setSpaceHeight(space121, Math.round(12 * density));
            setSpaceHeight(space122, Math.round(12 * density));
            if (isCompactHeight) {
                setViewSize(card97, Math.round(64 * density), Math.round(64 * density));
                setViewSize(card96, Math.round(48 * density), Math.round(48 * density));
                setViewSize(card98, Math.round(48 * density), Math.round(48 * density));
                if (txtTitle != null) txtTitle.setTextSize(19f);
            }
        } else if (isTallScreen) {
            setSpaceHeight(space120, Math.round(18 * density));
            setSpaceHeight(space121, Math.round(22 * density));
            setSpaceHeight(space122, Math.round(24 * density));
        }

        if (linear2 != null) {
            final int baseTop = Math.round((appleStyler.isAppleMode() ? 8 : (isCompactHeight ? 14 : 20)) * density);
            final int baseBottom = Math.round((isCompactHeight ? 16 : 22) * density);
            ViewCompat.setOnApplyWindowInsetsListener(linear2, (v, windowInsets) -> {
                Insets bars = windowInsets.getInsets(WindowInsetsCompat.Type.systemBars());
                v.setPadding(
                        v.getPaddingLeft(),
                        bars.top + baseTop,
                        v.getPaddingRight(),
                        bars.bottom + baseBottom
                );
                return windowInsets;
            });
            ViewCompat.requestApplyInsets(linear2);
        }
    }

    private void setSpaceHeight(Space space, int px) {
        setViewSize(space, -1, px);
    }

    private void setViewSize(View v, int wPx, int hPx) {
        if (v == null) return;
        ViewGroup.LayoutParams lp = v.getLayoutParams();
        if (lp != null) {
            if (wPx >= 0) lp.width = wPx;
            if (hPx >= 0) lp.height = hPx;
            v.setLayoutParams(lp);
        }
    }

    private void setupLyricsConstraints() {
        if (constraintMain == null) return;
        normalSet = new ConstraintSet();
        normalSet.clone(constraintMain);

        lyricsSet = new ConstraintSet();
        lyricsSet.clone(constraintMain);

        int miniArtSize = (int) (54 * density);
        lyricsSet.constrainWidth(R.id.mAlbumCardView, miniArtSize);
        lyricsSet.constrainHeight(R.id.mAlbumCardView, miniArtSize);
        lyricsSet.clear(R.id.mAlbumCardView, ConstraintSet.BOTTOM);
        lyricsSet.clear(R.id.mAlbumCardView, ConstraintSet.END);
        lyricsSet.connect(R.id.mAlbumCardView, ConstraintSet.TOP, ConstraintSet.PARENT_ID, ConstraintSet.TOP, 0);
        lyricsSet.connect(R.id.mAlbumCardView, ConstraintSet.START, ConstraintSet.PARENT_ID, ConstraintSet.START, 0);

        lyricsSet.clear(R.id.layoutSongMetaInfo, ConstraintSet.BOTTOM);
        lyricsSet.connect(R.id.layoutSongMetaInfo, ConstraintSet.TOP, R.id.mAlbumCardView, ConstraintSet.TOP, 0);
        lyricsSet.connect(R.id.layoutSongMetaInfo, ConstraintSet.BOTTOM, R.id.mAlbumCardView, ConstraintSet.BOTTOM, 0);
        lyricsSet.connect(R.id.layoutSongMetaInfo, ConstraintSet.START, R.id.mAlbumCardView, ConstraintSet.END, (int) (12 * density));
        lyricsSet.connect(R.id.layoutSongMetaInfo, ConstraintSet.END, ConstraintSet.PARENT_ID, ConstraintSet.END, 0);

        lyricsSet.setVisibility(R.id.mLyricsCardView, View.VISIBLE);
        lyricsSet.connect(R.id.mLyricsCardView, ConstraintSet.TOP, R.id.mAlbumCardView, ConstraintSet.BOTTOM, (int) (14 * density));
        lyricsSet.connect(R.id.mLyricsCardView, ConstraintSet.BOTTOM, ConstraintSet.PARENT_ID, ConstraintSet.BOTTOM, 0);
        lyricsSet.connect(R.id.mLyricsCardView, ConstraintSet.START, ConstraintSet.PARENT_ID, ConstraintSet.START, 0);
        lyricsSet.connect(R.id.mLyricsCardView, ConstraintSet.END, ConstraintSet.PARENT_ID, ConstraintSet.END, 0);
    }

    private void setupArtworkPipeline() {
        int targetArtPx = Math.round(340 * density);
        artProxyView = new ImageView(activity) {
            private void handleUpdate(Drawable d) {
                Bitmap bmp = extractBitmap(d);
                if (bmp == null || bmp.isRecycled()) return;
                boolean isDef = isDefaultBitmap(bmp);
                if (isDef && expectingRealArtwork) return;
                if (bmp == currentDisplayedBitmap) return;

                artTransitionHandler.removeCallbacks(fallbackToDefaultArt);
                if (!isDef) {
                    expectingRealArtwork = false;
                }
                applyResolvedBitmap(bmp, isDef);
            }

            @Override
            public void setImageDrawable(Drawable drawable) {
                super.setImageDrawable(drawable);
                handleUpdate(drawable);
            }

            @Override
            public void setImageBitmap(Bitmap bm) {
                super.setImageBitmap(bm);
                handleUpdate(getDrawable());
            }

            @Override
            public void setImageResource(int resId) {
                super.setImageResource(resId);
                handleUpdate(getDrawable());
            }
        };

        preloadNextView = new ImageView(activity);
        preloadPrevView = new ImageView(activity);

        for (ImageView proxy : new ImageView[]{artProxyView, preloadNextView, preloadPrevView}) {
            proxy.setVisibility(View.INVISIBLE);
            if (rootLayout != null) {
                rootLayout.addView(proxy, 0, new FrameLayout.LayoutParams(targetArtPx, targetArtPx));
            }
        }
    }

    private final Runnable fallbackToDefaultArt = new Runnable() {
        @Override
        public void run() {
            expectingRealArtwork = false;
            if (defaultBitmap != null) {
                applyResolvedBitmap(defaultBitmap, true);
            }
        }
    };

    private void applyResolvedBitmap(Bitmap newBmp, boolean isDef) {
        if (newBmp == null || newBmp.isRecycled()) return;
        boolean isLight = !appleStyler.isAppleMode() && isLightThemeActive();
        Bitmap prevBmp = currentDisplayedBitmap;
        currentDisplayedBitmap = newBmp;

        if (imgAlbum != null) {
            BitmapDrawable nextLayer = new BitmapDrawable(activity.getResources(), newBmp);
            if (!isDef && prevBmp != null && !prevBmp.isRecycled() && !isDefaultBitmap(prevBmp) && prevBmp != newBmp) {
                BitmapDrawable prevLayer = new BitmapDrawable(activity.getResources(), prevBmp);
                TransitionDrawable opaqueFade = new TransitionDrawable(new Drawable[]{prevLayer, nextLayer});
                opaqueFade.setCrossFadeEnabled(false);
                imgAlbum.setImageDrawable(opaqueFade);
                opaqueFade.startTransition(200);
            } else {
                imgAlbum.setImageDrawable(nextLayer);
            }
            updateAlbumTint(imgAlbum, isLight, isDef);
        }

        appleStyler.updateArtwork(newBmp, isDef);
        updateAtmosphereFromBitmap(newBmp, isDef);
    }

    private void setupGesturesAndTouch() {
        for (View v : new View[]{card16, btnDownloadCard, card96, card98}) attachSpringTouch(v, 0.90f);
        for (View v : new View[]{card94Fav, card94}) attachSpringTouch(v, 0.88f);
        for (View v : new View[]{btnLyricsContainer, btnSleepContainer}) attachSpringTouch(v, 0.92f);
        attachSpringTouch(card97, 0.91f);

        if (mTopLayout != null && linear2 != null) {
            final int touchSlop = ViewConfiguration.get(activity).getScaledTouchSlop();
            mTopLayout.setOnTouchListener(new View.OnTouchListener() {
                private float downY;
                private boolean draggingDown = false;

                @Override
                public boolean onTouch(View v, MotionEvent event) {
                    int action = event.getActionMasked();
                    if (action == MotionEvent.ACTION_DOWN) {
                        downY = event.getRawY();
                        draggingDown = false;
                    } else if (action == MotionEvent.ACTION_MOVE) {
                        float dy = event.getRawY() - downY;
                        if (dy > touchSlop) {
                            draggingDown = true;
                            linear2.setTranslationY(dy * 0.65f);
                            linear2.setAlpha(Math.max(0.55f, 1f - (dy / 900f)));
                        }
                    } else if (action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_CANCEL) {
                        float dy = event.getRawY() - downY;
                        if (draggingDown && action == MotionEvent.ACTION_UP && dy > 110 * density) {
                            activity.finish();
                        } else if (draggingDown) {
                            linear2.animate()
                                    .translationY(0f)
                                    .alpha(1f)
                                    .setDuration(220L)
                                    .setInterpolator(new FastOutSlowInInterpolator())
                                    .start();
                        }
                        draggingDown = false;
                    }
                    return draggingDown;
                }
            });
        }
    }

    private void attachSpringTouch(View target, float pressedScale) {
        if (target == null) return;
        target.setOnTouchListener((v, event) -> {
            int action = event.getActionMasked();
            if (action == MotionEvent.ACTION_DOWN) {
                v.animate().cancel();
                v.animate()
                        .scaleX(pressedScale)
                        .scaleY(pressedScale)
                        .setDuration(90L)
                        .setInterpolator(new DecelerateInterpolator())
                        .start();
            } else if (action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_CANCEL) {
                v.animate().cancel();
                v.animate()
                        .scaleX(1.0f)
                        .scaleY(1.0f)
                        .setDuration(240L)
                        .setInterpolator(new OvershootInterpolator(1.8f))
                        .start();
            }
            return false;
        });
    }

    private void bounceView(View target, float fromScale, long durationMs, float tension) {
        if (target == null) return;
        target.animate().cancel();
        target.setScaleX(fromScale);
        target.setScaleY(fromScale);
        target.animate()
                .scaleX(1.0f)
                .scaleY(1.0f)
                .setDuration(durationMs)
                .setInterpolator(new OvershootInterpolator(tension))
                .start();
    }

    private void bindClick(View.OnClickListener listener, View... views) {
        for (View v : views) {
            if (v != null) v.setOnClickListener(listener);
        }
    }

    private void runEntranceChoreography() {
        View[] stages = new View[]{
                mTopLayout,
                appleStyler.isAppleMode() ? null : mAlbumCardView,
                activity.findViewById(R.id.layoutSongMetaInfo),
                activity.findViewById(R.id.mMusicProgressLayout),
                activity.findViewById(R.id.mMediaPlayerControlButtonsLayout),
                activity.findViewById(R.id.mBottomDockHost)
        };
        for (int i = 0; i < stages.length; i++) {
            View v = stages[i];
            if (v == null) continue;
            v.setAlpha(0f);
            v.setTranslationY(14f * density);
            v.animate()
                    .alpha(1f)
                    .translationY(0f)
                    .setStartDelay(i * 35L)
                    .setDuration(300L)
                    .setInterpolator(new FastOutSlowInInterpolator())
                    .start();
        }
    }

    private void sendServiceAction(String action) {
        try {
            activity.startService(new Intent(activity, MusicService.class).setAction(action));
        } catch (Exception ignored) {}
    }

    private void setupControlListeners() {
        bindClick(v -> toggleLyricsMode(), btnLyricsContainer != null ? btnLyricsContainer : btnLyrics);
        bindClick(v -> togglePlayPause(), btnPlay, card97);
        bindClick(v -> triggerNextTrack(), btnNext, card98);
        bindClick(v -> triggerPrevTrack(), btnBack, card96);
        bindClick(v -> handleToggleFavorite(), btnFave, card94Fav);
        bindClick(v -> {
            bounceView(btnRepeat, 0.78f, 220L, 1.6f);
            sendServiceAction(MusicService.ACTION_TOGGLE_REPEAT);
        }, btnRepeat, card94);

        if (seekBar1 != null) {
            seekBar1.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
                @Override
                public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                    if (fromUser) {
                        updateTimeLabels(progress, lastDuration);
                        if (isLyricsShowing && appleLyricsView != null) {
                            appleLyricsView.updateTime(progress);
                        }
                    }
                }

                @Override
                public void onStartTrackingTouch(SeekBar seekBar) {
                    isUserTracking = true;
                    seekHandler.removeCallbacks(updateSeekBarRunnable);
                    if (capsuleSeekDrawable != null) capsuleSeekDrawable.setExpanded(true);
                }

                @Override
                public void onStopTrackingTouch(SeekBar seekBar) {
                    long newPos = seekBar.getProgress();
                    pendingSeekTarget = newPos;
                    seekGraceUntilMs = System.currentTimeMillis() + 750L;
                    isUserTracking = false;
                    MusicService.lastSavedPosition = newPos;
                    lastObservedPosition = newPos;
                    positionStallSinceMs = System.currentTimeMillis();
                    if (capsuleSeekDrawable != null) capsuleSeekDrawable.setExpanded(false);

                    try {
                        Intent seekIntent = new Intent(activity, MusicService.class);
                        seekIntent.setAction(MusicService.ACTION_SEEK);
                        seekIntent.putExtra("position", newPos);
                        activity.startService(seekIntent);
                    } catch (Exception ignored) {}

                    if (MusicService.isPlayerPlaying() || userWantsPlay) {
                        seekHandler.removeCallbacks(updateSeekBarRunnable);
                        seekHandler.post(updateSeekBarRunnable);
                    }
                }
            });
        }
    }

    private void requestServiceSyncIfNeeded() {
        if (hasRequestedServiceSync) return;
        hasRequestedServiceSync = true;
        sendServiceAction(MusicService.ACTION_SYNC_STATE);
    }

    private String buildTrackKey(int index, HashMap<String, Object> song) {
        if (song == null) return "";
        Object vId = song.get("videoId");
        if (vId != null && !vId.toString().trim().isEmpty()) {
            return index + "|vid:" + vId.toString().trim();
        }
        for (String k : new String[]{"stream_url", "path", "audio"}) {
            Object val = song.get(k);
            if (val != null && !val.toString().trim().isEmpty()) {
                return index + "|path:" + val.toString().trim();
            }
        }
        Object title = song.get("title");
        Object artist = song.get("artist");
        return index + "|meta:" + (title != null ? title.toString() : "") + "|" + (artist != null ? artist.toString() : "");
    }

    private void updateTimeLabels(long currentPos, long totalDuration) {
        boolean forceHours = totalDuration >= 3600000L;
        if (txtPros != null) {
            txtPros.setText(formatDuration(currentPos, forceHours));
        }
        if (txtTime != null && totalDuration > 0L) {
            if (appleStyler.isAppleMode()) {
                long remaining = Math.max(0L, totalDuration - currentPos);
                txtTime.setText("-" + formatDuration(remaining, forceHours));
            } else {
                txtTime.setText(formatDuration(totalDuration, false));
            }
        }
    }

    private void forceStopSpinnerAndResetAttempt() {
        userWantsPlay = false;
        targetPlayingState.set(false);
        positionStallSinceMs = 0L;
        setBufferingState(false);
        if (capsuleSeekDrawable != null) capsuleSeekDrawable.setPlaying(false);
    }

    private void togglePlayPause() {
        boolean isPlayingNow = MusicService.isPlayerPlaying();
        boolean nextPlaying = !isPlayingNow;
        userWantsPlay = nextPlaying;
        targetPlayingState.set(nextPlaying);

        if (btnPlay != null) {
            btnPlay.setImageResource(nextPlaying ? R.drawable.icon_pause : R.drawable.icon_play);
            bounceView(btnPlay, 0.76f, 240L, 1.6f);
        }

        if (nextPlaying) {
            positionStallSinceMs = System.currentTimeMillis();
            boolean needsStreamLoad = (MusicService.mediaPlayer == null) || isCurrentSongOnline();
            if (needsStreamLoad && !isPlayingNow) {
                setBufferingState(true);
            } else if (capsuleSeekDrawable != null) {
                capsuleSeekDrawable.setPlaying(!isBuffering);
            }
        } else {
            forceStopSpinnerAndResetAttempt();
        }

        animateAlbumPlaybackScale(nextPlaying);
        sendServiceAction(MusicService.ACTION_TOGGLE);
    }

    private void triggerNextTrack() {
        lastSwitchDirection = 1;
        bounceView(btnNext, 0.78f, 220L, 1.6f);
        prepareTrackSwitchBuffering();
        sendServiceAction(MusicService.ACTION_NEXT);
    }

    private void triggerPrevTrack() {
        lastSwitchDirection = -1;
        bounceView(btnBack, 0.78f, 220L, 1.6f);
        prepareTrackSwitchBuffering();
        sendServiceAction(MusicService.ACTION_PREV);
    }

    private void prepareTrackSwitchBuffering() {
        userWantsPlay = true;
        targetPlayingState.set(true);
        lastObservedPosition = -1L;
        positionStallSinceMs = System.currentTimeMillis();

        seekHandler.removeCallbacks(updateSeekBarRunnable);
        seekGraceUntilMs = 0L;
        pendingSeekTarget = 0L;
        if (seekBar1 != null) seekBar1.setProgress(0);
        if (txtPros != null) txtPros.setText("00:00");
        if (capsuleSeekDrawable != null) capsuleSeekDrawable.setPlaying(false);

        bufferingHandler.removeCallbacks(delayedTrackSwitchSpinner);
        bufferingHandler.postDelayed(delayedTrackSwitchSpinner, 130L);
    }

    private final Runnable delayedTrackSwitchSpinner = new Runnable() {
        @Override
        public void run() {
            ExoPlayer player = MusicService.mediaPlayer;
            if (userWantsPlay && player != null
                    && (MusicService.isBuffering || !MusicService.isPlayerPlaying())) {
                long pos = getSafeCurrentPosition();
                if (!MusicService.isPlayerPlaying() || pos <= 0L || MusicService.isBuffering) {
                    setBufferingState(true);
                }
            }
        }
    };

    private void setBufferingState(boolean buffering) {
        boolean effectiveBuffering = buffering && MusicService.mediaPlayer != null;
        if (this.isBuffering == effectiveBuffering) return;
        this.isBuffering = effectiveBuffering;

        if (effectiveBuffering) {
            bufferingHandler.removeCallbacks(bufferingSafetyTimeout);
            bufferingHandler.postDelayed(bufferingSafetyTimeout, 15000L);
        } else {
            bufferingHandler.removeCallbacks(delayedTrackSwitchSpinner);
            bufferingHandler.removeCallbacks(bufferingSafetyTimeout);
        }

        if (playButtonDrawable != null) playButtonDrawable.setBuffering(effectiveBuffering);
        if (capsuleSeekDrawable != null) capsuleSeekDrawable.setBuffering(effectiveBuffering);
        if (btnPlay != null) {
            btnPlay.animate().cancel();
            btnPlay.animate()
                    .scaleX(effectiveBuffering ? 0.78f : 1.0f)
                    .scaleY(effectiveBuffering ? 0.78f : 1.0f)
                    .alpha(effectiveBuffering ? 0.85f : 1.0f)
                    .setDuration(180L)
                    .setInterpolator(new FastOutSlowInInterpolator())
                    .start();
        }
        updateHeaderStatus(MusicService.isPlayerPlaying(), effectiveBuffering);
    }

    private final Runnable bufferingSafetyTimeout = () -> forceStopSpinnerAndResetAttempt();

    private void updateHeaderStatus(boolean playing, boolean buffering) {
        if (capsuleSeekDrawable != null) {
            capsuleSeekDrawable.setPlaying(playing && !buffering && !MusicService.isBuffering);
        }
        if (appleStyler.isAppleMode()) return;
        if (mHeaderStatusText != null) {
            mHeaderStatusText.setText(buffering ? "LOADING..." : (playing ? "NOW PLAYING" : "PAUSED"));
        }
        if (miniEqualizerView != null) {
            miniEqualizerView.setPlaying(playing && !buffering);
        }
    }

    private boolean isCurrentSongOnline() {
        ArrayList<HashMap<String, Object>> list = MusicService.songList;
        int idx = MusicService.currentIndex;
        if (list != null && idx >= 0 && idx < list.size()) {
            HashMap<String, Object> song = list.get(idx);
            if (song == null) return false;
            for (String k : new String[]{"stream_url", "path", "audio"}) {
                Object val = song.get(k);
                if (val != null && !val.toString().trim().isEmpty()) {
                    return val.toString().trim().startsWith("http");
                }
            }
            Object videoId = song.get("videoId");
            return videoId != null && !videoId.toString().trim().isEmpty();
        }
        return false;
    }

    private long getSafeCurrentPosition() {
        ExoPlayer player = MusicService.mediaPlayer;
        if (player == null) return 0L;
        try {
            return Math.max(0L, player.getCurrentPosition());
        } catch (Exception ignored) {
            return 0L;
        }
    }

    private void handleToggleFavorite() {
        ArrayList<HashMap<String, Object>> list = MusicService.songList;
        int idx = MusicService.currentIndex;
        if (list == null || list.isEmpty() || idx < 0 || idx >= list.size()) {
            requestServiceSyncIfNeeded();
            Toast.makeText(activity.getApplicationContext(), "No song playing", Toast.LENGTH_SHORT).show();
            return;
        }

        final HashMap<String, Object> song = list.get(idx);
        if (song == null) return;

        if (!YouTubeAccountManager.isLoggedIn(activity)) {
            Toast.makeText(activity.getApplicationContext(), "Please sign in to YouTube Music first", Toast.LENGTH_SHORT).show();
            return;
        }

        final boolean currentLiked = song.containsKey("is_liked") && Boolean.TRUE.equals(song.get("is_liked"));
        final boolean targetLikeState = !currentLiked;

        song.put("is_liked", targetLikeState);
        if (btnFave != null) {
            btnFave.setImageResource(targetLikeState ? R.drawable.icon_fav1 : R.drawable.icon_fav);
            bounceView(btnFave, targetLikeState ? 1.32f : 0.85f, 260L, 1.9f);
        }

        YouTubeAccountManager.rateSong(activity, song, targetLikeState, new YouTubeAccountManager.OnInnerTubeResponseListener() {
            @Override
            public void onSuccess(JSONObject response) {
                String msg = targetLikeState ? "Added to Liked Songs" : "Removed from Liked Songs";
                Toast.makeText(activity.getApplicationContext(), msg, Toast.LENGTH_SHORT).show();
            }

            @Override
            public void onError(int statusCode, String error) {
                song.put("is_liked", currentLiked);
                if (btnFave != null) {
                    btnFave.setImageResource(currentLiked ? R.drawable.icon_fav1 : R.drawable.icon_fav);
                }
                Toast.makeText(activity.getApplicationContext(), "Failed to update like status", Toast.LENGTH_SHORT).show();
            }
        });
    }

    private void toggleLyricsMode() {
        isLyricsShowing = !isLyricsShowing;
        bounceView(btnLyrics, 0.8f, 220L, 1.5f);
        if (btnLyrics != null) {
            btnLyrics.setImageResource(isLyricsShowing ? R.drawable.icon_lyrics : R.drawable.icon_lyrics1);
        }

        if (appleStyler.isAppleMode()) {
            appleStyler.onLyricsModeChanged(constraintMain, isLyricsShowing);
        } else if (isLyricsShowing) {
            switchToLyricsMode();
        } else {
            switchToAlbumMode();
        }

        if (isLyricsShowing) {
            if (appleLyricsView != null) {
                LyricsFetcher.fetchCurrentLyrics(activity, appleLyricsView, null);
            }
            lyricsHandler.removeCallbacks(lyricsSyncTask);
            lyricsHandler.post(lyricsSyncTask);
        } else {
            lyricsHandler.removeCallbacks(lyricsSyncTask);
        }
    }

    private void switchToLyricsMode() {
        if (constraintMain == null || lyricsSet == null) return;
        if (mAlbumCardView != null) {
            mAlbumCardView.animate().cancel();
            mAlbumCardView.setAlpha(1.0f);
            mAlbumCardView.setScaleX(1.0f);
            mAlbumCardView.setScaleY(1.0f);
        }
        lastAlbumExpandedState = null;
        applyConstraintTransition(lyricsSet, 300);
    }

    private void switchToAlbumMode() {
        if (constraintMain == null || normalSet == null) return;
        applyConstraintTransition(normalSet, 280);
        lastAlbumExpandedState = null;
        animateAlbumPlaybackScale(MusicService.isPlayerPlaying());
    }

    private void applyConstraintTransition(ConstraintSet targetSet, long durationMs) {
        TransitionSet transition = new TransitionSet();
        transition.addTransition(new ChangeBounds());
        transition.addTransition(new Fade());
        transition.setDuration(durationMs);
        transition.setInterpolator(new FastOutSlowInInterpolator());
        TransitionManager.beginDelayedTransition(constraintMain, transition);
        targetSet.applyTo(constraintMain);
    }

    private void animateAlbumPlaybackScale(boolean playing) {
        if (appleStyler.isAppleMode() || mAlbumCardView == null || isLyricsShowing) return;
        mAlbumCardView.setAlpha(1.0f);
        if (lastAlbumExpandedState != null && lastAlbumExpandedState == playing) {
            return;
        }
        lastAlbumExpandedState = playing;
        float targetScale = playing ? 1.0f : 0.93f;
        mAlbumCardView.animate().cancel();
        mAlbumCardView.animate()
                .alpha(1.0f)
                .scaleX(targetScale)
                .scaleY(targetScale)
                .setDuration(playing ? 340L : 260L)
                .setInterpolator(playing ? new OvershootInterpolator(1.06f) : new FastOutSlowInInterpolator())
                .start();
    }

    private final Runnable lyricsSyncTask = new Runnable() {
        @Override
        public void run() {
            try {
                ExoPlayer player = MusicService.mediaPlayer;
                if (isLyricsShowing && appleLyricsView != null && player != null) {
                    long currentPos = (System.currentTimeMillis() < seekGraceUntilMs)
                            ? pendingSeekTarget
                            : getSafeCurrentPosition();
                    appleLyricsView.updateTime(currentPos);
                    if (MusicService.isPlayerPlaying()) {
                        lyricsHandler.postDelayed(this, 16);
                    }
                }
            } catch (Exception ignored) {}
        }
    };

    private final Runnable updateSeekBarRunnable = new Runnable() {
        @Override
        public void run() {
            try {
                if (!isUserTracking) {
                    boolean playing = MusicService.isPlayerPlaying();
                    boolean serviceBuffering = MusicService.isBuffering;
                    ExoPlayer player = MusicService.mediaPlayer;
                    boolean suppressed = false;
                    if (player != null) {
                        try {
                            suppressed = player.getPlaybackSuppressionReason() != Player.PLAYBACK_SUPPRESSION_REASON_NONE;
                        } catch (Exception ignored) {}
                    }

                    if (!playing && !serviceBuffering && !userWantsPlay) {
                        setBufferingState(false);
                    }

                    long currentPos;
                    if (System.currentTimeMillis() < seekGraceUntilMs) {
                        currentPos = pendingSeekTarget;
                        long actualPos = getSafeCurrentPosition();
                        if (actualPos > 0L && Math.abs(actualPos - pendingSeekTarget) < 400L) {
                            seekGraceUntilMs = 0L;
                            currentPos = actualPos;
                        }
                    } else if (playing && player != null) {
                        currentPos = getSafeCurrentPosition();
                    } else {
                        currentPos = Math.max(0L, MusicService.lastSavedPosition);
                    }

                    long now = System.currentTimeMillis();
                    if (suppressed && !serviceBuffering) {
                        positionStallSinceMs = now;
                        if (isBuffering) setBufferingState(false);
                    } else if (playing && !serviceBuffering && currentPos > 0L && currentPos != lastObservedPosition) {
                        lastObservedPosition = currentPos;
                        positionStallSinceMs = now;
                        if (isBuffering) setBufferingState(false);
                    } else if (serviceBuffering || (userWantsPlay && !playing && !isUserTracking && now >= seekGraceUntilMs)) {
                        if (positionStallSinceMs == 0L) {
                            positionStallSinceMs = now;
                        } else if (!isBuffering && (now - positionStallSinceMs) > 480L) {
                            setBufferingState(true);
                        }
                    }

                    if (capsuleSeekDrawable != null) {
                        capsuleSeekDrawable.setPlaying(playing && !isBuffering && !serviceBuffering && !suppressed);
                    }

                    if (seekBar1 != null) {
                        int maxVal = seekBar1.getMax();
                        if (maxVal > 0 && currentPos > maxVal) currentPos = maxVal;
                        seekBar1.setProgress((int) currentPos);
                    }
                    updateTimeLabels(currentPos, lastDuration);

                    if (playing || serviceBuffering || userWantsPlay) {
                        seekHandler.removeCallbacks(this);
                        seekHandler.postDelayed(this, 220);
                    }
                }
            } catch (Exception ignored) {}
        }
    };

    public void syncPlayerUI() {
        try {
            Intent broadcastIntent = latestBroadcast.getAndSet(null);

            int index = (broadcastIntent != null && broadcastIntent.hasExtra("index"))
                    ? broadcastIntent.getIntExtra("index", MusicService.currentIndex)
                    : MusicService.currentIndex;

            ArrayList<HashMap<String, Object>> list = MusicService.songList;
            if (list == null || list.isEmpty() || index < 0 || index >= list.size()) {
                if (list == null || list.isEmpty() || index == -1) {
                    requestServiceSyncIfNeeded();
                }
                seekHandler.removeCallbacks(updateSeekBarRunnable);
                if (btnPlay != null) {
                    btnPlay.setImageResource(R.drawable.icon_play);
                }
                updateHeaderStatus(false, false);
                return;
            }

            hasRequestedServiceSync = false;
            HashMap<String, Object> song = list.get(index);
            if (song == null) return;

            String trackKey = buildTrackKey(index, song);
            if (lastTrackIndex != index || !trackKey.equals(lastTrackKey)) {
                boolean isTrackSwitch = (lastTrackIndex != -1);
                lastTrackIndex = index;
                lastTrackKey = trackKey;
                lastDuration = -1L;
                seekGraceUntilMs = 0L;
                pendingSeekTarget = 0L;
                lastObservedPosition = -1L;
                positionStallSinceMs = System.currentTimeMillis();

                if (!isUserTracking) {
                    if (seekBar1 != null) seekBar1.setProgress(0);
                    if (txtPros != null) txtPros.setText("00:00");
                }

                if (appleLyricsView != null) {
                    appleLyricsView.setLyricsFromLrc("");
                }

                String title = song.get("title") != null ? song.get("title").toString() : "";
                String artist = song.get("artist") != null ? song.get("artist").toString() : "";

                int dir = lastSwitchDirection;
                if (txtTitle != null) {
                    txtTitle.setText(title);
                    txtTitle.setSelected(true);
                    if (isTrackSwitch) animateTrackTextChange(txtTitle, 1f, 260L, dir);
                }
                if (txtArtist != null) {
                    txtArtist.setText(artist);
                    if (isTrackSwitch) animateTrackTextChange(txtArtist, 0.76f, 290L, dir);
                }
                lastSwitchDirection = 1;

                String artworkUrl = extractUrl(song);
                long albumId = extractAlbumId(song);
                String newArtKey = !artworkUrl.isEmpty() ? ("url:" + artworkUrl) : (albumId > 0L ? ("id:" + albumId) : "default");

                artTransitionHandler.removeCallbacks(fallbackToDefaultArt);

                if (!artworkUrl.isEmpty() || albumId > 0L) {
                    boolean hasValidCurrentArt = currentDisplayedBitmap != null && !isDefaultBitmap(currentDisplayedBitmap);
                    expectingRealArtwork = hasValidCurrentArt;

                    if (hasValidCurrentArt && !newArtKey.equals(activeArtworkKey)) {
                        artTransitionHandler.postDelayed(fallbackToDefaultArt, 1400L);
                    }
                    activeArtworkKey = newArtKey;
                    loadArtworkInto(artProxyView, song);
                } else {
                    expectingRealArtwork = false;
                    activeArtworkKey = "default";
                    if (defaultBitmap != null) {
                        applyResolvedBitmap(defaultBitmap, true);
                    }
                }

                int totalSongs = list.size();
                if (totalSongs > 1) {
                    int nextIdx = (index + 1) % totalSongs;
                    int prevIdx = (index - 1 + totalSongs) % totalSongs;
                    loadArtworkInto(preloadNextView, list.get(nextIdx));
                    if (prevIdx != nextIdx) {
                        loadArtworkInto(preloadPrevView, list.get(prevIdx));
                    }
                }

                if (isLyricsShowing && appleLyricsView != null) {
                    LyricsFetcher.fetchCurrentLyrics(activity, appleLyricsView, null);
                }
            }

            boolean isLiked = (broadcastIntent != null && broadcastIntent.hasExtra("is_liked"))
                    ? broadcastIntent.getBooleanExtra("is_liked", false)
                    : (song.containsKey("is_liked") && Boolean.TRUE.equals(song.get("is_liked")));
            if (btnFave != null) {
                btnFave.setImageResource(isLiked ? R.drawable.icon_fav1 : R.drawable.icon_fav);
            }

            long totalDuration = 0L;
            if (broadcastIntent != null && broadcastIntent.hasExtra("duration")) {
                totalDuration = broadcastIntent.getLongExtra("duration", 0L);
            }
            ExoPlayer player = MusicService.mediaPlayer;
            if (totalDuration <= 0L && player != null) {
                try {
                    long playerDur = player.getDuration();
                    if (playerDur != C.TIME_UNSET && playerDur > 0L) totalDuration = playerDur;
                } catch (Exception ignored) {}
            }
            if (totalDuration <= 0L && song.get("duration") != null) {
                try {
                    totalDuration = Long.parseLong(song.get("duration").toString());
                } catch (Exception ignored) {}
            }

            if (totalDuration > 0L && totalDuration != lastDuration) {
                lastDuration = totalDuration;
                if (seekBar1 != null) seekBar1.setMax((int) totalDuration);
                updateTimeLabels(seekBar1 != null ? seekBar1.getProgress() : 0L, totalDuration);
            }

            boolean actualServicePlaying = MusicService.isPlayerPlaying();
            boolean serviceBuffering = MusicService.isBuffering;
            boolean hasPlayingExtra = (broadcastIntent != null && broadcastIntent.hasExtra("is_playing"));
            boolean broadcastPlaying = hasPlayingExtra
                    ? broadcastIntent.getBooleanExtra("is_playing", actualServicePlaying)
                    : actualServicePlaying;

            if (hasPlayingExtra && !broadcastPlaying && !actualServicePlaying && !serviceBuffering) {
                userWantsPlay = false;
                targetPlayingState.set(false);
                setBufferingState(false);
            } else if (serviceBuffering) {
                setBufferingState(true);
            } else if (actualServicePlaying || (hasPlayingExtra && broadcastPlaying)) {
                userWantsPlay = true;
                targetPlayingState.set(true);
                long pos = getSafeCurrentPosition();
                if (pos > 0L || broadcastPlaying) setBufferingState(false);
            }

            boolean isPlaying = actualServicePlaying || (userWantsPlay && targetPlayingState.get());
            if (btnPlay != null) {
                btnPlay.setImageResource(isPlaying ? R.drawable.icon_pause : R.drawable.icon_play);
            }

            animateAlbumPlaybackScale(isPlaying);
            updateHeaderStatus(actualServicePlaying, isBuffering);

            seekHandler.removeCallbacks(updateSeekBarRunnable);
            if (isPlaying || serviceBuffering || userWantsPlay) {
                seekHandler.post(updateSeekBarRunnable);
                if (isLyricsShowing) {
                    lyricsHandler.removeCallbacks(lyricsSyncTask);
                    lyricsHandler.post(lyricsSyncTask);
                }
            } else if (!isUserTracking) {
                long displayPos;
                if (System.currentTimeMillis() < seekGraceUntilMs) {
                    displayPos = pendingSeekTarget;
                } else if (broadcastIntent != null && broadcastIntent.hasExtra("position")) {
                    displayPos = Math.max(0L, broadcastIntent.getLongExtra("position", 0L));
                } else {
                    displayPos = Math.max(0L, MusicService.lastSavedPosition);
                }

                if (seekBar1 != null) {
                    int maxVal = seekBar1.getMax();
                    if (maxVal > 0 && displayPos > maxVal) displayPos = maxVal;
                    seekBar1.setProgress((int) displayPos);
                }
                updateTimeLabels(displayPos, lastDuration);
            }

            int currentRepeat = (broadcastIntent != null && broadcastIntent.hasExtra("repeat_mode"))
                    ? broadcastIntent.getIntExtra("repeat_mode", MusicService.repeatMode)
                    : MusicService.repeatMode;
            if (btnRepeat != null) {
                btnRepeat.setImageResource((currentRepeat == 1) ? R.drawable.icon_repeat_one : R.drawable.icon_repeat);
            }
        } catch (Exception ignored) {}
    }

    private void animateTrackTextChange(TextView tv, float targetAlpha, long durationMs, int direction) {
        tv.animate().cancel();
        tv.setAlpha(0.25f);
        tv.setTranslationY(0f);
        tv.setTranslationX(direction * 18f * density);
        tv.animate()
                .alpha(targetAlpha)
                .translationX(0f)
                .setDuration(durationMs)
                .setInterpolator(new FastOutSlowInInterpolator())
                .start();
    }

    private void registerPlayerReceiver() {
        IntentFilter filter = new IntentFilter(MusicService.ACTION_UPDATE_PLAYER_UI);
        playerReceiver = new BroadcastReceiver() {
            @Override
            public void onReceive(Context context, Intent intent) {
                latestBroadcast.set(intent);
                if (intent != null && intent.hasExtra("is_playing")) {
                    boolean bPlaying = intent.getBooleanExtra("is_playing", false);
                    boolean bBuffering = intent.getBooleanExtra("is_buffering", MusicService.isBuffering);
                    if (bPlaying) {
                        userWantsPlay = true;
                        targetPlayingState.set(true);
                        if (!bBuffering) setBufferingState(false);
                    } else if (!bBuffering && !MusicService.isPlayerPlaying()) {
                        userWantsPlay = false;
                        targetPlayingState.set(false);
                        setBufferingState(false);
                    }
                } else {
                    try {
                        boolean playingNow = MusicService.isPlayerPlaying();
                        targetPlayingState.set(playingNow);
                        if (!playingNow && !MusicService.isBuffering) {
                            userWantsPlay = false;
                            setBufferingState(false);
                        }
                    } catch (Exception e) {
                        targetPlayingState.set(false);
                    }
                }
                syncPlayerUI();
            }
        };

        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                activity.registerReceiver(playerReceiver, filter, Context.RECEIVER_NOT_EXPORTED);
            } else {
                activity.registerReceiver(playerReceiver, filter);
            }
            isReceiverRegistered = true;
        } catch (Exception ignored) {}
    }

    private String formatDuration(long millis, boolean forceHours) {
        long totalSeconds = Math.max(0L, millis) / 1000L;
        long hours = totalSeconds / 3600L;
        long minutes = (totalSeconds % 3600L) / 60L;
        long seconds = totalSeconds % 60L;
        if (hours > 0L || forceHours) {
            return String.format(Locale.US, "%02d:%02d:%02d", hours, minutes, seconds);
        }
        return String.format(Locale.US, "%02d:%02d", minutes, seconds);
    }

    private boolean isLightThemeActive() {
        int defaultNight = AppCompatDelegate.getDefaultNightMode();
        if (defaultNight == AppCompatDelegate.MODE_NIGHT_NO) return true;
        if (defaultNight == AppCompatDelegate.MODE_NIGHT_YES) return false;
        int nightModeFlags = activity.getResources().getConfiguration().uiMode
                & Configuration.UI_MODE_NIGHT_MASK;
        return nightModeFlags != Configuration.UI_MODE_NIGHT_YES;
    }

    private Drawable unwrapDrawable(Drawable d) {
        if (d == null) return null;
        if (d instanceof TransitionDrawable) {
            TransitionDrawable td = (TransitionDrawable) d;
            int count = td.getNumberOfLayers();
            if (count > 0) return unwrapDrawable(td.getDrawable(count - 1));
        }
        try {
            Method getEndMethod = d.getClass().getMethod("getEnd");
            Object endObj = getEndMethod.invoke(d);
            if (endObj instanceof Drawable) return unwrapDrawable((Drawable) endObj);
        } catch (Exception ignored) {}
        try {
            Field endField = d.getClass().getDeclaredField("end");
            endField.setAccessible(true);
            Object endObj = endField.get(d);
            if (endObj instanceof Drawable) return unwrapDrawable((Drawable) endObj);
        } catch (Exception ignored) {}
        return d;
    }

    private Bitmap extractBitmap(Drawable d) {
        Drawable target = unwrapDrawable(d);
        if (target instanceof BitmapDrawable) {
            Bitmap bmp = ((BitmapDrawable) target).getBitmap();
            if (bmp != null && !bmp.isRecycled()) return bmp;
        }
        return null;
    }

    private boolean isDefaultBitmap(Bitmap bmp) {
        if (bmp == null || bmp.isRecycled()) return true;
        if (defaultBitmap != null) {
            if (bmp == defaultBitmap) return true;
            if (bmp.getWidth() == defaultBitmap.getWidth()
                    && bmp.getHeight() == defaultBitmap.getHeight()
                    && bmp.sameAs(defaultBitmap)) {
                return true;
            }
        }
        return false;
    }

    private void updateAlbumTint(ImageView imageView, boolean isLight, boolean isDef) {
        if (imageView == null) return;
        if (isLight && isDef) {
            ImageViewCompat.setImageTintMode(imageView, PorterDuff.Mode.SRC_IN);
            ImageViewCompat.setImageTintList(imageView, ColorStateList.valueOf(albumGoogleDarkGray));
            imageView.setColorFilter(albumGoogleDarkGray, PorterDuff.Mode.SRC_IN);
        } else {
            ImageViewCompat.setImageTintList(imageView, null);
            imageView.clearColorFilter();
        }
    }

    private String extractUrl(HashMap<String, Object> song) {
        if (song == null) return "";
        String url = "";
        if (song.containsKey("artwork_url") && song.get("artwork_url") != null) {
            url = song.get("artwork_url").toString().trim();
        } else if (song.containsKey("artwork") && song.get("artwork") != null) {
            url = song.get("artwork").toString().trim();
        }
        return "null".equalsIgnoreCase(url) ? "" : url;
    }

    private long extractAlbumId(HashMap<String, Object> song) {
        if (song == null || song.get("album_id") == null) return -1L;
        try {
            return Long.parseLong(song.get("album_id").toString());
        } catch (Exception ignored) {
            return -1L;
        }
    }

    private void loadArtworkInto(ImageView target, HashMap<String, Object> song) {
        if (target == null || song == null) return;
        String url = extractUrl(song);
        long albumId = extractAlbumId(song);
        if (!url.isEmpty()) {
            ImageLoader.loadOnlineAlbumArt(activity, url, target, R.drawable.default_music_image);
        } else if (albumId > 0L) {
            ImageLoader.loadAlbumArt(activity, albumId, target, R.drawable.default_music_image);
        }
    }

    private void applyDefaultFullAtmosphere(boolean isLight) {
        currentAccentColor = isLight ? 0xFF475569 : 0xFF94A3B8;
        int baseBg = isLight ? 0xFFF3F5F9 : 0xFF090C12;
        capsuleSeekDrawable.applyDefaultThemeColors(baseBg);
        playButtonDrawable.applyDefaultThemeColors();
        glassHelper.applyThemeSurfaces(isLight, currentAccentColor);
        if (miniEqualizerView != null) {
            miniEqualizerView.setBarColor(isLight ? 0xFF1E293B : 0xFFE2E8F0);
        }
        ambientBackdrop.transitionTo(
                baseBg,
                isLight ? 0x2664748B : 0x451E293B,
                isLight ? 0x1A94A3B8 : 0x330F172A
        );
        setAlbumCardShadow(isLight ? 0x380F172A : 0x99000000);
    }

    private void setAlbumCardShadow(int shadowColor) {
        if (mAlbumCardView != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            mAlbumCardView.setOutlineAmbientShadowColor(shadowColor);
            mAlbumCardView.setOutlineSpotShadowColor(shadowColor);
        }
    }

    private void updateAtmosphereFromBitmap(Bitmap bmp, boolean isDefault) {
        if (appleStyler.isAppleMode()) {
            capsuleSeekDrawable.setColors(0x3DFFFFFF, 0xEBFFFFFF, 0xFF0A0D14);
            playButtonDrawable.setPalette(0xFFFFFFFF, 0x45FFFFFF, 0xFF0E121B);
            return;
        }

        final boolean isLight = isLightThemeActive();
        if (bmp == null || bmp.isRecycled() || isDefault) {
            applyDefaultFullAtmosphere(isLight);
            return;
        }

        Bitmap safeSrc = bmp;
        boolean copied = false;
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && bmp.getConfig() == Bitmap.Config.HARDWARE) {
            safeSrc = bmp.copy(Bitmap.Config.ARGB_8888, false);
            if (safeSrc == null) {
                applyDefaultFullAtmosphere(isLight);
                return;
            }
            copied = true;
        }

        Bitmap tiny = null;
        try {
            tiny = Bitmap.createScaledBitmap(safeSrc, 16, 16, true);
            long rAll = 0, gAll = 0, bAll = 0, countAll = 0;
            int bestVibrantColor = 0;
            float bestSaturation = -1f;
            float[] hsv = new float[3];

            for (int y = 1; y < 15; y++) {
                for (int x = 1; x < 15; x++) {
                    int px = tiny.getPixel(x, y);
                    int r = Color.red(px);
                    int g = Color.green(px);
                    int b = Color.blue(px);
                    rAll += r;
                    gAll += g;
                    bAll += b;
                    countAll++;

                    Color.RGBToHSV(r, g, b, hsv);
                    if (hsv[2] > 0.22f && hsv[2] < 0.94f && hsv[1] > bestSaturation) {
                        bestSaturation = hsv[1];
                        bestVibrantColor = px;
                    }
                }
            }

            int avgColor = countAll > 0
                    ? Color.rgb((int) (rAll / countAll), (int) (gAll / countAll), (int) (bAll / countAll))
                    : 0xFF334155;
            currentAccentColor = (bestSaturation > 0.18f && bestVibrantColor != 0) ? bestVibrantColor : avgColor;

            glassHelper.applyThemeSurfaces(isLight, currentAccentColor);
            if (miniEqualizerView != null) {
                int eqColor = isLight
                        ? ColorUtils.blendARGB(0xFF111622, currentAccentColor, 0.45f)
                        : ColorUtils.blendARGB(0xFFFFFFFF, currentAccentColor, 0.35f);
                miniEqualizerView.setBarColor(eqColor);
            }

            if (isLight) {
                int bgBase = ColorUtils.blendARGB(0xFFF4F6FA, avgColor, 0.12f);
                int glowTop = ColorUtils.setAlphaComponent(currentAccentColor, 64);
                int glowBottom = ColorUtils.setAlphaComponent(avgColor, 46);
                ambientBackdrop.transitionTo(bgBase, glowTop, glowBottom);

                int progressCol = ColorUtils.setAlphaComponent(ColorUtils.blendARGB(0xFF111622, currentAccentColor, 0.35f), 238);
                int trackCol = ColorUtils.setAlphaComponent(ColorUtils.blendARGB(0xFF111622, currentAccentColor, 0.25f), 46);
                capsuleSeekDrawable.setColors(trackCol, progressCol, bgBase);

                int btnFill = ColorUtils.blendARGB(0xFF111622, currentAccentColor, 0.38f);
                playButtonDrawable.setPalette(btnFill, 0x26000000, 0xFFFFFFFF);
            } else {
                int bgBase = ColorUtils.blendARGB(0xFF080B10, avgColor, 0.20f);
                int glowTop = ColorUtils.setAlphaComponent(currentAccentColor, 118);
                int glowBottom = ColorUtils.setAlphaComponent(avgColor, 84);
                ambientBackdrop.transitionTo(bgBase, glowTop, glowBottom);

                int progressCol = ColorUtils.setAlphaComponent(ColorUtils.blendARGB(0xFFFFFFFF, currentAccentColor, 0.22f), 242);
                int trackCol = ColorUtils.setAlphaComponent(ColorUtils.blendARGB(0xFFFFFFFF, currentAccentColor, 0.26f), 70);
                capsuleSeekDrawable.setColors(trackCol, progressCol, bgBase);

                int btnFill = ColorUtils.blendARGB(0xFFFFFFFF, currentAccentColor, 0.18f);
                int iconDark = ColorUtils.blendARGB(0xFF0B0F17, currentAccentColor, 0.35f);
                playButtonDrawable.setPalette(btnFill, 0x45FFFFFF, iconDark);
            }

            setAlbumCardShadow(ColorUtils.setAlphaComponent(currentAccentColor, isLight ? 95 : 175));
        } catch (Exception ignored) {
            capsuleSeekDrawable.applyDefaultThemeColors(isLight ? 0xFFF3F5F9 : 0xFF090C12);
            playButtonDrawable.applyDefaultThemeColors();
        } finally {
            if (tiny != null && tiny != safeSrc && !tiny.isRecycled()) tiny.recycle();
            if (copied && !safeSrc.isRecycled()) safeSrc.recycle();
        }
    }

    private class AmbientBackdropDrawable extends Drawable {
        private final Paint basePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint topGlowPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint bottomGlowPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint vignettePaint = new Paint(Paint.ANTI_ALIAS_FLAG);

        private int curBase, curPrimary, curSecondary;
        private int startBase, startPrimary, startSecondary;
        private int targetBase, targetPrimary, targetSecondary;
        private int lastW = -1, lastH = -1;
        private ValueAnimator colorAnimator;

        AmbientBackdropDrawable() {
            boolean light = isLightThemeActive();
            curBase = targetBase = light ? 0xFFF3F5F9 : 0xFF090C12;
            curPrimary = targetPrimary = light ? 0x266A7B9C : 0x421E2A44;
            curSecondary = targetSecondary = light ? 0x1A8C9AB8 : 0x33151D30;
        }

        void transitionTo(int nextBase, int nextPrimary, int nextSecondary) {
            if (nextBase == targetBase && nextPrimary == targetPrimary && nextSecondary == targetSecondary) return;
            startBase = curBase;
            startPrimary = curPrimary;
            startSecondary = curSecondary;
            targetBase = nextBase;
            targetPrimary = nextPrimary;
            targetSecondary = nextSecondary;

            if (colorAnimator != null) colorAnimator.cancel();
            colorAnimator = ValueAnimator.ofFloat(0f, 1f);
            colorAnimator.setDuration(460L);
            colorAnimator.setInterpolator(new FastOutSlowInInterpolator());
            colorAnimator.addUpdateListener(anim -> {
                float f = (float) anim.getAnimatedValue();
                curBase = ColorUtils.blendARGB(startBase, targetBase, f);
                curPrimary = ColorUtils.blendARGB(startPrimary, targetPrimary, f);
                curSecondary = ColorUtils.blendARGB(startSecondary, targetSecondary, f);
                rebuildShaders(getBounds().width(), getBounds().height());
                invalidateSelf();
            });
            colorAnimator.start();
        }

        private void rebuildShaders(int w, int h) {
            if (w <= 0 || h <= 0) return;
            lastW = w;
            lastH = h;
            float radiusTop = Math.max(w, h) * 0.78f;
            topGlowPaint.setShader(new RadialGradient(
                    w * 0.28f, h * 0.24f, radiusTop,
                    new int[]{curPrimary, ColorUtils.setAlphaComponent(curPrimary, 0)},
                    new float[]{0f, 1f}, Shader.TileMode.CLAMP
            ));

            float radiusBottom = Math.max(w, h) * 0.72f;
            bottomGlowPaint.setShader(new RadialGradient(
                    w * 0.78f, h * 0.62f, radiusBottom,
                    new int[]{curSecondary, ColorUtils.setAlphaComponent(curSecondary, 0)},
                    new float[]{0f, 1f}, Shader.TileMode.CLAMP
            ));

            boolean light = isLightThemeActive();
            vignettePaint.setShader(new LinearGradient(
                    0f, 0f, 0f, h,
                    new int[]{light ? 0x10000000 : 0x38000000, 0x00000000, light ? 0x18000000 : 0x6605070B},
                    new float[]{0f, 0.45f, 1f}, Shader.TileMode.CLAMP
            ));
        }

        @Override
        public void draw(Canvas canvas) {
            Rect b = getBounds();
            int w = b.width();
            int h = b.height();
            if (w <= 0 || h <= 0) return;
            if (w != lastW || h != lastH || topGlowPaint.getShader() == null) rebuildShaders(w, h);
            basePaint.setColor(curBase);
            canvas.drawRect(b, basePaint);
            canvas.drawRect(b, topGlowPaint);
            canvas.drawRect(b, bottomGlowPaint);
            canvas.drawRect(b, vignettePaint);
        }

        @Override
        public void setAlpha(int alpha) {
            basePaint.setAlpha(alpha);
            invalidateSelf();
        }

        @Override
        public void setColorFilter(ColorFilter colorFilter) {
            basePaint.setColorFilter(colorFilter);
            invalidateSelf();
        }

        @Override
        public int getOpacity() {
            return PixelFormat.OPAQUE;
        }
    }

    private class GlassSurfaceHelper {
        void applySurface(View v, int fillColor, int strokeColor, boolean oval, float cornerDp) {
            if (v == null) return;
            GradientDrawable gd = new GradientDrawable();
            if (oval) {
                gd.setShape(GradientDrawable.OVAL);
            } else {
                gd.setShape(GradientDrawable.RECTANGLE);
                gd.setCornerRadius(cornerDp * density);
            }
            gd.setColor(fillColor);
            gd.setStroke(Math.max(1, Math.round(0.8f * density)), strokeColor);
            v.setBackground(gd);
        }

        void applyThemeSurfaces(boolean isLight, int accentTint) {
            int pillFill = isLight
                    ? ColorUtils.blendARGB(0x120F172A, accentTint, 0.12f)
                    : ColorUtils.blendARGB(0x1CFFFFFF, accentTint, 0.14f);
            int pillStroke = isLight ? 0x160F172A : 0x22FFFFFF;
            int subtleTransportFill = isLight ? 0x0A0F172A : 0x10FFFFFF;

            for (View v : new View[]{card16, btnDownloadCard, card94Fav, card94}) {
                applySurface(v, pillFill, pillStroke, true, 0f);
            }
            for (View v : new View[]{card96, card98}) {
                applySurface(v, subtleTransportFill, 0x00000000, true, 0f);
            }
            applySurface(card93, pillFill, pillStroke, false, 24f);
            applySurface(mHeaderStatusPill, pillFill, pillStroke, false, 16f);

            if (dockDivider != null) {
                dockDivider.setBackgroundColor(isLight ? 0x1F0F172A : 0x26FFFFFF);
            }
        }
    }

    private class AppleCapsuleSeekBarDrawable extends Drawable {
        private final boolean isAppleStyle;

        private final Paint trackPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint progressPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint shimmerPaint = new Paint(Paint.ANTI_ALIAS_FLAG);

        // Apple Capsule geometry
        private final RectF trackRect = new RectF();
        private final RectF progRect = new RectF();
        private float currentBarHeight = 5.5f * density;
        private ValueAnimator heightAnimator;

        // Nox Wave geometry
        private final Paint thumbFillPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint thumbRingPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Path wavePath = new Path();
        private float thumbRadius = 6.2f * density;
        private float wavePhase = 0f;
        private float waveAmpFactor = 0f;
        private boolean playing = false;
        private ValueAnimator thumbExpandAnimator;
        private ValueAnimator wavePhaseAnimator;
        private ValueAnimator waveAmpAnimator;

        private ValueAnimator shimmerAnimator;
        private float shimmerPhase = 0f;
        private boolean buffering = false;

        AppleCapsuleSeekBarDrawable(boolean isAppleStyle) {
            this.isAppleStyle = isAppleStyle;
            if (!isAppleStyle) {
                trackPaint.setStyle(Paint.Style.STROKE);
                trackPaint.setStrokeCap(Paint.Cap.ROUND);
                trackPaint.setStrokeWidth(2.2f * density);

                progressPaint.setStyle(Paint.Style.STROKE);
                progressPaint.setStrokeCap(Paint.Cap.ROUND);
                progressPaint.setStrokeJoin(Paint.Join.ROUND);
                progressPaint.setStrokeWidth(2.8f * density);

                shimmerPaint.setStyle(Paint.Style.STROKE);
                shimmerPaint.setStrokeCap(Paint.Cap.ROUND);
                shimmerPaint.setStrokeWidth(2.2f * density);

                thumbFillPaint.setStyle(Paint.Style.FILL);
                thumbRingPaint.setStyle(Paint.Style.STROKE);
                thumbRingPaint.setStrokeWidth(2.3f * density);
            }
            applyDefaultThemeColors(isLightThemeActive() ? 0xFFF3F5F9 : 0xFF090C12);
        }

        void applyDefaultThemeColors(int centerFillColor) {
            if (isLightThemeActive() && !isAppleStyle) {
                setColors(0x280F172A, 0xDE0F172A, centerFillColor);
            } else {
                setColors(0x3DFFFFFF, 0xEBFFFFFF, centerFillColor);
            }
        }

        void setColors(int trackColor, int progressColor, int centerFillColor) {
            trackPaint.setColor(trackColor);
            progressPaint.setColor(progressColor);
            thumbRingPaint.setColor(progressColor);
            thumbFillPaint.setColor(ColorUtils.setAlphaComponent(centerFillColor, 255));
            shimmerPaint.setColor(ColorUtils.setAlphaComponent(progressColor, isAppleStyle ? 130 : 140));
            invalidateSelf();
        }

        void setPlaying(boolean active) {
            if (isAppleStyle || this.playing == active) return;
            this.playing = active;
            updateWaveState();
        }

        void setBuffering(boolean active) {
            if (this.buffering == active) return;
            this.buffering = active;
            if (active) {
                if (shimmerAnimator != null) shimmerAnimator.cancel();
                shimmerAnimator = ValueAnimator.ofFloat(0f, 1f);
                shimmerAnimator.setDuration(1100L);
                shimmerAnimator.setRepeatCount(ValueAnimator.INFINITE);
                shimmerAnimator.setInterpolator(new LinearInterpolator());
                shimmerAnimator.addUpdateListener(anim -> {
                    shimmerPhase = (float) anim.getAnimatedValue();
                    invalidateSelf();
                });
                shimmerAnimator.start();
            } else {
                shimmerPhase = 0f;
                if (shimmerAnimator != null) {
                    shimmerAnimator.cancel();
                    shimmerAnimator = null;
                }
            }
            if (!isAppleStyle) {
                updateWaveState();
            }
            invalidateSelf();
        }

        private void updateWaveState() {
            if (isAppleStyle) return;
            boolean shouldWave = playing && !buffering;
            if (waveAmpAnimator != null) waveAmpAnimator.cancel();
            waveAmpAnimator = ValueAnimator.ofFloat(waveAmpFactor, shouldWave ? 1f : 0f);
            waveAmpAnimator.setDuration(shouldWave ? 260L : 200L);
            waveAmpAnimator.setInterpolator(new FastOutSlowInInterpolator());
            waveAmpAnimator.addUpdateListener(anim -> {
                waveAmpFactor = (float) anim.getAnimatedValue();
                if (!shouldWave && waveAmpFactor <= 0.005f && wavePhaseAnimator != null) {
                    wavePhaseAnimator.cancel();
                    wavePhaseAnimator = null;
                }
                invalidateSelf();
            });
            waveAmpAnimator.start();

            if (shouldWave && (wavePhaseAnimator == null || !wavePhaseAnimator.isRunning())) {
                wavePhaseAnimator = ValueAnimator.ofFloat(0f, (float) (Math.PI * 2.0));
                wavePhaseAnimator.setDuration(1150L);
                wavePhaseAnimator.setRepeatCount(ValueAnimator.INFINITE);
                wavePhaseAnimator.setInterpolator(new LinearInterpolator());
                wavePhaseAnimator.addUpdateListener(anim -> {
                    wavePhase = (float) anim.getAnimatedValue();
                    invalidateSelf();
                });
                wavePhaseAnimator.start();
            }
        }

        void stopAnimations() {
            buffering = false;
            playing = false;
            waveAmpFactor = 0f;
            shimmerPhase = 0f;
            if (shimmerAnimator != null) {
                shimmerAnimator.cancel();
                shimmerAnimator = null;
            }
            if (wavePhaseAnimator != null) {
                wavePhaseAnimator.cancel();
                wavePhaseAnimator = null;
            }
            if (waveAmpAnimator != null) {
                waveAmpAnimator.cancel();
                waveAmpAnimator = null;
            }
            if (heightAnimator != null) {
                heightAnimator.cancel();
                heightAnimator = null;
            }
            if (thumbExpandAnimator != null) {
                thumbExpandAnimator.cancel();
                thumbExpandAnimator = null;
            }
        }

        void setExpanded(boolean expanded) {
            if (isAppleStyle) {
                float target = (expanded ? 9.5f : 5.5f) * density;
                if (heightAnimator != null) heightAnimator.cancel();
                heightAnimator = ValueAnimator.ofFloat(currentBarHeight, target);
                heightAnimator.setDuration(180L);
                heightAnimator.setInterpolator(new FastOutSlowInInterpolator());
                heightAnimator.addUpdateListener(anim -> {
                    currentBarHeight = (float) anim.getAnimatedValue();
                    invalidateSelf();
                });
                heightAnimator.start();
            } else {
                float target = (expanded ? 8.0f : 6.2f) * density;
                if (thumbExpandAnimator != null) thumbExpandAnimator.cancel();
                thumbExpandAnimator = ValueAnimator.ofFloat(thumbRadius, target);
                thumbExpandAnimator.setDuration(160L);
                thumbExpandAnimator.setInterpolator(new FastOutSlowInInterpolator());
                thumbExpandAnimator.addUpdateListener(anim -> {
                    thumbRadius = (float) anim.getAnimatedValue();
                    invalidateSelf();
                });
                thumbExpandAnimator.start();
            }
        }

        @Override
        public int getIntrinsicHeight() {
            return isAppleStyle ? super.getIntrinsicHeight() : Math.round(24 * density);
        }

        @Override
        protected boolean onLevelChange(int level) {
            invalidateSelf();
            return true;
        }

        @Override
        public void draw(Canvas canvas) {
            Rect b = getBounds();
            if (b.width() <= 0 || b.height() <= 0) return;

            if (isAppleStyle) {
                drawAppleCapsule(canvas, b);
            } else {
                drawNoxWave(canvas, b);
            }
        }

        private void drawAppleCapsule(Canvas canvas, Rect b) {
            float cy = b.exactCenterY();
            float halfH = currentBarHeight * 0.5f;
            float radius = halfH;

            trackRect.set(b.left, cy - halfH, b.right, cy + halfH);
            canvas.drawRoundRect(trackRect, radius, radius, trackPaint);

            if (buffering) {
                float w = b.width();
                float segW = w * 0.34f;
                float startX = b.left - segW + ((w + segW) * shimmerPhase);
                float endX = Math.min(b.right, startX + segW);
                float clampedStart = Math.max(b.left, startX);
                if (endX > clampedStart) {
                    progRect.set(clampedStart, cy - halfH, endX, cy + halfH);
                    canvas.drawRoundRect(progRect, radius, radius, shimmerPaint);
                }
            }

            float fraction = Math.max(0f, Math.min(1f, getLevel() / 10000f));
            float totalW = b.width();
            float progW = currentBarHeight + (totalW - currentBarHeight) * fraction;
            if (fraction <= 0f) progW = currentBarHeight;
            progW = Math.min(totalW, progW);

            progRect.set(b.left, cy - halfH, b.left + progW, cy + halfH);
            canvas.drawRoundRect(progRect, radius, radius, progressPaint);
        }

        private void drawNoxWave(Canvas canvas, Rect b) {
            float cy = b.exactCenterY();
            float pad = thumbRadius + (1.5f * density);
            float startX = b.left + pad;
            float endX = Math.max(startX, b.right - pad);
            float fraction = Math.max(0f, Math.min(1f, getLevel() / 10000f));
            float thumbX = startX + (endX - startX) * fraction;

            float rightLineStart = thumbX + thumbRadius;
            if (endX > rightLineStart) {
                canvas.drawLine(rightLineStart, cy, endX, cy, trackPaint);
                if (buffering) {
                    float span = endX - rightLineStart;
                    float segW = span * 0.34f;
                    float sStart = rightLineStart - segW + (span + segW) * shimmerPhase;
                    float cStart = Math.max(rightLineStart, sStart);
                    float cEnd = Math.min(endX, sStart + segW);
                    if (cEnd > cStart) {
                        canvas.drawLine(cStart, cy, cEnd, cy, shimmerPaint);
                    }
                }
            }

            float waveEnd = thumbX - thumbRadius;
            if (waveEnd > startX + 0.5f) {
                float amp = Math.min(3.3f * density, (b.height() * 0.42f) - 2f * density) * waveAmpFactor;
                if (amp <= 0.05f) {
                    canvas.drawLine(startX, cy, waveEnd, cy, progressPaint);
                } else {
                    wavePath.reset();
                    float freq = (float) (2.0 * Math.PI / (24f * density));
                    float taper = 6f * density;
                    float step = Math.max(2f, 1.5f * density);

                    wavePath.moveTo(startX, cy);
                    for (float x = startX + step; x < waveEnd; x += step) {
                        float edge = Math.min(x - startX, waveEnd - x);
                        float env = edge >= taper ? 1f : Math.max(0f, edge / taper);
                        float y = cy + (float) Math.sin((x - startX) * freq - wavePhase) * amp * env;
                        wavePath.lineTo(x, y);
                    }
                    wavePath.lineTo(waveEnd, cy);
                    canvas.drawPath(wavePath, progressPaint);
                }
            }

            canvas.drawCircle(thumbX, cy, thumbRadius, thumbFillPaint);
            canvas.drawCircle(thumbX, cy, thumbRadius, thumbRingPaint);
        }

        @Override
        public void setAlpha(int alpha) {
            trackPaint.setAlpha(alpha);
            progressPaint.setAlpha(alpha);
            thumbRingPaint.setAlpha(alpha);
            invalidateSelf();
        }

        @Override
        public void setColorFilter(ColorFilter colorFilter) {
            trackPaint.setColorFilter(colorFilter);
            progressPaint.setColorFilter(colorFilter);
            thumbRingPaint.setColorFilter(colorFilter);
            invalidateSelf();
        }

        @Override
        public int getOpacity() {
            return PixelFormat.TRANSLUCENT;
        }
    }

    private class ApplePlayButtonDrawable extends Drawable {
        private final Paint fillPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint strokePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint spinnerTrackPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint spinnerArcPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final RectF spinnerRect = new RectF();

        private int baseFillColor = 0xFFFFFFFF;
        private int rimStrokeColor = 0x33FFFFFF;
        private int currentIconColor = 0xFF0E121B;

        private boolean buffering = false;
        private float spinnerAlpha = 0f;
        private float spinnerAngle = 0f;
        private ValueAnimator spinAnimator;
        private ValueAnimator alphaAnimator;

        ApplePlayButtonDrawable() {
            strokePaint.setStyle(Paint.Style.STROKE);
            strokePaint.setStrokeWidth(1.2f * density);
            spinnerTrackPaint.setStyle(Paint.Style.STROKE);
            spinnerTrackPaint.setStrokeWidth(2.6f * density);
            spinnerArcPaint.setStyle(Paint.Style.STROKE);
            spinnerArcPaint.setStrokeWidth(2.6f * density);
            spinnerArcPaint.setStrokeCap(Paint.Cap.ROUND);
            applyDefaultThemeColors();
        }

        void applyDefaultThemeColors() {
            if (isLightThemeActive() && !appleStyler.isAppleMode()) {
                setPalette(0xFF111622, 0x1F000000, 0xFFFFFFFF);
            } else {
                setPalette(0xFFFFFFFF, 0x40FFFFFF, 0xFF0E121B);
            }
        }

        void setPalette(int fillColor, int strokeColor, int iconColor) {
            baseFillColor = fillColor;
            rimStrokeColor = strokeColor;
            currentIconColor = iconColor;
            fillPaint.setColor(baseFillColor);
            strokePaint.setColor(rimStrokeColor);
            if (btnPlay != null) {
                ImageViewCompat.setImageTintMode(btnPlay, PorterDuff.Mode.SRC_IN);
                ImageViewCompat.setImageTintList(btnPlay, ColorStateList.valueOf(iconColor));
            }
            invalidateSelf();
        }

        void setBuffering(boolean active) {
            if (this.buffering == active) return;
            this.buffering = active;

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
        public void draw(Canvas canvas) {
            Rect b = getBounds();
            if (b.width() <= 0 || b.height() <= 0) return;

            float cx = b.exactCenterX();
            float cy = b.exactCenterY();
            float radius = (Math.min(b.width(), b.height()) * 0.5f) - (1f * density);

            fillPaint.setShader(new LinearGradient(
                    0f, b.top, 0f, b.bottom,
                    baseFillColor,
                    ColorUtils.blendARGB(baseFillColor, 0xFF000000, 0.09f),
                    Shader.TileMode.CLAMP
            ));
            canvas.drawCircle(cx, cy, radius, fillPaint);
            canvas.drawCircle(cx, cy, radius - (0.6f * density), strokePaint);

            if (spinnerAlpha > 0.01f) {
                float inset = 5.2f * density;
                float spinRadius = radius - inset;
                spinnerRect.set(cx - spinRadius, cy - spinRadius, cx + spinRadius, cy + spinRadius);

                int trackAlpha = Math.round(45 * spinnerAlpha);
                int arcAlpha = Math.round(240 * spinnerAlpha);
                spinnerTrackPaint.setColor(ColorUtils.setAlphaComponent(currentIconColor, trackAlpha));
                spinnerArcPaint.setColor(ColorUtils.setAlphaComponent(currentIconColor, arcAlpha));

                canvas.drawCircle(cx, cy, spinRadius, spinnerTrackPaint);
                canvas.drawArc(spinnerRect, spinnerAngle - 90f, 245f, false, spinnerArcPaint);
            }
        }

        @Override
        public void setAlpha(int alpha) {
            fillPaint.setAlpha(alpha);
            strokePaint.setAlpha(alpha);
            invalidateSelf();
        }

        @Override
        public void setColorFilter(ColorFilter colorFilter) {
            fillPaint.setColorFilter(colorFilter);
            invalidateSelf();
        }

        @Override
        public int getOpacity() {
            return PixelFormat.TRANSLUCENT;
        }
    }

    private class MiniEqualizerView extends View {
        private final Paint barPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final RectF barRect = new RectF();
        private boolean playing = false;
        private float phase = 0f;
        private ValueAnimator animator;

        MiniEqualizerView(Context ctx) {
            super(ctx);
            barPaint.setColor(0xFFFFFFFF);
        }

        void setBarColor(int color) {
            barPaint.setColor(color);
            invalidate();
        }

        void setPlaying(boolean isPlaying) {
            if (this.playing == isPlaying) return;
            this.playing = isPlaying;
            if (isPlaying) {
                if (animator != null) animator.cancel();
                animator = ValueAnimator.ofFloat(0f, (float) (Math.PI * 2.0));
                animator.setDuration(900L);
                animator.setRepeatCount(ValueAnimator.INFINITE);
                animator.setInterpolator(new LinearInterpolator());
                animator.addUpdateListener(a -> {
                    phase = (float) a.getAnimatedValue();
                    invalidate();
                });
                animator.start();
            } else {
                if (animator != null) {
                    animator.cancel();
                    animator = null;
                }
                invalidate();
            }
        }

        @Override
        protected void onDraw(Canvas canvas) {
            super.onDraw(canvas);
            int w = getWidth();
            int h = getHeight();
            if (w <= 0 || h <= 0) return;

            float barW = w / 5f;
            float gap = barW * 0.8f;
            float totalW = (barW * 3f) + (gap * 2f);
            float startX = (w - totalW) * 0.5f;

            float[] ratios = playing ? new float[]{
                    0.35f + 0.55f * (float) Math.abs(Math.sin(phase)),
                    0.35f + 0.65f * (float) Math.abs(Math.sin(phase + 1.2f)),
                    0.35f + 0.50f * (float) Math.abs(Math.sin(phase + 2.4f))
            } : new float[]{0.32f, 0.52f, 0.28f};

            for (int i = 0; i < 3; i++) {
                float left = startX + i * (barW + gap);
                float barH = h * ratios[i];
                barRect.set(left, h - barH, left + barW, h);
                canvas.drawRoundRect(barRect, barW * 0.5f, barW * 0.5f, barPaint);
            }
        }
    }
}
