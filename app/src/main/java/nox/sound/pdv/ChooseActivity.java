package nox.sound.pdv;

import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.os.Build;
import android.os.Bundle;
import android.util.TypedValue;
import android.view.HapticFeedbackConstants;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.animation.DecelerateInterpolator;
import android.view.animation.OvershootInterpolator;
import android.widget.FrameLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.ColorUtils;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.core.view.WindowInsetsControllerCompat;
import androidx.interpolator.view.animation.FastOutSlowInInterpolator;

import com.tencent.mmkv.MMKV;

public class ChooseActivity extends AppCompatActivity {

    private static final String KEY_PLAYER_STYLE = SettingHelper.KEY_PLAYER_STYLE;
    private static final String STYLE_NOX = SettingHelper.PLAYER_STYLE_NOX;
    private static final String STYLE_APPLE = SettingHelper.PLAYER_STYLE_APPLE;

    private static final float OUTER_R = 22f;
    private static final float INNER_R = 6f;

    private String savedStyle = STYLE_NOX;
    private String selectedStyle = STYLE_NOX;

    private boolean isLight;
    private int bgColor;
    private int surfaceSegment;
    private int surfaceSelected;
    private int surfaceHairline;
    private int accentBadgeBg;
    private int neutralBadgeBg;
    private int primaryColor;
    private int onPrimaryColor;
    private int textPrimary;
    private int textSecondary;

    private View rootChooseLayout;
    private View layoutChooseHeader;
    private View btnBackContainer;
    private ScrollView scrollChoose;
    private View layoutChooseFooter;

    private FrameLayout cardStyleNox;
    private FrameLayout cardStyleApple;
    private FrameLayout badgeCheckNoxContainer;
    private FrameLayout badgeCheckAppleContainer;
    private FrameLayout badgeMiniNox;
    private FrameLayout badgeMiniApple;
    private MiniStyleIconView miniIconNoxView;
    private MiniStyleIconView miniIconAppleView;
    private TextView txtCardNoxTitle;
    private TextView txtCardAppleTitle;

    private View layoutSelectedSummary;
    private TextView txtSelectedSummaryValue;
    private View layoutSelectedPill;
    private View dotSelectedPill;
    private TextView txtSelectedPill;
    private View btnApplyStyle;

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.choose);

        bindViews();
        initPalette();
        setupEdgeToEdge();
        applyInsets();
        applyFonts();

        String stored = vaultPrefs().decodeString(KEY_PLAYER_STYLE, STYLE_NOX);
        savedStyle = STYLE_APPLE.equalsIgnoreCase(stored) ? STYLE_APPLE : STYLE_NOX;
        selectedStyle = savedStyle;

        applyStaticSurfaces();
        initPreviewsAndBadges();
        bindEvents();
        applySelectionState(false);
    }

    private void bindViews() {
        rootChooseLayout = findViewById(R.id.rootChooseLayout);
        layoutChooseHeader = findViewById(R.id.layoutChooseHeader);
        btnBackContainer = findViewById(R.id.btnBackContainer);
        scrollChoose = findViewById(R.id.scrollChoose);
        layoutChooseFooter = findViewById(R.id.layoutChooseFooter);

        cardStyleNox = findViewById(R.id.cardStyleNox);
        cardStyleApple = findViewById(R.id.cardStyleApple);
        badgeCheckNoxContainer = findViewById(R.id.badgeCheckNoxContainer);
        badgeCheckAppleContainer = findViewById(R.id.badgeCheckAppleContainer);
        badgeMiniNox = findViewById(R.id.badgeMiniNox);
        badgeMiniApple = findViewById(R.id.badgeMiniApple);
        txtCardNoxTitle = findViewById(R.id.txtCardNoxTitle);
        txtCardAppleTitle = findViewById(R.id.txtCardAppleTitle);

        layoutSelectedSummary = findViewById(R.id.layoutSelectedSummary);
        txtSelectedSummaryValue = findViewById(R.id.txtSelectedSummaryValue);
        layoutSelectedPill = findViewById(R.id.layoutSelectedPill);
        dotSelectedPill = findViewById(R.id.dotSelectedPill);
        txtSelectedPill = findViewById(R.id.txtSelectedPill);
        btnApplyStyle = findViewById(R.id.btnApplyStyle);
    }

    private void initPalette() {
        bgColor = getColor(R.color.lumina_bg);
        primaryColor = resolveThemeColor(com.google.android.material.R.attr.colorPrimary);
        onPrimaryColor = resolveThemeColor(com.google.android.material.R.attr.colorOnPrimary);
        textPrimary = getColor(R.color.lumina_text_primary);
        textSecondary = getColor(R.color.lumina_text_secondary);
        isLight = MiniPlayerController.isLightTheme(this, rootChooseLayout);

        if (isLight) {
            double lum = ColorUtils.calculateLuminance(bgColor);
            surfaceSegment = lum > 0.94
                    ? ColorUtils.blendARGB(bgColor, 0xFF000000, 0.042f)
                    : ColorUtils.blendARGB(bgColor, 0xFFFFFFFF, 0.80f);
            surfaceHairline = ColorUtils.setAlphaComponent(0xFF000000, 20);
            accentBadgeBg = ColorUtils.setAlphaComponent(primaryColor, 28);
            neutralBadgeBg = ColorUtils.setAlphaComponent(textPrimary, 16);
            surfaceSelected = ColorUtils.blendARGB(surfaceSegment, primaryColor, 0.08f);
        } else {
            surfaceSegment = ColorUtils.blendARGB(bgColor, 0xFFFFFFFF, 0.068f);
            surfaceHairline = ColorUtils.setAlphaComponent(0xFFFFFFFF, 22);
            accentBadgeBg = ColorUtils.setAlphaComponent(primaryColor, 38);
            neutralBadgeBg = ColorUtils.setAlphaComponent(textPrimary, 20);
            surfaceSelected = ColorUtils.blendARGB(surfaceSegment, primaryColor, 0.13f);
        }
    }

    @SuppressWarnings("deprecation")
    private void setupEdgeToEdge() {
        Window window = getWindow();
        if (window == null) return;

        WindowCompat.setDecorFitsSystemWindows(window, false);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            window.setNavigationBarContrastEnforced(false);
            window.setStatusBarContrastEnforced(false);
        }
        if (Build.VERSION.SDK_INT < 35) {
            window.setStatusBarColor(Color.TRANSPARENT);
            window.setNavigationBarColor(Color.TRANSPARENT);
        }
        updateSystemBarAppearance();
    }

    private void updateSystemBarAppearance() {
        Window window = getWindow();
        if (window == null) return;
        View decor = window.getDecorView();
        if (decor == null) return;

        boolean lightTheme = MiniPlayerController.isLightTheme(this, rootChooseLayout);
        WindowInsetsControllerCompat controller = new WindowInsetsControllerCompat(window, decor);
        controller.setAppearanceLightStatusBars(lightTheme);
        controller.setAppearanceLightNavigationBars(lightTheme);
    }

    private void applyInsets() {
        View target = rootChooseLayout != null ? rootChooseLayout : getWindow().getDecorView();
        final int hL = layoutChooseHeader != null ? layoutChooseHeader.getPaddingLeft() : 0;
        final int hT = layoutChooseHeader != null ? layoutChooseHeader.getPaddingTop() : 0;
        final int hR = layoutChooseHeader != null ? layoutChooseHeader.getPaddingRight() : 0;
        final int hB = layoutChooseHeader != null ? layoutChooseHeader.getPaddingBottom() : 0;

        final int fL = layoutChooseFooter != null ? layoutChooseFooter.getPaddingLeft() : 0;
        final int fT = layoutChooseFooter != null ? layoutChooseFooter.getPaddingTop() : 0;
        final int fR = layoutChooseFooter != null ? layoutChooseFooter.getPaddingRight() : 0;
        final int fB = layoutChooseFooter != null ? layoutChooseFooter.getPaddingBottom() : 0;

        ViewCompat.setOnApplyWindowInsetsListener(target, (v, windowInsets) -> {
            Insets sys = windowInsets.getInsets(
                    WindowInsetsCompat.Type.systemBars() | WindowInsetsCompat.Type.displayCutout()
            );
            if (layoutChooseHeader != null) {
                layoutChooseHeader.setPadding(hL + sys.left, hT + sys.top, hR + sys.right, hB);
            }
            if (scrollChoose != null) {
                scrollChoose.setPadding(sys.left, 0, sys.right, 0);
            }
            if (layoutChooseFooter != null) {
                layoutChooseFooter.setPadding(fL + sys.left, fT, fR + sys.right, fB + sys.bottom);
            }
            return windowInsets;
        });
        ViewCompat.requestApplyInsets(target);
    }

    private void applyFonts() {
        Typeface fontBold;
        Typeface fontRegular;
        try {
            fontBold = Typeface.createFromAsset(getAssets(), "fonts/bold.ttf");
            fontRegular = Typeface.createFromAsset(getAssets(), "fonts/regular.ttf");
        } catch (Exception ignored) {
            fontBold = Typeface.DEFAULT_BOLD;
            fontRegular = Typeface.DEFAULT;
        }

        int[] boldIds = {
                R.id.txtChooseHeading, R.id.txtCardNoxTitle,
                R.id.txtCardAppleTitle, R.id.txtSelectedSummaryValue,
                R.id.txtSelectedPill, R.id.txtApplyStyle
        };
        for (int id : boldIds) {
            TextView tv = findViewById(id);
            if (tv != null) tv.setTypeface(fontBold);
        }

        int[] regIds = {
                R.id.txtCardNoxDesc, R.id.txtCardAppleDesc,
                R.id.txtSelectedSummaryLabel
        };
        for (int id : regIds) {
            TextView tv = findViewById(id);
            if (tv != null) tv.setTypeface(fontRegular);
        }
    }

    private void applyStaticSurfaces() {
        if (btnBackContainer != null) {
            btnBackContainer.setBackground(
                    createSegmentedRipple(surfaceSegment, 99f, 99f, 99f, 99f, surfaceHairline, 0.9f, textPrimary)
            );
        }

        if (layoutSelectedSummary != null) {
            layoutSelectedSummary.setBackground(
                    createCornerBg(surfaceSegment, INNER_R, INNER_R, OUTER_R, OUTER_R, 0, 0f)
            );
        }
        if (layoutSelectedPill != null) {
            layoutSelectedPill.setBackground(
                    createCornerBg(accentBadgeBg, 99f, 99f, 99f, 99f, 0, 0f)
            );
        }
        if (dotSelectedPill != null) {
            dotSelectedPill.setBackground(
                    createCornerBg(primaryColor, 99f, 99f, 99f, 99f, 0, 0f)
            );
        }
        if (btnApplyStyle != null) {
            btnApplyStyle.setBackground(
                    createSegmentedRipple(primaryColor, OUTER_R, OUTER_R, OUTER_R, OUTER_R, 0, 0f, onPrimaryColor)
            );
        }

        setTextColor(textPrimary,
                R.id.txtChooseHeading, R.id.txtSelectedSummaryValue);
        setTextColor(textSecondary,
                R.id.txtCardNoxDesc, R.id.txtCardAppleDesc,
                R.id.txtSelectedSummaryLabel);
        setTextColor(primaryColor, R.id.txtSelectedPill);
        setTextColor(onPrimaryColor, R.id.txtApplyStyle);
    }

    private void initPreviewsAndBadges() {
        int noxAccent = ColorUtils.calculateLuminance(primaryColor) < 0.18
                ? ColorUtils.blendARGB(primaryColor, Color.WHITE, 0.35f)
                : primaryColor;

        FrameLayout previewNoxContainer = findViewById(R.id.previewNoxContainer);
        if (previewNoxContainer != null) {
            PlayerWireframeView noxPreview = new PlayerWireframeView(this, false, noxAccent);
            previewNoxContainer.addView(noxPreview, new FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT
            ));
        }

        FrameLayout previewAppleContainer = findViewById(R.id.previewAppleContainer);
        if (previewAppleContainer != null) {
            PlayerWireframeView applePreview = new PlayerWireframeView(this, true, noxAccent);
            previewAppleContainer.addView(applePreview, new FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT
            ));
        }

        if (badgeCheckNoxContainer != null) {
            RadioCheckBadgeView checkNox = new RadioCheckBadgeView(this, primaryColor, onPrimaryColor, surfaceSelected);
            badgeCheckNoxContainer.addView(checkNox, new FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT
            ));
        }

        if (badgeCheckAppleContainer != null) {
            RadioCheckBadgeView checkApple = new RadioCheckBadgeView(this, primaryColor, onPrimaryColor, surfaceSelected);
            badgeCheckAppleContainer.addView(checkApple, new FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT
            ));
        }

        FrameLayout miniIconNox = findViewById(R.id.miniIconNox);
        if (miniIconNox != null) {
            miniIconNoxView = new MiniStyleIconView(this, false);
            miniIconNox.addView(miniIconNoxView, new FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT
            ));
        }

        FrameLayout miniIconApple = findViewById(R.id.miniIconApple);
        if (miniIconApple != null) {
            miniIconAppleView = new MiniStyleIconView(this, true);
            miniIconApple.addView(miniIconAppleView, new FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT
            ));
        }
    }

    private void bindEvents() {
        if (btnBackContainer != null) {
            attachSpringTouch(btnBackContainer, 0.90f);
            btnBackContainer.setOnClickListener(v -> getOnBackPressedDispatcher().onBackPressed());
        }

        if (cardStyleNox != null) {
            attachSpringTouch(cardStyleNox, 0.975f);
            cardStyleNox.setOnClickListener(v -> {
                if (!STYLE_NOX.equals(selectedStyle)) {
                    v.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP);
                    selectedStyle = STYLE_NOX;
                    applySelectionState(true);
                }
            });
        }

        if (cardStyleApple != null) {
            attachSpringTouch(cardStyleApple, 0.975f);
            cardStyleApple.setOnClickListener(v -> {
                if (!STYLE_APPLE.equals(selectedStyle)) {
                    v.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP);
                    selectedStyle = STYLE_APPLE;
                    applySelectionState(true);
                }
            });
        }

        if (btnApplyStyle != null) {
            attachSpringTouch(btnApplyStyle, 0.97f);
            btnApplyStyle.setOnClickListener(v -> {
                v.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY);
                vaultPrefs().encode(KEY_PLAYER_STYLE, selectedStyle);
                savedStyle = selectedStyle;
                finish();
            });
        }
    }

    private void applySelectionState(boolean animate) {
        boolean isApple = STYLE_APPLE.equals(selectedStyle);

        if (cardStyleNox != null) {
            cardStyleNox.setBackground(createStyleCardDrawable(true, !isApple));
        }
        if (cardStyleApple != null) {
            cardStyleApple.setBackground(createStyleCardDrawable(false, isApple));
        }

        if (badgeMiniNox != null) {
            badgeMiniNox.setBackground(createCornerBg(!isApple ? accentBadgeBg : neutralBadgeBg, 99f, 99f, 99f, 99f, 0, 0f));
        }
        if (badgeMiniApple != null) {
            badgeMiniApple.setBackground(createCornerBg(isApple ? accentBadgeBg : neutralBadgeBg, 99f, 99f, 99f, 99f, 0, 0f));
        }

        if (miniIconNoxView != null) {
            miniIconNoxView.setSelectedState(!isApple, primaryColor, textPrimary);
        }
        if (miniIconAppleView != null) {
            miniIconAppleView.setSelectedState(isApple, primaryColor, textPrimary);
        }

        if (txtCardNoxTitle != null) {
            txtCardNoxTitle.setTextColor(!isApple ? primaryColor : textPrimary);
        }
        if (txtCardAppleTitle != null) {
            txtCardAppleTitle.setTextColor(isApple ? primaryColor : textPrimary);
        }

        animateCheckBadge(badgeCheckNoxContainer, !isApple, animate);
        animateCheckBadge(badgeCheckAppleContainer, isApple, animate);

        String summaryLabel = isApple ? "Apple Immersive" : "Nox Classic";
        if (txtSelectedSummaryValue != null) {
            txtSelectedSummaryValue.animate().cancel();
            if (animate) {
                txtSelectedSummaryValue.animate().alpha(0f).setDuration(90L).withEndAction(() -> {
                    txtSelectedSummaryValue.setText(summaryLabel);
                    txtSelectedSummaryValue.animate().alpha(1f).setDuration(150L).start();
                }).start();
            } else {
                txtSelectedSummaryValue.setText(summaryLabel);
                txtSelectedSummaryValue.setAlpha(1f);
            }
        }

        if (txtSelectedPill != null) {
            txtSelectedPill.setText(selectedStyle.equalsIgnoreCase(savedStyle) ? "Current" : "Selected");
        }
    }

    private void animateCheckBadge(@Nullable View badge, boolean show, boolean animate) {
        if (badge == null) return;
        badge.animate().cancel();
        if (!animate) {
            badge.setScaleX(show ? 1f : 0f);
            badge.setScaleY(show ? 1f : 0f);
            badge.setAlpha(show ? 1f : 0f);
            return;
        }
        badge.animate()
                .scaleX(show ? 1f : 0f)
                .scaleY(show ? 1f : 0f)
                .alpha(show ? 1f : 0f)
                .setDuration(show ? 240L : 140L)
                .setInterpolator(show ? new OvershootInterpolator(1.8f) : new FastOutSlowInInterpolator())
                .start();
    }

    // البطاقتان داخل حاوية LTR دائماً، لذا تُطبَّق الزوايا فيزيائياً (يسار: Nox، يمين: Apple)
    private Drawable createStyleCardDrawable(boolean isLeftCard, boolean selected) {
        float tl = isLeftCard ? OUTER_R : INNER_R;
        float tr = isLeftCard ? INNER_R : OUTER_R;
        float br = INNER_R;
        float bl = INNER_R;

        int fill = selected ? surfaceSelected : surfaceSegment;
        int strokeCol = selected ? primaryColor : 0;
        float strokeDp = selected ? 1.8f : 0f;

        GradientDrawable content = createPhysicalCornerBg(fill, tl, tr, br, bl, strokeCol, strokeDp);
        GradientDrawable mask = createPhysicalCornerBg(0xFEFFFFFF, tl, tr, br, bl, 0, 0f);
        int rippleColor = ColorUtils.setAlphaComponent(selected ? primaryColor : textPrimary, isLight ? 24 : 30);
        return new RippleDrawable(ColorStateList.valueOf(rippleColor), content, mask);
    }

    private boolean isRtl() {
        if (rootChooseLayout != null) {
            return ViewCompat.getLayoutDirection(rootChooseLayout) == ViewCompat.LAYOUT_DIRECTION_RTL;
        }
        return getResources().getConfiguration().getLayoutDirection() == View.LAYOUT_DIRECTION_RTL;
    }

    private float[] buildCornerRadii(float topStart, float topEnd, float botEnd, float botStart) {
        float ts = dp(topStart);
        float te = dp(topEnd);
        float be = dp(botEnd);
        float bs = dp(botStart);
        return isRtl()
                ? new float[]{te, te, ts, ts, bs, bs, be, be}
                : new float[]{ts, ts, te, te, be, be, bs, bs};
    }

    private float[] buildPhysicalCornerRadii(float topLeft, float topRight, float botRight, float botLeft) {
        float tl = dp(topLeft);
        float tr = dp(topRight);
        float br = dp(botRight);
        float bl = dp(botLeft);
        return new float[]{tl, tl, tr, tr, br, br, bl, bl};
    }

    private GradientDrawable createCornerBg(int fillColor, float topStart, float topEnd, float botEnd, float botStart,
                                            int strokeCol, float strokeWidthDp) {
        GradientDrawable gd = new GradientDrawable();
        gd.setColor(fillColor);
        gd.setCornerRadii(buildCornerRadii(topStart, topEnd, botEnd, botStart));
        if (strokeWidthDp > 0f) gd.setStroke(Math.max(1, Math.round(dp(strokeWidthDp))), strokeCol);
        return gd;
    }

    private GradientDrawable createPhysicalCornerBg(int fillColor, float topLeft, float topRight, float botRight, float botLeft,
                                                    int strokeCol, float strokeWidthDp) {
        GradientDrawable gd = new GradientDrawable();
        gd.setColor(fillColor);
        gd.setCornerRadii(buildPhysicalCornerRadii(topLeft, topRight, botRight, botLeft));
        if (strokeWidthDp > 0f) gd.setStroke(Math.max(1, Math.round(dp(strokeWidthDp))), strokeCol);
        return gd;
    }

    private Drawable createSegmentedRipple(int fillColor, float topStart, float topEnd, float botEnd, float botStart,
                                           int strokeCol, float strokeWidthDp, int rippleBaseColor) {
        GradientDrawable content = createCornerBg(fillColor, topStart, topEnd, botEnd, botStart, strokeCol, strokeWidthDp);
        GradientDrawable mask = createCornerBg(0xFEFFFFFF, topStart, topEnd, botEnd, botStart, 0, 0f);
        int rippleAlpha = rippleBaseColor == onPrimaryColor ? 46 : (isLight ? 24 : 30);
        return new RippleDrawable(ColorStateList.valueOf(ColorUtils.setAlphaComponent(rippleBaseColor, rippleAlpha)), content, mask);
    }

    private void attachSpringTouch(@NonNull View target, float pressedScale) {
        target.setOnTouchListener((v, event) -> {
            int action = event.getActionMasked();
            if (action == MotionEvent.ACTION_DOWN) {
                v.animate().cancel();
                v.animate().scaleX(pressedScale).scaleY(pressedScale)
                        .setDuration(90L).setInterpolator(new DecelerateInterpolator()).start();
            } else if (action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_CANCEL) {
                v.animate().cancel();
                v.animate().scaleX(1f).scaleY(1f)
                        .setDuration(220L).setInterpolator(new OvershootInterpolator(1.6f)).start();
            }
            return false;
        });
    }

    private void setTextColor(int col, int... ids) {
        for (int id : ids) {
            TextView tv = findViewById(id);
            if (tv != null) tv.setTextColor(col);
        }
    }

    private int resolveThemeColor(int attrId) {
        TypedValue tv = new TypedValue();
        getTheme().resolveAttribute(attrId, tv, true);
        return tv.resourceId != 0 ? getColor(tv.resourceId) : tv.data;
    }

    private float dp(float v) {
        return TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v, getResources().getDisplayMetrics());
    }

    private MMKV vaultPrefs() {
        return NoxVault.prefs(getApplicationContext());
    }

    // =========================================================================
    // 1. شارة الاختيار الدائرية المطابقة لراديو الإعدادات (Settings Check Badge)
    // =========================================================================
    private static class RadioCheckBadgeView extends View {
        private final Paint haloPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint fillPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint checkPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Path checkPath = new Path();

        RadioCheckBadgeView(Context ctx, int fillColor, int checkColor, int haloColor) {
            super(ctx);
            haloPaint.setColor(haloColor);
            haloPaint.setStyle(Paint.Style.FILL);

            fillPaint.setColor(fillColor);
            fillPaint.setStyle(Paint.Style.FILL);

            checkPaint.setColor(checkColor);
            checkPaint.setStyle(Paint.Style.STROKE);
            checkPaint.setStrokeCap(Paint.Cap.ROUND);
            checkPaint.setStrokeJoin(Paint.Join.ROUND);
        }

        @Override
        protected void onDraw(@NonNull Canvas canvas) {
            float w = getWidth();
            float h = getHeight();
            if (w <= 0f || h <= 0f) return;

            float d = getResources().getDisplayMetrics().density;
            float cx = w * 0.5f;
            float cy = h * 0.5f;
            float outerR = Math.min(w, h) * 0.5f;
            float innerR = Math.max(0f, outerR - 1.6f * d);

            canvas.drawCircle(cx, cy, outerR, haloPaint);
            canvas.drawCircle(cx, cy, innerR, fillPaint);

            checkPaint.setStrokeWidth(Math.max(1.8f * d, innerR * 0.19f));
            checkPath.reset();
            checkPath.moveTo(cx - innerR * 0.44f, cy + innerR * 0.04f);
            checkPath.lineTo(cx - innerR * 0.12f, cy + innerR * 0.34f);
            checkPath.lineTo(cx + innerR * 0.44f, cy - innerR * 0.28f);
            canvas.drawPath(checkPath, checkPaint);
        }
    }

    // =========================================================================
    // 2. أيقونة مصغّرة بجانب اسم كل تصميم داخل شارة دائرية
    // =========================================================================
    private static class MiniStyleIconView extends View {
        private final boolean appleStyle;
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final RectF rect = new RectF();
        private int currentColor = Color.TRANSPARENT;

        MiniStyleIconView(Context ctx, boolean appleStyle) {
            super(ctx);
            this.appleStyle = appleStyle;
        }

        void setSelectedState(boolean selected, int activeColor, int idleColor) {
            int target = selected ? activeColor : idleColor;
            if (currentColor != target) {
                currentColor = target;
                paint.setColor(target);
                invalidate();
            }
        }

        @Override
        protected void onDraw(@NonNull Canvas canvas) {
            float w = getWidth();
            float h = getHeight();
            if (w <= 0f || h <= 0f) return;

            float d = getResources().getDisplayMetrics().density;
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(1.5f * d);
            rect.set(1.6f * d, 1.2f * d, w - 1.6f * d, h - 1.2f * d);
            canvas.drawRoundRect(rect, 3.6f * d, 3.6f * d, paint);

            paint.setStyle(Paint.Style.FILL);
            if (appleStyle) {
                rect.set(3.2f * d, 2.8f * d, w - 3.2f * d, h * 0.56f);
                canvas.drawRoundRect(rect, 2f * d, 2f * d, paint);
            } else {
                rect.set(4.4f * d, 4f * d, w - 4.4f * d, h * 0.60f);
                canvas.drawRoundRect(rect, 2f * d, 2f * d, paint);
            }
        }
    }

    // =========================================================================
    // 3. شاشة المعاينة البرمجية الحية لكل تصميم (Nox vs Apple)
    // =========================================================================
    private static class PlayerWireframeView extends View {
        private final boolean isApple;
        private final int accentColor;
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint gradPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final RectF rect = new RectF();
        private final Path clipPath = new Path();

        private LinearGradient coverGrad;
        private LinearGradient appleFadeGrad;
        private int lastW = -1;
        private int lastH = -1;

        PlayerWireframeView(Context ctx, boolean isApple, int accentColor) {
            super(ctx);
            this.isApple = isApple;
            this.accentColor = accentColor;
        }

        @Override
        protected void onDraw(@NonNull Canvas canvas) {
            float w = getWidth();
            float h = getHeight();
            if (w <= 0f || h <= 0f) return;

            float d = getResources().getDisplayMetrics().density;
            float outerR = 13f * d;
            float innerR = 7f * d;
            float[] radii = isApple
                    ? new float[]{innerR, innerR, outerR, outerR, outerR, outerR, innerR, innerR}
                    : new float[]{outerR, outerR, innerR, innerR, innerR, innerR, outerR, outerR};

            if (w != lastW || h != lastH || coverGrad == null) {
                lastW = (int) w;
                lastH = (int) h;
                if (isApple) {
                    coverGrad = new LinearGradient(
                            0f, 0f, w, h * 0.55f,
                            new int[]{0xFF6E45E2, 0xFF3A7BD5, 0xFF1F2A44},
                            null,
                            Shader.TileMode.CLAMP
                    );
                    appleFadeGrad = new LinearGradient(
                            0f, h * 0.30f, 0f, h * 0.54f,
                            new int[]{0x00131722, 0xFF131722},
                            null,
                            Shader.TileMode.CLAMP
                    );
                } else {
                    coverGrad = new LinearGradient(
                            0f, h * 0.16f, w, h * 0.56f,
                            new int[]{0xFF2196F3, 0xFF673AB7},
                            null,
                            Shader.TileMode.CLAMP
                    );
                }
            }

            clipPath.reset();
            rect.set(0f, 0f, w, h);
            clipPath.addRoundRect(rect, radii, Path.Direction.CW);
            canvas.save();
            canvas.clipPath(clipPath);

            paint.setStyle(Paint.Style.FILL);
            paint.setColor(isApple ? 0xFF131722 : 0xFF14181F);
            canvas.drawRect(rect, paint);

            if (isApple) {
                gradPaint.setShader(coverGrad);
                canvas.drawRect(0f, 0f, w, h * 0.54f, gradPaint);
                gradPaint.setShader(null);

                gradPaint.setShader(appleFadeGrad);
                canvas.drawRect(0f, h * 0.30f, w, h * 0.54f, gradPaint);
                gradPaint.setShader(null);

                float metaY = h * 0.56f;
                paint.setColor(0xF2FFFFFF);
                rect.set(12f * d, metaY, w * 0.62f, metaY + 6.5f * d);
                canvas.drawRoundRect(rect, 3.5f * d, 3.5f * d, paint);

                paint.setColor(0x73FFFFFF);
                rect.set(12f * d, metaY + 10f * d, w * 0.40f, metaY + 14.5f * d);
                canvas.drawRoundRect(rect, 2.5f * d, 2.5f * d, paint);

                paint.setColor(0x2EFFFFFF);
                canvas.drawCircle(w - 18f * d, metaY + 6f * d, 7.5f * d, paint);

                float seekY = h * 0.68f;
                paint.setColor(0x38FFFFFF);
                rect.set(12f * d, seekY, w - 12f * d, seekY + 3.5f * d);
                canvas.drawRoundRect(rect, 2f * d, 2f * d, paint);

                paint.setColor(0xEBFFFFFF);
                rect.set(12f * d, seekY, w * 0.46f, seekY + 3.5f * d);
                canvas.drawRoundRect(rect, 2f * d, 2f * d, paint);

                float ctrlY = h * 0.77f;
                paint.setColor(0xD9FFFFFF);
                canvas.drawCircle(w * 0.27f, ctrlY, 5.5f * d, paint);
                canvas.drawCircle(w * 0.73f, ctrlY, 5.5f * d, paint);
                paint.setColor(0xFFFFFFFF);
                canvas.drawCircle(w * 0.50f, ctrlY, 10.5f * d, paint);

                float volY = h * 0.865f;
                paint.setColor(0x33FFFFFF);
                rect.set(16f * d, volY, w - 16f * d, volY + 3f * d);
                canvas.drawRoundRect(rect, 1.5f * d, 1.5f * d, paint);

                paint.setColor(0xCCFFFFFF);
                rect.set(16f * d, volY, w * 0.65f, volY + 3f * d);
                canvas.drawRoundRect(rect, 1.5f * d, 1.5f * d, paint);

                float dockY = h * 0.93f;
                paint.setColor(0x2BFFFFFF);
                canvas.drawCircle(18f * d, dockY, 6.5f * d, paint);
                canvas.drawCircle(w - 18f * d, dockY, 6.5f * d, paint);
                rect.set(w * 0.34f, dockY - 6.5f * d, w * 0.66f, dockY + 6.5f * d);
                canvas.drawRoundRect(rect, 6.5f * d, 6.5f * d, paint);
            } else {
                float topY = 12f * d;
                paint.setColor(0x26FFFFFF);
                canvas.drawCircle(18f * d, topY + 4f * d, 6.5f * d, paint);
                canvas.drawCircle(w - 18f * d, topY + 4f * d, 6.5f * d, paint);
                rect.set(w * 0.34f, topY, w * 0.66f, topY + 8f * d);
                canvas.drawRoundRect(rect, 4f * d, 4f * d, paint);

                float artTop = h * 0.17f;
                float artBot = h * 0.54f;
                float artMargin = 16f * d;
                rect.set(artMargin, artTop, w - artMargin, artBot);
                gradPaint.setShader(coverGrad);
                canvas.drawRoundRect(rect, 12f * d, 12f * d, gradPaint);
                gradPaint.setShader(null);

                float metaY = h * 0.59f;
                paint.setColor(0xEBFFFFFF);
                rect.set(16f * d, metaY, w * 0.68f, metaY + 6.5f * d);
                canvas.drawRoundRect(rect, 3.5f * d, 3.5f * d, paint);

                paint.setColor(0x66FFFFFF);
                rect.set(16f * d, metaY + 10f * d, w * 0.44f, metaY + 14.5f * d);
                canvas.drawRoundRect(rect, 2.5f * d, 2.5f * d, paint);

                float seekY = h * 0.71f;
                paint.setColor(0x2EFFFFFF);
                rect.set(16f * d, seekY, w - 16f * d, seekY + 3.5f * d);
                canvas.drawRoundRect(rect, 2f * d, 2f * d, paint);

                paint.setColor(accentColor);
                rect.set(16f * d, seekY, w * 0.52f, seekY + 3.5f * d);
                canvas.drawRoundRect(rect, 2f * d, 2f * d, paint);

                float ctrlY = h * 0.81f;
                paint.setColor(0x2BFFFFFF);
                canvas.drawCircle(w * 0.26f, ctrlY, 7f * d, paint);
                canvas.drawCircle(w * 0.74f, ctrlY, 7f * d, paint);
                paint.setColor(accentColor);
                canvas.drawCircle(w * 0.50f, ctrlY, 11.5f * d, paint);

                float dockY = h * 0.925f;
                paint.setColor(0x24FFFFFF);
                rect.set(w * 0.30f, dockY - 6f * d, w * 0.70f, dockY + 6f * d);
                canvas.drawRoundRect(rect, 6f * d, 6f * d, paint);
            }

            canvas.restore();
        }
    }
}
