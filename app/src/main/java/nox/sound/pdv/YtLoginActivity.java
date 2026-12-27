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
import android.view.View.*;
import android.view.animation.*;
import android.webkit.*;
import android.webkit.WebSettings;
import android.webkit.WebView;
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
import java.util.regex.*;
import nox.sound.pdv.databinding.*;
import org.json.*;

public class YtLoginActivity extends AppCompatActivity {
	
	private YtLoginBinding binding;
	
	@Override
	protected void onCreate(Bundle _savedInstanceState) {
		super.onCreate(_savedInstanceState);
		binding = YtLoginBinding.inflate(getLayoutInflater());
		setContentView(binding.getRoot());
		initialize(_savedInstanceState);
		initializeLogic();
	}
	
	private void initialize(Bundle _savedInstanceState) {
		
		binding.webViewLogin.setWebViewClient(new WebViewClient() {
			@Override
			public void onPageStarted(WebView _param1, String _param2, Bitmap _param3) {
				final String _url = _param2;
				
				super.onPageStarted(_param1, _param2, _param3);
			}
			
			@Override
			public void onPageFinished(WebView _param1, String _param2) {
				final String _url = _param2;
				
				super.onPageFinished(_param1, _param2);
			}
		});
	}
	
	private void initializeLogic() {
		final android.content.Context ctx = YtLoginActivity.this;
		final float density = getResources().getDisplayMetrics().density;
		final int screenWidth = getResources().getDisplayMetrics().widthPixels;
		final int screenHeight = getResources().getDisplayMetrics().heightPixels;
		
		final android.view.View rootLayout = findViewById(R.id.rootLayout);
		final android.view.View layoutHeader = findViewById(R.id.layoutHeader);
		final android.view.View cardBack = findViewById(R.id.cardBack);
		final android.widget.ImageView btnBack = findViewById(R.id.btnBack);
		final android.widget.TextView txtTitle = findViewById(R.id.txtTitle);
		final android.view.View cardPrivacyInfo = findViewById(R.id.cardPrivacyInfo);
		final android.widget.ImageView btnPrivacyInfo = findViewById(R.id.btnPrivacyInfo);
		final android.view.ViewGroup progressSlot = findViewById(R.id.progressBarLogin);
		final android.view.View frameWebHost = findViewById(R.id.frame_layout6);
		final android.view.View cardWebContainer = findViewById(R.id.cardWebContainer);
		final android.webkit.WebView webViewLogin = findViewById(R.id.webViewLogin);
		
		final float OUTER_R = 22f;
		final float INNER_R = 6f;
		final int ytRedColor = 0xFFFF0033;
		
		final int bgColor = androidx.core.content.ContextCompat.getColor(ctx, R.color.lumina_bg);
		final int textPrimaryColor = androidx.core.content.ContextCompat.getColor(ctx, R.color.lumina_text_primary);
		final int textSecondaryColor = androidx.core.content.ContextCompat.getColor(ctx, R.color.lumina_text_secondary);
		final boolean isLightMode = nox.sound.pdv.MiniPlayerController.isLightTheme(YtLoginActivity.this, rootLayout);
		
		final int surfaceSegment;
		final int surfaceHairline;
		if (isLightMode) {
			double lum = androidx.core.graphics.ColorUtils.calculateLuminance(bgColor);
			surfaceSegment = lum > 0.94
			? androidx.core.graphics.ColorUtils.blendARGB(bgColor, 0xFF000000, 0.042f)
			: androidx.core.graphics.ColorUtils.blendARGB(bgColor, 0xFFFFFFFF, 0.80f);
			surfaceHairline = androidx.core.graphics.ColorUtils.setAlphaComponent(0xFF000000, 20);
		} else {
			surfaceSegment = androidx.core.graphics.ColorUtils.blendARGB(bgColor, 0xFFFFFFFF, 0.068f);
			surfaceHairline = androidx.core.graphics.ColorUtils.setAlphaComponent(0xFFFFFFFF, 22);
		}
		final int trackBgColor = androidx.core.graphics.ColorUtils.setAlphaComponent(textPrimaryColor, isLightMode ? 24 : 34);
		final int ytSoftBadgeBg = androidx.core.graphics.ColorUtils.setAlphaComponent(ytRedColor, isLightMode ? 24 : 38);
		
		android.graphics.Typeface loadedBold = android.graphics.Typeface.DEFAULT_BOLD;
		android.graphics.Typeface loadedRegular = android.graphics.Typeface.DEFAULT;
		try {
			loadedBold = android.graphics.Typeface.createFromAsset(getAssets(), "fonts/bold.ttf");
			loadedRegular = android.graphics.Typeface.createFromAsset(getAssets(), "fonts/regular.ttf");
		} catch (Exception ignored) {}
		final android.graphics.Typeface tfBold = loadedBold;
		final android.graphics.Typeface tfRegular = loadedRegular;
		
		// ==================== أدوات التصميم المطابقة للإعدادات ====================
		class StyleHelper {
			android.graphics.drawable.GradientDrawable cornerBg(int fill, float topR, float botR, int strokeCol, float strokeDp) {
				android.graphics.drawable.GradientDrawable gd = new android.graphics.drawable.GradientDrawable();
				gd.setColor(fill);
				float tr = topR * density;
				float br = botR * density;
				gd.setCornerRadii(new float[]{tr, tr, tr, tr, br, br, br, br});
				if (strokeDp > 0f) {
					gd.setStroke(Math.max(1, Math.round(strokeDp * density)), strokeCol);
				}
				return gd;
			}
			
			android.graphics.drawable.Drawable circleRipple(int fill, int strokeCol, float strokeDp) {
				android.graphics.drawable.GradientDrawable content = cornerBg(fill, 99f, 99f, strokeCol, strokeDp);
				android.graphics.drawable.GradientDrawable mask = cornerBg(0xFEFFFFFF, 99f, 99f, 0, 0f);
				int rippleColor = androidx.core.graphics.ColorUtils.setAlphaComponent(textPrimaryColor, isLightMode ? 24 : 30);
				return new android.graphics.drawable.RippleDrawable(
				android.content.res.ColorStateList.valueOf(rippleColor), content, mask
				);
			}
			
			void attachSpringTouch(android.view.View target, float pressedScale) {
				if (target == null) return;
				target.setOnTouchListener((v, event) -> {
					int action = event.getActionMasked();
					if (action == android.view.MotionEvent.ACTION_DOWN) {
						v.animate().cancel();
						v.animate().scaleX(pressedScale).scaleY(pressedScale)
						.setDuration(90L)
						.setInterpolator(new android.view.animation.DecelerateInterpolator())
						.start();
					} else if (action == android.view.MotionEvent.ACTION_UP || action == android.view.MotionEvent.ACTION_CANCEL) {
						v.animate().cancel();
						v.animate().scaleX(1f).scaleY(1f)
						.setDuration(220L)
						.setInterpolator(new android.view.animation.OvershootInterpolator(1.6f))
						.start();
					}
					return false;
				});
			}
		}
		final StyleHelper style = new StyleHelper();
		
		// ==================== شريط الحالة والأزرار (شفاف بالكامل بدون خلفية) ====================
		final Runnable updateSystemBarAppearance = () -> {
			android.view.Window window = getWindow();
			if (window == null) return;
			android.view.View decor = window.getDecorView();
			if (decor == null) return;
			boolean lightTheme = nox.sound.pdv.MiniPlayerController.isLightTheme(YtLoginActivity.this, rootLayout);
			androidx.core.view.WindowInsetsControllerCompat controller =
			new androidx.core.view.WindowInsetsControllerCompat(window, decor);
			controller.setAppearanceLightStatusBars(lightTheme);
			controller.setAppearanceLightNavigationBars(lightTheme);
		};
		
		@SuppressWarnings("deprecation")
		final Runnable setupEdgeToEdge = () -> {
			android.view.Window window = getWindow();
			if (window == null) return;
			androidx.core.view.WindowCompat.setDecorFitsSystemWindows(window, false);
			if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.Q) {
				window.setNavigationBarContrastEnforced(false);
				window.setStatusBarContrastEnforced(false);
			}
			if (android.os.Build.VERSION.SDK_INT < 35) {
				window.clearFlags(android.view.WindowManager.LayoutParams.FLAG_TRANSLUCENT_STATUS
				| android.view.WindowManager.LayoutParams.FLAG_TRANSLUCENT_NAVIGATION);
				window.addFlags(android.view.WindowManager.LayoutParams.FLAG_DRAWS_SYSTEM_BAR_BACKGROUNDS);
				window.setStatusBarColor(android.graphics.Color.TRANSPARENT);
				window.setNavigationBarColor(android.graphics.Color.TRANSPARENT);
			}
			updateSystemBarAppearance.run();
		};
		setupEdgeToEdge.run();
		
		final int baseHeaderPadL = layoutHeader != null ? layoutHeader.getPaddingLeft() : 0;
		final int baseHeaderPadT = layoutHeader != null ? layoutHeader.getPaddingTop() : 0;
		final int baseHeaderPadR = layoutHeader != null ? layoutHeader.getPaddingRight() : 0;
		final int baseHeaderPadB = layoutHeader != null ? layoutHeader.getPaddingBottom() : 0;
		
		final int baseProgMarginL = (progressSlot != null && progressSlot.getLayoutParams() instanceof android.view.ViewGroup.MarginLayoutParams)
		? ((android.view.ViewGroup.MarginLayoutParams) progressSlot.getLayoutParams()).leftMargin : 0;
		final int baseProgMarginR = (progressSlot != null && progressSlot.getLayoutParams() instanceof android.view.ViewGroup.MarginLayoutParams)
		? ((android.view.ViewGroup.MarginLayoutParams) progressSlot.getLayoutParams()).rightMargin : 0;
		
		final int baseFrameMarginL = (frameWebHost != null && frameWebHost.getLayoutParams() instanceof android.view.ViewGroup.MarginLayoutParams)
		? ((android.view.ViewGroup.MarginLayoutParams) frameWebHost.getLayoutParams()).leftMargin : 0;
		final int baseFrameMarginT = (frameWebHost != null && frameWebHost.getLayoutParams() instanceof android.view.ViewGroup.MarginLayoutParams)
		? ((android.view.ViewGroup.MarginLayoutParams) frameWebHost.getLayoutParams()).topMargin : 0;
		final int baseFrameMarginR = (frameWebHost != null && frameWebHost.getLayoutParams() instanceof android.view.ViewGroup.MarginLayoutParams)
		? ((android.view.ViewGroup.MarginLayoutParams) frameWebHost.getLayoutParams()).rightMargin : 0;
		final int baseFrameMarginB = (frameWebHost != null && frameWebHost.getLayoutParams() instanceof android.view.ViewGroup.MarginLayoutParams)
		? ((android.view.ViewGroup.MarginLayoutParams) frameWebHost.getLayoutParams()).bottomMargin : 0;
		
		final int[] sysInsets = new int[4];
		final android.view.View insetTarget = rootLayout != null ? rootLayout : getWindow().getDecorView();
		androidx.core.view.ViewCompat.setOnApplyWindowInsetsListener(insetTarget, (v, windowInsets) -> {
			androidx.core.graphics.Insets sysBars = windowInsets.getInsets(
			androidx.core.view.WindowInsetsCompat.Type.systemBars()
			| androidx.core.view.WindowInsetsCompat.Type.displayCutout()
			);
			androidx.core.graphics.Insets ime = windowInsets.getInsets(
			androidx.core.view.WindowInsetsCompat.Type.ime()
			);
			
			sysInsets[0] = sysBars.left;
			sysInsets[1] = sysBars.top;
			sysInsets[2] = sysBars.right;
			sysInsets[3] = Math.max(sysBars.bottom, ime.bottom);
			
			if (layoutHeader != null) {
				int l = baseHeaderPadL + sysInsets[0];
				int t = baseHeaderPadT + sysInsets[1];
				int r = baseHeaderPadR + sysInsets[2];
				if (layoutHeader.getPaddingLeft() != l
				|| layoutHeader.getPaddingTop() != t
				|| layoutHeader.getPaddingRight() != r
				|| layoutHeader.getPaddingBottom() != baseHeaderPadB) {
					layoutHeader.setPadding(l, t, r, baseHeaderPadB);
				}
			}
			
			if (progressSlot != null && progressSlot.getLayoutParams() instanceof android.view.ViewGroup.MarginLayoutParams) {
				android.view.ViewGroup.MarginLayoutParams pLp =
				(android.view.ViewGroup.MarginLayoutParams) progressSlot.getLayoutParams();
				int ml = baseProgMarginL + sysInsets[0];
				int mr = baseProgMarginR + sysInsets[2];
				if (pLp.leftMargin != ml || pLp.rightMargin != mr) {
					pLp.setMargins(ml, pLp.topMargin, mr, pLp.bottomMargin);
					progressSlot.setLayoutParams(pLp);
				}
			}
			
			if (frameWebHost != null && frameWebHost.getLayoutParams() instanceof android.view.ViewGroup.MarginLayoutParams) {
				android.view.ViewGroup.MarginLayoutParams fLp =
				(android.view.ViewGroup.MarginLayoutParams) frameWebHost.getLayoutParams();
				int ml = baseFrameMarginL + sysInsets[0];
				int mr = baseFrameMarginR + sysInsets[2];
				int mb = baseFrameMarginB + sysInsets[3];
				if (fLp.leftMargin != ml || fLp.topMargin != baseFrameMarginT
				|| fLp.rightMargin != mr || fLp.bottomMargin != mb) {
					fLp.setMargins(ml, baseFrameMarginT, mr, mb);
					frameWebHost.setLayoutParams(fLp);
				}
			}
			
			return windowInsets;
		});
		androidx.core.view.ViewCompat.requestApplyInsets(insetTarget);
		
		// ==================== تطبيق أسلوب الإعدادات على العناصر ====================
		if (txtTitle != null) {
			txtTitle.setTextColor(textPrimaryColor);
			txtTitle.setTypeface(tfBold);
		}
		
		if (cardBack != null) {
			cardBack.setBackground(style.circleRipple(surfaceSegment, surfaceHairline, 0.9f));
			style.attachSpringTouch(cardBack, 0.90f);
		}
		if (btnBack != null) {
			btnBack.setImageTintList(android.content.res.ColorStateList.valueOf(textPrimaryColor));
		}
		
		if (cardPrivacyInfo != null) {
			cardPrivacyInfo.setBackground(style.circleRipple(surfaceSegment, surfaceHairline, 0.9f));
			style.attachSpringTouch(cardPrivacyInfo, 0.90f);
		}
		
		if (cardWebContainer instanceof com.google.android.material.card.MaterialCardView) {
			com.google.android.material.card.MaterialCardView webCard =
			(com.google.android.material.card.MaterialCardView) cardWebContainer;
			webCard.setCardBackgroundColor(surfaceSegment);
			webCard.setRadius(OUTER_R * density);
			webCard.setCardElevation(0f);
			webCard.setStrokeColor(surfaceHairline);
			webCard.setStrokeWidth(Math.max(1, Math.round(0.9f * density)));
		}
		
		// ==================== أيقونة علامة التعجب المرسومة بالـ Canvas ====================
		class ExclamationCircleDrawable extends android.graphics.drawable.Drawable {
			private final android.graphics.Paint strokePaint = new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG);
			private final android.graphics.Paint dotPaint = new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG);
			
			ExclamationCircleDrawable(int color) {
				strokePaint.setColor(color);
				strokePaint.setStyle(android.graphics.Paint.Style.STROKE);
				strokePaint.setStrokeWidth(1.85f * density);
				strokePaint.setStrokeCap(android.graphics.Paint.Cap.ROUND);
				
				dotPaint.setColor(color);
				dotPaint.setStyle(android.graphics.Paint.Style.FILL);
			}
			
			@Override
			public void draw(android.graphics.Canvas c) {
				float w = getBounds().width();
				float h = getBounds().height();
				float cx = w * 0.5f;
				float cy = h * 0.5f;
				float radius = Math.min(cx, cy) - (1.8f * density);
				if (radius <= 0f) return;
				
				c.drawCircle(cx, cy, radius, strokePaint);
				c.drawLine(cx, cy - radius * 0.44f, cx, cy + radius * 0.12f, strokePaint);
				c.drawCircle(cx, cy + radius * 0.44f, 1.25f * density, dotPaint);
			}
			
			@Override
			public void setAlpha(int alpha) {
				strokePaint.setAlpha(alpha);
				dotPaint.setAlpha(alpha);
			}
			
			@Override
			public void setColorFilter(android.graphics.ColorFilter cf) {
				strokePaint.setColorFilter(cf);
				dotPaint.setColorFilter(cf);
			}
			
			@Override
			public int getOpacity() {
				return android.graphics.PixelFormat.TRANSLUCENT;
			}
		}
		
		if (btnPrivacyInfo != null) {
			btnPrivacyInfo.setImageTintList(null);
			btnPrivacyInfo.clearColorFilter();
			btnPrivacyInfo.setImageDrawable(new ExclamationCircleDrawable(textPrimaryColor));
		}
		
		// ==================== نافذة الخصوصية المنبثقة (بنفس تصميم البطاقات المقسمة في الإعدادات) ====================
		final android.widget.PopupWindow[] activePrivacyPopup = new android.widget.PopupWindow[1];
		final String privacyNoteText = "You sign in directly on Google's official page. Only the session is kept on this device; your password never reaches Nox";
		
		android.view.View.OnClickListener privacyClickListener = anchor -> {
			if (anchor == null) return;
			if (activePrivacyPopup[0] != null && activePrivacyPopup[0].isShowing()) {
				try { activePrivacyPopup[0].dismiss(); } catch (Exception ignored) {}
				return;
			}
			
			int gapPx = Math.max(1, Math.round(3f * density));
			int shellPad = Math.round(6f * density);
			float innerOuterR = 18f;
			float shellRadius = innerOuterR + 6f;
			
			android.widget.LinearLayout popupShell = new android.widget.LinearLayout(ctx);
			popupShell.setOrientation(android.widget.LinearLayout.VERTICAL);
			popupShell.setClickable(true);
			popupShell.setPadding(shellPad, shellPad, shellPad, shellPad);
			popupShell.setBackground(style.cornerBg(bgColor, shellRadius, shellRadius, surfaceHairline, 0.9f));
			
			if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.LOLLIPOP) {
				popupShell.setElevation(isLightMode ? 7f * density : 12f * density);
			}
			if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.P) {
				popupShell.setOutlineAmbientShadowColor(isLightMode ? 0x1A0F172A : 0x55000000);
				popupShell.setOutlineSpotShadowColor(isLightMode ? 0x330F172A : 0x99000000);
			}
			
			// الجزء العلوي (Badge + Title)
			android.widget.LinearLayout headerSeg = new android.widget.LinearLayout(ctx);
			headerSeg.setOrientation(android.widget.LinearLayout.HORIZONTAL);
			headerSeg.setGravity(android.view.Gravity.CENTER_VERTICAL);
			headerSeg.setPadding(Math.round(12f * density), Math.round(10f * density),
			Math.round(12f * density), Math.round(10f * density));
			headerSeg.setBackground(style.cornerBg(surfaceSegment, innerOuterR, INNER_R, 0, 0f));
			
			android.widget.FrameLayout iconBadge = new android.widget.FrameLayout(ctx);
			android.widget.LinearLayout.LayoutParams badgeLp =
			new android.widget.LinearLayout.LayoutParams(Math.round(30f * density), Math.round(30f * density));
			badgeLp.setMarginEnd(Math.round(10f * density));
			iconBadge.setLayoutParams(badgeLp);
			iconBadge.setBackground(style.cornerBg(ytSoftBadgeBg, 99f, 99f, 0, 0f));
			
			android.widget.ImageView ivBadge = new android.widget.ImageView(ctx);
			ivBadge.setImageDrawable(new ExclamationCircleDrawable(ytRedColor));
			ivBadge.setScaleType(android.widget.ImageView.ScaleType.FIT_CENTER);
			iconBadge.addView(ivBadge, new android.widget.FrameLayout.LayoutParams(
			Math.round(16f * density), Math.round(16f * density), android.view.Gravity.CENTER));
			headerSeg.addView(iconBadge);
			
			android.widget.TextView tvHeader = new android.widget.TextView(ctx);
			tvHeader.setText("Privacy Note");
			tvHeader.setTextColor(textPrimaryColor);
			tvHeader.setTextSize(android.util.TypedValue.COMPLEX_UNIT_SP, 13.5f);
			tvHeader.setTypeface(tfBold);
			tvHeader.setMaxLines(1);
			headerSeg.addView(tvHeader, new android.widget.LinearLayout.LayoutParams(
			0, android.view.ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
			popupShell.addView(headerSeg, new android.widget.LinearLayout.LayoutParams(
			android.view.ViewGroup.LayoutParams.MATCH_PARENT, android.view.ViewGroup.LayoutParams.WRAP_CONTENT));
			
			// الجزء السفلي (النص)
			android.widget.LinearLayout bodySeg = new android.widget.LinearLayout(ctx);
			bodySeg.setOrientation(android.widget.LinearLayout.VERTICAL);
			bodySeg.setPadding(Math.round(12f * density), Math.round(10f * density),
			Math.round(12f * density), Math.round(10f * density));
			bodySeg.setBackground(style.cornerBg(surfaceSegment, INNER_R, innerOuterR, 0, 0f));
			
			android.widget.TextView tvNote = new android.widget.TextView(ctx);
			tvNote.setText(privacyNoteText);
			tvNote.setTextColor(textSecondaryColor);
			tvNote.setTextSize(android.util.TypedValue.COMPLEX_UNIT_SP, 12.2f);
			tvNote.setLineSpacing(0f, 1.28f);
			tvNote.setTypeface(tfRegular);
			bodySeg.addView(tvNote);
			
			android.widget.LinearLayout.LayoutParams bodyLp = new android.widget.LinearLayout.LayoutParams(
			android.view.ViewGroup.LayoutParams.MATCH_PARENT, android.view.ViewGroup.LayoutParams.WRAP_CONTENT);
			bodyLp.topMargin = gapPx;
			popupShell.addView(bodySeg, bodyLp);
			
			int maxPopupW = Math.min(screenWidth - sysInsets[0] - sysInsets[2] - Math.round(32f * density), Math.round(296f * density));
			popupShell.measure(
			android.view.View.MeasureSpec.makeMeasureSpec(maxPopupW, android.view.View.MeasureSpec.EXACTLY),
			android.view.View.MeasureSpec.makeMeasureSpec(screenHeight, android.view.View.MeasureSpec.AT_MOST)
			);
			int popupW = maxPopupW;
			int popupH = popupShell.getMeasuredHeight();
			
			int shadowPad = Math.round(14f * density);
			android.widget.FrameLayout popupContainer = new android.widget.FrameLayout(ctx);
			popupContainer.setClipChildren(false);
			popupContainer.setClipToPadding(false);
			popupContainer.setPadding(shadowPad, shadowPad, shadowPad, shadowPad);
			popupContainer.addView(popupShell, new android.widget.FrameLayout.LayoutParams(popupW, popupH));
			
			android.widget.PopupWindow popup = new android.widget.PopupWindow(
			popupContainer, popupW + shadowPad * 2, popupH + shadowPad * 2, true);
			popup.setOutsideTouchable(true);
			popup.setBackgroundDrawable(new android.graphics.drawable.ColorDrawable(android.graphics.Color.TRANSPARENT));
			if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.LOLLIPOP) {
				popup.setElevation(0f);
			}
			popupContainer.setOnClickListener(v -> {
				try { popup.dismiss(); } catch (Exception ignored) {}
			});
			popup.setOnDismissListener(() -> activePrivacyPopup[0] = null);
			activePrivacyPopup[0] = popup;
			
			int[] anchorLoc = new int[2];
			anchor.getLocationInWindow(anchorLoc);
			int anchorW = anchor.getWidth();
			int anchorH = anchor.getHeight();
			int edgeMargin = Math.round(16f * density);
			boolean isRtl = androidx.core.view.ViewCompat.getLayoutDirection(insetTarget)
			== androidx.core.view.ViewCompat.LAYOUT_DIRECTION_RTL;
			
			int targetX = isRtl ? anchorLoc[0] : (anchorLoc[0] + anchorW - popupW);
			int minX = sysInsets[0] + edgeMargin;
			int maxX = screenWidth - sysInsets[2] - edgeMargin - popupW;
			if (targetX < minX) targetX = minX;
			if (targetX > maxX) targetX = Math.max(minX, maxX);
			int targetY = anchorLoc[1] + anchorH + Math.round(8f * density);
			
			popupShell.setPivotX(Math.max(0f, Math.min(popupW, (anchorLoc[0] + anchorW * 0.5f) - targetX)));
			popupShell.setPivotY(0f);
			popupShell.setScaleX(0.88f);
			popupShell.setScaleY(0.88f);
			popupShell.setAlpha(0f);
			
			popup.showAtLocation(anchor, android.view.Gravity.NO_GRAVITY, targetX - shadowPad, targetY - shadowPad);
			popupShell.animate()
			.scaleX(1f)
			.scaleY(1f)
			.alpha(1f)
			.setDuration(170L)
			.setInterpolator(new android.view.animation.DecelerateInterpolator(1.6f))
			.start();
		};
		
		if (cardPrivacyInfo != null) {
			cardPrivacyInfo.setOnClickListener(privacyClickListener);
		}
		
		// ==================== شريط التحميل الأحمر المتقطع ====================
		class SmoothLoginProgressBar extends android.view.View {
			private final android.graphics.Paint trackPaint = new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG);
			private final android.graphics.Paint fillPaint = new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG);
			
			private float currentFraction = 0f;
			private float sweepCenter = -0.3f;
			private boolean indeterminateMode = false;
			private android.animation.ValueAnimator progressAnim;
			private android.animation.ValueAnimator sweepAnim;
			
			SmoothLoginProgressBar(android.content.Context c) {
				super(c);
				trackPaint.setStyle(android.graphics.Paint.Style.FILL);
				trackPaint.setColor(trackBgColor);
				fillPaint.setStyle(android.graphics.Paint.Style.FILL);
				fillPaint.setColor(ytRedColor);
			}
			
			void setProgressSmooth(int progress0To100) {
				indeterminateMode = false;
				stopSweep();
				float target = Math.max(0f, Math.min(1f, progress0To100 / 100f));
				if (progressAnim != null) progressAnim.cancel();
				progressAnim = android.animation.ValueAnimator.ofFloat(currentFraction, target);
				progressAnim.setDuration(220L);
				progressAnim.setInterpolator(new androidx.interpolator.view.animation.FastOutSlowInInterpolator());
				progressAnim.addUpdateListener(a -> {
					currentFraction = (Float) a.getAnimatedValue();
					invalidate();
				});
				progressAnim.start();
			}
			
			void setIndeterminateSmooth(boolean enabled) {
				if (indeterminateMode == enabled) return;
				indeterminateMode = enabled;
				if (enabled) {
					if (progressAnim != null) progressAnim.cancel();
					if (sweepAnim == null) {
						sweepAnim = android.animation.ValueAnimator.ofFloat(-0.35f, 1.35f);
						sweepAnim.setDuration(1150L);
						sweepAnim.setRepeatCount(android.animation.ValueAnimator.INFINITE);
						sweepAnim.setRepeatMode(android.animation.ValueAnimator.RESTART);
						sweepAnim.setInterpolator(new androidx.interpolator.view.animation.FastOutSlowInInterpolator());
						sweepAnim.addUpdateListener(a -> {
							sweepCenter = (Float) a.getAnimatedValue();
							invalidate();
						});
					}
					if (!sweepAnim.isStarted()) sweepAnim.start();
				} else {
					stopSweep();
				}
			}
			
			private void stopSweep() {
				if (sweepAnim != null && sweepAnim.isStarted()) {
					sweepAnim.cancel();
				}
			}
			
			void resetBar() {
				if (progressAnim != null) progressAnim.cancel();
				stopSweep();
				indeterminateMode = false;
				currentFraction = 0f;
				invalidate();
			}
			
			@Override
			protected void onDraw(android.graphics.Canvas canvas) {
				int w = getWidth();
				int h = getHeight();
				if (w <= 0 || h <= 0) return;
				
				float radius = h / 2f;
				float dashW = 14f * density;
				float gapW = 4.5f * density;
				float step = dashW + gapW;
				
				if (indeterminateMode) {
					float halfWindow = w * 0.20f;
					float centerX = w * sweepCenter;
					for (float x = 0f; x < w; x += step) {
						float segRight = Math.min((float) w, x + dashW);
						if (segRight - x < 2f * density) break;
						canvas.drawRoundRect(x, 0f, segRight, h, radius, radius, trackPaint);
						
						float segMid = (x + segRight) * 0.5f;
						float dist = Math.abs(segMid - centerX);
						if (dist < halfWindow) {
							float intensity = 1f - (dist / halfWindow);
							fillPaint.setAlpha(Math.max(40, Math.min(255, (int) (255 * intensity))));
							canvas.drawRoundRect(x, 0f, segRight, h, radius, radius, fillPaint);
						}
					}
					fillPaint.setAlpha(255);
				} else {
					float activeW = w * currentFraction;
					fillPaint.setAlpha(255);
					for (float x = 0f; x < w; x += step) {
						float segRight = Math.min((float) w, x + dashW);
						if (segRight - x < 2f * density) break;
						canvas.drawRoundRect(x, 0f, segRight, h, radius, radius, trackPaint);
						
						if (activeW > x + 0.5f) {
							float fillRight = Math.min(segRight, activeW);
							if (fillRight - x >= Math.min(radius, segRight - x)) {
								canvas.drawRoundRect(x, 0f, fillRight, h, radius, radius, fillPaint);
							}
						}
					}
				}
			}
			
			@Override
			protected void onDetachedFromWindow() {
				if (progressAnim != null) progressAnim.cancel();
				stopSweep();
				super.onDetachedFromWindow();
			}
		}
		
		final SmoothLoginProgressBar smoothProgressBar = new SmoothLoginProgressBar(ctx);
		if (progressSlot != null) {
			progressSlot.removeAllViews();
			progressSlot.addView(smoothProgressBar, new android.widget.FrameLayout.LayoutParams(
			android.widget.FrameLayout.LayoutParams.MATCH_PARENT,
			android.widget.FrameLayout.LayoutParams.MATCH_PARENT
			));
		}
		
		android.view.View[] pageEntranceViews = new android.view.View[]{
			layoutHeader, cardWebContainer
		};
		for (int i = 0; i < pageEntranceViews.length; i++) {
			android.view.View viewItem = pageEntranceViews[i];
			if (viewItem != null) {
				viewItem.setAlpha(0f);
				viewItem.setTranslationY(14f * density);
				viewItem.animate()
				.alpha(1f)
				.translationY(0f)
				.setDuration(260L)
				.setStartDelay(i * 60L)
				.setInterpolator(new androidx.interpolator.view.animation.FastOutSlowInInterpolator())
				.start();
			}
		}
		
		final java.util.concurrent.atomic.AtomicBoolean isLoginHandled = new java.util.concurrent.atomic.AtomicBoolean(false);
		final android.os.Handler progressUiHandler = new android.os.Handler(android.os.Looper.getMainLooper());
		final Runnable hideProgressRunnable = () -> {
			if (progressSlot != null) {
				progressSlot.animate().cancel();
				progressSlot.animate()
				.alpha(0f)
				.setDuration(180L)
				.withEndAction(() -> {
					progressSlot.setVisibility(android.view.View.GONE);
					progressSlot.setAlpha(1f);
					smoothProgressBar.resetBar();
				})
				.start();
			}
		};
		
		android.view.View.OnClickListener backClickListener = v -> {
			if (!isLoginHandled.get() && webViewLogin != null && webViewLogin.canGoBack()) {
				webViewLogin.goBack();
			} else {
				finish();
			}
		};
		if (cardBack != null) cardBack.setOnClickListener(backClickListener);
		
		final android.view.View decorView = getWindow().getDecorView();
		final android.view.ViewTreeObserver.OnWindowFocusChangeListener windowFocusListener = hasFocus -> {
			if (hasFocus) updateSystemBarAppearance.run();
		};
		if (decorView != null && decorView.getViewTreeObserver().isAlive()) {
			decorView.getViewTreeObserver().addOnWindowFocusChangeListener(windowFocusListener);
		}
		
		if (webViewLogin != null) {
			webViewLogin.setBackgroundColor(surfaceSegment);
			
			final android.webkit.CookieManager cookieManager = android.webkit.CookieManager.getInstance();
			cookieManager.setAcceptCookie(true);
			if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.LOLLIPOP) {
				cookieManager.setAcceptThirdPartyCookies(webViewLogin, true);
			}
			
			final Runnable wipeWebViewSensitiveData = () -> {
				try {
					webViewLogin.stopLoading();
					webViewLogin.loadUrl("about:blank");
					webViewLogin.clearCache(true);
					webViewLogin.clearHistory();
					webViewLogin.clearFormData();
				} catch (Exception ignored) {}
				try {
					android.webkit.WebStorage.getInstance().deleteAllData();
				} catch (Exception ignored) {}
				try {
					if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.LOLLIPOP) {
						cookieManager.removeAllCookies(null);
						cookieManager.flush();
					} else {
						cookieManager.removeAllCookie();
					}
				} catch (Exception ignored) {}
			};
			
			android.webkit.WebSettings settings = webViewLogin.getSettings();
			settings.setJavaScriptEnabled(true);
			settings.setDomStorageEnabled(true);
			settings.setDatabaseEnabled(true);
			settings.setAllowFileAccess(false);
			settings.setAllowContentAccess(false);
			settings.setSaveFormData(false);
			settings.setSupportZoom(true);
			settings.setBuiltInZoomControls(true);
			settings.setDisplayZoomControls(false);
			settings.setLoadWithOverviewMode(true);
			settings.setUseWideViewPort(true);
			
			if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.LOLLIPOP) {
				settings.setMixedContentMode(android.webkit.WebSettings.MIXED_CONTENT_NEVER_ALLOW);
			}
			if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.O) {
				settings.setSafeBrowsingEnabled(true);
			}
			
			String defaultUa = settings.getUserAgentString();
			String cleanUa = (defaultUa != null && !defaultUa.isEmpty())
			? defaultUa.replace("; wv", "")
			: nox.sound.pdv.YouTubeAccountManager.WEB_USER_AGENT;
			settings.setUserAgentString(cleanUa);
			
			webViewLogin.setWebChromeClient(new android.webkit.WebChromeClient() {
				@Override
				public void onProgressChanged(android.webkit.WebView view, int newProgress) {
					if (isLoginHandled.get() || progressSlot == null) return;
					progressUiHandler.removeCallbacks(hideProgressRunnable);
					if (newProgress < 100) {
						progressSlot.animate().cancel();
						progressSlot.setAlpha(1f);
						if (progressSlot.getVisibility() != android.view.View.VISIBLE) {
							progressSlot.setVisibility(android.view.View.VISIBLE);
							progressSlot.setAlpha(0f);
							progressSlot.animate().alpha(1f).setDuration(140L).start();
						}
						smoothProgressBar.setProgressSmooth(newProgress);
					} else {
						smoothProgressBar.setProgressSmooth(100);
						progressUiHandler.postDelayed(hideProgressRunnable, 140L);
					}
				}
			});
			
			webViewLogin.setWebViewClient(new android.webkit.WebViewClient() {
				@Override
				public boolean shouldOverrideUrlLoading(android.webkit.WebView view, String url) {
					if (url == null) return true;
					if ("about:blank".equals(url)) return false;
					return !url.startsWith("https://");
				}
				
				@Override
				public void onPageFinished(android.webkit.WebView view, String url) {
					super.onPageFinished(view, url);
					if (url == null || isLoginHandled.get()) return;
					
					if (url.startsWith("https://music.youtube.com") || url.contains("music.youtube.com")) {
						String musicCookie = cookieManager.getCookie("https://music.youtube.com");
						String youtubeCookie = cookieManager.getCookie("https://www.youtube.com");
						String targetCookie = (musicCookie != null && !musicCookie.isEmpty()) ? musicCookie : youtubeCookie;
						
						if (nox.sound.pdv.YouTubeAccountManager.saveSessionFromCookie(YtLoginActivity.this, targetCookie)) {
							if (isLoginHandled.compareAndSet(false, true)) {
								wipeWebViewSensitiveData.run();
								
								progressUiHandler.removeCallbacks(hideProgressRunnable);
								if (progressSlot != null) {
									progressSlot.animate().cancel();
									progressSlot.setAlpha(1f);
									progressSlot.setVisibility(android.view.View.VISIBLE);
								}
								smoothProgressBar.setIndeterminateSmooth(true);
								
								nox.sound.pdv.YouTubeAccountManager.fetchAccountProfile(
								YtLoginActivity.this,
								new nox.sound.pdv.YouTubeAccountManager.OnAccountProfileListener() {
									@Override
									public void onProfileLoaded(String name, String handle, String avatarUrl) {
										if (!isFinishing() && !isDestroyed()) {
											setResult(RESULT_OK);
											finish();
										}
									}
									
									@Override
									public void onError(String error) {
										if (!isFinishing() && !isDestroyed()) {
											setResult(RESULT_OK);
											finish();
										}
									}
								}
								);
							}
						}
					}
				}
			});
			
			if (decorView != null) {
				decorView.addOnAttachStateChangeListener(new android.view.View.OnAttachStateChangeListener() {
					@Override
					public void onViewAttachedToWindow(android.view.View v) {}
					
					@Override
					public void onViewDetachedFromWindow(android.view.View v) {
						try {
							if (v.getViewTreeObserver().isAlive()) {
								v.getViewTreeObserver().removeOnWindowFocusChangeListener(windowFocusListener);
							}
						} catch (Exception ignored) {}
						if (activePrivacyPopup[0] != null && activePrivacyPopup[0].isShowing()) {
							try { activePrivacyPopup[0].dismiss(); } catch (Exception ignored) {}
						}
						progressUiHandler.removeCallbacksAndMessages(null);
						smoothProgressBar.resetBar();
						try {
							webViewLogin.stopLoading();
							if (webViewLogin.getParent() instanceof android.view.ViewGroup) {
								((android.view.ViewGroup) webViewLogin.getParent()).removeView(webViewLogin);
							}
							webViewLogin.destroy();
						} catch (Exception ignored) {}
					}
				});
			}
			
			webViewLogin.loadUrl(nox.sound.pdv.YouTubeAccountManager.YT_MUSIC_LOGIN_URL);
		}
		
	}
	
}