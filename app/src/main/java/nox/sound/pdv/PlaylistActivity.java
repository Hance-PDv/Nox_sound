package nox.sound.pdv;

import android.animation.*;
import android.app.*;
import android.content.*;
import android.content.Intent;
import android.content.res.*;
import android.graphics.*;
import android.graphics.drawable.*;
import android.media.*;
import android.net.*;
import android.net.Uri;
import android.os.*;
import android.text.*;
import android.text.style.*;
import android.util.*;
import android.view.*;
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

public class PlaylistActivity extends AppCompatActivity {
	
	private PlaylistBinding binding;
	
	private ArrayList<HashMap<String, Object>> list_song = new ArrayList<>();
	
	private Intent intent = new Intent();
	
	@Override
	protected void onCreate(Bundle _savedInstanceState) {
		super.onCreate(_savedInstanceState);
		binding = PlaylistBinding.inflate(getLayoutInflater());
		setContentView(binding.getRoot());
		initialize(_savedInstanceState);
		initializeLogic();
	}
	
	private void initialize(Bundle _savedInstanceState) {
	}
	
	private void initializeLogic() {
		androidx.core.view.WindowCompat.setDecorFitsSystemWindows(getWindow(), false);
		
		getWindow().setStatusBarColor(android.graphics.Color.TRANSPARENT);
		getWindow().setNavigationBarColor(android.graphics.Color.TRANSPARENT);
		
		if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.Q) {
			getWindow().setStatusBarContrastEnforced(false);
			getWindow().setNavigationBarContrastEnforced(false);
		}
		
		final boolean isDarkTheme = (getResources().getConfiguration().uiMode
		& android.content.res.Configuration.UI_MODE_NIGHT_MASK)
		== android.content.res.Configuration.UI_MODE_NIGHT_YES;
		
		androidx.core.view.WindowInsetsControllerCompat controller =
		androidx.core.view.WindowCompat.getInsetsController(getWindow(), getWindow().getDecorView());
		
		if (controller != null) {
			controller.setAppearanceLightStatusBars(!isDarkTheme);
			controller.setAppearanceLightNavigationBars(!isDarkTheme);
		}
		
		final android.content.Context ctx = PlaylistActivity.this;
		final float density = getResources().getDisplayMetrics().density;
		
		final android.widget.LinearLayout rootMainLayout = findViewById(R.id.root_layout);
		final androidx.core.widget.NestedScrollView vscroll4 = findViewById(R.id.vscroll4);
		try {
			if (vscroll4 != null) {
				vscroll4.setVerticalFadingEdgeEnabled(true);
				vscroll4.setFadingEdgeLength(Math.round(70 * density));
				nox.sound.pdv.IosBounceHelper.attach(vscroll4);
			}
		} catch (Throwable ignored) {}
		
		final android.widget.LinearLayout linearHeader = findViewById(R.id.linearHeader);
		final android.widget.LinearLayout linear1 = findViewById(R.id.linear1);
		final android.widget.LinearLayout linear20 = findViewById(R.id.linear20);
		final TextView txtPlaylistTitle = findViewById(R.id.txtPlaylistTitle);
		final TextView tvPlaylistTrackCount = findViewById(R.id.tvPlaylistTrackCount);
		final android.widget.FrameLayout cardBack = findViewById(R.id.cardBack);
		final ImageView btnBack = findViewById(R.id.btnBack);
		final android.widget.FrameLayout btnAddSongs = findViewById(R.id.btnAddSongs);
		final android.widget.FrameLayout btnPlayAll = findViewById(R.id.btnPlayAll);
		final android.widget.FrameLayout btnShuffle = findViewById(R.id.btnShuffle);
		final android.widget.LinearLayout containerPlaylistSongs = findViewById(R.id.containerPlaylistSongs);
		
		final ImageView imgPlayAllIcon = findViewById(R.id.imageview7);
		final ImageView imgShuffleIcon = findViewById(R.id.imageview8);
		final ImageView imgAddSongsIcon = findViewById(R.id.imageview2);
		
		final android.widget.LinearLayout floatingSelectionBar = findViewById(R.id.floating_selection_bar);
		final android.widget.FrameLayout btnFloatClose = findViewById(R.id.btn_float_close);
		final ImageView imgFloatClose = findViewById(R.id.img_float_close);
		final TextView tvFloatSelectedCount = findViewById(R.id.tv_float_selected_count);
		final android.widget.FrameLayout btnFloatSelectAll = findViewById(R.id.btn_float_select_all);
		final ImageView imgFloatSelectAll = findViewById(R.id.img_float_select_all);
		final android.widget.FrameLayout btnFloatDelete = findViewById(R.id.btn_float_delete);
		final ImageView imgFloatDelete = findViewById(R.id.img_float_delete);
		
		if (linear20 != null) {
			linear20.setClipChildren(false);
			linear20.setClipToPadding(false);
		}
		
		if (containerPlaylistSongs != null) {
			android.view.ViewGroup.LayoutParams cLp = containerPlaylistSongs.getLayoutParams();
			if (cLp instanceof android.view.ViewGroup.MarginLayoutParams) {
				int edgeOffset = Math.round(16 * density);
				((android.view.ViewGroup.MarginLayoutParams) cLp).setMarginStart(-edgeOffset);
				((android.view.ViewGroup.MarginLayoutParams) cLp).setMarginEnd(-edgeOffset);
				containerPlaylistSongs.setLayoutParams(cLp);
			}
		}
		
		final int bgColor = androidx.core.content.ContextCompat.getColor(ctx, R.color.lumina_bg);
		final int cardBgColor = androidx.core.content.ContextCompat.getColor(ctx, R.color.lumina_card);
		final int strokeColor = androidx.core.content.ContextCompat.getColor(ctx, R.color.lumina_stroke);
		final int titleTextColor = androidx.core.content.ContextCompat.getColor(ctx, R.color.lumina_text_primary);
		final int subtitleTextColor = androidx.core.content.ContextCompat.getColor(ctx, R.color.lumina_text_secondary);
		final int primaryColor = androidx.core.content.ContextCompat.getColor(ctx, R.color.lumina_primary);
		final int onPrimaryColor = androidx.core.content.ContextCompat.getColor(ctx, R.color.lumina_on_primary);
		
		// ==================== استلام اسم القائمة والألوان الثمانية الممررة من المكتبة ====================
		String resolvedPlaylistName = PlaylistManager.getSelectedPlaylistName();
		if ((resolvedPlaylistName == null || resolvedPlaylistName.trim().isEmpty()) && getIntent() != null) {
			String intentName = getIntent().getStringExtra("playlist_name");
			if (intentName != null && !intentName.trim().isEmpty()) {
				resolvedPlaylistName = intentName;
				PlaylistManager.setSelectedPlaylistName(resolvedPlaylistName);
			}
		}
		final String activePlaylistName = resolvedPlaylistName != null ? resolvedPlaylistName : "";
		
		final int[][] discoveryPalettes = new int[][]{
			{0xFF3A1C71, 0xFFD76D77},
			{0xFF0F2027, 0xFF2C5364},
			{0xFF1D4350, 0xFFA43931},
			{0xFF134E5E, 0xFF71B280},
			{0xFF42275A, 0xFF734B6D},
			{0xFF1F1C2C, 0xFF928DAB},
			{0xFF232526, 0xFF414345},
			{0xFF16222A, 0xFF3A6073}
		};
		int fallbackPaletteIdx = Math.abs(activePlaylistName.hashCode()) % discoveryPalettes.length;
		int rawPaletteStart = discoveryPalettes[fallbackPaletteIdx][0];
		int rawPaletteEnd = discoveryPalettes[fallbackPaletteIdx][1];
		if (getIntent() != null && getIntent().hasExtra("palette_start") && getIntent().hasExtra("palette_end")) {
			rawPaletteStart = getIntent().getIntExtra("palette_start", rawPaletteStart);
			rawPaletteEnd = getIntent().getIntExtra("palette_end", rawPaletteEnd);
		}
		final int paletteStart = rawPaletteStart;
		final int paletteEnd = rawPaletteEnd;
		
		final boolean isLightTheme = !isDarkTheme;
		final int selectedRowFillColor = androidx.core.graphics.ColorUtils.setAlphaComponent(primaryColor, isLightTheme ? 26 : 36);
		final int rowRippleColor = androidx.core.graphics.ColorUtils.setAlphaComponent(titleTextColor, isLightTheme ? 36 : 48);
		final int pillFill = isLightTheme ? androidx.core.graphics.ColorUtils.setAlphaComponent(titleTextColor, 16) : 0x22FFFFFF;
		final int pillStroke = isLightTheme ? 0x1A000000 : 0x28FFFFFF;
		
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
		
		if (txtPlaylistTitle != null) {
			txtPlaylistTitle.setTypeface(tfBold, 1);
			txtPlaylistTitle.setTextColor(titleTextColor);
		}
		if (tvPlaylistTrackCount != null) {
			tvPlaylistTrackCount.setTypeface(tfRegular);
			tvPlaylistTrackCount.setTextColor(subtitleTextColor);
		}
		if (tvFloatSelectedCount != null) {
			tvFloatSelectedCount.setTypeface(tfBold);
			tvFloatSelectedCount.setTextColor(titleTextColor);
		}
		
		// ==================== خلفية الفقاعات العلوية بألوان القائمة الممررة ====================
		class HeaderOrbsBackdropDrawable extends android.graphics.drawable.Drawable {
			private final android.graphics.Paint gradPaint = new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG);
			private final android.graphics.Paint orbPaint = new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG);
			private final android.graphics.Paint maskPaint = new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG);
			private final int cStart, cEnd, orbCol1, orbCol2, orbCol3;
			
			HeaderOrbsBackdropDrawable() {
				this.cStart = androidx.core.graphics.ColorUtils.blendARGB(bgColor, paletteStart, isLightTheme ? 0.20f : 0.58f);
				this.cEnd = androidx.core.graphics.ColorUtils.blendARGB(bgColor, paletteEnd, isLightTheme ? 0.22f : 0.52f);
				this.orbCol1 = androidx.core.graphics.ColorUtils.setAlphaComponent(paletteEnd, isLightTheme ? 48 : 74);
				this.orbCol2 = androidx.core.graphics.ColorUtils.setAlphaComponent(paletteStart, isLightTheme ? 38 : 64);
				int shimmerOrb = androidx.core.graphics.ColorUtils.blendARGB(paletteEnd, 0xFFFFFFFF, isLightTheme ? 0.12f : 0.28f);
				this.orbCol3 = androidx.core.graphics.ColorUtils.setAlphaComponent(shimmerOrb, isLightTheme ? 28 : 36);
				orbPaint.setStyle(android.graphics.Paint.Style.FILL);
				maskPaint.setXfermode(new android.graphics.PorterDuffXfermode(android.graphics.PorterDuff.Mode.DST_IN));
			}
			
			@Override
			public void draw(android.graphics.Canvas c) {
				float w = getBounds().width();
				float h = getBounds().height();
				if (w <= 0f || h <= 0f) return;
				
				c.drawColor(bgColor);
				
				float headerBottom = (linearHeader != null && linearHeader.getBottom() > 0)
				? linearHeader.getBottom()
				: (106f * density);
				float bandH = Math.min(h, headerBottom + (46f * density));
				
				int saveCount = c.saveLayer(0f, 0f, w, bandH, null);
				
				gradPaint.setShader(new android.graphics.LinearGradient(
				0f, 0f, w, bandH, cStart, cEnd, android.graphics.Shader.TileMode.CLAMP));
				c.drawRect(0f, 0f, w, bandH, gradPaint);
				
				orbPaint.setColor(orbCol1);
				c.drawCircle(w * 0.88f, bandH * 0.26f, bandH * 0.62f, orbPaint);
				
				orbPaint.setColor(orbCol2);
				c.drawCircle(w * 0.66f, bandH * 0.06f, bandH * 0.38f, orbPaint);
				
				orbPaint.setColor(orbCol3);
				c.drawCircle(w * 0.14f, bandH * 0.22f, bandH * 0.42f, orbPaint);
				
				maskPaint.setShader(new android.graphics.LinearGradient(
				0f, 0f, 0f, bandH,
				new int[]{0xFFFFFFFF, 0xEAFFFFFF, 0x00FFFFFF},
				new float[]{0f, 0.58f, 1f},
				android.graphics.Shader.TileMode.CLAMP));
				c.drawRect(0f, 0f, w, bandH, maskPaint);
				
				c.restoreToCount(saveCount);
			}
			
			@Override public void setAlpha(int alpha) {}
			@Override public void setColorFilter(android.graphics.ColorFilter cf) {}
			@Override public int getOpacity() { return android.graphics.PixelFormat.OPAQUE; }
		}
		
		if (rootMainLayout != null) {
			rootMainLayout.setBackground(new HeaderOrbsBackdropDrawable());
		}
		
		// ==================== زخرفة بطاقات الحالة الفارغة بالفقاعات وألوان القائمة ====================
		class OrbsCardDrawable extends android.graphics.drawable.Drawable {
			private final android.graphics.Paint bgPaint = new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG);
			private final android.graphics.Paint orbPaint = new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG);
			private final android.graphics.Paint strokePaint = new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG);
			private final android.graphics.RectF rect = new android.graphics.RectF();
			private final android.graphics.Path clipPath = new android.graphics.Path();
			private final int cStart, cEnd, orbCol1, orbCol2;
			private final float radius;
			
			OrbsCardDrawable(float radiusPx) {
				this.radius = radiusPx;
				this.cStart = androidx.core.graphics.ColorUtils.blendARGB(cardBgColor, paletteStart, isLightTheme ? 0.14f : 0.34f);
				this.cEnd = androidx.core.graphics.ColorUtils.blendARGB(cardBgColor, paletteEnd, isLightTheme ? 0.10f : 0.24f);
				this.orbCol1 = androidx.core.graphics.ColorUtils.setAlphaComponent(paletteEnd, isLightTheme ? 38 : 56);
				this.orbCol2 = androidx.core.graphics.ColorUtils.setAlphaComponent(paletteStart, isLightTheme ? 28 : 44);
				orbPaint.setStyle(android.graphics.Paint.Style.FILL);
				strokePaint.setStyle(android.graphics.Paint.Style.STROKE);
				strokePaint.setStrokeWidth(Math.max(1f, 1f * density));
				strokePaint.setColor(androidx.core.graphics.ColorUtils.blendARGB(strokeColor, paletteEnd, isLightTheme ? 0.22f : 0.35f));
			}
			
			@Override
			protected void onBoundsChange(android.graphics.Rect bounds) {
				super.onBoundsChange(bounds);
				rect.set(bounds);
				if (bounds.width() > 0 && bounds.height() > 0) {
					bgPaint.setShader(new android.graphics.LinearGradient(
					0f, 0f, bounds.width(), bounds.height(),
					cStart, cEnd, android.graphics.Shader.TileMode.CLAMP));
				}
			}
			
			@Override
			public void draw(android.graphics.Canvas c) {
				float w = getBounds().width();
				float h = getBounds().height();
				if (w <= 0f || h <= 0f) return;
				
				c.drawRoundRect(rect, radius, radius, bgPaint);
				
				c.save();
				clipPath.reset();
				clipPath.addRoundRect(rect, radius, radius, android.graphics.Path.Direction.CW);
				c.clipPath(clipPath);
				
				float minDim = Math.min(w, h);
				orbPaint.setColor(orbCol1);
				c.drawCircle(w * 0.88f, h * 0.20f, minDim * 0.44f, orbPaint);
				orbPaint.setColor(orbCol2);
				c.drawCircle(w * 0.14f, h * 0.85f, minDim * 0.36f, orbPaint);
				c.restore();
				
				float inset = 0.5f * density;
				c.drawRoundRect(new android.graphics.RectF(inset, inset, w - inset, h - inset), radius, radius, strokePaint);
			}
			
			@Override public void setAlpha(int alpha) {}
			@Override public void setColorFilter(android.graphics.ColorFilter cf) {}
			@Override public int getOpacity() { return android.graphics.PixelFormat.TRANSLUCENT; }
		}
		
		// ==================== خلفية الديالوج السفلي بالفقاعات وألوان القائمة ====================
		class SheetOrbsDrawable extends android.graphics.drawable.Drawable {
			private final android.graphics.Paint gradPaint = new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG);
			private final android.graphics.Paint orbPaint = new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG);
			private final android.graphics.Paint maskPaint = new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG);
			private final android.graphics.Paint strokePaint = new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG);
			private final android.graphics.Path sheetPath = new android.graphics.Path();
			private final float[] radii;
			private final int cStart, cEnd, orbCol1, orbCol2;
			
			SheetOrbsDrawable() {
				float r = 28f * density;
				this.radii = new float[]{r, r, r, r, 0f, 0f, 0f, 0f};
				this.cStart = androidx.core.graphics.ColorUtils.blendARGB(bgColor, paletteStart, isLightTheme ? 0.16f : 0.42f);
				this.cEnd = androidx.core.graphics.ColorUtils.blendARGB(bgColor, paletteEnd, isLightTheme ? 0.12f : 0.32f);
				this.orbCol1 = androidx.core.graphics.ColorUtils.setAlphaComponent(paletteEnd, isLightTheme ? 38 : 56);
				this.orbCol2 = androidx.core.graphics.ColorUtils.setAlphaComponent(paletteStart, isLightTheme ? 26 : 44);
				orbPaint.setStyle(android.graphics.Paint.Style.FILL);
				maskPaint.setXfermode(new android.graphics.PorterDuffXfermode(android.graphics.PorterDuff.Mode.DST_IN));
				strokePaint.setStyle(android.graphics.Paint.Style.STROKE);
				strokePaint.setStrokeWidth(Math.max(1f, 1f * density));
				strokePaint.setColor(strokeColor);
			}
			
			@Override
			public void draw(android.graphics.Canvas c) {
				float w = getBounds().width();
				float h = getBounds().height();
				if (w <= 0f || h <= 0f) return;
				
				c.save();
				sheetPath.reset();
				sheetPath.addRoundRect(new android.graphics.RectF(0f, 0f, w, h), radii, android.graphics.Path.Direction.CW);
				c.clipPath(sheetPath);
				
				c.drawColor(bgColor);
				
				float bandH = Math.min(h, 150f * density);
				int saveCount = c.saveLayer(0f, 0f, w, bandH, null);
				
				gradPaint.setShader(new android.graphics.LinearGradient(
				0f, 0f, w, bandH, cStart, cEnd, android.graphics.Shader.TileMode.CLAMP));
				c.drawRect(0f, 0f, w, bandH, gradPaint);
				
				orbPaint.setColor(orbCol1);
				c.drawCircle(w * 0.86f, bandH * 0.28f, bandH * 0.56f, orbPaint);
				
				orbPaint.setColor(orbCol2);
				c.drawCircle(w * 0.16f, bandH * 0.34f, bandH * 0.42f, orbPaint);
				
				maskPaint.setShader(new android.graphics.LinearGradient(
				0f, 0f, 0f, bandH,
				new int[]{0xFFFFFFFF, 0xE0FFFFFF, 0x00FFFFFF},
				new float[]{0f, 0.55f, 1f},
				android.graphics.Shader.TileMode.CLAMP));
				c.drawRect(0f, 0f, w, bandH, maskPaint);
				
				c.restoreToCount(saveCount);
				c.restore();
				
				float inset = 0.5f * density;
				android.graphics.Path borderPath = new android.graphics.Path();
				borderPath.addRoundRect(new android.graphics.RectF(inset, inset, w - inset, h + inset), radii, android.graphics.Path.Direction.CW);
				c.drawPath(borderPath, strokePaint);
			}
			
			@Override public void setAlpha(int alpha) {}
			@Override public void setColorFilter(android.graphics.ColorFilter cf) {}
			@Override public int getOpacity() { return android.graphics.PixelFormat.TRANSLUCENT; }
		}
		
		final java.util.function.BiFunction<Float, Boolean, android.view.ViewOutlineProvider> createOutlineProvider =
		(radiusPx, isCircle) -> new android.view.ViewOutlineProvider() {
			@Override
			public void getOutline(View v, android.graphics.Outline outline) {
				if (isCircle) {
					outline.setOval(0, 0, v.getWidth(), v.getHeight());
				} else {
					outline.setRoundRect(0, 0, v.getWidth(), v.getHeight(), radiusPx);
				}
			}
		};
		
		final android.view.ViewOutlineProvider coverOutlineProvider = createOutlineProvider.apply(11 * density, false);
		final android.view.ViewOutlineProvider pillRoundOutlineProvider = createOutlineProvider.apply(99f * density, false);
		final android.view.ViewOutlineProvider ovalOutlineProvider = createOutlineProvider.apply(99f * density, true);
		
		final java.util.function.BiConsumer<View, Integer> applyStyledButtonDrawable = (view, fillColor) -> {
			if (view == null) return;
			final boolean isCircle = (view == cardBack || view == btnShuffle
			|| view == btnFloatClose || view == btnFloatSelectAll || view == btnFloatDelete);
			final float radiusPx = 99f * density;
			
			android.graphics.drawable.GradientDrawable shape = new android.graphics.drawable.GradientDrawable();
			shape.setShape(isCircle ? android.graphics.drawable.GradientDrawable.OVAL : android.graphics.drawable.GradientDrawable.RECTANGLE);
			if (!isCircle) shape.setCornerRadius(radiusPx);
			shape.setColor(fillColor);
			shape.setStroke(Math.max(1, Math.round(0.8f * density)), pillStroke);
			
			android.graphics.drawable.GradientDrawable mask = new android.graphics.drawable.GradientDrawable();
			mask.setShape(isCircle ? android.graphics.drawable.GradientDrawable.OVAL : android.graphics.drawable.GradientDrawable.RECTANGLE);
			if (!isCircle) mask.setCornerRadius(radiusPx);
			mask.setColor(android.graphics.Color.WHITE);
			
			view.setBackground(new android.graphics.drawable.RippleDrawable(
			android.content.res.ColorStateList.valueOf(rowRippleColor), shape, mask));
			view.setStateListAnimator(null);
			view.setClipToOutline(true);
			view.setOutlineProvider(isCircle ? ovalOutlineProvider : pillRoundOutlineProvider);
		};
		
		final java.util.function.Consumer<View> attachCleanPress = target -> {
			if (target == null) return;
			target.setOnTouchListener((v, event) -> {
				if (!v.isEnabled()) return false;
				int action = event.getActionMasked();
				if (action == android.view.MotionEvent.ACTION_DOWN) {
					v.animate().cancel();
					v.setScaleX(0.95f);
					v.setScaleY(0.95f);
				} else if (action == android.view.MotionEvent.ACTION_UP || action == android.view.MotionEvent.ACTION_CANCEL) {
					v.animate().cancel();
					v.animate().scaleX(1.0f).scaleY(1.0f)
					.setDuration(150L).setInterpolator(new android.view.animation.DecelerateInterpolator()).start();
				}
				return false;
			});
		};
		
		applyStyledButtonDrawable.accept(btnPlayAll, primaryColor);
		applyStyledButtonDrawable.accept(btnAddSongs, primaryColor);
		applyStyledButtonDrawable.accept(btnShuffle, pillFill);
		applyStyledButtonDrawable.accept(cardBack, pillFill);
		applyStyledButtonDrawable.accept(btnFloatClose, pillFill);
		applyStyledButtonDrawable.accept(btnFloatSelectAll, pillFill);
		applyStyledButtonDrawable.accept(btnFloatDelete, pillFill);
		
		final java.util.function.BiConsumer<ImageView, Integer> tintIcon = (iv, col) -> {
			if (iv != null) androidx.core.widget.ImageViewCompat.setImageTintList(iv, android.content.res.ColorStateList.valueOf(col));
		};
		tintIcon.accept(imgPlayAllIcon, onPrimaryColor);
		tintIcon.accept(imgAddSongsIcon, onPrimaryColor);
		tintIcon.accept(imgShuffleIcon, titleTextColor);
		tintIcon.accept(btnBack, titleTextColor);
		
		if (btnPlayAll != null && imgPlayAllIcon != null) {
			btnPlayAll.removeAllViews();
			android.widget.LinearLayout playContent = new android.widget.LinearLayout(ctx);
			playContent.setOrientation(android.widget.LinearLayout.HORIZONTAL);
			playContent.setGravity(android.view.Gravity.CENTER);
			playContent.setLayoutParams(new android.widget.FrameLayout.LayoutParams(
			android.widget.FrameLayout.LayoutParams.MATCH_PARENT,
			android.widget.FrameLayout.LayoutParams.MATCH_PARENT));
			
			imgPlayAllIcon.setPadding(0, 0, 0, 0);
			imgPlayAllIcon.setLayoutParams(new android.widget.LinearLayout.LayoutParams(
			Math.round(20 * density), Math.round(20 * density)));
			playContent.addView(imgPlayAllIcon);
			
			TextView tvPlayLabel = new TextView(ctx);
			tvPlayLabel.setText("Play All");
			tvPlayLabel.setTextSize(14.5f);
			tvPlayLabel.setTypeface(tfBold);
			tvPlayLabel.setTextColor(onPrimaryColor);
			android.widget.LinearLayout.LayoutParams lblLp = new android.widget.LinearLayout.LayoutParams(
			android.widget.LinearLayout.LayoutParams.WRAP_CONTENT,
			android.widget.LinearLayout.LayoutParams.WRAP_CONTENT);
			lblLp.setMarginStart(Math.round(8 * density));
			tvPlayLabel.setLayoutParams(lblLp);
			playContent.addView(tvPlayLabel);
			
			btnPlayAll.addView(playContent);
		}
		
		if (floatingSelectionBar != null) {
			int floatFill = isLightTheme
			? androidx.core.graphics.ColorUtils.blendARGB(0xFFF4F6FA, primaryColor, 0.05f)
			: androidx.core.graphics.ColorUtils.blendARGB(0xFF181D28, primaryColor, 0.09f);
			android.graphics.drawable.GradientDrawable fBg = new android.graphics.drawable.GradientDrawable();
			fBg.setShape(android.graphics.drawable.GradientDrawable.RECTANGLE);
			fBg.setCornerRadius(99f * density);
			fBg.setColor(floatFill);
			fBg.setStroke(Math.max(1, Math.round(0.8f * density)), isLightTheme ? 0x26000000 : 0x30FFFFFF);
			floatingSelectionBar.setBackground(fBg);
			floatingSelectionBar.setElevation(8f * density);
		}
		
		final int iconPx = Math.max(24, Math.round(24 * density));
		final float u = iconPx / 24f;
		java.util.function.BiFunction<Float, java.util.function.BiConsumer<android.graphics.Canvas, android.graphics.Paint>, android.graphics.Bitmap> makeBmp = (strokeDp, drawer) -> {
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
		
		final android.graphics.Bitmap bmpClose = makeBmp.apply(2.2f, (c, p) -> {
			c.drawLine(6 * u, 6 * u, 18 * u, 18 * u, p);
			c.drawLine(18 * u, 6 * u, 6 * u, 18 * u, p);
		});
		final android.graphics.Bitmap bmpSelectAll = makeBmp.apply(2.1f, (c, p) -> {
			android.graphics.Path path = new android.graphics.Path();
			path.moveTo(3 * u, 12.5f * u);
			path.lineTo(7.5f * u, 17 * u);
			path.lineTo(16 * u, 7.5f * u);
			path.moveTo(11.5f * u, 17 * u);
			path.lineTo(20.5f * u, 7.5f * u);
			c.drawPath(path, p);
		});
		final android.graphics.Bitmap bmpTrash = makeBmp.apply(2.0f, (c, p) -> {
			c.drawLine(3 * u, 6 * u, 21 * u, 6 * u, p);
			android.graphics.Path path = new android.graphics.Path();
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
		
		if (imgFloatClose != null) {
			imgFloatClose.setImageBitmap(bmpClose);
			tintIcon.accept(imgFloatClose, titleTextColor);
		}
		if (imgFloatSelectAll != null) {
			imgFloatSelectAll.setImageBitmap(bmpSelectAll);
			tintIcon.accept(imgFloatSelectAll, titleTextColor);
		}
		if (imgFloatDelete != null) {
			imgFloatDelete.setImageBitmap(bmpTrash);
		}
		
		View[] allActionButtons = {cardBack, btnPlayAll, btnShuffle, btnAddSongs, btnFloatClose, btnFloatSelectAll, btnFloatDelete};
		for (View btn : allActionButtons) {
			attachCleanPress.accept(btn);
		}
		
		// ==================== ضبط الهوامش مع أشرطة الحالة والتنقل ====================
		final android.view.View insetAnchor = rootMainLayout != null ? rootMainLayout : getWindow().getDecorView();
		androidx.core.view.ViewCompat.setOnApplyWindowInsetsListener(insetAnchor, (v, insets) -> {
			androidx.core.graphics.Insets sysBars = insets.getInsets(androidx.core.view.WindowInsetsCompat.Type.systemBars());
			int statusTop = sysBars.top;
			int navBottom = sysBars.bottom;
			
			if (linearHeader != null) {
				linearHeader.setPadding(
				Math.round(16 * density),
				statusTop + Math.round(12 * density),
				Math.round(16 * density),
				Math.round(10 * density)
				);
			}
			if (linear1 != null) {
				linear1.setPadding(
				Math.round(16 * density),
				Math.round(8 * density),
				Math.round(16 * density),
				Math.round(88 * density) + navBottom
				);
			}
			View[] bottomAnchoredViews = {btnAddSongs, floatingSelectionBar};
			int[] baseBottomMargins = {Math.round(16 * density), Math.round(16 * density)};
			for (int i = 0; i < bottomAnchoredViews.length; i++) {
				View anchored = bottomAnchoredViews[i];
				if (anchored != null && anchored.getLayoutParams() instanceof android.view.ViewGroup.MarginLayoutParams) {
					android.view.ViewGroup.MarginLayoutParams mlp = (android.view.ViewGroup.MarginLayoutParams) anchored.getLayoutParams();
					mlp.bottomMargin = baseBottomMargins[i] + navBottom;
					anchored.setLayoutParams(mlp);
				}
			}
			if (rootMainLayout != null) {
				rootMainLayout.invalidate();
			}
			return insets;
		});
		androidx.core.view.ViewCompat.requestApplyInsets(insetAnchor);
		
		final java.util.function.BiConsumer<ArrayList<HashMap<String, Object>>, Integer> startQueuePlayback = (queue, startIdx) -> {
			if (queue == null || queue.isEmpty()) return;
			int safeIdx = (startIdx < 0 || startIdx >= queue.size()) ? 0 : startIdx;
			nox.sound.pdv.MusicService.songList = new ArrayList<>(queue);
			nox.sound.pdv.MusicService.currentIndex = safeIdx;
			
			Intent serviceIntent = new Intent(ctx, nox.sound.pdv.MusicService.class);
			serviceIntent.setAction("ACTION_PLAY");
			serviceIntent.putExtra("index", safeIdx);
			Object pathObj = queue.get(safeIdx).get("path");
			if (pathObj != null) {
				serviceIntent.putExtra("path", String.valueOf(pathObj));
			}
			androidx.core.content.ContextCompat.startForegroundService(ctx, serviceIntent);
		};
		
		final java.util.function.Function<HashMap<String, Object>, Boolean> isTrackCurrentlyPlaying = trackMap -> {
			if (trackMap == null
			|| nox.sound.pdv.MusicService.songList == null
			|| nox.sound.pdv.MusicService.currentIndex < 0
			|| nox.sound.pdv.MusicService.currentIndex >= nox.sound.pdv.MusicService.songList.size()) {
				return false;
			}
			HashMap<String, Object> active = nox.sound.pdv.MusicService.songList.get(nox.sound.pdv.MusicService.currentIndex);
			if (active == null) return false;
			
			String aVid = active.get("videoId") != null ? active.get("videoId").toString().trim() : "";
			String tVid = trackMap.get("videoId") != null ? trackMap.get("videoId").toString().trim() : "";
			if (!aVid.isEmpty() && aVid.equals(tVid)) return true;
			
			String aPath = active.get("path") != null ? active.get("path").toString().trim() : "";
			String tPath = trackMap.get("path") != null ? trackMap.get("path").toString().trim() : "";
			if (!aPath.isEmpty() && aPath.equals(tPath)) return true;
			
			String aTitle = active.get("title") != null ? active.get("title").toString().trim() : "";
			String tTitle = trackMap.get("title") != null ? trackMap.get("title").toString().trim() : "";
			String aArtist = active.get("artist") != null ? active.get("artist").toString().trim() : "";
			String tArtist = trackMap.get("artist") != null ? trackMap.get("artist").toString().trim() : "";
			return !aTitle.isEmpty() && aTitle.equals(tTitle) && aArtist.equals(tArtist);
		};
		
		final java.util.function.BiConsumer<HashMap<String, Object>, ImageView> loadTrackCoverUnified = (map, targetImg) -> {
			if (map == null || targetImg == null) return;
			long albumId = -1L;
			Object aidObj = map.get("album_id") != null ? map.get("album_id") : map.get("albumId");
			if (aidObj != null) {
				try { albumId = Long.parseLong(aidObj.toString()); } catch (Exception ignored) {}
			}
			String artPath = map.get("artwork") != null ? map.get("artwork").toString().trim() : "";
			String artUrl = map.get("artwork_url") != null ? map.get("artwork_url").toString().trim() : "";
			
			if (artUrl.startsWith("http")) {
				nox.sound.pdv.ImageLoader.loadOnlineAlbumArt(ctx, artUrl, targetImg, R.drawable.default_music_image);
			} else if (!artPath.isEmpty() && artPath.startsWith("http")) {
				nox.sound.pdv.ImageLoader.loadOnlineAlbumArt(ctx, artPath, targetImg, R.drawable.default_music_image);
			} else if (!artPath.isEmpty() && new java.io.File(artPath).exists()) {
				com.bumptech.glide.Glide.with(ctx).load(new java.io.File(artPath))
				.placeholder(R.drawable.default_music_image).into(targetImg);
			} else if (albumId > 0L) {
				nox.sound.pdv.ImageLoader.loadAlbumArt(ctx, albumId, targetImg, R.drawable.default_music_image);
			} else {
				targetImg.setImageResource(R.drawable.default_music_image);
			}
		};
		
		final boolean[] isSelectionMode = new boolean[]{false};
		final java.util.Set<Integer> selectedPositions = new java.util.HashSet<>();
		final Runnable[] renderSongsRef = new Runnable[1];
		
		final java.util.function.Function<Boolean, android.graphics.drawable.Drawable> createFlushRowBg = selected -> {
			if (isSelectionMode[0]) {
				return selected
				? new android.graphics.drawable.ColorDrawable(selectedRowFillColor)
				: new android.graphics.drawable.ColorDrawable(android.graphics.Color.TRANSPARENT);
			}
			android.graphics.drawable.GradientDrawable mask = new android.graphics.drawable.GradientDrawable();
			mask.setShape(android.graphics.drawable.GradientDrawable.RECTANGLE);
			mask.setCornerRadius(0f);
			mask.setColor(android.graphics.Color.WHITE);
			return new android.graphics.drawable.RippleDrawable(
			android.content.res.ColorStateList.valueOf(rowRippleColor), null, mask);
		};
		
		final Runnable refreshPlayingIndicators = () -> {
			if (containerPlaylistSongs == null || list_song == null) return;
			for (int idx = 0; idx < containerPlaylistSongs.getChildCount(); idx++) {
				View child = containerPlaylistSongs.getChildAt(idx);
				if (!(child instanceof android.widget.LinearLayout) || !(child.getTag() instanceof Integer)) continue;
				int pos = (Integer) child.getTag();
				if (pos < 0 || pos >= list_song.size()) continue;
				
				android.widget.LinearLayout row = (android.widget.LinearLayout) child;
				if (row.getChildCount() >= 2 && row.getChildAt(1) instanceof android.widget.LinearLayout) {
					android.widget.LinearLayout col = (android.widget.LinearLayout) row.getChildAt(1);
					if (col.getChildCount() >= 1 && col.getChildAt(0) instanceof TextView) {
						TextView titleView = (TextView) col.getChildAt(0);
						boolean activeOrSelected = (isSelectionMode[0] && selectedPositions.contains(pos))
						|| isTrackCurrentlyPlaying.apply(list_song.get(pos));
						titleView.setTextColor(activeOrSelected ? primaryColor : titleTextColor);
					}
				}
			}
		};
		
		final Runnable updateSelectionUI = () -> {
			int totalSongs = list_song != null ? list_song.size() : 0;
			int selectedCount = selectedPositions.size();
			
			if (isSelectionMode[0]) {
				if (btnAddSongs != null && btnAddSongs.getVisibility() == View.VISIBLE) {
					btnAddSongs.animate().alpha(0f).scaleX(0.85f).scaleY(0.85f).setDuration(140L)
					.withEndAction(() -> btnAddSongs.setVisibility(View.GONE)).start();
				}
				if (tvFloatSelectedCount != null) {
					tvFloatSelectedCount.setText(selectedCount + " Selected");
				}
				if (imgFloatSelectAll != null) {
					boolean allSel = totalSongs > 0 && selectedCount >= totalSongs;
					tintIcon.accept(imgFloatSelectAll, allSel ? primaryColor : titleTextColor);
				}
				if (btnFloatDelete != null && imgFloatDelete != null) {
					boolean hasSel = selectedCount > 0;
					btnFloatDelete.setEnabled(hasSel);
					btnFloatDelete.setAlpha(hasSel ? 1.0f : 0.40f);
					tintIcon.accept(imgFloatDelete, hasSel ? 0xFFFF6B6B : subtitleTextColor);
				}
				if (floatingSelectionBar != null && floatingSelectionBar.getVisibility() != View.VISIBLE) {
					floatingSelectionBar.setVisibility(View.VISIBLE);
					floatingSelectionBar.setAlpha(0f);
					floatingSelectionBar.setTranslationY(28 * density);
					floatingSelectionBar.animate().alpha(1f).translationY(0f).setDuration(210L)
					.setInterpolator(new androidx.interpolator.view.animation.FastOutSlowInInterpolator()).start();
				}
			} else {
				if (floatingSelectionBar != null && floatingSelectionBar.getVisibility() == View.VISIBLE) {
					floatingSelectionBar.animate().alpha(0f).translationY(28 * density).setDuration(160L)
					.withEndAction(() -> {
						if (!isSelectionMode[0]) floatingSelectionBar.setVisibility(View.GONE);
					}).start();
				}
				if (btnAddSongs != null && btnAddSongs.getVisibility() != View.VISIBLE) {
					btnAddSongs.setVisibility(View.VISIBLE);
					btnAddSongs.setAlpha(0f);
					btnAddSongs.setScaleX(0.85f);
					btnAddSongs.setScaleY(0.85f);
					btnAddSongs.animate().alpha(1f).scaleX(1f).scaleY(1f).setDuration(200L)
					.setInterpolator(new androidx.interpolator.view.animation.FastOutSlowInInterpolator()).start();
				}
			}
		};
		
		final Runnable exitSelectionMode = () -> {
			isSelectionMode[0] = false;
			selectedPositions.clear();
			updateSelectionUI.run();
			if (renderSongsRef[0] != null) renderSongsRef[0].run();
		};
		
		final android.content.res.ColorStateList checkBoxTint = new android.content.res.ColorStateList(
		new int[][]{new int[]{android.R.attr.state_checked}, new int[]{-android.R.attr.state_checked}},
		new int[]{primaryColor, subtitleTextColor}
		);
		
		final Runnable renderSongs = () -> {
			if (containerPlaylistSongs == null) return;
			containerPlaylistSongs.removeAllViews();
			
			int totalSongs = list_song != null ? list_song.size() : 0;
			if (tvPlaylistTrackCount != null) {
				tvPlaylistTrackCount.setText(totalSongs + (totalSongs == 1 ? " Track" : " Tracks"));
			}
			
			updateSelectionUI.run();
			
			boolean hasTracks = totalSongs > 0;
			View[] queueButtons = {btnPlayAll, btnShuffle};
			for (View qb : queueButtons) {
				if (qb != null) {
					qb.setEnabled(hasTracks);
					qb.setAlpha(hasTracks ? 1.0f : 0.45f);
				}
			}
			
			if (!hasTracks) {
				android.widget.LinearLayout emptyWrapper = new android.widget.LinearLayout(ctx);
				emptyWrapper.setOrientation(android.widget.LinearLayout.VERTICAL);
				emptyWrapper.setGravity(android.view.Gravity.CENTER);
				android.widget.LinearLayout.LayoutParams ewLp = new android.widget.LinearLayout.LayoutParams(
				android.widget.LinearLayout.LayoutParams.MATCH_PARENT, android.widget.LinearLayout.LayoutParams.WRAP_CONTENT);
				int sideMargin = Math.round(16 * density);
				ewLp.setMargins(sideMargin, Math.round(28 * density), sideMargin, Math.round(16 * density));
				emptyWrapper.setLayoutParams(ewLp);
				emptyWrapper.setPadding(Math.round(24 * density), Math.round(32 * density), Math.round(24 * density), Math.round(32 * density));
				emptyWrapper.setBackground(new OrbsCardDrawable(24f * density));
				
				android.widget.FrameLayout iconBadge = new android.widget.FrameLayout(ctx);
				iconBadge.setLayoutParams(new android.widget.LinearLayout.LayoutParams(Math.round(54 * density), Math.round(54 * density)));
				android.graphics.drawable.GradientDrawable badgeBg = new android.graphics.drawable.GradientDrawable();
				badgeBg.setShape(android.graphics.drawable.GradientDrawable.OVAL);
				badgeBg.setColor(androidx.core.graphics.ColorUtils.setAlphaComponent(primaryColor, 28));
				iconBadge.setBackground(badgeBg);
				
				ImageView ivEmptyIcon = new ImageView(ctx);
				android.widget.FrameLayout.LayoutParams iconLp =
				new android.widget.FrameLayout.LayoutParams(Math.round(26 * density), Math.round(26 * density));
				iconLp.gravity = android.view.Gravity.CENTER;
				ivEmptyIcon.setLayoutParams(iconLp);
				ivEmptyIcon.setImageResource(R.drawable.default_music_image);
				tintIcon.accept(ivEmptyIcon, primaryColor);
				iconBadge.addView(ivEmptyIcon);
				
				TextView tvEmptyTitle = new TextView(ctx);
				tvEmptyTitle.setText("No tracks yet");
				tvEmptyTitle.setTextSize(16);
				tvEmptyTitle.setTypeface(tfBold);
				tvEmptyTitle.setTextColor(titleTextColor);
				android.widget.LinearLayout.LayoutParams etLp = new android.widget.LinearLayout.LayoutParams(
				android.widget.LinearLayout.LayoutParams.WRAP_CONTENT, android.widget.LinearLayout.LayoutParams.WRAP_CONTENT);
				etLp.topMargin = Math.round(12 * density);
				tvEmptyTitle.setLayoutParams(etLp);
				
				TextView tvEmptySub = new TextView(ctx);
				tvEmptySub.setText("Add songs to build this playlist");
				tvEmptySub.setTextSize(12.5f);
				tvEmptySub.setTypeface(tfRegular);
				tvEmptySub.setTextColor(subtitleTextColor);
				tvEmptySub.setGravity(android.view.Gravity.CENTER);
				android.widget.LinearLayout.LayoutParams esLp = new android.widget.LinearLayout.LayoutParams(
				android.widget.LinearLayout.LayoutParams.WRAP_CONTENT, android.widget.LinearLayout.LayoutParams.WRAP_CONTENT);
				esLp.topMargin = Math.round(4 * density);
				esLp.bottomMargin = Math.round(18 * density);
				tvEmptySub.setLayoutParams(esLp);
				
				TextView btnEmptyAdd = new TextView(ctx);
				btnEmptyAdd.setText("+ Add Tracks");
				btnEmptyAdd.setTextSize(13.5f);
				btnEmptyAdd.setTypeface(tfBold);
				btnEmptyAdd.setTextColor(onPrimaryColor);
				btnEmptyAdd.setPadding(Math.round(22 * density), Math.round(10 * density), Math.round(22 * density), Math.round(10 * density));
				applyStyledButtonDrawable.accept(btnEmptyAdd, primaryColor);
				attachCleanPress.accept(btnEmptyAdd);
				btnEmptyAdd.setOnClickListener(v -> {
					if (btnAddSongs != null) btnAddSongs.performClick();
				});
				
				emptyWrapper.addView(iconBadge);
				emptyWrapper.addView(tvEmptyTitle);
				emptyWrapper.addView(tvEmptySub);
				emptyWrapper.addView(btnEmptyAdd);
				containerPlaylistSongs.addView(emptyWrapper);
				return;
			}
			
			final int coverSize = Math.round(50 * density);
			
			for (int i = 0; i < totalSongs; i++) {
				final int pos = i;
				final HashMap<String, Object> map = list_song.get(pos);
				final boolean isSelected = isSelectionMode[0] && selectedPositions.contains(pos);
				final boolean isPlaying = isTrackCurrentlyPlaying.apply(map);
				
				final android.widget.LinearLayout rowItem = new android.widget.LinearLayout(ctx);
				rowItem.setTag(pos);
				rowItem.setOrientation(android.widget.LinearLayout.HORIZONTAL);
				rowItem.setGravity(android.view.Gravity.CENTER_VERTICAL);
				rowItem.setLayoutParams(new android.widget.LinearLayout.LayoutParams(
				android.widget.LinearLayout.LayoutParams.MATCH_PARENT, android.widget.LinearLayout.LayoutParams.WRAP_CONTENT));
				rowItem.setPadding(Math.round(16 * density), Math.round(9 * density), Math.round(16 * density), Math.round(9 * density));
				rowItem.setBackground(createFlushRowBg.apply(isSelected));
				rowItem.setClickable(true);
				rowItem.setFocusable(true);
				
				ImageView imgCover = new ImageView(ctx);
				imgCover.setLayoutParams(new android.widget.LinearLayout.LayoutParams(coverSize, coverSize));
				imgCover.setScaleType(ImageView.ScaleType.CENTER_CROP);
				imgCover.setClipToOutline(true);
				imgCover.setOutlineProvider(coverOutlineProvider);
				loadTrackCoverUnified.accept(map, imgCover);
				rowItem.addView(imgCover);
				
				android.widget.LinearLayout textCol = new android.widget.LinearLayout(ctx);
				textCol.setOrientation(android.widget.LinearLayout.VERTICAL);
				android.widget.LinearLayout.LayoutParams textLp = new android.widget.LinearLayout.LayoutParams(
				0, android.widget.LinearLayout.LayoutParams.WRAP_CONTENT, 1.0f);
				textLp.setMarginStart(Math.round(13 * density));
				textLp.setMarginEnd(Math.round(8 * density));
				textCol.setLayoutParams(textLp);
				
				final TextView tvTitle = new TextView(ctx);
				tvTitle.setText(map.get("title") != null ? map.get("title").toString() : "Unknown");
				tvTitle.setTextSize(14.5f);
				tvTitle.setTypeface(tfBold, 1);
				tvTitle.setTextColor((isSelected || isPlaying) ? primaryColor : titleTextColor);
				tvTitle.setSingleLine(true);
				tvTitle.setEllipsize(android.text.TextUtils.TruncateAt.END);
				
				TextView tvArtist = new TextView(ctx);
				tvArtist.setText(map.get("artist") != null ? map.get("artist").toString() : "<unknown>");
				tvArtist.setTextSize(12f);
				tvArtist.setTypeface(tfRegular, 0);
				tvArtist.setTextColor(subtitleTextColor);
				tvArtist.setSingleLine(true);
				tvArtist.setEllipsize(android.text.TextUtils.TruncateAt.END);
				android.widget.LinearLayout.LayoutParams artLp = new android.widget.LinearLayout.LayoutParams(
				android.widget.LinearLayout.LayoutParams.MATCH_PARENT, android.widget.LinearLayout.LayoutParams.WRAP_CONTENT);
				artLp.topMargin = Math.round(2 * density);
				tvArtist.setLayoutParams(artLp);
				
				textCol.addView(tvTitle);
				textCol.addView(tvArtist);
				rowItem.addView(textCol);
				
				final CheckBox cbItem = new CheckBox(ctx);
				cbItem.setLayoutParams(new android.widget.LinearLayout.LayoutParams(
				android.widget.LinearLayout.LayoutParams.WRAP_CONTENT, android.widget.LinearLayout.LayoutParams.WRAP_CONTENT));
				androidx.core.widget.CompoundButtonCompat.setButtonTintList(cbItem, checkBoxTint);
				cbItem.setVisibility(isSelectionMode[0] ? View.VISIBLE : View.GONE);
				cbItem.setChecked(isSelected);
				rowItem.addView(cbItem);
				
				final Runnable toggleItemSelection = () -> {
					boolean nowSelected = !selectedPositions.contains(pos);
					if (nowSelected) selectedPositions.add(pos);
					else selectedPositions.remove(pos);
					cbItem.setChecked(nowSelected);
					tvTitle.setTextColor((nowSelected || isTrackCurrentlyPlaying.apply(map)) ? primaryColor : titleTextColor);
					rowItem.setBackground(createFlushRowBg.apply(nowSelected));
					updateSelectionUI.run();
				};
				
				cbItem.setOnClickListener(vBox -> toggleItemSelection.run());
				rowItem.setOnClickListener(v -> {
					if (isSelectionMode[0]) {
						toggleItemSelection.run();
						return;
					}
					if (pos >= 0 && pos < list_song.size()) {
						startQueuePlayback.accept(list_song, pos);
						refreshPlayingIndicators.run();
					}
				});
				rowItem.setOnLongClickListener(v -> {
					if (!isSelectionMode[0]) {
						isSelectionMode[0] = true;
						selectedPositions.clear();
						selectedPositions.add(pos);
						if (renderSongsRef[0] != null) renderSongsRef[0].run();
					} else {
						toggleItemSelection.run();
					}
					return true;
				});
				
				containerPlaylistSongs.addView(rowItem);
			}
		};
		
		renderSongsRef[0] = renderSongs;
		
		final android.content.BroadcastReceiver playlistPlayerReceiver = new android.content.BroadcastReceiver() {
			@Override
			public void onReceive(android.content.Context context, Intent intent) {
				if (!isFinishing()) refreshPlayingIndicators.run();
			}
		};
		try {
			android.content.IntentFilter pFilter = new android.content.IntentFilter("MFLOW_UPDATE_PLAYER_UI");
			androidx.core.content.ContextCompat.registerReceiver(
			ctx, playlistPlayerReceiver, pFilter, androidx.core.content.ContextCompat.RECEIVER_NOT_EXPORTED
			);
			if (linearHeader != null) {
				linearHeader.addOnAttachStateChangeListener(new View.OnAttachStateChangeListener() {
					@Override public void onViewAttachedToWindow(View v) {}
					@Override
					public void onViewDetachedFromWindow(View v) {
						try { unregisterReceiver(playlistPlayerReceiver); } catch (Exception ignored) {}
					}
				});
			}
		} catch (Exception ignored) {}
		
		if (btnPlayAll != null) {
			btnPlayAll.setOnClickListener(v -> {
				if (list_song != null && !list_song.isEmpty()) {
					startQueuePlayback.accept(list_song, 0);
					refreshPlayingIndicators.run();
				} else {
					android.widget.Toast.makeText(ctx, "No tracks to play", android.widget.Toast.LENGTH_SHORT).show();
				}
			});
		}
		
		if (btnShuffle != null) {
			btnShuffle.setOnClickListener(v -> {
				if (list_song != null && !list_song.isEmpty()) {
					ArrayList<HashMap<String, Object>> shuffledList = new ArrayList<>(list_song);
					java.util.Collections.shuffle(shuffledList);
					startQueuePlayback.accept(shuffledList, 0);
					refreshPlayingIndicators.run();
				} else {
					android.widget.Toast.makeText(ctx, "No tracks to shuffle", android.widget.Toast.LENGTH_SHORT).show();
				}
			});
		}
		
		if (btnFloatClose != null) {
			btnFloatClose.setOnClickListener(v -> exitSelectionMode.run());
		}
		
		if (btnFloatSelectAll != null) {
			btnFloatSelectAll.setOnClickListener(v -> {
				if (list_song == null || list_song.isEmpty()) return;
				boolean allAlreadySelected = selectedPositions.size() >= list_song.size();
				selectedPositions.clear();
				if (!allAlreadySelected) {
					for (int i = 0; i < list_song.size(); i++) selectedPositions.add(i);
				}
				updateSelectionUI.run();
				if (containerPlaylistSongs != null) {
					for (int idx = 0; idx < containerPlaylistSongs.getChildCount(); idx++) {
						View child = containerPlaylistSongs.getChildAt(idx);
						if (!(child instanceof android.widget.LinearLayout) || !(child.getTag() instanceof Integer)) continue;
						int pos = (Integer) child.getTag();
						boolean isSel = selectedPositions.contains(pos);
						child.setBackground(createFlushRowBg.apply(isSel));
						android.widget.LinearLayout row = (android.widget.LinearLayout) child;
						if (row.getChildCount() >= 3 && row.getChildAt(2) instanceof CheckBox) {
							((CheckBox) row.getChildAt(2)).setChecked(isSel);
						}
					}
				}
				refreshPlayingIndicators.run();
			});
		}
		
		if (btnFloatDelete != null) {
			btnFloatDelete.setOnClickListener(v -> {
				try {
					String currentPlaylist = PlaylistManager.getSelectedPlaylistName();
					if (currentPlaylist != null && !selectedPositions.isEmpty()) {
						java.util.List<HashMap<String, Object>> songsToRemove = new ArrayList<>();
						for (Integer idx : selectedPositions) {
							if (idx >= 0 && idx < list_song.size()) songsToRemove.add(list_song.get(idx));
						}
						for (HashMap<String, Object> song : songsToRemove) {
							PlaylistManager.removeSongFromPlaylist(ctx, currentPlaylist, song);
						}
						ArrayList<HashMap<String, Object>> updatedList = PlaylistManager.getPlaylistSongs(ctx, currentPlaylist);
						list_song.clear();
						if (updatedList != null) list_song.addAll(updatedList);
						exitSelectionMode.run();
					}
				} catch (Exception e) {
					e.printStackTrace();
				}
			});
		}
		
		final Runnable handleBackNavigation = () -> {
			if (isSelectionMode[0]) exitSelectionMode.run();
			else finish();
		};
		
		if (cardBack != null) cardBack.setOnClickListener(v -> handleBackNavigation.run());
		else if (btnBack != null) btnBack.setOnClickListener(v -> handleBackNavigation.run());
		
		try {
			getOnBackPressedDispatcher().addCallback(this, new androidx.activity.OnBackPressedCallback(true) {
				@Override
				public void handleOnBackPressed() {
					if (isSelectionMode[0]) {
						exitSelectionMode.run();
					} else {
						setEnabled(false);
						getOnBackPressedDispatcher().onBackPressed();
					}
				}
			});
		} catch (Throwable ignored) {}
		
		if (!activePlaylistName.isEmpty()) {
			if (txtPlaylistTitle != null) txtPlaylistTitle.setText(activePlaylistName);
			list_song.clear();
			ArrayList<HashMap<String, Object>> fetchedSongs = PlaylistManager.getPlaylistSongs(ctx, activePlaylistName);
			if (fetchedSongs != null) list_song.addAll(fetchedSongs);
		}
		renderSongs.run();
		
		// ==================== Add Songs 2.0 (Orbs Sheet + Cohesive Empty Card) ====================
		if (btnAddSongs != null) {
			btnAddSongs.setOnClickListener(v -> {
				final String currentPlaylist = PlaylistManager.getSelectedPlaylistName();
				if (currentPlaylist == null || currentPlaylist.trim().isEmpty()) return;
				
				final com.google.android.material.bottomsheet.BottomSheetDialog addSongsDialog =
				new com.google.android.material.bottomsheet.BottomSheetDialog(ctx);
				final int targetHeight = (int) (getResources().getDisplayMetrics().heightPixels * 0.78f);
				
				final android.widget.LinearLayout rootLayout = new android.widget.LinearLayout(ctx);
				rootLayout.setOrientation(android.widget.LinearLayout.VERTICAL);
				final int baseSheetPadBottom = (int) (20 * density);
				rootLayout.setPadding(0, (int) (12 * density), 0, baseSheetPadBottom);
				rootLayout.setBackground(new SheetOrbsDrawable());
				
				androidx.core.view.ViewCompat.setOnApplyWindowInsetsListener(rootLayout, (sheetView, insets) -> {
					androidx.core.graphics.Insets bars = insets.getInsets(androidx.core.view.WindowInsetsCompat.Type.systemBars());
					sheetView.setPadding(0, (int) (12 * density), 0, baseSheetPadBottom + bars.bottom);
					return insets;
				});
				
				final View handle = new View(ctx);
				android.widget.LinearLayout.LayoutParams handleLp =
				new android.widget.LinearLayout.LayoutParams((int) (38 * density), (int) (4 * density));
				handleLp.gravity = android.view.Gravity.CENTER_HORIZONTAL;
				handleLp.bottomMargin = (int) (14 * density);
				handle.setLayoutParams(handleLp);
				android.graphics.drawable.GradientDrawable handleShape = new android.graphics.drawable.GradientDrawable();
				handleShape.setColor(strokeColor);
				handleShape.setCornerRadius(2 * density);
				handle.setBackground(handleShape);
				rootLayout.addView(handle);
				
				android.widget.LinearLayout headerLayout = new android.widget.LinearLayout(ctx);
				headerLayout.setOrientation(android.widget.LinearLayout.HORIZONTAL);
				headerLayout.setGravity(android.view.Gravity.CENTER_VERTICAL);
				headerLayout.setPadding((int) (20 * density), 0, (int) (20 * density), 0);
				
				android.widget.LinearLayout headerTextLayout = new android.widget.LinearLayout(ctx);
				headerTextLayout.setOrientation(android.widget.LinearLayout.VERTICAL);
				headerTextLayout.setLayoutParams(new android.widget.LinearLayout.LayoutParams(
				0, android.widget.LinearLayout.LayoutParams.WRAP_CONTENT, 1.0f));
				
				TextView tvHeaderTitle = new TextView(ctx);
				tvHeaderTitle.setText("Add Songs");
				tvHeaderTitle.setTextSize(18);
				tvHeaderTitle.setTypeface(tfBold);
				tvHeaderTitle.setTextColor(titleTextColor);
				
				final TextView tvHeaderSubtitle = new TextView(ctx);
				tvHeaderSubtitle.setText("Loading available tracks...");
				tvHeaderSubtitle.setTextSize(12);
				tvHeaderSubtitle.setTypeface(tfRegular);
				tvHeaderSubtitle.setTextColor(subtitleTextColor);
				
				headerTextLayout.addView(tvHeaderTitle);
				headerTextLayout.addView(tvHeaderSubtitle);
				headerLayout.addView(headerTextLayout);
				
				final TextView btnSelectAllSheet = new TextView(ctx);
				btnSelectAllSheet.setText("Select All");
				btnSelectAllSheet.setTextSize(12);
				btnSelectAllSheet.setTypeface(tfBold);
				btnSelectAllSheet.setTextColor(primaryColor);
				btnSelectAllSheet.setPadding((int) (12 * density), (int) (6 * density), (int) (12 * density), (int) (6 * density));
				btnSelectAllSheet.setVisibility(View.GONE);
				applyStyledButtonDrawable.accept(btnSelectAllSheet, pillFill);
				android.widget.LinearLayout.LayoutParams saLp = new android.widget.LinearLayout.LayoutParams(
				android.widget.LinearLayout.LayoutParams.WRAP_CONTENT, android.widget.LinearLayout.LayoutParams.WRAP_CONTENT);
				saLp.setMarginEnd((int) (8 * density));
				btnSelectAllSheet.setLayoutParams(saLp);
				headerLayout.addView(btnSelectAllSheet);
				
				android.widget.FrameLayout btnClose = new android.widget.FrameLayout(ctx);
				btnClose.setLayoutParams(new android.widget.LinearLayout.LayoutParams((int) (32 * density), (int) (32 * density)));
				applyStyledButtonDrawable.accept(btnClose, pillFill);
				
				ImageView ivCloseSheet = new ImageView(ctx);
				ivCloseSheet.setPadding((int) (8 * density), (int) (8 * density), (int) (8 * density), (int) (8 * density));
				ivCloseSheet.setImageBitmap(bmpClose);
				tintIcon.accept(ivCloseSheet, titleTextColor);
				btnClose.addView(ivCloseSheet);
				headerLayout.addView(btnClose);
				rootLayout.addView(headerLayout);
				
				final EditText etSearchSongs = new EditText(ctx);
				etSearchSongs.setHint("Search by song or artist...");
				etSearchSongs.setHintTextColor(subtitleTextColor);
				etSearchSongs.setTextColor(titleTextColor);
				etSearchSongs.setTextSize(13.5f);
				etSearchSongs.setTypeface(tfRegular);
				etSearchSongs.setSingleLine(true);
				etSearchSongs.setPadding((int) (14 * density), (int) (10 * density), (int) (14 * density), (int) (10 * density));
				android.graphics.drawable.GradientDrawable searchBg = new android.graphics.drawable.GradientDrawable();
				searchBg.setColor(cardBgColor);
				searchBg.setCornerRadius(14 * density);
				searchBg.setStroke((int) (1 * density), strokeColor);
				etSearchSongs.setBackground(searchBg);
				android.widget.LinearLayout.LayoutParams searchLp = new android.widget.LinearLayout.LayoutParams(
				android.widget.LinearLayout.LayoutParams.MATCH_PARENT, android.widget.LinearLayout.LayoutParams.WRAP_CONTENT);
				searchLp.setMargins((int) (20 * density), (int) (12 * density), (int) (20 * density), (int) (6 * density));
				etSearchSongs.setLayoutParams(searchLp);
				etSearchSongs.setVisibility(View.GONE);
				rootLayout.addView(etSearchSongs);
				
				final android.widget.ProgressBar progressSheet = new android.widget.ProgressBar(ctx);
				android.widget.LinearLayout.LayoutParams progLp = new android.widget.LinearLayout.LayoutParams(
				(int) (36 * density), (int) (36 * density));
				progLp.gravity = android.view.Gravity.CENTER_HORIZONTAL;
				progLp.topMargin = (int) (44 * density);
				progLp.bottomMargin = (int) (44 * density);
				progressSheet.setLayoutParams(progLp);
				if (progressSheet.getIndeterminateDrawable() != null) {
					androidx.core.graphics.drawable.DrawableCompat.setTint(
					progressSheet.getIndeterminateDrawable().mutate(), primaryColor);
				}
				rootLayout.addView(progressSheet);
				
				// ==================== بطاقة حالة الفراغ بالفقاعات داخل الديالوج ====================
				final android.widget.LinearLayout emptyDialogCard = new android.widget.LinearLayout(ctx);
				emptyDialogCard.setOrientation(android.widget.LinearLayout.VERTICAL);
				emptyDialogCard.setGravity(android.view.Gravity.CENTER);
				android.widget.LinearLayout.LayoutParams emptyCardLp = new android.widget.LinearLayout.LayoutParams(
				android.widget.LinearLayout.LayoutParams.MATCH_PARENT, android.widget.LinearLayout.LayoutParams.WRAP_CONTENT);
				emptyCardLp.setMargins((int) (20 * density), (int) (18 * density), (int) (20 * density), (int) (20 * density));
				emptyDialogCard.setLayoutParams(emptyCardLp);
				emptyDialogCard.setPadding((int) (22 * density), (int) (28 * density), (int) (22 * density), (int) (28 * density));
				emptyDialogCard.setBackground(new OrbsCardDrawable(22f * density));
				emptyDialogCard.setVisibility(View.GONE);
				
				android.widget.FrameLayout emptyDialogBadge = new android.widget.FrameLayout(ctx);
				emptyDialogBadge.setLayoutParams(new android.widget.LinearLayout.LayoutParams(
				(int) (54 * density), (int) (54 * density)));
				android.graphics.drawable.GradientDrawable edBadgeBg = new android.graphics.drawable.GradientDrawable();
				edBadgeBg.setShape(android.graphics.drawable.GradientDrawable.OVAL);
				edBadgeBg.setColor(androidx.core.graphics.ColorUtils.setAlphaComponent(primaryColor, 30));
				emptyDialogBadge.setBackground(edBadgeBg);
				
				ImageView ivEmptyDialogIcon = new ImageView(ctx);
				android.widget.FrameLayout.LayoutParams edIconLp = new android.widget.FrameLayout.LayoutParams(
				(int) (26 * density), (int) (26 * density));
				edIconLp.gravity = android.view.Gravity.CENTER;
				ivEmptyDialogIcon.setLayoutParams(edIconLp);
				ivEmptyDialogIcon.setImageResource(R.drawable.default_music_image);
				tintIcon.accept(ivEmptyDialogIcon, primaryColor);
				emptyDialogBadge.addView(ivEmptyDialogIcon);
				
				final TextView tvEmptyDialogTitle = new TextView(ctx);
				tvEmptyDialogTitle.setText("All Caught Up");
				tvEmptyDialogTitle.setTextSize(16);
				tvEmptyDialogTitle.setTypeface(tfBold);
				tvEmptyDialogTitle.setTextColor(titleTextColor);
				tvEmptyDialogTitle.setGravity(android.view.Gravity.CENTER);
				android.widget.LinearLayout.LayoutParams edTitleLp = new android.widget.LinearLayout.LayoutParams(
				android.widget.LinearLayout.LayoutParams.WRAP_CONTENT, android.widget.LinearLayout.LayoutParams.WRAP_CONTENT);
				edTitleLp.topMargin = (int) (12 * density);
				tvEmptyDialogTitle.setLayoutParams(edTitleLp);
				
				final TextView tvEmptyDialogSub = new TextView(ctx);
				tvEmptyDialogSub.setText("Every track in your library is already added to this playlist.");
				tvEmptyDialogSub.setTextSize(12.5f);
				tvEmptyDialogSub.setTypeface(tfRegular);
				tvEmptyDialogSub.setTextColor(subtitleTextColor);
				tvEmptyDialogSub.setGravity(android.view.Gravity.CENTER);
				android.widget.LinearLayout.LayoutParams edSubLp = new android.widget.LinearLayout.LayoutParams(
				android.widget.LinearLayout.LayoutParams.WRAP_CONTENT, android.widget.LinearLayout.LayoutParams.WRAP_CONTENT);
				edSubLp.topMargin = (int) (5 * density);
				tvEmptyDialogSub.setLayoutParams(edSubLp);
				
				emptyDialogCard.addView(emptyDialogBadge);
				emptyDialogCard.addView(tvEmptyDialogTitle);
				emptyDialogCard.addView(tvEmptyDialogSub);
				rootLayout.addView(emptyDialogCard);
				
				final androidx.recyclerview.widget.RecyclerView rvAddSongs = new androidx.recyclerview.widget.RecyclerView(ctx);
				android.widget.LinearLayout.LayoutParams rvLp = new android.widget.LinearLayout.LayoutParams(
				android.widget.LinearLayout.LayoutParams.MATCH_PARENT, 0, 1.0f);
				rvLp.topMargin = (int) (6 * density);
				rvLp.bottomMargin = (int) (12 * density);
				rvAddSongs.setLayoutParams(rvLp);
				final androidx.recyclerview.widget.LinearLayoutManager sheetLm = new androidx.recyclerview.widget.LinearLayoutManager(ctx);
				rvAddSongs.setLayoutManager(sheetLm);
				rvAddSongs.setItemAnimator(null);
				rvAddSongs.setVisibility(View.GONE);
				rootLayout.addView(rvAddSongs);
				
				android.widget.LinearLayout bottomButtonsLayout = new android.widget.LinearLayout(ctx);
				bottomButtonsLayout.setOrientation(android.widget.LinearLayout.HORIZONTAL);
				bottomButtonsLayout.setPadding((int) (20 * density), 0, (int) (20 * density), 0);
				
				final TextView btnCancelDialog = new TextView(ctx);
				btnCancelDialog.setText("Cancel");
				btnCancelDialog.setTextSize(14);
				btnCancelDialog.setTypeface(tfBold);
				btnCancelDialog.setTextColor(titleTextColor);
				btnCancelDialog.setGravity(android.view.Gravity.CENTER);
				final android.widget.LinearLayout.LayoutParams cancelLp =
				new android.widget.LinearLayout.LayoutParams(0, (int) (46 * density), 1.0f);
				cancelLp.setMarginEnd((int) (8 * density));
				btnCancelDialog.setLayoutParams(cancelLp);
				applyStyledButtonDrawable.accept(btnCancelDialog, pillFill);
				
				final TextView btnDoneDialog = new TextView(ctx);
				btnDoneDialog.setText("Add");
				btnDoneDialog.setTextSize(14);
				btnDoneDialog.setTypeface(tfBold);
				btnDoneDialog.setTextColor(onPrimaryColor);
				btnDoneDialog.setGravity(android.view.Gravity.CENTER);
				btnDoneDialog.setAlpha(0.45f);
				btnDoneDialog.setEnabled(false);
				btnDoneDialog.setLayoutParams(new android.widget.LinearLayout.LayoutParams(0, (int) (46 * density), 1.0f));
				applyStyledButtonDrawable.accept(btnDoneDialog, primaryColor);
				
				bottomButtonsLayout.addView(btnCancelDialog);
				bottomButtonsLayout.addView(btnDoneDialog);
				rootLayout.addView(bottomButtonsLayout);
				
				addSongsDialog.setContentView(rootLayout);
				addSongsDialog.setCanceledOnTouchOutside(true);
				
				final int CHUNK_SIZE = 25;
				final ArrayList<HashMap<String, Object>> allAvailableSongs = new ArrayList<>();
				final ArrayList<HashMap<String, Object>> filteredSongs = new ArrayList<>();
				final ArrayList<HashMap<String, Object>> visibleChunkSongs = new ArrayList<>();
				final java.util.Set<HashMap<String, Object>> selectedSet =
				java.util.Collections.newSetFromMap(new java.util.IdentityHashMap<>());
				final boolean[] isAppendingChunk = new boolean[]{false};
				final boolean[] dialogDismissed = new boolean[]{false};
				final android.widget.FrameLayout[] sheetContainerRef = new android.widget.FrameLayout[1];
				
				final java.util.function.Predicate<java.util.Collection<HashMap<String, Object>>> areAllInSelection = targetCol -> {
					if (targetCol == null || targetCol.isEmpty()) return false;
					for (HashMap<String, Object> m : targetCol) {
						if (!selectedSet.contains(m)) return false;
					}
					return true;
				};
				
				final Runnable updateSheetSelectionCounter = () -> {
					int selCount = selectedSet.size();
					boolean hasSel = selCount > 0;
					btnDoneDialog.setEnabled(hasSel);
					btnDoneDialog.setText(hasSel ? ("Add (" + selCount + ")") : "Add");
					btnDoneDialog.setAlpha(hasSel ? 1.0f : 0.45f);
					
					if (!filteredSongs.isEmpty()) {
						btnSelectAllSheet.setText(areAllInSelection.test(filteredSongs) ? "Clear All" : "Select All");
					}
				};
				
				final androidx.recyclerview.widget.RecyclerView.Adapter<androidx.recyclerview.widget.RecyclerView.ViewHolder> sheetAdapter =
				new androidx.recyclerview.widget.RecyclerView.Adapter<androidx.recyclerview.widget.RecyclerView.ViewHolder>() {
					@Override
					public androidx.recyclerview.widget.RecyclerView.ViewHolder onCreateViewHolder(android.view.ViewGroup parent, int viewType) {
						android.widget.LinearLayout itemView = new android.widget.LinearLayout(parent.getContext());
						itemView.setOrientation(android.widget.LinearLayout.HORIZONTAL);
						itemView.setGravity(android.view.Gravity.CENTER_VERTICAL);
						itemView.setLayoutParams(new android.view.ViewGroup.LayoutParams(
						android.view.ViewGroup.LayoutParams.MATCH_PARENT, android.view.ViewGroup.LayoutParams.WRAP_CONTENT));
						itemView.setPadding((int) (20 * density), (int) (8 * density), (int) (20 * density), (int) (8 * density));
						
						android.widget.ImageView imgSongCover = new android.widget.ImageView(parent.getContext());
						imgSongCover.setLayoutParams(new android.widget.LinearLayout.LayoutParams((int) (46 * density), (int) (46 * density)));
						imgSongCover.setScaleType(android.widget.ImageView.ScaleType.CENTER_CROP);
						imgSongCover.setClipToOutline(true);
						imgSongCover.setOutlineProvider(coverOutlineProvider);
						itemView.addView(imgSongCover);
						
						android.widget.LinearLayout textContainer = new android.widget.LinearLayout(parent.getContext());
						textContainer.setOrientation(android.widget.LinearLayout.VERTICAL);
						android.widget.LinearLayout.LayoutParams textConLp =
						new android.widget.LinearLayout.LayoutParams(0, android.widget.LinearLayout.LayoutParams.WRAP_CONTENT, 1.0f);
						textConLp.setMarginStart((int) (12 * density));
						textContainer.setLayoutParams(textConLp);
						
						TextView txtSongTitle = new TextView(parent.getContext());
						txtSongTitle.setTextSize(14);
						txtSongTitle.setTypeface(tfBold);
						txtSongTitle.setTextColor(titleTextColor);
						txtSongTitle.setSingleLine(true);
						txtSongTitle.setEllipsize(android.text.TextUtils.TruncateAt.END);
						textContainer.addView(txtSongTitle);
						
						TextView txtSongArtist = new TextView(parent.getContext());
						txtSongArtist.setTextSize(12);
						txtSongArtist.setTypeface(tfRegular);
						txtSongArtist.setTextColor(subtitleTextColor);
						txtSongArtist.setSingleLine(true);
						txtSongArtist.setEllipsize(android.text.TextUtils.TruncateAt.END);
						textContainer.addView(txtSongArtist);
						
						itemView.addView(textContainer);
						
						CheckBox chkSelectSong = new CheckBox(parent.getContext());
						chkSelectSong.setLayoutParams(new android.widget.LinearLayout.LayoutParams(
						android.widget.LinearLayout.LayoutParams.WRAP_CONTENT, android.widget.LinearLayout.LayoutParams.WRAP_CONTENT));
						androidx.core.widget.CompoundButtonCompat.setButtonTintList(chkSelectSong, checkBoxTint);
						itemView.addView(chkSelectSong);
						
						return new androidx.recyclerview.widget.RecyclerView.ViewHolder(itemView) {};
					}
					
					@Override
					public void onBindViewHolder(androidx.recyclerview.widget.RecyclerView.ViewHolder holder, int position) {
						int pos = holder.getBindingAdapterPosition();
						if (pos == androidx.recyclerview.widget.RecyclerView.NO_POSITION || pos >= visibleChunkSongs.size()) return;
						
						android.widget.LinearLayout itemView = (android.widget.LinearLayout) holder.itemView;
						android.widget.ImageView imgSongCover = (android.widget.ImageView) itemView.getChildAt(0);
						android.widget.LinearLayout textContainer = (android.widget.LinearLayout) itemView.getChildAt(1);
						TextView txtSongTitle = (TextView) textContainer.getChildAt(0);
						TextView txtSongArtist = (TextView) textContainer.getChildAt(1);
						CheckBox chkSelectSong = (CheckBox) itemView.getChildAt(2);
						
						final HashMap<String, Object> songMap = visibleChunkSongs.get(pos);
						txtSongTitle.setText(songMap.get("title") != null ? songMap.get("title").toString() : "Unknown");
						txtSongArtist.setText(songMap.get("artist") != null ? songMap.get("artist").toString() : "<unknown>");
						loadTrackCoverUnified.accept(songMap, imgSongCover);
						
						boolean isChecked = selectedSet.contains(songMap);
						chkSelectSong.setChecked(isChecked);
						itemView.setBackgroundColor(isChecked ? selectedRowFillColor : android.graphics.Color.TRANSPARENT);
						
						View.OnClickListener toggleRow = clickView -> {
							boolean nowChecked = !selectedSet.contains(songMap);
							if (nowChecked) selectedSet.add(songMap);
							else selectedSet.remove(songMap);
							chkSelectSong.setChecked(nowChecked);
							itemView.setBackgroundColor(nowChecked ? selectedRowFillColor : android.graphics.Color.TRANSPARENT);
							updateSheetSelectionCounter.run();
						};
						
						chkSelectSong.setOnClickListener(toggleRow);
						itemView.setOnClickListener(toggleRow);
					}
					
					@Override
					public int getItemCount() {
						return visibleChunkSongs.size();
					}
				};
				
				rvAddSongs.setAdapter(sheetAdapter);
				
				final Runnable appendNextChunk = () -> {
					if (dialogDismissed[0] || isAppendingChunk[0]) return;
					int currentVisible = visibleChunkSongs.size();
					int totalFiltered = filteredSongs.size();
					if (currentVisible >= totalFiltered) return;
					
					isAppendingChunk[0] = true;
					int nextEnd = Math.min(currentVisible + CHUNK_SIZE, totalFiltered);
					for (int i = currentVisible; i < nextEnd; i++) visibleChunkSongs.add(filteredSongs.get(i));
					sheetAdapter.notifyItemRangeInserted(currentVisible, nextEnd - currentVisible);
					isAppendingChunk[0] = false;
				};
				
				rvAddSongs.addOnScrollListener(new androidx.recyclerview.widget.RecyclerView.OnScrollListener() {
					@Override
					public void onScrolled(androidx.recyclerview.widget.RecyclerView recyclerView, int dx, int dy) {
						if (dy <= 0) return;
						int lastVisible = sheetLm.findLastVisibleItemPosition();
						if (lastVisible >= visibleChunkSongs.size() - 6 && visibleChunkSongs.size() < filteredSongs.size()) {
							rvAddSongs.post(appendNextChunk);
						}
					}
				});
				
				final java.util.function.Consumer<String> applyFilter = queryRaw -> {
					String q = queryRaw == null ? "" : queryRaw.trim().toLowerCase(java.util.Locale.ROOT);
					filteredSongs.clear();
					if (q.isEmpty()) {
						filteredSongs.addAll(allAvailableSongs);
					} else {
						for (HashMap<String, Object> m : allAvailableSongs) {
							String t = m.get("title") != null ? m.get("title").toString().toLowerCase(java.util.Locale.ROOT) : "";
							String a = m.get("artist") != null ? m.get("artist").toString().toLowerCase(java.util.Locale.ROOT) : "";
							if (t.contains(q) || a.contains(q)) filteredSongs.add(m);
						}
					}
					
					visibleChunkSongs.clear();
					int initialCount = Math.min(CHUNK_SIZE, filteredSongs.size());
					for (int i = 0; i < initialCount; i++) visibleChunkSongs.add(filteredSongs.get(i));
					sheetAdapter.notifyDataSetChanged();
					
					boolean noAvailableAtAll = allAvailableSongs.isEmpty();
					boolean empty = filteredSongs.isEmpty();
					
					if (noAvailableAtAll) {
						tvEmptyDialogTitle.setText("All Caught Up");
						tvEmptyDialogSub.setText("Every track in your library is already in this playlist.");
						btnDoneDialog.setVisibility(View.GONE);
						cancelLp.setMarginEnd(0);
						btnCancelDialog.setLayoutParams(cancelLp);
						btnCancelDialog.setText("Close");
						btnCancelDialog.setTextColor(onPrimaryColor);
						applyStyledButtonDrawable.accept(btnCancelDialog, primaryColor);
						
						if (sheetContainerRef[0] != null) {
							android.view.ViewGroup.LayoutParams sLp = sheetContainerRef[0].getLayoutParams();
							sLp.height = android.view.ViewGroup.LayoutParams.WRAP_CONTENT;
							sheetContainerRef[0].setLayoutParams(sLp);
						}
					} else {
						tvEmptyDialogTitle.setText("No Matching Tracks");
						tvEmptyDialogSub.setText("Try searching with a different song title or artist.");
						btnDoneDialog.setVisibility(View.VISIBLE);
						cancelLp.setMarginEnd((int) (8 * density));
						btnCancelDialog.setLayoutParams(cancelLp);
						btnCancelDialog.setText("Cancel");
						btnCancelDialog.setTextColor(titleTextColor);
						applyStyledButtonDrawable.accept(btnCancelDialog, pillFill);
						
						if (sheetContainerRef[0] != null) {
							android.view.ViewGroup.LayoutParams sLp = sheetContainerRef[0].getLayoutParams();
							sLp.height = targetHeight;
							sheetContainerRef[0].setLayoutParams(sLp);
						}
					}
					
					emptyDialogCard.setVisibility(empty ? View.VISIBLE : View.GONE);
					rvAddSongs.setVisibility(empty ? View.GONE : View.VISIBLE);
					updateSheetSelectionCounter.run();
				};
				
				etSearchSongs.addTextChangedListener(new android.text.TextWatcher() {
					@Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
					@Override public void afterTextChanged(android.text.Editable s) {}
					@Override
					public void onTextChanged(CharSequence s, int start, int before, int count) {
						applyFilter.accept(s != null ? s.toString() : "");
					}
				});
				
				btnSelectAllSheet.setOnClickListener(vSa -> {
					if (filteredSongs.isEmpty()) return;
					if (areAllInSelection.test(filteredSongs)) selectedSet.removeAll(filteredSongs);
					else selectedSet.addAll(filteredSongs);
					sheetAdapter.notifyDataSetChanged();
					updateSheetSelectionCounter.run();
				});
				
				btnCancelDialog.setOnClickListener(v12 -> addSongsDialog.dismiss());
				btnClose.setOnClickListener(vClose -> addSongsDialog.dismiss());
				addSongsDialog.setOnDismissListener(di -> dialogDismissed[0] = true);
				
				btnDoneDialog.setOnClickListener(v13 -> {
					if (!selectedSet.isEmpty()) {
						ArrayList<HashMap<String, Object>> toAdd = new ArrayList<>();
						for (HashMap<String, Object> m : allAvailableSongs) {
							if (selectedSet.contains(m)) toAdd.add(m);
						}
						PlaylistManager.addSongsToPlaylist(ctx, currentPlaylist, toAdd);
						list_song.clear();
						ArrayList<HashMap<String, Object>> updatedList = PlaylistManager.getPlaylistSongs(ctx, currentPlaylist);
						if (updatedList != null) list_song.addAll(updatedList);
						renderSongs.run();
					}
					addSongsDialog.dismiss();
				});
				
				addSongsDialog.setOnShowListener(dialogInterface -> {
					com.google.android.material.bottomsheet.BottomSheetDialog d =
					(com.google.android.material.bottomsheet.BottomSheetDialog) dialogInterface;
					final android.widget.FrameLayout bottomSheet = d.findViewById(com.google.android.material.R.id.design_bottom_sheet);
					sheetContainerRef[0] = bottomSheet;
					if (bottomSheet != null) {
						bottomSheet.setBackgroundResource(android.R.color.transparent);
						final com.google.android.material.bottomsheet.BottomSheetBehavior<android.widget.FrameLayout> behavior =
						com.google.android.material.bottomsheet.BottomSheetBehavior.from(bottomSheet);
						android.view.ViewGroup.LayoutParams layoutParams = bottomSheet.getLayoutParams();
						layoutParams.height = android.view.ViewGroup.LayoutParams.WRAP_CONTENT;
						bottomSheet.setLayoutParams(layoutParams);
						behavior.setState(com.google.android.material.bottomsheet.BottomSheetBehavior.STATE_EXPANDED);
						behavior.setSkipCollapsed(true);
					}
					androidx.core.view.ViewCompat.requestApplyInsets(rootLayout);
					
					new Thread(() -> {
						ArrayList<HashMap<String, Object>> fetched = PlaylistManager.getAvailableSongs(ctx, currentPlaylist);
						final ArrayList<HashMap<String, Object>> finalFetched = fetched != null ? fetched : new ArrayList<>();
						
						runOnUiThread(() -> {
							if (dialogDismissed[0] || isFinishing()) return;
							progressSheet.setVisibility(View.GONE);
							allAvailableSongs.clear();
							allAvailableSongs.addAll(finalFetched);
							
							int totalAvail = allAvailableSongs.size();
							tvHeaderSubtitle.setText(totalAvail == 0
							? "No new tracks available"
							: (totalAvail + (totalAvail == 1 ? " track available" : " tracks available")));
							
							if (totalAvail > 0) {
								etSearchSongs.setVisibility(View.VISIBLE);
								btnSelectAllSheet.setVisibility(View.VISIBLE);
							}
							applyFilter.accept("");
						});
					}).start();
				});
				
				addSongsDialog.show();
			});
		}
		
	}
	
}