package nox.sound.pdv;

import android.animation.ValueAnimator;
import android.app.Activity;
import android.content.BroadcastReceiver;
import android.content.ContentResolver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.UriPermission;
import android.content.res.ColorStateList;
import android.content.res.Configuration;
import android.database.Cursor;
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
import android.graphics.SweepGradient;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.net.Uri;
import android.os.Build;
import android.os.Environment;
import android.os.Handler;
import android.os.Looper;
import android.provider.DocumentsContract;
import android.text.Editable;
import android.text.TextUtils;
import android.text.TextWatcher;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.animation.DecelerateInterpolator;
import android.view.animation.OvershootInterpolator;
import android.view.inputmethod.InputMethodManager;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.ComponentActivity;
import androidx.activity.OnBackPressedCallback;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatDelegate;
import androidx.core.graphics.ColorUtils;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.core.view.WindowInsetsControllerCompat;
import androidx.interpolator.view.animation.FastOutSlowInInterpolator;
import androidx.lifecycle.Lifecycle;
import androidx.lifecycle.LifecycleEventObserver;
import androidx.lifecycle.LifecycleOwner;
import androidx.recyclerview.widget.DiffUtil;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.bumptech.glide.Glide;
import com.google.android.material.card.MaterialCardView;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.Closeable;
import java.io.DataInputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Date;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import javax.crypto.Cipher;
import javax.crypto.CipherInputStream;
import javax.crypto.spec.IvParameterSpec;
import javax.crypto.spec.SecretKeySpec;

public class DownloadsHelper {

    // ======================== Constants ========================
    private static final String PAYLOAD_SELECTION = "PAYLOAD_SELECTION";
    private static final int TAG_ART_KEY = R.id.iv_search_icon;

    private static final float OUTER_R = 22f;
    private static final float INNER_R = 6f;
    private static final float HEADER_OUTER_R = 21f;

    // ======================== Core & Theme State ========================
    private final ComponentActivity activity;
    private final float density;
    private final VaultBackupController vaultController;

    private Typeface fontBold = Typeface.DEFAULT_BOLD;
    private Typeface fontRegular = Typeface.DEFAULT;

    private int bgColor;
    private int textPrimary;
    private int textSecondary;
    private int primaryColor;
    private int onPrimaryColor;
    private int surfaceSegment;
    private int surfaceHairline;
    private int accentBadgeBg;
    private int neutralBadgeBg;
    private int dangerColor;
    private int dangerSoftBg;
    private int floatFill;
    private int rippleColor;
    private boolean isLightTheme;

    // ======================== Views ========================
    private View rootView;
    private View topBarDownloads, btnBack, layoutVaultActions, btnExportVault, btnImportVault, badgeAutoBackup;
    private View bentoGridRow, cardDownloadsSummary, offlineBadgeContainer, btnPlayAll, btnShuffle;
    private View cardStreamCache, btnClearCache, viewTopFade, viewBottomFade;
    private View searchBoxContainer, layoutEmpty, emptyIconContainer;
    private View floatingSelectionBar, btnFloatClose, btnFloatSelectAll, btnFloatDelete;

    private ImageView imgBack, imgExportVault, imgImportVault, ivDownloadBadge, imgPlayAll, imgShuffleAll;
    private ImageView ivStreamIcon, ivClearCacheIcon, ivSearchIcon, btnClearSearch, ivEmptyIcon;
    private ImageView imgFloatClose, imgFloatSelectAll, imgFloatDelete;

    private TextView tvPageTitle, tvBentoLibLabel, tvDownloadsCount, tvDownloadsStorage;
    private TextView tvStreamTitle, tvCacheSize, tvEmptyTitle, tvEmptySubtitle, tvFloatSelectedCount;

    private EditText etSearchDownloads;
    private ViewGroup cacheRingContainer;
    private CircularCacheRingView circularCacheRing;
    private RecyclerView rvTracks;

    // ======================== Dynamic Drawables & UI Flags ========================
    private GradientDrawable selectAllBgDrawable;
    private GradientDrawable floatActionBgDrawable;
    private Boolean lastImportStandalone = null;
    private Boolean lastSelectionBarShown = null;
    private Boolean lastAllSelected = null;
    private Boolean lastExportModeIcon = null;

    // ======================== Insets & Animation State ========================
    private boolean isFirstEntrance = true;
    private boolean hasCompletedInitialListLoad = false;
    private int navBarBottomInset, imeBottomInset, sysLeftInset, sysRightInset;

    private int[] baseTopPad, baseBentoPad, baseBarMargins, baseEmptyMargins;

    // ======================== Data & Lifecycle State ========================
    private final ArrayList<HashMap<String, Object>> rawOfflineSongs = new ArrayList<>();
    private final ArrayList<HashMap<String, Object>> offlineSongs = new ArrayList<>();
    private final HashSet<String> selectedIds = new HashSet<>();
    private boolean isSelectionMode = false;
    private boolean isExportSelectionMode = false;
    private String searchQuery = "";
    private int lastAnimatedPos = -1;

    private OnBackPressedCallback backCallback;
    private BroadcastReceiver updatesReceiver;
    private boolean isReceiverRegistered = false;
    private boolean isDetached = false;
    private DownloadsAdapter adapter;

    private Bitmap bmpExport, bmpTrash, bmpWarn, bmpOfflineBadge;

    // ======================== Public Lifecycle ========================
    public DownloadsHelper(ComponentActivity activity) {
        this.activity = activity;
        this.density = activity.getResources().getDisplayMetrics().density;
        this.vaultController = new VaultBackupController();
    }

    public void attach() {
        isDetached = false;
        vaultController.registerLauncher();
        bindViews();
        loadFontsAndColors();
        applySegmentedSurfaces();
        setupSystemBarsAndFades();
        setupWindowInsets();
        setupIconsAndTouch();
        setupCircularCacheRing();
        setupRecyclerView();
        setupListeners();
        registerLifecycleAndReceivers();
        reloadAllData(false);
        runEntranceAnimation();
        vaultController.scanMusicFolder(true);
    }

    public void detach() {
        if (isDetached) return;
        isDetached = true;

        if (isReceiverRegistered && updatesReceiver != null) {
            try {
                activity.unregisterReceiver(updatesReceiver);
            } catch (Exception ignored) {}
            isReceiverRegistered = false;
        }
        cancelViewAnimations(topBarDownloads, bentoGridRow, searchBoxContainer, floatingSelectionBar);
        if (circularCacheRing != null) circularCacheRing.cancelAnimation();
        vaultController.shutdown();

        recycleBitmaps(bmpExport, bmpTrash, bmpWarn, bmpOfflineBadge);
        bmpExport = null;
        bmpTrash = null;
        bmpWarn = null;
        bmpOfflineBadge = null;
    }

    public void reloadAllData() {
        reloadAllData(false);
    }

    // ======================== Small Java 1.8 Helpers ========================
    @FunctionalInterface
    private interface IconDrawer {
        void draw(Canvas c, Paint p);
    }

    private float dp(float value) {
        return TypedValue.applyDimension(
                TypedValue.COMPLEX_UNIT_DIP, value, activity.getResources().getDisplayMetrics());
    }

    private int dpPx(float value) {
        return Math.round(dp(value));
    }

    private boolean isActivityInvalid() {
        return isDetached || activity.isFinishing() || activity.isDestroyed();
    }

    private void toast(String message, int duration) {
        Toast.makeText(activity.getApplicationContext(), message, duration).show();
    }

    private static void closeQuietly(Closeable closeable) {
        if (closeable == null) return;
        try {
            closeable.close();
        } catch (Exception ignored) {}
    }

    private void setClick(View view, Runnable action) {
        if (view != null) view.setOnClickListener(v -> action.run());
    }

    private void styleTexts(Typeface typeface, int color, TextView... views) {
        for (TextView tv : views) {
            if (tv != null) {
                tv.setTypeface(typeface);
                tv.setTextColor(color);
            }
        }
    }

    private void tintIcons(int color, ImageView... views) {
        ColorStateList tint = ColorStateList.valueOf(color);
        for (ImageView iv : views) {
            if (iv != null) iv.setImageTintList(tint);
        }
    }

    private void cancelViewAnimations(View... views) {
        for (View v : views) {
            if (v != null) v.animate().cancel();
        }
    }

    private void recycleBitmaps(Bitmap... bitmaps) {
        for (Bitmap bmp : bitmaps) {
            if (bmp != null && !bmp.isRecycled()) bmp.recycle();
        }
    }

    private TextView makeText(String text, int color, float sizeSp, Typeface typeface) {
        TextView tv = new TextView(activity);
        tv.setText(text);
        tv.setTextColor(color);
        tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, sizeSp);
        tv.setTypeface(typeface);
        return tv;
    }

    private int[] capturePadding(View v, float defL, float defT, float defR, float defB) {
        return v != null
                ? new int[]{v.getPaddingLeft(), v.getPaddingTop(), v.getPaddingRight(), v.getPaddingBottom()}
                : new int[]{dpPx(defL), dpPx(defT), dpPx(defR), dpPx(defB)};
    }

    private int[] captureMargins(View v, float defL, float defR, float defB) {
        if (v != null && v.getLayoutParams() instanceof ViewGroup.MarginLayoutParams) {
            ViewGroup.MarginLayoutParams lp = (ViewGroup.MarginLayoutParams) v.getLayoutParams();
            return new int[]{lp.leftMargin, lp.rightMargin, lp.bottomMargin};
        }
        return new int[]{dpPx(defL), dpPx(defR), dpPx(defB)};
    }

    private static String strVal(HashMap<String, Object> map, String key) {
        Object val = map != null ? map.get(key) : null;
        return val != null ? String.valueOf(val) : "";
    }

    // ======================== View Binding & Theme ========================
    private void bindViews() {
        rootView = activity.findViewById(R.id.root_download_manager);

        topBarDownloads = activity.findViewById(R.id.top_bar_downloads);
        btnBack = activity.findViewById(R.id.btn_back);
        imgBack = activity.findViewById(R.id.img_back);
        tvPageTitle = activity.findViewById(R.id.tv_page_title);

        layoutVaultActions = activity.findViewById(R.id.layout_vault_actions);
        btnExportVault = activity.findViewById(R.id.btn_export_vault);
        imgExportVault = activity.findViewById(R.id.img_export_vault);
        btnImportVault = activity.findViewById(R.id.btn_import_vault);
        imgImportVault = activity.findViewById(R.id.img_import_vault);
        badgeAutoBackup = activity.findViewById(R.id.badge_auto_backup);

        bentoGridRow = activity.findViewById(R.id.bento_grid_row);
        cardDownloadsSummary = activity.findViewById(R.id.card_downloads_summary);
        offlineBadgeContainer = activity.findViewById(R.id.frame_layout42);
        ivDownloadBadge = activity.findViewById(R.id.imageview7);
        tvBentoLibLabel = activity.findViewById(R.id.tv_bento_lib_label);
        tvDownloadsCount = activity.findViewById(R.id.tv_downloads_count);
        tvDownloadsStorage = activity.findViewById(R.id.tv_downloads_storage);
        btnPlayAll = activity.findViewById(R.id.btn_play_all_downloads);
        imgPlayAll = activity.findViewById(R.id.img_play_all);
        btnShuffle = activity.findViewById(R.id.btn_shuffle_downloads);
        imgShuffleAll = activity.findViewById(R.id.img_shuffle_all);

        cardStreamCache = activity.findViewById(R.id.card_stream_cache);
        ivStreamIcon = activity.findViewById(R.id.iv_stream_icon);
        tvStreamTitle = activity.findViewById(R.id.tv_stream_title);
        tvCacheSize = activity.findViewById(R.id.tv_cache_size);
        btnClearCache = activity.findViewById(R.id.btn_clear_cache);
        ivClearCacheIcon = activity.findViewById(R.id.iv_clear_cache_icon);
        cacheRingContainer = activity.findViewById(R.id.cache_ring_container);

        viewTopFade = activity.findViewById(R.id.view_top_fade);
        viewBottomFade = activity.findViewById(R.id.view_bottom_fade);

        searchBoxContainer = activity.findViewById(R.id.search_box_container);
        ivSearchIcon = activity.findViewById(R.id.iv_search_icon);
        etSearchDownloads = activity.findViewById(R.id.et_search_downloads);
        btnClearSearch = activity.findViewById(R.id.btn_clear_search);

        rvTracks = activity.findViewById(R.id.rv_downloaded_tracks);
        layoutEmpty = activity.findViewById(R.id.layout_empty_downloads);
        emptyIconContainer = activity.findViewById(R.id.frame_layout46);
        ivEmptyIcon = activity.findViewById(R.id.imageview8);
        tvEmptyTitle = activity.findViewById(R.id.tv_empty_title);
        tvEmptySubtitle = activity.findViewById(R.id.tv_empty_subtitle);

        floatingSelectionBar = activity.findViewById(R.id.floating_selection_bar);
        btnFloatClose = activity.findViewById(R.id.btn_float_close);
        imgFloatClose = activity.findViewById(R.id.img_float_close);
        tvFloatSelectedCount = activity.findViewById(R.id.tv_float_selected_count);
        btnFloatSelectAll = activity.findViewById(R.id.btn_float_select_all);
        imgFloatSelectAll = activity.findViewById(R.id.img_float_select_all);
        btnFloatDelete = activity.findViewById(R.id.btn_float_delete);
        imgFloatDelete = activity.findViewById(R.id.img_float_delete);
    }

    private int resolveThemeColor(int attrId, int fallbackColorRes) {
        TypedValue tv = new TypedValue();
        if (activity.getTheme().resolveAttribute(attrId, tv, true)) {
            if (tv.resourceId != 0) return activity.getColor(tv.resourceId);
            if (tv.data != 0) return tv.data;
        }
        return activity.getColor(fallbackColorRes);
    }

    private boolean isLightThemeActive() {
        try {
            return ColorUtils.calculateLuminance(activity.getColor(R.color.lumina_bg)) > 0.5;
        } catch (Exception ignored) {}
        int mode = AppCompatDelegate.getDefaultNightMode();
        if (mode == AppCompatDelegate.MODE_NIGHT_NO) return true;
        if (mode == AppCompatDelegate.MODE_NIGHT_YES) return false;
        return (activity.getResources().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK)
                != Configuration.UI_MODE_NIGHT_YES;
    }

    private void loadFontsAndColors() {
        try { fontBold = Typeface.createFromAsset(activity.getAssets(), "fonts/bold.ttf"); } catch (Exception ignored) {}
        try { fontRegular = Typeface.createFromAsset(activity.getAssets(), "fonts/regular.ttf"); } catch (Exception ignored) {}

        bgColor = activity.getColor(R.color.lumina_bg);
        primaryColor = resolveThemeColor(com.google.android.material.R.attr.colorPrimary, R.color.lumina_primary);
        onPrimaryColor = resolveThemeColor(com.google.android.material.R.attr.colorOnPrimary, R.color.lumina_on_primary);
        textPrimary = activity.getColor(R.color.lumina_text_primary);
        textSecondary = activity.getColor(R.color.lumina_text_secondary);

        try {
            isLightTheme = MiniPlayerController.isLightTheme(activity, rootView);
        } catch (Throwable ignored) {
            isLightTheme = isLightThemeActive();
        }

        if (isLightTheme) {
            double lum = ColorUtils.calculateLuminance(bgColor);
            surfaceSegment = lum > 0.94
                    ? ColorUtils.blendARGB(bgColor, 0xFF000000, 0.042f)
                    : ColorUtils.blendARGB(bgColor, 0xFFFFFFFF, 0.80f);
            surfaceHairline = ColorUtils.setAlphaComponent(0xFF000000, 20);
            accentBadgeBg = ColorUtils.setAlphaComponent(primaryColor, 28);
            neutralBadgeBg = ColorUtils.setAlphaComponent(textPrimary, 16);
            dangerColor = 0xFFC62828;
            dangerSoftBg = ColorUtils.blendARGB(surfaceSegment, dangerColor, 0.09f);
            floatFill = ColorUtils.blendARGB(bgColor, 0xFFFFFFFF, 0.92f);
            rippleColor = ColorUtils.setAlphaComponent(textPrimary, 24);
        } else {
            surfaceSegment = ColorUtils.blendARGB(bgColor, 0xFFFFFFFF, 0.068f);
            surfaceHairline = ColorUtils.setAlphaComponent(0xFFFFFFFF, 22);
            accentBadgeBg = ColorUtils.setAlphaComponent(primaryColor, 38);
            neutralBadgeBg = ColorUtils.setAlphaComponent(textPrimary, 20);
            dangerColor = 0xFFFF6464;
            dangerSoftBg = ColorUtils.blendARGB(surfaceSegment, dangerColor, 0.13f);
            floatFill = ColorUtils.blendARGB(bgColor, 0xFFFFFFFF, 0.11f);
            rippleColor = ColorUtils.setAlphaComponent(textPrimary, 30);
        }

        styleTexts(fontBold, textPrimary, tvPageTitle, tvStreamTitle, tvDownloadsCount, tvEmptyTitle, tvFloatSelectedCount);
        styleTexts(fontRegular, textSecondary, tvBentoLibLabel, tvCacheSize, tvDownloadsStorage, tvEmptySubtitle);
        if (etSearchDownloads != null) {
            styleTexts(fontRegular, textPrimary, etSearchDownloads);
            etSearchDownloads.setHintTextColor(textSecondary);
        }
    }

    // ======================== Surfaces, Drawables & Insets ========================
    private float[] buildCornerRadii(float tlDp, float trDp, float brDp, float blDp) {
        float tl = dp(tlDp), tr = dp(trDp), br = dp(brDp), bl = dp(blDp);
        return new float[]{tl, tl, tr, tr, br, br, bl, bl};
    }

    private GradientDrawable makeCornerBg(int fill, float tlDp, float trDp, float brDp, float blDp, boolean withStroke) {
        GradientDrawable gd = new GradientDrawable();
        gd.setColor(fill);
        gd.setCornerRadii(buildCornerRadii(tlDp, trDp, brDp, blDp));
        if (withStroke) gd.setStroke(Math.max(1, dpPx(0.9f)), surfaceHairline);
        return gd;
    }

    private RippleDrawable makeSegmentedRipple(int fill, float tlDp, float trDp, float brDp, float blDp,
                                               boolean withStroke, int customRipple) {
        GradientDrawable content = makeCornerBg(fill, tlDp, trDp, brDp, blDp, withStroke);
        GradientDrawable mask = makeCornerBg(0xFEFFFFFF, tlDp, trDp, brDp, blDp, false);
        return new RippleDrawable(ColorStateList.valueOf(customRipple), content, mask);
    }

    private void applyRipple(View target, int fill, float tlDp, float trDp, float brDp, float blDp,
                             boolean withStroke, int customRipple) {
        if (target != null) {
            target.setBackground(makeSegmentedRipple(fill, tlDp, trDp, brDp, blDp, withStroke, customRipple));
        }
    }

    private void applyPairCards(View leftView, View rightView, int fill, float outerR, float innerR, boolean withStroke) {
        if (leftView != null) leftView.setBackground(makeCornerBg(fill, outerR, innerR, innerR, outerR, withStroke));
        if (rightView != null) rightView.setBackground(makeCornerBg(fill, innerR, outerR, outerR, innerR, withStroke));
    }

    private void applyPairRipples(View leftView, View rightView, int fill, float outerR, float innerR, boolean withStroke) {
        applyRipple(leftView, fill, outerR, innerR, innerR, outerR, withStroke, rippleColor);
        applyRipple(rightView, fill, innerR, outerR, outerR, innerR, withStroke, rippleColor);
    }

    private void applySegmentedSurfaces() {
        applyRipple(btnBack, surfaceSegment, HEADER_OUTER_R, HEADER_OUTER_R, HEADER_OUTER_R, HEADER_OUTER_R, true, rippleColor);
        tintIcons(textPrimary, imgBack);

        applyPairRipples(btnExportVault, btnImportVault, surfaceSegment, HEADER_OUTER_R, INNER_R, true);
        lastImportStandalone = false;

        if (badgeAutoBackup != null) {
            GradientDrawable badgeGd = new GradientDrawable();
            badgeGd.setShape(GradientDrawable.OVAL);
            badgeGd.setColor(primaryColor);
            badgeGd.setStroke(Math.max(1, dpPx(1.5f)), surfaceSegment);
            badgeAutoBackup.setBackground(badgeGd);
        }

        applyPairCards(cardDownloadsSummary, cardStreamCache, surfaceSegment, OUTER_R, INNER_R, true);

        for (View badge : new View[]{offlineBadgeContainer, emptyIconContainer}) {
            if (badge != null) badge.setBackground(makeCornerBg(accentBadgeBg, 99f, 99f, 99f, 99f, false));
        }
        tintIcons(primaryColor, ivDownloadBadge, ivEmptyIcon);

        if (btnPlayAll != null) {
            int onPrimaryRipple = ColorUtils.setAlphaComponent(onPrimaryColor, 46);
            applyRipple(btnPlayAll, primaryColor, HEADER_OUTER_R, INNER_R, INNER_R, HEADER_OUTER_R, false, onPrimaryRipple);
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                btnPlayAll.setElevation(dp(3f));
                int shadow = ColorUtils.setAlphaComponent(primaryColor, isLightTheme ? 72 : 120);
                btnPlayAll.setOutlineAmbientShadowColor(shadow);
                btnPlayAll.setOutlineSpotShadowColor(shadow);
            }
        }
        tintIcons(onPrimaryColor, imgPlayAll);
        applyRipple(btnShuffle, neutralBadgeBg, INNER_R, HEADER_OUTER_R, HEADER_OUTER_R, INNER_R, true, rippleColor);
        applyRipple(btnClearCache, dangerSoftBg, 99f, 99f, 99f, 99f, false, rippleColor);

        if (layoutEmpty != null) {
            layoutEmpty.setBackground(null);
            layoutEmpty.setElevation(0f);
        }

        for (View bar : new View[]{searchBoxContainer, floatingSelectionBar}) {
            if (bar != null) {
                bar.setBackground(makeCornerBg(floatFill, 99f, 99f, 99f, 99f, true));
                bar.setElevation(dp(6f));
            }
        }
        applyRipple(btnClearSearch, neutralBadgeBg, 99f, 99f, 99f, 99f, false, rippleColor);
        applyRipple(btnFloatClose, neutralBadgeBg, 99f, 99f, 99f, 99f, false, rippleColor);

        if (btnFloatSelectAll != null) {
            selectAllBgDrawable = makeCornerBg(neutralBadgeBg, OUTER_R, INNER_R, INNER_R, OUTER_R, false);
            GradientDrawable selMask = makeCornerBg(0xFEFFFFFF, OUTER_R, INNER_R, INNER_R, OUTER_R, false);
            btnFloatSelectAll.setBackground(new RippleDrawable(ColorStateList.valueOf(rippleColor), selectAllBgDrawable, selMask));
        }
        if (btnFloatDelete != null) {
            floatActionBgDrawable = makeCornerBg(dangerSoftBg, INNER_R, OUTER_R, OUTER_R, INNER_R, false);
            GradientDrawable actMask = makeCornerBg(0xFEFFFFFF, INNER_R, OUTER_R, OUTER_R, INNER_R, false);
            btnFloatDelete.setBackground(new RippleDrawable(ColorStateList.valueOf(rippleColor), floatActionBgDrawable, actMask));
        }
    }

    private FadeEdgeDrawable makeFadeDrawable(int a0, int a1, int a2, float s1, float s2, boolean topToBottom) {
        int[] colors = {
                ColorUtils.setAlphaComponent(bgColor, a0),
                ColorUtils.setAlphaComponent(bgColor, a1),
                ColorUtils.setAlphaComponent(bgColor, a2),
                ColorUtils.setAlphaComponent(bgColor, 0)
        };
        return new FadeEdgeDrawable(colors, new float[]{0f, s1, s2, 1f}, topToBottom);
    }

    private void setupSystemBarsAndFades() {
        Window window = activity.getWindow();
        if (window != null) {
            WindowCompat.setDecorFitsSystemWindows(window, false);
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                window.setNavigationBarContrastEnforced(false);
                window.setStatusBarContrastEnforced(false);
            }
            if (Build.VERSION.SDK_INT < 35) {
                window.setStatusBarColor(Color.TRANSPARENT);
                window.setNavigationBarColor(Color.TRANSPARENT);
            }
            View decor = window.getDecorView();
            if (decor != null) {
                WindowInsetsControllerCompat controller = new WindowInsetsControllerCompat(window, decor);
                controller.setAppearanceLightStatusBars(isLightTheme);
                controller.setAppearanceLightNavigationBars(isLightTheme);
            }
        }

        if (viewTopFade != null) {
            viewTopFade.setBackground(makeFadeDrawable(240, 185, 84, 0.45f, 0.78f, true));
            viewTopFade.setAlpha(0f);
        }
        if (viewBottomFade != null) {
            viewBottomFade.setBackground(makeFadeDrawable(232, 165, 64, 0.40f, 0.75f, false));
            viewBottomFade.setAlpha(0f);
        }
    }

    private void setupWindowInsets() {
        baseTopPad = capturePadding(topBarDownloads, 16f, 12f, 16f, 10f);
        baseBentoPad = capturePadding(bentoGridRow, 16f, 0f, 16f, 10f);
        baseBarMargins = captureMargins(searchBoxContainer, 16f, 16f, 16f);
        baseEmptyMargins = captureMargins(layoutEmpty, 16f, 16f, 0f);

        Window window = activity.getWindow();
        View insetTarget = rootView != null ? rootView : (window != null ? window.getDecorView() : null);
        if (insetTarget == null) return;

        ViewCompat.setOnApplyWindowInsetsListener(insetTarget, (v, insets) -> {
            Insets sysInsets = insets.getInsets(
                    WindowInsetsCompat.Type.systemBars() | WindowInsetsCompat.Type.displayCutout());
            Insets imeInsets = insets.getInsets(WindowInsetsCompat.Type.ime());

            sysLeftInset = sysInsets.left;
            sysRightInset = sysInsets.right;
            navBarBottomInset = sysInsets.bottom;
            imeBottomInset = imeInsets.bottom;

            int activeBottom = Math.max(navBarBottomInset, imeBottomInset);

            if (topBarDownloads != null) {
                topBarDownloads.setPadding(
                        baseTopPad[0] + sysLeftInset,
                        baseTopPad[1] + sysInsets.top,
                        baseTopPad[2] + sysRightInset,
                        baseTopPad[3]
                );
            }
            if (bentoGridRow != null) {
                bentoGridRow.setPadding(
                        baseBentoPad[0] + sysLeftInset,
                        baseBentoPad[1],
                        baseBentoPad[2] + sysRightInset,
                        baseBentoPad[3]
                );
            }

            setBarMargins(searchBoxContainer, baseBarMargins[0] + sysLeftInset,
                    baseBarMargins[1] + sysRightInset, baseBarMargins[2] + activeBottom);
            setBarMargins(floatingSelectionBar, baseBarMargins[0] + sysLeftInset,
                    baseBarMargins[1] + sysRightInset, baseBarMargins[2] + navBarBottomInset);

            if (viewBottomFade != null && viewBottomFade.getLayoutParams() != null) {
                int targetBottomFadeH = Math.max(dpPx(74f), activeBottom + dpPx(78f));
                ViewGroup.LayoutParams lp = viewBottomFade.getLayoutParams();
                if (lp.height != targetBottomFadeH) {
                    lp.height = targetBottomFadeH;
                    viewBottomFade.setLayoutParams(lp);
                }
            }

            updateRecyclerBottomPadding();
            updateEmptyLayoutMargins();
            updateScrollEffects();
            return insets;
        });
        ViewCompat.requestApplyInsets(insetTarget);
    }

    private void setBarMargins(View view, int left, int right, int bottom) {
        if (view != null && view.getLayoutParams() instanceof ViewGroup.MarginLayoutParams) {
            ViewGroup.MarginLayoutParams mlp = (ViewGroup.MarginLayoutParams) view.getLayoutParams();
            if (mlp.leftMargin != left || mlp.rightMargin != right || mlp.bottomMargin != bottom) {
                mlp.leftMargin = left;
                mlp.rightMargin = right;
                mlp.bottomMargin = bottom;
                view.setLayoutParams(mlp);
            }
        }
    }

    private void updateRecyclerBottomPadding() {
        if (rvTracks == null) return;
        int targetPadBottom = dpPx(86f) + Math.max(navBarBottomInset, imeBottomInset);
        if (rvTracks.getPaddingBottom() != targetPadBottom
                || rvTracks.getPaddingLeft() != sysLeftInset
                || rvTracks.getPaddingRight() != sysRightInset) {
            rvTracks.setPadding(sysLeftInset, 0, sysRightInset, targetPadBottom);
        }
    }

    private void updateEmptyLayoutMargins() {
        boolean searchVisible = !isSelectionMode && !rawOfflineSongs.isEmpty();
        int targetBottom = Math.max(navBarBottomInset, imeBottomInset) + (searchVisible ? dpPx(72f) : 0);
        setBarMargins(layoutEmpty, baseEmptyMargins[0] + sysLeftInset,
                baseEmptyMargins[1] + sysRightInset, targetBottom);
    }

    private void updateScrollEffects() {
        if (rvTracks == null) return;
        boolean hasList = !offlineSongs.isEmpty();
        int scrollY = hasList ? rvTracks.computeVerticalScrollOffset() : 0;

        if (viewTopFade != null) {
            float topAlpha = hasList ? (scrollY - dp(4f)) / dp(24f) : 0f;
            viewTopFade.setAlpha(Math.max(0f, Math.min(1f, topAlpha)));
        }
        if (viewBottomFade != null) {
            if (!hasList) {
                viewBottomFade.setAlpha(0f);
            } else {
                int maxScroll = Math.max(0, rvTracks.computeVerticalScrollRange() - rvTracks.computeVerticalScrollExtent());
                float bottomAlpha = maxScroll > 0 ? Math.max(0, maxScroll - scrollY) / dp(28f) : 0f;
                viewBottomFade.setAlpha(Math.max(0f, Math.min(1f, bottomAlpha)));
            }
        }
    }

    // ======================== Icons, Ring & Touch ========================
    private void drawBackupCloud(Canvas c, Paint p, float u) {
        Path cloud = new Path();
        cloud.addArc(new RectF(3.0f * u, 11.2f * u, 10.6f * u, 18.8f * u), 90f, 162f);
        cloud.arcTo(new RectF(5.7f * u, 5.0f * u, 16.7f * u, 16.0f * u), 172f, 186f, false);
        cloud.arcTo(new RectF(12.5f * u, 10.2f * u, 21.1f * u, 18.8f * u), 268f, 182f, false);
        c.drawPath(cloud, p);
    }

    private void setupIconsAndTouch() {
        final int iconPx = Math.max(24, dpPx(24f));
        final float u = iconPx / 24f;
        IconMaker icons = new IconMaker(iconPx);

        bmpExport = icons.make(2.0f, (c, p) -> {
            drawBackupCloud(c, p, u);
            c.drawLine(12 * u, 12 * u, 12 * u, 20.5f * u, p);
            Path arrow = new Path();
            arrow.moveTo(9 * u, 15 * u);
            arrow.lineTo(12 * u, 12 * u);
            arrow.lineTo(15 * u, 15 * u);
            c.drawPath(arrow, p);
        });

        Bitmap bmpImport = icons.make(2.0f, (c, p) -> {
            drawBackupCloud(c, p, u);
            c.drawLine(12 * u, 12 * u, 12 * u, 20.5f * u, p);
            Path arrow = new Path();
            arrow.moveTo(9 * u, 17.5f * u);
            arrow.lineTo(12 * u, 20.5f * u);
            arrow.lineTo(15 * u, 17.5f * u);
            c.drawPath(arrow, p);
        });

        bmpTrash = icons.make(2.0f, (c, p) -> {
            c.drawLine(3 * u, 6 * u, 21 * u, 6 * u, p);
            Path path = new Path();
            path.moveTo(8 * u, 6 * u);
            path.lineTo(8 * u, 4 * u);
            path.lineTo(16 * u, 4 * u);
            path.lineTo(16 * u, 6 * u);
            path.moveTo(6 * u, 6 * u);
            path.lineTo(7 * u, 20 * u);
            path.lineTo(17 * u, 20 * u);
            path.lineTo(18 * u, 6 * u);
            c.drawPath(path, p);
            c.drawLine(10 * u, 10 * u, 10 * u, 16 * u, p);
            c.drawLine(14 * u, 10 * u, 14 * u, 16 * u, p);
        });

        Bitmap bmpSelectAll = icons.make(2.1f, (c, p) -> {
            Path path = new Path();
            path.moveTo(3 * u, 12.5f * u);
            path.lineTo(7.5f * u, 17 * u);
            path.lineTo(16 * u, 7.5f * u);
            path.moveTo(11.5f * u, 17 * u);
            path.lineTo(20.5f * u, 7.5f * u);
            c.drawPath(path, p);
        });

        Bitmap bmpStream = icons.make(2.1f, (c, p) -> {
            c.drawLine(4 * u, 10 * u, 4 * u, 14 * u, p);
            c.drawLine(8 * u, 7 * u, 8 * u, 17 * u, p);
            c.drawLine(12 * u, 4 * u, 12 * u, 20 * u, p);
            c.drawLine(16 * u, 8 * u, 16 * u, 16 * u, p);
            c.drawLine(20 * u, 10 * u, 20 * u, 14 * u, p);
        });

        Bitmap bmpShuffle = icons.make(2.1f, (c, p) -> {
            Path path = new Path();
            path.moveTo(16 * u, 3 * u);
            path.lineTo(21 * u, 3 * u);
            path.lineTo(21 * u, 8 * u);
            path.moveTo(21 * u, 16 * u);
            path.lineTo(21 * u, 21 * u);
            path.lineTo(16 * u, 21 * u);
            c.drawPath(path, p);
            c.drawLine(4 * u, 20 * u, 21 * u, 3 * u, p);
            c.drawLine(15 * u, 15 * u, 21 * u, 21 * u, p);
            c.drawLine(4 * u, 4 * u, 9 * u, 9 * u, p);
        });

        Bitmap bmpSearch = icons.make(2.1f, (c, p) -> {
            c.drawCircle(11 * u, 11 * u, 6.5f * u, p);
            c.drawLine(16 * u, 16 * u, 20.5f * u, 20.5f * u, p);
        });

        Bitmap bmpClose = icons.make(2.2f, (c, p) -> {
            c.drawLine(6 * u, 6 * u, 18 * u, 18 * u, p);
            c.drawLine(18 * u, 6 * u, 6 * u, 18 * u, p);
        });

        bmpWarn = icons.make(2.1f, (c, p) -> {
            Path tri = new Path();
            tri.moveTo(12 * u, 3 * u);
            tri.lineTo(21 * u, 19 * u);
            tri.lineTo(3 * u, 19 * u);
            tri.close();
            c.drawPath(tri, p);
            c.drawLine(12 * u, 9 * u, 12 * u, 13.5f * u, p);
            c.drawPoint(12 * u, 16.5f * u, p);
        });

        bmpOfflineBadge = icons.make(2.2f, (c, p) -> {
            Path check = new Path();
            check.moveTo(6 * u, 12.5f * u);
            check.lineTo(10.2f * u, 16.5f * u);
            check.lineTo(18 * u, 8f * u);
            c.drawPath(check, p);
        });

        bindIcon(imgExportVault, bmpExport, textPrimary);
        bindIcon(imgImportVault, bmpImport, textPrimary);
        bindIcon(ivStreamIcon, bmpStream, primaryColor);
        bindIcon(ivClearCacheIcon, bmpTrash, dangerColor);
        bindIcon(imgShuffleAll, bmpShuffle, textPrimary);
        bindIcon(ivSearchIcon, bmpSearch, textSecondary);
        bindIcon(btnClearSearch, bmpClose, textPrimary);
        bindIcon(imgFloatClose, bmpClose, textPrimary);
        bindIcon(imgFloatSelectAll, bmpSelectAll, textPrimary);
        bindIcon(imgFloatDelete, bmpTrash, dangerColor);

        attachSpringTouchAll(0.90f, btnBack, btnExportVault, btnImportVault, btnClearCache, btnClearSearch, btnFloatClose);
        attachSpringTouchAll(0.92f, btnPlayAll, btnShuffle, btnFloatSelectAll, btnFloatDelete);
    }

    private void setupCircularCacheRing() {
        circularCacheRing = new CircularCacheRingView(activity);
        circularCacheRing.setLayoutParams(new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        if (cacheRingContainer != null) {
            View oldProgress = activity.findViewById(R.id.progress_stream_cache);
            if (oldProgress != null && oldProgress.getParent() == cacheRingContainer) {
                cacheRingContainer.removeView(oldProgress);
            }
            cacheRingContainer.addView(circularCacheRing);
        }
    }

    // ======================== RecyclerView & Listeners ========================
    private void setupRecyclerView() {
        adapter = new DownloadsAdapter();
        if (rvTracks == null) return;
        rvTracks.setLayoutManager(new LinearLayoutManager(activity));
        rvTracks.setItemAnimator(null);
        rvTracks.setHasFixedSize(true);
        rvTracks.setAdapter(adapter);
        rvTracks.addOnScrollListener(new RecyclerView.OnScrollListener() {
            @Override
            public void onScrolled(@NonNull RecyclerView recyclerView, int dx, int dy) {
                updateScrollEffects();
            }
        });
        rvTracks.post(this::updateScrollEffects);
    }

    private void setupListeners() {
        backCallback = new OnBackPressedCallback(false) {
            @Override
            public void handleOnBackPressed() {
                exitSelectionMode();
            }
        };
        activity.getOnBackPressedDispatcher().addCallback(activity, backCallback);

        setClick(btnBack, () -> {
            if (isSelectionMode) {
                exitSelectionMode();
            } else if (!activity.isFinishing() && !activity.isDestroyed()) {
                activity.getOnBackPressedDispatcher().onBackPressed();
            }
        });
        setClick(btnExportVault, vaultController::onExportClicked);
        setClick(btnImportVault, vaultController::onImportClicked);
        setClick(btnFloatClose, this::exitSelectionMode);
        setClick(btnFloatSelectAll, this::toggleSelectAll);
        setClick(btnFloatDelete, this::onFloatPrimaryAction);
        setClick(btnClearCache, this::onClearCacheClicked);
        setClick(btnClearSearch, () -> {
            if (etSearchDownloads != null) etSearchDownloads.setText("");
        });
        setClick(btnPlayAll, () -> startPlayback(0, false));
        setClick(btnShuffle, () -> startPlayback(0, true));

        if (etSearchDownloads != null) {
            etSearchDownloads.addTextChangedListener(new TextWatcher() {
                @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
                @Override public void afterTextChanged(Editable s) {}
                @Override
                public void onTextChanged(CharSequence s, int start, int before, int count) {
                    String nextQuery = s != null ? s.toString().trim() : "";
                    if (nextQuery.equals(searchQuery)) return;
                    searchQuery = nextQuery;
                    if (btnClearSearch != null) {
                        btnClearSearch.setVisibility(searchQuery.isEmpty() ? View.GONE : View.VISIBLE);
                    }
                    applyFilterAndRefresh(true);
                }
            });
        }
    }

    private void toggleSelectAll() {
        if (offlineSongs.isEmpty()) return;
        if (selectedIds.size() >= offlineSongs.size()) {
            selectedIds.clear();
        } else {
            selectedIds.clear();
            for (HashMap<String, Object> t : offlineSongs) {
                String id = strVal(t, "offline_id");
                if (!id.isEmpty()) selectedIds.add(id);
            }
        }
        adapter.notifyItemRangeChanged(0, offlineSongs.size(), PAYLOAD_SELECTION);
        syncHeaderAndStatsUI();
    }

    private void onFloatPrimaryAction() {
        if (!isSelectionMode || selectedIds.isEmpty()) return;
        if (isExportSelectionMode) {
            vaultController.exportSelectedIds(selectedIds);
            return;
        }
        int n = selectedIds.size();
        showConfirmDialog(
                "Delete Selected Tracks",
                "Remove " + n + (n == 1 ? " offline track" : " offline tracks") + " from your device?",
                "Delete",
                () -> {
                    OfflineDownloadManager.deleteTracksByIds(activity, selectedIds);
                    exitSelectionMode();
                    reloadAllData(false);
                }
        );
    }

    private void onClearCacheClicked() {
        long bytes = OfflineDownloadManager.getStreamCacheSizeBytes(activity);
        if (bytes <= 0L) return;
        showConfirmDialog(
                "Clear Stream Cache",
                "Free up " + OfflineDownloadManager.formatBytes(bytes) + " of cached streaming audio? Your offline downloads will remain safe.",
                "Clear Cache",
                () -> {
                    OfflineDownloadManager.clearStreamCache(activity);
                    refreshCacheUI();
                    toast("Stream cache cleared", Toast.LENGTH_SHORT);
                }
        );
    }

    private void registerLifecycleAndReceivers() {
        updatesReceiver = new BroadcastReceiver() {
            @Override
            public void onReceive(Context context, Intent intent) {
                if (isActivityInvalid() || intent == null) return;
                String action = intent.getAction();
                if ("MFLOW_OFFLINE_DOWNLOADS_UPDATED".equals(action)) reloadAllData(false);
                else if ("MFLOW_UPDATE_PLAYER_UI".equals(action)) refreshCacheUI();
            }
        };

        try {
            IntentFilter filter = new IntentFilter();
            filter.addAction("MFLOW_OFFLINE_DOWNLOADS_UPDATED");
            filter.addAction("MFLOW_UPDATE_PLAYER_UI");
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                activity.registerReceiver(updatesReceiver, filter, Context.RECEIVER_NOT_EXPORTED);
            } else {
                activity.registerReceiver(updatesReceiver, filter);
            }
            isReceiverRegistered = true;
        } catch (Exception ignored) {}

        activity.getLifecycle().addObserver(new LifecycleEventObserver() {
            @Override
            public void onStateChanged(@NonNull LifecycleOwner source, @NonNull Lifecycle.Event event) {
                if (event == Lifecycle.Event.ON_RESUME) {
                    reloadAllData(true);
                    vaultController.scanMusicFolder(false);
                } else if (event == Lifecycle.Event.ON_DESTROY) {
                    detach();
                    source.getLifecycle().removeObserver(this);
                }
            }
        });
    }

    private void runEntranceAnimation() {
        View[] views = {topBarDownloads, bentoGridRow, searchBoxContainer};
        int delayIdx = 0;
        for (View v : views) {
            if (v == null || v.getVisibility() != View.VISIBLE) continue;
            v.setAlpha(0f);
            v.setTranslationY(dp(10f));
            v.animate().alpha(1f).translationY(0f).setDuration(240L).setStartDelay(delayIdx++ * 40L)
                    .setInterpolator(new FastOutSlowInInterpolator()).start();
        }
    }

    // ======================== Selection, Data & UI Sync ========================
    private void enterExportSelectionMode() {
        if (rawOfflineSongs.isEmpty()) return;
        if (!isSelectionMode) selectedIds.clear();
        isSelectionMode = true;
        isExportSelectionMode = true;
        if (adapter != null && !offlineSongs.isEmpty()) {
            adapter.notifyItemRangeChanged(0, offlineSongs.size(), PAYLOAD_SELECTION);
        }
        syncHeaderAndStatsUI();
    }

    private void exitSelectionMode() {
        isSelectionMode = false;
        isExportSelectionMode = false;
        selectedIds.clear();
        if (adapter != null && !offlineSongs.isEmpty()) {
            adapter.notifyItemRangeChanged(0, offlineSongs.size(), PAYLOAD_SELECTION);
        }
        syncHeaderAndStatsUI();
    }

    private void reloadAllData(boolean fromResume) {
        ArrayList<HashMap<String, Object>> latest = OfflineDownloadManager.getDownloadedTracks(activity);
        if (fromResume && hasCompletedInitialListLoad && areTrackListsEqual(rawOfflineSongs, latest)) {
            refreshCacheUI();
            vaultController.syncBadgeVisibility();
            return;
        }

        rawOfflineSongs.clear();
        if (latest != null) rawOfflineSongs.addAll(latest);

        if (rawOfflineSongs.isEmpty() && !searchQuery.isEmpty()) {
            searchQuery = "";
            if (etSearchDownloads != null) etSearchDownloads.setText("");
            if (btnClearSearch != null) btnClearSearch.setVisibility(View.GONE);
        }

        if (isSelectionMode) {
            HashSet<String> valid = new HashSet<>();
            for (HashMap<String, Object> t : rawOfflineSongs) {
                String id = strVal(t, "offline_id");
                if (!id.isEmpty()) valid.add(id);
            }
            selectedIds.retainAll(valid);
            if (selectedIds.isEmpty() && !isExportSelectionMode) {
                isSelectionMode = false;
            }
        }
        applyFilterAndRefresh(false);
        hasCompletedInitialListLoad = true;
    }

    private void applyFilterAndRefresh(boolean scrollToTop) {
        final ArrayList<HashMap<String, Object>> oldSnapshot = new ArrayList<>(offlineSongs);
        final ArrayList<HashMap<String, Object>> nextFiltered = new ArrayList<>();

        if (searchQuery.isEmpty()) {
            nextFiltered.addAll(rawOfflineSongs);
        } else {
            String q = searchQuery.toLowerCase(Locale.US);
            for (HashMap<String, Object> track : rawOfflineSongs) {
                String t = strVal(track, "title").toLowerCase(Locale.US);
                String a = strVal(track, "artist").toLowerCase(Locale.US);
                String al = strVal(track, "album").toLowerCase(Locale.US);
                if (t.contains(q) || a.contains(q) || al.contains(q)) {
                    nextFiltered.add(track);
                }
            }
        }

        DiffUtil.DiffResult diffResult = DiffUtil.calculateDiff(new DiffUtil.Callback() {
            @Override public int getOldListSize() { return oldSnapshot.size(); }
            @Override public int getNewListSize() { return nextFiltered.size(); }

            @Override
            public boolean areItemsTheSame(int oldPos, int newPos) {
                String oldId = strVal(oldSnapshot.get(oldPos), "offline_id");
                String newId = strVal(nextFiltered.get(newPos), "offline_id");
                return !oldId.isEmpty() && oldId.equals(newId);
            }

            @Override
            public boolean areContentsTheSame(int oldPos, int newPos) {
                HashMap<String, Object> o = oldSnapshot.get(oldPos);
                HashMap<String, Object> n = nextFiltered.get(newPos);
                return Objects.equals(strVal(o, "title"), strVal(n, "title"))
                        && Objects.equals(strVal(o, "artist"), strVal(n, "artist"))
                        && Objects.equals(strVal(o, "artwork"), strVal(n, "artwork"))
                        && Objects.equals(strVal(o, "remote_artwork"), strVal(n, "remote_artwork"));
            }
        }, false);

        offlineSongs.clear();
        offlineSongs.addAll(nextFiltered);

        if (adapter != null) diffResult.dispatchUpdatesTo(adapter);
        if (scrollToTop && rvTracks != null && !offlineSongs.isEmpty()) rvTracks.scrollToPosition(0);
        syncHeaderAndStatsUI();
        if (rvTracks != null) rvTracks.post(this::updateScrollEffects);
    }

    private static boolean areTrackListsEqual(List<HashMap<String, Object>> a, List<HashMap<String, Object>> b) {
        if (a == b) return true;
        if (a == null || b == null || a.size() != b.size()) return false;
        for (int i = 0; i < a.size(); i++) {
            HashMap<String, Object> m1 = a.get(i), m2 = b.get(i);
            if (!Objects.equals(strVal(m1, "offline_id"), strVal(m2, "offline_id"))
                    || !Objects.equals(strVal(m1, "title"), strVal(m2, "title"))
                    || !Objects.equals(strVal(m1, "artist"), strVal(m2, "artist"))
                    || !Objects.equals(strVal(m1, "artwork"), strVal(m2, "artwork"))) {
                return false;
            }
        }
        return true;
    }

    private void refreshCacheUI() {
        long usedBytes = OfflineDownloadManager.getStreamCacheSizeBytes(activity);
        long maxBytes = OnlinePlaybackHelper.MAX_CACHE_SIZE;

        float ratio = usedBytes <= 0L ? 0f : Math.min(1f, Math.max(0.03f, (float) usedBytes / (float) maxBytes));
        int pct = usedBytes <= 0L ? 0 : (int) Math.min(100, Math.max(1, Math.round((usedBytes * 100.0) / maxBytes)));

        if (tvCacheSize != null) {
            tvCacheSize.setText(OfflineDownloadManager.formatBytes(usedBytes) + " / " + OfflineDownloadManager.formatBytes(maxBytes));
        }
        if (circularCacheRing != null) {
            circularCacheRing.animateTo(ratio, pct, isFirstEntrance ? 750L : 340L, isFirstEntrance ? 120L : 0L);
        }
        isFirstEntrance = false;
        setControlEnabled(btnClearCache, usedBytes > 0L, 0.40f);
    }

    private void syncHeaderAndStatsUI() {
        if (backCallback != null) backCallback.setEnabled(isSelectionMode);
        refreshCacheUI();
        updateRecyclerBottomPadding();
        updateEmptyLayoutMargins();
        vaultController.syncBadgeVisibility();

        int totalCount = rawOfflineSongs.size();
        long totalBytes = 0L;
        for (HashMap<String, Object> track : rawOfflineSongs) {
            Object sz = track.get("file_size");
            if (sz instanceof Number) totalBytes += ((Number) sz).longValue();
        }

        if (tvDownloadsCount != null) tvDownloadsCount.setText(totalCount + (totalCount == 1 ? " Track" : " Tracks"));
        if (tvDownloadsStorage != null) tvDownloadsStorage.setText(OfflineDownloadManager.formatBytes(totalBytes) + " stored");

        boolean hasVisibleTracks = !offlineSongs.isEmpty();
        setControlEnabled(btnPlayAll, hasVisibleTracks, 0.42f);
        setControlEnabled(btnShuffle, hasVisibleTracks, 0.42f);

        if (layoutVaultActions != null) layoutVaultActions.setVisibility(View.VISIBLE);
        boolean importStandalone = isSelectionMode && isExportSelectionMode;
        if (btnExportVault != null) {
            btnExportVault.setVisibility(importStandalone ? View.GONE : View.VISIBLE);
            if (!importStandalone) setControlEnabled(btnExportVault, totalCount > 0, 0.45f);
        }
        if (!Boolean.valueOf(importStandalone).equals(lastImportStandalone)) {
            lastImportStandalone = importStandalone;
            float leftR = importStandalone ? HEADER_OUTER_R : INNER_R;
            applyRipple(btnImportVault, surfaceSegment, leftR, HEADER_OUTER_R, HEADER_OUTER_R, leftR, true, rippleColor);
        }

        boolean shouldShowSearch = !isSelectionMode && !rawOfflineSongs.isEmpty();
        if (!shouldShowSearch) {
            if (searchBoxContainer != null) {
                searchBoxContainer.animate().cancel();
                if (isSelectionMode || !hasCompletedInitialListLoad) {
                    searchBoxContainer.setVisibility(View.GONE);
                } else {
                    animateBarVisibility(searchBoxContainer, false, 14f);
                }
            }
        } else {
            animateBarVisibility(searchBoxContainer, true, 14f);
        }

        if (isSelectionMode && (lastSelectionBarShown == null || !lastSelectionBarShown)) {
            hideSoftKeyboard();
        }
        lastSelectionBarShown = isSelectionMode;

        if (isSelectionMode) {
            if (tvFloatSelectedCount != null) tvFloatSelectedCount.setText(selectedIds.size() + " Selected");

            boolean allSelected = hasVisibleTracks && selectedIds.size() >= offlineSongs.size();
            if (!Boolean.valueOf(allSelected).equals(lastAllSelected)) {
                lastAllSelected = allSelected;
                if (selectAllBgDrawable != null) selectAllBgDrawable.setColor(allSelected ? accentBadgeBg : neutralBadgeBg);
                tintIcons(allSelected ? primaryColor : textPrimary, imgFloatSelectAll);
            }

            setControlEnabled(btnFloatDelete, !selectedIds.isEmpty(), 0.40f);
            if (!Boolean.valueOf(isExportSelectionMode).equals(lastExportModeIcon)) {
                lastExportModeIcon = isExportSelectionMode;
                if (floatActionBgDrawable != null) {
                    floatActionBgDrawable.setColor(isExportSelectionMode ? accentBadgeBg : dangerSoftBg);
                }
                if (isExportSelectionMode) {
                    bindIcon(imgFloatDelete, bmpExport, primaryColor);
                } else {
                    bindIcon(imgFloatDelete, bmpTrash, dangerColor);
                }
            }
            animateBarVisibility(floatingSelectionBar, true, 14f);
        } else {
            lastAllSelected = null;
            lastExportModeIcon = null;
            animateBarVisibility(floatingSelectionBar, false, 14f);
        }

        if (layoutEmpty != null && rvTracks != null) {
            boolean isEmpty = offlineSongs.isEmpty();
            layoutEmpty.setVisibility(isEmpty ? View.VISIBLE : View.GONE);
            rvTracks.setVisibility(isEmpty ? View.GONE : View.VISIBLE);
            if (isEmpty && tvEmptyTitle != null && tvEmptySubtitle != null) {
                if (!rawOfflineSongs.isEmpty() && !searchQuery.isEmpty()) {
                    tvEmptyTitle.setText("No Matching Tracks");
                    tvEmptySubtitle.setText("No downloaded tracks matched \"" + searchQuery + "\".");
                } else {
                    tvEmptyTitle.setText("No Offline Tracks");
                    tvEmptySubtitle.setText("Save any track from the player to listen here anytime without an internet connection.");
                }
            }
        }
        updateScrollEffects();
    }

    private void hideSoftKeyboard() {
        try {
            InputMethodManager imm = (InputMethodManager) activity.getSystemService(Context.INPUT_METHOD_SERVICE);
            if (imm != null && etSearchDownloads != null) {
                imm.hideSoftInputFromWindow(etSearchDownloads.getWindowToken(), 0);
                etSearchDownloads.clearFocus();
            }
        } catch (Exception ignored) {}
    }

    private void setControlEnabled(View view, boolean enabled, float disabledAlpha) {
        if (view != null) {
            view.setEnabled(enabled);
            view.setAlpha(enabled ? 1.0f : disabledAlpha);
        }
    }

    private void animateBarVisibility(View bar, boolean show, float offsetDp) {
        if (bar == null) return;
        bar.animate().cancel();
        if (show) {
            if (bar.getVisibility() != View.VISIBLE) {
                bar.setVisibility(View.VISIBLE);
                bar.setAlpha(0f);
                bar.setTranslationY(dp(offsetDp));
                bar.animate().alpha(1f).translationY(0f).setDuration(190L)
                        .setInterpolator(new DecelerateInterpolator()).start();
            } else {
                bar.setAlpha(1f);
                bar.setTranslationY(0f);
            }
        } else if (bar.getVisibility() == View.VISIBLE) {
            bar.animate().alpha(0f).translationY(dp(offsetDp)).setDuration(140L)
                    .withEndAction(() -> {
                        if (!isDetached) bar.setVisibility(View.GONE);
                    }).start();
        }
    }

    private void startPlayback(int startIndex, boolean shuffle) {
        if (offlineSongs.isEmpty()) return;
        ArrayList<HashMap<String, Object>> queue = new ArrayList<>();
        for (HashMap<String, Object> track : offlineSongs) {
            HashMap<String, Object> copy = new HashMap<>(track);
            String localPath = String.valueOf(copy.get("path"));
            String localArt = strVal(copy, "artwork");
            String localArtUri = (!localArt.isEmpty() && new File(localArt).exists())
                    ? Uri.fromFile(new File(localArt)).toString() : "";
            copy.put("path", localPath);
            copy.put("stream_url", localPath);
            copy.put("audio", localPath);
            copy.put("artwork", localArt);
            copy.put("artwork_url", localArtUri);
            copy.remove("videoId");
            queue.add(copy);
        }
        if (shuffle) {
            Collections.shuffle(queue);
            startIndex = 0;
        }
        MusicService.songList = queue;
        MusicService.currentIndex = startIndex;
        Intent playIntent = new Intent(activity, MusicService.class);
        playIntent.setAction("ACTION_PLAY");
        playIntent.putExtra("index", startIndex);
        activity.startForegroundService(playIntent);
    }

    // ======================== Vault Backup Controller ========================
    private class VaultBackupController {
        private static final String KEY_MUSIC_TREE_URI = "nox_music_backup_tree_uri";
        private static final String BACKUP_SUBFOLDER_NAME = "Nox Sound";
        private static final int MODE_MUSIC_TREE = 1;
        private static final int MODE_CREATE_FILE = 2;
        private static final int MODE_OPEN_FILE = 3;

        private final ExecutorService executor = Executors.newSingleThreadExecutor();
        private final Handler handler = new Handler(Looper.getMainLooper());
        private ActivityResultLauncher<Intent> safLauncher;
        private int pendingMode = 0;
        private BackupCandidate detectedBackup = null;
        private boolean promptedThisSession = false;
        private boolean isBusy = false;
        private final ArrayList<HashMap<String, Object>> pendingExportTracks = new ArrayList<>();

        private class BackupCandidate {
            final Uri uri;
            final String displayName;
            final long lastModified;
            final Set<String> trackIds;

            BackupCandidate(Uri uri, String displayName, long lastModified, Set<String> trackIds) {
                this.uri = uri;
                this.displayName = displayName;
                this.lastModified = lastModified;
                this.trackIds = trackIds;
            }
        }

        private File getPublicBackupDir() {
            return new File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_MUSIC), BACKUP_SUBFOLDER_NAME);
        }

        void shutdown() {
            handler.removeCallbacksAndMessages(null);
            executor.shutdownNow();
        }

        void registerLauncher() {
            try {
                safLauncher = activity.registerForActivityResult(
                        new ActivityResultContracts.StartActivityForResult(),
                        result -> {
                            if (isActivityInvalid() || result == null || result.getResultCode() != Activity.RESULT_OK
                                    || result.getData() == null) return;
                            Uri uri = result.getData().getData();
                            if (uri == null) return;

                            if (pendingMode == MODE_MUSIC_TREE) {
                                try {
                                    int flags = Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_GRANT_WRITE_URI_PERMISSION;
                                    activity.getContentResolver().takePersistableUriPermission(uri, flags);
                                    NoxVault.prefs(activity.getApplicationContext()).encode(KEY_MUSIC_TREE_URI, uri.toString());
                                } catch (Exception ignored) {}
                                exportIntoSafTree(uri);
                            } else if (pendingMode == MODE_CREATE_FILE) {
                                exportToDocumentUri(uri, "Selected Folder");
                            } else if (pendingMode == MODE_OPEN_FILE) {
                                String name = queryDisplayName(uri);
                                importFromUri(uri, name.isEmpty() ? "Backup Vault" : name);
                            }
                        }
                );
            } catch (Exception ignored) {}
        }

        boolean hasUnrestoredTracksInBackup() {
            if (detectedBackup == null || detectedBackup.trackIds.isEmpty()) return false;
            HashSet<String> currentIds = new HashSet<>();
            for (HashMap<String, Object> track : rawOfflineSongs) {
                String id = strVal(track, "offline_id").trim();
                if (!id.isEmpty()) currentIds.add(id);
            }
            return !currentIds.containsAll(detectedBackup.trackIds);
        }

        void syncBadgeVisibility() {
            if (badgeAutoBackup != null) {
                badgeAutoBackup.setVisibility(hasUnrestoredTracksInBackup() ? View.VISIBLE : View.GONE);
            }
        }

        void onExportClicked() {
            if (isBusy) return;
            if (rawOfflineSongs.isEmpty()) {
                toast("No offline tracks to export", Toast.LENGTH_SHORT);
                return;
            }
            int count = rawOfflineSongs.size();
            String label = count + (count == 1 ? " offline track" : " offline tracks");
            showDualChoiceDialog(
                    "Export Encrypted Vault",
                    "Bundle all " + label + " into an encrypted .noxbak backup, or select specific tracks manually.",
                    "Export All", () -> {
                        pendingExportTracks.clear();
                        proceedToExportDestination(rawOfflineSongs.size());
                    },
                    "Select Tracks", DownloadsHelper.this::enterExportSelectionMode,
                    false
            );
        }

        void exportSelectedIds(Set<String> targetIds) {
            if (isBusy || targetIds == null || targetIds.isEmpty()) return;
            pendingExportTracks.clear();
            for (HashMap<String, Object> t : rawOfflineSongs) {
                if (targetIds.contains(strVal(t, "offline_id"))) {
                    pendingExportTracks.add(new HashMap<>(t));
                }
            }
            if (!pendingExportTracks.isEmpty()) proceedToExportDestination(pendingExportTracks.size());
        }

        private void proceedToExportDestination(int count) {
            String label = count + (count == 1 ? " offline track" : " offline tracks");
            Uri savedTree = getPersistedMusicTreeUri();

            if (savedTree != null) {
                showDualChoiceDialog(
                        "Export Encrypted Vault",
                        "Bundle " + label + " into an exclusive .noxbak backup inside Music/" + BACKUP_SUBFOLDER_NAME + ".",
                        "Export Now", () -> exportIntoSafTree(savedTree),
                        "Other Folder", this::launchCreateDocumentPicker,
                        false
                );
            } else if (canWritePublicMusicDirectly()) {
                showDualChoiceDialog(
                        "Export Encrypted Vault",
                        "Bundle " + label + " into an exclusive .noxbak backup inside Music/" + BACKUP_SUBFOLDER_NAME + ".",
                        "Export Now", this::exportDirectlyToPublicMusic,
                        "Other Folder", this::launchCreateDocumentPicker,
                        false
                );
            } else {
                showDualChoiceDialog(
                        "Select Music Folder",
                        "Grant access to your Music folder once so Nox Sound can save and auto-detect your encrypted .noxbak backups inside Music/" + BACKUP_SUBFOLDER_NAME + ".",
                        "Select Music Folder", this::launchMusicTreePicker,
                        "Save Anywhere", this::launchCreateDocumentPicker,
                        false
                );
            }
        }

        void onImportClicked() {
            if (isBusy) return;
            if (detectedBackup != null && hasUnrestoredTracksInBackup()) {
                final BackupCandidate candidate = detectedBackup;
                showDualChoiceDialog(
                        "Backup Found in Music",
                        "Found \"" + candidate.displayName + "\" in Music/" + BACKUP_SUBFOLDER_NAME
                                + ". Restore missing tracks automatically or browse folders for another file?",
                        "Restore Backup", () -> importFromUri(candidate.uri, candidate.displayName),
                        "Browse Folders", this::launchOpenDocumentPicker,
                        false
                );
            } else {
                launchOpenDocumentPicker();
            }
        }

        void scanMusicFolder(final boolean allowAutoPromptWhenEmpty) {
            if (executor.isShutdown()) return;
            executor.execute(() -> {
                BackupCandidate found = null;

                Uri treeUri = getPersistedMusicTreeUri();
                if (treeUri != null) {
                    try {
                        ContentResolver cr = activity.getContentResolver();
                        String rootId = DocumentsContract.getTreeDocumentId(treeUri);
                        String subId = findChildDocumentId(cr, treeUri, rootId, BACKUP_SUBFOLDER_NAME);
                        if (subId != null) found = findNewestSafBackup(cr, treeUri, subId);
                    } catch (Exception ignored) {}
                }

                if (found == null) {
                    try {
                        File targetDir = getPublicBackupDir();
                        File[] files = targetDir.isDirectory() ? targetDir.listFiles() : null;
                        File newest = null;
                        if (files != null) {
                            for (File f : files) {
                                if (f.isFile() && f.length() > 32L
                                        && f.getName().toLowerCase(Locale.US).endsWith(OfflineDownloadManager.VAULT_FILE_EXTENSION)) {
                                    if (newest == null || f.lastModified() > newest.lastModified()) newest = f;
                                }
                            }
                        }
                        if (newest != null) {
                            Uri uri = Uri.fromFile(newest);
                            found = new BackupCandidate(uri, newest.getName(), newest.lastModified(), readVaultTrackIds(uri));
                        }
                    } catch (Exception ignored) {}
                }

                final BackupCandidate finalFound = found;
                handler.post(() -> {
                    if (isActivityInvalid()) return;
                    detectedBackup = finalFound;
                    syncBadgeVisibility();

                    if (finalFound != null
                            && hasUnrestoredTracksInBackup()
                            && allowAutoPromptWhenEmpty
                            && !promptedThisSession
                            && rawOfflineSongs.isEmpty()
                            && !isBusy) {
                        promptedThisSession = true;
                        showDualChoiceDialog(
                                "Offline Backup Detected",
                                "Found \"" + finalFound.displayName + "\" in Music/" + BACKUP_SUBFOLDER_NAME
                                        + ". Would you like to restore your offline tracks now?",
                                "Restore Now", () -> importFromUri(finalFound.uri, finalFound.displayName),
                                "Later", null,
                                false
                        );
                    }
                });
            });
        }

        private Set<String> readVaultTrackIds(Uri fileUri) {
            HashSet<String> ids = new HashSet<>();
            byte[] expectedMagic = "NOX_VAULT_V1".getBytes(StandardCharsets.UTF_8);
            byte[] expectedCheck = "NOX_HEADER_OK".getBytes(StandardCharsets.UTF_8);
            byte[] seedBytes = "NoxSound#HancePDv@OfflineVault2026".getBytes(StandardCharsets.UTF_8);

            try (InputStream rawIn = activity.getContentResolver().openInputStream(fileUri)) {
                if (rawIn == null) return ids;

                byte[] magic = new byte[expectedMagic.length];
                if (!readExact(rawIn, magic) || !Arrays.equals(magic, expectedMagic)) return ids;

                byte[] iv = new byte[16];
                if (!readExact(rawIn, iv)) return ids;

                byte[] keyBytes = MessageDigest.getInstance("SHA-256").digest(seedBytes);
                Cipher cipher = Cipher.getInstance("AES/CTR/NoPadding");
                cipher.init(Cipher.DECRYPT_MODE, new SecretKeySpec(keyBytes, "AES"), new IvParameterSpec(iv));

                try (DataInputStream dis = new DataInputStream(new CipherInputStream(rawIn, cipher))) {
                    byte[] check = new byte[expectedCheck.length];
                    dis.readFully(check);
                    if (!Arrays.equals(check, expectedCheck)) return ids;

                    int metaLen = dis.readInt();
                    if (metaLen <= 0 || metaLen > 10 * 1024 * 1024) return ids;

                    byte[] metaBytes = new byte[metaLen];
                    dis.readFully(metaBytes);

                    JSONArray arr = new JSONArray(new String(metaBytes, StandardCharsets.UTF_8));
                    for (int i = 0; i < arr.length(); i++) {
                        JSONObject obj = arr.optJSONObject(i);
                        if (obj != null) {
                            String vId = obj.optString("videoId", "").trim();
                            if (!vId.isEmpty()) ids.add(vId);
                        }
                    }
                }
            } catch (Exception ignored) {}
            return ids;
        }

        private boolean readExact(InputStream in, byte[] dst) throws Exception {
            int offset = 0;
            while (offset < dst.length) {
                int r = in.read(dst, offset, dst.length - offset);
                if (r <= 0) return false;
                offset += r;
            }
            return true;
        }

        private String buildVaultFileName() {
            return "NoxSound_Vault_" + new SimpleDateFormat("yyyyMMdd_HHmm", Locale.US).format(new Date())
                    + OfflineDownloadManager.VAULT_FILE_EXTENSION;
        }

        private Uri getPersistedMusicTreeUri() {
            try {
                String raw = NoxVault.prefs(activity.getApplicationContext()).decodeString(KEY_MUSIC_TREE_URI, "");
                if (raw == null || raw.isEmpty()) return null;
                Uri treeUri = Uri.parse(raw);
                for (UriPermission p : activity.getContentResolver().getPersistedUriPermissions()) {
                    if (p.getUri().equals(treeUri) && p.isReadPermission() && p.isWritePermission()) return treeUri;
                }
            } catch (Exception ignored) {}
            return null;
        }

        private boolean canWritePublicMusicDirectly() {
            try {
                File targetDir = getPublicBackupDir();
                if (!targetDir.exists() && !targetDir.mkdirs()) return false;
                File probe = new File(targetDir, ".nox_probe_" + System.nanoTime());
                if (probe.createNewFile()) {
                    probe.delete();
                    return true;
                }
            } catch (Exception ignored) {}
            return false;
        }

        private void putInitialMusicUri(Intent intent) {
            intent.putExtra(DocumentsContract.EXTRA_INITIAL_URI,
                    DocumentsContract.buildDocumentUri("com.android.externalstorage.documents", "primary:Music"));
        }

        private void launchMusicTreePicker() {
            if (safLauncher == null) return;
            try {
                pendingMode = MODE_MUSIC_TREE;
                Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT_TREE);
                intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION
                        | Intent.FLAG_GRANT_WRITE_URI_PERMISSION
                        | Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION);
                putInitialMusicUri(intent);
                safLauncher.launch(intent);
            } catch (Exception e) {
                launchCreateDocumentPicker();
            }
        }

        private void launchCreateDocumentPicker() {
            if (safLauncher == null) return;
            try {
                pendingMode = MODE_CREATE_FILE;
                Intent intent = new Intent(Intent.ACTION_CREATE_DOCUMENT);
                intent.addCategory(Intent.CATEGORY_OPENABLE);
                intent.setType("application/octet-stream");
                intent.putExtra(Intent.EXTRA_TITLE, buildVaultFileName());
                safLauncher.launch(intent);
            } catch (Exception e) {
                toast("Unable to open folder picker", Toast.LENGTH_SHORT);
            }
        }

        private void launchOpenDocumentPicker() {
            if (safLauncher == null) return;
            try {
                pendingMode = MODE_OPEN_FILE;
                Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT);
                intent.addCategory(Intent.CATEGORY_OPENABLE);
                intent.setType("*/*");
                putInitialMusicUri(intent);
                safLauncher.launch(intent);
            } catch (Exception e) {
                toast("Unable to open file picker", Toast.LENGTH_SHORT);
            }
        }

        private void exportDirectlyToPublicMusic() {
            try {
                File targetDir = getPublicBackupDir();
                if (!targetDir.exists()) targetDir.mkdirs();
                File outFile = new File(targetDir, buildVaultFileName());
                runExportStream(new FileOutputStream(outFile), "Music/" + BACKUP_SUBFOLDER_NAME + "/" + outFile.getName());
            } catch (Exception e) {
                launchMusicTreePicker();
            }
        }

        private void exportIntoSafTree(Uri treeUri) {
            if (executor.isShutdown()) return;
            executor.execute(() -> {
                try {
                    ContentResolver cr = activity.getContentResolver();
                    String rootId = DocumentsContract.getTreeDocumentId(treeUri);
                    Uri rootUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, rootId);
                    String subId = findChildDocumentId(cr, treeUri, rootId, BACKUP_SUBFOLDER_NAME);
                    Uri folderUri = subId != null
                            ? DocumentsContract.buildDocumentUriUsingTree(treeUri, subId)
                            : DocumentsContract.createDocument(cr, rootUri, DocumentsContract.Document.MIME_TYPE_DIR, BACKUP_SUBFOLDER_NAME);
                    if (folderUri == null) throw new Exception();

                    String fileName = buildVaultFileName();
                    Uri fileUri = DocumentsContract.createDocument(cr, folderUri, "application/octet-stream", fileName);
                    OutputStream os = fileUri != null ? cr.openOutputStream(fileUri, "w") : null;
                    if (os == null) throw new Exception();

                    handler.post(() -> {
                        if (isActivityInvalid()) {
                            closeQuietly(os);
                            return;
                        }
                        runExportStream(os, "Music/" + BACKUP_SUBFOLDER_NAME + "/" + fileName);
                    });
                } catch (Exception e) {
                    handler.post(() -> {
                        if (!isActivityInvalid()) launchCreateDocumentPicker();
                    });
                }
            });
        }

        private void exportToDocumentUri(Uri fileUri, String label) {
            try {
                OutputStream os = activity.getContentResolver().openOutputStream(fileUri, "w");
                if (os == null) {
                    toast("Unable to open output stream", Toast.LENGTH_SHORT);
                    return;
                }
                runExportStream(os, label);
            } catch (Exception e) {
                toast("Export failed: " + e.getMessage(), Toast.LENGTH_SHORT);
            }
        }

        private void runExportStream(OutputStream os, String destinationLabel) {
            if (isBusy || isActivityInvalid()) {
                closeQuietly(os);
                return;
            }
            isBusy = true;
            final ArrayList<HashMap<String, Object>> tracksToExport = pendingExportTracks.isEmpty()
                    ? new ArrayList<>(rawOfflineSongs)
                    : new ArrayList<>(pendingExportTracks);
            pendingExportTracks.clear();

            VaultProgressDialogHolder progressDlg = showVaultProgressDialog("Exporting Encrypted Vault", "Preparing offline tracks...");
            OfflineDownloadManager.VaultProgressCallback callback = new OfflineDownloadManager.VaultProgressCallback() {
                @Override
                public void onProgress(int current, int total, String trackTitle) {
                    progressDlg.update(current, total, trackTitle);
                }

                @Override
                public void onComplete(int processedCount, int skippedCount) {
                    isBusy = false;
                    progressDlg.dismiss();
                    if (isActivityInvalid()) return;
                    if (isSelectionMode) exitSelectionMode();
                    toast("Exported " + processedCount + " tracks to " + destinationLabel, Toast.LENGTH_LONG);
                    scanMusicFolder(false);
                }

                @Override
                public void onError(String message) {
                    isBusy = false;
                    progressDlg.dismiss();
                    if (!isActivityInvalid()) toast(message, Toast.LENGTH_LONG);
                }
            };

            if (tracksToExport.size() < rawOfflineSongs.size()) {
                OfflineDownloadManager.exportSelectedVault(activity, tracksToExport, os, callback);
            } else {
                OfflineDownloadManager.exportOfflineVault(activity, os, callback);
            }
        }

        private void importFromUri(Uri fileUri, String label) {
            if (isBusy || isActivityInvalid()) return;
            try {
                InputStream is = activity.getContentResolver().openInputStream(fileUri);
                if (is == null) {
                    toast("Cannot open backup file", Toast.LENGTH_SHORT);
                    return;
                }
                isBusy = true;
                VaultProgressDialogHolder progressDlg = showVaultProgressDialog("Restoring Encrypted Vault", "Reading " + label + "...");

                OfflineDownloadManager.importOfflineVault(activity, is, new OfflineDownloadManager.VaultProgressCallback() {
                    @Override
                    public void onProgress(int current, int total, String trackTitle) {
                        progressDlg.update(current, total, trackTitle);
                    }

                    @Override
                    public void onComplete(int processedCount, int skippedCount) {
                        isBusy = false;
                        progressDlg.dismiss();
                        if (isActivityInvalid()) return;
                        reloadAllData(false);
                        String msg = (processedCount > 0 && skippedCount > 0)
                                ? "Restored " + processedCount + " tracks (" + skippedCount + " already existed)"
                                : (processedCount > 0)
                                ? "Restored " + processedCount + " offline tracks!"
                                : "All " + skippedCount + " tracks are already in your library";
                        toast(msg, Toast.LENGTH_LONG);
                    }

                    @Override
                    public void onError(String message) {
                        isBusy = false;
                        progressDlg.dismiss();
                        if (!isActivityInvalid()) toast(message, Toast.LENGTH_SHORT);
                    }
                });
            } catch (Exception e) {
                isBusy = false;
                toast("Unable to read backup file", Toast.LENGTH_SHORT);
            }
        }

        private String findChildDocumentId(ContentResolver cr, Uri treeUri, String parentDocId, String targetName) {
            Uri childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, parentDocId);
            String[] proj = {
                    DocumentsContract.Document.COLUMN_DOCUMENT_ID,
                    DocumentsContract.Document.COLUMN_DISPLAY_NAME,
                    DocumentsContract.Document.COLUMN_MIME_TYPE
            };
            try (Cursor c = cr.query(childrenUri, proj, null, null, null)) {
                if (c != null) {
                    while (c.moveToNext()) {
                        if (targetName.equalsIgnoreCase(c.getString(1))
                                && DocumentsContract.Document.MIME_TYPE_DIR.equals(c.getString(2))) {
                            return c.getString(0);
                        }
                    }
                }
            } catch (Exception ignored) {}
            return null;
        }

        private BackupCandidate findNewestSafBackup(ContentResolver cr, Uri treeUri, String folderDocId) {
            Uri childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, folderDocId);
            String[] proj = {
                    DocumentsContract.Document.COLUMN_DOCUMENT_ID,
                    DocumentsContract.Document.COLUMN_DISPLAY_NAME,
                    DocumentsContract.Document.COLUMN_MIME_TYPE,
                    DocumentsContract.Document.COLUMN_LAST_MODIFIED,
                    DocumentsContract.Document.COLUMN_SIZE
            };
            Uri bestUri = null;
            String bestName = null;
            long bestMod = -1L;
            try (Cursor c = cr.query(childrenUri, proj, null, null, null)) {
                if (c != null) {
                    while (c.moveToNext()) {
                        String name = c.getString(1);
                        long lastMod = c.getLong(3);
                        if (!DocumentsContract.Document.MIME_TYPE_DIR.equals(c.getString(2))
                                && name != null
                                && name.toLowerCase(Locale.US).endsWith(OfflineDownloadManager.VAULT_FILE_EXTENSION)
                                && c.getLong(4) > 32L
                                && lastMod > bestMod) {
                            bestMod = lastMod;
                            bestName = name;
                            bestUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, c.getString(0));
                        }
                    }
                }
            } catch (Exception ignored) {}
            return bestUri != null ? new BackupCandidate(bestUri, bestName, bestMod, readVaultTrackIds(bestUri)) : null;
        }

        private String queryDisplayName(Uri uri) {
            try (Cursor c = activity.getContentResolver().query(
                    uri, new String[]{DocumentsContract.Document.COLUMN_DISPLAY_NAME}, null, null, null)) {
                if (c != null && c.moveToFirst() && c.getString(0) != null) return c.getString(0);
            } catch (Exception ignored) {}
            String seg = uri.getLastPathSegment();
            return seg != null ? seg : "";
        }
    }

    // ======================== Track List Adapter ========================
    private class DownloadsAdapter extends RecyclerView.Adapter<DownloadsAdapter.TrackHolder> {

        private final int rowSelectedFill;
        private final ColorStateList checkBoxTint;

        DownloadsAdapter() {
            setHasStableIds(true);
            rowSelectedFill = ColorUtils.setAlphaComponent(primaryColor, isLightTheme ? 26 : 36);
            checkBoxTint = new ColorStateList(
                    new int[][]{new int[]{android.R.attr.state_checked}, new int[]{-android.R.attr.state_checked}},
                    new int[]{primaryColor, textSecondary}
            );
        }

        @Override
        public long getItemId(int position) {
            if (position < 0 || position >= offlineSongs.size()) return RecyclerView.NO_ID;
            String id = strVal(offlineSongs.get(position), "offline_id");
            if (id.isEmpty()) return position;
            long hash = 0xcbf29ce484222325L;
            for (int i = 0; i < id.length(); i++) {
                hash ^= id.charAt(i);
                hash *= 0x100000001b3L;
            }
            return hash;
        }

        private Drawable createFlushRowBackground(boolean selected) {
            GradientDrawable mask = new GradientDrawable();
            mask.setShape(GradientDrawable.RECTANGLE);
            mask.setColor(Color.WHITE);
            return new RippleDrawable(ColorStateList.valueOf(rippleColor),
                    selected ? new ColorDrawable(rowSelectedFill) : null, mask);
        }

        @NonNull
        @Override
        public TrackHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            Context ctx = parent.getContext();
            LinearLayout row = new LinearLayout(ctx);
            row.setLayoutParams(new RecyclerView.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setPadding(dpPx(16f), dpPx(9f), dpPx(16f), dpPx(9f));

            MaterialCardView artCard = new MaterialCardView(ctx);
            artCard.setLayoutParams(new LinearLayout.LayoutParams(dpPx(50f), dpPx(50f)));
            artCard.setRadius(dp(12f));
            artCard.setCardElevation(0f);
            artCard.setCardBackgroundColor(neutralBadgeBg);
            artCard.setStrokeWidth(Math.max(1, dpPx(0.8f)));
            artCard.setStrokeColor(surfaceHairline);

            ImageView ivArt = new ImageView(ctx);
            ivArt.setLayoutParams(new ViewGroup.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
            ivArt.setScaleType(ImageView.ScaleType.CENTER_CROP);
            artCard.addView(ivArt);
            row.addView(artCard);

            LinearLayout textCol = new LinearLayout(ctx);
            LinearLayout.LayoutParams colLp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
            colLp.leftMargin = dpPx(12f);
            colLp.rightMargin = dpPx(8f);
            textCol.setLayoutParams(colLp);
            textCol.setOrientation(LinearLayout.VERTICAL);

            TextView tvTitle = makeText("", textPrimary, 14.5f, fontBold);
            tvTitle.setMaxLines(1);
            tvTitle.setEllipsize(TextUtils.TruncateAt.END);
            textCol.addView(tvTitle);

            TextView tvSub = makeText("", textSecondary, 12f, fontRegular);
            tvSub.setMaxLines(1);
            tvSub.setEllipsize(TextUtils.TruncateAt.END);
            LinearLayout.LayoutParams subLp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            subLp.topMargin = dpPx(2f);
            tvSub.setLayoutParams(subLp);
            textCol.addView(tvSub);

            row.addView(textCol);

            ImageView ivBadge = new ImageView(ctx);
            ivBadge.setLayoutParams(new LinearLayout.LayoutParams(dpPx(15f), dpPx(15f)));
            ivBadge.setAlpha(0.85f);
            bindIcon(ivBadge, bmpOfflineBadge, primaryColor);
            row.addView(ivBadge);

            CheckBox cbSelect = new CheckBox(ctx);
            cbSelect.setClickable(false);
            cbSelect.setFocusable(false);
            cbSelect.setButtonTintList(checkBoxTint);
            cbSelect.setVisibility(View.GONE);
            row.addView(cbSelect);

            return new TrackHolder(row, ivArt, tvTitle, tvSub, ivBadge, cbSelect);
        }

        @Override
        public void onBindViewHolder(@NonNull TrackHolder holder, int position, @NonNull List<Object> payloads) {
            if (!payloads.isEmpty() && position >= 0 && position < offlineSongs.size()) {
                bindSelectionState(holder, strVal(offlineSongs.get(position), "offline_id"));
                return;
            }
            onBindViewHolder(holder, position);
        }

        private void bindSelectionState(TrackHolder holder, String offlineId) {
            boolean isSelected = isSelectionMode && selectedIds.contains(offlineId);
            holder.cbSelect.setVisibility(isSelectionMode ? View.VISIBLE : View.GONE);
            holder.ivBadge.setVisibility(isSelectionMode ? View.GONE : View.VISIBLE);
            holder.cbSelect.setChecked(isSelected);
            holder.tvTitle.setTextColor(isSelected ? primaryColor : textPrimary);
            holder.itemView.setBackground(createFlushRowBackground(isSelected));
        }

        @Override
        public void onBindViewHolder(@NonNull TrackHolder holder, int position) {
            final HashMap<String, Object> item = offlineSongs.get(position);
            View root = holder.itemView;
            root.animate().cancel();

            int currentPos = holder.getBindingAdapterPosition();
            if (!hasCompletedInitialListLoad && currentPos > lastAnimatedPos && currentPos < 18) {
                lastAnimatedPos = currentPos;
                root.setAlpha(0f);
                root.setTranslationY(dp(14f));
                root.animate().alpha(1f).translationY(0f).setDuration(220L)
                        .setStartDelay(Math.min(currentPos * 20L, 160L))
                        .setInterpolator(new DecelerateInterpolator()).start();
            } else {
                root.setAlpha(1f);
                root.setTranslationY(0f);
            }

            final String offlineId = strVal(item, "offline_id");
            String title = strVal(item, "title");
            String artist = strVal(item, "artist").trim();
            holder.tvTitle.setText(title.isEmpty() ? "Unknown Track" : title);
            holder.tvSub.setText(artist.isEmpty() ? "Unknown Artist" : artist);

            String artPath = strVal(item, "artwork");
            String remoteArt = strVal(item, "remote_artwork");
            String nextArtKey = !artPath.isEmpty() ? ("local:" + artPath)
                    : (!remoteArt.isEmpty() ? ("remote:" + remoteArt) : "default");

            if (!nextArtKey.equals(holder.ivArt.getTag(TAG_ART_KEY))) {
                holder.ivArt.setTag(TAG_ART_KEY, nextArtKey);
                if (!artPath.isEmpty() && new File(artPath).exists()) {
                    Glide.with(holder.ivArt.getContext()).load(new File(artPath))
                            .dontAnimate().placeholder(R.drawable.default_music_image).into(holder.ivArt);
                } else if (!remoteArt.isEmpty()) {
                    Glide.with(holder.ivArt.getContext()).load(remoteArt)
                            .dontAnimate().onlyRetrieveFromCache(true)
                            .placeholder(R.drawable.default_music_image).into(holder.ivArt);
                } else {
                    holder.ivArt.setImageResource(R.drawable.default_music_image);
                }
            }

            bindSelectionState(holder, offlineId);

            root.setOnLongClickListener(v -> {
                if (offlineId.isEmpty()) return true;
                if (!isSelectionMode) {
                    isSelectionMode = true;
                    isExportSelectionMode = false;
                    selectedIds.clear();
                    selectedIds.add(offlineId);
                } else if (!selectedIds.remove(offlineId)) {
                    selectedIds.add(offlineId);
                }
                notifyItemRangeChanged(0, offlineSongs.size(), PAYLOAD_SELECTION);
                syncHeaderAndStatsUI();
                return true;
            });

            root.setOnClickListener(v -> {
                int pos = holder.getBindingAdapterPosition();
                if (pos < 0 || pos >= offlineSongs.size()) return;
                if (isSelectionMode) {
                    if (!selectedIds.remove(offlineId) && !offlineId.isEmpty()) selectedIds.add(offlineId);
                    notifyItemChanged(pos, PAYLOAD_SELECTION);
                    syncHeaderAndStatsUI();
                    return;
                }
                startPlayback(pos, false);
            });
        }

        @Override
        public int getItemCount() {
            return offlineSongs.size();
        }

        class TrackHolder extends RecyclerView.ViewHolder {
            final ImageView ivArt, ivBadge;
            final TextView tvTitle, tvSub;
            final CheckBox cbSelect;

            TrackHolder(View itemView, ImageView ivArt, TextView tvTitle, TextView tvSub, ImageView ivBadge, CheckBox cbSelect) {
                super(itemView);
                this.ivArt = ivArt;
                this.tvTitle = tvTitle;
                this.tvSub = tvSub;
                this.ivBadge = ivBadge;
                this.cbSelect = cbSelect;
            }
        }
    }

    // ======================== Dialogs ========================
    private AlertDialog createGlassCardDialog(LinearLayout contentBox, double widthRatio, boolean cancelable) {
        FrameLayout card = new FrameLayout(activity);
        card.setBackground(makeCornerBg(floatFill, OUTER_R, OUTER_R, OUTER_R, OUTER_R, true));
        card.addView(contentBox);
        card.setAlpha(0f);
        card.setScaleX(0.93f);
        card.setScaleY(0.93f);

        AlertDialog dlg = new MaterialAlertDialogBuilder(activity).setView(card).create();
        dlg.setCancelable(cancelable);
        dlg.setCanceledOnTouchOutside(cancelable);
        if (dlg.getWindow() != null) {
            dlg.getWindow().setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
            dlg.getWindow().setDimAmount(0.48f);
        }
        dlg.show();
        if (dlg.getWindow() != null) {
            int widthPx = (int) (activity.getResources().getDisplayMetrics().widthPixels * widthRatio);
            dlg.getWindow().setLayout(widthPx, ViewGroup.LayoutParams.WRAP_CONTENT);
        }
        card.animate().alpha(1f).scaleX(1f).scaleY(1f).setDuration(200L)
                .setInterpolator(new FastOutSlowInInterpolator()).start();
        return dlg;
    }

    private static class VaultProgressDialogHolder {
        final AlertDialog dialog;
        final TextView tvTrack, tvCounter;
        final ProgressBar progressBar;

        VaultProgressDialogHolder(AlertDialog dialog, TextView tvTrack, TextView tvCounter, ProgressBar progressBar) {
            this.dialog = dialog;
            this.tvTrack = tvTrack;
            this.tvCounter = tvCounter;
            this.progressBar = progressBar;
        }

        void update(int current, int total, String title) {
            if (dialog == null || !dialog.isShowing()) return;
            progressBar.setIndeterminate(false);
            progressBar.setMax(Math.max(1, total));
            progressBar.setProgress(Math.min(current, total));
            tvCounter.setText(current + " / " + total);
            if (title != null && !title.isEmpty()) tvTrack.setText(title);
        }

        void dismiss() {
            try { if (dialog != null && dialog.isShowing()) dialog.dismiss(); } catch (Exception ignored) {}
        }
    }

    private VaultProgressDialogHolder showVaultProgressDialog(String title, String initialSub) {
        if (isActivityInvalid()) return new VaultProgressDialogHolder(null, null, null, null);
        int p22 = dpPx(22f);
        LinearLayout root = new LinearLayout(activity);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(p22, p22, p22, p22);
        root.addView(makeText(title, textPrimary, 17f, fontBold));

        LinearLayout infoRow = new LinearLayout(activity);
        infoRow.setOrientation(LinearLayout.HORIZONTAL);
        infoRow.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams irLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        irLp.topMargin = dpPx(12f);
        infoRow.setLayoutParams(irLp);

        TextView tvTrack = makeText(initialSub, textSecondary, 13f, fontRegular);
        tvTrack.setMaxLines(1);
        tvTrack.setEllipsize(TextUtils.TruncateAt.END);
        tvTrack.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        infoRow.addView(tvTrack);

        TextView tvCounter = makeText("", primaryColor, 12.5f, fontBold);
        LinearLayout.LayoutParams cLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        cLp.leftMargin = dpPx(10f);
        tvCounter.setLayoutParams(cLp);
        infoRow.addView(tvCounter);
        root.addView(infoRow);

        ProgressBar pb = new ProgressBar(activity, null, android.R.attr.progressBarStyleHorizontal);
        pb.setIndeterminate(true);
        pb.setProgressTintList(ColorStateList.valueOf(primaryColor));
        pb.setIndeterminateTintList(ColorStateList.valueOf(primaryColor));
        LinearLayout.LayoutParams pbLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dpPx(6f));
        pbLp.topMargin = dpPx(14f);
        pb.setLayoutParams(pbLp);
        root.addView(pb);

        return new VaultProgressDialogHolder(createGlassCardDialog(root, 0.86, false), tvTrack, tvCounter, pb);
    }

    private void showConfirmDialog(String title, String message, String confirmText, Runnable onConfirm) {
        showDualChoiceDialog(title, message, confirmText, onConfirm, "Cancel", null, true);
    }

    private void showDualChoiceDialog(String title, String message, String primaryText, Runnable onPrimary,
                                      String secondaryText, Runnable onSecondary, boolean destructive) {
        if (isActivityInvalid()) return;
        int p22 = dpPx(22f);
        LinearLayout root = new LinearLayout(activity);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(p22, p22, p22, p22);

        LinearLayout header = new LinearLayout(activity);
        header.setGravity(Gravity.CENTER_VERTICAL);

        FrameLayout badge = new FrameLayout(activity);
        badge.setLayoutParams(new LinearLayout.LayoutParams(dpPx(42f), dpPx(42f)));
        badge.setBackground(makeCornerBg(destructive ? dangerSoftBg : accentBadgeBg, 99f, 99f, 99f, 99f, false));

        ImageView ivWarn = new ImageView(activity);
        int p10 = dpPx(10f);
        ivWarn.setPadding(p10, p10, p10, p10);
        bindIcon(ivWarn, bmpWarn, destructive ? dangerColor : primaryColor);
        badge.addView(ivWarn);
        header.addView(badge);

        TextView tvTitle = makeText(title, textPrimary, 17.5f, fontBold);
        LinearLayout.LayoutParams tLp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        tLp.leftMargin = dpPx(12f);
        tvTitle.setLayoutParams(tLp);
        header.addView(tvTitle);
        root.addView(header);

        TextView tvMsg = makeText(message, textSecondary, 13.5f, fontRegular);
        tvMsg.setLineSpacing(dp(4f), 1.0f);
        LinearLayout.LayoutParams mLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        mLp.setMargins(0, dpPx(14f), 0, dpPx(20f));
        tvMsg.setLayoutParams(mLp);
        root.addView(tvMsg);

        LinearLayout row = new LinearLayout(activity);
        row.setWeightSum(2f);

        int halfGap = dpPx(2f);
        FrameLayout btnSecondary = makeDialogPill(
                secondaryText, neutralBadgeBg, textPrimary, rippleColor,
                HEADER_OUTER_R, INNER_R, INNER_R, HEADER_OUTER_R, 0, halfGap);

        int pFill = destructive ? dangerSoftBg : primaryColor;
        int pText = destructive ? dangerColor : onPrimaryColor;
        int pRipple = destructive ? ColorUtils.setAlphaComponent(dangerColor, 34) : ColorUtils.setAlphaComponent(onPrimaryColor, 46);
        FrameLayout btnPrimary = makeDialogPill(
                primaryText, pFill, pText, pRipple,
                INNER_R, HEADER_OUTER_R, HEADER_OUTER_R, INNER_R, halfGap, 0);

        row.addView(btnSecondary);
        row.addView(btnPrimary);
        root.addView(row);

        final AlertDialog dlg = createGlassCardDialog(root, 0.86, true);
        setClick(btnSecondary, () -> {
            dlg.dismiss();
            if (onSecondary != null) onSecondary.run();
        });
        setClick(btnPrimary, () -> {
            dlg.dismiss();
            if (onPrimary != null) onPrimary.run();
        });
    }

    private FrameLayout makeDialogPill(String label, int fillColor, int txtColor, int customRipple,
                                       float tlDp, float trDp, float brDp, float blDp,
                                       int marginLeft, int marginRight) {
        FrameLayout btn = new FrameLayout(activity);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, dpPx(42f), 1f);
        lp.leftMargin = marginLeft;
        lp.rightMargin = marginRight;
        btn.setLayoutParams(lp);
        btn.setClickable(true);
        btn.setFocusable(true);
        applyRipple(btn, fillColor, tlDp, trDp, brDp, blDp, false, customRipple);
        attachSpringTouch(btn, 0.94f);

        TextView tv = makeText(label, txtColor, 13f, fontBold);
        tv.setGravity(Gravity.CENTER);
        tv.setMaxLines(1);
        btn.addView(tv);
        return btn;
    }

    // ======================== Graphics, Touch & Custom Views ========================
    private void attachSpringTouchAll(float pressedScale, View... targets) {
        for (View target : targets) attachSpringTouch(target, pressedScale);
    }

    private void attachSpringTouch(View target, float pressedScale) {
        if (target == null) return;
        target.setOnTouchListener((v, event) -> {
            if (!v.isEnabled()) return false;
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

    private void bindIcon(ImageView iv, Bitmap bmp, int tint) {
        if (iv != null && bmp != null && !bmp.isRecycled()) {
            iv.setImageBitmap(bmp);
            iv.setImageTintList(ColorStateList.valueOf(tint));
        }
    }

    private class IconMaker {
        private final int iconPx;

        IconMaker(int iconPx) {
            this.iconPx = iconPx;
        }

        Bitmap make(float strokeDp, IconDrawer drawer) {
            Bitmap bmp = Bitmap.createBitmap(iconPx, iconPx, Bitmap.Config.ARGB_8888);
            Canvas c = new Canvas(bmp);
            Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
            p.setColor(Color.WHITE);
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(strokeDp * density);
            p.setStrokeCap(Paint.Cap.ROUND);
            p.setStrokeJoin(Paint.Join.ROUND);
            drawer.draw(c, p);
            return bmp;
        }
    }

    private static class FadeEdgeDrawable extends Drawable {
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
            float w = getBounds().width(), h = getBounds().height();
            if (w <= 0f || h <= 0f) return;
            if (lastH != h) {
                lastH = h;
                paint.setShader(new LinearGradient(0f, topToBottom ? 0f : h, 0f, topToBottom ? h : 0f,
                        colors, positions, Shader.TileMode.CLAMP));
            }
            canvas.drawRect(0f, 0f, w, h, paint);
        }

        @Override public void setAlpha(int alpha) { paint.setAlpha(alpha); invalidateSelf(); }
        @Override public void setColorFilter(ColorFilter colorFilter) { paint.setColorFilter(colorFilter); invalidateSelf(); }
        @Override public int getOpacity() { return PixelFormat.TRANSLUCENT; }
    }

    private class CircularCacheRingView extends View {
        private final Paint trackPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint arcPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint pctPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final RectF arcRect = new RectF();
        private float progressRatio = 0f;
        private int targetPct = 0;
        private ValueAnimator ringAnim;

        CircularCacheRingView(Context context) {
            super(context);
            float strokePx = dp(5.5f);
            trackPaint.setStyle(Paint.Style.STROKE);
            trackPaint.setStrokeWidth(strokePx);
            trackPaint.setColor(ColorUtils.setAlphaComponent(textPrimary, isLightTheme ? 24 : 32));

            arcPaint.setStyle(Paint.Style.STROKE);
            arcPaint.setStrokeWidth(strokePx);
            arcPaint.setStrokeCap(Paint.Cap.ROUND);

            pctPaint.setColor(textPrimary);
            pctPaint.setTextSize(dp(14f));
            pctPaint.setTypeface(fontBold);
            pctPaint.setTextAlign(Paint.Align.CENTER);
        }

        void animateTo(float ratio, int pct, long duration, long delay) {
            float clamped = Math.max(0f, Math.min(1f, ratio));
            targetPct = pct;
            if (Math.abs(progressRatio - clamped) < 0.001f) {
                progressRatio = clamped;
                invalidate();
                return;
            }
            cancelAnimation();
            ringAnim = ValueAnimator.ofFloat(progressRatio, clamped);
            ringAnim.setDuration(duration);
            ringAnim.setStartDelay(delay);
            ringAnim.setInterpolator(new FastOutSlowInInterpolator());
            ringAnim.addUpdateListener(a -> {
                progressRatio = (Float) a.getAnimatedValue();
                invalidate();
            });
            ringAnim.start();
        }

        void cancelAnimation() {
            if (ringAnim != null) {
                ringAnim.cancel();
                ringAnim = null;
            }
        }

        @Override
        protected void onSizeChanged(int w, int h, int oldw, int oldh) {
            super.onSizeChanged(w, h, oldw, oldh);
            float pad = dp(4.5f);
            arcRect.set(pad, pad, w - pad, h - pad);
            if (w > 0 && h > 0) {
                int endAccent = ColorUtils.blendARGB(primaryColor, Color.parseColor("#3B82F6"), 0.45f);
                arcPaint.setShader(new SweepGradient(w / 2f, h / 2f,
                        new int[]{primaryColor, endAccent, primaryColor}, new float[]{0f, 0.5f, 1f}));
            }
        }

        @Override
        protected void onDraw(@NonNull Canvas canvas) {
            int w = getWidth(), h = getHeight();
            if (w <= 0 || h <= 0) return;
            canvas.drawArc(arcRect, 0f, 360f, false, trackPaint);
            if (progressRatio > 0.005f) {
                canvas.drawArc(arcRect, -90f, 360f * progressRatio, false, arcPaint);
            }
            String label = (progressRatio <= 0.005f ? 0 : targetPct) + "%";
            Paint.FontMetrics fm = pctPaint.getFontMetrics();
            canvas.drawText(label, w / 2f, (h / 2f) - ((fm.ascent + fm.descent) / 2f), pctPaint);
        }

        @Override
        protected void onDetachedFromWindow() {
            cancelAnimation();
            super.onDetachedFromWindow();
        }
    }
}
