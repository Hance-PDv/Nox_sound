package nox.sound.pdv;

import android.animation.ValueAnimator;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.res.ColorStateList;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.ColorFilter;
import android.graphics.CornerPathEffect;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PixelFormat;
import android.graphics.PorterDuff;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.net.ConnectivityManager;
import android.net.Network;
import android.net.NetworkCapabilities;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.text.Editable;
import android.text.TextUtils;
import android.text.TextWatcher;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowManager;
import android.view.animation.DecelerateInterpolator;
import android.view.animation.OvershootInterpolator;
import android.view.inputmethod.EditorInfo;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.PopupWindow;
import android.widget.RelativeLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.ComponentActivity;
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
import androidx.lifecycle.Lifecycle;
import androidx.lifecycle.LifecycleEventObserver;
import androidx.lifecycle.LifecycleOwner;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import androidx.transition.ChangeBounds;
import androidx.transition.Fade;
import androidx.transition.TransitionManager;
import androidx.transition.TransitionSet;

import com.google.android.material.card.MaterialCardView;

import org.json.JSONArray;

import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;

public class SearchController {

    private static final String PREFS_SEARCH_HISTORY = "nox_search_history_prefs";
    private static final String KEY_SEARCH_HISTORY = "recent_searches_list";
    private static final int MAX_HISTORY_ITEMS = 12;
    private static final int MAX_DISPLAY_ALBUMS = 5;
    private static final int MIN_QUERY_LENGTH = 2;

    private static final int VIEW_TYPE_SONG_ITEM = 0;
    private static final int VIEW_TYPE_ALBUMS_SECTION = 1;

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

    private final ComponentActivity activity;
    private ArrayList<HashMap<String, Object>> listSearch = new ArrayList<>();
    private final ArrayList<HashMap<String, Object>> albumResults = new ArrayList<>();
    private final float density;

    private Typeface fontBold = Typeface.DEFAULT_BOLD;
    private Typeface fontRegular = Typeface.DEFAULT;

    private RelativeLayout rootLayout;
    private NestedScrollView vscroll8;
    private View viewTopFade, viewBottomFade;
    private LinearLayout topBarContainer, layoutHeader, linear13, layoutSearchSkeleton, layoutHistorySection;
    private View noMusicFoundLayout, cardSearchInput;
    private TextView tvEmptyNetTitle, tvEmptyNetDesc, txtRecentlySearched, txtSearchTitle, btnClearHistory, txtEmptyHistory;
    private RecyclerView rvSearchResults, rvSearchHistory, rvSuggestions;
    private EditText etSearchQuery;
    private FrameLayout cardSearchBack;
    private ImageView btnClearQuery, btnSearchBack;

    private int bgColor, cardColor, textPrimaryColor, textSecondaryColor, strokeColor, primaryColor;
    private boolean isLightTheme;
    private int surfaceHairline, accentBadgeBg, neutralBadgeBg, floatFill, popupTileColor, popupRippleColor;
    private int rippleResId, borderlessRippleResId, navBarBottomInset;
    private int lastTopFadeHeaderH = -1;
    private int lastBottomFadeInset = -1;
    private View.OnLayoutChangeListener headerLayoutChangeListener, contentLayoutChangeListener;

    private SharedPreferences searchPrefs;
    private final ArrayList<String> historyList = new ArrayList<>();
    private final ArrayList<String> suggestionsList = new ArrayList<>();
    private boolean animateHistoryItems = true;
    private boolean suppressSuggestions = false;

    private RecyclerView.Adapter<RecyclerView.ViewHolder> historyAdapter, suggestionsAdapter, resultsAdapter;
    private OnlineMusicManager onlineMusicManager;
    private MiniPlayerController miniPlayerController;
    private PopupWindow activeSongPopup;

    private final Handler searchHandler = new Handler(Looper.getMainLooper());
    private final Handler searchPlayHandler = new Handler(Looper.getMainLooper());
    private final AtomicInteger searchPlayGen = new AtomicInteger(0);

    private ValueAnimator skeletonPulseAnimator;
    private ConnectivityManager connectivityManager;
    private ConnectivityManager.NetworkCallback networkCallback;
    private boolean isAttached;

    public SearchController(ComponentActivity activity, ArrayList<HashMap<String, Object>> listSearch) {
        this.activity = activity;
        if (listSearch != null) this.listSearch = listSearch;
        this.density = activity.getResources().getDisplayMetrics().density;
    }

    public void attach() {
        if (isAttached || activity == null) return;
        isAttached = true;
        loadResources();
        bindViews();
        applyInsets();
        setupRecyclerViewsAndHistory();
        setupSearchListeners();
        setupMiniPlayer();
        registerLifecycleAndNetwork();
    }

    public void detach() {
        isAttached = false;
        dismissSongPopup();
        hideSearchSkeleton();
        if (vscroll8 != null) {
            vscroll8.setOnScrollChangeListener((NestedScrollView.OnScrollChangeListener) null);
        }
        if (topBarContainer != null && headerLayoutChangeListener != null) {
            topBarContainer.removeOnLayoutChangeListener(headerLayoutChangeListener);
            headerLayoutChangeListener = null;
        }
        if (linear13 != null && contentLayoutChangeListener != null) {
            linear13.removeOnLayoutChangeListener(contentLayoutChangeListener);
            contentLayoutChangeListener = null;
        }
        if (miniPlayerController != null) {
            miniPlayerController.destroy();
            miniPlayerController = null;
        }
        if (connectivityManager != null && networkCallback != null) {
            try {
                connectivityManager.unregisterNetworkCallback(networkCallback);
            } catch (Exception ignored) {}
            networkCallback = null;
        }
        searchHandler.removeCallbacksAndMessages(null);
        searchPlayHandler.removeCallbacksAndMessages(null);
    }

    public void updateMiniPlayerLogic() {
        if (miniPlayerController != null) {
            miniPlayerController.refresh();
        }
    }

    private void dismissSongPopup() {
        if (activeSongPopup != null && activeSongPopup.isShowing()) {
            try {
                activeSongPopup.dismiss();
            } catch (Exception ignored) {}
        }
        activeSongPopup = null;
    }

    private boolean isActivityInvalid() {
        return activity == null || activity.isFinishing() || activity.isDestroyed();
    }

    private boolean isOnline() {
        if (activity == null) return false;
        try {
            if (connectivityManager == null) {
                connectivityManager = activity.getSystemService(ConnectivityManager.class);
            }
            if (connectivityManager == null) return false;
            Network net = connectivityManager.getActiveNetwork();
            NetworkCapabilities caps = net != null ? connectivityManager.getNetworkCapabilities(net) : null;
            return caps != null && (caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)
                    || caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR)
                    || caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET)
                    || caps.hasTransport(NetworkCapabilities.TRANSPORT_VPN));
        } catch (Exception ignored) {
            return false;
        }
    }

    private String getTrimmedQuery() {
        return (etSearchQuery != null && etSearchQuery.getText() != null)
                ? etSearchQuery.getText().toString().trim() : "";
    }

    private static String mapStr(Map<String, Object> map, String key) {
        if (map == null || map.get(key) == null) return "";
        String v = String.valueOf(map.get(key)).trim();
        return "null".equalsIgnoreCase(v) ? "" : v;
    }

    private static String extractArtworkUrl(Map<String, Object> map) {
        String url = mapStr(map, "artwork_url");
        return url.isEmpty() ? mapStr(map, "artwork") : url;
    }

    private static long extractAlbumId(Map<String, Object> map) {
        try {
            return Long.parseLong(mapStr(map, "album_id"));
        } catch (Exception ignored) {
            return -1L;
        }
    }

    private static String resolvePlayablePath(Map<String, Object> map) {
        if (map == null) return "";
        String stream = mapStr(map, "stream_url");
        if (!stream.isEmpty() && !OnlineMusicManager.isDummyYoutubeUrl(stream)) return stream;
        String path = mapStr(map, "path");
        if (!path.isEmpty() && !OnlineMusicManager.isDummyYoutubeUrl(path)) return path;
        String vid = mapStr(map, "videoId");
        return vid.isEmpty() ? "" : "https://www.youtube.com/watch?v=" + vid;
    }

    private static void setVisible(View v, boolean show) {
        if (v != null) v.setVisibility(show ? View.VISIBLE : View.GONE);
    }

    private void showOfflineState() {
        if (tvEmptyNetTitle != null) {
            tvEmptyNetTitle.setText("Check Your Internet");
        }
        if (tvEmptyNetDesc != null) {
            tvEmptyNetDesc.setText("Tap to retry");
        }
        setSectionState(false, false, false, true);
    }

    private void setSectionState(boolean history, boolean suggestions, boolean results, boolean empty) {
        setVisible(layoutHistorySection, history);
        setVisible(rvSuggestions, suggestions);
        setVisible(rvSearchResults, results);
        setVisible(noMusicFoundLayout, empty);
    }

    private void loadResources() {
        try {
            fontBold = Typeface.createFromAsset(activity.getAssets(), "fonts/bold.ttf");
        } catch (Exception ignored) {}
        try {
            fontRegular = Typeface.createFromAsset(activity.getAssets(), "fonts/regular.ttf");
        } catch (Exception ignored) {}

        bgColor = activity.getColor(R.color.lumina_bg);
        cardColor = activity.getColor(R.color.lumina_card);
        textPrimaryColor = activity.getColor(R.color.lumina_text_primary);
        textSecondaryColor = activity.getColor(R.color.lumina_text_secondary);
        strokeColor = activity.getColor(R.color.lumina_stroke);
        primaryColor = ContextCompat.getColor(activity, R.color.lumina_primary);

        isLightTheme = ColorUtils.calculateLuminance(bgColor) > 0.5;
        if (isLightTheme) {
            surfaceHairline = ColorUtils.setAlphaComponent(0xFF000000, 20);
            accentBadgeBg = ColorUtils.setAlphaComponent(primaryColor, 28);
            neutralBadgeBg = ColorUtils.setAlphaComponent(textPrimaryColor, 16);
            floatFill = ColorUtils.blendARGB(bgColor, 0xFFFFFFFF, 0.92f);
            popupTileColor = ColorUtils.blendARGB(floatFill, 0xFF000000, 0.045f);
            popupRippleColor = ColorUtils.setAlphaComponent(textPrimaryColor, 24);
        } else {
            surfaceHairline = ColorUtils.setAlphaComponent(0xFFFFFFFF, 22);
            accentBadgeBg = ColorUtils.setAlphaComponent(primaryColor, 38);
            neutralBadgeBg = ColorUtils.setAlphaComponent(textPrimaryColor, 20);
            floatFill = ColorUtils.blendARGB(bgColor, 0xFFFFFFFF, 0.11f);
            popupTileColor = ColorUtils.blendARGB(floatFill, 0xFFFFFFFF, 0.06f);
            popupRippleColor = ColorUtils.setAlphaComponent(textPrimaryColor, 30);
        }

        TypedValue tvRipple = new TypedValue();
        activity.getTheme().resolveAttribute(android.R.attr.selectableItemBackground, tvRipple, true);
        rippleResId = tvRipple.resourceId;

        TypedValue tvBorderless = new TypedValue();
        activity.getTheme().resolveAttribute(android.R.attr.selectableItemBackgroundBorderless, tvBorderless, true);
        borderlessRippleResId = tvBorderless.resourceId;

        onlineMusicManager = new OnlineMusicManager(activity.getApplicationContext());
        searchPrefs = activity.getSharedPreferences(PREFS_SEARCH_HISTORY, Context.MODE_PRIVATE);
    }

    private void bindViews() {
        rootLayout = activity.findViewById(R.id.root_layout);
        vscroll8 = activity.findViewById(R.id.vscroll8);
        viewTopFade = activity.findViewById(R.id.view_top_fade);
        viewBottomFade = activity.findViewById(R.id.view_bottom_fade);
        topBarContainer = activity.findViewById(R.id.top_bar_container);
        layoutHeader = activity.findViewById(R.id.layoutHeader);
        linear13 = activity.findViewById(R.id.linear13);
        layoutSearchSkeleton = activity.findViewById(R.id.layoutSearchSkeleton);
        noMusicFoundLayout = activity.findViewById(R.id.NoMusicFoundLayout);
        tvEmptyNetTitle = activity.findViewById(R.id.NoMusicFoundLayoutTitle);
        tvEmptyNetDesc = activity.findViewById(R.id.NoMusicFoundLayoutDesc);
        rvSearchResults = activity.findViewById(R.id.rvSearchResults);
        rvSearchHistory = activity.findViewById(R.id.rvSearchHistory);
        rvSuggestions = activity.findViewById(R.id.rvSuggestions);
        layoutHistorySection = activity.findViewById(R.id.layoutHistorySection);
        txtRecentlySearched = activity.findViewById(R.id.txtRecentlySearched);
        txtSearchTitle = activity.findViewById(R.id.txtSearchTitle);
        btnClearHistory = activity.findViewById(R.id.btnClearHistory);
        txtEmptyHistory = activity.findViewById(R.id.txtEmptyHistory);
        etSearchQuery = activity.findViewById(R.id.etSearchQuery);
        btnClearQuery = activity.findViewById(R.id.btnClearQuery);
        cardSearchBack = activity.findViewById(R.id.cardSearchBack);
        btnSearchBack = activity.findViewById(R.id.btnSearchBack);
        cardSearchInput = activity.findViewById(R.id.cardSearchInput);

        for (TextView tv : new TextView[]{txtSearchTitle, txtRecentlySearched, btnClearHistory, tvEmptyNetTitle}) {
            if (tv != null) tv.setTypeface(fontBold, Typeface.BOLD);
        }
        for (TextView tv : new TextView[]{txtEmptyHistory, tvEmptyNetDesc, etSearchQuery}) {
            if (tv != null) tv.setTypeface(fontRegular, Typeface.NORMAL);
        }
        if (cardSearchInput != null) cardSearchInput.setAlpha(0.97f);

        View backTarget = cardSearchBack != null ? cardSearchBack : btnSearchBack;
        if (backTarget != null) {
            backTarget.setAlpha(0.97f);
            backTarget.setOnClickListener(v -> activity.finish());
        }
        if (btnClearQuery != null) btnClearQuery.setImageDrawable(createCloseDrawable(textSecondaryColor));
        if (noMusicFoundLayout != null) {
            noMusicFoundLayout.setOnClickListener(v -> {
                if (getTrimmedQuery().length() >= MIN_QUERY_LENGTH) {
                    searchHandler.removeCallbacksAndMessages(null);
                    searchHandler.post(searchRunnable);
                }
            });
        }
        if (vscroll8 != null) {
            try {
                IosBounceHelper.attach(vscroll8);
            } catch (Throwable ignored) {}
            vscroll8.setPadding(0, 0, 0, 0);
            vscroll8.setClipToPadding(false);
            vscroll8.setVerticalFadingEdgeEnabled(false);
        }
        setupFadeEdges();
    }

    private void setupFadeEdges() {
        lastTopFadeHeaderH = -1;
        lastBottomFadeInset = -1;

        if (viewTopFade != null) viewTopFade.setAlpha(0f);
        if (viewBottomFade != null) {
            int[] bottomColors = {
                    ColorUtils.setAlphaComponent(bgColor, 165),
                    ColorUtils.setAlphaComponent(bgColor, 110),
                    ColorUtils.setAlphaComponent(bgColor, 40),
                    ColorUtils.setAlphaComponent(bgColor, 0)
            };
            viewBottomFade.setBackground(new FadeEdgeDrawable(bottomColors, new float[]{0f, 0.35f, 0.72f, 1f}, false));
            viewBottomFade.setAlpha(0f);
        }

        if (vscroll8 != null) {
            vscroll8.setOnScrollChangeListener((NestedScrollView.OnScrollChangeListener)
                    (v, scrollX, scrollY, oldScrollX, oldScrollY) -> updateScrollFades());
            vscroll8.post(this::updateScrollFades);
        }
        if (topBarContainer != null) {
            headerLayoutChangeListener = (v, left, top, right, bottom, oldLeft, oldTop, oldRight, oldBottom) -> {
                if (top != oldTop || bottom != oldBottom) {
                    syncScrollPadding(miniPlayerController != null && miniPlayerController.isVisible());
                }
            };
            topBarContainer.addOnLayoutChangeListener(headerLayoutChangeListener);
        }
        if (linear13 != null) {
            contentLayoutChangeListener = (v, left, top, right, bottom, oldLeft, oldTop, oldRight, oldBottom) -> {
                if (top != oldTop || bottom != oldBottom) {
                    updateScrollFades();
                }
            };
            linear13.addOnLayoutChangeListener(contentLayoutChangeListener);
        }
    }

    private void updateFadeMetrics(int headerH) {
        if (viewTopFade != null) {
            int effectiveHeaderH = headerH > 0
                    ? headerH
                    : (linear13 != null && linear13.getPaddingTop() > 0
                    ? linear13.getPaddingTop()
                    : Math.round(126f * density));
            if (effectiveHeaderH != lastTopFadeHeaderH) {
                lastTopFadeHeaderH = effectiveHeaderH;
                int topFadeH = effectiveHeaderH + Math.round(26f * density);
                ViewGroup.LayoutParams lp = viewTopFade.getLayoutParams();
                if (lp != null && lp.height != topFadeH) {
                    lp.height = topFadeH;
                    viewTopFade.setLayoutParams(lp);
                }
                float edgePos = Math.max(0.2f, Math.min(0.95f, (effectiveHeaderH - 6f * density) / topFadeH));
                int[] topColors = {
                        ColorUtils.setAlphaComponent(bgColor, 246),
                        ColorUtils.setAlphaComponent(bgColor, 224),
                        ColorUtils.setAlphaComponent(bgColor, 118),
                        ColorUtils.setAlphaComponent(bgColor, 0)
                };
                viewTopFade.setBackground(new FadeEdgeDrawable(
                        topColors, new float[]{0f, edgePos * 0.65f, edgePos, 1f}, true));
            }
        }

        if (viewBottomFade != null) {
            if (navBarBottomInset != lastBottomFadeInset) {
                lastBottomFadeInset = navBarBottomInset;
                int targetBottomFadeH = Math.max(Math.round(24f * density), navBarBottomInset + Math.round(24f * density));
                ViewGroup.LayoutParams lp = viewBottomFade.getLayoutParams();
                if (lp != null && lp.height != targetBottomFadeH) {
                    lp.height = targetBottomFadeH;
                    viewBottomFade.setLayoutParams(lp);
                }
            }
        }

        updateScrollFades();
    }

    private void updateScrollFades() {
        if (vscroll8 == null) return;
        int scrollY = vscroll8.getScrollY();

        if (viewTopFade != null) {
            float alpha = Math.max(0f, Math.min(1f, (scrollY - 6f * density) / (28f * density)));
            viewTopFade.setAlpha(alpha);
        }

        if (viewBottomFade != null) {
            View child = vscroll8.getChildAt(0);
            if (child != null) {
                int maxScroll = Math.max(0, child.getHeight() - vscroll8.getHeight());
                int remaining = Math.max(0, maxScroll - scrollY);
                float alpha = Math.max(0f, Math.min(1f, remaining / (28f * density)));
                viewBottomFade.setAlpha(alpha);
            }
        }
    }

    // ==================== Skeleton Loading ====================
    private void showSearchSkeleton() {
        if (layoutSearchSkeleton == null) return;
        if (layoutSearchSkeleton.getChildCount() == 0) {
            if (!tryInvokeSkeleton("showSearch", new Class<?>[]{ViewGroup.class}, layoutSearchSkeleton)
                    && !tryInvokeSkeleton("showSearch", new Class<?>[]{ViewGroup.class, boolean.class}, layoutSearchSkeleton, false)
                    && !tryInvokeSkeleton("showSongList", new Class<?>[]{ViewGroup.class, int.class}, layoutSearchSkeleton, 7)
                    && !tryInvokeSkeleton("showList", new Class<?>[]{ViewGroup.class}, layoutSearchSkeleton)) {
                buildFallbackSkeleton(layoutSearchSkeleton);
                startSkeletonPulse();
            }
        } else if (skeletonPulseAnimator == null) {
            startSkeletonPulse();
        }
        layoutSearchSkeleton.setVisibility(View.VISIBLE);
    }

    private void hideSearchSkeleton() {
        if (skeletonPulseAnimator != null) {
            skeletonPulseAnimator.cancel();
            skeletonPulseAnimator = null;
        }
        if (layoutSearchSkeleton == null) return;
        try {
            SkeletonLoadingHelper.hide(layoutSearchSkeleton);
        } catch (Throwable ignored) {}
        layoutSearchSkeleton.setVisibility(View.GONE);
    }

    private boolean tryInvokeSkeleton(String name, Class<?>[] types, Object... args) {
        try {
            Method m = SkeletonLoadingHelper.class.getMethod(name, types);
            m.invoke(null, args);
            return true;
        } catch (Throwable ignored) {
            return false;
        }
    }

    private void buildFallbackSkeleton(LinearLayout container) {
        int blockColor = ColorUtils.blendARGB(cardColor, textPrimaryColor, 0.08f);
        for (int i = 0; i < 7; i++) {
            LinearLayout row = new LinearLayout(activity);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setPadding(Math.round(6 * density), Math.round(8 * density), Math.round(6 * density), Math.round(8 * density));

            View thumb = new View(activity);
            thumb.setBackground(roundRect(blockColor, 14f * density));
            row.addView(thumb, new LinearLayout.LayoutParams(Math.round(52 * density), Math.round(52 * density)));

            LinearLayout lines = new LinearLayout(activity);
            lines.setOrientation(LinearLayout.VERTICAL);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
            lp.setMarginStart(Math.round(12 * density));

            View tBar = new View(activity);
            tBar.setBackground(roundRect(blockColor, 6f * density));
            lines.addView(tBar, new LinearLayout.LayoutParams(Math.round((i % 2 == 0 ? 185 : 145) * density), Math.round(14 * density)));

            View sBar = new View(activity);
            sBar.setBackground(roundRect(blockColor, 5f * density));
            LinearLayout.LayoutParams sLp = new LinearLayout.LayoutParams(Math.round((i % 3 == 0 ? 120 : 95) * density), Math.round(11 * density));
            sLp.topMargin = Math.round(8 * density);
            lines.addView(sBar, sLp);

            row.addView(lines, lp);
            container.addView(row);
        }
    }

    private GradientDrawable roundRect(int color, float radius) {
        GradientDrawable gd = new GradientDrawable();
        gd.setColor(color);
        gd.setCornerRadius(radius);
        return gd;
    }

    private void startSkeletonPulse() {
        if (layoutSearchSkeleton == null || layoutSearchSkeleton.getChildCount() == 0) return;
        skeletonPulseAnimator = ValueAnimator.ofFloat(0.45f, 1.0f);
        skeletonPulseAnimator.setDuration(750L);
        skeletonPulseAnimator.setRepeatMode(ValueAnimator.REVERSE);
        skeletonPulseAnimator.setRepeatCount(ValueAnimator.INFINITE);
        skeletonPulseAnimator.addUpdateListener(a -> {
            if (layoutSearchSkeleton != null) layoutSearchSkeleton.setAlpha((float) a.getAnimatedValue());
        });
        skeletonPulseAnimator.start();
    }

    // ==================== Insets ====================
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

    private void applyInsets() {
        setupEdgeToEdge();
        try {
            activity.getWindow().setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
        } catch (Throwable ignored) {}

        if (layoutHeader != null) {
            int padH = Math.round(16 * density), padTop = Math.round(14 * density), padBot = Math.round(10 * density);
            ViewCompat.setOnApplyWindowInsetsListener(layoutHeader, (v, insets) -> {
                Insets bars = insets.getInsets(WindowInsetsCompat.Type.statusBars());
                v.setPadding(padH, bars.top + padTop, padH, padBot);
                syncScrollPadding(miniPlayerController != null && miniPlayerController.isVisible());
                return insets;
            });
            ViewCompat.requestApplyInsets(layoutHeader);
        }
        if (topBarContainer != null) {
            topBarContainer.post(() -> syncScrollPadding(miniPlayerController != null && miniPlayerController.isVisible()));
        }

        View miniView = activity.findViewById(R.id.mini_player);
        if (miniView != null) {
            int marginH = Math.round(16 * density), baseBot = Math.round(16 * density);
            ViewCompat.setOnApplyWindowInsetsListener(miniView, (v, insets) -> {
                Insets bars = insets.getInsets(WindowInsetsCompat.Type.navigationBars());
                Insets ime = insets.getInsets(WindowInsetsCompat.Type.ime());
                navBarBottomInset = Math.max(bars.bottom, ime.bottom);
                if (v.getLayoutParams() instanceof ViewGroup.MarginLayoutParams) {
                    ViewGroup.MarginLayoutParams mlp = (ViewGroup.MarginLayoutParams) v.getLayoutParams();
                    mlp.leftMargin = marginH + bars.left;
                    mlp.rightMargin = marginH + bars.right;
                    mlp.bottomMargin = baseBot + navBarBottomInset;
                    v.setLayoutParams(mlp);
                }
                syncScrollPadding(miniPlayerController != null && miniPlayerController.isVisible());
                return insets;
            });
            ViewCompat.requestApplyInsets(miniView);
        }
    }

    private void syncScrollPadding(boolean miniVisible) {
        if (linear13 == null) return;
        int headerH = (topBarContainer != null && topBarContainer.getHeight() > 0)
                ? topBarContainer.getHeight()
                : 0;
        int top = headerH > 0
                ? headerH + Math.round(4 * density)
                : linear13.getPaddingTop();
        int bottom = (miniVisible ? Math.round(88 * density) : Math.round(24 * density)) + navBarBottomInset;
        linear13.setPadding(linear13.getPaddingLeft(), top, linear13.getPaddingRight(), bottom);
        updateFadeMetrics(headerH);
    }

    // ==================== Lists & History ====================
    private void initRecycler(RecyclerView rv, RecyclerView.Adapter<?> adapter) {
        if (rv == null) return;
        rv.setLayoutManager(new LinearLayoutManager(activity));
        rv.setAdapter(adapter);
    }

    private void setupRecyclerViewsAndHistory() {
        resultsAdapter = new RecyclerView.Adapter<RecyclerView.ViewHolder>() {
            @Override
            public int getItemViewType(int position) {
                return (!albumResults.isEmpty() && position == listSearch.size())
                        ? VIEW_TYPE_ALBUMS_SECTION
                        : VIEW_TYPE_SONG_ITEM;
            }

            @NonNull
            @Override
            public RecyclerView.ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
                if (viewType == VIEW_TYPE_ALBUMS_SECTION) {
                    return createAlbumsSectionHolder(parent);
                }
                View v = LayoutInflater.from(parent.getContext()).inflate(R.layout.music, parent, false);
                v.setTag(new SongViewHolder(v));
                return new RecyclerView.ViewHolder(v) {};
            }

            @Override
            public void onBindViewHolder(@NonNull RecyclerView.ViewHolder holder, int position) {
                if (getItemViewType(position) == VIEW_TYPE_ALBUMS_SECTION) {
                    bindAlbumsSection(holder.itemView);
                    return;
                }
                bindResultItem(holder.itemView, position);
            }

            @Override
            public int getItemCount() {
                return listSearch.size() + (albumResults.isEmpty() ? 0 : 1);
            }
        };
        initRecycler(rvSearchResults, resultsAdapter);

        loadSavedHistory();
        historyAdapter = new RecyclerView.Adapter<RecyclerView.ViewHolder>() {
            @NonNull
            @Override
            public RecyclerView.ViewHolder onCreateViewHolder(@NonNull ViewGroup p, int t) {
                return createTextRowHolder(p, createHistoryDrawable(textSecondaryColor), true);
            }

            @Override
            public void onBindViewHolder(@NonNull RecyclerView.ViewHolder h, int pos) {
                if (pos < 0 || pos >= historyList.size()) return;
                String item = historyList.get(pos);
                ((TextView) h.itemView.findViewById(android.R.id.text1)).setText(item);
                setVisible(h.itemView.findViewById(android.R.id.progress), pos < historyList.size() - 1);

                if (animateHistoryItems) {
                    h.itemView.setAlpha(0f);
                    h.itemView.setTranslationY(12f * density);
                    h.itemView.animate().alpha(1f).translationY(0f).setDuration(240)
                            .setStartDelay(Math.min(pos, 8) * 32L).setInterpolator(new DecelerateInterpolator()).start();
                } else {
                    h.itemView.setAlpha(1f);
                    h.itemView.setTranslationY(0f);
                }

                h.itemView.setOnClickListener(v -> triggerSearchForQuery(item));
                View btnRemove = h.itemView.findViewById(android.R.id.button1);
                if (btnRemove != null) {
                    btnRemove.setOnClickListener(v -> {
                        int idx = h.getBindingAdapterPosition();
                        if (idx != RecyclerView.NO_POSITION && idx < historyList.size()) {
                            animateHistoryItems = false;
                            historyList.remove(idx);
                            persistHistory();
                            notifyItemRemoved(idx);
                            notifyItemRangeChanged(idx, historyList.size() - idx);
                            updateHistoryEmptyUi();
                        }
                    });
                }
            }

            @Override
            public int getItemCount() {
                return historyList.size();
            }
        };
        initRecycler(rvSearchHistory, historyAdapter);
        updateHistoryEmptyUi();

        if (btnClearHistory != null) {
            btnClearHistory.setOnClickListener(v -> {
                if (historyList.isEmpty()) return;
                animateContainerTransition();
                historyList.clear();
                persistHistory();
                historyAdapter.notifyDataSetChanged();
                updateHistoryEmptyUi();
            });
        }

        suggestionsAdapter = new RecyclerView.Adapter<RecyclerView.ViewHolder>() {
            @NonNull
            @Override
            public RecyclerView.ViewHolder onCreateViewHolder(@NonNull ViewGroup p, int t) {
                Drawable icon = p.getContext().getDrawable(R.drawable.icon_search);
                if (icon != null) {
                    icon = icon.mutate();
                    icon.setColorFilter(textSecondaryColor, PorterDuff.Mode.SRC_IN);
                }
                return createTextRowHolder(p, icon, false);
            }

            @Override
            public void onBindViewHolder(@NonNull RecyclerView.ViewHolder h, int pos) {
                if (pos < 0 || pos >= suggestionsList.size()) return;
                String suggestion = suggestionsList.get(pos);
                ((TextView) h.itemView.findViewById(android.R.id.text1)).setText(suggestion);
                setVisible(h.itemView.findViewById(android.R.id.progress), pos < suggestionsList.size() - 1);
                h.itemView.setOnClickListener(v -> {
                    setVisible(rvSuggestions, false);
                    triggerSearchForQuery(suggestion);
                });
            }

            @Override
            public int getItemCount() {
                return suggestionsList.size();
            }
        };
        initRecycler(rvSuggestions, suggestionsAdapter);
    }

    // ==================== قسم الألبومات أسفل الأغاني ====================
    private RecyclerView.ViewHolder createAlbumsSectionHolder(ViewGroup parent) {
        Context ctx = parent.getContext();
        LinearLayout container = new LinearLayout(ctx);
        container.setOrientation(LinearLayout.VERTICAL);
        container.setLayoutParams(new ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        container.setPadding(0, Math.round(14 * density), 0, Math.round(8 * density));

        TextView tvAlbumsHeader = new TextView(ctx);
        tvAlbumsHeader.setId(android.R.id.title);
        tvAlbumsHeader.setText("Albums");
        tvAlbumsHeader.setTextColor(textPrimaryColor);
        tvAlbumsHeader.setTextSize(17.5f);
        tvAlbumsHeader.setTypeface(fontBold, Typeface.BOLD);
        LinearLayout.LayoutParams hLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        hLp.setMarginStart(Math.round(6 * density));
        hLp.bottomMargin = Math.round(10 * density);
        container.addView(tvAlbumsHeader, hLp);

        RecyclerView rvAlbums = new RecyclerView(ctx);
        rvAlbums.setId(android.R.id.list);
        rvAlbums.setLayoutManager(new LinearLayoutManager(ctx, LinearLayoutManager.HORIZONTAL, false));
        rvAlbums.setClipToPadding(false);
        rvAlbums.setOverScrollMode(View.OVER_SCROLL_NEVER);
        rvAlbums.setPadding(Math.round(4 * density), 0, Math.round(4 * density), 0);
        container.addView(rvAlbums, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        return new RecyclerView.ViewHolder(container) {};
    }

    private void bindAlbumsSection(View sectionView) {
        sectionView.setPadding(
                0,
                listSearch.isEmpty() ? Math.round(4 * density) : Math.round(14 * density),
                0,
                Math.round(8 * density)
        );
        RecyclerView rvAlbums = sectionView.findViewById(android.R.id.list);
        if (rvAlbums == null) return;

        final int maxCount = Math.min(albumResults.size(), MAX_DISPLAY_ALBUMS);
        final int cardWidth = Math.round(142 * density);
        final int adaptiveStroke = (textSecondaryColor & 0x00FFFFFF) | 0x24000000;

        rvAlbums.setAdapter(new RecyclerView.Adapter<RecyclerView.ViewHolder>() {
            @NonNull
            @Override
            public RecyclerView.ViewHolder onCreateViewHolder(@NonNull ViewGroup p, int viewType) {
                Context c = p.getContext();
                LinearLayout cardWrap = new LinearLayout(c);
                cardWrap.setOrientation(LinearLayout.VERTICAL);
                ViewGroup.MarginLayoutParams wLp = new ViewGroup.MarginLayoutParams(
                        cardWidth, ViewGroup.LayoutParams.WRAP_CONTENT);
                wLp.setMarginEnd(Math.round(12 * density));
                cardWrap.setLayoutParams(wLp);

                cardWrap.setOnTouchListener((v, ev) -> {
                    int act = ev.getActionMasked();
                    if (act == MotionEvent.ACTION_DOWN) {
                        v.animate().scaleX(0.96f).scaleY(0.96f).setDuration(90L).start();
                    } else if (act == MotionEvent.ACTION_UP || act == MotionEvent.ACTION_CANCEL) {
                        v.animate().scaleX(1f).scaleY(1f).setDuration(130L).start();
                    }
                    return false;
                });

                MaterialCardView coverCard = new MaterialCardView(c);
                coverCard.setRadius(16 * density);
                coverCard.setCardElevation(0f);
                coverCard.setStrokeWidth(Math.max(1, Math.round(0.8f * density)));
                coverCard.setStrokeColor(adaptiveStroke);
                coverCard.setCardBackgroundColor(cardColor);

                FrameLayout frame = new FrameLayout(c);
                ImageView ivArt = new ImageView(c);
                ivArt.setId(android.R.id.icon);
                ivArt.setScaleType(ImageView.ScaleType.CENTER_CROP);
                frame.addView(ivArt, new FrameLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

                TextView tvBadge = new TextView(c);
                tvBadge.setText("Album");
                tvBadge.setTextColor(Color.WHITE);
                tvBadge.setTextSize(10f);
                tvBadge.setTypeface(fontBold, Typeface.BOLD);
                GradientDrawable bBg = new GradientDrawable();
                bBg.setColor(0xA6121216);
                bBg.setCornerRadius(10 * density);
                tvBadge.setBackground(bBg);
                tvBadge.setPadding(Math.round(8 * density), Math.round(3 * density), Math.round(8 * density), Math.round(3 * density));
                FrameLayout.LayoutParams bLp = new FrameLayout.LayoutParams(
                        ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                bLp.gravity = Gravity.TOP | Gravity.START;
                bLp.setMargins(Math.round(8 * density), Math.round(8 * density), 0, 0);
                frame.addView(tvBadge, bLp);

                coverCard.addView(frame, new ViewGroup.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
                cardWrap.addView(coverCard, new LinearLayout.LayoutParams(cardWidth, cardWidth));

                TextView tvTitle = new TextView(c);
                tvTitle.setId(android.R.id.text1);
                tvTitle.setTextColor(textPrimaryColor);
                tvTitle.setTextSize(13.5f);
                tvTitle.setTypeface(fontBold, Typeface.BOLD);
                tvTitle.setMaxLines(1);
                tvTitle.setEllipsize(TextUtils.TruncateAt.END);
                LinearLayout.LayoutParams tLp = new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                tLp.topMargin = Math.round(7 * density);
                cardWrap.addView(tvTitle, tLp);

                TextView tvSub = new TextView(c);
                tvSub.setId(android.R.id.summary);
                tvSub.setTextColor(textSecondaryColor);
                tvSub.setTextSize(11.5f);
                tvSub.setTypeface(fontRegular, Typeface.NORMAL);
                tvSub.setMaxLines(1);
                tvSub.setEllipsize(TextUtils.TruncateAt.END);
                LinearLayout.LayoutParams sLp = new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                sLp.topMargin = Math.round(2 * density);
                cardWrap.addView(tvSub, sLp);

                return new RecyclerView.ViewHolder(cardWrap) {};
            }

            @Override
            public void onBindViewHolder(@NonNull RecyclerView.ViewHolder h, int pos) {
                if (pos < 0 || pos >= maxCount) return;
                HashMap<String, Object> album = albumResults.get(pos);
                if (album == null) return;

                ImageView ivArt = h.itemView.findViewById(android.R.id.icon);
                TextView tvTitle = h.itemView.findViewById(android.R.id.text1);
                TextView tvSub = h.itemView.findViewById(android.R.id.summary);

                String title = YouTubeLibraryManager.cleanMusicTitle(mapStr(album, "title"));
                String artist = YouTubeLibraryManager.cleanSubtitleText(mapStr(album, "artist"), title);
                String year = mapStr(album, "year");
                String subText = !year.isEmpty() && !artist.isEmpty() ? (artist + " • " + year) : artist;

                if (tvTitle != null) tvTitle.setText(title);
                if (tvSub != null) {
                    tvSub.setText(subText);
                    tvSub.setVisibility(subText.isEmpty() ? View.GONE : View.VISIBLE);
                }

                String artUrl = extractArtworkUrl(album);
                if (ivArt != null) {
                    if (artUrl.startsWith("http://") || artUrl.startsWith("https://")) {
                        ImageLoader.loadOnlineAlbumArt(h.itemView.getContext(), artUrl, ivArt, R.drawable.default_music_image);
                    } else {
                        ivArt.setImageResource(R.drawable.default_music_image);
                    }
                }

                h.itemView.setOnClickListener(v -> {
                    Context ctx = v.getContext();
                    if (ctx == null) return;
                    if (!isOnline()) {
                        showOfflineState();
                        return;
                    }
                    HashMap<String, Object> mixMeta = new HashMap<>(album);
                    mixMeta.put("item_type", "album");
                    mixMeta.put("category_tag", "Album");
                    MixManager.openMix(ctx, mixMeta, listSearch);
                });
            }

            @Override
            public int getItemCount() {
                return maxCount;
            }
        });
    }

    // ==================== صفوف الأغاني + قائمة الثلاث نقاط ====================
    private void bindResultItem(View itemView, int pos) {
        if (itemView == null || pos < 0 || pos >= listSearch.size()) return;
        HashMap<String, Object> map = listSearch.get(pos);
        if (map == null) return;

        SongViewHolder holder = (SongViewHolder) itemView.getTag();
        holder.title.setTypeface(fontBold, Typeface.BOLD);
        holder.art.setTypeface(fontRegular, Typeface.NORMAL);
        holder.title.setText(mapStr(map, "title"));
        holder.art.setText(mapStr(map, "artist"));
        holder.title.setTextColor(textPrimaryColor);

        String artUrl = extractArtworkUrl(map);
        if (artUrl.startsWith("http://") || artUrl.startsWith("https://")) {
            ImageLoader.loadOnlineAlbumArt(itemView.getContext(), artUrl, holder.img_music, R.drawable.default_music_image);
        } else {
            ImageLoader.loadAlbumArt(itemView.getContext(), extractAlbumId(map), holder.img_music, R.drawable.default_music_image);
        }
        if (rippleResId != 0) holder.linearm.setBackgroundResource(rippleResId);

        if (holder.linearm instanceof LinearLayout) {
            LinearLayout rowLayout = (LinearLayout) holder.linearm;
            ImageView btnMore = rowLayout.findViewWithTag("btn_more_search");
            if (btnMore == null) {
                btnMore = new ImageView(itemView.getContext());
                btnMore.setTag("btn_more_search");
                btnMore.setImageDrawable(new MoreVertIconDrawable(textSecondaryColor));
                btnMore.setScaleType(ImageView.ScaleType.CENTER);
                if (borderlessRippleResId != 0) btnMore.setBackgroundResource(borderlessRippleResId);
                int btnSz = Math.round(36 * density);
                LinearLayout.LayoutParams mLp = new LinearLayout.LayoutParams(btnSz, btnSz);
                mLp.gravity = Gravity.CENTER_VERTICAL;
                rowLayout.addView(btnMore, mLp);
            }
            btnMore.setOnClickListener(v -> showSongOptionsPopup(v, map));
        }

        holder.linearm.setOnClickListener(v -> {
            Context ctx = v.getContext();
            if (ctx == null || pos >= listSearch.size()) return;
            playQueueFromSearch(ctx, new ArrayList<>(listSearch), pos);
        });
    }

    private void playQueueFromSearch(Context ctx, ArrayList<HashMap<String, Object>> fullQueue, int pos) {
        if (ctx == null || fullQueue == null || pos < 0 || pos >= fullQueue.size()) return;
        HashMap<String, Object> selected = fullQueue.get(pos);
        String mediaPath = resolvePlayablePath(selected);
        if (mediaPath.isEmpty()) return;

        int gen = searchPlayGen.incrementAndGet();
        searchPlayHandler.removeCallbacksAndMessages(null);

        ArrayList<HashMap<String, Object>> instantQueue = new ArrayList<>(1);
        instantQueue.add(selected);
        MusicService.songList = instantQueue;
        MusicService.currentIndex = 0;

        Intent playIntent = new Intent(ctx, MusicService.class).setAction("ACTION_PLAY")
                .putExtra("index", 0).putExtra("path", mediaPath);
        ContextCompat.startForegroundService(ctx, playIntent);

        if (fullQueue.size() > 1) {
            searchPlayHandler.postDelayed(() -> {
                if (gen == searchPlayGen.get() && MusicService.songList != null
                        && MusicService.songList.size() == 1 && MusicService.songList.get(0) == selected) {
                    MusicService.songList = fullQueue;
                    MusicService.currentIndex = pos;
                }
            }, 350L);
        }
    }

    private void enqueuePlayNext(Context ctx, HashMap<String, Object> rawSong) {
        if (ctx == null || rawSong == null) return;
        HashMap<String, Object> song = new HashMap<>(rawSong);
        String mediaPath = resolvePlayablePath(song);
        if (mediaPath.isEmpty()) return;
        song.put("stream_url", mediaPath);
        song.put("path", mediaPath);

        ArrayList<HashMap<String, Object>> list = MusicService.songList;
        if (list == null || list.isEmpty()) {
            ArrayList<HashMap<String, Object>> single = new ArrayList<>(1);
            single.add(song);
            playQueueFromSearch(ctx, single, 0);
            return;
        }
        int curIdx = MusicService.currentIndex;
        if (curIdx >= 0 && curIdx < list.size()) {
            list.add(curIdx + 1, song);
        } else {
            list.add(song);
        }
        Toast.makeText(ctx, "Playing next", Toast.LENGTH_SHORT).show();
    }

    private void showSongOptionsPopup(View anchorView, HashMap<String, Object> song) {
        if (anchorView == null || song == null) return;
        Context c = anchorView.getContext();
        if (c == null) return;

        dismissSongPopup();
        int screenWidth = activity.getResources().getDisplayMetrics().widthPixels;
        int screenHeight = activity.getResources().getDisplayMetrics().heightPixels;

        final int shadowPad = Math.round(10 * density);
        final int outerPad = Math.round(6 * density);
        final int innerGap = Math.round(4 * density);
        final int strokeW = Math.max(1, Math.round(0.9f * density));
        final float cardRadius = 22f * density;
        final float tileOuterR = 16f * density;
        final float tileInnerR = 6f * density;

        final FrameLayout popupWrapper = new FrameLayout(c);
        popupWrapper.setPadding(shadowPad, shadowPad, shadowPad, shadowPad);
        popupWrapper.setClipChildren(false);
        popupWrapper.setClipToPadding(false);

        final LinearLayout menuBox = new LinearLayout(c);
        menuBox.setOrientation(LinearLayout.VERTICAL);
        menuBox.setMinimumWidth(Math.round(176 * density));
        menuBox.setPadding(outerPad, outerPad, outerPad, outerPad);

        GradientDrawable bg = new GradientDrawable();
        bg.setColor(floatFill);
        bg.setCornerRadius(cardRadius);
        bg.setStroke(strokeW, surfaceHairline);
        menuBox.setBackground(bg);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
            menuBox.setElevation(8f * density);
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            int shadowColor = ColorUtils.setAlphaComponent(0xFF000000, isLightTheme ? 42 : 130);
            menuBox.setOutlineAmbientShadowColor(shadowColor);
            menuBox.setOutlineSpotShadowColor(shadowColor);
        }

        String[] labels = {"Play now", "Play next"};
        Drawable[] icons = {
                new PlayNowIconDrawable(primaryColor),
                new PlayNextIconDrawable(textPrimaryColor)
        };
        int[] badgeBgs = {accentBadgeBg, neutralBadgeBg};

        final PopupWindow[] popupHolder = new PopupWindow[1];
        for (int i = 0; i < labels.length; i++) {
            final int actionIdx = i;
            LinearLayout row = new LinearLayout(c);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setClickable(true);
            row.setFocusable(true);
            row.setPadding(Math.round(10 * density), Math.round(9 * density), Math.round(16 * density), Math.round(9 * density));

            float topR = (i == 0) ? tileOuterR : tileInnerR;
            float botR = (i == labels.length - 1) ? tileOuterR : tileInnerR;
            float[] radii = {topR, topR, topR, topR, botR, botR, botR, botR};

            GradientDrawable tileBg = new GradientDrawable();
            tileBg.setColor(popupTileColor);
            tileBg.setCornerRadii(radii);
            tileBg.setStroke(strokeW, surfaceHairline);

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
                GradientDrawable mask = new GradientDrawable();
                mask.setColor(0xFFFFFFFF);
                mask.setCornerRadii(radii);
                row.setBackground(new RippleDrawable(
                        ColorStateList.valueOf(popupRippleColor), tileBg, mask
                ));
            } else {
                row.setBackground(tileBg);
            }

            row.setOnTouchListener((v, event) -> {
                int action = event.getActionMasked();
                if (action == MotionEvent.ACTION_DOWN) {
                    v.animate().cancel();
                    v.animate().scaleX(0.96f).scaleY(0.96f).setDuration(85L)
                            .setInterpolator(new DecelerateInterpolator()).start();
                } else if (action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_CANCEL) {
                    v.animate().cancel();
                    v.animate().scaleX(1f).scaleY(1f).setDuration(180L)
                            .setInterpolator(new OvershootInterpolator(1.4f)).start();
                }
                return false;
            });

            FrameLayout iconBadge = new FrameLayout(c);
            GradientDrawable badgeDrawable = new GradientDrawable();
            badgeDrawable.setShape(GradientDrawable.OVAL);
            badgeDrawable.setColor(badgeBgs[i]);
            iconBadge.setBackground(badgeDrawable);

            ImageView ivIcon = new ImageView(c);
            ivIcon.setImageDrawable(icons[i]);
            ivIcon.setScaleType(ImageView.ScaleType.FIT_CENTER);
            FrameLayout.LayoutParams icLp =
                    new FrameLayout.LayoutParams(Math.round(18 * density), Math.round(18 * density));
            icLp.gravity = Gravity.CENTER;
            iconBadge.addView(ivIcon, icLp);

            row.addView(iconBadge, new LinearLayout.LayoutParams(Math.round(32 * density), Math.round(32 * density)));

            TextView tvOpt = new TextView(c);
            tvOpt.setText(labels[i]);
            tvOpt.setTextColor(textPrimaryColor);
            tvOpt.setTextSize(13.5f);
            if (fontBold != null) tvOpt.setTypeface(fontBold, Typeface.BOLD);
            else tvOpt.setTypeface(null, Typeface.BOLD);
            tvOpt.setSingleLine(true);
            LinearLayout.LayoutParams lblLp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            lblLp.setMarginStart(Math.round(11 * density));
            row.addView(tvOpt, lblLp);

            row.setOnClickListener(v -> {
                if (popupHolder[0] != null && popupHolder[0].isShowing()) {
                    try { popupHolder[0].dismiss(); } catch (Exception ignored) {}
                }
                if (actionIdx == 0) {
                    ArrayList<HashMap<String, Object>> single = new ArrayList<>(1);
                    single.add(song);
                    playQueueFromSearch(c, single, 0);
                } else {
                    enqueuePlayNext(c, song);
                }
            });

            LinearLayout.LayoutParams rowLp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            if (i > 0) rowLp.topMargin = innerGap;
            menuBox.addView(row, rowLp);
        }

        popupWrapper.addView(menuBox, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        menuBox.measure(
                View.MeasureSpec.makeMeasureSpec(screenWidth, View.MeasureSpec.AT_MOST),
                View.MeasureSpec.makeMeasureSpec(screenHeight, View.MeasureSpec.AT_MOST));
        int boxW = Math.max(Math.round(176 * density), menuBox.getMeasuredWidth());
        int boxH = menuBox.getMeasuredHeight();
        FrameLayout.LayoutParams boxLp = (FrameLayout.LayoutParams) menuBox.getLayoutParams();
        boxLp.width = boxW;
        menuBox.setLayoutParams(boxLp);

        int popupW = boxW + shadowPad * 2;
        int popupH = boxH + shadowPad * 2;

        PopupWindow popup = new PopupWindow(popupWrapper, popupW, popupH, true);
        popup.setOutsideTouchable(true);
        popup.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
        popupHolder[0] = popup;
        activeSongPopup = popup;

        int[] anchorLoc = new int[2];
        anchorView.getLocationInWindow(anchorLoc);
        int anchorW = anchorView.getWidth();
        int anchorH = anchorView.getHeight();
        int edgeMargin = Math.round(10 * density);
        int overlapPad = Math.round(4 * density);

        int targetBoxX = anchorLoc[0] + anchorW + overlapPad - boxW;
        if (targetBoxX < edgeMargin) targetBoxX = edgeMargin;
        if (targetBoxX + boxW > screenWidth - edgeMargin) targetBoxX = screenWidth - boxW - edgeMargin;

        int bottomReserved = Math.round(135 * density);
        boolean openUpward = (anchorLoc[1] + boxH > screenHeight - bottomReserved)
                && (anchorLoc[1] + anchorH - boxH >= edgeMargin);
        int targetBoxY = openUpward
                ? (anchorLoc[1] + anchorH + overlapPad - boxH)
                : (anchorLoc[1] - overlapPad);
        if (targetBoxY < edgeMargin) targetBoxY = edgeMargin;

        menuBox.setPivotX(Math.max(0f, Math.min(boxW, (anchorLoc[0] + anchorW * 0.5f) - targetBoxX)));
        menuBox.setPivotY(openUpward ? boxH : 0f);
        menuBox.setScaleX(0.88f);
        menuBox.setScaleY(0.88f);
        menuBox.setAlpha(0f);

        popup.showAtLocation(anchorView, Gravity.NO_GRAVITY, targetBoxX - shadowPad, targetBoxY - shadowPad);
        menuBox.animate()
                .scaleX(1f)
                .scaleY(1f)
                .alpha(1f)
                .setDuration(180L)
                .setInterpolator(new FastOutSlowInInterpolator())
                .start();
    }

    private RecyclerView.ViewHolder createTextRowHolder(ViewGroup parent, Drawable iconDrawable, boolean withRemove) {
        Context ctx = parent.getContext();
        LinearLayout wrapper = new LinearLayout(ctx);
        wrapper.setOrientation(LinearLayout.VERTICAL);
        wrapper.setLayoutParams(new ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        LinearLayout row = new LinearLayout(ctx);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setLayoutParams(new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, Math.round((withRemove ? 48f : 46f) * density)));
        if (rippleResId != 0) row.setBackgroundResource(rippleResId);

        ImageView icon = new ImageView(ctx);
        icon.setImageDrawable(iconDrawable);
        int iconSize = Math.round((withRemove ? 19f : 17f) * density);
        row.addView(icon, new LinearLayout.LayoutParams(iconSize, iconSize));

        TextView tv = new TextView(ctx);
        tv.setId(android.R.id.text1);
        tv.setTextSize(15f);
        tv.setTextColor(textPrimaryColor);
        tv.setTypeface(fontRegular);
        tv.setSingleLine(true);
        tv.setEllipsize(TextUtils.TruncateAt.END);
        LinearLayout.LayoutParams textLp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        textLp.setMarginStart(Math.round(14f * density));
        if (withRemove) textLp.setMarginEnd(Math.round(8f * density));
        row.addView(tv, textLp);

        if (withRemove) {
            ImageView btnRemove = new ImageView(ctx);
            btnRemove.setId(android.R.id.button1);
            btnRemove.setImageDrawable(createCloseDrawable(textSecondaryColor));
            btnRemove.setAlpha(0.65f);
            int pad = Math.round(6f * density);
            btnRemove.setPadding(pad, pad, pad, pad);
            row.addView(btnRemove, new LinearLayout.LayoutParams(Math.round(28f * density), Math.round(28f * density)));
        }
        wrapper.addView(row);

        View divider = new View(ctx);
        divider.setId(android.R.id.progress);
        divider.setBackgroundColor(strokeColor);
        LinearLayout.LayoutParams divLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, Math.max(1, Math.round(0.7f * density)));
        divLp.setMarginStart(Math.round((withRemove ? 33f : 31f) * density));
        wrapper.addView(divider, divLp);

        return new RecyclerView.ViewHolder(wrapper) {};
    }

    private void triggerSearchForQuery(String queryText) {
        if (etSearchQuery == null) return;
        suppressSuggestions = true;
        etSearchQuery.setText(queryText);
        etSearchQuery.setSelection(queryText.length());
        searchHandler.removeCallbacksAndMessages(null);
        etSearchQuery.onEditorAction(EditorInfo.IME_ACTION_SEARCH);
    }

    private void loadSavedHistory() {
        historyList.clear();
        if (searchPrefs == null) return;
        try {
            JSONArray arr = new JSONArray(searchPrefs.getString(KEY_SEARCH_HISTORY, "[]"));
            for (int i = 0; i < arr.length(); i++) {
                String item = arr.optString(i, "").trim();
                if (!item.isEmpty()) historyList.add(item);
            }
        } catch (Exception ignored) {}
    }

    private void persistHistory() {
        if (searchPrefs == null) return;
        JSONArray arr = new JSONArray();
        for (String item : historyList) arr.put(item);
        searchPrefs.edit().putString(KEY_SEARCH_HISTORY, arr.toString()).apply();
    }

    private void saveHistoryItem(String raw) {
        String cleaned = raw != null ? raw.trim() : "";
        if (cleaned.length() < MIN_QUERY_LENGTH) return;
        historyList.removeIf(s -> s.equalsIgnoreCase(cleaned));
        historyList.add(0, cleaned);
        while (historyList.size() > MAX_HISTORY_ITEMS) historyList.remove(historyList.size() - 1);
        persistHistory();
        updateHistoryEmptyUi();
    }

    private void updateHistoryEmptyUi() {
        boolean empty = historyList.isEmpty();
        setVisible(btnClearHistory, !empty);
        setVisible(txtEmptyHistory, empty);
        setVisible(rvSearchHistory, !empty);
    }

    private void animateContainerTransition() {
        if (linear13 == null) return;
        TransitionManager.beginDelayedTransition(linear13, new TransitionSet()
                .addTransition(new Fade()).addTransition(new ChangeBounds())
                .setDuration(220).setInterpolator(new FastOutSlowInInterpolator()));
    }

    private void showHistoryState() {
        searchHandler.removeCallbacksAndMessages(null);
        hideSearchSkeleton();
        if (layoutHistorySection != null && layoutHistorySection.getVisibility() != View.VISIBLE) {
            animateContainerTransition();
        }
        setSectionState(true, false, false, false);
        suggestionsList.clear();
        albumResults.clear();
        listSearch.clear();
        if (suggestionsAdapter != null) suggestionsAdapter.notifyDataSetChanged();
        if (resultsAdapter != null) resultsAdapter.notifyDataSetChanged();
        animateHistoryItems = true;
        updateHistoryEmptyUi();
        if (historyAdapter != null) historyAdapter.notifyDataSetChanged();
    }

    // ==================== Search & Suggestions ====================
    private void setupSearchListeners() {
        if (btnClearQuery != null && etSearchQuery != null) {
            btnClearQuery.setOnClickListener(v -> {
                etSearchQuery.setText("");
                etSearchQuery.requestFocus();
            });
        }
        if (etSearchQuery == null) return;

        etSearchQuery.setOnEditorActionListener((v, actionId, event) -> {
            String current = getTrimmedQuery();
            if (current.isEmpty()) {
                showHistoryState();
                return true;
            }
            if (current.length() < MIN_QUERY_LENGTH) return true;
            saveHistoryItem(current);
            setVisible(layoutHistorySection, false);
            setVisible(rvSuggestions, false);
            searchHandler.removeCallbacksAndMessages(null);
            searchHandler.post(searchRunnable);
            return true;
        });

        etSearchQuery.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int st, int c, int a) {}

            @Override
            public void afterTextChanged(Editable s) {}

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
                String raw = s != null ? s.toString() : "";
                String current = raw.trim();
                setVisible(btnClearQuery, !raw.isEmpty());

                if (current.isEmpty()) {
                    showHistoryState();
                    return;
                }
                if (layoutHistorySection != null && layoutHistorySection.getVisibility() == View.VISIBLE) {
                    animateContainerTransition();
                    layoutHistorySection.setVisibility(View.GONE);
                }
                if (current.length() < MIN_QUERY_LENGTH) {
                    searchHandler.removeCallbacksAndMessages(null);
                    hideSearchSkeleton();
                    setSectionState(false, false, false, false);
                    albumResults.clear();
                    listSearch.clear();
                    if (resultsAdapter != null) resultsAdapter.notifyDataSetChanged();
                    return;
                }
                searchHandler.removeCallbacksAndMessages(null);
                if (suppressSuggestions) {
                    suppressSuggestions = false;
                    searchHandler.post(searchRunnable);
                    return;
                }
                searchHandler.postDelayed(suggestionsRunnable, 150L);
                searchHandler.postDelayed(searchRunnable, 280L);
            }
        });
    }

    private final Runnable searchRunnable = () -> {
        if (!isAttached || etSearchQuery == null) return;
        String rawQuery = getTrimmedQuery();
        String expected = rawQuery.toLowerCase(Locale.US);
        if (rawQuery.isEmpty()) {
            showHistoryState();
            return;
        }
        if (expected.length() < MIN_QUERY_LENGTH) return;

        if (!isOnline()) {
            albumResults.clear();
            listSearch.clear();
            if (resultsAdapter != null) resultsAdapter.notifyDataSetChanged();
            hideSearchSkeleton();
            showOfflineState();
            return;
        }

        setVisible(noMusicFoundLayout, false);
        setVisible(rvSearchResults, false);
        showSearchSkeleton();

        onlineMusicManager.getSearchManager().searchCatalog(rawQuery, new YouTubeSearchManager.OnSearchBundleListener() {
            @Override
            public void onSuccess(YouTubeSearchManager.SearchBundle bundle) {
                if (!isAttached || isActivityInvalid() || !getTrimmedQuery().toLowerCase(Locale.US).equals(expected)) return;
                List<HashMap<String, Object>> albums = bundle != null ? bundle.albums : null;
                List<HashMap<String, Object>> songs = bundle != null ? bundle.songs : null;
                boolean emptyAll = (albums == null || albums.isEmpty()) && (songs == null || songs.isEmpty());

                if (emptyAll) {
                    albumResults.clear();
                    listSearch.clear();
                    if (resultsAdapter != null) resultsAdapter.notifyDataSetChanged();
                    hideSearchSkeleton();
                    if (!isOnline()) {
                        showOfflineState();
                    } else {
                        setSectionState(false, false, false, false);
                    }
                    return;
                }
                renderResults(albums, songs, true);
            }

            @Override
            public void onError(Exception e) {
                if (!isAttached || isActivityInvalid()) return;
                hideSearchSkeleton();
                if (!isOnline() && listSearch.isEmpty() && albumResults.isEmpty()) {
                    showOfflineState();
                } else if (listSearch.isEmpty() && albumResults.isEmpty()) {
                    setSectionState(false, false, false, false);
                } else {
                    setVisible(rvSearchResults, true);
                }
            }
        });
    };

    private void renderResults(List<HashMap<String, Object>> albums, List<HashMap<String, Object>> songs, boolean animate) {
        hideSearchSkeleton();
        setVisible(layoutHistorySection, false);
        setVisible(noMusicFoundLayout, false);

        albumResults.clear();
        if (albums != null) {
            for (int i = 0; i < albums.size() && albumResults.size() < MAX_DISPLAY_ALBUMS; i++) {
                if (albums.get(i) != null) albumResults.add(albums.get(i));
            }
        }

        listSearch.clear();
        if (songs != null) listSearch.addAll(songs);
        if (resultsAdapter != null) resultsAdapter.notifyDataSetChanged();

        if (rvSearchResults != null) {
            rvSearchResults.setVisibility(View.VISIBLE);
            rvSearchResults.animate().cancel();
            if (animate && (!listSearch.isEmpty() || !albumResults.isEmpty())) {
                rvSearchResults.setAlpha(0.60f);
                rvSearchResults.animate().alpha(1f).setDuration(200L).setInterpolator(new FastOutSlowInInterpolator()).start();
            } else {
                rvSearchResults.setAlpha(1f);
            }
        }
    }

    private final Runnable suggestionsRunnable = () -> {
        if (!isAttached || isActivityInvalid() || etSearchQuery == null) return;
        String rawQuery = getTrimmedQuery();
        if (rawQuery.length() < MIN_QUERY_LENGTH || suppressSuggestions || !isOnline()) {
            setVisible(rvSuggestions, false);
            return;
        }
        onlineMusicManager.getSearchManager().fetchSearchSuggestions(rawQuery, suggestions -> {
            if (!isAttached || isActivityInvalid()) return;
            String latest = getTrimmedQuery();
            boolean valid = !suppressSuggestions && latest.equalsIgnoreCase(rawQuery)
                    && latest.length() >= MIN_QUERY_LENGTH && suggestions != null && !suggestions.isEmpty();
            if (!valid) {
                setVisible(rvSuggestions, false);
                return;
            }
            setVisible(layoutHistorySection, false);
            suggestionsList.clear();
            suggestionsList.addAll(suggestions.size() > 5 ? suggestions.subList(0, 5) : suggestions);
            if (suggestionsAdapter != null) suggestionsAdapter.notifyDataSetChanged();
            setVisible(rvSuggestions, true);
        });
    };

    // ==================== Vector Drawables ====================
    private abstract static class StrokeIconDrawable extends Drawable {
        protected final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);

        StrokeIconDrawable(int color, float strokeWidth) {
            paint.setColor(color);
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(strokeWidth);
            paint.setStrokeCap(Paint.Cap.ROUND);
            paint.setStrokeJoin(Paint.Join.ROUND);
        }

        @Override
        public void setAlpha(int alpha) {
            paint.setAlpha(alpha);
        }

        @Override
        public void setColorFilter(ColorFilter cf) {
            paint.setColorFilter(cf);
        }

        @Override
        public int getOpacity() {
            return PixelFormat.TRANSLUCENT;
        }
    }

    private class MoreVertIconDrawable extends Drawable {
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);

        MoreVertIconDrawable(int color) {
            p.setColor(color);
            p.setStyle(Paint.Style.FILL);
        }

        @Override
        public void draw(@NonNull Canvas c) {
            float cx = getBounds().width() * 0.5f;
            float cy = getBounds().height() * 0.5f;
            float r = 1.6f * density;
            float gap = 5.0f * density;
            c.drawCircle(cx, cy - gap, r, p);
            c.drawCircle(cx, cy, r, p);
            c.drawCircle(cx, cy + gap, r, p);
        }

        @Override
        public void setAlpha(int alpha) {
            p.setAlpha(alpha);
        }

        @Override
        public void setColorFilter(ColorFilter cf) {
            p.setColorFilter(cf);
        }

        @Override
        public int getOpacity() {
            return PixelFormat.TRANSLUCENT;
        }
    }

    private class PlayNowIconDrawable extends Drawable {
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Path tri = new Path();

        PlayNowIconDrawable(int color) {
            p.setColor(color);
            p.setStyle(Paint.Style.FILL);
            p.setPathEffect(new CornerPathEffect(2.0f * density));
        }

        @Override
        public void draw(@NonNull Canvas c) {
            float w = getBounds().width();
            float h = getBounds().height();
            tri.reset();
            tri.moveTo(w * 0.28f, h * 0.20f);
            tri.lineTo(w * 0.80f, h * 0.50f);
            tri.lineTo(w * 0.28f, h * 0.80f);
            tri.close();
            c.drawPath(tri, p);
        }

        @Override
        public void setAlpha(int alpha) {
            p.setAlpha(alpha);
        }

        @Override
        public void setColorFilter(ColorFilter cf) {
            p.setColorFilter(cf);
        }

        @Override
        public int getOpacity() {
            return PixelFormat.TRANSLUCENT;
        }
    }

    private class PlayNextIconDrawable extends Drawable {
        private final Paint fillPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint linePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Path tri = new Path();

        PlayNextIconDrawable(int color) {
            fillPaint.setColor(color);
            fillPaint.setStyle(Paint.Style.FILL);
            fillPaint.setPathEffect(new CornerPathEffect(1.4f * density));
            linePaint.setColor(color);
            linePaint.setStyle(Paint.Style.STROKE);
            linePaint.setStrokeWidth(1.8f * density);
            linePaint.setStrokeCap(Paint.Cap.ROUND);
        }

        @Override
        public void draw(@NonNull Canvas c) {
            float w = getBounds().width();
            float h = getBounds().height();
            tri.reset();
            tri.moveTo(w * 0.16f, h * 0.26f);
            tri.lineTo(w * 0.50f, h * 0.50f);
            tri.lineTo(w * 0.16f, h * 0.74f);
            tri.close();
            c.drawPath(tri, fillPaint);
            float bx1 = w * 0.57f;
            float bx2 = w * 0.85f;
            c.drawLine(bx1, h * 0.32f, bx2, h * 0.32f, linePaint);
            c.drawLine(bx1, h * 0.50f, bx2, h * 0.50f, linePaint);
            c.drawLine(bx1, h * 0.68f, bx2, h * 0.68f, linePaint);
        }

        @Override
        public void setAlpha(int alpha) {
            fillPaint.setAlpha(alpha);
            linePaint.setAlpha(alpha);
        }

        @Override
        public void setColorFilter(ColorFilter cf) {
            fillPaint.setColorFilter(cf);
            linePaint.setColorFilter(cf);
        }

        @Override
        public int getOpacity() {
            return PixelFormat.TRANSLUCENT;
        }
    }

    private Drawable createHistoryDrawable(int color) {
        return new StrokeIconDrawable(color, 1.7f * density) {
            @Override
            public void draw(@NonNull Canvas c) {
                Rect b = getBounds();
                float cx = b.centerX(), cy = b.centerY(), r = Math.min(b.width(), b.height()) * 0.38f;
                c.drawArc(new RectF(cx - r, cy - r, cx + r, cy + r), -155f, 305f, false, paint);
                c.drawLine(cx, cy - r * 0.45f, cx, cy + r * 0.05f, paint);
                c.drawLine(cx, cy + r * 0.05f, cx + r * 0.35f, cy + r * 0.25f, paint);
                float ax = cx - r * 0.90f, ay = cy - r * 0.42f;
                c.drawLine(ax, ay - r * 0.30f, ax, ay + r * 0.08f, paint);
                c.drawLine(ax, ay + r * 0.08f, ax + r * 0.36f, ay + r * 0.08f, paint);
            }
        };
    }

    private Drawable createCloseDrawable(int color) {
        return new StrokeIconDrawable(color, 1.7f * density) {
            @Override
            public void draw(@NonNull Canvas c) {
                Rect b = getBounds();
                float pad = Math.min(b.width(), b.height()) * 0.28f;
                c.drawLine(b.left + pad, b.top + pad, b.right - pad, b.bottom - pad, paint);
                c.drawLine(b.right - pad, b.top + pad, b.left + pad, b.bottom - pad, paint);
            }
        };
    }

    // ==================== Mini Player & Network/Lifecycle ====================
    private void setupMiniPlayer() {
        miniPlayerController = new MiniPlayerController(activity, new MiniPlayerController.OnMiniPlayerListener() {
            @Override
            public void onVisibilityChanged(boolean isVisible) {
                syncScrollPadding(isVisible);
            }

            @Override
            public void onPlaybackUpdated() {
            }
        });
    }

    private void registerLifecycleAndNetwork() {
        Runnable onNetLost = () -> {
            if (isAttached && !isActivityInvalid() && !isOnline()
                    && getTrimmedQuery().length() >= MIN_QUERY_LENGTH
                    && listSearch.isEmpty() && albumResults.isEmpty()) {
                searchHandler.removeCallbacks(searchRunnable);
                hideSearchSkeleton();
                showOfflineState();
            }
        };
        Runnable onNetRestored = () -> {
            if (isAttached && !isActivityInvalid() && isOnline() && getTrimmedQuery().length() >= MIN_QUERY_LENGTH
                    && ((noMusicFoundLayout != null && noMusicFoundLayout.getVisibility() == View.VISIBLE)
                    || (listSearch.isEmpty() && albumResults.isEmpty()))) {
                searchHandler.removeCallbacks(searchRunnable);
                searchHandler.post(searchRunnable);
                if (etSearchQuery != null && etSearchQuery.hasFocus()) {
                    searchHandler.removeCallbacks(suggestionsRunnable);
                    searchHandler.post(suggestionsRunnable);
                }
            }
        };

        connectivityManager = activity.getSystemService(ConnectivityManager.class);
        if (connectivityManager != null) {
            networkCallback = new ConnectivityManager.NetworkCallback() {
                @Override
                public void onAvailable(@NonNull Network n) {
                    searchHandler.removeCallbacks(onNetLost);
                    searchHandler.removeCallbacks(onNetRestored);
                    searchHandler.postDelayed(onNetRestored, 250L);
                }

                @Override
                public void onLost(@NonNull Network n) {
                    searchHandler.removeCallbacks(onNetLost);
                    searchHandler.postDelayed(onNetLost, 250L);
                }
            };
            try {
                connectivityManager.registerDefaultNetworkCallback(networkCallback);
            } catch (Exception ignored) {
                networkCallback = null;
            }
        }

        if (activity instanceof LifecycleOwner) {
            ((LifecycleOwner) activity).getLifecycle().addObserver(new LifecycleEventObserver() {
                @Override
                public void onStateChanged(@NonNull LifecycleOwner src, @NonNull Lifecycle.Event ev) {
                    if (ev == Lifecycle.Event.ON_RESUME) {
                        updateSystemBarAppearance();
                    } else if (ev == Lifecycle.Event.ON_DESTROY) {
                        detach();
                        src.getLifecycle().removeObserver(this);
                    }
                }
            });
        }
    }
}
