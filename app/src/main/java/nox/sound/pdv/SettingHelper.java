package nox.sound.pdv;

import android.animation.Animator;
import android.animation.AnimatorListenerAdapter;
import android.animation.ValueAnimator;
import android.app.Activity;
import android.app.Application;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.res.ColorStateList;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.ColorFilter;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.TextUtils;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewTreeObserver;
import android.view.Window;
import android.view.animation.DecelerateInterpolator;
import android.view.animation.OvershootInterpolator;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.ComponentActivity;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.core.graphics.ColorUtils;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.core.view.WindowInsetsControllerCompat;
import androidx.interpolator.view.animation.FastOutSlowInInterpolator;

import com.google.android.material.card.MaterialCardView;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.materialswitch.MaterialSwitch;
import com.tencent.mmkv.MMKV;

import java.io.File;
import java.io.IOException;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.TimeUnit;

import okhttp3.Call;
import okhttp3.Callback;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.Response;

public class SettingHelper {

    private static final String TELEGRAM_URL = "https://t.me/X_hance_x";
    private static final String DISCORD_INVITE_URL = "https://discord.gg/6VP6cZUCt";
    private static final String SHARE_APP_URL = "https://hance-pdv.github.io/";
    private static final String PRIVACY_POLICY_URL =
            "https://raw.githubusercontent.com/Hance-PDv/hance-pdv.github.io/refs/heads/main/PrivacyPolicy.txt";

    private static final String LEGACY_PREFS_MFLOW = "mflow_prefs";
    private static final String KEY_MIGRATED_MFLOW = "migrated_mflow_prefs_v1";
    private static final String KEY_SLOWED_SONG = "key_slowed_song";
    private static final String KEY_LAST_MANUAL_QUALITY = "key_last_manual_quality";
    private static final String KEY_CACHED_PRIVACY_POLICY = "cached_privacy_policy_text";

    public static final String KEY_PLAYER_STYLE = "player_style";
    public static final String PLAYER_STYLE_NOX = "nox";
    public static final String PLAYER_STYLE_APPLE = "apple";

    private static final float OUTER_R = 22f;
    private static final float INNER_R = 6f;
    private static final float COMPACT_TITLE_SP = 19.5f;

    private static final OkHttpClient SHARED_HTTP_CLIENT = new OkHttpClient.Builder()
            .connectTimeout(12, TimeUnit.SECONDS)
            .readTimeout(12, TimeUnit.SECONDS)
            .build();

    @FunctionalInterface
    private interface ViewAction<T extends View> {
        void apply(T view);
    }

    private static final class QualityOption {
        final String quality;
        final LinearLayout container;
        final ImageView radioIcon;
        final TextView titleView;

        QualityOption(String quality, LinearLayout container, ImageView radioIcon, TextView titleView) {
            this.quality = quality;
            this.container = container;
            this.radioIcon = radioIcon;
            this.titleView = titleView;
        }
    }

    private static final class StyledDialogHolder {
        final AlertDialog dialog;
        final TextView bodyText;
        final FrameLayout primaryBtn;

        StyledDialogHolder(AlertDialog dialog, TextView bodyText, FrameLayout primaryBtn) {
            this.dialog = dialog;
            this.bodyText = bodyText;
            this.primaryBtn = primaryBtn;
        }
    }

    private static final class MaxHeightScrollView extends ScrollView {
        private final int maxHeightPx;

        MaxHeightScrollView(Context context, int maxHeightPx) {
            super(context);
            this.maxHeightPx = maxHeightPx;
        }

        @Override
        protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
            if (maxHeightPx > 0) {
                heightMeasureSpec = View.MeasureSpec.makeMeasureSpec(maxHeightPx, View.MeasureSpec.AT_MOST);
            }
            super.onMeasure(widthMeasureSpec, heightMeasureSpec);
        }
    }

    private static final class FadeEdgeDrawable extends Drawable {
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final int[] colors;
        private final float[] positions;
        private final boolean topToBottom;
        private float lastH = -1f;

        FadeEdgeDrawable(int[] colors, float[] positions, boolean topToBottom) {
            this.colors = colors;
            this.positions = positions;
            this.topToBottom = topToBottom;
        }

        @Override
        protected void onBoundsChange(@NonNull Rect bounds) {
            super.onBoundsChange(bounds);
            lastH = -1f;
        }

        @Override
        public void draw(@NonNull Canvas canvas) {
            float w = getBounds().width();
            float h = getBounds().height();
            if (w <= 0f || h <= 0f) return;
            if (lastH != h) {
                lastH = h;
                float y0 = topToBottom ? 0f : h;
                float y1 = topToBottom ? h : 0f;
                paint.setShader(new LinearGradient(0f, y0, 0f, y1, colors, positions, Shader.TileMode.CLAMP));
            }
            canvas.drawRect(0f, 0f, w, h, paint);
        }

        @Override
        public void setAlpha(int alpha) {
            paint.setAlpha(alpha);
            invalidateSelf();
        }

        @Override
        public void setColorFilter(ColorFilter colorFilter) {
            paint.setColorFilter(colorFilter);
            invalidateSelf();
        }

        @Override
        public int getOpacity() {
            return PixelFormat.TRANSLUCENT;
        }
    }

    private final Activity activity;
    private final Handler mainHandler = new Handler(Looper.getMainLooper());

    private Typeface fontBold = Typeface.DEFAULT_BOLD;
    private Typeface fontRegular = Typeface.DEFAULT;

    private boolean isLight;
    private int bgColor;
    private int surfaceSegment;
    private int surfaceHairline;
    private int accentBadgeBg;
    private int neutralBadgeBg;
    private int dangerSoftBg;
    private int primaryColor;
    private int onPrimaryColor;
    private int dangerColor;
    private int textPrimary;
    private int textSecondary;

    private View rootLayout;
    private View layoutHeader;
    private View btnBackContainer;
    private View viewTopFade;
    private View viewBottomFade;
    private View viewTitleSpacer;
    private TextView txtLargeTitle;
    private ScrollView scrollSettings;
    private View settingsContent;

    private int baseHeaderPaddingLeft;
    private int baseHeaderPaddingTop;
    private int baseHeaderPaddingRight;
    private int baseHeaderPaddingBottom;
    private int baseContentPaddingLeft;
    private int baseContentPaddingRight;
    private int baseContentPaddingBottom;
    private int systemTopInset;
    private int systemBottomInset;
    private int systemLeftInset;
    private int systemRightInset;
    private boolean titlePositioned = false;

    private LinearLayout cardAccountMain;
    private View cardAccountAvatar;
    private ImageView imgAccountAvatar;
    private TextView txtAccountTitle;
    private TextView txtAccountSubtitle;
    private View layoutAccountSyncedPill;
    private View dotAccountSynced;
    private TextView txtAccountSynced;
    private ImageView imgAccountArrow;
    private View layoutAccountActions;
    private View btnYtRefresh;
    private ProgressBar progressRefreshAccount;
    private ImageView imgRefreshIcon;
    private TextView txtYtRefresh;
    private View btnYtLogout;
    private boolean isRefreshingProfile = false;
    private String lastLoadedAvatar = "";

    private TextView txtFullplayerStyleValue;

    private MaterialSwitch switchSlowedSong;
    private boolean ignoreSlowedSwitchChange = false;

    private LinearLayout btnAudioQuality;
    private TextView txtAudioQualityValue;
    private MaterialSwitch switchAutoQuality;
    private boolean ignoreAutoSwitchChange = false;

    private FrameLayout layoutQualityOptionsWrapper;
    private LinearLayout linearQualityOptions;
    private List<QualityOption> qualityOptions = Collections.emptyList();
    private View dividerQuality1;
    private View dividerQuality2;
    private View floatingQualityPill;
    private GradientDrawable qualityPillDrawable;
    private Bitmap bmpRadioChecked;
    private Bitmap bmpRadioUnchecked;
    private float currentPillTopR;
    private float currentPillBotR;
    private ValueAnimator qualityPillAnimator;
    private ValueAnimator qualityExpandAnimator;
    private Runnable pendingPillUpdateRunnable;
    private String currentSelectedQuality = OnlineMusicManager.QUALITY_64;

    private View btnCheckUpdates;
    private TextView txtCheckUpdatesSub;
    private ProgressBar progressCheckUpdates;
    private View imgUpdatesArrow;
    private TextView txtAppVersionFooter;
    private boolean isCheckingUpdates = false;

    private Call activePrivacyCall;
    private boolean isAttached = false;

    private Application.ActivityLifecycleCallbacks lifecycleCallbacks;
    private ViewTreeObserver.OnWindowFocusChangeListener windowFocusListener;
    private ViewTreeObserver.OnScrollChangedListener scrollChangedListener;
    private View.OnLayoutChangeListener headerLayoutChangeListener;
    private View.OnLayoutChangeListener titleLayoutChangeListener;
    private View.OnLayoutChangeListener qualityLayoutChangeListener;

    public SettingHelper(Activity activity) {
        this.activity = activity;
    }

    public void attach() {
        if (isAttached) return;
        isAttached = true;
        titlePositioned = false;

        migrateLegacyPrefsIfNeeded();
        bindViews();
        applyFonts();
        initPaletteAndBitmaps();
        applySegmentedSurfaces();
        applyBadgesAndColors();
        applyCanvasIcons();
        setupEdgeToEdge();
        setupFadeScrims();
        setupSystemInsets();
        setupBackButton();
        setupScrollEffects();
        setupAccountSection();
        setupPlayerStyleSection();
        setupSlowedSongSection();
        setupAudioQualitySection();
        setupAboutAndCommunitySection();
        registerObservers();

        refreshUI();
    }

    public void refreshUI() {
        if (!isUiActive()) return;
        updateSystemBarAppearance();
        refreshAccountUI();
        refreshPlayerStyleUI();
        refreshSlowedSongUI();
        refreshAudioQualityUI();
        refreshVersionLabels();
    }

    public void detach() {
        if (!isAttached) return;
        isAttached = false;
        titlePositioned = false;
        isCheckingUpdates = false;
        isRefreshingProfile = false;

        if (pendingPillUpdateRunnable != null) {
            mainHandler.removeCallbacks(pendingPillUpdateRunnable);
            pendingPillUpdateRunnable = null;
        }
        cancelAnimator(qualityPillAnimator);
        qualityPillAnimator = null;
        cancelAnimator(qualityExpandAnimator);
        qualityExpandAnimator = null;

        cancelCall(activePrivacyCall);
        activePrivacyCall = null;

        mainHandler.removeCallbacksAndMessages(null);

        if (layoutHeader != null && headerLayoutChangeListener != null) {
            layoutHeader.removeOnLayoutChangeListener(headerLayoutChangeListener);
            headerLayoutChangeListener = null;
        }
        if (txtLargeTitle != null && titleLayoutChangeListener != null) {
            txtLargeTitle.removeOnLayoutChangeListener(titleLayoutChangeListener);
            titleLayoutChangeListener = null;
        }
        if (linearQualityOptions != null && qualityLayoutChangeListener != null) {
            linearQualityOptions.removeOnLayoutChangeListener(qualityLayoutChangeListener);
            qualityLayoutChangeListener = null;
        }
        if (scrollSettings != null && scrollChangedListener != null) {
            try {
                scrollSettings.getViewTreeObserver().removeOnScrollChangedListener(scrollChangedListener);
            } catch (Exception ignored) {}
            scrollChangedListener = null;
        }

        Application app = activity.getApplication();
        if (app != null && lifecycleCallbacks != null) {
            app.unregisterActivityLifecycleCallbacks(lifecycleCallbacks);
            lifecycleCallbacks = null;
        }

        try {
            View decor = activity.getWindow().getDecorView();
            if (decor != null && windowFocusListener != null) {
                decor.getViewTreeObserver().removeOnWindowFocusChangeListener(windowFocusListener);
                windowFocusListener = null;
            }
        } catch (Exception ignored) {}
    }

    private void bindViews() {
        rootLayout = activity.findViewById(R.id.rootLayout);
        layoutHeader = activity.findViewById(R.id.layoutHeader);
        btnBackContainer = activity.findViewById(R.id.btnBackContainer);
        viewTopFade = activity.findViewById(R.id.viewTopFade);
        viewBottomFade = activity.findViewById(R.id.viewBottomFade);
        viewTitleSpacer = activity.findViewById(R.id.viewTitleSpacer);
        txtLargeTitle = activity.findViewById(R.id.txtLargeTitle);
        scrollSettings = activity.findViewById(R.id.scrollSettings);
        settingsContent = activity.findViewById(R.id.settingsContent);

        if (layoutHeader != null) {
            baseHeaderPaddingLeft = layoutHeader.getPaddingLeft();
            baseHeaderPaddingTop = layoutHeader.getPaddingTop();
            baseHeaderPaddingRight = layoutHeader.getPaddingRight();
            baseHeaderPaddingBottom = layoutHeader.getPaddingBottom();
        }
        if (settingsContent != null) {
            baseContentPaddingLeft = settingsContent.getPaddingLeft();
            baseContentPaddingRight = settingsContent.getPaddingRight();
            baseContentPaddingBottom = settingsContent.getPaddingBottom();
        }

        cardAccountMain = activity.findViewById(R.id.cardAccountMain);
        cardAccountAvatar = activity.findViewById(R.id.cardAccountAvatar);
        imgAccountAvatar = activity.findViewById(R.id.imgAccountAvatar);
        txtAccountTitle = activity.findViewById(R.id.txtAccountTitle);
        txtAccountSubtitle = activity.findViewById(R.id.txtAccountSubtitle);
        layoutAccountSyncedPill = activity.findViewById(R.id.layoutAccountSyncedPill);
        dotAccountSynced = activity.findViewById(R.id.dotAccountSynced);
        txtAccountSynced = activity.findViewById(R.id.txtAccountSynced);
        imgAccountArrow = activity.findViewById(R.id.imgAccountArrow);
        layoutAccountActions = activity.findViewById(R.id.layoutAccountActions);
        btnYtRefresh = activity.findViewById(R.id.btnYtRefresh);
        progressRefreshAccount = activity.findViewById(R.id.progressRefreshAccount);
        imgRefreshIcon = activity.findViewById(R.id.imgRefreshIcon);
        txtYtRefresh = activity.findViewById(R.id.txtYtRefresh);
        btnYtLogout = activity.findViewById(R.id.btnYtLogout);

        txtFullplayerStyleValue = activity.findViewById(R.id.txtFullplayerStyleValue);
        switchSlowedSong = activity.findViewById(R.id.switchSlowedSong);

        btnAudioQuality = activity.findViewById(R.id.btnAudioQuality);
        txtAudioQualityValue = activity.findViewById(R.id.txtAudioQualityValue);
        switchAutoQuality = activity.findViewById(R.id.switchAutoQuality);
        layoutQualityOptionsWrapper = activity.findViewById(R.id.layoutQualityOptionsWrapper);
        linearQualityOptions = activity.findViewById(R.id.linearQualityOptions);

        qualityOptions = Arrays.asList(
                new QualityOption(OnlineMusicManager.QUALITY_64, activity.findViewById(R.id.option48),
                        activity.findViewById(R.id.iconRadio48), activity.findViewById(R.id.txtTitle48)),
                new QualityOption(OnlineMusicManager.QUALITY_128, activity.findViewById(R.id.option64),
                        activity.findViewById(R.id.iconRadio64), activity.findViewById(R.id.txtTitle64)),
                new QualityOption(OnlineMusicManager.QUALITY_160, activity.findViewById(R.id.option128),
                        activity.findViewById(R.id.iconRadio128), activity.findViewById(R.id.txtTitle128))
        );
        dividerQuality1 = activity.findViewById(R.id.dividerQuality1);
        dividerQuality2 = activity.findViewById(R.id.dividerQuality2);

        btnCheckUpdates = activity.findViewById(R.id.btnCheckUpdates);
        txtCheckUpdatesSub = activity.findViewById(R.id.txtCheckUpdatesSub);
        progressCheckUpdates = activity.findViewById(R.id.progressCheckUpdates);
        imgUpdatesArrow = activity.findViewById(R.id.imgUpdatesArrow);
        txtAppVersionFooter = activity.findViewById(R.id.txtAppVersionFooter);
    }

    private void initPaletteAndBitmaps() {
        bgColor = color(R.color.lumina_bg);
        primaryColor = resolveThemeColor(com.google.android.material.R.attr.colorPrimary);
        onPrimaryColor = resolveThemeColor(com.google.android.material.R.attr.colorOnPrimary);
        int outlineColor = resolveThemeColor(com.google.android.material.R.attr.colorOutline);
        textPrimary = color(R.color.lumina_text_primary);
        textSecondary = color(R.color.lumina_text_secondary);
        isLight = MiniPlayerController.isLightTheme(activity, rootLayout);

        if (isLight) {
            double lum = ColorUtils.calculateLuminance(bgColor);
            surfaceSegment = lum > 0.94
                    ? ColorUtils.blendARGB(bgColor, 0xFF000000, 0.042f)
                    : ColorUtils.blendARGB(bgColor, 0xFFFFFFFF, 0.80f);
            surfaceHairline = ColorUtils.setAlphaComponent(0xFF000000, 20);
            accentBadgeBg = ColorUtils.setAlphaComponent(primaryColor, 28);
            neutralBadgeBg = ColorUtils.setAlphaComponent(textPrimary, 16);
            dangerColor = 0xFFC62828;
            dangerSoftBg = ColorUtils.blendARGB(surfaceSegment, dangerColor, 0.09f);
        } else {
            surfaceSegment = ColorUtils.blendARGB(bgColor, 0xFFFFFFFF, 0.068f);
            surfaceHairline = ColorUtils.setAlphaComponent(0xFFFFFFFF, 22);
            accentBadgeBg = ColorUtils.setAlphaComponent(primaryColor, 38);
            neutralBadgeBg = ColorUtils.setAlphaComponent(textPrimary, 20);
            dangerColor = 0xFFFF6464;
            dangerSoftBg = ColorUtils.blendARGB(surfaceSegment, dangerColor, 0.13f);
        }

        int radioSizePx = (int) dp(22f);
        bmpRadioChecked = createRadioBitmap(radioSizePx, dp(1f), primaryColor, onPrimaryColor, true);
        bmpRadioUnchecked = createRadioBitmap(radioSizePx, dp(1f), outlineColor, 0, false);
    }

    private void applySegmentedSurfaces() {
        if (btnBackContainer != null) {
            btnBackContainer.setBackground(
                    createSegmentedRipple(surfaceSegment, 99f, 99f, 99f, 99f, surfaceHairline, 0.9f)
            );
        }

        if (btnYtRefresh != null) {
            btnYtRefresh.setBackground(createSegmentedRipple(
                    ColorUtils.blendARGB(surfaceSegment, primaryColor, isLight ? 0.08f : 0.12f),
                    INNER_R, INNER_R, INNER_R, OUTER_R, 0, 0f
            ));
        }
        if (btnYtLogout != null) {
            btnYtLogout.setBackground(createSegmentedRipple(
                    dangerSoftBg, INNER_R, INNER_R, OUTER_R, INNER_R, 0, 0f
            ));
        }

        setSurface(R.id.btnFullplayerStyle, OUTER_R, OUTER_R, OUTER_R, OUTER_R);
        setSurface(R.id.btnSlowedSong, OUTER_R, OUTER_R, INNER_R, INNER_R);
        if (layoutQualityOptionsWrapper != null) {
            layoutQualityOptionsWrapper.setBackground(
                    createCornerBg(surfaceSegment, INNER_R, INNER_R, OUTER_R, OUTER_R, 0, 0f)
            );
        }

        setSurface(R.id.btnCheckUpdates, OUTER_R, OUTER_R, INNER_R, INNER_R);
        setSurface(R.id.btnShareApp, INNER_R, INNER_R, INNER_R, INNER_R);
        setSurface(R.id.btnPrivacyPolicy, INNER_R, INNER_R, OUTER_R, OUTER_R);

        setSurface(R.id.btnTelegram, OUTER_R, OUTER_R, INNER_R, INNER_R);
        setSurface(R.id.btnDiscord, INNER_R, INNER_R, OUTER_R, OUTER_R);
    }

    private void updateAccountCardSurface(boolean loggedIn) {
        if (cardAccountMain == null) return;
        cardAccountMain.setBackground(loggedIn
                ? createCornerBg(surfaceSegment, OUTER_R, OUTER_R, INNER_R, INNER_R, 0, 0f)
                : createSegmentedRipple(surfaceSegment, OUTER_R, OUTER_R, OUTER_R, OUTER_R, 0, 0f));
    }

    private void updateAudioQualityRowSurface(boolean drawerVisible) {
        if (btnAudioQuality == null) return;
        float botR = drawerVisible ? INNER_R : OUTER_R;
        btnAudioQuality.setBackground(
                createSegmentedRipple(surfaceSegment, INNER_R, INNER_R, botR, botR, 0, 0f)
        );
    }

    private void applyBadgesAndColors() {
        forEachView(
                badge -> badge.setBackground(createCornerBg(neutralBadgeBg, 99f, 99f, 99f, 99f, 0, 0f)),
                R.id.badgePlayerStyle,
                R.id.badgeSlowedSong,
                R.id.badgeAudioQuality,
                R.id.badgeUpdates,
                R.id.badgeShare,
                R.id.badgePrivacy,
                R.id.badgeTelegram,
                R.id.badgeDiscord
        );

        if (layoutAccountSyncedPill != null) {
            layoutAccountSyncedPill.setBackground(createCornerBg(accentBadgeBg, 99f, 99f, 99f, 99f, 0, 0f));
        }
        if (dotAccountSynced != null) {
            dotAccountSynced.setBackground(createCornerBg(primaryColor, 99f, 99f, 99f, 99f, 0, 0f));
        }
        if (txtAccountSynced != null) txtAccountSynced.setTextColor(primaryColor);

        if (progressRefreshAccount != null) {
            progressRefreshAccount.setIndeterminateTintList(ColorStateList.valueOf(primaryColor));
        }
        if (progressCheckUpdates != null) {
            progressCheckUpdates.setIndeterminateTintList(ColorStateList.valueOf(primaryColor));
        }

        int subtleDivider = ColorUtils.setAlphaComponent(textPrimary, isLight ? 16 : 22);
        if (dividerQuality1 != null) dividerQuality1.setBackgroundColor(subtleDivider);
        if (dividerQuality2 != null) dividerQuality2.setBackgroundColor(subtleDivider);

        styleMaterialSwitch(switchSlowedSong);
        styleMaterialSwitch(switchAutoQuality);

        forEachText(tv -> tv.setTextColor(textPrimary),
                R.id.txtLargeTitle, R.id.txtAccountTitle, R.id.txtFullplayerStyleTitle,
                R.id.txtSlowedSong, R.id.txtAudioQualityTitle,
                R.id.txtCheckUpdates, R.id.txtShareTitle, R.id.txtPrivacyTitle,
                R.id.txtTelegram, R.id.txtDiscord);

        forEachText(tv -> tv.setTextColor(textSecondary),
                R.id.txtAccountSubtitle, R.id.txtAppearanceHeader, R.id.txtFullplayerStyleValue,
                R.id.txtAudioHeader, R.id.txtSlowedSongSub, R.id.txtAudioQualityValue,
                R.id.txtSub48, R.id.txtSub64, R.id.txtSub128,
                R.id.txtAboutHeader, R.id.txtCheckUpdatesSub, R.id.txtShareSub,
                R.id.txtCommunityHeader, R.id.txtAppVersionFooter);

        forEachText(tv -> tv.setTextColor(primaryColor), R.id.txtYtRefresh);
        forEachText(tv -> tv.setTextColor(dangerColor), R.id.txtYtLogout);
    }

    private void styleMaterialSwitch(@Nullable MaterialSwitch sw) {
        if (sw == null) return;
        int[][] states = {
                {android.R.attr.state_checked},
                {}
        };
        int[] thumbColors = {
                onPrimaryColor,
                ColorUtils.blendARGB(textSecondary, Color.WHITE, isLight ? 0.30f : 0.16f)
        };
        int[] trackColors = {
                primaryColor,
                ColorUtils.setAlphaComponent(textPrimary, isLight ? 24 : 34)
        };
        int[] strokeColors = {
                primaryColor,
                ColorUtils.setAlphaComponent(textPrimary, isLight ? 70 : 84)
        };
        sw.setThumbTintList(new ColorStateList(states, thumbColors));
        sw.setTrackTintList(new ColorStateList(states, trackColors));
        sw.setTrackDecorationTintList(new ColorStateList(states, strokeColors));
    }

    private void applyCanvasIcons() {
        float dp1 = dp(1f);
        setBitmapIcon(R.id.imgRefreshIcon, createRefreshBitmap((int) dp(15f), dp1, primaryColor));
        setBitmapIcon(R.id.imgLogoutIcon, createLogoutBitmap((int) dp(15f), dp1, dangerColor));
        setBitmapIcon(R.id.imgUpdatesIcon, createUpdateArrowBitmap((int) dp(19f), dp1, textPrimary));
        setBitmapIcon(R.id.imgShareIcon, createShareNodesBitmap((int) dp(19f), dp1, textPrimary));
    }

    @SuppressWarnings("deprecation")
    private void setupEdgeToEdge() {
        Window window = activity.getWindow();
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
        Window window = activity.getWindow();
        if (window == null) return;
        View decor = window.getDecorView();
        if (decor == null) return;

        boolean lightTheme = MiniPlayerController.isLightTheme(activity, rootLayout);
        WindowInsetsControllerCompat controller = new WindowInsetsControllerCompat(window, decor);
        controller.setAppearanceLightStatusBars(lightTheme);
        controller.setAppearanceLightNavigationBars(lightTheme);
    }

    private void setupFadeScrims() {
        if (viewTopFade != null) {
            int[] topColors = {
                    ColorUtils.setAlphaComponent(bgColor, 246),
                    ColorUtils.setAlphaComponent(bgColor, 218),
                    ColorUtils.setAlphaComponent(bgColor, 112),
                    ColorUtils.setAlphaComponent(bgColor, 0)
            };
            viewTopFade.setBackground(new FadeEdgeDrawable(topColors, new float[]{0f, 0.55f, 0.80f, 1f}, true));
            viewTopFade.setAlpha(0f);
        }

        if (viewBottomFade != null) {
            int[] bottomColors = {
                    ColorUtils.setAlphaComponent(bgColor, 165),
                    ColorUtils.setAlphaComponent(bgColor, 110),
                    ColorUtils.setAlphaComponent(bgColor, 40),
                    ColorUtils.setAlphaComponent(bgColor, 0)
            };
            viewBottomFade.setBackground(new FadeEdgeDrawable(bottomColors, new float[]{0f, 0.35f, 0.72f, 1f}, false));
        }
    }

    private void setupSystemInsets() {
        View target = rootLayout != null ? rootLayout : activity.getWindow().getDecorView();
        ViewCompat.setOnApplyWindowInsetsListener(target, (v, windowInsets) -> {
            Insets insets = windowInsets.getInsets(
                    WindowInsetsCompat.Type.systemBars() | WindowInsetsCompat.Type.displayCutout()
            );
            systemTopInset = insets.top;
            systemBottomInset = insets.bottom;
            systemLeftInset = insets.left;
            systemRightInset = insets.right;

            if (layoutHeader != null) {
                layoutHeader.setPadding(
                        baseHeaderPaddingLeft + systemLeftInset,
                        baseHeaderPaddingTop + systemTopInset,
                        baseHeaderPaddingRight + systemRightInset,
                        baseHeaderPaddingBottom
                );
            }
            applyScrollAndFadeMetrics();
            if (layoutHeader != null) layoutHeader.post(this::applyScrollAndFadeMetrics);
            return windowInsets;
        });

        if (layoutHeader != null) {
            headerLayoutChangeListener = (v, left, top, right, bottom, oldLeft, oldTop, oldRight, oldBottom) -> {
                if (left != oldLeft || top != oldTop || right != oldRight || bottom != oldBottom) {
                    applyScrollAndFadeMetrics();
                }
            };
            layoutHeader.addOnLayoutChangeListener(headerLayoutChangeListener);
        }

        if (txtLargeTitle != null) {
            titleLayoutChangeListener = (v, left, top, right, bottom, oldLeft, oldTop, oldRight, oldBottom) -> {
                if (left != oldLeft || top != oldTop || right != oldRight || bottom != oldBottom) {
                    syncTitleSpacerHeight();
                    updateScrollEffects();
                }
            };
            txtLargeTitle.addOnLayoutChangeListener(titleLayoutChangeListener);
        }

        ViewCompat.requestApplyInsets(target);
        applyScrollAndFadeMetrics();
    }

    private void syncTitleSpacerHeight() {
        if (txtLargeTitle == null || viewTitleSpacer == null) return;
        int h = txtLargeTitle.getHeight();
        if (h <= 0) return;
        ViewGroup.LayoutParams lp = viewTitleSpacer.getLayoutParams();
        if (lp != null && lp.height != h) {
            lp.height = h;
            viewTitleSpacer.setLayoutParams(lp);
        }
    }

    private void applyScrollAndFadeMetrics() {
        if (!isUiActive()) return;

        syncTitleSpacerHeight();

        int headerH = layoutHeader != null && layoutHeader.getHeight() > 0
                ? layoutHeader.getHeight()
                : (int) dp(60f) + systemTopInset;

        if (settingsContent != null) {
            int targetTop = headerH + (int) dp(4f);
            int targetBottom = baseContentPaddingBottom + systemBottomInset;
            int targetLeft = baseContentPaddingLeft + systemLeftInset;
            int targetRight = baseContentPaddingRight + systemRightInset;

            if (settingsContent.getPaddingTop() != targetTop
                    || settingsContent.getPaddingBottom() != targetBottom
                    || settingsContent.getPaddingLeft() != targetLeft
                    || settingsContent.getPaddingRight() != targetRight) {
                settingsContent.setPadding(targetLeft, targetTop, targetRight, targetBottom);
            }
        }

        if (viewTopFade != null) {
            int targetTopFadeH = headerH + (int) dp(20f);
            ViewGroup.LayoutParams lp = viewTopFade.getLayoutParams();
            if (lp != null && lp.height != targetTopFadeH) {
                lp.height = targetTopFadeH;
                viewTopFade.setLayoutParams(lp);
            }
        }

        if (viewBottomFade != null) {
            int targetBottomFadeH = Math.max((int) dp(24f), systemBottomInset + (int) dp(24f));
            ViewGroup.LayoutParams lp = viewBottomFade.getLayoutParams();
            if (lp != null && lp.height != targetBottomFadeH) {
                lp.height = targetBottomFadeH;
                viewBottomFade.setLayoutParams(lp);
            }
        }

        updateScrollEffects();
    }

    private void updateScrollEffects() {
        if (scrollSettings == null) return;
        int scrollY = scrollSettings.getScrollY();

        if (txtLargeTitle != null && btnBackContainer != null && layoutHeader != null && settingsContent != null) {
            int titleW = txtLargeTitle.getWidth();
            int titleH = txtLargeTitle.getHeight();
            int backH = btnBackContainer.getHeight();
            int headerH = layoutHeader.getHeight();
            int headerW = layoutHeader.getWidth();
            int contentW = settingsContent.getWidth();

            if (titleW > 0 && titleH > 0 && backH > 0 && headerH > 0 && headerW > 0 && contentW > 0) {
                float compactSizePx = TypedValue.applyDimension(
                        TypedValue.COMPLEX_UNIT_SP, COMPACT_TITLE_SP, activity.getResources().getDisplayMetrics()
                );
                float largeSizePx = txtLargeTitle.getTextSize();
                float compactScale = largeSizePx > 0f ? clamp(compactSizePx / largeSizePx, 0.5f, 1f) : 0.65f;

                float expandedCenterY = settingsContent.getPaddingTop() + (titleH / 2f);
                float compactCenterY = layoutHeader.getTop() + layoutHeader.getPaddingTop() + (backH / 2f);
                float collapseRange = Math.max(dp(16f), expandedCenterY - compactCenterY);

                float rawP = clamp(scrollY / collapseRange, 0f, 1f);
                float inv = 1f - rawP;
                float horizP = 1f - (inv * inv * (float) Math.sqrt(inv));
                float scale = 1f + (compactScale - 1f) * rawP;
                float curCenterY = expandedCenterY + (compactCenterY - expandedCenterY) * rawP;

                float expandedStartX;
                float compactStartX;
                float baseStartX;
                if (isRtl()) {
                    expandedStartX = settingsContent.getLeft() + contentW
                            - settingsContent.getPaddingRight() - dp(8f);
                    compactStartX = layoutHeader.getLeft() + btnBackContainer.getLeft() - dp(14f);
                    baseStartX = txtLargeTitle.getRight();
                    txtLargeTitle.setPivotX(titleW);
                } else {
                    expandedStartX = settingsContent.getLeft() + settingsContent.getPaddingLeft() + dp(8f);
                    compactStartX = layoutHeader.getLeft() + btnBackContainer.getRight() + dp(14f);
                    baseStartX = txtLargeTitle.getLeft();
                    txtLargeTitle.setPivotX(0f);
                }

                float curStartX = expandedStartX + (compactStartX - expandedStartX) * horizP;

                txtLargeTitle.setPivotY(titleH / 2f);
                txtLargeTitle.setScaleX(scale);
                txtLargeTitle.setScaleY(scale);
                txtLargeTitle.setTranslationX(curStartX - baseStartX);
                txtLargeTitle.setTranslationY(curCenterY - txtLargeTitle.getTop() - (titleH / 2f));

                if (!titlePositioned) {
                    titlePositioned = true;
                    txtLargeTitle.setAlpha(1f);
                }
            }
        }

        if (viewTopFade != null) {
            viewTopFade.setAlpha(clamp((scrollY - dp(6f)) / dp(32f), 0f, 1f));
        }

        if (viewBottomFade != null) {
            View child = scrollSettings.getChildAt(0);
            if (child != null) {
                int maxScroll = Math.max(0, child.getHeight() - scrollSettings.getHeight());
                int remaining = Math.max(0, maxScroll - scrollY);
                viewBottomFade.setAlpha(clamp(remaining / dp(28f), 0f, 1f));
            }
        }
    }

    private void setupBackButton() {
        if (btnBackContainer == null) return;
        attachSpringTouch(btnBackContainer, 0.90f);
        btnBackContainer.setOnClickListener(v -> {
            if (isActivityInvalid()) return;
            if (activity instanceof ComponentActivity) {
                ((ComponentActivity) activity).getOnBackPressedDispatcher().onBackPressed();
            } else {
                activity.finish();
            }
        });
    }

    private void setupScrollEffects() {
        if (scrollSettings == null) return;
        try {
            IosBounceHelper.attach(scrollSettings);
        } catch (Throwable ignored) {}

        scrollChangedListener = this::updateScrollEffects;
        scrollSettings.getViewTreeObserver().addOnScrollChangedListener(scrollChangedListener);
        scrollSettings.post(this::updateScrollEffects);
    }

    private void setupAccountSection() {
        if (cardAccountMain != null) {
            cardAccountMain.setOnClickListener(v -> {
                if (!YouTubeAccountManager.isLoggedIn(activity) && !isActivityInvalid()) {
                    activity.startActivity(new Intent(activity, YtLoginActivity.class));
                }
            });
        }
        if (btnYtRefresh != null) btnYtRefresh.setOnClickListener(v -> refreshAccountProfileManually());
        if (btnYtLogout != null) btnYtLogout.setOnClickListener(v -> showSignOutDialog());
    }

    private void setRefreshButtonLoading(boolean loading) {
        isRefreshingProfile = loading;
        if (btnYtRefresh != null) btnYtRefresh.setEnabled(!loading);
        if (progressRefreshAccount != null) progressRefreshAccount.setVisibility(loading ? View.VISIBLE : View.GONE);
        if (imgRefreshIcon != null) imgRefreshIcon.setVisibility(loading ? View.GONE : View.VISIBLE);
        if (txtYtRefresh != null) txtYtRefresh.setText(loading ? "Refreshing..." : "Refresh");
    }

    private void refreshAccountProfileManually() {
        if (!isUiActive() || isRefreshingProfile || !YouTubeAccountManager.isLoggedIn(activity)) return;

        setRefreshButtonLoading(true);
        YouTubeAccountManager.fetchAccountProfile(activity, new YouTubeAccountManager.OnAccountProfileListener() {
            @Override
            public void onProfileLoaded(String loadedName, String loadedHandle, String loadedAvatar) {
                mainHandler.post(() -> {
                    if (!isUiActive()) return;
                    setRefreshButtonLoading(false);
                    lastLoadedAvatar = "";
                    refreshAccountUI();
                    showToast("Profile updated");
                });
            }

            @Override
            public void onError(String error) {
                mainHandler.post(() -> {
                    if (!isUiActive()) return;
                    setRefreshButtonLoading(false);
                    showToast("Couldn't refresh profile");
                });
            }
        });
    }

    private void showSignOutDialog() {
        if (isActivityInvalid()) return;
        StyledDialogHolder holder = buildStyledDialog(
                "Sign out",
                "YouTube Music",
                createLogoutBitmap((int) dp(19f), dp(1f), dangerColor),
                0,
                dangerSoftBg,
                dangerColor,
                0,
                "Sign out",
                "Cancel",
                true,
                0.84f
        );
        holder.bodyText.setText("Sign out from your YouTube Music account?");
        holder.primaryBtn.setOnClickListener(v -> {
            holder.dialog.dismiss();
            setRefreshButtonLoading(false);
            YouTubeAccountManager.logout(activity);
            refreshAccountUI();
            showToast("Signed out");
        });
    }

    public void refreshAccountUI() {
        if (!isUiActive()) return;

        boolean loggedIn = YouTubeAccountManager.isLoggedIn(activity);
        updateAccountCardSurface(loggedIn);

        if (cardAccountMain != null) {
            cardAccountMain.setClickable(!loggedIn);
            cardAccountMain.setFocusable(!loggedIn);
        }

        if (cardAccountAvatar instanceof MaterialCardView) {
            MaterialCardView avatarCard = (MaterialCardView) cardAccountAvatar;
            int sizePx = (int) dp(loggedIn ? 52f : 46f);
            ViewGroup.LayoutParams lp = avatarCard.getLayoutParams();
            if (lp != null && lp.width != sizePx) {
                lp.width = sizePx;
                lp.height = sizePx;
                avatarCard.setLayoutParams(lp);
                avatarCard.setRadius(sizePx / 2f);
            }
        }

        if (loggedIn) {
            String name = YouTubeAccountManager.getAccountName(activity);
            String handle = YouTubeAccountManager.getAccountHandle(activity);
            String avatarUrl = YouTubeAccountManager.getAccountAvatar(activity);

            if (txtAccountTitle != null) txtAccountTitle.setText(!name.isEmpty() ? name : "YouTube Music Account");
            if (txtAccountSubtitle != null) txtAccountSubtitle.setText(!handle.isEmpty() ? handle : "Signed in");

            if (imgAccountAvatar != null) {
                imgAccountAvatar.setPadding(0, 0, 0, 0);
                imgAccountAvatar.setBackground(null);
                imgAccountAvatar.setImageTintList(null);
                if (!avatarUrl.isEmpty()) {
                    if (!Objects.equals(avatarUrl, lastLoadedAvatar)) {
                        lastLoadedAvatar = avatarUrl;
                        ImageLoader.loadOnlineAlbumArt(activity, avatarUrl, imgAccountAvatar, R.drawable.icon_art);
                    }
                } else {
                    lastLoadedAvatar = "";
                    imgAccountAvatar.setImageResource(R.drawable.icon_art);
                }
            }

            setVisibility(View.GONE, imgAccountArrow);
            setVisibility(View.VISIBLE, layoutAccountSyncedPill, layoutAccountActions);

            if (name.isEmpty()) {
                YouTubeAccountManager.fetchAccountProfile(activity, new YouTubeAccountManager.OnAccountProfileListener() {
                    @Override
                    public void onProfileLoaded(String loadedName, String loadedHandle, String loadedAvatar) {
                        mainHandler.post(() -> {
                            if (isUiActive() && !loadedName.isEmpty()) refreshAccountUI();
                        });
                    }

                    @Override
                    public void onError(String error) {}
                });
            }
        } else {
            lastLoadedAvatar = "";
            setRefreshButtonLoading(false);
            if (txtAccountTitle != null) txtAccountTitle.setText("YouTube Music");
            if (txtAccountSubtitle != null) txtAccountSubtitle.setText("Sign in to sync your library");
            if (imgAccountAvatar != null) {
                int pad = (int) dp(10f);
                imgAccountAvatar.setPadding(pad, pad, pad, pad);
                imgAccountAvatar.setBackground(createCornerBg(neutralBadgeBg, 99f, 99f, 99f, 99f, 0, 0f));
                imgAccountAvatar.setImageResource(R.drawable.icon_art);
                imgAccountAvatar.setImageTintList(ColorStateList.valueOf(textPrimary));
            }
            setVisibility(View.VISIBLE, imgAccountArrow);
            setVisibility(View.GONE, layoutAccountSyncedPill, layoutAccountActions);
        }
    }

    private void setupPlayerStyleSection() {
        bindClick(R.id.btnFullplayerStyle, () -> {
            if (!isActivityInvalid()) activity.startActivity(new Intent(activity, ChooseActivity.class));
        });
    }

    private void refreshPlayerStyleUI() {
        if (txtFullplayerStyleValue == null) return;
        String savedStyle = vaultPrefs().decodeString(KEY_PLAYER_STYLE, PLAYER_STYLE_NOX);
        txtFullplayerStyleValue.setText(PLAYER_STYLE_APPLE.equalsIgnoreCase(savedStyle) ? "Apple Immersive" : "Nox Classic");
    }

    private void setupSlowedSongSection() {
        if (switchSlowedSong == null) return;

        setSlowedSwitchCheckedSilently(vaultPrefs().decodeBool(KEY_SLOWED_SONG, false));
        switchSlowedSong.setOnCheckedChangeListener((buttonView, isChecked) -> {
            if (ignoreSlowedSwitchChange) return;
            vaultPrefs().encode(KEY_SLOWED_SONG, isChecked);
            if (MusicService.mediaPlayer != null) {
                try {
                    activity.startService(new Intent(activity, MusicService.class)
                            .setAction(MusicService.ACTION_UPDATE_AUDIO_EFFECTS));
                } catch (Exception ignored) {}
            }
        });

        bindClick(R.id.btnSlowedSong, switchSlowedSong::toggle);
    }

    private void setSlowedSwitchCheckedSilently(boolean checked) {
        if (switchSlowedSong == null || switchSlowedSong.isChecked() == checked) return;
        ignoreSlowedSwitchChange = true;
        switchSlowedSong.setChecked(checked);
        ignoreSlowedSwitchChange = false;
    }

    private void refreshSlowedSongUI() {
        setSlowedSwitchCheckedSilently(vaultPrefs().decodeBool(KEY_SLOWED_SONG, false));
    }

    private void setupAudioQualitySection() {
        if (layoutQualityOptionsWrapper != null) {
            qualityPillDrawable = new GradientDrawable();
            qualityPillDrawable.setColor(ColorUtils.setAlphaComponent(primaryColor, isLight ? 30 : 42));

            floatingQualityPill = new View(activity);
            floatingQualityPill.setBackground(qualityPillDrawable);
            floatingQualityPill.setVisibility(View.INVISIBLE);
            layoutQualityOptionsWrapper.addView(floatingQualityPill, 0,
                    new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0));
        }

        if (linearQualityOptions != null) {
            qualityLayoutChangeListener = (v, left, top, right, bottom, oldLeft, oldTop, oldRight, oldBottom) -> {
                if (!isUiActive() || layoutQualityOptionsWrapper == null) return;
                if (layoutQualityOptionsWrapper.getVisibility() != View.VISIBLE) return;
                if (qualityPillAnimator != null && qualityPillAnimator.isRunning()) return;
                syncPillToCurrentSelection();
            };
            linearQualityOptions.addOnLayoutChangeListener(qualityLayoutChangeListener);
        }

        Context appCtx = activity.getApplicationContext();
        String initialQuality = OnlineMusicManager.getSelectedAudioQuality(appCtx);
        boolean isInitialAuto = !isManualQuality(initialQuality);

        if (switchAutoQuality != null) {
            setAutoSwitchCheckedSilently(isInitialAuto);
            setVisibility(isInitialAuto ? View.GONE : View.VISIBLE, layoutQualityOptionsWrapper);
            updateAudioQualityRowSurface(!isInitialAuto);

            if (!isInitialAuto) {
                saveLastManualQuality(initialQuality);
                updateManualQualitySelection(initialQuality, false);
            } else {
                currentSelectedQuality = getSavedManualQuality();
            }
            updateQualitySubtitle(isInitialAuto ? OnlineMusicManager.QUALITY_AUTO : initialQuality);

            switchAutoQuality.setOnCheckedChangeListener((buttonView, isChecked) -> {
                if (ignoreAutoSwitchChange) return;
                if (isChecked) {
                    OnlineMusicManager.setSelectedAudioQuality(appCtx, OnlineMusicManager.QUALITY_AUTO);
                    updateQualitySubtitle(OnlineMusicManager.QUALITY_AUTO);
                    animateQualityDrawer(false);
                } else {
                    String targetQ = getSavedManualQuality();
                    currentSelectedQuality = targetQ;
                    OnlineMusicManager.setSelectedAudioQuality(appCtx, targetQ);
                    updateQualitySubtitle(targetQ);
                    applyQualityVisualState(targetQ);
                    updateAudioQualityRowSurface(true);
                    animateQualityDrawer(true);
                }
            });

            if (btnAudioQuality != null) btnAudioQuality.setOnClickListener(v -> switchAutoQuality.toggle());
        }

        for (QualityOption opt : qualityOptions) {
            if (opt.container != null) {
                opt.container.setOnClickListener(v -> {
                    saveLastManualQuality(opt.quality);
                    OnlineMusicManager.setSelectedAudioQuality(appCtx, opt.quality);
                    updateQualitySubtitle(opt.quality);
                    updateManualQualitySelection(opt.quality, true);
                });
            }
        }
    }

    private void setAutoSwitchCheckedSilently(boolean checked) {
        if (switchAutoQuality == null || switchAutoQuality.isChecked() == checked) return;
        ignoreAutoSwitchChange = true;
        switchAutoQuality.setChecked(checked);
        ignoreAutoSwitchChange = false;
    }

    private void updateQualitySubtitle(String quality) {
        if (txtAudioQualityValue == null) return;
        switch (quality) {
            case OnlineMusicManager.QUALITY_64:
                txtAudioQualityValue.setText("Manual • Data Saver (64 kbps)");
                break;
            case OnlineMusicManager.QUALITY_128:
                txtAudioQualityValue.setText("Manual • Normal (128 kbps)");
                break;
            case OnlineMusicManager.QUALITY_160:
                txtAudioQualityValue.setText("Manual • High (160 kbps)");
                break;
            default:
                txtAudioQualityValue.setText("Adapts to connection");
                break;
        }
    }

    private int findQualityIndex(String quality) {
        for (int i = 0; i < qualityOptions.size(); i++) {
            if (qualityOptions.get(i).quality.equals(quality)) return i;
        }
        return 0;
    }

    private void applyQualityVisualState(String quality) {
        currentSelectedQuality = quality;
        int selectedIdx = findQualityIndex(quality);
        for (int i = 0; i < qualityOptions.size(); i++) {
            QualityOption opt = qualityOptions.get(i);
            boolean selected = i == selectedIdx;
            if (opt.radioIcon != null) opt.radioIcon.setImageBitmap(selected ? bmpRadioChecked : bmpRadioUnchecked);
            if (opt.titleView != null) opt.titleView.setTextColor(selected ? primaryColor : textPrimary);
        }
        if (dividerQuality1 != null) {
            dividerQuality1.setVisibility(selectedIdx == 0 || selectedIdx == 1 ? View.INVISIBLE : View.VISIBLE);
        }
        if (dividerQuality2 != null) {
            dividerQuality2.setVisibility(selectedIdx == 1 || selectedIdx == 2 ? View.INVISIBLE : View.VISIBLE);
        }
    }

    private float getPillTopRadius() {
        return dp(INNER_R);
    }

    private float getPillBottomRadius(int idx) {
        return dp(idx == qualityOptions.size() - 1 ? OUTER_R : INNER_R);
    }

    private void setPillHeight(int height, boolean requestLayout) {
        if (floatingQualityPill == null) return;
        ViewGroup.LayoutParams lp = floatingQualityPill.getLayoutParams();
        if (lp.height != height) {
            lp.height = height;
            if (requestLayout) floatingQualityPill.requestLayout();
            else floatingQualityPill.setLayoutParams(lp);
        }
    }

    private void syncPillToCurrentSelection() {
        if (qualityOptions.isEmpty()) return;
        int selectedIdx = findQualityIndex(currentSelectedQuality);
        View targetView = qualityOptions.get(selectedIdx).container;
        if (targetView != null && targetView.getHeight() > 0) {
            positionPillImmediately(targetView, selectedIdx, targetView.getHeight());
        }
    }

    private void positionPillImmediately(View targetView, int selectedIdx, int heightOverride) {
        if (floatingQualityPill == null || qualityPillDrawable == null || targetView == null) return;
        int endH = heightOverride > 0 ? heightOverride : targetView.getHeight();
        if (endH <= 0) return;

        float topR = getPillTopRadius();
        float botR = getPillBottomRadius(selectedIdx);

        setPillHeight(endH, false);
        floatingQualityPill.setTranslationY(targetView.getTop());
        currentPillTopR = topR;
        currentPillBotR = botR;
        setPillCornerRadii(topR, botR);
        floatingQualityPill.setVisibility(View.VISIBLE);
    }

    private void setPillCornerRadii(float topR, float botR) {
        if (qualityPillDrawable != null) {
            qualityPillDrawable.setCornerRadii(new float[]{
                    topR, topR, topR, topR,
                    botR, botR, botR, botR
            });
        }
    }

    private void updateManualQualitySelection(String quality, boolean animate) {
        if (qualityOptions.isEmpty()) return;
        applyQualityVisualState(quality);

        if (pendingPillUpdateRunnable != null) {
            mainHandler.removeCallbacks(pendingPillUpdateRunnable);
            pendingPillUpdateRunnable = null;
        }

        int selectedIdx = findQualityIndex(quality);
        View targetView = qualityOptions.get(selectedIdx).container;
        if (targetView == null || floatingQualityPill == null || qualityPillDrawable == null) return;

        float targetTopR = getPillTopRadius();
        float targetBotR = getPillBottomRadius(selectedIdx);

        pendingPillUpdateRunnable = () -> {
            pendingPillUpdateRunnable = null;
            if (!isUiActive()) return;

            int endH = targetView.getHeight();
            if (endH <= 0) return;

            cancelAnimator(qualityPillAnimator);

            if (!animate || floatingQualityPill.getVisibility() != View.VISIBLE) {
                positionPillImmediately(targetView, selectedIdx, endH);
                return;
            }

            float endY = targetView.getTop();
            float startY = floatingQualityPill.getTranslationY();
            int startH = floatingQualityPill.getHeight() > 0 ? floatingQualityPill.getHeight() : endH;
            float startTopR = currentPillTopR;
            float startBotR = currentPillBotR;

            qualityPillAnimator = ValueAnimator.ofFloat(0f, 1f);
            qualityPillAnimator.setDuration(220L);
            qualityPillAnimator.setInterpolator(new DecelerateInterpolator(2.0f));
            qualityPillAnimator.addUpdateListener(animation -> {
                float f = (float) animation.getAnimatedValue();
                float curTopR = startTopR + (targetTopR - startTopR) * f;
                float curBotR = startBotR + (targetBotR - startBotR) * f;
                int curH = (int) (startH + (endH - startH) * f);

                floatingQualityPill.setTranslationY(startY + (endY - startY) * f);
                setPillHeight(curH, true);
                currentPillTopR = curTopR;
                currentPillBotR = curBotR;
                setPillCornerRadii(curTopR, curBotR);
            });
            qualityPillAnimator.addListener(new AnimatorListenerAdapter() {
                @Override
                public void onAnimationEnd(Animator animation) {
                    syncPillToCurrentSelection();
                }
            });
            qualityPillAnimator.start();
        };

        if (targetView.getHeight() > 0 && !targetView.isLayoutRequested()) {
            pendingPillUpdateRunnable.run();
        } else {
            targetView.post(pendingPillUpdateRunnable);
        }
    }

    private void animateQualityDrawer(boolean expand) {
        if (layoutQualityOptionsWrapper == null) return;
        cancelAnimator(qualityExpandAnimator);
        cancelAnimator(qualityPillAnimator);

        ViewGroup.LayoutParams wrapperLp = layoutQualityOptionsWrapper.getLayoutParams();
        ViewGroup.LayoutParams innerLp = linearQualityOptions != null ? linearQualityOptions.getLayoutParams() : null;
        boolean currentlyVisible = layoutQualityOptionsWrapper.getVisibility() == View.VISIBLE;

        final int startHeight;
        final int endHeight;
        final float startAlpha;
        final float endAlpha;
        final float startSlideY;
        final float endSlideY;

        if (expand) {
            int availWidth = settingsContent != null
                    ? settingsContent.getWidth() - settingsContent.getPaddingLeft() - settingsContent.getPaddingRight()
                    : 0;
            if (availWidth <= 0) {
                availWidth = Math.max(100, activity.getResources().getDisplayMetrics().widthPixels - (int) dp(32f));
            }
            if (innerLp != null) innerLp.height = ViewGroup.LayoutParams.WRAP_CONTENT;
            layoutQualityOptionsWrapper.measure(
                    View.MeasureSpec.makeMeasureSpec(availWidth, View.MeasureSpec.EXACTLY),
                    View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED)
            );
            int targetH = layoutQualityOptionsWrapper.getMeasuredHeight();
            if (targetH <= 0) return;

            if (floatingQualityPill != null && !currentlyVisible) {
                floatingQualityPill.setVisibility(View.INVISIBLE);
            }
            if (innerLp != null) innerLp.height = targetH;

            startHeight = currentlyVisible ? Math.max(0, layoutQualityOptionsWrapper.getHeight()) : 0;
            endHeight = targetH;
            startAlpha = currentlyVisible ? layoutQualityOptionsWrapper.getAlpha() : 0f;
            endAlpha = 1f;
            startSlideY = -dp(8f) * (1f - startAlpha);
            endSlideY = 0f;

            wrapperLp.height = Math.max(1, startHeight);
            layoutQualityOptionsWrapper.setAlpha(startAlpha);
            layoutQualityOptionsWrapper.setVisibility(View.VISIBLE);
        } else {
            if (!currentlyVisible) return;
            startHeight = layoutQualityOptionsWrapper.getHeight();
            endHeight = 0;
            startAlpha = layoutQualityOptionsWrapper.getAlpha();
            endAlpha = 0f;
            startSlideY = 0f;
            endSlideY = -dp(6f);

            if (innerLp != null && startHeight > 0) innerLp.height = startHeight;
        }

        if (linearQualityOptions != null) linearQualityOptions.setTranslationY(startSlideY);

        qualityExpandAnimator = ValueAnimator.ofFloat(0f, 1f);
        qualityExpandAnimator.setDuration(expand ? 240L : 200L);
        qualityExpandAnimator.setInterpolator(new FastOutSlowInInterpolator());
        qualityExpandAnimator.addUpdateListener(anim -> {
            float f = (float) anim.getAnimatedValue();
            wrapperLp.height = Math.max(1, (int) (startHeight + (endHeight - startHeight) * f));
            layoutQualityOptionsWrapper.setAlpha(startAlpha + (endAlpha - startAlpha) * f);
            if (linearQualityOptions != null) {
                linearQualityOptions.setTranslationY(startSlideY + (endSlideY - startSlideY) * f);
            }
            layoutQualityOptionsWrapper.requestLayout();
        });
        qualityExpandAnimator.addListener(new AnimatorListenerAdapter() {
            @Override
            public void onAnimationEnd(Animator animation) {
                finishDrawerAnimation(expand);
            }

            @Override
            public void onAnimationCancel(Animator animation) {
                finishDrawerAnimation(expand);
            }
        });
        qualityExpandAnimator.start();
    }

    private void finishDrawerAnimation(boolean keepVisible) {
        if (!isUiActive() || layoutQualityOptionsWrapper == null) return;
        layoutQualityOptionsWrapper.setAlpha(1f);
        layoutQualityOptionsWrapper.setVisibility(keepVisible ? View.VISIBLE : View.GONE);
        layoutQualityOptionsWrapper.getLayoutParams().height = ViewGroup.LayoutParams.WRAP_CONTENT;

        if (linearQualityOptions != null) {
            linearQualityOptions.setTranslationY(0f);
            linearQualityOptions.getLayoutParams().height = ViewGroup.LayoutParams.WRAP_CONTENT;
        }
        layoutQualityOptionsWrapper.requestLayout();
        updateAudioQualityRowSurface(keepVisible);

        if (keepVisible) {
            syncPillToCurrentSelection();
            scrollDrawerIntoViewIfNeeded();
        } else {
            updateScrollEffects();
        }
    }

    private void scrollDrawerIntoViewIfNeeded() {
        if (scrollSettings == null || layoutQualityOptionsWrapper == null) return;
        layoutQualityOptionsWrapper.post(() -> {
            if (!isUiActive() || scrollSettings == null || layoutQualityOptionsWrapper == null) return;
            try {
                int[] wrapperLoc = new int[2];
                int[] scrollLoc = new int[2];
                layoutQualityOptionsWrapper.getLocationInWindow(wrapperLoc);
                scrollSettings.getLocationInWindow(scrollLoc);

                int bottomInScroll = (wrapperLoc[1] - scrollLoc[1]) + layoutQualityOptionsWrapper.getHeight();
                int unobstructed = scrollSettings.getHeight() - systemBottomInset - (int) dp(24f);
                int overflow = bottomInScroll - unobstructed;
                if (overflow > 0) scrollSettings.smoothScrollTo(0, scrollSettings.getScrollY() + overflow);
                updateScrollEffects();
            } catch (Exception ignored) {}
        });
    }

    public void refreshAudioQualityUI() {
        String currentQuality = OnlineMusicManager.getSelectedAudioQuality(activity.getApplicationContext());
        boolean isAuto = !isManualQuality(currentQuality);

        if (!isAuto) saveLastManualQuality(currentQuality);
        updateQualitySubtitle(isAuto ? OnlineMusicManager.QUALITY_AUTO : currentQuality);
        setAutoSwitchCheckedSilently(isAuto);

        if (qualityExpandAnimator == null || !qualityExpandAnimator.isRunning()) {
            setVisibility(isAuto ? View.GONE : View.VISIBLE, layoutQualityOptionsWrapper);
            updateAudioQualityRowSurface(!isAuto);
            if (!isAuto) updateManualQualitySelection(currentQuality, false);
        }
    }

    private void setupAboutAndCommunitySection() {
        if (btnCheckUpdates != null) btnCheckUpdates.setOnClickListener(v -> checkForUpdates());
        bindClick(R.id.btnShareApp, this::shareApp);
        bindClick(R.id.btnPrivacyPolicy, this::showPrivacyPolicyDialog);
        bindClick(R.id.btnTelegram, () -> openExternalUrl(TELEGRAM_URL));
        bindClick(R.id.btnDiscord, () -> openExternalUrl(DISCORD_INVITE_URL));
    }

    private void shareApp() {
        if (isActivityInvalid()) return;
        try {
            Intent shareIntent = new Intent(Intent.ACTION_SEND);
            shareIntent.setType("text/plain");
            shareIntent.putExtra(Intent.EXTRA_SUBJECT, "Nox Sound");
            shareIntent.putExtra(Intent.EXTRA_TEXT, "Check out Nox Sound: " + SHARE_APP_URL);
            activity.startActivity(Intent.createChooser(shareIntent, "Share Nox Sound"));
        } catch (Exception e) {
            showToast("Unable to share link");
        }
    }

    private void finishUpdateCheckOnUi(@NonNull Runnable action) {
        Runnable task = () -> {
            if (!isUiActive()) return;
            isCheckingUpdates = false;
            setVisibility(View.GONE, progressCheckUpdates);
            setVisibility(View.VISIBLE, imgUpdatesArrow);
            action.run();
        };
        if (Looper.myLooper() == Looper.getMainLooper()) task.run();
        else mainHandler.post(task);
    }

    private void checkForUpdates() {
        if (!isUiActive() || isCheckingUpdates) return;
        isCheckingUpdates = true;
        setVisibility(View.VISIBLE, progressCheckUpdates);
        setVisibility(View.GONE, imgUpdatesArrow);

        RemoteConfigManager.fetch(activity.getApplicationContext(), new RemoteConfigManager.ConfigCallback() {
            @Override
            public void onConfigLoaded(@NonNull RemoteConfigManager.ConfigData config) {
                finishUpdateCheckOnUi(() -> {
                    String currentVersion = getCurrentAppVersion();
                    String latestVersion = !config.versionName.isEmpty() ? config.versionName : config.minVersionName;
                    boolean hasUpdate = !latestVersion.isEmpty()
                            && RemoteConfigManager.compareVersions(latestVersion, currentVersion) > 0;

                    if (hasUpdate) {
                        String dialogTitle = !config.title.isEmpty() ? config.title : "Update Available";
                        String targetUrl = config.updateUrl != null ? config.updateUrl.trim() : "";
                        boolean hasUrl = !targetUrl.isEmpty();

                        StyledDialogHolder holder = buildStyledDialog(
                                dialogTitle,
                                ensureVersionPrefix(currentVersion) + "  →  " + ensureVersionPrefix(latestVersion),
                                createUpdateArrowBitmap((int) dp(19f), dp(1f), primaryColor),
                                0,
                                accentBadgeBg,
                                primaryColor,
                                260,
                                hasUrl ? "Update now" : "OK",
                                hasUrl ? "Later" : null,
                                false,
                                0.88f
                        );
                        holder.bodyText.setText(formatReleaseNotes(config.message));
                        holder.primaryBtn.setOnClickListener(v -> {
                            holder.dialog.dismiss();
                            if (hasUrl) openExternalUrl(targetUrl);
                        });
                    } else {
                        showToast("You're on the latest version");
                    }
                });
            }

            @Override
            public void onFetchFailed() {
                finishUpdateCheckOnUi(() -> showToast("Failed to check for updates"));
            }
        });
    }

    private void refreshVersionLabels() {
        String verText = ensureVersionPrefix(getCurrentAppVersion());
        if (txtCheckUpdatesSub != null) txtCheckUpdatesSub.setText("Installed: " + verText);
        if (txtAppVersionFooter != null) txtAppVersionFooter.setText("Nox Sound • " + verText + " • Hance PDv");
    }

    private static Paint createStrokePaint(int col, float strokeWidth) {
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setStyle(Paint.Style.STROKE);
        p.setColor(col);
        p.setStrokeWidth(strokeWidth);
        p.setStrokeCap(Paint.Cap.ROUND);
        p.setStrokeJoin(Paint.Join.ROUND);
        return p;
    }

    private static Bitmap createRadioBitmap(int sizePx, float dp1, int strokeOrFillColor, int checkColor, boolean checked) {
        Bitmap bmp = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(bmp);
        Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        float center = sizePx / 2f;

        if (checked) {
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(strokeOrFillColor);
            canvas.drawCircle(center, center, center - dp1, paint);

            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(dp1 * 2.1f);
            paint.setStrokeCap(Paint.Cap.ROUND);
            paint.setStrokeJoin(Paint.Join.ROUND);
            paint.setColor(checkColor);
            Path path = new Path();
            path.moveTo(sizePx * 0.28f, sizePx * 0.52f);
            path.lineTo(sizePx * 0.44f, sizePx * 0.67f);
            path.lineTo(sizePx * 0.72f, sizePx * 0.36f);
            canvas.drawPath(path, paint);
        } else {
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(dp1 * 1.7f);
            paint.setColor(strokeOrFillColor);
            canvas.drawCircle(center, center, center - (dp1 * 2f), paint);
        }
        return bmp;
    }

    private static Bitmap createLogoutBitmap(int sizePx, float dp1, int iconColor) {
        int s = Math.max(sizePx, 24);
        Bitmap bmp = Bitmap.createBitmap(s, s, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(bmp);
        Paint p = createStrokePaint(iconColor, Math.max(1.8f * dp1, s * 0.088f));

        Path door = new Path();
        door.moveTo(s * 0.44f, s * 0.17f);
        door.lineTo(s * 0.25f, s * 0.17f);
        door.quadTo(s * 0.16f, s * 0.17f, s * 0.16f, s * 0.26f);
        door.lineTo(s * 0.16f, s * 0.74f);
        door.quadTo(s * 0.16f, s * 0.83f, s * 0.25f, s * 0.83f);
        door.lineTo(s * 0.44f, s * 0.83f);
        canvas.drawPath(door, p);

        canvas.drawLine(s * 0.39f, s * 0.50f, s * 0.84f, s * 0.50f, p);
        Path arrow = new Path();
        arrow.moveTo(s * 0.66f, s * 0.32f);
        arrow.lineTo(s * 0.84f, s * 0.50f);
        arrow.lineTo(s * 0.66f, s * 0.68f);
        canvas.drawPath(arrow, p);
        return bmp;
    }

    private static Bitmap createRefreshBitmap(int sizePx, float dp1, int iconColor) {
        int s = Math.max(sizePx, 24);
        Bitmap bmp = Bitmap.createBitmap(s, s, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(bmp);
        Paint p = createStrokePaint(iconColor, Math.max(1.8f * dp1, s * 0.088f));

        RectF arc = new RectF(s * 0.20f, s * 0.20f, s * 0.80f, s * 0.80f);
        canvas.drawArc(arc, 35f, 290f, false, p);
        float tipX = s * 0.746f;
        float tipY = s * 0.328f;
        canvas.drawLine(tipX, tipY, tipX - s * 0.145f, tipY, p);
        canvas.drawLine(tipX, tipY, tipX, tipY - s * 0.145f, p);
        return bmp;
    }

    private static Bitmap createUpdateArrowBitmap(int sizePx, float dp1, int iconColor) {
        int s = Math.max(sizePx, 24);
        Bitmap bmp = Bitmap.createBitmap(s, s, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(bmp);
        Paint p = createStrokePaint(iconColor, Math.max(1.7f * dp1, s * 0.082f));

        canvas.drawLine(s * 0.50f, s * 0.19f, s * 0.50f, s * 0.62f, p);
        Path head = new Path();
        head.moveTo(s * 0.32f, s * 0.46f);
        head.lineTo(s * 0.50f, s * 0.64f);
        head.lineTo(s * 0.68f, s * 0.46f);
        canvas.drawPath(head, p);

        Path tray = new Path();
        tray.moveTo(s * 0.20f, s * 0.66f);
        tray.lineTo(s * 0.20f, s * 0.77f);
        tray.lineTo(s * 0.80f, s * 0.77f);
        tray.lineTo(s * 0.80f, s * 0.66f);
        canvas.drawPath(tray, p);
        return bmp;
    }

    private static Bitmap createShareNodesBitmap(int sizePx, float dp1, int iconColor) {
        int s = Math.max(sizePx, 24);
        Bitmap bmp = Bitmap.createBitmap(s, s, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(bmp);
        Paint p = createStrokePaint(iconColor, Math.max(1.65f * dp1, s * 0.08f));

        float r = s * 0.095f;
        canvas.drawCircle(s * 0.26f, s * 0.50f, r, p);
        canvas.drawCircle(s * 0.73f, s * 0.25f, r, p);
        canvas.drawCircle(s * 0.73f, s * 0.75f, r, p);

        canvas.drawLine(s * 0.344f, s * 0.455f, s * 0.646f, s * 0.295f, p);
        canvas.drawLine(s * 0.344f, s * 0.545f, s * 0.646f, s * 0.705f, p);
        return bmp;
    }

    private void setBitmapIcon(int viewId, @Nullable Bitmap bmp) {
        ImageView iv = activity.findViewById(viewId);
        if (iv != null && bmp != null) {
            iv.setImageTintList(null);
            iv.clearColorFilter();
            iv.setImageBitmap(bmp);
        }
    }

    private TextView createStyledText(String text, int col, float sizeSp, Typeface tf) {
        TextView tv = new TextView(activity);
        if (text != null) tv.setText(text);
        tv.setTextColor(col);
        tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, sizeSp);
        tv.setTypeface(tf);
        return tv;
    }

    private StyledDialogHolder buildStyledDialog(
            String title,
            @Nullable String subtitle,
            @Nullable Bitmap headerBitmap,
            int headerIconRes,
            int headerBadgeBg,
            int headerIconTint,
            int maxScrollHeightDp,
            String primaryButtonText,
            @Nullable String secondaryButtonText,
            boolean isDanger,
            float widthFraction
    ) {
        int gapPx = (int) Math.max(1f, dp(3f));
        int halfGapPx = (int) Math.max(1f, dp(1.5f));
        int shellPad = (int) dp(8f);
        float shellRadius = OUTER_R + 8f;

        LinearLayout outerShell = new LinearLayout(activity);
        outerShell.setLayoutParams(new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.WRAP_CONTENT));
        outerShell.setOrientation(LinearLayout.VERTICAL);
        outerShell.setPadding(shellPad, shellPad, shellPad, shellPad);
        outerShell.setBackground(createCornerBg(
                bgColor, shellRadius, shellRadius, shellRadius, shellRadius, surfaceHairline, 0.9f
        ));

        LinearLayout headerSeg = new LinearLayout(activity);
        headerSeg.setLayoutParams(new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));
        headerSeg.setOrientation(LinearLayout.HORIZONTAL);
        headerSeg.setGravity(Gravity.CENTER_VERTICAL);
        headerSeg.setPadding((int) dp(16f), (int) dp(14f), (int) dp(16f), (int) dp(14f));
        headerSeg.setBackground(createCornerBg(surfaceSegment, OUTER_R, OUTER_R, INNER_R, INNER_R, 0, 0f));

        FrameLayout badge = new FrameLayout(activity);
        LinearLayout.LayoutParams badgeLp = new LinearLayout.LayoutParams((int) dp(40f), (int) dp(40f));
        badgeLp.setMarginEnd((int) dp(12f));
        badge.setLayoutParams(badgeLp);
        badge.setBackground(createCornerBg(headerBadgeBg, 99f, 99f, 99f, 99f, 0, 0f));

        ImageView ivHeaderIcon = new ImageView(activity);
        ivHeaderIcon.setLayoutParams(new FrameLayout.LayoutParams(
                (int) dp(19f), (int) dp(19f), Gravity.CENTER));
        ivHeaderIcon.setScaleType(ImageView.ScaleType.FIT_CENTER);
        if (headerBitmap != null) {
            ivHeaderIcon.setImageBitmap(headerBitmap);
        } else if (headerIconRes != 0) {
            ivHeaderIcon.setImageResource(headerIconRes);
            ivHeaderIcon.setImageTintList(ColorStateList.valueOf(headerIconTint));
        }
        badge.addView(ivHeaderIcon);
        headerSeg.addView(badge);

        LinearLayout headerTextCol = new LinearLayout(activity);
        headerTextCol.setLayoutParams(new LinearLayout.LayoutParams(
                0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        headerTextCol.setOrientation(LinearLayout.VERTICAL);

        TextView tvTitle = createStyledText(title, textPrimary, 16.5f, fontBold);
        tvTitle.setMaxLines(2);
        tvTitle.setEllipsize(TextUtils.TruncateAt.END);
        headerTextCol.addView(tvTitle);

        if (subtitle != null && !subtitle.isEmpty()) {
            int pillBg = isDanger ? neutralBadgeBg : accentBadgeBg;
            int pillText = isDanger ? textSecondary : primaryColor;

            TextView tvSub = createStyledText(subtitle, pillText, 11.5f, fontBold);
            tvSub.setBackground(createCornerBg(pillBg, 99f, 99f, 99f, 99f, 0, 0f));
            tvSub.setPadding((int) dp(8f), (int) dp(2.5f), (int) dp(8f), (int) dp(2.5f));
            tvSub.setMaxLines(1);
            tvSub.setEllipsize(TextUtils.TruncateAt.END);

            LinearLayout.LayoutParams subLp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            subLp.topMargin = (int) dp(4f);
            tvSub.setLayoutParams(subLp);
            headerTextCol.addView(tvSub);
        }

        headerSeg.addView(headerTextCol);
        outerShell.addView(headerSeg);

        LinearLayout bodySeg = new LinearLayout(activity);
        LinearLayout.LayoutParams bodyLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        bodyLp.topMargin = gapPx;
        bodySeg.setLayoutParams(bodyLp);
        bodySeg.setOrientation(LinearLayout.VERTICAL);
        bodySeg.setPadding((int) dp(16f), (int) dp(14f), (int) dp(16f), (int) dp(14f));
        bodySeg.setBackground(createCornerBg(surfaceSegment, INNER_R, INNER_R, INNER_R, INNER_R, 0, 0f));

        int maxHeightPx = maxScrollHeightDp > 0 ? (int) dp(maxScrollHeightDp) : 0;
        MaxHeightScrollView scrollView = new MaxHeightScrollView(activity, maxHeightPx);
        scrollView.setVerticalScrollBarEnabled(false);
        scrollView.setOverScrollMode(View.OVER_SCROLL_NEVER);
        scrollView.setLayoutParams(new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));

        TextView tvBody = createStyledText(null, textSecondary, 13.2f, fontRegular);
        tvBody.setLineSpacing(0f, 1.28f);
        scrollView.addView(tvBody);
        bodySeg.addView(scrollView);
        outerShell.addView(bodySeg);

        boolean hasSecondary = secondaryButtonText != null && !secondaryButtonText.isEmpty();
        AlertDialog dialog = new MaterialAlertDialogBuilder(activity)
                .setView(outerShell)
                .create();

        LinearLayout actionRow = new LinearLayout(activity);
        LinearLayout.LayoutParams actionRowLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        actionRowLp.topMargin = gapPx;
        actionRow.setLayoutParams(actionRowLp);
        actionRow.setOrientation(LinearLayout.HORIZONTAL);

        int primaryBg = isDanger ? dangerSoftBg : primaryColor;
        int primaryText = isDanger ? dangerColor : onPrimaryColor;

        FrameLayout framePrimaryBtn = new FrameLayout(activity);
        framePrimaryBtn.setClickable(true);
        framePrimaryBtn.setFocusable(true);

        if (hasSecondary) {
            actionRow.setWeightSum(2f);

            FrameLayout btnSecondary = new FrameLayout(activity);
            LinearLayout.LayoutParams secLp = new LinearLayout.LayoutParams(0, (int) dp(46f), 1f);
            secLp.setMarginEnd(halfGapPx);
            btnSecondary.setLayoutParams(secLp);
            btnSecondary.setBackground(createSegmentedRipple(
                    surfaceSegment, INNER_R, INNER_R, INNER_R, OUTER_R, 0, 0f
            ));
            btnSecondary.setClickable(true);
            btnSecondary.setFocusable(true);
            btnSecondary.setOnClickListener(v -> dialog.dismiss());

            TextView tvSec = createStyledText(secondaryButtonText, textPrimary, 13.5f, fontBold);
            tvSec.setGravity(Gravity.CENTER);
            tvSec.setMaxLines(1);
            tvSec.setEllipsize(TextUtils.TruncateAt.END);
            btnSecondary.addView(tvSec, new FrameLayout.LayoutParams(
                    FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT, Gravity.CENTER));
            actionRow.addView(btnSecondary);

            LinearLayout.LayoutParams priLp = new LinearLayout.LayoutParams(0, (int) dp(46f), 1f);
            priLp.setMarginStart(halfGapPx);
            framePrimaryBtn.setLayoutParams(priLp);
            framePrimaryBtn.setBackground(createSegmentedRipple(
                    primaryBg, INNER_R, INNER_R, OUTER_R, INNER_R, 0, 0f
            ));
        } else {
            framePrimaryBtn.setLayoutParams(new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, (int) dp(46f)));
            framePrimaryBtn.setBackground(createSegmentedRipple(
                    primaryBg, INNER_R, INNER_R, OUTER_R, OUTER_R, 0, 0f
            ));
        }

        TextView tvPri = createStyledText(primaryButtonText, primaryText, 13.5f, fontBold);
        tvPri.setGravity(Gravity.CENTER);
        tvPri.setMaxLines(1);
        tvPri.setEllipsize(TextUtils.TruncateAt.END);
        framePrimaryBtn.addView(tvPri, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT, Gravity.CENTER));
        actionRow.addView(framePrimaryBtn);

        outerShell.addView(actionRow);

        if (dialog.getWindow() != null) {
            dialog.getWindow().setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
        }
        dialog.show();
        if (dialog.getWindow() != null) {
            int screenW = activity.getResources().getDisplayMetrics().widthPixels;
            int dialogWidth = Math.min((int) (screenW * widthFraction), (int) dp(380f));
            dialog.getWindow().setLayout(dialogWidth, ViewGroup.LayoutParams.WRAP_CONTENT);
        }

        return new StyledDialogHolder(dialog, tvBody, framePrimaryBtn);
    }

    private void showPrivacyPolicyDialog() {
        if (isActivityInvalid()) return;

        StyledDialogHolder holder = buildStyledDialog(
                "Privacy Policy",
                null,
                null,
                R.drawable.icon_private,
                neutralBadgeBg,
                textPrimary,
                320,
                "Got it",
                null,
                false,
                0.90f
        );
        holder.bodyText.setText("Loading privacy policy...");
        holder.primaryBtn.setOnClickListener(v -> holder.dialog.dismiss());

        String cachedPolicy = vaultCache().decodeString(KEY_CACHED_PRIVACY_POLICY, "");
        if (cachedPolicy != null && !cachedPolicy.isEmpty()) holder.bodyText.setText(cachedPolicy);

        try {
            File legacyFile = new File(activity.getCacheDir(), "privacy_cache.txt");
            if (legacyFile.exists()) legacyFile.delete();
        } catch (Exception ignored) {}

        cancelCall(activePrivacyCall);
        Request request = new Request.Builder()
                .url(PRIVACY_POLICY_URL)
                .header("User-Agent", "NoxSound-AndroidApp")
                .build();
        activePrivacyCall = SHARED_HTTP_CLIENT.newCall(request);

        holder.dialog.setOnDismissListener(d -> {
            cancelCall(activePrivacyCall);
            activePrivacyCall = null;
        });

        activePrivacyCall.enqueue(new Callback() {
            @Override
            public void onFailure(@NonNull Call call, @NonNull IOException e) {
                if (!call.isCanceled()) activePrivacyCall = null;
            }

            @Override
            public void onResponse(@NonNull Call call, @NonNull Response response) throws IOException {
                try (Response res = response) {
                    if (res.isSuccessful() && res.body() != null) {
                        String remoteText = res.body().string().trim();
                        if (!remoteText.isEmpty()) {
                            vaultCache().encode(KEY_CACHED_PRIVACY_POLICY, remoteText);
                            mainHandler.post(() -> {
                                if (isUiActive() && holder.dialog.isShowing()) {
                                    holder.bodyText.setText(remoteText);
                                }
                            });
                        }
                    }
                } finally {
                    activePrivacyCall = null;
                }
            }
        });
    }

    private void registerObservers() {
        Application app = activity.getApplication();
        if (app != null) {
            lifecycleCallbacks = new Application.ActivityLifecycleCallbacks() {
                @Override public void onActivityCreated(@NonNull Activity act, @Nullable Bundle savedInstanceState) {}
                @Override public void onActivityStarted(@NonNull Activity act) {}
                @Override public void onActivityResumed(@NonNull Activity act) { if (act == activity) refreshUI(); }
                @Override public void onActivityPaused(@NonNull Activity act) {}
                @Override public void onActivityStopped(@NonNull Activity act) {}
                @Override public void onActivitySaveInstanceState(@NonNull Activity act, @NonNull Bundle outState) {}
                @Override public void onActivityDestroyed(@NonNull Activity act) { if (act == activity) detach(); }
            };
            app.registerActivityLifecycleCallbacks(lifecycleCallbacks);
        }

        View decor = activity.getWindow().getDecorView();
        if (decor != null) {
            windowFocusListener = hasFocus -> {
                if (hasFocus) refreshUI();
            };
            decor.getViewTreeObserver().addOnWindowFocusChangeListener(windowFocusListener);
        }
    }

    private void applyFonts() {
        try {
            fontBold = Typeface.createFromAsset(activity.getAssets(), "fonts/bold.ttf");
            fontRegular = Typeface.createFromAsset(activity.getAssets(), "fonts/regular.ttf");
        } catch (Exception ignored) {
            fontBold = Typeface.DEFAULT_BOLD;
            fontRegular = Typeface.DEFAULT;
        }

        forEachText(tv -> tv.setTypeface(fontBold),
                R.id.txtLargeTitle, R.id.txtAccountTitle, R.id.txtAccountSynced,
                R.id.txtYtRefresh, R.id.txtYtLogout, R.id.txtAppearanceHeader, R.id.txtFullplayerStyleTitle,
                R.id.txtAudioHeader, R.id.txtSlowedSong, R.id.txtAudioQualityTitle,
                R.id.txtTitle48, R.id.txtTitle64, R.id.txtTitle128,
                R.id.txtAboutHeader, R.id.txtCheckUpdates, R.id.txtShareTitle, R.id.txtPrivacyTitle,
                R.id.txtCommunityHeader, R.id.txtTelegram, R.id.txtDiscord);

        forEachText(tv -> tv.setTypeface(fontRegular),
                R.id.txtAccountSubtitle, R.id.txtFullplayerStyleValue,
                R.id.txtSlowedSongSub, R.id.txtAudioQualityValue,
                R.id.txtSub48, R.id.txtSub64, R.id.txtSub128,
                R.id.txtCheckUpdatesSub, R.id.txtShareSub, R.id.txtAppVersionFooter);
    }

    private void forEachView(ViewAction<View> action, int... ids) {
        for (int id : ids) {
            View v = activity.findViewById(id);
            if (v != null) action.apply(v);
        }
    }

    private void forEachText(ViewAction<TextView> action, int... ids) {
        for (int id : ids) {
            TextView tv = activity.findViewById(id);
            if (tv != null) action.apply(tv);
        }
    }

    private void bindClick(int viewId, Runnable action) {
        View v = activity.findViewById(viewId);
        if (v != null) v.setOnClickListener(view -> action.run());
    }

    private void setSurface(int viewId, float topStart, float topEnd, float botEnd, float botStart) {
        View v = activity.findViewById(viewId);
        if (v != null) {
            v.setBackground(createSegmentedRipple(surfaceSegment, topStart, topEnd, botEnd, botStart, 0, 0f));
        }
    }

    private boolean isRtl() {
        if (rootLayout != null) {
            return ViewCompat.getLayoutDirection(rootLayout) == ViewCompat.LAYOUT_DIRECTION_RTL;
        }
        return activity.getResources().getConfiguration().getLayoutDirection() == View.LAYOUT_DIRECTION_RTL;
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

    private GradientDrawable createCornerBg(int fillColor, float topStart, float topEnd, float botEnd, float botStart,
                                            int strokeCol, float strokeWidthDp) {
        GradientDrawable gd = new GradientDrawable();
        gd.setColor(fillColor);
        gd.setCornerRadii(buildCornerRadii(topStart, topEnd, botEnd, botStart));
        if (strokeWidthDp > 0f) gd.setStroke((int) Math.max(1f, dp(strokeWidthDp)), strokeCol);
        return gd;
    }

    private Drawable createSegmentedRipple(int fillColor, float topStart, float topEnd, float botEnd, float botStart,
                                           int strokeCol, float strokeWidthDp) {
        GradientDrawable content = createCornerBg(fillColor, topStart, topEnd, botEnd, botStart, strokeCol, strokeWidthDp);
        GradientDrawable mask = createCornerBg(0xFEFFFFFF, topStart, topEnd, botEnd, botStart, 0, 0f);
        int rippleColor = ColorUtils.setAlphaComponent(textPrimary, isLight ? 24 : 30);
        return new RippleDrawable(ColorStateList.valueOf(rippleColor), content, mask);
    }

    private void attachSpringTouch(View target, float pressedScale) {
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

    private void migrateLegacyPrefsIfNeeded() {
        MMKV prefs = vaultPrefs();
        if (prefs.decodeBool(KEY_MIGRATED_MFLOW, false)) return;

        try {
            SharedPreferences old = activity.getApplicationContext()
                    .getSharedPreferences(LEGACY_PREFS_MFLOW, Context.MODE_PRIVATE);
            if (old != null && !old.getAll().isEmpty()) {
                if (old.contains(KEY_SLOWED_SONG)) {
                    prefs.encode(KEY_SLOWED_SONG, old.getBoolean(KEY_SLOWED_SONG, false));
                }
                if (old.contains(KEY_LAST_MANUAL_QUALITY)) {
                    String q = old.getString(KEY_LAST_MANUAL_QUALITY, "");
                    if (isManualQuality(q)) prefs.encode(KEY_LAST_MANUAL_QUALITY, q);
                }
                old.edit().clear().apply();
            }
        } catch (Exception ignored) {}

        prefs.encode(KEY_MIGRATED_MFLOW, true);
    }

    private boolean isActivityInvalid() {
        return activity.isFinishing() || activity.isDestroyed();
    }

    private boolean isUiActive() {
        return isAttached && !isActivityInvalid();
    }

    private float dp(float value) {
        return TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, value, activity.getResources().getDisplayMetrics());
    }

    private static float clamp(float value, float min, float max) {
        return Math.max(min, Math.min(max, value));
    }

    private int color(int resId) {
        return activity.getColor(resId);
    }

    private int resolveThemeColor(int attrId) {
        TypedValue tv = new TypedValue();
        activity.getTheme().resolveAttribute(attrId, tv, true);
        return tv.resourceId != 0 ? color(tv.resourceId) : tv.data;
    }

    private void showToast(String message) {
        Toast.makeText(activity.getApplicationContext(), message, Toast.LENGTH_SHORT).show();
    }

    private static void setVisibility(int visibility, View... views) {
        for (View v : views) {
            if (v != null) v.setVisibility(visibility);
        }
    }

    private static void cancelAnimator(@Nullable Animator animator) {
        if (animator != null && animator.isRunning()) animator.cancel();
    }

    private static void cancelCall(@Nullable Call call) {
        if (call != null && !call.isCanceled()) {
            try {
                call.cancel();
            } catch (Exception ignored) {}
        }
    }

    private static boolean isManualQuality(@Nullable String quality) {
        return OnlineMusicManager.QUALITY_64.equals(quality)
                || OnlineMusicManager.QUALITY_128.equals(quality)
                || OnlineMusicManager.QUALITY_160.equals(quality);
    }

    private String getSavedManualQuality() {
        String saved = vaultPrefs().decodeString(KEY_LAST_MANUAL_QUALITY, OnlineMusicManager.QUALITY_64);
        return isManualQuality(saved) ? saved : OnlineMusicManager.QUALITY_64;
    }

    private void saveLastManualQuality(String quality) {
        if (isManualQuality(quality)) vaultPrefs().encode(KEY_LAST_MANUAL_QUALITY, quality);
    }

    private MMKV vaultPrefs() {
        return NoxVault.prefs(activity.getApplicationContext());
    }

    private MMKV vaultCache() {
        return NoxVault.cache(activity.getApplicationContext());
    }

    private static String ensureVersionPrefix(String version) {
        return version.startsWith("v") || version.startsWith("V") ? version : "v" + version;
    }

    private String getCurrentAppVersion() {
        String ver = RemoteConfigManager.getInstalledVersionName(activity);
        return ver.isEmpty() ? "1.0.0" : ver;
    }

    private static String formatReleaseNotes(String rawBody) {
        String fallback = "A new version of Nox Sound is available with performance improvements and bug fixes.";
        if (rawBody == null || rawBody.trim().isEmpty()) return fallback;
        String cleaned = rawBody
                .replace("\r\n", "\n")
                .replaceAll("(?m)^#{1,6}\\s*", "")
                .replaceAll("(?m)^\\s*[-*+]\\s+", "• ")
                .replace("**", "")
                .replace("__", "")
                .replace("`", "")
                .trim();
        return cleaned.isEmpty() ? fallback : cleaned;
    }

    private void openExternalUrl(String url) {
        if (url == null || url.trim().isEmpty()) return;
        try {
            activity.startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(url.trim())));
        } catch (Exception e) {
            showToast("Unable to open link");
        }
    }
}
