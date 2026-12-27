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
import androidx.fragment.app.FragmentStatePagerAdapter;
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
import java.util.regex.*;
import nox.sound.pdv.databinding.*;
import org.json.*;

public class HomeworkActivity extends AppCompatActivity {
	
	private HomeworkBinding binding;
	
	private LinkFragmentAdapter link;
	private Intent intent = new Intent();
	
	@Override
	protected void onCreate(Bundle _savedInstanceState) {
		super.onCreate(_savedInstanceState);
		binding = HomeworkBinding.inflate(getLayoutInflater());
		setContentView(binding.getRoot());
		initialize(_savedInstanceState);
		initializeLogic();
	}
	
	private void initialize(Bundle _savedInstanceState) {
		link = new LinkFragmentAdapter(getApplicationContext(), getSupportFragmentManager());
	}
	
	private void initializeLogic() {
		CustomPermissionHandler.requestFromButton(this);
		
		getOnBackPressedDispatcher().addCallback(this, new androidx.activity.OnBackPressedCallback(true) {
			@Override
			public void handleOnBackPressed() {
				// إرسال التطبيق للخلفية بدلاً من إغلاقه
				moveTaskToBack(true);
			}
		});
		
		final android.content.Context ctx = HomeworkActivity.this;
		final float density = getResources().getDisplayMetrics().density;
		
		link.setTabCount(3);
		androidx.viewpager2.adapter.FragmentStateAdapter vp2Adapter =
		new androidx.viewpager2.adapter.FragmentStateAdapter(HomeworkActivity.this) {
			@Override
			public int getItemCount() {
				return link.getCount();
			}
			
			@Override
			public androidx.fragment.app.Fragment createFragment(int position) {
				return link.getItem(position);
			}
		};
		
		binding.viewpager.setAdapter(vp2Adapter);
		binding.viewpager.setOffscreenPageLimit(3);
		binding.viewpager.setUserInputEnabled(false);
		
		binding.viewpager.setPageTransformer((page, position) -> {
			page.setAlpha(1f);
			page.setScaleX(1f);
			page.setScaleY(1f);
		});
		
		final android.view.ViewGroup rootLayout = findViewById(R.id.root_layout);
		final android.view.View hwTopBar = findViewById(R.id.topbar);
		final android.view.View hwBottomContainer = findViewById(R.id.bottom_container);
		final android.widget.FrameLayout topbarCanvasHost = findViewById(R.id.topbar_canvas_host);
		final android.widget.LinearLayout miniPlayer = findViewById(R.id.mini_player);
		final android.widget.TextView txtSong = findViewById(R.id.txt_song);
		final android.widget.ImageView btnSetting = findViewById(R.id.btn_setting);
		final android.widget.ImageView btnSearchIcon = findViewById(R.id.imageview14);
		
		final android.widget.FrameLayout cardBottom = findViewById(R.id.cardview37);
		final android.view.View cardSearchBtn = findViewById(R.id.cardview38);
		final android.view.View cardSetting = findViewById(R.id.cardview6);
		
		final android.widget.LinearLayout tabHome = findViewById(R.id.tab_home);
		final android.widget.LinearLayout tabFav = findViewById(R.id.tab_fav);
		final android.widget.LinearLayout tabLibrary = findViewById(R.id.tab_library);
		final android.widget.ImageView iconHome = findViewById(R.id.icon_home);
		final android.widget.ImageView iconFav = findViewById(R.id.icon_fav);
		final android.widget.ImageView iconLibrary = findViewById(R.id.icon_library);
		final android.widget.TextView txtHome = findViewById(R.id.txt_home);
		final android.widget.TextView txtFav = findViewById(R.id.txt_fav);
		final android.widget.TextView txtLibrary = findViewById(R.id.txt_library);
		
		if (cardBottom != null) cardBottom.setAlpha(0.97f);
		if (cardSearchBtn != null) cardSearchBtn.setAlpha(0.97f);
		if (cardSetting != null) cardSetting.setAlpha(0.96f);
		
		android.graphics.Typeface tempBold = android.graphics.Typeface.DEFAULT_BOLD;
		try {
			tempBold = android.graphics.Typeface.createFromAsset(getAssets(), "fonts/bold.ttf");
			if (txtHome != null) txtHome.setTypeface(tempBold, android.graphics.Typeface.BOLD);
			if (txtFav != null) txtFav.setTypeface(tempBold, android.graphics.Typeface.BOLD);
			if (txtLibrary != null) txtLibrary.setTypeface(tempBold, android.graphics.Typeface.BOLD);
		} catch (Exception ignored) {}
		final android.graphics.Typeface appFontBold = tempBold;
		
		// ==================== احترام شريط الحالة والأزرار (شفاف بالكامل بدون خلفية) ====================
		final Runnable hwUpdateSystemBars = () -> {
			android.view.Window hwWindow = getWindow();
			if (hwWindow == null) return;
			android.view.View hwDecor = hwWindow.getDecorView();
			if (hwDecor == null) return;
			boolean hwLight = nox.sound.pdv.MiniPlayerController.isLightTheme(HomeworkActivity.this, rootLayout);
			androidx.core.view.WindowInsetsControllerCompat hwInsetsController =
			new androidx.core.view.WindowInsetsControllerCompat(hwWindow, hwDecor);
			hwInsetsController.setAppearanceLightStatusBars(hwLight);
			hwInsetsController.setAppearanceLightNavigationBars(hwLight);
		};
		
		@SuppressWarnings("deprecation")
		final Runnable hwSetupEdgeToEdge = () -> {
			android.view.Window hwEdgeWindow = getWindow();
			if (hwEdgeWindow == null) return;
			androidx.core.view.WindowCompat.setDecorFitsSystemWindows(hwEdgeWindow, false);
			if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.Q) {
				hwEdgeWindow.setNavigationBarContrastEnforced(false);
				hwEdgeWindow.setStatusBarContrastEnforced(false);
			}
			if (android.os.Build.VERSION.SDK_INT < 35) {
				hwEdgeWindow.clearFlags(android.view.WindowManager.LayoutParams.FLAG_TRANSLUCENT_STATUS
				| android.view.WindowManager.LayoutParams.FLAG_TRANSLUCENT_NAVIGATION);
				hwEdgeWindow.addFlags(android.view.WindowManager.LayoutParams.FLAG_DRAWS_SYSTEM_BAR_BACKGROUNDS);
				hwEdgeWindow.setStatusBarColor(android.graphics.Color.TRANSPARENT);
				hwEdgeWindow.setNavigationBarColor(android.graphics.Color.TRANSPARENT);
			}
			hwUpdateSystemBars.run();
		};
		hwSetupEdgeToEdge.run();
		
		final int hwBaseTopPadL = hwTopBar != null ? hwTopBar.getPaddingLeft() : 0;
		final int hwBaseTopPadT = hwTopBar != null ? hwTopBar.getPaddingTop() : 0;
		final int hwBaseTopPadR = hwTopBar != null ? hwTopBar.getPaddingRight() : 0;
		final int hwBaseTopPadB = hwTopBar != null ? hwTopBar.getPaddingBottom() : 0;
		
		final int hwBaseBottomMarginL = (hwBottomContainer != null && hwBottomContainer.getLayoutParams() instanceof android.view.ViewGroup.MarginLayoutParams)
		? ((android.view.ViewGroup.MarginLayoutParams) hwBottomContainer.getLayoutParams()).leftMargin : 0;
		final int hwBaseBottomMarginT = (hwBottomContainer != null && hwBottomContainer.getLayoutParams() instanceof android.view.ViewGroup.MarginLayoutParams)
		? ((android.view.ViewGroup.MarginLayoutParams) hwBottomContainer.getLayoutParams()).topMargin : 0;
		final int hwBaseBottomMarginR = (hwBottomContainer != null && hwBottomContainer.getLayoutParams() instanceof android.view.ViewGroup.MarginLayoutParams)
		? ((android.view.ViewGroup.MarginLayoutParams) hwBottomContainer.getLayoutParams()).rightMargin : 0;
		final int hwBaseBottomMarginB = (hwBottomContainer != null && hwBottomContainer.getLayoutParams() instanceof android.view.ViewGroup.MarginLayoutParams)
		? ((android.view.ViewGroup.MarginLayoutParams) hwBottomContainer.getLayoutParams()).bottomMargin : 0;
		
		final int hwBaseMiniMarginL = (miniPlayer != null && miniPlayer.getLayoutParams() instanceof android.view.ViewGroup.MarginLayoutParams)
		? ((android.view.ViewGroup.MarginLayoutParams) miniPlayer.getLayoutParams()).leftMargin : 0;
		final int hwBaseMiniMarginT = (miniPlayer != null && miniPlayer.getLayoutParams() instanceof android.view.ViewGroup.MarginLayoutParams)
		? ((android.view.ViewGroup.MarginLayoutParams) miniPlayer.getLayoutParams()).topMargin : 0;
		final int hwBaseMiniMarginR = (miniPlayer != null && miniPlayer.getLayoutParams() instanceof android.view.ViewGroup.MarginLayoutParams)
		? ((android.view.ViewGroup.MarginLayoutParams) miniPlayer.getLayoutParams()).rightMargin : 0;
		final int hwBaseMiniMarginB = (miniPlayer != null && miniPlayer.getLayoutParams() instanceof android.view.ViewGroup.MarginLayoutParams)
		? ((android.view.ViewGroup.MarginLayoutParams) miniPlayer.getLayoutParams()).bottomMargin : 0;
		
		final android.view.View hwInsetTarget = rootLayout != null ? rootLayout : getWindow().getDecorView();
		androidx.core.view.ViewCompat.setOnApplyWindowInsetsListener(hwInsetTarget, (v, windowInsets) -> {
			androidx.core.graphics.Insets hwSysBars = windowInsets.getInsets(
			androidx.core.view.WindowInsetsCompat.Type.systemBars()
			| androidx.core.view.WindowInsetsCompat.Type.displayCutout()
			);
			
			if (hwTopBar != null) {
				int hwL = hwBaseTopPadL + hwSysBars.left;
				int hwT = hwBaseTopPadT + hwSysBars.top;
				int hwR = hwBaseTopPadR + hwSysBars.right;
				if (hwTopBar.getPaddingLeft() != hwL
				|| hwTopBar.getPaddingTop() != hwT
				|| hwTopBar.getPaddingRight() != hwR
				|| hwTopBar.getPaddingBottom() != hwBaseTopPadB) {
					hwTopBar.setPadding(hwL, hwT, hwR, hwBaseTopPadB);
				}
			}
			
			if (hwBottomContainer != null && hwBottomContainer.getLayoutParams() instanceof android.view.ViewGroup.MarginLayoutParams) {
				android.view.ViewGroup.MarginLayoutParams hwLp =
				(android.view.ViewGroup.MarginLayoutParams) hwBottomContainer.getLayoutParams();
				int hwL = hwBaseBottomMarginL + hwSysBars.left;
				int hwR = hwBaseBottomMarginR + hwSysBars.right;
				int hwB = hwBaseBottomMarginB + hwSysBars.bottom;
				if (hwLp.leftMargin != hwL || hwLp.topMargin != hwBaseBottomMarginT
				|| hwLp.rightMargin != hwR || hwLp.bottomMargin != hwB) {
					hwLp.setMargins(hwL, hwBaseBottomMarginT, hwR, hwB);
					hwBottomContainer.setLayoutParams(hwLp);
				}
			}
			
			if (miniPlayer != null && miniPlayer.getLayoutParams() instanceof android.view.ViewGroup.MarginLayoutParams) {
				android.view.ViewGroup.MarginLayoutParams hwLp =
				(android.view.ViewGroup.MarginLayoutParams) miniPlayer.getLayoutParams();
				int hwL = hwBaseMiniMarginL + hwSysBars.left;
				int hwR = hwBaseMiniMarginR + hwSysBars.right;
				if (hwLp.leftMargin != hwL || hwLp.topMargin != hwBaseMiniMarginT
				|| hwLp.rightMargin != hwR || hwLp.bottomMargin != hwBaseMiniMarginB) {
					hwLp.setMargins(hwL, hwBaseMiniMarginT, hwR, hwBaseMiniMarginB);
					miniPlayer.setLayoutParams(hwLp);
				}
			}
			
			return windowInsets;
		});
		androidx.core.view.ViewCompat.requestApplyInsets(hwInsetTarget);
		// ==================== نهاية احترام شريط الحالة والأزرار ====================
		
		// ==================== الشريط السفلي الاحترافي + كبسولة الانتقال الفيزيائية المرنة (3 تبويبات) ====================
		final android.view.View legacyPillBg = findViewById(R.id.active_pill_bg);
		final android.widget.FrameLayout bottombarHost = findViewById(R.id.bottombar);
		final android.view.ViewGroup bottombarTabsRow = findViewById(R.id.bottombar_tabs_row);
		
		if (legacyPillBg != null) {
			legacyPillBg.setVisibility(android.view.View.GONE);
		}
		
		final boolean isCalmLight = nox.sound.pdv.MiniPlayerController.isLightTheme(HomeworkActivity.this, rootLayout);
		final int calmPillFill = isCalmLight
		? android.graphics.Color.parseColor("#D6E4FF")
		: android.graphics.Color.parseColor("#243A63");
		final int calmPillFillBottom = isCalmLight
		? android.graphics.Color.parseColor("#C2D7FF")
		: android.graphics.Color.parseColor("#1B2D4E");
		final int calmPillStroke = isCalmLight
		? android.graphics.Color.parseColor("#8FB2F5")
		: android.graphics.Color.parseColor("#3B5E9E");
		final int colorActive = isCalmLight
		? android.graphics.Color.parseColor("#16325C")
		: android.graphics.Color.parseColor("#DCEBFF");
		final int colorInactive = androidx.core.content.ContextCompat.getColor(ctx, R.color.lumina_text_secondary);
		
		if (cardSearchBtn != null) {
			android.graphics.drawable.GradientDrawable searchGd = new android.graphics.drawable.GradientDrawable(
			android.graphics.drawable.GradientDrawable.Orientation.TOP_BOTTOM,
			new int[]{calmPillFill, calmPillFillBottom}
			);
			searchGd.setShape(android.graphics.drawable.GradientDrawable.OVAL);
			searchGd.setStroke(Math.max(1, Math.round(0.9f * density)), calmPillStroke);
			cardSearchBtn.setBackground(searchGd);
		}
		
		if (btnSearchIcon != null) {
			androidx.core.widget.ImageViewCompat.setImageTintList(btnSearchIcon, null);
			btnSearchIcon.setColorFilter(colorActive, android.graphics.PorterDuff.Mode.SRC_IN);
		}
		
		if (bottombarTabsRow != null) {
			bottombarTabsRow.setLayoutTransition(null);
		}
		
		final android.widget.LinearLayout[] navTabs = new android.widget.LinearLayout[]{
			tabHome, tabFav, tabLibrary
		};
		final android.widget.ImageView[] navIcons = new android.widget.ImageView[]{
			iconHome, iconFav, iconLibrary
		};
		final android.widget.TextView[] navLabels = new android.widget.TextView[]{
			txtHome, txtFav, txtLibrary
		};
		
		for (android.widget.TextView lbl : navLabels) {
			if (lbl != null) {
				lbl.setSingleLine(true);
				lbl.setEllipsize(null);
			}
		}
		
		// عنصر مخصص يرسم الكبسولة بفيزياء السائل (Leading/Trailing Spring Edges) بسرعة 60/120 إطار/ثانية
		class LiquidNavCapsuleView extends android.view.View {
			private final android.graphics.Paint glowPaint = new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG);
			private final android.graphics.Paint fillPaint = new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG);
			private final android.graphics.Paint strokePaint = new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG);
			private final android.graphics.Paint sheenPaint = new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG);
			private final android.graphics.RectF pillRect = new android.graphics.RectF();
			
			private float leftEdge = 0f;
			private float rightEdge = 0f;
			private float leftVel = 0f;
			private float rightVel = 0f;
			private float targetLeft = 0f;
			private float targetRight = 0f;
			private boolean initialized = false;
			private long lastFrameMs = 0L;
			private float pressSquash = 0f;
			private int lastShaderTop = -1;
			private int lastShaderBottom = -1;
			
			LiquidNavCapsuleView(android.content.Context context) {
				super(context);
				strokePaint.setStyle(android.graphics.Paint.Style.STROKE);
				strokePaint.setStrokeWidth(Math.max(1f, 0.9f * density));
				
				sheenPaint.setStyle(android.graphics.Paint.Style.STROKE);
				sheenPaint.setStrokeWidth(Math.max(1f, 0.8f * density));
				sheenPaint.setColor(isCalmLight ? 0x55FFFFFF : 0x26FFFFFF);
				
				glowPaint.setColor(androidx.core.graphics.ColorUtils.setAlphaComponent(calmPillStroke, isCalmLight ? 46 : 64));
				setWillNotDraw(false);
			}
			
			void setPressSquash(float squash) {
				this.pressSquash = squash;
				postInvalidateOnAnimation();
			}
			
			void moveToBounds(float newLeft, float newRight, boolean animate) {
				if (newRight <= newLeft) return;
				targetLeft = newLeft;
				targetRight = newRight;
				
				if (!animate || !initialized) {
					initialized = true;
					leftEdge = newLeft;
					rightEdge = newRight;
					leftVel = 0f;
					rightVel = 0f;
					invalidate();
					return;
				}
				if (lastFrameMs == 0L) {
					lastFrameMs = android.os.SystemClock.uptimeMillis();
				}
				postInvalidateOnAnimation();
			}
			
			@Override
			protected void onDraw(@androidx.annotation.NonNull android.graphics.Canvas canvas) {
				super.onDraw(canvas);
				if (!initialized || getHeight() <= 0) return;
				
				long now = android.os.SystemClock.uptimeMillis();
				float dt = (lastFrameMs == 0L) ? 0.016f : Math.min(0.032f, Math.max(0.004f, (now - lastFrameMs) / 1000f));
				lastFrameMs = now;
				
				boolean movingRight = ((targetLeft + targetRight) * 0.5f) >= ((leftEdge + rightEdge) * 0.5f);
				float stiffLead = 290f;
				float stiffTrail = 205f;
				float damping = 24f;
				
				float leftStiff = movingRight ? stiffTrail : stiffLead;
				float rightStiff = movingRight ? stiffLead : stiffTrail;
				
				float forceL = (targetLeft - leftEdge) * leftStiff;
				leftVel = (leftVel + forceL * dt) * (float) Math.exp(-damping * dt);
				leftEdge += leftVel * dt;
				
				float forceR = (targetRight - rightEdge) * rightStiff;
				rightVel = (rightVel + forceR * dt) * (float) Math.exp(-damping * dt);
				rightEdge += rightVel * dt;
				
				boolean settled = Math.abs(targetLeft - leftEdge) < 0.25f
				&& Math.abs(targetRight - rightEdge) < 0.25f
				&& Math.abs(leftVel) < 1.5f
				&& Math.abs(rightVel) < 1.5f;
				
				if (settled) {
					leftEdge = targetLeft;
					rightEdge = targetRight;
					leftVel = 0f;
					rightVel = 0f;
					lastFrameMs = 0L;
				}
				
				float h = getHeight();
				float pillH = 46f * density;
				float top = (h - pillH) * 0.5f;
				float bottom = top + pillH;
				
				float l = Math.min(leftEdge, rightEdge - 24f * density);
				float r = Math.max(rightEdge, leftEdge + 24f * density);
				
				if (pressSquash > 0.001f) {
					float sx = pressSquash * 2.5f * density;
					float sy = pressSquash * 1.4f * density;
					l += sx;
					r -= sx;
					top += sy;
					bottom -= sy;
				}
				
				float radius = (bottom - top) * 0.5f;
				int iTop = Math.round(top);
				int iBottom = Math.round(bottom);
				if (iTop != lastShaderTop || iBottom != lastShaderBottom) {
					lastShaderTop = iTop;
					lastShaderBottom = iBottom;
					fillPaint.setShader(new android.graphics.LinearGradient(
					0f, top, 0f, bottom,
					new int[]{calmPillFill, calmPillFillBottom},
					null,
					android.graphics.Shader.TileMode.CLAMP
					));
				}
				
				pillRect.set(l - 1f * density, top + 1.5f * density, r + 1f * density, bottom + 2f * density);
				canvas.drawRoundRect(pillRect, radius, radius, glowPaint);
				
				pillRect.set(l, top, r, bottom);
				canvas.drawRoundRect(pillRect, radius, radius, fillPaint);
				
				float halfStroke = strokePaint.getStrokeWidth() * 0.5f;
				pillRect.inset(halfStroke, halfStroke);
				strokePaint.setColor(calmPillStroke);
				canvas.drawRoundRect(pillRect, radius - halfStroke, radius - halfStroke, strokePaint);
				
				pillRect.inset(1.2f * density, 1.2f * density);
				canvas.drawRoundRect(pillRect, radius, radius, sheenPaint);
				
				if (!settled) {
					postInvalidateOnAnimation();
				}
			}
		}
		
		final LiquidNavCapsuleView liquidCapsuleView = new LiquidNavCapsuleView(ctx);
		if (bottombarHost != null) {
			bottombarHost.addView(liquidCapsuleView, 0, new android.widget.FrameLayout.LayoutParams(
			android.view.ViewGroup.LayoutParams.MATCH_PARENT,
			android.view.ViewGroup.LayoutParams.MATCH_PARENT
			));
		}
		
		final int[] activeTabIdx = {0};
		final float[] tabWeights = new float[]{1.55f, 0.82f, 0.82f};
		final float[] tabProgress = new float[]{1.0f, 0.0f, 0.0f};
		final android.animation.ValueAnimator[] navMorphAnimator = {null};
		final android.animation.ArgbEvaluator navColorEvaluator = new android.animation.ArgbEvaluator();
		
		final java.util.function.Consumer<Boolean> syncCapsuleGeometry = (animate) -> {
			int idx = activeTabIdx[0];
			if (idx < 0 || idx >= navTabs.length) return;
			android.widget.LinearLayout targetTab = navTabs[idx];
			if (targetTab == null || targetTab.getWidth() <= 0) return;
			liquidCapsuleView.moveToBounds(targetTab.getLeft(), targetTab.getRight(), animate);
		};
		
		final Runnable applyTabFrameVisuals = () -> {
			for (int i = 0; i < navTabs.length; i++) {
				android.widget.LinearLayout tab = navTabs[i];
				android.widget.ImageView icon = navIcons[i];
				android.widget.TextView label = navLabels[i];
				float p = Math.max(0f, Math.min(1f, tabProgress[i]));
				
				if (tab != null) {
					android.view.ViewGroup.LayoutParams lp = tab.getLayoutParams();
					if (lp instanceof android.widget.LinearLayout.LayoutParams) {
						android.widget.LinearLayout.LayoutParams llp = (android.widget.LinearLayout.LayoutParams) lp;
						float targetW = 0.82f + (1.55f - 0.82f) * p;
						if (Math.abs(llp.weight - targetW) > 0.002f) {
							llp.weight = targetW;
							tab.setLayoutParams(llp);
						}
					}
				}
				
				int blendedColor = (Integer) navColorEvaluator.evaluate(p, colorInactive, colorActive);
				
				if (icon != null) {
					float sc = 1.0f + 0.11f * p;
					icon.setScaleX(sc);
					icon.setScaleY(sc);
					icon.setTranslationY(-0.6f * density * p);
					androidx.core.widget.ImageViewCompat.setImageTintList(icon, null);
					icon.setColorFilter(blendedColor, android.graphics.PorterDuff.Mode.SRC_IN);
				}
				
				if (label != null) {
					label.setTextColor(blendedColor);
					if (p > 0.05f) {
						if (label.getVisibility() != android.view.View.VISIBLE) {
							label.setVisibility(android.view.View.VISIBLE);
						}
						
						CharSequence labelText = label.getText();
						float fullWidth = 0f;
						if (labelText != null && labelText.length() > 0) {
							fullWidth = label.getPaint().measureText(labelText, 0, labelText.length())
							+ label.getPaddingLeft() + label.getPaddingRight() + (2f * density);
						}
						
						float widthT = Math.max(0f, Math.min(1f, (p - 0.05f) / 0.95f));
						android.view.ViewGroup.LayoutParams labelLp = label.getLayoutParams();
						if (labelLp != null) {
							int desiredW = (p >= 0.995f || fullWidth <= 0f)
							? android.view.ViewGroup.LayoutParams.WRAP_CONTENT
							: Math.max(1, Math.round(fullWidth * widthT));
							if (labelLp.width != desiredW) {
								labelLp.width = desiredW;
								label.setLayoutParams(labelLp);
							}
						}
						
						float textT = Math.max(0f, Math.min(1f, (p - 0.16f) / 0.84f));
						float invT = 1f - textT;
						float easeOut = 1f - (invT * invT * invT);
						
						boolean isRtl = (label.getLayoutDirection() == android.view.View.LAYOUT_DIRECTION_RTL);
						float slideFromIcon = (isRtl ? 12f : -12f) * density * (1f - easeOut);
						
						label.setPivotX(isRtl ? fullWidth : 0f);
						label.setPivotY(label.getHeight() * 0.5f);
						label.setAlpha(easeOut);
						label.setTranslationX(slideFromIcon);
						label.setScaleX(0.72f + 0.28f * easeOut);
						label.setScaleY(0.84f + 0.16f * easeOut);
					} else {
						if (label.getVisibility() != android.view.View.GONE) {
							label.setVisibility(android.view.View.GONE);
						}
						label.setAlpha(0f);
					}
				}
			}
		};
		
		final java.util.function.BiConsumer<Integer, Boolean> syncTabsUI = (position, animate) -> {
			if (position < 0 || position >= navTabs.length) return;
			activeTabIdx[0] = position;
			
			if (iconHome != null) {
				iconHome.setImageResource(position == 0 ? R.drawable.icon_home1 : R.drawable.icon_home);
			}
			if (iconFav != null) {
				iconFav.setImageResource(position == 1 ? R.drawable.icon_explore : R.drawable.icon_explore1);
			}
			if (iconLibrary != null) {
				iconLibrary.setImageResource(position == 2 ? R.drawable.icon_library1 : R.drawable.icon_library);
			}
			
			if (navMorphAnimator[0] != null) {
				navMorphAnimator[0].cancel();
			}
			
			final float[] startProg = new float[3];
			for (int i = 0; i < 3; i++) {
				startProg[i] = tabProgress[i];
			}
			
			if (!animate) {
				for (int i = 0; i < 3; i++) {
					tabProgress[i] = (i == position) ? 1.0f : 0.0f;
					tabWeights[i] = (i == position) ? 1.55f : 0.82f;
				}
				applyTabFrameVisuals.run();
				if (bottombarTabsRow != null) {
					bottombarTabsRow.post(() -> syncCapsuleGeometry.accept(false));
				}
				return;
			}
			
			navMorphAnimator[0] = android.animation.ValueAnimator.ofFloat(0f, 1f);
			navMorphAnimator[0].setDuration(280L);
			navMorphAnimator[0].setInterpolator(new androidx.interpolator.view.animation.FastOutSlowInInterpolator());
			navMorphAnimator[0].addUpdateListener(anim -> {
				float f = (float) anim.getAnimatedValue();
				for (int i = 0; i < 3; i++) {
					float target = (i == position) ? 1.0f : 0.0f;
					tabProgress[i] = startProg[i] + (target - startProg[i]) * f;
				}
				applyTabFrameVisuals.run();
				syncCapsuleGeometry.accept(true);
			});
			navMorphAnimator[0].addListener(new android.animation.AnimatorListenerAdapter() {
				@Override
				public void onAnimationEnd(android.animation.Animator animation) {
					for (int i = 0; i < 3; i++) {
						tabProgress[i] = (i == position) ? 1.0f : 0.0f;
					}
					applyTabFrameVisuals.run();
					syncCapsuleGeometry.accept(true);
				}
			});
			navMorphAnimator[0].start();
		};
		
		final android.view.View.OnLayoutChangeListener tabLayoutSyncListener = (v, l, t, r, b, ol, ot, or, ob) -> {
			boolean isAnimating = (navMorphAnimator[0] != null && navMorphAnimator[0].isRunning());
			syncCapsuleGeometry.accept(isAnimating);
		};
		for (android.widget.LinearLayout tab : navTabs) {
			if (tab != null) tab.addOnLayoutChangeListener(tabLayoutSyncListener);
		}
		if (bottombarTabsRow != null) {
			bottombarTabsRow.addOnLayoutChangeListener(tabLayoutSyncListener);
		}
		
		final android.view.View.OnTouchListener bounceTouchListener = (v, ev) -> {
			int action = ev.getActionMasked();
			boolean isActiveNavTab = (activeTabIdx[0] >= 0 && activeTabIdx[0] < navTabs.length && navTabs[activeTabIdx[0]] == v);
			if (action == android.view.MotionEvent.ACTION_DOWN) {
				v.animate().cancel();
				v.animate().scaleX(0.94f).scaleY(0.94f).setDuration(80L).start();
				if (isActiveNavTab) liquidCapsuleView.setPressSquash(1f);
			} else if (action == android.view.MotionEvent.ACTION_UP || action == android.view.MotionEvent.ACTION_CANCEL) {
				v.animate().cancel();
				v.animate().scaleX(1f).scaleY(1f).setDuration(180L)
				.setInterpolator(new android.view.animation.OvershootInterpolator(1.4f)).start();
				liquidCapsuleView.setPressSquash(0f);
			}
			return false;
		};
		
		final java.util.function.IntConsumer navigateToTab = (targetPos) -> {
			if (targetPos < 0 || targetPos >= navTabs.length) return;
			int currentPos = binding.viewpager.getCurrentItem();
			if (currentPos != targetPos) {
				if (navTabs[targetPos] != null) {
					navTabs[targetPos].performHapticFeedback(android.view.HapticFeedbackConstants.CLOCK_TICK);
				}
				binding.viewpager.setCurrentItem(targetPos, false);
				binding.viewpager.animate().cancel();
				binding.viewpager.setAlpha(0.90f);
				binding.viewpager.setTranslationY(3f * density);
				binding.viewpager.animate()
				.alpha(1f)
				.translationY(0f)
				.setDuration(180L)
				.setInterpolator(new android.view.animation.DecelerateInterpolator())
				.start();
			}
			syncTabsUI.accept(targetPos, true);
		};
		
		binding.viewpager.registerOnPageChangeCallback(new androidx.viewpager2.widget.ViewPager2.OnPageChangeCallback() {
			@Override
			public void onPageSelected(int position) {
				if (activeTabIdx[0] != position) {
					syncTabsUI.accept(position, true);
				}
				binding.viewpager.post(() -> binding.viewpager.requestTransform());
			}
		});
		
		for (int i = 0; i < navTabs.length; i++) {
			final int tabIndex = i;
			if (navTabs[i] != null) {
				navTabs[i].setOnTouchListener(bounceTouchListener);
				navTabs[i].setOnClickListener(v -> navigateToTab.accept(tabIndex));
			}
		}
		
		syncTabsUI.accept(0, false);
		// ==================== نهاية الشريط السفلي وكبسولة الانتقال ====================
		
		// ==================== شريط Nox العلوي التفاعلي v2.0 (كلاس مستقل) ====================
		final nox.sound.pdv.TopBarController topBarController = new nox.sound.pdv.TopBarController(
		HomeworkActivity.this,
		rootLayout,
		topbarCanvasHost,
		cardSetting,
		btnSetting,
		miniPlayer,
		txtSong,
		appFontBold
		);
		// ==================== نهاية شريط Nox العلوي التفاعلي ====================
		
		// ==================== الميني بلاير الموحد (كلاس مستقل) ====================
		final nox.sound.pdv.MiniPlayerController miniPlayerController =
		new nox.sound.pdv.MiniPlayerController(HomeworkActivity.this, null);
		// ==================== نهاية الميني بلاير الموحد ====================
		
		getOnBackPressedDispatcher().addCallback(HomeworkActivity.this, new androidx.activity.OnBackPressedCallback(true) {
			@Override
			public void handleOnBackPressed() {
				if (binding.viewpager != null && binding.viewpager.getCurrentItem() != 0) {
					navigateToTab.accept(0);
				} else {
					moveTaskToBack(true);
				}
			}
		});
		
		android.view.View.OnClickListener openSearchAction = v -> {
			android.content.Intent i = new android.content.Intent(getApplicationContext(), OnsearchActivity.class);
			i.setFlags(android.content.Intent.FLAG_ACTIVITY_CLEAR_TOP);
			startActivity(i);
		};
		if (cardSearchBtn != null) {
			cardSearchBtn.setOnTouchListener(bounceTouchListener);
			cardSearchBtn.setOnClickListener(openSearchAction);
		}
		if (btnSearchIcon != null) {
			btnSearchIcon.setOnClickListener(openSearchAction);
		}
		
		final android.view.View hwDecorView = getWindow().getDecorView();
		final android.view.ViewTreeObserver.OnWindowFocusChangeListener hwWindowFocusListener = hasFocus -> {
			if (hasFocus) hwUpdateSystemBars.run();
		};
		if (hwDecorView != null && hwDecorView.getViewTreeObserver().isAlive()) {
			hwDecorView.getViewTreeObserver().addOnWindowFocusChangeListener(hwWindowFocusListener);
		}
		
		if (hwDecorView != null) {
			hwDecorView.addOnAttachStateChangeListener(new android.view.View.OnAttachStateChangeListener() {
				@Override
				public void onViewAttachedToWindow(android.view.View v) {
					hwUpdateSystemBars.run();
					miniPlayerController.refresh();
				}
				
				@Override
				public void onViewDetachedFromWindow(android.view.View v) {
					try {
						if (v.getViewTreeObserver().isAlive()) {
							v.getViewTreeObserver().removeOnWindowFocusChangeListener(hwWindowFocusListener);
						}
					} catch (Exception ignored) {}
					for (android.widget.LinearLayout tab : navTabs) {
						if (tab != null) tab.removeOnLayoutChangeListener(tabLayoutSyncListener);
					}
					if (bottombarTabsRow != null) bottombarTabsRow.removeOnLayoutChangeListener(tabLayoutSyncListener);
					if (navMorphAnimator[0] != null) navMorphAnimator[0].cancel();
					topBarController.destroy();
					miniPlayerController.destroy();
				}
			});
		}
		
	}
	
	public class LinkFragmentAdapter extends FragmentStatePagerAdapter {
		// This class is deprecated, you should migrate to ViewPager2:
		// https://developer.android.com/reference/androidx/viewpager2/widget/ViewPager2
		Context context;
		int tabCount;
		
		public LinkFragmentAdapter(Context context, FragmentManager manager) {
			super(manager);
			this.context = context;
		}
		
		public void setTabCount(int tabCount) {
			this.tabCount = tabCount;
		}
		
		@Override
		public int getCount() {
			return tabCount;
		}
		
		@Override
		public CharSequence getPageTitle(int _position) {
			return "";
		}
		
		
		@Override
		public Fragment getItem(int _position) {
			if (_position == 0) {
				return new HomeFragmentActivity();
			}
			if (_position == 1) {
				return new FavFragmentActivity();
			}
			if (_position == 2) {
				return new LibraryFragmentActivity();
			}
			return new Fragment();
		}
		
	}
	
	@Override
	public void onResume() {
		super.onResume();
		final android.widget.ImageView btnSetting = findViewById(R.id.btn_setting);
		
		final Runnable syncAccountAvatar = new Runnable() {
			@Override
			public void run() {
				if (btnSetting == null || isFinishing()) return;
				
				final Runnable applyDefaultIcon = new Runnable() {
					@Override
					public void run() {
						btnSetting.setScaleType(android.widget.ImageView.ScaleType.FIT_CENTER);
						btnSetting.setImageResource(R.drawable.icon_art);
						android.util.TypedValue tv = new android.util.TypedValue();
						if (getTheme().resolveAttribute(com.google.android.material.R.attr.colorOnSurface, tv, true)) {
							androidx.core.widget.ImageViewCompat.setImageTintList(
							btnSetting,
							android.content.res.ColorStateList.valueOf(tv.data)
							);
						}
					}
				};
				
				final java.util.function.Consumer<String> loadAvatarUrl = new java.util.function.Consumer<String>() {
					@Override
					public void accept(String url) {
						if (url == null || url.trim().isEmpty() || isFinishing()) {
							applyDefaultIcon.run();
							return;
						}
						androidx.core.widget.ImageViewCompat.setImageTintList(btnSetting, null);
						btnSetting.clearColorFilter();
						btnSetting.setScaleType(android.widget.ImageView.ScaleType.CENTER_CROP);
						com.bumptech.glide.Glide.with(btnSetting.getContext())
						.load(url.trim())
						.circleCrop()
						.placeholder(R.drawable.icon_art)
						.error(R.drawable.icon_art)
						.into(btnSetting);
					}
				};
				
				if (!YouTubeAccountManager.isLoggedIn(btnSetting.getContext())) {
					applyDefaultIcon.run();
					return;
				}
				
				String cachedAvatar = YouTubeAccountManager.getAccountAvatar(btnSetting.getContext());
				if (!cachedAvatar.isEmpty()) {
					loadAvatarUrl.accept(cachedAvatar);
				}
				
				YouTubeAccountManager.fetchAccountProfile(
				btnSetting.getContext(),
				new YouTubeAccountManager.OnAccountProfileListener() {
					@Override
					public void onProfileLoaded(String name, String handle, String avatarUrl) {
						if (avatarUrl != null && !avatarUrl.isEmpty()) {
							loadAvatarUrl.accept(avatarUrl);
						} else if (cachedAvatar.isEmpty()) {
							applyDefaultIcon.run();
						}
					}
					
					@Override
					public void onError(String error) {
						if (cachedAvatar.isEmpty()) {
							applyDefaultIcon.run();
						}
					}
				}
				);
			}
		};
		
		syncAccountAvatar.run();
		
	}
}