package nox.sound.pdv;

import android.animation.*;
import android.app.*;
import android.content.*;
import android.content.res.*;
import android.graphics.*;
import android.graphics.drawable.*;
import android.media.*;
import android.net.*;
import android.os.*;
import android.text.*;
import android.text.style.*;
import android.util.*;
import android.view.*;
import android.view.View;
import android.view.View.*;
import android.view.animation.*;
import android.webkit.*;
import android.widget.*;
import androidx.activity.*;
import androidx.annotation.*;
import androidx.appcompat.app.AppCompatActivity;
import androidx.exifinterface.*;
import androidx.fragment.app.DialogFragment;
import androidx.fragment.app.Fragment;
import androidx.fragment.app.FragmentManager;
import androidx.lifecycle.runtime.*;
import androidx.media.*;
import androidx.media3.common.*;
import androidx.media3.container.*;
import androidx.media3.database.*;
import androidx.media3.datasource.*;
import androidx.media3.datasource.okhttp.*;
import androidx.media3.decoder.*;
import androidx.media3.exoplayer.*;
import androidx.media3.extractor.*;
import androidx.media3.session.*;
import androidx.recyclerview.widget.*;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import androidx.recyclerview.widget.RecyclerView.Adapter;
import androidx.recyclerview.widget.RecyclerView.ViewHolder;
import androidx.vectordrawable.*;
import androidx.vectordrawable.animated.*;
import com.bumptech.glide.*;
import com.bumptech.glide.disklrucache.*;
import com.bumptech.glide.gifdecoder.*;
import com.tencent.mmkv.*;
import java.io.*;
import java.text.*;
import java.util.*;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.regex.*;
import nox.sound.pdv.databinding.*;
import org.json.*;

public class MostActivity extends AppCompatActivity {
	
	private MostBinding binding;
	private double old_size = 0;
	
	private ArrayList<HashMap<String, Object>> list_music = new ArrayList<>();
	
	@Override
	protected void onCreate(Bundle _savedInstanceState) {
		super.onCreate(_savedInstanceState);
		binding = MostBinding.inflate(getLayoutInflater());
		setContentView(binding.getRoot());
		initialize(_savedInstanceState);
		initializeLogic();
	}
	
	private void initialize(Bundle _savedInstanceState) {
		
		binding.btnBack.setOnClickListener(new View.OnClickListener() {
			@Override
			public void onClick(View _view) {
				finish();
			}
		});
	}
	
	private void initializeLogic() {
		final android.app.Activity hostActivity = this;
		
		final android.view.View rootLayout = findViewById(R.id.root_layout);
		final android.view.View layoutHeader = findViewById(R.id.layoutHeader);
		final android.view.View viewTopFade = findViewById(R.id.viewTopFade);
		final android.view.View viewBottomFade = findViewById(R.id.viewBottomFade);
		final android.view.View contentContainer = findViewById(R.id.linear1);
		final android.widget.ScrollView vscroll2 = findViewById(R.id.vscroll2);
		final android.view.ViewGroup hsvLocalSections = findViewById(R.id.hsvLocalSections);
		final android.view.ViewGroup layoutSectionsBar = findViewById(R.id.layoutSectionsBar);
		
		final android.widget.FrameLayout cardBack = findViewById(R.id.cardBack);
		final android.widget.ImageView btnBack = findViewById(R.id.btnBack);
		final android.view.View cardTracksCount = findViewById(R.id.cardTracksCount);
		final android.widget.TextView tvTracksCount = findViewById(R.id.tvTracksCount);
		
		final android.widget.TextView chipAll = findViewById(R.id.chipAll);
		final android.widget.TextView chipArtists = findViewById(R.id.chipArtists);
		final android.widget.TextView chipRecent = findViewById(R.id.chipRecent);
		final android.widget.TextView[] chips = {chipAll, chipArtists, chipRecent};
		
		final android.view.View noMusicFoundLayout = findViewById(R.id.NoMusicFoundLayout);
		final android.widget.ImageView noMusicIcon = findViewById(R.id.NoMusicFoundLayoutIcon);
		final android.widget.TextView tvNoMusicTitle = findViewById(R.id.NoMusicFoundLayoutTitle);
		final android.widget.TextView tvNoMusicDesc = findViewById(R.id.NoMusicFoundLayoutDesc);
		final androidx.recyclerview.widget.RecyclerView recyclerview1 = findViewById(R.id.recyclerview1);
		
		final android.view.View cardSearchInput = findViewById(R.id.cardSearchInput);
		final android.widget.ImageView imgSearchIcon = findViewById(R.id.imgSearchIcon);
		final android.widget.EditText etSearchQuery = findViewById(R.id.etSearchQuery);
		final android.widget.ImageView btnClearSearch = findViewById(R.id.btnClearSearch);
		
		final android.view.View floatingSelectionBar = findViewById(R.id.floatingSelectionBar);
		final android.view.View btnFloatClose = findViewById(R.id.btnFloatClose);
		final android.widget.ImageView imgFloatClose = findViewById(R.id.imgFloatClose);
		final android.widget.TextView tvFloatSelectedCount = findViewById(R.id.tvFloatSelectedCount);
		final android.view.View btnFloatSelectAll = findViewById(R.id.btnFloatSelectAll);
		final android.widget.ImageView imgFloatSelectAll = findViewById(R.id.imgFloatSelectAll);
		final android.view.View btnFloatDelete = findViewById(R.id.btnFloatDelete);
		final android.widget.ImageView imgFloatDelete = findViewById(R.id.imgFloatDelete);
		
		final android.view.ViewGroup[] clipDisabledGroups = {hsvLocalSections, layoutSectionsBar};
		for (android.view.ViewGroup vg : clipDisabledGroups) {
			if (vg != null) {
				vg.setClipChildren(false);
				vg.setClipToPadding(false);
			}
		}
		
		if (vscroll2 != null) {
			vscroll2.setVerticalFadingEdgeEnabled(false);
			try {
				nox.sound.pdv.IosBounceHelper.attach(vscroll2);
			} catch (Throwable ignored) {}
		}
		
		final float OUTER_R = 22f;
		final float INNER_R = 6f;
		final float HEADER_OUTER_R = 21f;
		final float CHIP_OUTER_R = 17f;
		final float density = getResources().getDisplayMetrics().density;
		final java.util.function.Function<Float, Float> dp = value ->
		android.util.TypedValue.applyDimension(
		android.util.TypedValue.COMPLEX_UNIT_DIP, value, getResources().getDisplayMetrics());
		
		final java.util.function.IntUnaryOperator resolveThemeColor = attrId -> {
			android.util.TypedValue tv = new android.util.TypedValue();
			getTheme().resolveAttribute(attrId, tv, true);
			return tv.resourceId != 0
			? androidx.core.content.ContextCompat.getColor(hostActivity, tv.resourceId)
			: tv.data;
		};
		
		final int bgColor = androidx.core.content.ContextCompat.getColor(hostActivity, R.color.lumina_bg);
		final int resolvedPrimary = resolveThemeColor.applyAsInt(com.google.android.material.R.attr.colorPrimary);
		final int resolvedOnPrimary = resolveThemeColor.applyAsInt(com.google.android.material.R.attr.colorOnPrimary);
		final int primaryColor = resolvedPrimary != 0
		? resolvedPrimary
		: androidx.core.content.ContextCompat.getColor(hostActivity, R.color.lumina_primary);
		final int onPrimaryColor = resolvedOnPrimary != 0
		? resolvedOnPrimary
		: androidx.core.content.ContextCompat.getColor(hostActivity, R.color.lumina_on_primary);
		final int textPrimary = androidx.core.content.ContextCompat.getColor(hostActivity, R.color.lumina_text_primary);
		final int textSecondary = androidx.core.content.ContextCompat.getColor(hostActivity, R.color.lumina_text_secondary);
		final boolean isLight = nox.sound.pdv.MiniPlayerController.isLightTheme(hostActivity, rootLayout);
		
		final int surfaceSegment;
		final int surfaceHairline;
		final int accentBadgeBg;
		final int neutralBadgeBg;
		final int dangerColor;
		final int dangerSoftBg;
		
		if (isLight) {
			double lum = androidx.core.graphics.ColorUtils.calculateLuminance(bgColor);
			surfaceSegment = lum > 0.94
			? androidx.core.graphics.ColorUtils.blendARGB(bgColor, 0xFF000000, 0.042f)
			: androidx.core.graphics.ColorUtils.blendARGB(bgColor, 0xFFFFFFFF, 0.80f);
			surfaceHairline = androidx.core.graphics.ColorUtils.setAlphaComponent(0xFF000000, 20);
			accentBadgeBg = androidx.core.graphics.ColorUtils.setAlphaComponent(primaryColor, 28);
			neutralBadgeBg = androidx.core.graphics.ColorUtils.setAlphaComponent(textPrimary, 16);
			dangerColor = 0xFFC62828;
			dangerSoftBg = androidx.core.graphics.ColorUtils.blendARGB(surfaceSegment, dangerColor, 0.09f);
		} else {
			surfaceSegment = androidx.core.graphics.ColorUtils.blendARGB(bgColor, 0xFFFFFFFF, 0.068f);
			surfaceHairline = androidx.core.graphics.ColorUtils.setAlphaComponent(0xFFFFFFFF, 22);
			accentBadgeBg = androidx.core.graphics.ColorUtils.setAlphaComponent(primaryColor, 38);
			neutralBadgeBg = androidx.core.graphics.ColorUtils.setAlphaComponent(textPrimary, 20);
			dangerColor = 0xFFFF6464;
			dangerSoftBg = androidx.core.graphics.ColorUtils.blendARGB(surfaceSegment, dangerColor, 0.13f);
		}
		
		final int floatFill = isLight
		? androidx.core.graphics.ColorUtils.blendARGB(bgColor, 0xFFFFFFFF, 0.92f)
		: androidx.core.graphics.ColorUtils.blendARGB(bgColor, 0xFFFFFFFF, 0.11f);
		final int rippleColor = androidx.core.graphics.ColorUtils.setAlphaComponent(textPrimary, isLight ? 24 : 30);
		
		final java.util.function.Function<float[], float[]> buildCornerRadii = r -> {
			boolean rtl = rootLayout != null
			? androidx.core.view.ViewCompat.getLayoutDirection(rootLayout) == androidx.core.view.ViewCompat.LAYOUT_DIRECTION_RTL
			: getResources().getConfiguration().getLayoutDirection() == android.view.View.LAYOUT_DIRECTION_RTL;
			float ts = dp.apply(r[0]);
			float te = dp.apply(r[1]);
			float be = dp.apply(r[2]);
			float bs = dp.apply(r[3]);
			return rtl
			? new float[]{te, te, ts, ts, bs, bs, be, be}
			: new float[]{ts, ts, te, te, be, be, bs, bs};
		};
		
		final java.util.function.BiFunction<Integer, float[], android.graphics.drawable.GradientDrawable> makeCornerBg = (fill, cfg) -> {
			android.graphics.drawable.GradientDrawable gd = new android.graphics.drawable.GradientDrawable();
			gd.setColor(fill);
			gd.setCornerRadii(buildCornerRadii.apply(new float[]{cfg[0], cfg[1], cfg[2], cfg[3]}));
			if (cfg.length >= 6 && cfg[5] > 0f) {
				gd.setStroke(Math.max(1, Math.round(dp.apply(cfg[5]))), surfaceHairline);
			}
			return gd;
		};
		
		final java.util.function.BiFunction<Integer, float[], android.graphics.drawable.RippleDrawable> makeSegmentedRipple = (fill, cfg) -> {
			android.graphics.drawable.GradientDrawable content = makeCornerBg.apply(fill, cfg);
			android.graphics.drawable.GradientDrawable mask = makeCornerBg.apply(0xFEFFFFFF, new float[]{cfg[0], cfg[1], cfg[2], cfg[3]});
			return new android.graphics.drawable.RippleDrawable(android.content.res.ColorStateList.valueOf(rippleColor), content, mask);
		};
		
		class FadeEdgeDrawable extends android.graphics.drawable.Drawable {
			private final android.graphics.Paint paint = new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG);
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
			protected void onBoundsChange(android.graphics.Rect bounds) {
				super.onBoundsChange(bounds);
				lastH = -1f;
			}
			
			@Override
			public void draw(android.graphics.Canvas canvas) {
				float w = getBounds().width();
				float h = getBounds().height();
				if (w <= 0f || h <= 0f) return;
				if (lastH != h) {
					lastH = h;
					float y0 = topToBottom ? 0f : h;
					float y1 = topToBottom ? h : 0f;
					paint.setShader(new android.graphics.LinearGradient(
					0f, y0, 0f, y1, colors, positions, android.graphics.Shader.TileMode.CLAMP));
				}
				canvas.drawRect(0f, 0f, w, h, paint);
			}
			
			@Override
			public void setAlpha(int alpha) {
				paint.setAlpha(alpha);
				invalidateSelf();
			}
			
			@Override
			public void setColorFilter(android.graphics.ColorFilter colorFilter) {
				paint.setColorFilter(colorFilter);
				invalidateSelf();
			}
			
			@Override
			public int getOpacity() {
				return android.graphics.PixelFormat.TRANSLUCENT;
			}
		}
		
		final java.util.function.BiConsumer<android.view.View, Float> attachSpringTouch = (target, pressedScale) -> {
			if (target == null) return;
			target.setOnTouchListener((v, event) -> {
				int action = event.getActionMasked();
				if (action == android.view.MotionEvent.ACTION_DOWN) {
					v.animate().cancel();
					v.animate()
					.scaleX(pressedScale)
					.scaleY(pressedScale)
					.setDuration(90L)
					.setInterpolator(new android.view.animation.DecelerateInterpolator())
					.start();
				} else if (action == android.view.MotionEvent.ACTION_UP || action == android.view.MotionEvent.ACTION_CANCEL) {
					v.animate().cancel();
					v.animate()
					.scaleX(1f)
					.scaleY(1f)
					.setDuration(220L)
					.setInterpolator(new android.view.animation.OvershootInterpolator(1.6f))
					.start();
				}
				return false;
			});
		};
		
		android.graphics.Typeface fontBold;
		android.graphics.Typeface fontRegular;
		try {
			fontBold = android.graphics.Typeface.createFromAsset(getAssets(), "fonts/bold.ttf");
			fontRegular = android.graphics.Typeface.createFromAsset(getAssets(), "fonts/regular.ttf");
		} catch (Exception ignored) {
			fontBold = android.graphics.Typeface.DEFAULT_BOLD;
			fontRegular = android.graphics.Typeface.DEFAULT;
		}
		final android.graphics.Typeface tfBold = fontBold;
		final android.graphics.Typeface tfRegular = fontRegular;
		
		// --- Header Pair (Complementary Inner Corners: 21dp outer / 6dp inner) ---
		if (cardBack != null) {
			cardBack.setBackground(makeSegmentedRipple.apply(surfaceSegment, new float[]{HEADER_OUTER_R, INNER_R, INNER_R, HEADER_OUTER_R, surfaceHairline, 0.9f}));
			attachSpringTouch.accept(cardBack, 0.90f);
		}
		if (btnBack != null) {
			androidx.core.widget.ImageViewCompat.setImageTintList(btnBack, android.content.res.ColorStateList.valueOf(textPrimary));
		}
		
		if (cardTracksCount != null) {
			cardTracksCount.setBackground(makeCornerBg.apply(surfaceSegment, new float[]{INNER_R, HEADER_OUTER_R, HEADER_OUTER_R, INNER_R, surfaceHairline, 0.9f}));
		}
		if (tvTracksCount != null) {
			tvTracksCount.setTypeface(tfBold);
			tvTracksCount.setTextColor(textPrimary);
		}
		
		// --- Segmented Filter Buttons (34dp height -> 17dp outer / 6dp inner) ---
		final android.graphics.drawable.GradientDrawable[] chipContentDrawables = new android.graphics.drawable.GradientDrawable[3];
		final float[][] chipCornerConfigs = {
			{CHIP_OUTER_R, INNER_R, INNER_R, CHIP_OUTER_R},
			{INNER_R, INNER_R, INNER_R, INNER_R},
			{INNER_R, CHIP_OUTER_R, CHIP_OUTER_R, INNER_R}
		};
		for (int i = 0; i < chips.length; i++) {
			if (chips[i] == null) continue;
			android.graphics.drawable.GradientDrawable content = makeCornerBg.apply(surfaceSegment, chipCornerConfigs[i]);
			android.graphics.drawable.GradientDrawable mask = makeCornerBg.apply(0xFEFFFFFF, chipCornerConfigs[i]);
			chipContentDrawables[i] = content;
			chips[i].setBackground(new android.graphics.drawable.RippleDrawable(
			android.content.res.ColorStateList.valueOf(rippleColor), content, mask));
			chips[i].setTypeface(tfBold);
			chips[i].setTextColor(textSecondary);
		}
		
		if (noMusicFoundLayout != null) {
			noMusicFoundLayout.setBackground(makeSegmentedRipple.apply(surfaceSegment, new float[]{OUTER_R, OUTER_R, OUTER_R, OUTER_R}));
		}
		if (noMusicIcon != null) {
			noMusicIcon.setBackground(makeCornerBg.apply(accentBadgeBg, new float[]{99f, 99f, 99f, 99f}));
			androidx.core.widget.ImageViewCompat.setImageTintList(noMusicIcon, android.content.res.ColorStateList.valueOf(primaryColor));
		}
		if (tvNoMusicTitle != null) {
			tvNoMusicTitle.setTypeface(tfBold);
			tvNoMusicTitle.setTextColor(textPrimary);
		}
		if (tvNoMusicDesc != null) {
			tvNoMusicDesc.setTypeface(tfRegular);
			tvNoMusicDesc.setTextColor(textSecondary);
		}
		
		if (cardSearchInput != null) {
			cardSearchInput.setBackground(makeCornerBg.apply(floatFill, new float[]{99f, 99f, 99f, 99f, surfaceHairline, 0.9f}));
			cardSearchInput.setElevation(dp.apply(6f));
		}
		if (imgSearchIcon != null) {
			androidx.core.widget.ImageViewCompat.setImageTintList(imgSearchIcon, android.content.res.ColorStateList.valueOf(textSecondary));
		}
		if (etSearchQuery != null) {
			etSearchQuery.setTypeface(tfRegular);
			etSearchQuery.setTextColor(textPrimary);
			etSearchQuery.setHintTextColor(textSecondary);
		}
		if (btnClearSearch != null) {
			btnClearSearch.setBackground(makeSegmentedRipple.apply(neutralBadgeBg, new float[]{99f, 99f, 99f, 99f}));
			attachSpringTouch.accept(btnClearSearch, 0.90f);
		}
		
		if (floatingSelectionBar != null) {
			floatingSelectionBar.setBackground(makeCornerBg.apply(floatFill, new float[]{99f, 99f, 99f, 99f, surfaceHairline, 0.9f}));
			floatingSelectionBar.setElevation(dp.apply(6f));
		}
		if (tvFloatSelectedCount != null) {
			tvFloatSelectedCount.setTypeface(tfBold);
			tvFloatSelectedCount.setTextColor(textPrimary);
		}
		if (btnFloatClose != null) {
			btnFloatClose.setBackground(makeSegmentedRipple.apply(neutralBadgeBg, new float[]{99f, 99f, 99f, 99f}));
			attachSpringTouch.accept(btnFloatClose, 0.90f);
		}
		
		// Paired Selection Action Buttons (Complementary Outer/Inner Radii)
		final android.graphics.drawable.GradientDrawable[] selectAllBgDrawable = new android.graphics.drawable.GradientDrawable[1];
		if (btnFloatSelectAll != null) {
			float[] selRadii = {OUTER_R, INNER_R, INNER_R, OUTER_R};
			android.graphics.drawable.GradientDrawable selContent = makeCornerBg.apply(neutralBadgeBg, selRadii);
			android.graphics.drawable.GradientDrawable selMask = makeCornerBg.apply(0xFEFFFFFF, selRadii);
			selectAllBgDrawable[0] = selContent;
			btnFloatSelectAll.setBackground(new android.graphics.drawable.RippleDrawable(
			android.content.res.ColorStateList.valueOf(rippleColor), selContent, selMask));
		}
		if (btnFloatDelete != null) {
			btnFloatDelete.setBackground(makeSegmentedRipple.apply(dangerSoftBg, new float[]{INNER_R, OUTER_R, OUTER_R, INNER_R}));
		}
		
		// --- Edge-to-Edge, Status/Nav Bars & Fade Scrims ---
		android.view.Window window = getWindow();
		if (window != null) {
			androidx.core.view.WindowCompat.setDecorFitsSystemWindows(window, false);
			if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.Q) {
				window.setNavigationBarContrastEnforced(false);
				window.setStatusBarContrastEnforced(false);
			}
			if (android.os.Build.VERSION.SDK_INT < 35) {
				window.setStatusBarColor(android.graphics.Color.TRANSPARENT);
				window.setNavigationBarColor(android.graphics.Color.TRANSPARENT);
			}
			android.view.View decor = window.getDecorView();
			if (decor != null) {
				androidx.core.view.WindowInsetsControllerCompat barController =
				new androidx.core.view.WindowInsetsControllerCompat(window, decor);
				barController.setAppearanceLightStatusBars(isLight);
				barController.setAppearanceLightNavigationBars(isLight);
			}
		}
		
		if (viewTopFade != null) {
			int[] topColors = {
				androidx.core.graphics.ColorUtils.setAlphaComponent(bgColor, 246),
				androidx.core.graphics.ColorUtils.setAlphaComponent(bgColor, 218),
				androidx.core.graphics.ColorUtils.setAlphaComponent(bgColor, 112),
				androidx.core.graphics.ColorUtils.setAlphaComponent(bgColor, 0)
			};
			viewTopFade.setBackground(new FadeEdgeDrawable(topColors, new float[]{0f, 0.55f, 0.80f, 1f}, true));
			viewTopFade.setAlpha(0f);
		}
		
		if (viewBottomFade != null) {
			int[] bottomColors = {
				androidx.core.graphics.ColorUtils.setAlphaComponent(bgColor, 232),
				androidx.core.graphics.ColorUtils.setAlphaComponent(bgColor, 165),
				androidx.core.graphics.ColorUtils.setAlphaComponent(bgColor, 64),
				androidx.core.graphics.ColorUtils.setAlphaComponent(bgColor, 0)
			};
			viewBottomFade.setBackground(new FadeEdgeDrawable(bottomColors, new float[]{0f, 0.40f, 0.75f, 1f}, false));
			viewBottomFade.setAlpha(0f);
		}
		
		final int baseHeaderPadL = layoutHeader != null ? layoutHeader.getPaddingLeft() : 0;
		final int baseHeaderPadT = layoutHeader != null ? layoutHeader.getPaddingTop() : 0;
		final int baseHeaderPadR = layoutHeader != null ? layoutHeader.getPaddingRight() : 0;
		final int baseHeaderPadB = layoutHeader != null ? layoutHeader.getPaddingBottom() : 0;
		
		final int baseContentPadL = contentContainer != null ? contentContainer.getPaddingLeft() : 0;
		final int baseContentPadR = contentContainer != null ? contentContainer.getPaddingRight() : 0;
		final int baseContentPadB = contentContainer != null ? contentContainer.getPaddingBottom() : Math.round(dp.apply(92f));
		
		int tmpBarML = Math.round(dp.apply(16f));
		int tmpBarMR = Math.round(dp.apply(16f));
		int tmpBarMB = Math.round(dp.apply(16f));
		if (cardSearchInput != null && cardSearchInput.getLayoutParams() instanceof android.view.ViewGroup.MarginLayoutParams) {
			android.view.ViewGroup.MarginLayoutParams barLp = (android.view.ViewGroup.MarginLayoutParams) cardSearchInput.getLayoutParams();
			tmpBarML = barLp.leftMargin;
			tmpBarMR = barLp.rightMargin;
			tmpBarMB = barLp.bottomMargin;
		}
		final int baseBarMarginL = tmpBarML;
		final int baseBarMarginR = tmpBarMR;
		final int baseBarMarginB = tmpBarMB;
		final int[] insetsState = {0, 0, 0, 0, 0}; // top, sysBottom, left, right, imeBottom
		
		final Runnable updateScrollEffects = () -> {
			if (vscroll2 == null) return;
			int scrollY = vscroll2.getScrollY();
			
			if (viewTopFade != null) {
				float topAlpha = (scrollY - dp.apply(6f)) / dp.apply(32f);
				viewTopFade.setAlpha(Math.max(0f, Math.min(1f, topAlpha)));
			}
			if (viewBottomFade != null) {
				android.view.View child = vscroll2.getChildAt(0);
				if (child != null) {
					int maxScroll = Math.max(0, child.getHeight() - vscroll2.getHeight());
					int remaining = Math.max(0, maxScroll - scrollY);
					viewBottomFade.setAlpha(Math.max(0f, Math.min(1f, remaining / dp.apply(28f))));
				}
			}
		};
		
		final Runnable applyScrollAndFadeMetrics = () -> {
			if (hostActivity.isFinishing() || hostActivity.isDestroyed()) return;
			int sysTop = insetsState[0];
			int sysLeft = insetsState[2];
			int sysRight = insetsState[3];
			int bottomOffset = Math.max(insetsState[1], insetsState[4]);
			
			int headerH = (layoutHeader != null && layoutHeader.getHeight() > 0)
			? layoutHeader.getHeight()
			: Math.round(dp.apply(60f)) + sysTop;
			
			if (contentContainer != null) {
				int targetTop = headerH + Math.round(dp.apply(4f));
				int targetBottom = baseContentPadB + bottomOffset;
				int targetLeft = baseContentPadL + sysLeft;
				int targetRight = baseContentPadR + sysRight;
				if (contentContainer.getPaddingTop() != targetTop
				|| contentContainer.getPaddingBottom() != targetBottom
				|| contentContainer.getPaddingLeft() != targetLeft
				|| contentContainer.getPaddingRight() != targetRight) {
					contentContainer.setPadding(targetLeft, targetTop, targetRight, targetBottom);
				}
			}
			
			if (viewTopFade != null) {
				int targetTopFadeH = headerH + Math.round(dp.apply(20f));
				android.view.ViewGroup.LayoutParams lp = viewTopFade.getLayoutParams();
				if (lp != null && lp.height != targetTopFadeH) {
					lp.height = targetTopFadeH;
					viewTopFade.setLayoutParams(lp);
				}
			}
			
			if (viewBottomFade != null) {
				int targetBottomFadeH = Math.max(Math.round(dp.apply(74f)), bottomOffset + Math.round(dp.apply(78f)));
				android.view.ViewGroup.LayoutParams lp = viewBottomFade.getLayoutParams();
				if (lp != null && lp.height != targetBottomFadeH) {
					lp.height = targetBottomFadeH;
					viewBottomFade.setLayoutParams(lp);
				}
			}
			
			updateScrollEffects.run();
		};
		
		final android.view.View insetTarget = rootLayout != null ? rootLayout : getWindow().getDecorView();
		androidx.core.view.ViewCompat.setOnApplyWindowInsetsListener(insetTarget, (v, windowInsets) -> {
			androidx.core.graphics.Insets sysInsets = windowInsets.getInsets(
			androidx.core.view.WindowInsetsCompat.Type.systemBars()
			| androidx.core.view.WindowInsetsCompat.Type.displayCutout()
			);
			androidx.core.graphics.Insets imeInsets = windowInsets.getInsets(
			androidx.core.view.WindowInsetsCompat.Type.ime()
			);
			
			insetsState[0] = sysInsets.top;
			insetsState[1] = sysInsets.bottom;
			insetsState[2] = sysInsets.left;
			insetsState[3] = sysInsets.right;
			insetsState[4] = imeInsets.bottom;
			
			int bottomOffset = Math.max(sysInsets.bottom, imeInsets.bottom);
			
			if (layoutHeader != null) {
				layoutHeader.setPadding(
				baseHeaderPadL + sysInsets.left,
				baseHeaderPadT + sysInsets.top,
				baseHeaderPadR + sysInsets.right,
				baseHeaderPadB
				);
			}
			
			android.view.View[] bottomBars = {cardSearchInput, floatingSelectionBar};
			for (android.view.View bar : bottomBars) {
				if (bar != null && bar.getLayoutParams() instanceof android.view.ViewGroup.MarginLayoutParams) {
					android.view.ViewGroup.MarginLayoutParams lp = (android.view.ViewGroup.MarginLayoutParams) bar.getLayoutParams();
					int ml = baseBarMarginL + sysInsets.left;
					int mr = baseBarMarginR + sysInsets.right;
					int mb = baseBarMarginB + bottomOffset;
					if (lp.leftMargin != ml || lp.rightMargin != mr || lp.bottomMargin != mb) {
						lp.leftMargin = ml;
						lp.rightMargin = mr;
						lp.bottomMargin = mb;
						bar.setLayoutParams(lp);
					}
				}
			}
			
			applyScrollAndFadeMetrics.run();
			if (layoutHeader != null) layoutHeader.post(applyScrollAndFadeMetrics);
			return windowInsets;
		});
		
		if (layoutHeader != null) {
			layoutHeader.addOnLayoutChangeListener((v, left, top, right, bottom, oldLeft, oldTop, oldRight, oldBottom) -> {
				if (left != oldLeft || top != oldTop || right != oldRight || bottom != oldBottom) {
					applyScrollAndFadeMetrics.run();
				}
			});
		}
		if (contentContainer != null) {
			contentContainer.addOnLayoutChangeListener((v, left, top, right, bottom, oldLeft, oldTop, oldRight, oldBottom) -> {
				if (top != oldTop || bottom != oldBottom) {
					updateScrollEffects.run();
				}
			});
		}
		if (vscroll2 != null) {
			vscroll2.getViewTreeObserver().addOnScrollChangedListener(updateScrollEffects::run);
			vscroll2.post(updateScrollEffects);
		}
		androidx.core.view.ViewCompat.requestApplyInsets(insetTarget);
		applyScrollAndFadeMetrics.run();
		
		// --- Vector Action Icons ---
		final int iconPx = Math.max(24, Math.round(dp.apply(24f)));
		final float scaleUnit = iconPx / 24f;
		final java.util.function.BiConsumer<android.graphics.Canvas, android.graphics.Paint> closeDraw = (c, p) -> {
			c.drawLine(6 * scaleUnit, 6 * scaleUnit, 18 * scaleUnit, 18 * scaleUnit, p);
			c.drawLine(18 * scaleUnit, 6 * scaleUnit, 6 * scaleUnit, 18 * scaleUnit, p);
		};
		final java.util.function.BiConsumer<android.graphics.Canvas, android.graphics.Paint> selectAllDraw = (c, p) -> {
			android.graphics.Path path = new android.graphics.Path();
			path.moveTo(3 * scaleUnit, 12.5f * scaleUnit);
			path.lineTo(7.5f * scaleUnit, 17 * scaleUnit);
			path.lineTo(16 * scaleUnit, 7.5f * scaleUnit);
			path.moveTo(11.5f * scaleUnit, 17 * scaleUnit);
			path.lineTo(20.5f * scaleUnit, 7.5f * scaleUnit);
			c.drawPath(path, p);
		};
		final java.util.function.BiConsumer<android.graphics.Canvas, android.graphics.Paint> trashDraw = (c, p) -> {
			c.drawLine(3 * scaleUnit, 6 * scaleUnit, 21 * scaleUnit, 6 * scaleUnit, p);
			android.graphics.Path path = new android.graphics.Path();
			path.moveTo(8 * scaleUnit, 6 * scaleUnit);
			path.lineTo(8 * scaleUnit, 4 * scaleUnit);
			path.lineTo(16 * scaleUnit, 4 * scaleUnit);
			path.lineTo(16 * scaleUnit, 6 * scaleUnit);
			path.moveTo(6 * scaleUnit, 6 * scaleUnit);
			path.lineTo(7 * scaleUnit, 20 * scaleUnit);
			path.lineTo(17 * scaleUnit, 20 * scaleUnit);
			path.lineTo(18 * scaleUnit, 6 * scaleUnit);
			c.drawPath(path, p);
			c.drawLine(10 * scaleUnit, 10 * scaleUnit, 10 * scaleUnit, 16 * scaleUnit, p);
			c.drawLine(14 * scaleUnit, 10 * scaleUnit, 14 * scaleUnit, 16 * scaleUnit, p);
		};
		
		final java.util.function.BiFunction<Float, java.util.function.BiConsumer<android.graphics.Canvas, android.graphics.Paint>, android.graphics.Bitmap> makeVecIcon =
		(strokeDp, drawer) -> {
			android.graphics.Bitmap bmp = android.graphics.Bitmap.createBitmap(iconPx, iconPx, android.graphics.Bitmap.Config.ARGB_8888);
			android.graphics.Canvas c = new android.graphics.Canvas(bmp);
			android.graphics.Paint p = new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG);
			p.setColor(android.graphics.Color.WHITE);
			p.setStyle(android.graphics.Paint.Style.STROKE);
			p.setStrokeWidth(strokeDp * density);
			p.setStrokeCap(android.graphics.Paint.Cap.ROUND);
			p.setStrokeJoin(android.graphics.Paint.Join.ROUND);
			drawer.accept(c, p);
			return bmp;
		};
		
		final android.graphics.Bitmap bmpClose = makeVecIcon.apply(2.2f, closeDraw);
		final android.graphics.Bitmap bmpSelectAll = makeVecIcon.apply(2.1f, selectAllDraw);
		final android.graphics.Bitmap bmpTrash = makeVecIcon.apply(2.0f, trashDraw);
		
		if (btnClearSearch != null) {
			btnClearSearch.setImageBitmap(bmpClose);
			androidx.core.widget.ImageViewCompat.setImageTintList(btnClearSearch, android.content.res.ColorStateList.valueOf(textPrimary));
		}
		if (imgFloatClose != null) {
			imgFloatClose.setImageBitmap(bmpClose);
			androidx.core.widget.ImageViewCompat.setImageTintList(imgFloatClose, android.content.res.ColorStateList.valueOf(textPrimary));
		}
		if (imgFloatSelectAll != null) {
			imgFloatSelectAll.setImageBitmap(bmpSelectAll);
			androidx.core.widget.ImageViewCompat.setImageTintList(imgFloatSelectAll, android.content.res.ColorStateList.valueOf(textPrimary));
		}
		if (imgFloatDelete != null) {
			imgFloatDelete.setImageBitmap(bmpTrash);
			androidx.core.widget.ImageViewCompat.setImageTintList(imgFloatDelete, android.content.res.ColorStateList.valueOf(dangerColor));
		}
		
		// --- Selection Bars State & Animation ---
		final boolean[] isSelectionMode = {false};
		final boolean[] lastSelectionBarShown = {false};
		final boolean[] lastAllSelected = {false};
		final java.util.HashSet<String> selectedKeys = new java.util.HashSet<>();
		
		final java.util.function.Consumer<Boolean> animateFloatingBars = showSelection -> {
			if (tvFloatSelectedCount != null) {
				tvFloatSelectedCount.setText(selectedKeys.size() + " Selected");
			}
			boolean allSelected = list_music != null && !list_music.isEmpty() && selectedKeys.size() >= list_music.size();
			if (allSelected != lastAllSelected[0]) {
				lastAllSelected[0] = allSelected;
				if (selectAllBgDrawable[0] != null) {
					selectAllBgDrawable[0].setColor(allSelected ? accentBadgeBg : neutralBadgeBg);
				}
				if (imgFloatSelectAll != null) {
					androidx.core.widget.ImageViewCompat.setImageTintList(
					imgFloatSelectAll,
					android.content.res.ColorStateList.valueOf(allSelected ? primaryColor : textPrimary)
					);
				}
			}
			
			if (showSelection == lastSelectionBarShown[0]) return;
			lastSelectionBarShown[0] = showSelection;
			
			if (showSelection) {
				try {
					android.view.inputmethod.InputMethodManager imm =
					(android.view.inputmethod.InputMethodManager) getSystemService(android.content.Context.INPUT_METHOD_SERVICE);
					if (imm != null && etSearchQuery != null) {
						imm.hideSoftInputFromWindow(etSearchQuery.getWindowToken(), 0);
						etSearchQuery.clearFocus();
					}
				} catch (Exception ignored) {}
				
				if (cardSearchInput != null) {
					cardSearchInput.animate().cancel();
					cardSearchInput.animate()
					.alpha(0f)
					.translationY(dp.apply(14f))
					.setDuration(140L)
					.withEndAction(() -> {
						if (lastSelectionBarShown[0]) {
							cardSearchInput.setVisibility(android.view.View.GONE);
						}
					})
					.start();
				}
				if (floatingSelectionBar != null) {
					floatingSelectionBar.animate().cancel();
					floatingSelectionBar.setAlpha(0f);
					floatingSelectionBar.setTranslationY(dp.apply(14f));
					floatingSelectionBar.setVisibility(android.view.View.VISIBLE);
					floatingSelectionBar.animate()
					.alpha(1f)
					.translationY(0f)
					.setDuration(190L)
					.setInterpolator(new android.view.animation.DecelerateInterpolator())
					.start();
				}
			} else {
				if (floatingSelectionBar != null) {
					floatingSelectionBar.animate().cancel();
					floatingSelectionBar.animate()
					.alpha(0f)
					.translationY(dp.apply(14f))
					.setDuration(140L)
					.withEndAction(() -> {
						if (!lastSelectionBarShown[0]) {
							floatingSelectionBar.setVisibility(android.view.View.GONE);
						}
					})
					.start();
				}
				if (cardSearchInput != null) {
					cardSearchInput.animate().cancel();
					cardSearchInput.setAlpha(0f);
					cardSearchInput.setTranslationY(dp.apply(14f));
					cardSearchInput.setVisibility(android.view.View.VISIBLE);
					cardSearchInput.animate()
					.alpha(1f)
					.translationY(0f)
					.setDuration(190L)
					.setInterpolator(new android.view.animation.DecelerateInterpolator())
					.start();
				}
			}
		};
		
		// --- Music List Logic ---
		final java.util.function.Function<java.util.HashMap<String, Object>, String> getSongKey = song -> {
			if (song == null) return "";
			Object uriObj = song.get("media_uri");
			if (uriObj != null && !uriObj.toString().trim().isEmpty()) return uriObj.toString().trim();
			Object pathObj = song.get("path");
			return pathObj != null ? pathObj.toString().trim() : "";
		};
		
		final android.util.TypedValue localRippleValue = new android.util.TypedValue();
		getTheme().resolveAttribute(android.R.attr.selectableItemBackground, localRippleValue, true);
		final int rippleResId = localRippleValue.resourceId;
		final int rowSelectedFill = androidx.core.graphics.ColorUtils.setAlphaComponent(primaryColor, isLight ? 26 : 36);
		
		final android.content.res.ColorStateList checkBoxTint = new android.content.res.ColorStateList(
		new int[][]{new int[]{android.R.attr.state_checked}, new int[]{-android.R.attr.state_checked}},
		new int[]{primaryColor, textSecondary}
		);
		
		final java.util.ArrayList<java.util.HashMap<String, Object>> sourceSongs = new java.util.ArrayList<>();
		final java.util.ArrayList<java.util.HashMap<String, Object>> baseSongs = nox.sound.pdv.MusicCache.getSongs(this);
		if (baseSongs != null) {
			sourceSongs.addAll(baseSongs);
		}
		
		final String[] sectionMode = {"ALL"};
		final int[] lastAnimatedPos = {-1};
		final long[] modeSwitchToken = {0L};
		
		final android.os.Handler playHandler = new android.os.Handler(android.os.Looper.getMainLooper());
		final int[] playGen = {0};
		
		final java.util.function.BiConsumer<Integer, java.util.ArrayList<java.util.HashMap<String, Object>>> startInstantQueue =
		(startIdx, queueSource) -> {
			if (queueSource == null || queueSource.isEmpty()) return;
			int safeIdx = (startIdx == null || startIdx < 0 || startIdx >= queueSource.size()) ? 0 : startIdx;
			
			java.util.ArrayList<java.util.HashMap<String, Object>> fullQueue = new java.util.ArrayList<>(queueSource);
			java.util.HashMap<String, Object> selectedSong = fullQueue.get(safeIdx);
			if (selectedSong == null) return;
			
			final int currentGen = ++playGen[0];
			
			java.util.ArrayList<java.util.HashMap<String, Object>> instantQueue = new java.util.ArrayList<>(1);
			instantQueue.add(selectedSong);
			nox.sound.pdv.MusicService.songList = instantQueue;
			nox.sound.pdv.MusicService.currentIndex = 0;
			nox.sound.pdv.MusicService.lastSavedPosition = 0;
			
			android.content.Intent playIntent = new android.content.Intent(this, nox.sound.pdv.MusicService.class);
			playIntent.setAction("ACTION_PLAY");
			playIntent.putExtra("index", 0);
			androidx.core.content.ContextCompat.startForegroundService(this, playIntent);
			
			if (fullQueue.size() > 1) {
				playHandler.postDelayed(() -> {
					if (currentGen == playGen[0]
					&& nox.sound.pdv.MusicService.songList != null
					&& nox.sound.pdv.MusicService.songList.size() == 1
					&& nox.sound.pdv.MusicService.songList.get(0) == selectedSong) {
						nox.sound.pdv.MusicService.songList = fullQueue;
						nox.sound.pdv.MusicService.currentIndex = safeIdx;
					}
				}, 350L);
			}
		};
		
		final androidx.recyclerview.widget.RecyclerView.Adapter<androidx.recyclerview.widget.RecyclerView.ViewHolder> localAdapter =
		new androidx.recyclerview.widget.RecyclerView.Adapter<androidx.recyclerview.widget.RecyclerView.ViewHolder>() {
			@Override
			public androidx.recyclerview.widget.RecyclerView.ViewHolder onCreateViewHolder(android.view.ViewGroup parent, int viewType) {
				android.view.View itemView = android.view.LayoutInflater.from(parent.getContext())
				.inflate(R.layout.music, parent, false);
				nox.sound.pdv.SongViewHolder vh = new nox.sound.pdv.SongViewHolder(itemView);
				itemView.setTag(vh);
				
				android.view.ViewGroup rowContainer = null;
				if (vh.linearm instanceof android.view.ViewGroup) {
					rowContainer = (android.view.ViewGroup) vh.linearm;
				} else if (itemView instanceof android.view.ViewGroup) {
					rowContainer = (android.view.ViewGroup) itemView;
				}
				
				if (rowContainer != null) {
					android.widget.CheckBox cbSelect = new android.widget.CheckBox(parent.getContext());
					androidx.core.widget.CompoundButtonCompat.setButtonTintList(cbSelect, checkBoxTint);
					cbSelect.setVisibility(android.view.View.GONE);
					
					if (rowContainer instanceof android.widget.LinearLayout
					&& ((android.widget.LinearLayout) rowContainer).getOrientation() == android.widget.LinearLayout.HORIZONTAL) {
						if (vh.title != null) {
							android.view.View textCol = vh.title;
							while (textCol.getParent() instanceof android.view.View && textCol.getParent() != rowContainer) {
								textCol = (android.view.View) textCol.getParent();
							}
							if (textCol.getParent() == rowContainer
							&& textCol.getLayoutParams() instanceof android.widget.LinearLayout.LayoutParams) {
								android.widget.LinearLayout.LayoutParams textColLp =
								(android.widget.LinearLayout.LayoutParams) textCol.getLayoutParams();
								if (textColLp.weight <= 0f) {
									textColLp.width = 0;
									textColLp.weight = 1.0f;
									textCol.setLayoutParams(textColLp);
								}
							}
						}
						android.widget.LinearLayout.LayoutParams cbLp = new android.widget.LinearLayout.LayoutParams(
						android.widget.LinearLayout.LayoutParams.WRAP_CONTENT,
						android.widget.LinearLayout.LayoutParams.WRAP_CONTENT
						);
						cbLp.gravity = android.view.Gravity.CENTER_VERTICAL;
						cbLp.setMarginStart(Math.round(8 * density));
						cbSelect.setLayoutParams(cbLp);
					} else if (rowContainer instanceof android.widget.RelativeLayout) {
						android.widget.RelativeLayout.LayoutParams rLp = new android.widget.RelativeLayout.LayoutParams(
						android.widget.RelativeLayout.LayoutParams.WRAP_CONTENT,
						android.widget.RelativeLayout.LayoutParams.WRAP_CONTENT
						);
						rLp.addRule(android.widget.RelativeLayout.ALIGN_PARENT_END);
						rLp.addRule(android.widget.RelativeLayout.CENTER_VERTICAL);
						rLp.setMarginEnd(Math.round(12 * density));
						cbSelect.setLayoutParams(rLp);
					} else if (rowContainer instanceof android.widget.FrameLayout) {
						android.widget.FrameLayout.LayoutParams fLp = new android.widget.FrameLayout.LayoutParams(
						android.widget.FrameLayout.LayoutParams.WRAP_CONTENT,
						android.widget.FrameLayout.LayoutParams.WRAP_CONTENT
						);
						fLp.gravity = android.view.Gravity.CENTER_VERTICAL | android.view.Gravity.END;
						fLp.setMarginEnd(Math.round(12 * density));
						cbSelect.setLayoutParams(fLp);
					}
					
					rowContainer.addView(cbSelect);
					itemView.setTag(R.id.floatingSelectionBar, cbSelect);
				}
				
				return new androidx.recyclerview.widget.RecyclerView.ViewHolder(itemView) {};
			}
			
			@Override
			public void onBindViewHolder(androidx.recyclerview.widget.RecyclerView.ViewHolder holder, int position) {
				if (list_music == null || position < 0 || position >= list_music.size()) return;
				java.util.HashMap<String, Object> map = list_music.get(position);
				if (map == null) return;
				
				nox.sound.pdv.SongViewHolder svh = (nox.sound.pdv.SongViewHolder) holder.itemView.getTag();
				if (svh == null) {
					svh = new nox.sound.pdv.SongViewHolder(holder.itemView);
					holder.itemView.setTag(svh);
				}
				
				final String key = getSongKey.apply(map);
				final boolean isSelected = isSelectionMode[0] && !key.isEmpty() && selectedKeys.contains(key);
				
				String title = map.get("title") != null ? String.valueOf(map.get("title")) : "Unknown Track";
				String artist = map.get("artist") != null ? String.valueOf(map.get("artist")) : "Unknown Artist";
				
				if (svh.title != null) {
					svh.title.setText(title);
					svh.title.setTextColor(isSelected ? primaryColor : textPrimary);
				}
				if (svh.art != null) svh.art.setText(artist);
				
				long albumId = 0L;
				if (map.get("album_id") != null) {
					try {
						albumId = Long.parseLong(String.valueOf(map.get("album_id")).trim());
					} catch (Exception ignored) {}
				}
				
				if (svh.img_music != null) {
					nox.sound.pdv.ImageLoader.loadAlbumArt(
					holder.itemView.getContext(),
					albumId,
					svh.img_music,
					R.drawable.default_music_image
					);
				}
				
				holder.itemView.animate().cancel();
				if (position > lastAnimatedPos[0] && position < 18) {
					lastAnimatedPos[0] = position;
					holder.itemView.setAlpha(0f);
					holder.itemView.setTranslationY(18f * density);
					long delay = Math.min(position * 22L, 180L);
					holder.itemView.animate()
					.alpha(1f)
					.translationY(0f)
					.setStartDelay(delay)
					.setDuration(240L)
					.setInterpolator(new android.view.animation.DecelerateInterpolator())
					.start();
				} else {
					holder.itemView.setAlpha(1f);
					holder.itemView.setTranslationY(0f);
				}
				
				android.view.View clickTarget = svh.linearm != null ? svh.linearm : holder.itemView;
				if (isSelected) {
					clickTarget.setBackgroundColor(rowSelectedFill);
				} else if (rippleResId != 0) {
					clickTarget.setBackgroundResource(rippleResId);
				}
				
				final int clickedPos = position;
				final Runnable toggleSelection = () -> {
					if (key.isEmpty()) return;
					boolean wasSelectionMode = isSelectionMode[0];
					if (!selectedKeys.remove(key)) {
						selectedKeys.add(key);
					}
					isSelectionMode[0] = !selectedKeys.isEmpty();
					animateFloatingBars.accept(isSelectionMode[0]);
					if (wasSelectionMode != isSelectionMode[0]) {
						notifyDataSetChanged();
					} else {
						notifyItemChanged(clickedPos);
					}
				};
				
				Object cbTag = holder.itemView.getTag(R.id.floatingSelectionBar);
				if (cbTag instanceof android.widget.CheckBox) {
					android.widget.CheckBox cbSelect = (android.widget.CheckBox) cbTag;
					cbSelect.setVisibility(isSelectionMode[0] ? android.view.View.VISIBLE : android.view.View.GONE);
					cbSelect.setChecked(isSelected);
					cbSelect.setOnClickListener(vBox -> toggleSelection.run());
				}
				
				clickTarget.setOnLongClickListener(v -> {
					if (key.isEmpty()) return true;
					if (!isSelectionMode[0]) {
						isSelectionMode[0] = true;
						selectedKeys.clear();
						selectedKeys.add(key);
						animateFloatingBars.accept(true);
						notifyDataSetChanged();
					} else {
						toggleSelection.run();
					}
					return true;
				});
				
				clickTarget.setOnClickListener(v -> {
					if (isSelectionMode[0]) {
						toggleSelection.run();
						return;
					}
					startInstantQueue.accept(clickedPos, list_music);
				});
			}
			
			@Override
			public int getItemCount() {
				return list_music != null ? list_music.size() : 0;
			}
		};
		
		if (recyclerview1 != null) {
			recyclerview1.setLayoutManager(new androidx.recyclerview.widget.LinearLayoutManager(this));
			if (recyclerview1.getItemAnimator() instanceof androidx.recyclerview.widget.SimpleItemAnimator) {
				((androidx.recyclerview.widget.SimpleItemAnimator) recyclerview1.getItemAnimator()).setSupportsChangeAnimations(false);
			}
			recyclerview1.setAdapter(localAdapter);
		}
		
		final Runnable syncSelectionBars = () -> {
			if (selectedKeys.isEmpty()) isSelectionMode[0] = false;
			animateFloatingBars.accept(isSelectionMode[0]);
		};
		
		final Runnable exitLocalSelection = () -> {
			isSelectionMode[0] = false;
			selectedKeys.clear();
			syncSelectionBars.run();
			localAdapter.notifyDataSetChanged();
		};
		
		if (btnFloatClose != null) {
			btnFloatClose.setOnClickListener(v -> exitLocalSelection.run());
		}
		
		if (btnFloatSelectAll != null) {
			btnFloatSelectAll.setOnClickListener(v -> {
				if (list_music == null || list_music.isEmpty()) return;
				if (selectedKeys.size() >= list_music.size()) {
					exitLocalSelection.run();
				} else {
					selectedKeys.clear();
					for (java.util.HashMap<String, Object> m : list_music) {
						String songKey = getSongKey.apply(m);
						if (!songKey.isEmpty()) selectedKeys.add(songKey);
					}
					syncSelectionBars.run();
					localAdapter.notifyDataSetChanged();
				}
			});
		}
		
		final java.util.function.BiConsumer<Integer, Boolean> applyChipState = (idx, selected) -> {
			android.widget.TextView chip = chips[idx];
			if (chip == null) return;
			if (chipContentDrawables[idx] != null) {
				chipContentDrawables[idx].setColor(selected ? primaryColor : surfaceSegment);
			}
			chip.setTextColor(selected ? onPrimaryColor : textSecondary);
		};
		
		final Runnable updateChipsUi = () -> {
			applyChipState.accept(0, "ALL".equals(sectionMode[0]));
			applyChipState.accept(1, "ARTISTS".equals(sectionMode[0]));
			applyChipState.accept(2, "RECENT".equals(sectionMode[0]));
		};
		
		final java.util.Comparator<java.util.HashMap<String, Object>> byTitleAsc = (a, b) -> {
			String ta = a.get("title") != null ? String.valueOf(a.get("title")).trim() : "";
			String tb = b.get("title") != null ? String.valueOf(b.get("title")).trim() : "";
			return ta.compareToIgnoreCase(tb);
		};
		
		final java.util.Comparator<java.util.HashMap<String, Object>> byArtistThenTitle = (a, b) -> {
			String aa = a.get("artist") != null ? String.valueOf(a.get("artist")).trim() : "";
			String bb = b.get("artist") != null ? String.valueOf(b.get("artist")).trim() : "";
			int cmp = aa.compareToIgnoreCase(bb);
			return cmp != 0 ? cmp : byTitleAsc.compare(a, b);
		};
		
		final java.util.function.BooleanSupplier hasAudioPermission = () -> {
			String audioPermission = android.os.Build.VERSION.SDK_INT >= 33
			? "android.permission.READ_MEDIA_AUDIO"
			: "android.permission.READ_EXTERNAL_STORAGE";
			return androidx.core.content.ContextCompat.checkSelfPermission(hostActivity, audioPermission)
			== android.content.pm.PackageManager.PERMISSION_GRANTED;
		};
		
		final Runnable applyFiltersAndSort = () -> {
			String query = (etSearchQuery != null && etSearchQuery.getText() != null)
			? etSearchQuery.getText().toString().trim().toLowerCase(java.util.Locale.ROOT)
			: "";
			
			java.util.ArrayList<java.util.HashMap<String, Object>> filtered = new java.util.ArrayList<>();
			for (java.util.HashMap<String, Object> song : sourceSongs) {
				if (song == null) continue;
				if (!query.isEmpty()) {
					String title = song.get("title") != null ? String.valueOf(song.get("title")).toLowerCase(java.util.Locale.ROOT) : "";
					String artist = song.get("artist") != null ? String.valueOf(song.get("artist")).toLowerCase(java.util.Locale.ROOT) : "";
					if (!title.contains(query) && !artist.contains(query)) continue;
				}
				filtered.add(song);
			}
			
			if ("RECENT".equals(sectionMode[0])) {
				java.util.Collections.reverse(filtered);
			} else if ("ARTISTS".equals(sectionMode[0])) {
				java.util.Collections.sort(filtered, byArtistThenTitle);
			} else {
				java.util.Collections.sort(filtered, byTitleAsc);
			}
			
			list_music.clear();
			list_music.addAll(filtered);
			
			if (tvTracksCount != null) tvTracksCount.setText(list_music.size() + " tracks");
			
			boolean hasPerm = hasAudioPermission.getAsBoolean();
			boolean isEmpty = list_music.isEmpty();
			if (noMusicFoundLayout != null) noMusicFoundLayout.setVisibility(isEmpty ? android.view.View.VISIBLE : android.view.View.GONE);
			if (recyclerview1 != null) recyclerview1.setVisibility(isEmpty ? android.view.View.GONE : android.view.View.VISIBLE);
			
			if (isEmpty) {
				if (!hasPerm) {
					if (tvNoMusicTitle != null) tvNoMusicTitle.setText("Audio permission required");
					if (tvNoMusicDesc != null) tvNoMusicDesc.setText("Tap here to allow access to your local music.");
				} else if (sourceSongs.isEmpty()) {
					if (tvNoMusicTitle != null) tvNoMusicTitle.setText("No music found");
					if (tvNoMusicDesc != null) tvNoMusicDesc.setText("No audio files were found on your device. Tap to rescan.");
				} else {
					if (tvNoMusicTitle != null) tvNoMusicTitle.setText("No matching tracks");
					if (tvNoMusicDesc != null) tvNoMusicDesc.setText("Try another search term or tap to clear.");
				}
			}
			
			lastAnimatedPos[0] = -1;
			localAdapter.notifyDataSetChanged();
			updateChipsUi.run();
			
			if (recyclerview1 != null && !isEmpty) {
				modeSwitchToken[0]++;
				final long currentToken = modeSwitchToken[0];
				recyclerview1.setAlpha(0.75f);
				recyclerview1.setTranslationY(8f * density);
				recyclerview1.animate().alpha(1f).translationY(0f)
				.setDuration(190L).setInterpolator(new android.view.animation.DecelerateInterpolator())
				.withEndAction(() -> {
					if (currentToken == modeSwitchToken[0]) {
						recyclerview1.setAlpha(1f);
						recyclerview1.setTranslationY(0f);
					}
				}).start();
			}
			
			if (vscroll2 != null) vscroll2.post(updateScrollEffects);
		};
		
		final Runnable reloadLocalSongsFromDisk = () -> {
			java.util.ArrayList<java.util.HashMap<String, Object>> refreshed = nox.sound.pdv.MusicCache.reloadLocalSongs(this);
			sourceSongs.clear();
			if (refreshed != null) sourceSongs.addAll(refreshed);
			exitLocalSelection.run();
			applyFiltersAndSort.run();
		};
		
		nox.sound.pdv.MusicCache.registerLocalReloadCallback(this, reloadLocalSongsFromDisk);
		
		if (btnFloatDelete != null) {
			btnFloatDelete.setOnClickListener(v -> {
				if (!isSelectionMode[0] || selectedKeys.isEmpty()) return;
				java.util.ArrayList<java.util.HashMap<String, Object>> targets = new java.util.ArrayList<>();
				for (java.util.HashMap<String, Object> item : sourceSongs) {
					String songKey = getSongKey.apply(item);
					if (!songKey.isEmpty() && selectedKeys.contains(songKey)) targets.add(item);
				}
				if (!targets.isEmpty()) {
					nox.sound.pdv.MusicCache.deleteLocalSongsBatch(this, targets, reloadLocalSongsFromDisk);
				}
			});
		}
		
		applyFiltersAndSort.run();
		
		final java.util.function.BiConsumer<android.widget.TextView, String> bindModeChip = (chip, mode) -> {
			if (chip != null) {
				chip.setOnClickListener(v -> {
					if (!mode.equals(sectionMode[0])) {
						sectionMode[0] = mode;
						applyFiltersAndSort.run();
					}
				});
			}
		};
		bindModeChip.accept(chipAll, "ALL");
		bindModeChip.accept(chipArtists, "ARTISTS");
		bindModeChip.accept(chipRecent, "RECENT");
		
		if (noMusicFoundLayout != null) {
			noMusicFoundLayout.setOnClickListener(v -> {
				if (!hasAudioPermission.getAsBoolean()) {
					nox.sound.pdv.CustomPermissionHandler.requestFromButton(hostActivity);
					return;
				}
				if (sourceSongs.isEmpty()) {
					reloadLocalSongsFromDisk.run();
				} else if (etSearchQuery != null && etSearchQuery.getText() != null && etSearchQuery.getText().length() > 0) {
					etSearchQuery.setText("");
				} else {
					reloadLocalSongsFromDisk.run();
				}
			});
		}
		
		if (etSearchQuery != null) {
			etSearchQuery.addTextChangedListener(new android.text.TextWatcher() {
				@Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
				@Override public void afterTextChanged(android.text.Editable s) {}
				
				@Override
				public void onTextChanged(CharSequence s, int start, int before, int count) {
					if (btnClearSearch != null) {
						btnClearSearch.setVisibility((s != null && s.length() > 0) ? android.view.View.VISIBLE : android.view.View.GONE);
					}
					applyFiltersAndSort.run();
				}
			});
			if (btnClearSearch != null) btnClearSearch.setOnClickListener(v -> etSearchQuery.setText(""));
		}
		
		final android.view.View.OnClickListener handleBackOrExitSelection = v -> {
			if (isSelectionMode[0]) {
				exitLocalSelection.run();
			} else if (!hostActivity.isFinishing() && !hostActivity.isDestroyed()) {
				if (hostActivity instanceof androidx.activity.ComponentActivity) {
					((androidx.activity.ComponentActivity) hostActivity).getOnBackPressedDispatcher().onBackPressed();
				} else {
					hostActivity.finish();
				}
			}
		};
		if (cardBack != null) {
			cardBack.setOnClickListener(handleBackOrExitSelection);
		} else if (btnBack != null) {
			btnBack.setOnClickListener(handleBackOrExitSelection);
		}
		
	}
	
	@Override
	protected void onActivityResult(int _requestCode, int _resultCode, Intent _data) {
		super.onActivityResult(_requestCode, _resultCode, _data);
		nox.sound.pdv.MusicCache.handleLocalDeleteActivityResult(this, _requestCode, _resultCode);
		
		switch (_requestCode) {
			
			default:
			break;
		}
	}
	
	public class Recyclerview1Adapter extends RecyclerView.Adapter<Recyclerview1Adapter.ViewHolder> {
		
		ArrayList<HashMap<String, Object>> _data;
		
		public Recyclerview1Adapter(ArrayList<HashMap<String, Object>> _arr) {
			_data = _arr;
		}
		
		@Override
		public ViewHolder onCreateViewHolder(ViewGroup parent, int viewType) {
			LayoutInflater _inflater = getLayoutInflater();
			View _v = _inflater.inflate(R.layout.music, null);
			RecyclerView.LayoutParams _lp = new RecyclerView.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
			_v.setLayoutParams(_lp);
			return new ViewHolder(_v);
		}
		
		@Override
		public void onBindViewHolder(ViewHolder _holder, final int _position) {
			View _view = _holder.itemView;
			MusicBinding binding = MusicBinding.bind(_view);
		}
		
		@Override
		public int getItemCount() {
			return _data.size();
		}
		
		public class ViewHolder extends RecyclerView.ViewHolder {
			public ViewHolder(View v) {
				super(v);
			}
		}
	}
}