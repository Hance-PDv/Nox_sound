package nox.sound.pdv;

import android.animation.ValueAnimator;
import android.app.Activity;
import android.graphics.Bitmap;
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
import android.graphics.Typeface;
import android.graphics.drawable.BitmapDrawable;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewTreeObserver;
import android.view.Window;
import android.view.WindowManager;
import android.view.animation.DecelerateInterpolator;
import android.view.animation.LinearInterpolator;
import android.view.animation.OvershootInterpolator;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.core.content.ContextCompat;
import androidx.core.graphics.ColorUtils;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.core.view.WindowInsetsControllerCompat;
import androidx.core.widget.NestedScrollView;
import androidx.interpolator.view.animation.FastOutSlowInInterpolator;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Random;

public class MixPageHelper {

    private static final String PAYLOAD_PLAY_STATE = "PLAY_STATE";
    private static final float TWO_PI = (float) (Math.PI * 2.0);

    private final Activity activity;
    private final float density;
    private final Random random = new Random();

    private View rootLayout, viewGradientBg, topBarMix, btnBackMix, btnPlayAllMix, btnShuffleMix, mixScrollContainer;
    private NestedScrollView scrollMixPage;
    private TextView tvTopBarCategory, tvMixTitle, tvMixSubtitle, tvEmptyMixHint;
    private ImageView imgMixCover;
    private ProgressBar progressMixLoading;
    private RecyclerView rvMixTracks;

    private MiniPlayerController miniPlayerController;
    private MixTracksAdapter tracksAdapter;
    private MixManager mixManager;
    private HashMap<String, Object> mixMeta;
    private final ArrayList<HashMap<String, Object>> mixTracks = new ArrayList<>();

    private Typeface fontBold = Typeface.DEFAULT_BOLD;
    private Typeface fontRegular = Typeface.DEFAULT;

    private int primaryColor, textPrimaryColor, textSecondaryColor;
    private int gradStart, gradEnd, currentGradStart, currentGradEnd;
    private int currentOrbColorA, currentOrbColorB;
    private String lastCoverSignature = "";
    private String lastHighlightedVid = "";
    private boolean usingRandomGradient = false;

    private TopGradientOrbsDrawable topOrbsDrawable;
    private AnimatedCoverOrbsDrawable animatedCoverOrbsDrawable;
    private ValueAnimator gradientAnimator;
    private ValueAnimator coverOrbsAnimator;

    private ViewTreeObserver.OnPreDrawListener mixCoverPreDrawListener;
    private boolean isAttached = false;
    private int baseTopBarPaddingTop = 0;
    private int baseMiniBottomMargin = 0;
    private int baseScrollPaddingBottom = 0;
    private int systemBottomInset = 0;

    public MixPageHelper(Activity activity) {
        this.activity = activity;
        this.density = activity.getResources().getDisplayMetrics().density;
    }

    public void attach() {
        if (isAttached) {
            refreshUI();
            return;
        }
        isAttached = true;
        bindViews();
        initDefaults();
        setupSystemInsets();
        setupHeaderAndCover();
        setupTracksList();
        setupActionsAndLoading();
        setupMiniPlayer();
        runEntranceChoreography();
    }

    public void refreshUI() {
        if (!isAttached || isActivityInvalid()) return;
        updatePlayingTrackHighlight();
        if (miniPlayerController != null) {
            miniPlayerController.refresh();
        }
    }

    public void detach() {
        isAttached = false;
        removePreDrawListeners();
        stopCoverOrbsAnimation();

        if (miniPlayerController != null) {
            miniPlayerController.destroy();
            miniPlayerController = null;
        }
        if (gradientAnimator != null) {
            gradientAnimator.cancel();
            gradientAnimator = null;
        }
        if (mixManager != null) mixManager.release();
    }

    private void stopCoverOrbsAnimation() {
        if (coverOrbsAnimator != null) {
            coverOrbsAnimator.cancel();
            coverOrbsAnimator = null;
        }
        animatedCoverOrbsDrawable = null;
    }

    private void removePreDrawListeners() {
        if (imgMixCover != null && mixCoverPreDrawListener != null) {
            try {
                imgMixCover.getViewTreeObserver().removeOnPreDrawListener(mixCoverPreDrawListener);
            } catch (Exception ignored) {}
            mixCoverPreDrawListener = null;
        }
    }

    private boolean isActivityInvalid() {
        return activity == null || activity.isFinishing() || activity.isDestroyed();
    }

    private static String mapStr(Map<String, Object> map, String key) {
        if (map == null || map.get(key) == null) return "";
        String v = String.valueOf(map.get(key)).trim();
        return "null".equalsIgnoreCase(v) ? "" : v;
    }

    private static void setVisible(View v, boolean show) {
        if (v != null) v.setVisibility(show ? View.VISIBLE : View.GONE);
    }

    private void bindViews() {
        rootLayout = activity.findViewById(R.id.root_layout);
        viewGradientBg = activity.findViewById(R.id.viewGradientBg);
        topBarMix = activity.findViewById(R.id.top_bar_mix);
        scrollMixPage = activity.findViewById(R.id.scrollMixPage);
        mixScrollContainer = activity.findViewById(R.id.mix_scroll_container);
        btnBackMix = activity.findViewById(R.id.btnBackMix);
        tvTopBarCategory = activity.findViewById(R.id.tvTopBarCategory);
        imgMixCover = activity.findViewById(R.id.imgMixCover);
        tvMixTitle = activity.findViewById(R.id.tvMixTitle);
        tvMixSubtitle = activity.findViewById(R.id.tvMixSubtitle);
        btnPlayAllMix = activity.findViewById(R.id.btnPlayAllMix);
        btnShuffleMix = activity.findViewById(R.id.btnShuffleMix);
        progressMixLoading = activity.findViewById(R.id.progressMixLoading);
        rvMixTracks = activity.findViewById(R.id.rvMixTracks);

        if (topBarMix != null) baseTopBarPaddingTop = topBarMix.getPaddingTop();
        View miniView = activity.findViewById(R.id.mini_player);
        if (miniView != null && miniView.getLayoutParams() instanceof ViewGroup.MarginLayoutParams) {
            baseMiniBottomMargin = ((ViewGroup.MarginLayoutParams) miniView.getLayoutParams()).bottomMargin;
        }
        if (mixScrollContainer != null) {
            baseScrollPaddingBottom = mixScrollContainer.getPaddingBottom();
        }
    }

    private void initDefaults() {
        try {
            fontBold = Typeface.createFromAsset(activity.getAssets(), "fonts/bold.ttf");
        } catch (Exception ignored) {}
        try {
            fontRegular = Typeface.createFromAsset(activity.getAssets(), "fonts/regular.ttf");
        } catch (Exception ignored) {}

        primaryColor = ContextCompat.getColor(activity, R.color.lumina_primary);
        textPrimaryColor = ContextCompat.getColor(activity, R.color.lumina_text_primary);
        textSecondaryColor = ContextCompat.getColor(activity, R.color.lumina_text_secondary);

        for (TextView tv : new TextView[]{tvTopBarCategory, tvMixTitle}) {
            if (tv != null) tv.setTypeface(fontBold, Typeface.BOLD);
        }
        if (tvMixSubtitle != null) tvMixSubtitle.setTypeface(fontRegular, Typeface.NORMAL);

        mixManager = new MixManager();
        mixMeta = MixManager.consumeMixMeta(activity.getIntent());
        lastHighlightedVid = mixManager.getCurrentPlayingVideoId();

        gradStart = mixMeta.get("grad_start") instanceof Integer ? (Integer) mixMeta.get("grad_start") : 0xCC283854;
        gradEnd = mixMeta.get("grad_end") instanceof Integer ? (Integer) mixMeta.get("grad_end") : 0xEE121929;
        currentGradStart = gradStart;
        currentGradEnd = gradEnd;
        currentOrbColorA = ColorUtils.setAlphaComponent(gradStart, 255);
        currentOrbColorB = ColorUtils.setAlphaComponent(gradEnd, 255);
    }

    private void setupSystemInsets() {
        Window window = activity.getWindow();
        if (window != null) {
            WindowCompat.setDecorFitsSystemWindows(window, false);
            window.clearFlags(WindowManager.LayoutParams.FLAG_TRANSLUCENT_NAVIGATION);
            window.addFlags(WindowManager.LayoutParams.FLAG_DRAWS_SYSTEM_BAR_BACKGROUNDS);
            window.setNavigationBarColor(Color.TRANSPARENT);
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                window.setNavigationBarDividerColor(Color.TRANSPARENT);
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                window.setNavigationBarContrastEnforced(false);
            }
            WindowInsetsControllerCompat controller = WindowCompat.getInsetsController(window, window.getDecorView());
            if (controller != null) {
                controller.setAppearanceLightNavigationBars(isLightThemeActive());
            }
        }

        View target = (rootLayout != null) ? rootLayout : activity.getWindow().getDecorView();
        ViewCompat.setOnApplyWindowInsetsListener(target, (v, windowInsets) -> {
            Insets bars = windowInsets.getInsets(WindowInsetsCompat.Type.systemBars());
            systemBottomInset = bars.bottom;
            if (topBarMix != null) {
                topBarMix.setPadding(
                        topBarMix.getPaddingLeft(),
                        baseTopBarPaddingTop + bars.top,
                        topBarMix.getPaddingRight(),
                        topBarMix.getPaddingBottom()
                );
            }
            View miniView = miniPlayerController != null ? miniPlayerController.getMiniPlayerView() : activity.findViewById(R.id.mini_player);
            if (miniView != null && miniView.getLayoutParams() instanceof ViewGroup.MarginLayoutParams) {
                ViewGroup.MarginLayoutParams lp = (ViewGroup.MarginLayoutParams) miniView.getLayoutParams();
                lp.bottomMargin = baseMiniBottomMargin + systemBottomInset;
                miniView.setLayoutParams(lp);
            }
            syncScrollBottomPadding(miniPlayerController != null && miniPlayerController.isVisible());
            return windowInsets;
        });
        ViewCompat.requestApplyInsets(target);
    }

    private void syncScrollBottomPadding(boolean miniVisible) {
        if (mixScrollContainer == null) return;
        int extraForMini = miniVisible ? Math.round(78 * density) : 0;
        int targetBottom = Math.max(baseScrollPaddingBottom, Math.round(28 * density) + extraForMini) + systemBottomInset;
        if (mixScrollContainer.getPaddingBottom() != targetBottom) {
            mixScrollContainer.setPadding(
                    mixScrollContainer.getPaddingLeft(),
                    mixScrollContainer.getPaddingTop(),
                    mixScrollContainer.getPaddingRight(),
                    targetBottom
            );
        }
    }

    private void applyRandomTopGradient() {
        usingRandomGradient = true;
        float hueA = random.nextFloat() * 360f;
        float hueB = (hueA + 35f + random.nextFloat() * 65f) % 360f;
        boolean light = isLightThemeActive();

        int coverColorA = Color.HSVToColor(new float[]{hueA, light ? 0.42f : 0.62f, light ? 0.88f : 0.30f});
        int coverColorB = Color.HSVToColor(new float[]{hueB, light ? 0.50f : 0.68f, light ? 0.72f : 0.14f});

        stopCoverOrbsAnimation();
        if (imgMixCover != null) {
            animatedCoverOrbsDrawable = new AnimatedCoverOrbsDrawable(
                    coverColorA, coverColorB, 16f * density, light
            );
            imgMixCover.setImageDrawable(animatedCoverOrbsDrawable);

            coverOrbsAnimator = ValueAnimator.ofFloat(0f, 1f);
            coverOrbsAnimator.setDuration(9000L);
            coverOrbsAnimator.setRepeatCount(ValueAnimator.INFINITE);
            coverOrbsAnimator.setRepeatMode(ValueAnimator.RESTART);
            coverOrbsAnimator.setInterpolator(new LinearInterpolator());
            coverOrbsAnimator.addUpdateListener(anim -> {
                if (!isAttached || isActivityInvalid() || animatedCoverOrbsDrawable == null) {
                    anim.cancel();
                    return;
                }
                animatedCoverOrbsDrawable.setPhase((float) anim.getAnimatedValue());
            });
            coverOrbsAnimator.start();
        }

        int nextStart = ColorUtils.setAlphaComponent(
                ColorUtils.blendARGB(light ? 0xFFF3F5F9 : 0xFF141C2B, coverColorA, light ? 0.25f : 0.44f),
                light ? 175 : 220
        );
        int nextEnd = ColorUtils.setAlphaComponent(light ? 0x00F3F5F9 : 0x00090C12, 0);
        animateGradientColors(nextStart, nextEnd, coverColorA, coverColorB);
    }

    private void setupHeaderAndCover() {
        if (scrollMixPage != null) {
            try {
                IosBounceHelper.attach(scrollMixPage);
            } catch (Throwable ignored) {}
        }

        if (btnBackMix != null) {
            attachSpringTouch(btnBackMix, 0.90f);
            btnBackMix.setOnClickListener(v -> activity.finish());
        }

        String title = mapStr(mixMeta, "title");
        String catTag = mapStr(mixMeta, "category_tag");
        String artUrl = mapStr(mixMeta, "artwork_url");

        if (tvTopBarCategory != null) tvTopBarCategory.setText((catTag.isEmpty() ? "PLAYLIST" : catTag).toUpperCase(Locale.US));
        if (tvMixTitle != null) tvMixTitle.setText(title.isEmpty() ? "Mix" : title);
        if (tvMixSubtitle != null) {
            tvMixSubtitle.setText("");
            tvMixSubtitle.setVisibility(View.GONE);
        }

        applyGradientDrawable(currentGradStart, currentGradEnd, currentOrbColorA, currentOrbColorB);

        if (artUrl.startsWith("http")) {
            usingRandomGradient = false;
            stopCoverOrbsAnimation();
            if (imgMixCover != null) {
                ImageLoader.loadOnlineAlbumArt(activity, artUrl, imgMixCover, R.drawable.default_music_image);
            }
        } else {
            applyRandomTopGradient();
        }

        if (imgMixCover != null && !usingRandomGradient) {
            if (mixCoverPreDrawListener != null) {
                imgMixCover.getViewTreeObserver().removeOnPreDrawListener(mixCoverPreDrawListener);
            }
            mixCoverPreDrawListener = new ViewTreeObserver.OnPreDrawListener() {
                @Override
                public boolean onPreDraw() {
                    if (!isAttached || imgMixCover == null) return true;
                    if (usingRandomGradient) return true;
                    Drawable d = imgMixCover.getDrawable();
                    if (d instanceof BitmapDrawable && viewGradientBg != null) {
                        Bitmap bmp = ((BitmapDrawable) d).getBitmap();
                        if (bmp != null && !bmp.isRecycled()) {
                            String sig = bmp.getWidth() + "x" + bmp.getHeight() + "_" + bmp.getGenerationId();
                            if (!sig.equals(lastCoverSignature)) {
                                lastCoverSignature = sig;
                                updateGradientFromCover(bmp);
                                imgMixCover.getViewTreeObserver().removeOnPreDrawListener(this);
                                mixCoverPreDrawListener = null;
                            }
                        }
                    }
                    return true;
                }
            };
            imgMixCover.getViewTreeObserver().addOnPreDrawListener(mixCoverPreDrawListener);
        }
    }

    private void animateGradientColors(int toStart, int toEnd, int toOrbA, int toOrbB) {
        if (gradientAnimator != null) gradientAnimator.cancel();
        final int fromStart = currentGradStart;
        final int fromEnd = currentGradEnd;
        final int fromOrbA = currentOrbColorA;
        final int fromOrbB = currentOrbColorB;

        gradientAnimator = ValueAnimator.ofFloat(0f, 1f);
        gradientAnimator.setDuration(380L);
        gradientAnimator.setInterpolator(new FastOutSlowInInterpolator());
        gradientAnimator.addUpdateListener(anim -> {
            float f = (float) anim.getAnimatedValue();
            currentGradStart = ColorUtils.blendARGB(fromStart, toStart, f);
            currentGradEnd = ColorUtils.blendARGB(fromEnd, toEnd, f);
            currentOrbColorA = ColorUtils.blendARGB(fromOrbA, toOrbA, f);
            currentOrbColorB = ColorUtils.blendARGB(fromOrbB, toOrbB, f);
            applyGradientDrawable(currentGradStart, currentGradEnd, currentOrbColorA, currentOrbColorB);
        });
        gradientAnimator.start();
    }

    private void updateGradientFromCover(Bitmap bmp) {
        Drawable baseGrad = MixManager.buildCoverGradientDrawable(activity, bmp, gradStart, gradEnd);
        int nextStart = gradStart;
        int nextEnd = gradEnd;
        int nextOrbA = ColorUtils.setAlphaComponent(gradStart, 255);
        int nextOrbB = ColorUtils.setAlphaComponent(gradEnd, 255);

        try {
            Bitmap tiny = Bitmap.createScaledBitmap(bmp, 12, 12, true);
            long rSum = 0, gSum = 0, bSum = 0, count = 0;
            int vibrant = 0;
            float bestSat = -1f;
            float[] hsv = new float[3];

            for (int y = 1; y < 11; y++) {
                for (int x = 1; x < 11; x++) {
                    int px = tiny.getPixel(x, y);
                    int r = Color.red(px), g = Color.green(px), b = Color.blue(px);
                    rSum += r;
                    gSum += g;
                    bSum += b;
                    count++;

                    Color.RGBToHSV(r, g, b, hsv);
                    if (hsv[2] > 0.22f && hsv[2] < 0.94f && hsv[1] > bestSat) {
                        bestSat = hsv[1];
                        vibrant = px;
                    }
                }
            }
            if (tiny != bmp) tiny.recycle();

            if (count > 0) {
                int avg = Color.rgb((int) (rSum / count), (int) (gSum / count), (int) (bSum / count));
                int accent = (bestSat > 0.16f && vibrant != 0) ? vibrant : avg;
                boolean isLight = isLightThemeActive();
                nextStart = ColorUtils.setAlphaComponent(
                        ColorUtils.blendARGB(isLight ? 0xFFF3F5F9 : 0xFF141C2B, accent, isLight ? 0.22f : 0.38f),
                        isLight ? 165 : 215
                );
                nextEnd = ColorUtils.setAlphaComponent(isLight ? 0x00F3F5F9 : 0x00090C12, 0);
                nextOrbA = accent;
                nextOrbB = avg;
            }
        } catch (Exception ignored) {}

        if (baseGrad instanceof GradientDrawable) {
            animateGradientColors(nextStart, nextEnd, nextOrbA, nextOrbB);
        } else if (viewGradientBg != null) {
            viewGradientBg.setBackground(baseGrad);
        }
    }

    private void applyGradientDrawable(int startCol, int endCol, int orbA, int orbB) {
        if (viewGradientBg == null) return;
        boolean light = isLightThemeActive();
        if (topOrbsDrawable == null) {
            topOrbsDrawable = new TopGradientOrbsDrawable(startCol, endCol, orbA, orbB, light);
            viewGradientBg.setBackground(topOrbsDrawable);
        } else {
            topOrbsDrawable.updateColors(startCol, endCol, orbA, orbB, light);
        }
    }

    // ==================== فقاعات ثابتة في الخلفية العلوية حسب التدرج ====================
    private static final class TopGradientOrbsDrawable extends Drawable {
        private final Paint gradPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint orbPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint maskPaint = new Paint(Paint.ANTI_ALIAS_FLAG);

        private int startCol;
        private int endCol;
        private int orbCol1;
        private int orbCol2;
        private int orbCol3;
        private float lastW = -1f;
        private float lastH = -1f;
        private boolean shaderDirty = true;

        TopGradientOrbsDrawable(int startCol, int endCol, int orbBaseA, int orbBaseB, boolean isLight) {
            orbPaint.setStyle(Paint.Style.FILL);
            maskPaint.setXfermode(new PorterDuffXfermode(PorterDuff.Mode.DST_IN));
            updateColors(startCol, endCol, orbBaseA, orbBaseB, isLight);
        }

        void updateColors(int startCol, int endCol, int orbBaseA, int orbBaseB, boolean isLight) {
            this.startCol = startCol;
            this.endCol = endCol;
            int pureA = ColorUtils.setAlphaComponent(orbBaseA, 255);
            int pureB = ColorUtils.setAlphaComponent(orbBaseB, 255);
            this.orbCol1 = ColorUtils.setAlphaComponent(pureA, isLight ? 42 : 66);
            this.orbCol2 = ColorUtils.setAlphaComponent(pureB, isLight ? 34 : 56);
            int shimmer = ColorUtils.blendARGB(pureA, Color.WHITE, isLight ? 0.14f : 0.28f);
            this.orbCol3 = ColorUtils.setAlphaComponent(shimmer, isLight ? 28 : 38);
            this.shaderDirty = true;
            invalidateSelf();
        }

        @Override
        protected void onBoundsChange(@NonNull Rect bounds) {
            super.onBoundsChange(bounds);
            shaderDirty = true;
        }

        @Override
        public void draw(@NonNull Canvas c) {
            float w = getBounds().width();
            float h = getBounds().height();
            if (w <= 0f || h <= 0f) return;

            if (shaderDirty || w != lastW || h != lastH) {
                lastW = w;
                lastH = h;
                gradPaint.setShader(new LinearGradient(
                        0f, 0f, 0f, h,
                        startCol, endCol, Shader.TileMode.CLAMP
                ));
                maskPaint.setShader(new LinearGradient(
                        0f, 0f, 0f, h,
                        new int[]{0xFFFFFFFF, 0xECFFFFFF, 0x00FFFFFF},
                        new float[]{0f, 0.56f, 1f},
                        Shader.TileMode.CLAMP
                ));
                shaderDirty = false;
            }

            int saveCount = c.saveLayer(0f, 0f, w, h, null);
            c.drawRect(0f, 0f, w, h, gradPaint);

            float minDim = Math.min(w, h);
            orbPaint.setColor(orbCol1);
            c.drawCircle(w * 0.86f, h * 0.24f, minDim * 0.48f, orbPaint);

            orbPaint.setColor(orbCol2);
            c.drawCircle(w * 0.62f, h * 0.08f, minDim * 0.30f, orbPaint);

            orbPaint.setColor(orbCol3);
            c.drawCircle(w * 0.15f, h * 0.28f, minDim * 0.35f, orbPaint);

            c.drawRect(0f, 0f, w, h, maskPaint);
            c.restoreToCount(saveCount);
        }

        @Override public void setAlpha(int alpha) {}
        @Override public void setColorFilter(ColorFilter colorFilter) {}
        @Override public int getOpacity() { return PixelFormat.TRANSLUCENT; }
    }

    // ==================== فقاعات متحركة داخل صورة الغلاف بدون حواف لامعة ====================
    private final class AnimatedCoverOrbsDrawable extends Drawable {
        private final Paint bgPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint orbPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final RectF rect = new RectF();
        private final Path clipPath = new Path();

        private final int colorA;
        private final int colorB;
        private final int orbCol1;
        private final int orbCol2;
        private final int orbCol3;
        private final int orbCol4;
        private final float cornerRadius;
        private final int intrinsicSize;
        private float phase = 0f;

        AnimatedCoverOrbsDrawable(int colorA, int colorB, float cornerRadius, boolean isLight) {
            this.colorA = colorA;
            this.colorB = colorB;
            this.cornerRadius = cornerRadius;
            this.intrinsicSize = Math.round(160f * density);

            int glowA = ColorUtils.blendARGB(colorA, Color.WHITE, isLight ? 0.28f : 0.24f);
            int glowB = ColorUtils.blendARGB(colorB, Color.WHITE, isLight ? 0.22f : 0.28f);
            int midMix = ColorUtils.blendARGB(colorA, colorB, 0.5f);

            this.orbCol1 = ColorUtils.setAlphaComponent(glowA, isLight ? 95 : 88);
            this.orbCol2 = ColorUtils.setAlphaComponent(glowB, isLight ? 82 : 78);
            this.orbCol3 = ColorUtils.setAlphaComponent(Color.WHITE, isLight ? 72 : 34);
            this.orbCol4 = ColorUtils.setAlphaComponent(midMix, isLight ? 74 : 68);

            orbPaint.setStyle(Paint.Style.FILL);
        }

        void setPhase(float phase) {
            this.phase = phase;
            invalidateSelf();
        }

        @Override
        public int getIntrinsicWidth() {
            return intrinsicSize;
        }

        @Override
        public int getIntrinsicHeight() {
            return intrinsicSize;
        }

        @Override
        protected void onBoundsChange(@NonNull Rect bounds) {
            super.onBoundsChange(bounds);
            rect.set(bounds);
            if (bounds.width() > 0 && bounds.height() > 0) {
                bgPaint.setShader(new LinearGradient(
                        0f, 0f, bounds.width(), bounds.height(),
                        colorA, colorB, Shader.TileMode.CLAMP
                ));
            }
        }

        @Override
        public void draw(@NonNull Canvas c) {
            float w = getBounds().width();
            float h = getBounds().height();
            if (w <= 0f || h <= 0f) return;

            c.save();
            clipPath.reset();
            clipPath.addRoundRect(rect, cornerRadius, cornerRadius, Path.Direction.CW);
            c.clipPath(clipPath);

            c.drawRect(rect, bgPaint);

            float minDim = Math.min(w, h);
            float theta = phase * TWO_PI;

            // فقاعة 1: حركة مدارية ناعمة في الربع العلوي الأيمن
            orbPaint.setColor(orbCol1);
            float cx1 = w * (0.74f + 0.14f * (float) Math.cos(theta));
            float cy1 = h * (0.28f + 0.14f * (float) Math.sin(theta));
            float r1 = minDim * (0.40f + 0.03f * (float) Math.sin(theta));
            c.drawCircle(cx1, cy1, r1, orbPaint);

            // فقاعة 2: حركة عائمة معاكسة في الجزء السفلي الأيسر
            orbPaint.setColor(orbCol2);
            float cx2 = w * (0.26f + 0.15f * (float) Math.sin(theta + 1.2f));
            float cy2 = h * (0.74f + 0.13f * (float) Math.cos(theta + 1.2f));
            float r2 = minDim * (0.35f + 0.03f * (float) Math.cos(theta));
            c.drawCircle(cx2, cy2, r2, orbPaint);

            // فقاعة 3: لمعان فاتح يتحرك بانسيابية في المنتصف والأعلى
            orbPaint.setColor(orbCol3);
            float cx3 = w * (0.38f + 0.18f * (float) Math.cos(theta + 2.5f));
            float cy3 = h * (0.32f + 0.15f * (float) Math.sin(theta * 2f + 0.6f));
            float r3 = minDim * 0.22f;
            c.drawCircle(cx3, cy3, r3, orbPaint);

            // فقاعة 4: فقاعة موازنة في الزاوية السفلية اليمنى
            orbPaint.setColor(orbCol4);
            float cx4 = w * (0.76f + 0.12f * (float) Math.sin(theta + 3.8f));
            float cy4 = h * (0.78f + 0.11f * (float) Math.cos(theta + 3.8f));
            float r4 = minDim * 0.26f;
            c.drawCircle(cx4, cy4, r4, orbPaint);

            c.restore();
        }

        @Override public void setAlpha(int alpha) {}
        @Override public void setColorFilter(ColorFilter colorFilter) {}
        @Override public int getOpacity() { return PixelFormat.TRANSLUCENT; }
    }

    private boolean isLightThemeActive() {
        return MiniPlayerController.isLightTheme(activity, rootLayout);
    }

    private String formatDurationText(String raw) {
        if (raw.isEmpty() || "0".equals(raw)) return "";
        if (raw.matches("^\\d{1,2}:\\d{2}(:\\d{2})?$")) return raw;

        try {
            long val = Long.parseLong(raw);
            if (val <= 0L) return "";
            long totalSec = val > 100_000L ? (val / 1000L) : val;
            long hours = totalSec / 3600L;
            long mins = (totalSec % 3600L) / 60L;
            long secs = totalSec % 60L;
            return hours > 0L
                    ? String.format(Locale.US, "%d:%02d:%02d", hours, mins, secs)
                    : String.format(Locale.US, "%d:%02d", mins, secs);
        } catch (Exception ignored) {
            return raw;
        }
    }

    private TextView ensureIndexBadge(SongViewHolder svh) {
        if (svh == null || svh.img_music == null || !(svh.img_music.getParent() instanceof ViewGroup)) return null;
        ViewGroup parent = (ViewGroup) svh.img_music.getParent();
        Object tag = parent.getTag(R.id.img_cover);
        if (tag instanceof TextView) return (TextView) tag;

        TextView badge = new TextView(activity);
        badge.setGravity(Gravity.CENTER);
        badge.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f);
        badge.setTypeface(fontBold, Typeface.BOLD);
        badge.setSingleLine(true);

        ViewGroup.LayoutParams lp = svh.img_music.getLayoutParams();
        ViewGroup.LayoutParams badgeLp = lp != null
                ? new ViewGroup.LayoutParams(lp.width, lp.height)
                : new ViewGroup.LayoutParams(Math.round(44 * density), Math.round(44 * density));
        if (lp instanceof ViewGroup.MarginLayoutParams && badgeLp instanceof ViewGroup.MarginLayoutParams) {
            ViewGroup.MarginLayoutParams src = (ViewGroup.MarginLayoutParams) lp;
            ViewGroup.MarginLayoutParams dst = (ViewGroup.MarginLayoutParams) badgeLp;
            dst.setMargins(src.leftMargin, src.topMargin, src.rightMargin, src.bottomMargin);
            dst.setMarginStart(src.getMarginStart());
            dst.setMarginEnd(src.getMarginEnd());
        }

        int idx = parent.indexOfChild(svh.img_music);
        svh.img_music.setVisibility(View.GONE);
        parent.addView(badge, Math.max(0, idx), badgeLp);
        parent.setTag(R.id.img_cover, badge);
        return badge;
    }

    private void ensureEmptyMixHintView() {
        if (tvEmptyMixHint != null || !(mixScrollContainer instanceof LinearLayout)) return;
        LinearLayout container = (LinearLayout) mixScrollContainer;
        TextView hint = new TextView(activity);
        hint.setText("No tracks available");
        hint.setTextColor(textSecondaryColor);
        hint.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f);
        hint.setTypeface(fontRegular, Typeface.NORMAL);
        hint.setGravity(Gravity.CENTER);
        hint.setVisibility(View.GONE);

        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = Math.round(28 * density);
        container.addView(hint, lp);
        tvEmptyMixHint = hint;
    }

    private void updatePlayingTrackHighlight() {
        if (tracksAdapter == null) return;
        String curVid = mixManager != null ? mixManager.getCurrentPlayingVideoId() : "";
        if (curVid.equals(lastHighlightedVid)) return;
        String prevVid = lastHighlightedVid;
        lastHighlightedVid = curVid;

        for (int i = 0; i < mixTracks.size(); i++) {
            HashMap<String, Object> track = mixTracks.get(i);
            if (track == null) continue;
            String vid = mapStr(track, "videoId");
            if (!vid.isEmpty() && (vid.equals(prevVid) || vid.equals(curVid))) {
                tracksAdapter.notifyItemChanged(i, PAYLOAD_PLAY_STATE);
            }
        }
    }

    private void setupTracksList() {
        if (rvMixTracks == null) return;
        ensureEmptyMixHintView();
        tracksAdapter = new MixTracksAdapter();
        rvMixTracks.setLayoutManager(new LinearLayoutManager(activity));
        rvMixTracks.setNestedScrollingEnabled(false);
        rvMixTracks.setAdapter(tracksAdapter);
    }

    private final class MixTracksAdapter extends RecyclerView.Adapter<RecyclerView.ViewHolder> {

        @NonNull
        @Override
        public RecyclerView.ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            View itemView = LayoutInflater.from(parent.getContext()).inflate(R.layout.music, parent, false);
            itemView.setTag(new SongViewHolder(itemView));
            return new RecyclerView.ViewHolder(itemView) {};
        }

        @Override
        public void onBindViewHolder(@NonNull RecyclerView.ViewHolder holder, int position, @NonNull List<Object> payloads) {
            if (!payloads.isEmpty() && position >= 0 && position < mixTracks.size()) {
                HashMap<String, Object> track = mixTracks.get(position);
                SongViewHolder svh = (SongViewHolder) holder.itemView.getTag();
                String trackVid = mapStr(track, "videoId");
                boolean isPlaying = !trackVid.isEmpty() && trackVid.equals(mixManager.getCurrentPlayingVideoId());
                if (svh != null) {
                    if (svh.title != null) svh.title.setTextColor(isPlaying ? primaryColor : textPrimaryColor);
                    if (svh.img_music != null && svh.img_music.getParent() instanceof ViewGroup) {
                        Object tag = ((ViewGroup) svh.img_music.getParent()).getTag(R.id.img_cover);
                        if (tag instanceof TextView) {
                            ((TextView) tag).setTextColor(isPlaying ? primaryColor : textSecondaryColor);
                        }
                    }
                }
                return;
            }
            onBindViewHolder(holder, position);
        }

        @Override
        public void onBindViewHolder(@NonNull RecyclerView.ViewHolder holder, int position) {
            int pos = holder.getBindingAdapterPosition();
            if (pos == RecyclerView.NO_POSITION || pos >= mixTracks.size()) return;
            HashMap<String, Object> track = mixTracks.get(pos);
            SongViewHolder svh = (SongViewHolder) holder.itemView.getTag();
            if (svh == null) return;

            String trackVid = mapStr(track, "videoId");
            boolean isPlaying = !trackVid.isEmpty() && trackVid.equals(mixManager.getCurrentPlayingVideoId());

            if (svh.img_music != null) {
                svh.img_music.setImageDrawable(null);
                svh.img_music.setVisibility(View.GONE);
                TextView indexView = ensureIndexBadge(svh);
                if (indexView != null) {
                    indexView.setText(String.valueOf(pos + 1));
                    indexView.setTextColor(isPlaying ? primaryColor : textSecondaryColor);
                }
            }

            if (svh.title != null) {
                svh.title.setTypeface(fontBold, Typeface.BOLD);
                svh.title.setText(mapStr(track, "title"));
                svh.title.setTextColor(isPlaying ? primaryColor : textPrimaryColor);
            }

            String artist = mapStr(track, "artist");
            String rawDur = mapStr(track, "duration");
            if (rawDur.isEmpty()) rawDur = mapStr(track, "duration_text");
            if (rawDur.isEmpty()) rawDur = mapStr(track, "lengthText");
            String duration = formatDurationText(rawDur);

            if (svh.art != null) {
                svh.art.setTypeface(fontRegular, Typeface.NORMAL);
                if (!artist.isEmpty() && !duration.isEmpty()) svh.art.setText(artist + " • " + duration);
                else svh.art.setText(!duration.isEmpty() ? duration : artist);
            }

            holder.itemView.setOnClickListener(v -> {
                int cp = holder.getBindingAdapterPosition();
                if (cp != RecyclerView.NO_POSITION && cp < mixTracks.size()) {
                    mixManager.playQueue(activity, mixTracks, cp, false);
                    lastHighlightedVid = mixManager.getCurrentPlayingVideoId();
                    notifyItemRangeChanged(0, mixTracks.size(), PAYLOAD_PLAY_STATE);
                }
            });
        }

        @Override
        public int getItemCount() {
            return mixTracks.size();
        }
    }

    private void setupActionsAndLoading() {
        if (btnPlayAllMix != null) {
            attachSpringTouch(btnPlayAllMix, 0.90f);
            btnPlayAllMix.setOnClickListener(v -> {
                if (!mixTracks.isEmpty()) {
                    mixManager.playQueue(activity, mixTracks, 0, false);
                    lastHighlightedVid = mixManager.getCurrentPlayingVideoId();
                    if (tracksAdapter != null) tracksAdapter.notifyItemRangeChanged(0, mixTracks.size(), PAYLOAD_PLAY_STATE);
                }
            });
        }

        if (btnShuffleMix != null) {
            attachSpringTouch(btnShuffleMix, 0.90f);
            btnShuffleMix.setOnClickListener(v -> {
                if (!mixTracks.isEmpty()) {
                    mixManager.playQueue(activity, mixTracks, 0, true);
                    lastHighlightedVid = mixManager.getCurrentPlayingVideoId();
                    if (tracksAdapter != null) tracksAdapter.notifyItemRangeChanged(0, mixTracks.size(), PAYLOAD_PLAY_STATE);
                }
            });
        }

        setVisible(progressMixLoading, true);
        setVisible(tvEmptyMixHint, false);

        mixManager.loadMixTracks(activity, mixMeta, new MixManager.OnMixTracksLoadedListener() {
            @Override
            public void onTracksLoaded(ArrayList<HashMap<String, Object>> tracks) {
                if (!isAttached || isActivityInvalid()) return;
                setVisible(progressMixLoading, false);
                int oldSize = mixTracks.size();
                mixTracks.clear();
                if (tracks != null) mixTracks.addAll(tracks);

                if (tvMixSubtitle != null) {
                    tvMixSubtitle.setText(mixTracks.size() + " tracks");
                    setVisible(tvMixSubtitle, !mixTracks.isEmpty());
                }
                setVisible(tvEmptyMixHint, mixTracks.isEmpty());

                if (tracksAdapter != null) {
                    if (oldSize > 0) tracksAdapter.notifyItemRangeRemoved(0, oldSize);
                    if (!mixTracks.isEmpty()) tracksAdapter.notifyItemRangeInserted(0, mixTracks.size());
                }
                lastHighlightedVid = mixManager.getCurrentPlayingVideoId();
            }

            @Override
            public void onError(String message) {
                if (!isAttached || isActivityInvalid()) return;
                setVisible(progressMixLoading, false);
                if (mixTracks.isEmpty()) {
                    setVisible(tvEmptyMixHint, true);
                    if (message != null && !message.trim().isEmpty()) {
                        Toast.makeText(activity, message, Toast.LENGTH_SHORT).show();
                    }
                }
            }
        });
    }

    private void attachSpringTouch(View target, float pressedScale) {
        if (target == null) return;
        target.setOnTouchListener((v, event) -> {
            int action = event.getActionMasked();
            if (action == MotionEvent.ACTION_DOWN) {
                v.animate().cancel();
                v.animate().scaleX(pressedScale).scaleY(pressedScale)
                        .setDuration(90L).setInterpolator(new DecelerateInterpolator()).start();
            } else if (action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_CANCEL) {
                v.animate().cancel();
                v.animate().scaleX(1f).scaleY(1f)
                        .setDuration(240L).setInterpolator(new OvershootInterpolator(1.8f)).start();
            }
            return false;
        });
    }

    private void runEntranceChoreography() {
        View[] stages = {topBarMix, activity.findViewById(R.id.card_mix_hero), rvMixTracks};
        for (int i = 0; i < stages.length; i++) {
            View v = stages[i];
            if (v == null) continue;
            v.setAlpha(0f);
            v.setTranslationY(14f * density);
            v.animate().alpha(1f).translationY(0f)
                    .setStartDelay(i * 40L).setDuration(280L)
                    .setInterpolator(new FastOutSlowInInterpolator()).start();
        }
    }

    private void setupMiniPlayer() {
        miniPlayerController = new MiniPlayerController(activity, new MiniPlayerController.OnMiniPlayerListener() {
            @Override
            public void onVisibilityChanged(boolean isVisible) {
                syncScrollBottomPadding(isVisible);
            }

            @Override
            public void onPlaybackUpdated() {
                updatePlayingTrackHighlight();
            }
        });
    }
}
