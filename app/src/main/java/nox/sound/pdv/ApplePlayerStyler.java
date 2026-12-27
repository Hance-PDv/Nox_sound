package nox.sound.pdv;

import android.animation.ValueAnimator;
import android.annotation.SuppressLint;
import android.app.Activity;
import android.content.Context;
import android.content.res.ColorStateList;
import android.database.ContentObserver;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.ColorFilter;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PixelFormat;
import android.graphics.PorterDuff;
import android.graphics.PorterDuffXfermode;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.drawable.BitmapDrawable;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.LayerDrawable;
import android.graphics.drawable.TransitionDrawable;
import android.media.AudioManager;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.util.DisplayMetrics;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewTreeObserver;
import android.view.Window;
import android.view.WindowManager;
import android.view.animation.OvershootInterpolator;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.SeekBar;
import android.widget.Space;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.content.res.AppCompatResources;
import androidx.appcompat.widget.AppCompatImageView;
import androidx.constraintlayout.widget.ConstraintLayout;
import androidx.constraintlayout.widget.ConstraintSet;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.core.view.WindowInsetsControllerCompat;
import androidx.interpolator.view.animation.FastOutSlowInInterpolator;
import androidx.transition.Fade;
import androidx.transition.TransitionManager;

import com.google.android.material.card.MaterialCardView;

import java.lang.ref.WeakReference;

public class ApplePlayerStyler {

    public static final String VAULT_KEY_PLAYER_STYLE = "player_style";
    public static final String STYLE_APPLE = "apple";
    public static final String STYLE_NOX = "nox";

    private static final long DEFAULT_ARTWORK_GRACE_MS = 180L;
    private static final long COVER_CROSSFADE_MS = 300L;
    private static final long BLUR_CROSSFADE_MS = 350L;
    private static final long LYRICS_TRANSITION_MS = 260L;
    private static final long VOLUME_ANIM_MS = 160L;
    private static final int BLUR_SAMPLE_SIZE = 64;
    private static final int BLUR_RADIUS = 5;
    private static final int MAX_COVER_SIZE_PX = 1024;

    private static final int APPLE_PURE_WHITE = 0xFFFFFFFF;
    private static final int APPLE_SOFT_WHITE = 0xB8FFFFFF;
    private static final int APPLE_GLASS_FILL = 0x22FFFFFF;
    private static final int APPLE_GLASS_STROKE = 0x2EFFFFFF;

    private static Bitmap sCachedDefaultBlur;

    private final Activity activity;
    private final float density;
    private final boolean appleMode;
    private final FastOutSlowInInterpolator smoothInterpolator = new FastOutSlowInInterpolator();
    private final OvershootInterpolator bounceInterpolator = new OvershootInterpolator(1.6f);

    private ImageView imgBlurBg;
    private FrameLayout appleTopCoverContainer;
    private FadingCoverImageView appleTopCoverView;
    private View appleScrimOverlay;
    private View mTopGrabberPill;

    private LinearLayout mAppleVolumeLayout;
    private ImageView imgVolLow;
    private ImageView imgVolHigh;
    private SeekBar seekBarVolume;
    private VolumeCapsuleDrawable volumeCapsuleDrawable;
    private ValueAnimator volumeProgressAnimator;
    private AudioManager audioManager;
    private ContentObserver volumeObserver;
    private int lastObservedVolume = -1;
    private ViewTreeObserver.OnWindowFocusChangeListener focusChangeListener;

    private ConstraintSet appleAlbumSet;
    private ConstraintSet appleLyricsSet;

    private final Handler uiHandler = new Handler(Looper.getMainLooper());
    private Runnable pendingDefaultRunnable;
    private Runnable pendingCoverFinalizeRunnable;
    private Runnable pendingBlurFinalizeRunnable;
    private WeakReference<Bitmap> lastAppliedSourceRef;
    private Drawable currentCoverDrawable;
    private Bitmap currentBlurredBitmap;
    private boolean lastAppliedIsDefault = false;
    private boolean hasAppliedArtworkOnce = false;
    private boolean isShowingLyrics = false;

    private final int[] containerLoc = new int[2];
    private final int[] metaLoc = new int[2];

    public ApplePlayerStyler(Activity activity) {
        this.activity = activity;
        this.density = activity.getResources().getDisplayMetrics().density;
        this.appleMode = STYLE_APPLE.equalsIgnoreCase(readPlayerStyleFromNoxVault(activity));
    }

    public boolean isAppleMode() {
        return appleMode;
    }

    public static boolean isAppleStyleEnabled(Context context) {
        return STYLE_APPLE.equalsIgnoreCase(readPlayerStyleFromNoxVault(context));
    }

    public static int getDownloadIdleIconColor(Context context) {
        return isAppleStyleEnabled(context) ? APPLE_PURE_WHITE : context.getColor(R.color.lumina_text_primary);
    }

    public static int getDownloadActiveTintColor(Context context, int fallbackAccent) {
        return isAppleStyleEnabled(context) ? APPLE_PURE_WHITE : fallbackAccent;
    }

    public static void applyDownloadGlassBackground(Context context, View btnDownload) {
        if (btnDownload == null || !isAppleStyleEnabled(context)) return;
        float d = context.getResources().getDisplayMetrics().density;
        btnDownload.setBackground(createGlassDrawable(d, GradientDrawable.OVAL, 0f, APPLE_GLASS_FILL, APPLE_GLASS_STROKE));
    }

    public static String readPlayerStyleFromNoxVault(Context context) {
        if (context == null) return STYLE_NOX;
        try {
            Context appCtx = context.getApplicationContext() != null ? context.getApplicationContext() : context;
            String style = NoxVault.prefs(appCtx).decodeString(VAULT_KEY_PLAYER_STYLE, STYLE_NOX);
            return style != null ? style : STYLE_NOX;
        } catch (Exception ignored) {}
        return STYLE_NOX;
    }

    private boolean isActivityInvalid() {
        return activity == null || activity.isFinishing() || activity.isDestroyed();
    }

    private int px(float dp) {
        return Math.round(dp * density);
    }

    private static void setVisibility(int visibility, View... views) {
        for (View v : views) {
            if (v != null) v.setVisibility(visibility);
        }
    }

    private static void setViewHeight(@Nullable View view, int heightPx) {
        if (view == null) return;
        ViewGroup.LayoutParams lp = view.getLayoutParams();
        if (lp != null && lp.height != heightPx) {
            lp.height = heightPx;
            view.setLayoutParams(lp);
        }
    }

    private void setTextColor(int color, int... ids) {
        for (int id : ids) {
            TextView tv = activity.findViewById(id);
            if (tv != null) tv.setTextColor(color);
        }
    }

    private static GradientDrawable createGlassDrawable(float density, int shape, float cornerRadiusPx, int fill, int stroke) {
        GradientDrawable gd = new GradientDrawable();
        gd.setShape(shape);
        if (cornerRadiusPx > 0f) {
            gd.setCornerRadius(cornerRadiusPx);
        }
        gd.setColor(fill);
        gd.setStroke(Math.max(1, Math.round(0.8f * density)), stroke);
        return gd;
    }

    private void applyGlassCircle(int viewId, int fill, int stroke) {
        View v = activity.findViewById(viewId);
        if (v != null) {
            v.setBackground(createGlassDrawable(density, GradientDrawable.OVAL, 0f, fill, stroke));
        }
    }

    private void applyGlassPill(int viewId, float cornerDp, int fill, int stroke) {
        View v = activity.findViewById(viewId);
        if (v != null) {
            v.setBackground(createGlassDrawable(density, GradientDrawable.RECTANGLE, cornerDp * density, fill, stroke));
        }
    }

    @SuppressLint("ClickableViewAccessibility")
    private void attachGlassTouchFeedback(int... viewIds) {
        for (int id : viewIds) {
            View v = activity.findViewById(id);
            if (v == null) continue;
            v.setOnTouchListener((view, event) -> {
                switch (event.getActionMasked()) {
                    case MotionEvent.ACTION_DOWN:
                        view.animate().cancel();
                        view.animate()
                                .scaleX(0.93f)
                                .scaleY(0.93f)
                                .setDuration(90L)
                                .setInterpolator(smoothInterpolator)
                                .start();
                        break;
                    case MotionEvent.ACTION_UP:
                    case MotionEvent.ACTION_CANCEL:
                        view.animate().cancel();
                        view.animate()
                                .scaleX(1f)
                                .scaleY(1f)
                                .setDuration(180L)
                                .setInterpolator(bounceInterpolator)
                                .start();
                        break;
                }
                return false;
            });
        }
    }

    private void runEntranceStagger(View... orderedViews) {
        float startOffsetY = px(14f);
        long delay = 40L;
        for (View v : orderedViews) {
            if (v == null || v.getVisibility() != View.VISIBLE) continue;
            v.animate().cancel();
            v.setAlpha(0f);
            v.setTranslationY(startOffsetY);
            v.animate()
                    .alpha(1f)
                    .translationY(0f)
                    .setStartDelay(delay)
                    .setDuration(260L)
                    .setInterpolator(smoothInterpolator)
                    .start();
            delay += 45L;
        }
    }

    private void pulseVolumeIcon(@Nullable View iconView) {
        if (iconView == null) return;
        iconView.animate().cancel();
        iconView.setScaleX(1.15f);
        iconView.setScaleY(1.15f);
        iconView.animate()
                .scaleX(1f)
                .scaleY(1f)
                .setDuration(200L)
                .setInterpolator(smoothInterpolator)
                .start();
    }

    private void animateSeekBarVolumeTo(int targetVolume) {
        if (seekBarVolume == null) return;
        int current = seekBarVolume.getProgress();
        if (current == targetVolume) return;
        cancelVolumeProgressAnim();
        volumeProgressAnimator = ValueAnimator.ofInt(current, targetVolume);
        volumeProgressAnimator.setDuration(VOLUME_ANIM_MS);
        volumeProgressAnimator.setInterpolator(smoothInterpolator);
        volumeProgressAnimator.addUpdateListener(anim -> {
            if (seekBarVolume != null) {
                seekBarVolume.setProgress((int) anim.getAnimatedValue());
            }
        });
        volumeProgressAnimator.start();
    }

    private void cancelVolumeProgressAnim() {
        if (volumeProgressAnimator != null) {
            volumeProgressAnimator.cancel();
            volumeProgressAnimator = null;
        }
    }

    private void applyImmersiveStatusBar() {
        if (isActivityInvalid()) return;
        try {
            Window window = activity.getWindow();
            WindowCompat.setDecorFitsSystemWindows(window, false);
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                WindowManager.LayoutParams lp = window.getAttributes();
                lp.layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES;
                window.setAttributes(lp);
            }
            WindowInsetsControllerCompat controller = WindowCompat.getInsetsController(window, window.getDecorView());
            if (controller != null) {
                controller.setSystemBarsBehavior(WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE);
                controller.hide(WindowInsetsCompat.Type.statusBars());
            }
        } catch (Exception ignored) {}
    }

    private void restoreStatusBar() {
        if (isActivityInvalid()) return;
        try {
            Window window = activity.getWindow();
            WindowInsetsControllerCompat controller = WindowCompat.getInsetsController(window, window.getDecorView());
            if (controller != null) {
                controller.show(WindowInsetsCompat.Type.statusBars());
            }
        } catch (Exception ignored) {}
    }

    public void applyIfEnabled(
            ConstraintLayout constraintMain,
            MaterialCardView mAlbumCardView,
            LinearLayout mTopLayout,
            View mHeaderStatusPill,
            View card16,
            View btnDownloadCard,
            LinearLayout mBottomDockHost,
            View card93
    ) {
        if (!appleMode) return;

        applyImmersiveStatusBar();
        View decorView = activity.getWindow().getDecorView();
        focusChangeListener = hasFocus -> {
            if (hasFocus) applyImmersiveStatusBar();
        };
        decorView.getViewTreeObserver().addOnWindowFocusChangeListener(focusChangeListener);

        LinearLayout linear2 = activity.findViewById(R.id.linear2);
        if (linear2 != null) {
            final int fixedTop = px(10f);
            final int baseBottom = px(22f);
            ViewCompat.setOnApplyWindowInsetsListener(linear2, (v, insets) -> {
                Insets navBars = insets.getInsets(WindowInsetsCompat.Type.navigationBars());
                v.setPadding(v.getPaddingLeft(), fixedTop, v.getPaddingRight(), navBars.bottom + baseBottom);
                return insets;
            });
            ViewCompat.requestApplyInsets(linear2);
        }

        imgBlurBg = activity.findViewById(R.id.img_blur_bg);
        appleTopCoverContainer = activity.findViewById(R.id.appleTopCoverContainer);
        appleScrimOverlay = activity.findViewById(R.id.appleScrimOverlay);
        mTopGrabberPill = activity.findViewById(R.id.mTopGrabberPill);
        mAppleVolumeLayout = activity.findViewById(R.id.mAppleVolumeLayout);
        seekBarVolume = activity.findViewById(R.id.seekBarVolume);

        if (imgBlurBg != null) {
            imgBlurBg.setVisibility(View.VISIBLE);
            if (imgBlurBg.getDrawable() == null) {
                imgBlurBg.setImageDrawable(new ColorDrawable(0xFF0A0D14));
            }
        }

        if (appleTopCoverContainer != null) {
            appleTopCoverContainer.setVisibility(View.VISIBLE);
            appleTopCoverContainer.removeAllViews();
            appleTopCoverView = new FadingCoverImageView(activity);
            appleTopCoverView.setScaleType(ImageView.ScaleType.CENTER_CROP);

            DisplayMetrics dm = activity.getResources().getDisplayMetrics();
            int initialCoverHeight = Math.min(Math.round(dm.widthPixels * 1.08f), Math.round(dm.heightPixels * 0.50f));
            appleTopCoverContainer.addView(appleTopCoverView,
                    new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, initialCoverHeight));

            View metaInfo = activity.findViewById(R.id.layoutSongMetaInfo);
            if (metaInfo != null) {
                metaInfo.addOnLayoutChangeListener((v, l, t, r, b, ol, ot, or, ob) -> adjustCoverHeightToMeta(metaInfo));
                metaInfo.post(() -> adjustCoverHeightToMeta(metaInfo));
            }
        }

        if (appleScrimOverlay != null) {
            appleScrimOverlay.setVisibility(View.VISIBLE);
            appleScrimOverlay.setBackground(new GradientDrawable(
                    GradientDrawable.Orientation.TOP_BOTTOM,
                    new int[]{0x1A06080D, 0x1006080D, 0x7206080D, 0xCC06080D}
            ));
        }

        setVisibility(View.GONE, mHeaderStatusPill, mTopGrabberPill);
        reparentTopButtonsToBottom(mTopLayout, card16, btnDownloadCard, mBottomDockHost, card93);
        setupAppleVolumeBar();
        applyAppleVerticalSpacing();
        applyAppleLightForegrounds();
        attachGlassTouchFeedback(
                R.id.cardview16,
                R.id.btn_download,
                R.id.cardview94_fav,
                R.id.cardview94,
                R.id.cardview93
        );

        View lyricsCard = activity.findViewById(R.id.mLyricsCardView);
        if (lyricsCard instanceof MaterialCardView) {
            MaterialCardView card = (MaterialCardView) lyricsCard;
            card.setCardBackgroundColor(Color.TRANSPARENT);
            card.setCardElevation(0f);
            card.setStrokeWidth(0);
        } else if (lyricsCard != null) {
            lyricsCard.setBackgroundColor(Color.TRANSPARENT);
        }

        if (constraintMain != null) {
            setVisibility(View.GONE, mAlbumCardView);
            buildAppleConstraintSets(constraintMain);
            appleAlbumSet.applyTo(constraintMain);
        }

        runEntranceStagger(
                activity.findViewById(R.id.layoutSongMetaInfo),
                activity.findViewById(R.id.mMediaPlayerControlButtonsLayout),
                mAppleVolumeLayout,
                mBottomDockHost
        );
    }

    private void applyAppleVerticalSpacing() {
        View space120 = activity.findViewById(R.id.space120);
        View space121 = activity.findViewById(R.id.space121);
        View space122 = activity.findViewById(R.id.space122);
        View controlsLayout = activity.findViewById(R.id.mMediaPlayerControlButtonsLayout);

        int seekToControlsGap = px(22f);
        setViewHeight(space120, px(12f));

        if (space121 != null) {
            setViewHeight(space121, seekToControlsGap);
        } else if (controlsLayout != null && controlsLayout.getLayoutParams() instanceof ViewGroup.MarginLayoutParams) {
            ViewGroup.MarginLayoutParams mlp = (ViewGroup.MarginLayoutParams) controlsLayout.getLayoutParams();
            mlp.topMargin = seekToControlsGap;
            controlsLayout.setLayoutParams(mlp);
        }

        if (mAppleVolumeLayout != null && mAppleVolumeLayout.getLayoutParams() instanceof ViewGroup.MarginLayoutParams) {
            ViewGroup.MarginLayoutParams volLp = (ViewGroup.MarginLayoutParams) mAppleVolumeLayout.getLayoutParams();
            volLp.topMargin = px(24f);
            volLp.bottomMargin = px(4f);
            mAppleVolumeLayout.setLayoutParams(volLp);
        }

        setViewHeight(space122, px(16f));
    }

    private void adjustCoverHeightToMeta(View metaInfo) {
        if (appleTopCoverContainer == null || appleTopCoverView == null || metaInfo == null) return;
        appleTopCoverContainer.getLocationInWindow(containerLoc);
        metaInfo.getLocationInWindow(metaLoc);

        int metaTopRelative = metaLoc[1] - containerLoc[1];
        if (metaTopRelative <= 0) return;

        DisplayMetrics dm = activity.getResources().getDisplayMetrics();
        int maxBalancedHeight = Math.round(dm.widthPixels * 1.08f);
        int targetHeight = Math.min(metaTopRelative - px(16f), maxBalancedHeight);

        if (targetHeight > px(180f)) {
            ViewGroup.LayoutParams lp = appleTopCoverView.getLayoutParams();
            if (lp != null && Math.abs(lp.height - targetHeight) > 2) {
                lp.height = targetHeight;
                appleTopCoverView.setLayoutParams(lp);
            }
        }
    }

    private void reparentTopButtonsToBottom(
            LinearLayout mTopLayout,
            View card16,
            View btnDownloadCard,
            LinearLayout mBottomDockHost,
            View card93
    ) {
        if (mTopLayout == null || mBottomDockHost == null) return;

        if (card16 != null && card16.getParent() == mTopLayout) mTopLayout.removeView(card16);
        if (btnDownloadCard != null && btnDownloadCard.getParent() == mTopLayout) mTopLayout.removeView(btnDownloadCard);
        if (card93 != null && card93.getParent() == mBottomDockHost) mBottomDockHost.removeView(card93);

        mBottomDockHost.removeAllViews();
        mBottomDockHost.setGravity(Gravity.CENTER_VERTICAL);

        int actionBtnSize = px(44f);
        if (card16 != null) {
            mBottomDockHost.addView(card16, new LinearLayout.LayoutParams(actionBtnSize, actionBtnSize));
        }
        mBottomDockHost.addView(new Space(activity), new LinearLayout.LayoutParams(0, 1, 1f));
        if (card93 != null) {
            mBottomDockHost.addView(card93);
        }
        mBottomDockHost.addView(new Space(activity), new LinearLayout.LayoutParams(0, 1, 1f));
        if (btnDownloadCard != null) {
            mBottomDockHost.addView(btnDownloadCard, new LinearLayout.LayoutParams(actionBtnSize, actionBtnSize));
        }
    }

    private void setupAppleVolumeBar() {
        if (mAppleVolumeLayout == null || seekBarVolume == null) return;
        mAppleVolumeLayout.setVisibility(View.VISIBLE);

        imgVolLow = activity.findViewById(R.id.imgVolumeLow);
        imgVolHigh = activity.findViewById(R.id.imgVolumeHigh);
        if (imgVolLow != null) imgVolLow.setImageDrawable(new SpeakerIconDrawable(false, 0xB3FFFFFF));
        if (imgVolHigh != null) imgVolHigh.setImageDrawable(new SpeakerIconDrawable(true, 0xB3FFFFFF));

        volumeCapsuleDrawable = new VolumeCapsuleDrawable();
        seekBarVolume.setPadding(0, 0, 0, 0);
        seekBarVolume.setSplitTrack(false);
        seekBarVolume.setThumb(new ColorDrawable(Color.TRANSPARENT));
        seekBarVolume.setThumbOffset(0);
        seekBarVolume.setProgressDrawable(volumeCapsuleDrawable);

        audioManager = (AudioManager) activity.getSystemService(Context.AUDIO_SERVICE);
        if (audioManager != null) {
            int maxVol = Math.max(1, audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC));
            int curVol = audioManager.getStreamVolume(AudioManager.STREAM_MUSIC);
            seekBarVolume.setMax(maxVol);
            seekBarVolume.setProgress(curVol);
            lastObservedVolume = curVol;
        }

        seekBarVolume.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                if (fromUser && audioManager != null) {
                    audioManager.setStreamVolume(AudioManager.STREAM_MUSIC, progress, 0);
                    int max = seekBar.getMax();
                    if (progress == 0 && lastObservedVolume > 0) {
                        pulseVolumeIcon(imgVolLow);
                    } else if (progress == max && lastObservedVolume < max) {
                        pulseVolumeIcon(imgVolHigh);
                    }
                    lastObservedVolume = progress;
                }
            }

            @Override
            public void onStartTrackingTouch(SeekBar seekBar) {
                cancelVolumeProgressAnim();
                if (volumeCapsuleDrawable != null) volumeCapsuleDrawable.setExpanded(true);
            }

            @Override
            public void onStopTrackingTouch(SeekBar seekBar) {
                if (volumeCapsuleDrawable != null) volumeCapsuleDrawable.setExpanded(false);
            }
        });

        volumeObserver = new ContentObserver(uiHandler) {
            @Override
            public void onChange(boolean selfChange) {
                if (audioManager == null || seekBarVolume == null) return;
                int newVol = audioManager.getStreamVolume(AudioManager.STREAM_MUSIC);
                if (newVol == lastObservedVolume) return;
                int max = seekBarVolume.getMax();
                if (newVol == 0 && lastObservedVolume > 0) {
                    pulseVolumeIcon(imgVolLow);
                } else if (newVol == max && lastObservedVolume < max) {
                    pulseVolumeIcon(imgVolHigh);
                }
                lastObservedVolume = newVol;
                animateSeekBarVolumeTo(newVol);
            }
        };
        try {
            activity.getContentResolver().registerContentObserver(Settings.System.CONTENT_URI, true, volumeObserver);
        } catch (Exception ignored) {}
    }

    private void applyAppleLightForegrounds() {
        setTextColor(APPLE_PURE_WHITE, R.id.titlef, R.id.text1);
        setTextColor(APPLE_SOFT_WHITE, R.id.artf, R.id.pros, R.id.time);

        ColorStateList whiteTint = ColorStateList.valueOf(APPLE_PURE_WHITE);
        int[] tintIds = {
                R.id.img_back, R.id.img_download, R.id.fave, R.id.repeat,
                R.id.back, R.id.next, R.id.btn_lyrics, R.id.sleep
        };
        for (int id : tintIds) {
            ImageView iv = activity.findViewById(id);
            if (iv != null) {
                iv.clearColorFilter();
                iv.setImageTintMode(PorterDuff.Mode.SRC_IN);
                iv.setImageTintList(whiteTint);
            }
        }

        applyGlassCircle(R.id.cardview16, APPLE_GLASS_FILL, APPLE_GLASS_STROKE);
        applyGlassCircle(R.id.btn_download, APPLE_GLASS_FILL, APPLE_GLASS_STROKE);
        applyGlassCircle(R.id.cardview94_fav, APPLE_GLASS_FILL, APPLE_GLASS_STROKE);
        applyGlassCircle(R.id.cardview94, APPLE_GLASS_FILL, APPLE_GLASS_STROKE);
        applyGlassCircle(R.id.cardview96, 0x14FFFFFF, 0x00000000);
        applyGlassCircle(R.id.cardview98, 0x14FFFFFF, 0x00000000);
        applyGlassPill(R.id.cardview93, 24f, APPLE_GLASS_FILL, APPLE_GLASS_STROKE);

        View divider = activity.findViewById(R.id.view124);
        if (divider != null) divider.setBackgroundColor(0x33FFFFFF);
    }

    private ConstraintSet createBaseAppleSet(ConstraintLayout constraintMain) {
        ConstraintSet set = new ConstraintSet();
        set.clone(constraintMain);
        set.setVisibility(R.id.mAlbumCardView, View.GONE);
        set.clear(R.id.layoutSongMetaInfo, ConstraintSet.TOP);
        set.connect(R.id.layoutSongMetaInfo, ConstraintSet.BOTTOM, ConstraintSet.PARENT_ID, ConstraintSet.BOTTOM, 0);
        set.connect(R.id.layoutSongMetaInfo, ConstraintSet.START, ConstraintSet.PARENT_ID, ConstraintSet.START, 0);
        set.connect(R.id.layoutSongMetaInfo, ConstraintSet.END, ConstraintSet.PARENT_ID, ConstraintSet.END, 0);
        return set;
    }

    private void buildAppleConstraintSets(ConstraintLayout constraintMain) {
        appleAlbumSet = createBaseAppleSet(constraintMain);
        appleAlbumSet.setVisibility(R.id.mLyricsCardView, View.GONE);

        appleLyricsSet = createBaseAppleSet(constraintMain);
        appleLyricsSet.setVisibility(R.id.mLyricsCardView, View.VISIBLE);
        appleLyricsSet.connect(R.id.mLyricsCardView, ConstraintSet.TOP, ConstraintSet.PARENT_ID, ConstraintSet.TOP, px(16f));
        appleLyricsSet.connect(R.id.mLyricsCardView, ConstraintSet.BOTTOM, R.id.layoutSongMetaInfo, ConstraintSet.TOP, px(12f));
        appleLyricsSet.connect(R.id.mLyricsCardView, ConstraintSet.START, ConstraintSet.PARENT_ID, ConstraintSet.START, 0);
        appleLyricsSet.connect(R.id.mLyricsCardView, ConstraintSet.END, ConstraintSet.PARENT_ID, ConstraintSet.END, 0);
    }

    public void updateArtwork(Bitmap bmp, boolean isDefault) {
        if (!appleMode) return;

        boolean effectiveDefault = isDefault || !isBitmapAlive(bmp);
        if (effectiveDefault) {
            if (hasAppliedArtworkOnce && lastAppliedIsDefault && isDrawableSafe(currentCoverDrawable, true)) {
                return;
            }
            if (pendingDefaultRunnable == null) {
                pendingDefaultRunnable = () -> {
                    pendingDefaultRunnable = null;
                    commitArtworkImmediate(null, true);
                };
                uiHandler.postDelayed(pendingDefaultRunnable, DEFAULT_ARTWORK_GRACE_MS);
            }
            return;
        }

        if (pendingDefaultRunnable != null) {
            uiHandler.removeCallbacks(pendingDefaultRunnable);
            pendingDefaultRunnable = null;
        }

        Bitmap prevSource = lastAppliedSourceRef != null ? lastAppliedSourceRef.get() : null;
        if (hasAppliedArtworkOnce && !lastAppliedIsDefault && bmp == prevSource
                && isDrawableSafe(currentCoverDrawable, true)) {
            return;
        }
        commitArtworkImmediate(bmp, false);
    }

    private void commitArtworkImmediate(@Nullable Bitmap bmp, boolean isDefault) {
        if (isActivityInvalid()) return;

        Bitmap ownedCover = null;
        boolean effectiveDefault = isDefault;
        if (!effectiveDefault) {
            ownedCover = toSafeSoftwareCopy(bmp);
            if (ownedCover == null) {
                effectiveDefault = true;
            }
        }

        boolean firstPaint = !hasAppliedArtworkOnce;
        hasAppliedArtworkOnce = true;
        lastAppliedIsDefault = effectiveDefault;
        lastAppliedSourceRef = effectiveDefault ? null : new WeakReference<>(bmp);

        if (appleTopCoverView != null) {
            Drawable nextCover = buildCoverDrawable(ownedCover, effectiveDefault);
            if (nextCover != null) {
                applyCoverDrawableNow(nextCover, firstPaint);
            }
        }

        if (imgBlurBg != null) {
            Bitmap nextBlur = effectiveDefault ? getOrCreateDefaultBlur() : createFastBlurBitmap(ownedCover);
            if (isBitmapDrawable(nextBlur)) {
                applyBlurBitmapNow(nextBlur, firstPaint);
            }
        }
    }

    @Nullable
    private Drawable buildCoverDrawable(@Nullable Bitmap ownedBmp, boolean isDefault) {
        if (isDefault) {
            Drawable d = AppCompatResources.getDrawable(activity, R.drawable.default_music_image);
            if (d != null) {
                Drawable mutated = d.mutate();
                mutated.setColorFilter(0xCCFFFFFF, PorterDuff.Mode.SRC_IN);
                return isDrawableSafe(mutated, true) ? mutated : null;
            }
            return null;
        }
        if (!isBitmapDrawable(ownedBmp)) return null;
        return new BitmapDrawable(activity.getResources(), ownedBmp);
    }

    private void applyCoverDrawableNow(@NonNull Drawable nextCover, boolean immediate) {
        if (appleTopCoverView == null || !isDrawableSafe(nextCover, true)) return;

        if (pendingCoverFinalizeRunnable != null) {
            uiHandler.removeCallbacks(pendingCoverFinalizeRunnable);
            pendingCoverFinalizeRunnable = null;
        }

        Drawable prevCover = currentCoverDrawable;
        currentCoverDrawable = nextCover;

        if (immediate || prevCover == null || !isDrawableSafe(prevCover, true)) {
            appleTopCoverView.clearColorFilter();
            appleTopCoverView.setImageDrawable(nextCover);
            return;
        }

        appleTopCoverView.clearColorFilter();
        TransitionDrawable td = new TransitionDrawable(new Drawable[]{prevCover, nextCover});
        td.setCrossFadeEnabled(true);
        appleTopCoverView.setImageDrawable(td);
        td.startTransition((int) COVER_CROSSFADE_MS);

        final Drawable finalNext = nextCover;
        pendingCoverFinalizeRunnable = () -> {
            pendingCoverFinalizeRunnable = null;
            if (!isActivityInvalid()
                    && appleTopCoverView != null
                    && currentCoverDrawable == finalNext
                    && isDrawableSafe(finalNext, true)) {
                appleTopCoverView.setImageDrawable(finalNext);
            }
        };
        uiHandler.postDelayed(pendingCoverFinalizeRunnable, COVER_CROSSFADE_MS + 40L);

        if (!isShowingLyrics) {
            appleTopCoverView.animate().cancel();
            appleTopCoverView.setScaleX(1.04f);
            appleTopCoverView.setScaleY(1.04f);
            appleTopCoverView.animate()
                    .scaleX(1f)
                    .scaleY(1f)
                    .setDuration(COVER_CROSSFADE_MS)
                    .setInterpolator(smoothInterpolator)
                    .start();
        }
    }

    private void applyBlurBitmapNow(Bitmap nextBlur, boolean immediate) {
        if (imgBlurBg == null || !isBitmapDrawable(nextBlur)) return;

        if (pendingBlurFinalizeRunnable != null) {
            uiHandler.removeCallbacks(pendingBlurFinalizeRunnable);
            pendingBlurFinalizeRunnable = null;
        }

        Bitmap prevBlur = currentBlurredBitmap;
        currentBlurredBitmap = nextBlur;

        BitmapDrawable nextDrawable = new BitmapDrawable(activity.getResources(), nextBlur);
        if (immediate || !isBitmapDrawable(prevBlur) || prevBlur == nextBlur) {
            imgBlurBg.setImageDrawable(nextDrawable);
            return;
        }

        BitmapDrawable prevDrawable = new BitmapDrawable(activity.getResources(), prevBlur);
        TransitionDrawable td = new TransitionDrawable(new Drawable[]{prevDrawable, nextDrawable});
        td.setCrossFadeEnabled(false);
        imgBlurBg.setImageDrawable(td);
        td.startTransition((int) BLUR_CROSSFADE_MS);

        final Bitmap finalNextBlur = nextBlur;
        final BitmapDrawable finalNextDrawable = nextDrawable;
        pendingBlurFinalizeRunnable = () -> {
            pendingBlurFinalizeRunnable = null;
            if (!isActivityInvalid()
                    && imgBlurBg != null
                    && currentBlurredBitmap == finalNextBlur
                    && isBitmapDrawable(finalNextBlur)) {
                imgBlurBg.setImageDrawable(finalNextDrawable);
            }
        };
        uiHandler.postDelayed(pendingBlurFinalizeRunnable, BLUR_CROSSFADE_MS + 40L);
    }

    private Bitmap getOrCreateDefaultBlur() {
        if (isBitmapDrawable(sCachedDefaultBlur)) {
            return sCachedDefaultBlur;
        }
        try {
            Bitmap rawDefault = BitmapFactory.decodeResource(activity.getResources(), R.drawable.default_music_image);
            if (isBitmapAlive(rawDefault)) {
                sCachedDefaultBlur = createFastBlurBitmap(rawDefault);
            }
        } catch (Exception ignored) {}
        return sCachedDefaultBlur;
    }

    @Nullable
    private static Bitmap toSafeSoftwareCopy(@Nullable Bitmap src) {
        if (!isBitmapAlive(src)) return null;
        try {
            boolean isHardware = Build.VERSION.SDK_INT >= Build.VERSION_CODES.O
                    && src.getConfig() == Bitmap.Config.HARDWARE;
            int w = src.getWidth();
            int h = src.getHeight();
            int maxDim = Math.max(w, h);

            Bitmap result;
            if (!isHardware && maxDim > MAX_COVER_SIZE_PX) {
                float scale = (float) MAX_COVER_SIZE_PX / (float) maxDim;
                int targetW = Math.max(1, Math.round(w * scale));
                int targetH = Math.max(1, Math.round(h * scale));
                if (src.getConfig() == Bitmap.Config.ARGB_8888 && src.hasAlpha() && !src.isPremultiplied()) {
                    Bitmap mutable = src.copy(Bitmap.Config.ARGB_8888, true);
                    if (!isBitmapAlive(mutable)) return null;
                    mutable.setPremultiplied(true);
                    Bitmap scaled = Bitmap.createScaledBitmap(mutable, targetW, targetH, true);
                    if (scaled != mutable) mutable.recycle();
                    result = scaled;
                } else {
                    result = Bitmap.createBitmap(targetW, targetH, Bitmap.Config.ARGB_8888);
                    Canvas c = new Canvas(result);
                    Paint p = new Paint(Paint.FILTER_BITMAP_FLAG | Paint.ANTI_ALIAS_FLAG);
                    c.drawBitmap(src, null, new Rect(0, 0, targetW, targetH), p);
                }
            } else {
                Bitmap copy = src.copy(Bitmap.Config.ARGB_8888, false);
                if (!isBitmapAlive(copy)) return null;
                if (copy.hasAlpha() && !copy.isPremultiplied()) {
                    Bitmap mutable = copy.copy(Bitmap.Config.ARGB_8888, true);
                    copy.recycle();
                    if (!isBitmapAlive(mutable)) return null;
                    mutable.setPremultiplied(true);
                    copy = mutable;
                }
                int copyMax = Math.max(copy.getWidth(), copy.getHeight());
                if (copyMax > MAX_COVER_SIZE_PX) {
                    float scale = (float) MAX_COVER_SIZE_PX / (float) copyMax;
                    int targetW = Math.max(1, Math.round(copy.getWidth() * scale));
                    int targetH = Math.max(1, Math.round(copy.getHeight() * scale));
                    Bitmap scaled = Bitmap.createScaledBitmap(copy, targetW, targetH, true);
                    if (scaled != copy) copy.recycle();
                    result = scaled;
                } else {
                    result = copy;
                }
            }

            return isBitmapDrawable(result) ? result : null;
        } catch (Throwable ignored) {
            return null;
        }
    }

    private static boolean isBitmapAlive(@Nullable Bitmap bmp) {
        return bmp != null && !bmp.isRecycled() && bmp.getWidth() > 0 && bmp.getHeight() > 0;
    }

    private static boolean isBitmapDrawable(@Nullable Bitmap bmp) {
        if (!isBitmapAlive(bmp)) return false;
        return !(bmp.getConfig() == Bitmap.Config.ARGB_8888 && bmp.hasAlpha() && !bmp.isPremultiplied());
    }

    private static boolean isDrawableSafe(@Nullable Drawable d, boolean hardwareCanvas) {
        if (d == null) return false;
        if (d instanceof BitmapDrawable) {
            Bitmap b = ((BitmapDrawable) d).getBitmap();
            if (!isBitmapDrawable(b)) return false;
            if (!hardwareCanvas
                    && Build.VERSION.SDK_INT >= Build.VERSION_CODES.O
                    && b.getConfig() == Bitmap.Config.HARDWARE) {
                return false;
            }
            return true;
        }
        if (d instanceof LayerDrawable) {
            LayerDrawable ld = (LayerDrawable) d;
            int count = ld.getNumberOfLayers();
            for (int i = 0; i < count; i++) {
                if (!isDrawableSafe(ld.getDrawable(i), hardwareCanvas)) {
                    return false;
                }
            }
        }
        return true;
    }

    @Nullable
    private static Bitmap createFastBlurBitmap(@Nullable Bitmap src) {
        if (!isBitmapAlive(src)) {
            return null;
        }
        final int w = BLUR_SAMPLE_SIZE;
        final int h = BLUR_SAMPLE_SIZE;

        Bitmap drawableSrc = src;
        Bitmap tempCopy = null;
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O
                && src.getConfig() == Bitmap.Config.HARDWARE) {
            tempCopy = toSafeSoftwareCopy(src);
            if (tempCopy == null) return null;
            drawableSrc = tempCopy;
        }

        try {
            Bitmap small = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
            Canvas canvas = new Canvas(small);
            Paint paint = new Paint(Paint.FILTER_BITMAP_FLAG | Paint.ANTI_ALIAS_FLAG);
            canvas.drawBitmap(drawableSrc, null, new Rect(0, 0, w, h), paint);

            int[] pix = new int[w * h];
            int[] tmp = new int[w * h];
            small.getPixels(pix, 0, w, 0, 0, w, h);

            final int radius = BLUR_RADIUS;
            final int div = radius * 2 + 1;

            for (int pass = 0; pass < 3; pass++) {
                boxBlurPass(pix, tmp, h, w, w, 1, radius, div);
                boxBlurPass(tmp, pix, w, h, 1, w, radius, div);
            }

            small.setPixels(pix, 0, w, 0, 0, w, h);
            return isBitmapDrawable(small) ? small : null;
        } catch (Throwable ignored) {
            return null;
        } finally {
            if (tempCopy != null && !tempCopy.isRecycled()) {
                tempCopy.recycle();
            }
        }
    }

    private static void boxBlurPass(int[] src, int[] dst, int outerCount, int innerCount,
                                    int outerStride, int innerStride, int radius, int div) {
        for (int outer = 0; outer < outerCount; outer++) {
            int base = outer * outerStride;
            int rSum = 0, gSum = 0, bSum = 0;

            for (int i = -radius; i <= radius; i++) {
                int idx = Math.max(0, Math.min(innerCount - 1, i));
                int c = src[base + idx * innerStride];
                rSum += (c >> 16) & 0xFF;
                gSum += (c >> 8) & 0xFF;
                bSum += c & 0xFF;
            }

            for (int j = 0; j < innerCount; j++) {
                dst[base + j * innerStride] = 0xFF000000
                        | ((rSum / div) << 16)
                        | ((gSum / div) << 8)
                        | (bSum / div);

                int outIdx = Math.max(0, j - radius);
                int inIdx = Math.min(innerCount - 1, j + radius + 1);
                int cOut = src[base + outIdx * innerStride];
                int cIn = src[base + inIdx * innerStride];

                rSum += ((cIn >> 16) & 0xFF) - ((cOut >> 16) & 0xFF);
                gSum += ((cIn >> 8) & 0xFF) - ((cOut >> 8) & 0xFF);
                bSum += (cIn & 0xFF) - (cOut & 0xFF);
            }
        }
    }

    public void onLyricsModeChanged(ConstraintLayout constraintMain, boolean showingLyrics) {
        if (!appleMode || constraintMain == null) return;
        isShowingLyrics = showingLyrics;

        if (appleTopCoverView != null) {
            appleTopCoverView.animate().cancel();
            appleTopCoverView.animate()
                    .alpha(showingLyrics ? 0f : 1f)
                    .translationY(showingLyrics ? -px(18f) : 0f)
                    .scaleX(showingLyrics ? 0.96f : 1f)
                    .scaleY(showingLyrics ? 0.96f : 1f)
                    .setDuration(LYRICS_TRANSITION_MS)
                    .setInterpolator(smoothInterpolator)
                    .start();
        }

        View lyricsCard = activity.findViewById(R.id.mLyricsCardView);
        Fade fadeTransition = new Fade();
        fadeTransition.setDuration(LYRICS_TRANSITION_MS);
        fadeTransition.setInterpolator(smoothInterpolator);
        TransitionManager.beginDelayedTransition(constraintMain, fadeTransition);

        if (showingLyrics && appleLyricsSet != null) {
            appleLyricsSet.applyTo(constraintMain);
            if (lyricsCard != null) {
                lyricsCard.animate().cancel();
                lyricsCard.setTranslationY(px(20f));
                lyricsCard.setAlpha(0f);
                lyricsCard.animate()
                        .translationY(0f)
                        .alpha(1f)
                        .setDuration(LYRICS_TRANSITION_MS)
                        .setInterpolator(smoothInterpolator)
                        .start();
            }
        } else if (appleAlbumSet != null) {
            if (lyricsCard != null) {
                lyricsCard.animate().cancel();
                lyricsCard.setTranslationY(0f);
                lyricsCard.setAlpha(1f);
            }
            appleAlbumSet.applyTo(constraintMain);
        }
    }

    public void detach() {
        uiHandler.removeCallbacksAndMessages(null);
        pendingDefaultRunnable = null;
        pendingCoverFinalizeRunnable = null;
        pendingBlurFinalizeRunnable = null;
        lastAppliedSourceRef = null;
        currentCoverDrawable = null;
        currentBlurredBitmap = null;
        hasAppliedArtworkOnce = false;

        cancelVolumeProgressAnim();
        if (volumeCapsuleDrawable != null) {
            volumeCapsuleDrawable.stopAnimations();
        }
        if (appleTopCoverView != null) {
            appleTopCoverView.animate().cancel();
        }
        if (imgVolLow != null) {
            imgVolLow.animate().cancel();
        }
        if (imgVolHigh != null) {
            imgVolHigh.animate().cancel();
        }
        if (volumeObserver != null) {
            try {
                activity.getContentResolver().unregisterContentObserver(volumeObserver);
            } catch (Exception ignored) {}
            volumeObserver = null;
        }
        if (focusChangeListener != null && activity != null) {
            try {
                activity.getWindow().getDecorView().getViewTreeObserver()
                        .removeOnWindowFocusChangeListener(focusChangeListener);
            } catch (Exception ignored) {}
            focusChangeListener = null;
        }
        if (appleMode) {
            restoreStatusBar();
        }
    }

    private static class FadingCoverImageView extends AppCompatImageView {
        private final Paint maskPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private LinearGradient fadeShader;
        private int lastW = -1;
        private int lastH = -1;

        FadingCoverImageView(Context context) {
            super(context);
            setLayerType(View.LAYER_TYPE_HARDWARE, null);
            maskPaint.setXfermode(new PorterDuffXfermode(PorterDuff.Mode.DST_IN));
        }

        @Override
        protected void onDraw(Canvas canvas) {
            int w = getWidth();
            int h = getHeight();
            if (w <= 0 || h <= 0) {
                return;
            }
            Drawable d = getDrawable();
            if (!isDrawableSafe(d, canvas.isHardwareAccelerated())) {
                return;
            }
            if (w != lastW || h != lastH || fadeShader == null) {
                lastW = w;
                lastH = h;
                fadeShader = new LinearGradient(
                        0f, 0f, 0f, h,
                        new int[]{0xFFFFFFFF, 0xFFFFFFFF, 0xADFFFFFF, 0x00FFFFFF},
                        new float[]{0f, 0.72f, 0.88f, 1.0f},
                        Shader.TileMode.CLAMP
                );
                maskPaint.setShader(fadeShader);
            }
            super.onDraw(canvas);
            canvas.drawRect(0f, 0f, w, h, maskPaint);
        }
    }

    private class VolumeCapsuleDrawable extends Drawable {
        private final Paint trackPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint progressPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final RectF rect = new RectF();
        private float barHeight = 4.5f * density;
        private ValueAnimator heightAnim;

        VolumeCapsuleDrawable() {
            trackPaint.setColor(0x3DFFFFFF);
            progressPaint.setColor(0xEBFFFFFF);
        }

        void setExpanded(boolean expanded) {
            float target = (expanded ? 8.0f : 4.5f) * density;
            if (heightAnim != null) heightAnim.cancel();
            heightAnim = ValueAnimator.ofFloat(barHeight, target);
            heightAnim.setDuration(VOLUME_ANIM_MS);
            heightAnim.setInterpolator(smoothInterpolator);
            heightAnim.addUpdateListener(a -> {
                barHeight = (float) a.getAnimatedValue();
                invalidateSelf();
            });
            heightAnim.start();
        }

        void stopAnimations() {
            if (heightAnim != null) {
                heightAnim.cancel();
                heightAnim = null;
            }
        }

        @Override
        protected boolean onLevelChange(int level) {
            invalidateSelf();
            return true;
        }

        @Override
        public void draw(@NonNull Canvas canvas) {
            Rect b = getBounds();
            if (b.width() <= 0 || b.height() <= 0) return;
            float cy = b.exactCenterY();
            float halfH = barHeight * 0.5f;

            rect.set(b.left, cy - halfH, b.right, cy + halfH);
            canvas.drawRoundRect(rect, halfH, halfH, trackPaint);

            float fraction = Math.max(0f, Math.min(1f, getLevel() / 10000f));
            float progW = fraction <= 0f ? barHeight : (barHeight + (b.width() - barHeight) * fraction);
            rect.set(b.left, cy - halfH, b.left + Math.min(b.width(), progW), cy + halfH);
            canvas.drawRoundRect(rect, halfH, halfH, progressPaint);
        }

        @Override
        public void setAlpha(int alpha) {
            trackPaint.setAlpha(alpha);
            progressPaint.setAlpha(alpha);
        }

        @Override
        public void setColorFilter(ColorFilter colorFilter) {
            trackPaint.setColorFilter(colorFilter);
            progressPaint.setColorFilter(colorFilter);
        }

        @Override
        public int getOpacity() {
            return PixelFormat.TRANSLUCENT;
        }
    }

    private static class SpeakerIconDrawable extends Drawable {
        private final boolean highVolume;
        private final Paint fillPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint wavePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Path speakerPath = new Path();
        private final RectF arcRect = new RectF();

        SpeakerIconDrawable(boolean highVolume, int color) {
            this.highVolume = highVolume;
            fillPaint.setColor(color);
            fillPaint.setStyle(Paint.Style.FILL);
            wavePaint.setColor(color);
            wavePaint.setStyle(Paint.Style.STROKE);
            wavePaint.setStrokeCap(Paint.Cap.ROUND);
        }

        @Override
        public void draw(@NonNull Canvas canvas) {
            Rect b = getBounds();
            float w = b.width();
            float h = b.height();
            if (w <= 0 || h <= 0) return;

            wavePaint.setStrokeWidth(Math.max(1.5f, w * 0.09f));
            speakerPath.reset();
            speakerPath.moveTo(w * 0.14f, h * 0.38f);
            speakerPath.lineTo(w * 0.30f, h * 0.38f);
            speakerPath.lineTo(w * 0.50f, h * 0.22f);
            speakerPath.lineTo(w * 0.50f, h * 0.78f);
            speakerPath.lineTo(w * 0.30f, h * 0.62f);
            speakerPath.lineTo(w * 0.14f, h * 0.62f);
            speakerPath.close();
            canvas.drawPath(speakerPath, fillPaint);

            float cx = w * 0.52f;
            float cy = h * 0.50f;
            float r1 = w * 0.18f;
            arcRect.set(cx - r1, cy - r1, cx + r1, cy + r1);
            canvas.drawArc(arcRect, -42f, 84f, false, wavePaint);

            if (highVolume) {
                float r2 = w * 0.34f;
                arcRect.set(cx - r2, cy - r2, cx + r2, cy + r2);
                canvas.drawArc(arcRect, -45f, 90f, false, wavePaint);
            }
        }

        @Override
        public void setAlpha(int alpha) {
            fillPaint.setAlpha(alpha);
            wavePaint.setAlpha(alpha);
        }

        @Override
        public void setColorFilter(ColorFilter colorFilter) {
            fillPaint.setColorFilter(colorFilter);
            wavePaint.setColorFilter(colorFilter);
        }

        @Override
        public int getOpacity() {
            return PixelFormat.TRANSLUCENT;
        }
    }
}
