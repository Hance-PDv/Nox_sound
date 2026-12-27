package nox.sound.pdv;

import android.animation.*;
import android.app.*;
import android.content.*;
import android.content.Intent;
import android.content.res.*;
import android.graphics.*;
import android.graphics.Typeface;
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
import androidx.recyclerview.widget.*;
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
import java.util.regex.*;
import nox.sound.pdv.databinding.*;
import org.json.*;

public class HomeFragmentActivity extends Fragment {
	
	private HomeFragmentBinding binding;
	private double old_size = 0;
	
	private Intent intent = new Intent();
	
	@NonNull
	@Override
	public View onCreateView(@NonNull LayoutInflater _inflater, @Nullable ViewGroup _container, @Nullable Bundle _savedInstanceState) {
		binding = HomeFragmentBinding.inflate(_inflater, _container, false);
		initialize(_savedInstanceState, binding.getRoot());
		initializeLogic();
		return binding.getRoot();
	}
	
	private void initialize(Bundle _savedInstanceState, View _view) {
		binding.scrollViewPage.setVerticalFadingEdgeEnabled(true);
		binding.scrollViewPage.setFadingEdgeLength(70);
		
		binding.tvFlowHeaderTitle.setTypeface(Typeface.createFromAsset(getContext().getAssets(),"fonts/bold.ttf"), 1);
	}
	
	private void initializeLogic() {
	}
	
	@Override
	public void onResume() {
		super.onResume();
		final android.view.View root = getView();
		if (root != null && isAdded()) {
			final androidx.core.widget.NestedScrollView scrollViewPage = root.findViewById(R.id.scrollViewPage);
			if (scrollViewPage != null) {
				try { nox.sound.pdv.IosBounceHelper.attach(scrollViewPage); } catch (Throwable ignored) {}
			}
			
			final android.widget.TextView tvFlowHeaderTitle = root.findViewById(R.id.tvFlowHeaderTitle);
			final android.widget.ProgressBar progressHomeLoading = root.findViewById(R.id.progressHomeLoading);
			final android.widget.LinearLayout layoutHomeSkeleton = root.findViewById(R.id.layoutHomeSkeleton);
			final android.widget.LinearLayout layoutSmartShelves = root.findViewById(R.id.layoutSmartShelves);
			final androidx.recyclerview.widget.RecyclerView rvHomeShelves = root.findViewById(R.id.rvHomeShelves);
			
			final android.view.View noMusicFoundLayout = root.findViewById(R.id.NoMusicFoundLayout);
			final android.widget.ImageView ivEmptyIcon = root.findViewById(R.id.imageview4);
			final android.widget.TextView tvEmptyTitle = root.findViewById(R.id.textview13);
			final android.widget.TextView tvEmptyDesc = root.findViewById(R.id.textview14);
			final android.view.View btnGoSettings = root.findViewById(R.id.btnGoSettings);
			final android.widget.TextView tvActionBtn = root.findViewById(R.id.textview15);
			
			final float density = getResources().getDisplayMetrics().density;
			final int screenWidth = getResources().getDisplayMetrics().widthPixels;
			final int screenHeight = getResources().getDisplayMetrics().heightPixels;
			
			final int bgColor = androidx.core.content.ContextCompat.getColor(root.getContext(), R.color.lumina_bg);
			final int primaryColor = androidx.core.content.ContextCompat.getColor(root.getContext(), R.color.lumina_primary);
			final int onPrimaryColor = androidx.core.graphics.ColorUtils.calculateLuminance(primaryColor) > 0.45
			? 0xFF10131A : 0xFFFFFFFF;
			final int ytRedColor = 0xFFFF0033;
			final int cardColor = androidx.core.content.ContextCompat.getColor(root.getContext(), R.color.lumina_card);
			final int textPrimaryColor = androidx.core.content.ContextCompat.getColor(root.getContext(), R.color.lumina_text_primary);
			final int textSecondaryColor = androidx.core.content.ContextCompat.getColor(root.getContext(), R.color.lumina_text_secondary);
			
			final boolean isLightTheme = androidx.core.graphics.ColorUtils.calculateLuminance(bgColor) > 0.5;
			
			final int surfaceHairline;
			final int accentBadgeBg;
			final int neutralBadgeBg;
			final int floatFill;
			final int popupTileColor;
			final int popupRippleColor;
			
			if (isLightTheme) {
				surfaceHairline = androidx.core.graphics.ColorUtils.setAlphaComponent(0xFF000000, 20);
				accentBadgeBg = androidx.core.graphics.ColorUtils.setAlphaComponent(primaryColor, 28);
				neutralBadgeBg = androidx.core.graphics.ColorUtils.setAlphaComponent(textPrimaryColor, 16);
				floatFill = androidx.core.graphics.ColorUtils.blendARGB(bgColor, 0xFFFFFFFF, 0.92f);
				popupTileColor = androidx.core.graphics.ColorUtils.blendARGB(floatFill, 0xFF000000, 0.045f);
				popupRippleColor = androidx.core.graphics.ColorUtils.setAlphaComponent(textPrimaryColor, 24);
			} else {
				surfaceHairline = androidx.core.graphics.ColorUtils.setAlphaComponent(0xFFFFFFFF, 22);
				accentBadgeBg = androidx.core.graphics.ColorUtils.setAlphaComponent(primaryColor, 38);
				neutralBadgeBg = androidx.core.graphics.ColorUtils.setAlphaComponent(textPrimaryColor, 20);
				floatFill = androidx.core.graphics.ColorUtils.blendARGB(bgColor, 0xFFFFFFFF, 0.11f);
				popupTileColor = androidx.core.graphics.ColorUtils.blendARGB(floatFill, 0xFFFFFFFF, 0.06f);
				popupRippleColor = androidx.core.graphics.ColorUtils.setAlphaComponent(textPrimaryColor, 30);
			}
			
			android.graphics.Typeface loadedBold = null;
			android.graphics.Typeface loadedRegular = null;
			try {
				loadedBold = android.graphics.Typeface.createFromAsset(root.getContext().getAssets(), "fonts/bold.ttf");
				loadedRegular = android.graphics.Typeface.createFromAsset(root.getContext().getAssets(), "fonts/regular.ttf");
			} catch (Exception ignored) {}
			final android.graphics.Typeface tfBold = loadedBold;
			final android.graphics.Typeface tfRegular = loadedRegular;
			
			if (tfBold != null) {
				if (tvFlowHeaderTitle != null) tvFlowHeaderTitle.setTypeface(tfBold, android.graphics.Typeface.BOLD);
				if (tvEmptyTitle != null) tvEmptyTitle.setTypeface(tfBold, android.graphics.Typeface.BOLD);
				if (tvActionBtn != null) tvActionBtn.setTypeface(tfBold, android.graphics.Typeface.BOLD);
			}
			if (tfRegular != null) {
				if (tvEmptyDesc != null) tvEmptyDesc.setTypeface(tfRegular, android.graphics.Typeface.NORMAL);
			}
			
			final android.util.TypedValue tvRipple = new android.util.TypedValue();
			root.getContext().getTheme().resolveAttribute(android.R.attr.selectableItemBackground, tvRipple, true);
			final int rippleResId = tvRipple.resourceId;
			
			final android.util.TypedValue tvBorderlessRipple = new android.util.TypedValue();
			root.getContext().getTheme().resolveAttribute(android.R.attr.selectableItemBackgroundBorderless, tvBorderlessRipple, true);
			final int borderlessRippleResId = tvBorderlessRipple.resourceId;
			
			if (progressHomeLoading != null) {
				progressHomeLoading.setVisibility(android.view.View.GONE);
			}
			
			if (noMusicFoundLayout != null) {
				android.graphics.drawable.GradientDrawable emptyBg = new android.graphics.drawable.GradientDrawable();
				emptyBg.setColor(cardColor);
				emptyBg.setCornerRadius(20f * density);
				emptyBg.setStroke((int) (1f * density), (textSecondaryColor & 0x00FFFFFF) | 0x22000000);
				noMusicFoundLayout.setBackground(emptyBg);
			}
			
			// ==================== استرجاع وحفظ حالة الشاشة عبر التنقل بين التبويبات ====================
			java.util.HashMap<String, Object> tempStateHolder = null;
			android.view.View hostRootView = root.getRootView();
			if (hostRootView != null) {
				Object existingTag = hostRootView.getTag(R.id.scrollViewPage);
				if (existingTag instanceof java.util.HashMap) {
					tempStateHolder = (java.util.HashMap<String, Object>) existingTag;
				} else {
					tempStateHolder = new java.util.HashMap<>();
					hostRootView.setTag(R.id.scrollViewPage, tempStateHolder);
				}
			} else {
				tempStateHolder = new java.util.HashMap<>();
			}
			
			if (!(tempStateHolder.get("shelves") instanceof java.util.ArrayList)) {
				tempStateHolder.put("shelves", new java.util.ArrayList<nox.sound.pdv.YouTubeLibraryManager.HomeShelf>());
			}
			if (!(tempStateHolder.get("scrollY") instanceof int[])) {
				tempStateHolder.put("scrollY", new int[]{0});
			}
			if (!(tempStateHolder.get("hStates") instanceof java.util.HashMap)) {
				tempStateHolder.put("hStates", new java.util.HashMap<String, android.os.Parcelable>());
			}
			if (!(tempStateHolder.get("loggedIn") instanceof boolean[])) {
				tempStateHolder.put("loggedIn", new boolean[]{nox.sound.pdv.YouTubeAccountManager.isLoggedIn(root.getContext())});
			}
			if (!(tempStateHolder.get("guestIntroPlayed") instanceof boolean[])) {
				tempStateHolder.put("guestIntroPlayed", new boolean[]{false});
			}
			
			final java.util.ArrayList<nox.sound.pdv.YouTubeLibraryManager.HomeShelf> homeShelvesData =
			(java.util.ArrayList<nox.sound.pdv.YouTubeLibraryManager.HomeShelf>) tempStateHolder.get("shelves");
			final int[] savedScrollY = (int[]) tempStateHolder.get("scrollY");
			final java.util.HashMap<String, android.os.Parcelable> horizontalScrollStates =
			(java.util.HashMap<String, android.os.Parcelable>) tempStateHolder.get("hStates");
			final boolean[] lastKnownLoggedIn = (boolean[]) tempStateHolder.get("loggedIn");
			final boolean[] guestIntroPlayed = (boolean[]) tempStateHolder.get("guestIntroPlayed");
			final boolean[] restoringScroll = {false};
			
			// ==================== أيقونات مرسومة بالـ Canvas (الثلاث نقاط + Play Now + Play Next) ====================
			class MoreVertIconDrawable extends android.graphics.drawable.Drawable {
				private final android.graphics.Paint p = new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG);
				
				MoreVertIconDrawable(int color) {
					p.setColor(color);
					p.setStyle(android.graphics.Paint.Style.FILL);
				}
				
				@Override
				public void draw(android.graphics.Canvas c) {
					float cx = getBounds().width() * 0.5f;
					float cy = getBounds().height() * 0.5f;
					float r = 1.65f * density;
					float gap = 5.2f * density;
					c.drawCircle(cx, cy - gap, r, p);
					c.drawCircle(cx, cy, r, p);
					c.drawCircle(cx, cy + gap, r, p);
				}
				
				@Override public void setAlpha(int alpha) { p.setAlpha(alpha); }
				@Override public void setColorFilter(android.graphics.ColorFilter cf) { p.setColorFilter(cf); }
				@Override public int getOpacity() { return android.graphics.PixelFormat.TRANSLUCENT; }
			}
			
			class PlayNowIconDrawable extends android.graphics.drawable.Drawable {
				private final android.graphics.Paint p = new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG);
				private final android.graphics.Path tri = new android.graphics.Path();
				
				PlayNowIconDrawable(int color) {
					p.setColor(color);
					p.setStyle(android.graphics.Paint.Style.FILL);
					p.setPathEffect(new android.graphics.CornerPathEffect(2.0f * density));
				}
				
				@Override
				public void draw(android.graphics.Canvas c) {
					float w = getBounds().width();
					float h = getBounds().height();
					tri.reset();
					tri.moveTo(w * 0.28f, h * 0.20f);
					tri.lineTo(w * 0.80f, h * 0.50f);
					tri.lineTo(w * 0.28f, h * 0.80f);
					tri.close();
					c.drawPath(tri, p);
				}
				
				@Override public void setAlpha(int alpha) { p.setAlpha(alpha); }
				@Override public void setColorFilter(android.graphics.ColorFilter cf) { p.setColorFilter(cf); }
				@Override public int getOpacity() { return android.graphics.PixelFormat.TRANSLUCENT; }
			}
			
			class PlayNextIconDrawable extends android.graphics.drawable.Drawable {
				private final android.graphics.Paint fillPaint = new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG);
				private final android.graphics.Paint linePaint = new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG);
				private final android.graphics.Path tri = new android.graphics.Path();
				
				PlayNextIconDrawable(int color) {
					fillPaint.setColor(color);
					fillPaint.setStyle(android.graphics.Paint.Style.FILL);
					fillPaint.setPathEffect(new android.graphics.CornerPathEffect(1.4f * density));
					
					linePaint.setColor(color);
					linePaint.setStyle(android.graphics.Paint.Style.STROKE);
					linePaint.setStrokeWidth(1.8f * density);
					linePaint.setStrokeCap(android.graphics.Paint.Cap.ROUND);
				}
				
				@Override
				public void draw(android.graphics.Canvas c) {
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
				public void setColorFilter(android.graphics.ColorFilter cf) {
					fillPaint.setColorFilter(cf);
					linePaint.setColorFilter(cf);
				}
				
				@Override public int getOpacity() { return android.graphics.PixelFormat.TRANSLUCENT; }
			}
			
			// ==================== واجهة تسجيل الدخول للزوار (ثابتة بدون إعادة رسم أو رمشة عند العودة) ====================
			class YtHaloDrawable extends android.graphics.drawable.Drawable {
				private final android.graphics.Paint glowPaint = new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG);
				private final android.graphics.Paint ringPaint = new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG);
				private final android.graphics.Paint corePaint = new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG);
				private float pulse = 0f;
				
				YtHaloDrawable() {
					ringPaint.setStyle(android.graphics.Paint.Style.STROKE);
					ringPaint.setStrokeWidth(1.5f * density);
					corePaint.setStyle(android.graphics.Paint.Style.FILL);
					corePaint.setColor((ytRedColor & 0x00FFFFFF) | 0x22000000);
				}
				
				void setPulse(float p) {
					this.pulse = p;
					invalidateSelf();
				}
				
				@Override
				protected void onBoundsChange(android.graphics.Rect bounds) {
					super.onBoundsChange(bounds);
					float cx = bounds.width() * 0.5f;
					float cy = bounds.height() * 0.5f;
					float maxR = Math.min(cx, cy);
					if (maxR > 0f) {
						glowPaint.setShader(new android.graphics.RadialGradient(
						cx, cy, maxR,
						new int[]{
							(ytRedColor & 0x00FFFFFF) | 0x38000000,
							(ytRedColor & 0x00FFFFFF) | 0x12000000,
							0x00000000
						},
						new float[]{0f, 0.55f, 1f},
						android.graphics.Shader.TileMode.CLAMP
						));
					}
				}
				
				@Override
				public void draw(android.graphics.Canvas c) {
					float cx = getBounds().width() * 0.5f;
					float cy = getBounds().height() * 0.5f;
					float maxR = Math.min(cx, cy);
					if (maxR <= 0f) return;
					
					float scale = 0.84f + 0.16f * pulse;
					glowPaint.setAlpha((int) ((0.65f + 0.35f * pulse) * 255f));
					c.save();
					c.scale(scale, scale, cx, cy);
					c.drawCircle(cx, cy, maxR, glowPaint);
					c.restore();
					
					float coreR = maxR * 0.62f;
					c.drawCircle(cx, cy, coreR, corePaint);
					
					int ringAlpha = (int) ((0.42f - 0.28f * pulse) * 255f);
					ringPaint.setColor((ytRedColor & 0x00FFFFFF) | (Math.max(15, ringAlpha) << 24));
					c.drawCircle(cx, cy, coreR + (maxR * 0.22f * pulse), ringPaint);
				}
				
				@Override public void setAlpha(int alpha) {}
				@Override public void setColorFilter(android.graphics.ColorFilter cf) {}
				@Override public int getOpacity() { return android.graphics.PixelFormat.TRANSLUCENT; }
			}
			
			class GuestLoginViewController {
				android.widget.LinearLayout container;
				android.widget.LinearLayout cardBox;
				android.widget.FrameLayout iconEmblem;
				android.widget.ImageView ivYtIcon;
				android.widget.TextView tvTitle;
				android.widget.TextView tvDesc;
				android.widget.LinearLayout btnSignIn;
				YtHaloDrawable haloDrawable;
				android.animation.ValueAnimator pulseAnimator;
				
				void attach(android.view.ViewGroup parentGroup) {
					if (parentGroup == null) return;
					if (layoutSmartShelves != null) {
						android.view.View oldBanner = layoutSmartShelves.findViewWithTag("NOX_GUEST_BANNER");
						if (oldBanner != null) layoutSmartShelves.removeView(oldBanner);
					}
					
					final String guestTag = "NOX_GUEST_LOGIN_STATE";
					android.view.View existing = parentGroup.findViewWithTag(guestTag);
					if (existing instanceof android.widget.LinearLayout) {
						Object savedRefs = existing.getTag(R.id.tvFlowHeaderTitle);
						if (savedRefs instanceof Object[]) {
							Object[] refs = (Object[]) savedRefs;
							container = (android.widget.LinearLayout) existing;
							cardBox = (android.widget.LinearLayout) refs[0];
							iconEmblem = (android.widget.FrameLayout) refs[1];
							ivYtIcon = (android.widget.ImageView) refs[2];
							btnSignIn = (android.widget.LinearLayout) refs[3];
							haloDrawable = (YtHaloDrawable) refs[4];
							return;
						}
						parentGroup.removeView(existing);
					}
					
					android.content.Context ctx = parentGroup.getContext();
					container = new android.widget.LinearLayout(ctx);
					container.setTag(guestTag);
					container.setOrientation(android.widget.LinearLayout.VERTICAL);
					container.setGravity(android.view.Gravity.CENTER);
					container.setPadding((int) (20 * density), (int) (36 * density), (int) (20 * density), (int) (48 * density));
					container.setMinimumHeight((int) (screenHeight * 0.62f));
					container.setVisibility(android.view.View.GONE);
					
					cardBox = new android.widget.LinearLayout(ctx);
					cardBox.setOrientation(android.widget.LinearLayout.VERTICAL);
					cardBox.setGravity(android.view.Gravity.CENTER_HORIZONTAL);
					cardBox.setPadding((int) (24 * density), (int) (30 * density), (int) (24 * density), (int) (28 * density));
					
					android.graphics.drawable.GradientDrawable cardBg = new android.graphics.drawable.GradientDrawable();
					cardBg.setColor(cardColor);
					cardBg.setCornerRadius(24f * density);
					cardBg.setStroke((int) (1.2f * density), (ytRedColor & 0x00FFFFFF) | 0x2E000000);
					cardBox.setBackground(cardBg);
					if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.LOLLIPOP) {
						cardBox.setElevation(4f * density);
					}
					
					// 1. شعار أيقونة ic_yt مع الهالة المتوهجة
					iconEmblem = new android.widget.FrameLayout(ctx);
					haloDrawable = new YtHaloDrawable();
					iconEmblem.setBackground(haloDrawable);
					
					ivYtIcon = new android.widget.ImageView(ctx);
					ivYtIcon.setImageResource(R.drawable.ic_yt);
					ivYtIcon.setScaleType(android.widget.ImageView.ScaleType.FIT_CENTER);
					android.widget.FrameLayout.LayoutParams ytLp =
					new android.widget.FrameLayout.LayoutParams((int) (44 * density), (int) (44 * density));
					ytLp.gravity = android.view.Gravity.CENTER;
					iconEmblem.addView(ivYtIcon, ytLp);
					
					android.widget.LinearLayout.LayoutParams emblemLp =
					new android.widget.LinearLayout.LayoutParams((int) (104 * density), (int) (104 * density));
					emblemLp.bottomMargin = (int) (14 * density);
					cardBox.addView(iconEmblem, emblemLp);
					
					// 2. العنوان
					tvTitle = new android.widget.TextView(ctx);
					tvTitle.setText("Personalize your Home");
					tvTitle.setTextColor(textPrimaryColor);
					tvTitle.setTextSize(19f);
					tvTitle.setGravity(android.view.Gravity.CENTER);
					if (tfBold != null) tvTitle.setTypeface(tfBold, android.graphics.Typeface.BOLD);
					else tvTitle.setTypeface(null, android.graphics.Typeface.BOLD);
					android.widget.LinearLayout.LayoutParams titleLp = new android.widget.LinearLayout.LayoutParams(
					android.view.ViewGroup.LayoutParams.WRAP_CONTENT, android.view.ViewGroup.LayoutParams.WRAP_CONTENT
					);
					titleLp.bottomMargin = (int) (6 * density);
					cardBox.addView(tvTitle, titleLp);
					
					// 3. وصف سطر بسيط
					tvDesc = new android.widget.TextView(ctx);
					tvDesc.setText("Sign in to sync mixes, history & likes");
					tvDesc.setTextColor(textSecondaryColor);
					tvDesc.setTextSize(13f);
					tvDesc.setSingleLine(true);
					tvDesc.setEllipsize(android.text.TextUtils.TruncateAt.END);
					tvDesc.setGravity(android.view.Gravity.CENTER);
					if (tfRegular != null) tvDesc.setTypeface(tfRegular, android.graphics.Typeface.NORMAL);
					android.widget.LinearLayout.LayoutParams descLp = new android.widget.LinearLayout.LayoutParams(
					android.view.ViewGroup.LayoutParams.WRAP_CONTENT, android.view.ViewGroup.LayoutParams.WRAP_CONTENT
					);
					descLp.bottomMargin = (int) (24 * density);
					cardBox.addView(tvDesc, descLp);
					
					// 4. زر تسجيل الدخول الواضح والبارز
					btnSignIn = new android.widget.LinearLayout(ctx);
					btnSignIn.setOrientation(android.widget.LinearLayout.HORIZONTAL);
					btnSignIn.setGravity(android.view.Gravity.CENTER);
					btnSignIn.setClickable(true);
					btnSignIn.setFocusable(true);
					btnSignIn.setPadding((int) (26 * density), (int) (13 * density), (int) (28 * density), (int) (13 * density));
					
					android.graphics.drawable.GradientDrawable btnBg = new android.graphics.drawable.GradientDrawable();
					btnBg.setColor(primaryColor);
					btnBg.setCornerRadius(26f * density);
					btnSignIn.setBackground(btnBg);
					if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.LOLLIPOP) {
						btnSignIn.setElevation(6f * density);
					}
					
					android.widget.ImageView btnIcon = new android.widget.ImageView(ctx);
					btnIcon.setImageResource(R.drawable.ic_yt);
					btnIcon.setScaleType(android.widget.ImageView.ScaleType.FIT_CENTER);
					android.widget.LinearLayout.LayoutParams bIconLp =
					new android.widget.LinearLayout.LayoutParams((int) (20 * density), (int) (20 * density));
					bIconLp.setMarginEnd((int) (10 * density));
					btnSignIn.addView(btnIcon, bIconLp);
					
					android.widget.TextView tvBtnLabel = new android.widget.TextView(ctx);
					tvBtnLabel.setText("Sign In");
					tvBtnLabel.setTextColor(onPrimaryColor);
					tvBtnLabel.setTextSize(14.5f);
					if (tfBold != null) tvBtnLabel.setTypeface(tfBold, android.graphics.Typeface.BOLD);
					else tvBtnLabel.setTypeface(null, android.graphics.Typeface.BOLD);
					btnSignIn.addView(tvBtnLabel);
					
					btnSignIn.setOnTouchListener((v, event) -> {
						int action = event.getActionMasked();
						if (action == android.view.MotionEvent.ACTION_DOWN) {
							v.animate().scaleX(0.94f).scaleY(0.94f).setDuration(90L).start();
						} else if (action == android.view.MotionEvent.ACTION_UP || action == android.view.MotionEvent.ACTION_CANCEL) {
							v.animate().scaleX(1f).scaleY(1f).setDuration(180L)
							.setInterpolator(new android.view.animation.OvershootInterpolator(1.6f)).start();
						}
						return false;
					});
					
					btnSignIn.setOnClickListener(v -> {
						android.content.Context c = v.getContext();
						if (c == null) return;
						try {
							c.startActivity(new android.content.Intent(c, nox.sound.pdv.YtLoginActivity.class));
						} catch (Exception e) {
							try {
								c.startActivity(new android.content.Intent(c, nox.sound.pdv.SettingActivity.class));
							} catch (Exception ignored) {}
						}
					});
					
					android.widget.LinearLayout.LayoutParams btnLp = new android.widget.LinearLayout.LayoutParams(
					android.view.ViewGroup.LayoutParams.MATCH_PARENT, android.view.ViewGroup.LayoutParams.WRAP_CONTENT
					);
					btnLp.setMargins((int) (12 * density), 0, (int) (12 * density), 0);
					cardBox.addView(btnSignIn, btnLp);
					
					int maxCardW = Math.min(screenWidth - (int) (40 * density), (int) (360 * density));
					container.addView(cardBox, new android.widget.LinearLayout.LayoutParams(
					maxCardW, android.view.ViewGroup.LayoutParams.WRAP_CONTENT
					));
					
					container.setTag(R.id.tvFlowHeaderTitle, new Object[]{cardBox, iconEmblem, ivYtIcon, btnSignIn, haloDrawable});
					parentGroup.addView(container, new android.widget.LinearLayout.LayoutParams(
					android.view.ViewGroup.LayoutParams.MATCH_PARENT, android.view.ViewGroup.LayoutParams.WRAP_CONTENT
					));
				}
				
				void show() {
					if (container == null) return;
					if (container.getVisibility() != android.view.View.VISIBLE) {
						container.setVisibility(android.view.View.VISIBLE);
					}
					
					if (guestIntroPlayed[0]) {
						if (cardBox.getAlpha() != 1f || cardBox.getTranslationY() != 0f) {
							cardBox.animate().cancel();
							cardBox.setAlpha(1f);
							cardBox.setTranslationY(0f);
						}
						if (iconEmblem.getAlpha() != 1f || iconEmblem.getScaleX() != 1f) {
							iconEmblem.animate().cancel();
							iconEmblem.setAlpha(1f);
							iconEmblem.setScaleX(1f);
							iconEmblem.setScaleY(1f);
						}
						if (btnSignIn.getAlpha() != 1f || btnSignIn.getTranslationY() != 0f) {
							btnSignIn.animate().cancel();
							btnSignIn.setAlpha(1f);
							btnSignIn.setTranslationY(0f);
						}
						startPulse();
						return;
					}
					
					guestIntroPlayed[0] = true;
					
					cardBox.animate().cancel();
					iconEmblem.animate().cancel();
					btnSignIn.animate().cancel();
					
					cardBox.setAlpha(0f);
					cardBox.setTranslationY(20f * density);
					cardBox.animate()
					.alpha(1f)
					.translationY(0f)
					.setDuration(300L)
					.setInterpolator(new androidx.interpolator.view.animation.FastOutSlowInInterpolator())
					.start();
					
					iconEmblem.setScaleX(0.72f);
					iconEmblem.setScaleY(0.72f);
					iconEmblem.setAlpha(0f);
					iconEmblem.animate()
					.scaleX(1f)
					.scaleY(1f)
					.alpha(1f)
					.setStartDelay(70L)
					.setDuration(360L)
					.setInterpolator(new android.view.animation.OvershootInterpolator(1.4f))
					.start();
					
					btnSignIn.setAlpha(0f);
					btnSignIn.setTranslationY(10f * density);
					btnSignIn.animate()
					.alpha(1f)
					.translationY(0f)
					.setStartDelay(130L)
					.setDuration(280L)
					.setInterpolator(new androidx.interpolator.view.animation.FastOutSlowInInterpolator())
					.start();
					
					startPulse();
				}
				
				void hide() {
					stopPulse();
					if (container != null && container.getVisibility() != android.view.View.GONE) {
						container.setVisibility(android.view.View.GONE);
					}
				}
				
				void startPulse() {
					if (pulseAnimator != null && pulseAnimator.isRunning()) return;
					pulseAnimator = android.animation.ValueAnimator.ofFloat(0f, 1f);
					pulseAnimator.setDuration(2200L);
					pulseAnimator.setRepeatCount(android.animation.ValueAnimator.INFINITE);
					pulseAnimator.setRepeatMode(android.animation.ValueAnimator.REVERSE);
					pulseAnimator.setInterpolator(new android.view.animation.AccelerateDecelerateInterpolator());
					pulseAnimator.addUpdateListener(a -> {
						float val = (Float) a.getAnimatedValue();
						if (haloDrawable != null) haloDrawable.setPulse(val);
						if (ivYtIcon != null) {
							float s = 1f + 0.055f * val;
							ivYtIcon.setScaleX(s);
							ivYtIcon.setScaleY(s);
							ivYtIcon.setTranslationY(-2f * density * val);
						}
					});
					pulseAnimator.start();
				}
				
				void stopPulse() {
					if (pulseAnimator != null) {
						pulseAnimator.cancel();
						pulseAnimator = null;
					}
				}
			}
			
			final GuestLoginViewController guestLoginController = new GuestLoginViewController();
			if (layoutSmartShelves != null && layoutSmartShelves.getParent() instanceof android.view.ViewGroup) {
				guestLoginController.attach((android.view.ViewGroup) layoutSmartShelves.getParent());
			}
			
			// ==================== شارة التحديث بالسحب (Material Morph Pull-to-Refresh) ====================
			class MaterialMorphBadge extends android.widget.FrameLayout {
				private final android.graphics.Paint paint = new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG);
				private final android.graphics.Path path = new android.graphics.Path();
				private final android.view.View shapeCanvas;
				private final boolean autoSpinOnVisible;
				private android.animation.ValueAnimator spinAnimator;
				private float morphProgress = 0f;
				private float rotationDeg = 0f;
				
				MaterialMorphBadge(android.content.Context ctx, boolean autoSpin) {
					super(ctx);
					this.autoSpinOnVisible = autoSpin;
					paint.setStyle(android.graphics.Paint.Style.FILL);
					paint.setColor(onPrimaryColor);
					
					android.graphics.drawable.GradientDrawable circleBg = new android.graphics.drawable.GradientDrawable();
					circleBg.setShape(android.graphics.drawable.GradientDrawable.OVAL);
					circleBg.setColor(primaryColor);
					setBackground(circleBg);
					
					shapeCanvas = new android.view.View(ctx) {
						@Override
						protected void onDraw(android.graphics.Canvas canvas) {
							float cx = getWidth() * 0.5f;
							float cy = getHeight() * 0.5f;
							float r = Math.min(cx, cy) * 0.90f;
							if (r <= 0f) return;
							
							int base = (int) Math.floor(morphProgress);
							float rawT = morphProgress - base;
							float t = rawT * rawT * (3f - 2f * rawT);
							
							path.reset();
							final int steps = 48;
							for (int i = 0; i <= steps; i++) {
								float th = (float) (2.0 * Math.PI * i / steps);
								float rad = evalRadius(base, th, r) + (evalRadius(base + 1, th, r) - evalRadius(base, th, r)) * t;
								float x = rad * (float) Math.cos(th);
								float y = rad * (float) Math.sin(th);
								if (i == 0) path.moveTo(x, y);
								else path.lineTo(x, y);
							}
							path.close();
							
							canvas.save();
							canvas.translate(cx, cy);
							canvas.rotate(rotationDeg);
							canvas.drawPath(path, paint);
							canvas.restore();
						}
					};
					android.widget.FrameLayout.LayoutParams lp =
					new android.widget.FrameLayout.LayoutParams((int) (24 * density), (int) (24 * density));
					lp.gravity = android.view.Gravity.CENTER;
					addView(shapeCanvas, lp);
				}
				
				private float evalRadius(int shapeIdx, float th, float r) {
					int idx = ((shapeIdx % 6) + 6) % 6;
					if (idx == 0) {
						double c = Math.cos(th), s = Math.sin(th);
						return (float) (r * 0.64 / Math.sqrt(0.4096 * s * s + c * c));
					} else if (idx == 1) {
						double p = Math.pow(Math.abs(Math.cos(th)), 3.6) + Math.pow(Math.abs(Math.sin(th)), 3.6);
						return (float) (r * 0.90 * Math.pow(p, -1.0 / 3.6));
					}
					float f = idx == 2 ? (0.80f + 0.20f * (float) Math.cos(4.0 * th))
					: idx == 3 ? (0.85f + 0.15f * (float) Math.cos(7.0 * th))
					: idx == 4 ? (0.78f + 0.22f * (float) Math.cos(4.0 * th + Math.PI))
					: (0.86f + 0.14f * (float) Math.cos(6.0 * th));
					return r * f;
				}
				
				void updateMorph(float morph, float rotation) {
					this.morphProgress = morph;
					this.rotationDeg = rotation;
					shapeCanvas.invalidate();
				}
				
				void startSpin() {
					if (spinAnimator != null && spinAnimator.isRunning()) return;
					spinAnimator = android.animation.ValueAnimator.ofFloat(0f, 6f);
					spinAnimator.setDuration(2800L);
					spinAnimator.setRepeatCount(android.animation.ValueAnimator.INFINITE);
					spinAnimator.setInterpolator(new android.view.animation.LinearInterpolator());
					spinAnimator.addUpdateListener(a -> {
						float v = (float) a.getAnimatedValue();
						updateMorph(v, v * 300f);
					});
					spinAnimator.start();
				}
				
				void stopSpin() {
					if (spinAnimator != null) {
						spinAnimator.cancel();
						spinAnimator = null;
					}
				}
				
				@Override
				protected void onVisibilityChanged(android.view.View changedView, int visibility) {
					super.onVisibilityChanged(changedView, visibility);
					if (autoSpinOnVisible) {
						if (visibility == android.view.View.VISIBLE) startSpin();
						else stopSpin();
					}
				}
				
				@Override
				protected void onDetachedFromWindow() {
					stopSpin();
					super.onDetachedFromWindow();
				}
			}
			
			class MaterialPullRefreshLayout extends android.widget.FrameLayout {
				private final androidx.core.widget.NestedScrollView scroll;
				private final MaterialMorphBadge badge;
				private final float triggerDistance = 76f * density;
				private final float maxPullDistance = 132f * density;
				private final float hiddenY = -60f * density;
				private final float restingY = 18f * density;
				private final int touchSlop;
				
				private float downX, downY, pullOffset;
				private boolean dragging, horizontalGesture, refreshing;
				private Runnable onRefreshListener;
				
				MaterialPullRefreshLayout(android.content.Context ctx, androidx.core.widget.NestedScrollView s) {
					super(ctx);
					this.scroll = s;
					this.touchSlop = android.view.ViewConfiguration.get(ctx).getScaledTouchSlop();
					setClipChildren(false);
					setClipToPadding(false);
					
					badge = new MaterialMorphBadge(ctx, false);
					badge.setElevation(8f * density);
					badge.setTranslationZ(8f * density);
					badge.setTranslationY(hiddenY);
					badge.setScaleX(0.55f);
					badge.setScaleY(0.55f);
					badge.setAlpha(0f);
					
					int size = (int) (46 * density);
					android.widget.FrameLayout.LayoutParams lp = new android.widget.FrameLayout.LayoutParams(size, size);
					lp.gravity = android.view.Gravity.TOP | android.view.Gravity.CENTER_HORIZONTAL;
					addView(badge, lp);
				}
				
				void setOnRefreshListener(Runnable listener) {
					this.onRefreshListener = listener;
				}
				
				private void updatePull(float pull) {
					badge.bringToFront();
					float progress = Math.min(1.45f, Math.max(0f, pull / triggerDistance));
					float clamped = Math.min(1f, progress);
					badge.setTranslationY(hiddenY + (restingY - hiddenY + (pull * 0.24f)) * clamped);
					badge.setScaleX(0.55f + 0.45f * clamped);
					badge.setScaleY(0.55f + 0.45f * clamped);
					badge.setAlpha(clamped);
					if (scroll != null) scroll.setTranslationY(pull * 0.28f);
					badge.updateMorph(progress * 2.4f, progress * 270f);
				}
				
				void startRefreshing() {
					if (refreshing) return;
					refreshing = true;
					badge.bringToFront();
					badge.animate().cancel();
					badge.animate().translationY(restingY).scaleX(1f).scaleY(1f).alpha(1f).setDuration(180L).start();
					if (scroll != null) scroll.animate().translationY(0f).setDuration(180L).start();
					badge.startSpin();
				}
				
				void stopRefreshing() {
					refreshing = false;
					pullOffset = 0f;
					badge.stopSpin();
					if (scroll != null && scroll.getTranslationY() != 0f) {
						scroll.animate().translationY(0f).setDuration(180L).start();
					}
					badge.animate().cancel();
					badge.animate().translationY(hiddenY).scaleX(0.55f).scaleY(0.55f).alpha(0f).setDuration(200L).start();
				}
				
				@Override
				public boolean onInterceptTouchEvent(android.view.MotionEvent ev) {
					if (!nox.sound.pdv.YouTubeAccountManager.isLoggedIn(getContext())) return false;
					if (refreshing || scroll == null || scroll.getScrollY() > 0) return false;
					int action = ev.getActionMasked();
					if (action == android.view.MotionEvent.ACTION_DOWN) {
						downX = ev.getX();
						downY = ev.getY();
						dragging = false;
						horizontalGesture = false;
					} else if (action == android.view.MotionEvent.ACTION_MOVE) {
						if (horizontalGesture) return false;
						float dx = ev.getX() - downX;
						float dy = ev.getY() - downY;
						if (Math.abs(dx) > touchSlop && Math.abs(dx) > Math.abs(dy)) {
							horizontalGesture = true;
							return false;
						}
						if (dy > touchSlop && dy > Math.abs(dx) && scroll.getScrollY() == 0) {
							dragging = true;
							downY = ev.getY();
							return true;
						}
					} else if (action == android.view.MotionEvent.ACTION_UP || action == android.view.MotionEvent.ACTION_CANCEL) {
						dragging = false;
						horizontalGesture = false;
					}
					return dragging;
				}
				
				@Override
				public boolean onTouchEvent(android.view.MotionEvent ev) {
					if (refreshing) return true;
					int action = ev.getActionMasked();
					if (action == android.view.MotionEvent.ACTION_MOVE) {
						float rawDelta = ev.getY() - downY;
						if (rawDelta <= 0f) {
							pullOffset = 0f;
							updatePull(0f);
							return true;
						}
						pullOffset = (float) (maxPullDistance * (1.0 - Math.exp(-rawDelta / (maxPullDistance * 1.35))));
						updatePull(pullOffset);
						return true;
					} else if (action == android.view.MotionEvent.ACTION_UP || action == android.view.MotionEvent.ACTION_CANCEL) {
						dragging = false;
						if (pullOffset >= triggerDistance) {
							startRefreshing();
							if (onRefreshListener != null) onRefreshListener.run();
						} else {
							pullOffset = 0f;
							if (scroll != null) scroll.animate().translationY(0f).setDuration(180L).start();
							badge.animate().translationY(hiddenY).scaleX(0.55f).scaleY(0.55f).alpha(0f).setDuration(200L).start();
						}
						return true;
					}
					return super.onTouchEvent(ev);
				}
			}
			
			MaterialPullRefreshLayout tempPullLayout = null;
			if (scrollViewPage != null && scrollViewPage.getParent() instanceof android.view.ViewGroup) {
				if (scrollViewPage.getParent() instanceof MaterialPullRefreshLayout) {
					tempPullLayout = (MaterialPullRefreshLayout) scrollViewPage.getParent();
				} else {
					android.view.ViewGroup parentGroup = (android.view.ViewGroup) scrollViewPage.getParent();
					int idx = parentGroup.indexOfChild(scrollViewPage);
					android.view.ViewGroup.LayoutParams scrollLp = scrollViewPage.getLayoutParams();
					parentGroup.removeView(scrollViewPage);
					tempPullLayout = new MaterialPullRefreshLayout(root.getContext(), scrollViewPage);
					tempPullLayout.addView(scrollViewPage, 0, new android.widget.FrameLayout.LayoutParams(
					android.widget.FrameLayout.LayoutParams.MATCH_PARENT,
					android.widget.FrameLayout.LayoutParams.MATCH_PARENT
					));
					parentGroup.addView(tempPullLayout, idx, scrollLp);
				}
			}
			final MaterialPullRefreshLayout pullRefreshLayout = tempPullLayout;
			
			// ==================== حفظ واستعادة السكرول العمودي بدقة ====================
			final Runnable restoreVerticalScrollTask = new Runnable() {
				@Override
				public void run() {
					if (!isAdded() || getView() == null || scrollViewPage == null) return;
					final int targetY = savedScrollY[0];
					if (targetY <= 0) {
						restoringScroll[0] = false;
						return;
					}
					restoringScroll[0] = true;
					android.view.View contentChild = scrollViewPage.getChildCount() > 0 ? scrollViewPage.getChildAt(0) : null;
					int maxScroll = contentChild != null ? Math.max(0, contentChild.getHeight() - scrollViewPage.getHeight()) : 0;
					if (maxScroll >= targetY) {
						scrollViewPage.scrollTo(0, targetY);
						scrollViewPage.post(() -> restoringScroll[0] = false);
					} else {
						scrollViewPage.getViewTreeObserver().addOnGlobalLayoutListener(new android.view.ViewTreeObserver.OnGlobalLayoutListener() {
							int attempts = 0;
							@Override
							public void onGlobalLayout() {
								attempts++;
								if (!isAdded() || getView() == null || scrollViewPage == null) {
									restoringScroll[0] = false;
									return;
								}
								android.view.View ch = scrollViewPage.getChildCount() > 0 ? scrollViewPage.getChildAt(0) : null;
								int maxS = ch != null ? Math.max(0, ch.getHeight() - scrollViewPage.getHeight()) : 0;
								if (maxS >= targetY || attempts >= 10) {
									scrollViewPage.getViewTreeObserver().removeOnGlobalLayoutListener(this);
									scrollViewPage.scrollTo(0, Math.min(targetY, maxS));
									scrollViewPage.post(() -> restoringScroll[0] = false);
								}
							}
						});
					}
				}
			};
			
			if (scrollViewPage != null) {
				scrollViewPage.setOnScrollChangeListener((androidx.core.widget.NestedScrollView.OnScrollChangeListener) (v, scrollX, scrollY, oldScrollX, oldScrollY) -> {
					if (restoringScroll[0]) return;
					android.view.View contentChild = scrollViewPage.getChildCount() > 0 ? scrollViewPage.getChildAt(0) : null;
					int contentHeight = contentChild != null ? contentChild.getHeight() : 0;
					if (scrollViewPage.isShown() && contentHeight > scrollViewPage.getHeight()) {
						savedScrollY[0] = scrollY;
					}
				});
			}
			
			// ==================== مساعد التشغيل، الطابور، وقائمة الثلاث نقاط المنبثقة ====================
			class PlaybackHelper {
				android.widget.PopupWindow activeSongPopup = null;
				
				String getCurrentPlayingVideoId() {
					try {
						java.util.ArrayList<java.util.HashMap<String, Object>> list = nox.sound.pdv.MusicService.songList;
						int idx = nox.sound.pdv.MusicService.currentIndex;
						if (list != null && idx >= 0 && idx < list.size()) {
							java.util.HashMap<String, Object> cur = list.get(idx);
							if (cur != null && cur.get("videoId") != null) {
								return String.valueOf(cur.get("videoId")).trim();
							}
						}
					} catch (Exception ignored) {}
					return "";
				}
				
				boolean isCollectionItem(java.util.HashMap<String, Object> item) {
					if (item == null) return false;
					String type = item.get("item_type") != null ? String.valueOf(item.get("item_type")).trim() : "song";
					String bid = item.get("browseId") != null ? String.valueOf(item.get("browseId")).trim() : "";
					String pid = item.get("playlistId") != null ? String.valueOf(item.get("playlistId")).trim() : "";
					return "album".equalsIgnoreCase(type)
					|| "playlist".equalsIgnoreCase(type)
					|| bid.startsWith("MPRE")
					|| bid.startsWith("VLOLAK5uy_")
					|| pid.startsWith("OLAK5uy_");
				}
				
				private java.util.HashMap<String, Object> prepareSongMap(java.util.HashMap<String, Object> raw) {
					if (raw == null) return null;
					java.util.HashMap<String, Object> song = new java.util.HashMap<>(raw);
					String videoId = song.get("videoId") != null ? String.valueOf(song.get("videoId")).trim() : "";
					String streamUrl = song.get("stream_url") != null ? String.valueOf(song.get("stream_url")).trim() : "";
					String path = song.get("path") != null ? String.valueOf(song.get("path")).trim() : "";
					
					if (videoId.isEmpty()) {
						videoId = nox.sound.pdv.OnlineMusicManager.extractVideoIdFromUrl(!streamUrl.isEmpty() ? streamUrl : path);
						if (!videoId.isEmpty()) song.put("videoId", videoId);
					}
					String mediaPath = !streamUrl.isEmpty() ? streamUrl : path;
					if (mediaPath.isEmpty() && !videoId.isEmpty()) {
						mediaPath = "https://www.youtube.com/watch?v=" + videoId;
					}
					if (mediaPath.isEmpty()) return null;
					
					song.put("stream_url", mediaPath);
					song.put("path", mediaPath);
					return song;
				}
				
				void playSingleRadio(final android.content.Context ctx, final java.util.HashMap<String, Object> rawSong) {
					java.util.ArrayList<java.util.HashMap<String, Object>> single = new java.util.ArrayList<>(1);
					single.add(rawSong);
					playQueue(ctx, single, 0);
				}
				
				void playQueue(final android.content.Context ctx,
				final java.util.List<java.util.HashMap<String, Object>> items,
				final int startIndex) {
					if (ctx == null || items == null || items.isEmpty()) return;
					
					final java.util.ArrayList<java.util.HashMap<String, Object>> playableQueue = new java.util.ArrayList<>();
					int targetIdx = 0;
					
					for (int i = 0; i < items.size(); i++) {
						java.util.HashMap<String, Object> item = items.get(i);
						if (item == null || isCollectionItem(item)) continue;
						java.util.HashMap<String, Object> prepared = prepareSongMap(item);
						if (prepared != null) {
							if (i == startIndex) targetIdx = playableQueue.size();
							playableQueue.add(prepared);
						}
					}
					
					if (playableQueue.isEmpty()) return;
					if (targetIdx < 0 || targetIdx >= playableQueue.size()) targetIdx = 0;
					
					final java.util.HashMap<String, Object> selectedSong = playableQueue.get(targetIdx);
					final String mediaPath = String.valueOf(selectedSong.get("path"));
					
					nox.sound.pdv.MusicService.songList = playableQueue;
					nox.sound.pdv.MusicService.currentIndex = targetIdx;
					
					android.content.Intent playIntent = new android.content.Intent(ctx, nox.sound.pdv.MusicService.class);
					playIntent.setAction("ACTION_PLAY");
					playIntent.putExtra("index", targetIdx);
					playIntent.putExtra("path", mediaPath);
					androidx.core.content.ContextCompat.startForegroundService(ctx, playIntent);
				}
				
				void enqueuePlayNext(final android.content.Context ctx, final java.util.HashMap<String, Object> rawSong) {
					java.util.HashMap<String, Object> song = prepareSongMap(rawSong);
					if (ctx == null || song == null) return;
					
					java.util.ArrayList<java.util.HashMap<String, Object>> list = nox.sound.pdv.MusicService.songList;
					if (list == null || list.isEmpty()) {
						playSingleRadio(ctx, song);
						return;
					}
					int curIdx = nox.sound.pdv.MusicService.currentIndex;
					if (curIdx >= 0 && curIdx < list.size()) {
						list.add(curIdx + 1, song);
					} else {
						list.add(song);
					}
					android.widget.Toast.makeText(ctx, "Playing next", android.widget.Toast.LENGTH_SHORT).show();
				}
				
				void showSongOptionsPopup(final android.view.View anchorView,
				final java.util.HashMap<String, Object> song,
				final java.util.List<java.util.HashMap<String, Object>> queueSource,
				final int startIndex) {
					if (anchorView == null || song == null) return;
					final android.content.Context ctx = anchorView.getContext();
					if (ctx == null) return;
					
					if (activeSongPopup != null && activeSongPopup.isShowing()) {
						try { activeSongPopup.dismiss(); } catch (Exception ignored) {}
					}
					
					final int shadowPad = (int) (10 * density);
					final int outerPad = (int) (6 * density);
					final int innerGap = (int) (4 * density);
					final int strokeW = Math.max(1, Math.round(0.9f * density));
					final float cardRadius = 22f * density;
					final float tileOuterR = 16f * density;
					final float tileInnerR = 6f * density;
					
					final android.widget.FrameLayout popupWrapper = new android.widget.FrameLayout(ctx);
					popupWrapper.setPadding(shadowPad, shadowPad, shadowPad, shadowPad);
					popupWrapper.setClipChildren(false);
					popupWrapper.setClipToPadding(false);
					
					final android.widget.LinearLayout menuBox = new android.widget.LinearLayout(ctx);
					menuBox.setOrientation(android.widget.LinearLayout.VERTICAL);
					menuBox.setMinimumWidth((int) (176 * density));
					menuBox.setPadding(outerPad, outerPad, outerPad, outerPad);
					
					android.graphics.drawable.GradientDrawable bg = new android.graphics.drawable.GradientDrawable();
					bg.setColor(floatFill);
					bg.setCornerRadius(cardRadius);
					bg.setStroke(strokeW, surfaceHairline);
					menuBox.setBackground(bg);
					if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.LOLLIPOP) {
						menuBox.setElevation(8f * density);
					}
					if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.P) {
						int shadowColor = androidx.core.graphics.ColorUtils.setAlphaComponent(0xFF000000, isLightTheme ? 42 : 130);
						menuBox.setOutlineAmbientShadowColor(shadowColor);
						menuBox.setOutlineSpotShadowColor(shadowColor);
					}
					
					String[] labels = {"Play now", "Play next"};
					android.graphics.drawable.Drawable[] icons = {
						new PlayNowIconDrawable(primaryColor),
						new PlayNextIconDrawable(textPrimaryColor)
					};
					int[] badgeBgs = {accentBadgeBg, neutralBadgeBg};
					
					final android.widget.PopupWindow[] popupHolder = new android.widget.PopupWindow[1];
					
					for (int i = 0; i < labels.length; i++) {
						final int actionIdx = i;
						android.widget.LinearLayout row = new android.widget.LinearLayout(ctx);
						row.setOrientation(android.widget.LinearLayout.HORIZONTAL);
						row.setGravity(android.view.Gravity.CENTER_VERTICAL);
						row.setClickable(true);
						row.setFocusable(true);
						row.setPadding((int) (10 * density), (int) (9 * density), (int) (16 * density), (int) (9 * density));
						
						float topR = (i == 0) ? tileOuterR : tileInnerR;
						float botR = (i == labels.length - 1) ? tileOuterR : tileInnerR;
						float[] radii = {topR, topR, topR, topR, botR, botR, botR, botR};
						
						android.graphics.drawable.GradientDrawable tileBg = new android.graphics.drawable.GradientDrawable();
						tileBg.setColor(popupTileColor);
						tileBg.setCornerRadii(radii);
						tileBg.setStroke(strokeW, surfaceHairline);
						
						if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.LOLLIPOP) {
							android.graphics.drawable.GradientDrawable mask = new android.graphics.drawable.GradientDrawable();
							mask.setColor(0xFFFFFFFF);
							mask.setCornerRadii(radii);
							row.setBackground(new android.graphics.drawable.RippleDrawable(
							android.content.res.ColorStateList.valueOf(popupRippleColor), tileBg, mask
							));
						} else {
							row.setBackground(tileBg);
						}
						
						row.setOnTouchListener((v, event) -> {
							int action = event.getActionMasked();
							if (action == android.view.MotionEvent.ACTION_DOWN) {
								v.animate().cancel();
								v.animate().scaleX(0.96f).scaleY(0.96f).setDuration(85L)
								.setInterpolator(new android.view.animation.DecelerateInterpolator()).start();
							} else if (action == android.view.MotionEvent.ACTION_UP || action == android.view.MotionEvent.ACTION_CANCEL) {
								v.animate().cancel();
								v.animate().scaleX(1f).scaleY(1f).setDuration(180L)
								.setInterpolator(new android.view.animation.OvershootInterpolator(1.4f)).start();
							}
							return false;
						});
						
						android.widget.FrameLayout iconBadge = new android.widget.FrameLayout(ctx);
						android.graphics.drawable.GradientDrawable badgeDrawable = new android.graphics.drawable.GradientDrawable();
						badgeDrawable.setShape(android.graphics.drawable.GradientDrawable.OVAL);
						badgeDrawable.setColor(badgeBgs[i]);
						iconBadge.setBackground(badgeDrawable);
						
						android.widget.ImageView ivIcon = new android.widget.ImageView(ctx);
						ivIcon.setImageDrawable(icons[i]);
						ivIcon.setScaleType(android.widget.ImageView.ScaleType.FIT_CENTER);
						android.widget.FrameLayout.LayoutParams icLp =
						new android.widget.FrameLayout.LayoutParams((int) (18 * density), (int) (18 * density));
						icLp.gravity = android.view.Gravity.CENTER;
						iconBadge.addView(ivIcon, icLp);
						
						row.addView(iconBadge, new android.widget.LinearLayout.LayoutParams((int) (32 * density), (int) (32 * density)));
						
						android.widget.TextView tvOpt = new android.widget.TextView(ctx);
						tvOpt.setText(labels[i]);
						tvOpt.setTextColor(textPrimaryColor);
						tvOpt.setTextSize(13.5f);
						if (tfBold != null) tvOpt.setTypeface(tfBold, android.graphics.Typeface.BOLD);
						else tvOpt.setTypeface(null, android.graphics.Typeface.BOLD);
						tvOpt.setSingleLine(true);
						android.widget.LinearLayout.LayoutParams lblLp = new android.widget.LinearLayout.LayoutParams(
						android.view.ViewGroup.LayoutParams.WRAP_CONTENT, android.view.ViewGroup.LayoutParams.WRAP_CONTENT
						);
						lblLp.setMarginStart((int) (11 * density));
						row.addView(tvOpt, lblLp);
						
						row.setOnClickListener(v -> {
							if (popupHolder[0] != null && popupHolder[0].isShowing()) {
								try { popupHolder[0].dismiss(); } catch (Exception ignored) {}
							}
							if (actionIdx == 0) {
								if (queueSource != null && !queueSource.isEmpty()) {
									playQueue(ctx, queueSource, startIndex);
								} else {
									playSingleRadio(ctx, song);
								}
							} else {
								enqueuePlayNext(ctx, song);
							}
						});
						
						android.widget.LinearLayout.LayoutParams rowLp = new android.widget.LinearLayout.LayoutParams(
						android.view.ViewGroup.LayoutParams.MATCH_PARENT, android.view.ViewGroup.LayoutParams.WRAP_CONTENT
						);
						if (i > 0) rowLp.topMargin = innerGap;
						menuBox.addView(row, rowLp);
					}
					
					popupWrapper.addView(menuBox, new android.widget.FrameLayout.LayoutParams(
					android.view.ViewGroup.LayoutParams.WRAP_CONTENT, android.view.ViewGroup.LayoutParams.WRAP_CONTENT
					));
					
					menuBox.measure(
					android.view.View.MeasureSpec.makeMeasureSpec(screenWidth, android.view.View.MeasureSpec.AT_MOST),
					android.view.View.MeasureSpec.makeMeasureSpec(screenHeight, android.view.View.MeasureSpec.AT_MOST)
					);
					int boxW = Math.max((int) (176 * density), menuBox.getMeasuredWidth());
					int boxH = menuBox.getMeasuredHeight();
					android.widget.FrameLayout.LayoutParams boxLp =
					(android.widget.FrameLayout.LayoutParams) menuBox.getLayoutParams();
					boxLp.width = boxW;
					menuBox.setLayoutParams(boxLp);
					
					int popupW = boxW + shadowPad * 2;
					int popupH = boxH + shadowPad * 2;
					
					final android.widget.PopupWindow popup = new android.widget.PopupWindow(popupWrapper, popupW, popupH, true);
					popup.setOutsideTouchable(true);
					popup.setBackgroundDrawable(new android.graphics.drawable.ColorDrawable(android.graphics.Color.TRANSPARENT));
					popupHolder[0] = popup;
					activeSongPopup = popup;
					
					int[] anchorLoc = new int[2];
					anchorView.getLocationInWindow(anchorLoc);
					int anchorW = anchorView.getWidth();
					int anchorH = anchorView.getHeight();
					int edgeMargin = (int) (10 * density);
					int overlapPad = (int) (4 * density);
					
					int targetBoxX = anchorLoc[0] + anchorW + overlapPad - boxW;
					if (targetBoxX < edgeMargin) targetBoxX = edgeMargin;
					if (targetBoxX + boxW > screenWidth - edgeMargin) {
						targetBoxX = screenWidth - boxW - edgeMargin;
					}
					
					int bottomReserved = (int) (135 * density);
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
					
					popup.showAtLocation(anchorView, android.view.Gravity.NO_GRAVITY, targetBoxX - shadowPad, targetBoxY - shadowPad);
					menuBox.animate()
					.scaleX(1f)
					.scaleY(1f)
					.alpha(1f)
					.setDuration(180L)
					.setInterpolator(new androidx.interpolator.view.animation.FastOutSlowInInterpolator())
					.start();
				}
				
				void openMixPage(final android.content.Context ctx, final java.util.HashMap<String, Object> itemMap, final java.util.List<java.util.HashMap<String, Object>> fallbackSongs) {
					if (ctx == null || itemMap == null) return;
					nox.sound.pdv.MixManager.openMix(ctx, new java.util.HashMap<>(itemMap), fallbackSongs);
				}
			}
			final PlaybackHelper playbackHelper = new PlaybackHelper();
			
			// ==================== 1. محول شبكة الاختيارات السريعة (4 صفوف أفقية) ====================
			class QuickPicksGridAdapter extends androidx.recyclerview.widget.RecyclerView.Adapter<QuickPicksGridAdapter.ViewHolder> {
				private java.util.List<java.util.HashMap<String, Object>> data = new java.util.ArrayList<>();
				private final int columnWidthPx;
				private String lastHighlightedVid = "";
				
				QuickPicksGridAdapter() {
					this.columnWidthPx = Math.min((int) (screenWidth * 0.84f), (int) (360 * density));
				}
				
				void setData(java.util.List<java.util.HashMap<String, Object>> newData) {
					java.util.List<java.util.HashMap<String, Object>> next = newData != null ? newData : new java.util.ArrayList<>();
					if (this.data == next) {
						updatePlayingState();
						return;
					}
					this.data = next;
					this.lastHighlightedVid = playbackHelper.getCurrentPlayingVideoId();
					notifyDataSetChanged();
				}
				
				void updatePlayingState() {
					String curVid = playbackHelper.getCurrentPlayingVideoId();
					if (curVid.equals(lastHighlightedVid)) return;
					String prevVid = lastHighlightedVid;
					lastHighlightedVid = curVid;
					for (int i = 0; i < data.size(); i++) {
						java.util.HashMap<String, Object> item = data.get(i);
						if (item == null) continue;
						String vid = item.get("videoId") != null ? String.valueOf(item.get("videoId")).trim() : "";
						if (!vid.isEmpty() && (vid.equals(prevVid) || vid.equals(curVid))) {
							notifyItemChanged(i, "PLAY_STATE");
						}
					}
				}
				
				class ViewHolder extends androidx.recyclerview.widget.RecyclerView.ViewHolder {
					android.widget.ImageView imgCover;
					android.widget.TextView tvTitle;
					android.widget.TextView tvArtist;
					android.widget.ImageView btnMore;
					
					ViewHolder(android.view.View v, android.widget.ImageView img, android.widget.TextView t, android.widget.TextView a, android.widget.ImageView more) {
						super(v);
						this.imgCover = img;
						this.tvTitle = t;
						this.tvArtist = a;
						this.btnMore = more;
					}
				}
				
				@Override
				public ViewHolder onCreateViewHolder(android.view.ViewGroup parent, int viewType) {
					android.content.Context ctx = parent.getContext();
					android.widget.LinearLayout row = new android.widget.LinearLayout(ctx);
					row.setOrientation(android.widget.LinearLayout.HORIZONTAL);
					row.setGravity(android.view.Gravity.CENTER_VERTICAL);
					android.view.ViewGroup.MarginLayoutParams lp = new android.view.ViewGroup.MarginLayoutParams(
					columnWidthPx, (int) (60 * density)
					);
					lp.setMarginEnd((int) (8 * density));
					row.setLayoutParams(lp);
					row.setPadding((int) (4 * density), (int) (5 * density), (int) (2 * density), (int) (5 * density));
					if (rippleResId != 0) row.setBackgroundResource(rippleResId);
					
					com.google.android.material.card.MaterialCardView cardCover = new com.google.android.material.card.MaterialCardView(ctx);
					cardCover.setRadius(8 * density);
					cardCover.setCardElevation(0f);
					cardCover.setStrokeWidth(0);
					cardCover.setCardBackgroundColor(cardColor);
					
					android.widget.ImageView img = new android.widget.ImageView(ctx);
					img.setScaleType(android.widget.ImageView.ScaleType.CENTER_CROP);
					cardCover.addView(img, new android.widget.FrameLayout.LayoutParams(
					android.view.ViewGroup.LayoutParams.MATCH_PARENT, android.view.ViewGroup.LayoutParams.MATCH_PARENT
					));
					row.addView(cardCover, new android.widget.LinearLayout.LayoutParams((int) (48 * density), (int) (48 * density)));
					
					android.widget.LinearLayout textCol = new android.widget.LinearLayout(ctx);
					textCol.setOrientation(android.widget.LinearLayout.VERTICAL);
					android.widget.LinearLayout.LayoutParams textLp = new android.widget.LinearLayout.LayoutParams(
					0, android.view.ViewGroup.LayoutParams.WRAP_CONTENT, 1f
					);
					textLp.setMarginStart((int) (12 * density));
					textLp.setMarginEnd((int) (4 * density));
					
					android.widget.TextView tvTitle = new android.widget.TextView(ctx);
					tvTitle.setTextColor(textPrimaryColor);
					tvTitle.setTextSize(14.5f);
					if (tfBold != null) tvTitle.setTypeface(tfBold, android.graphics.Typeface.BOLD);
					else tvTitle.setTypeface(null, android.graphics.Typeface.BOLD);
					tvTitle.setSingleLine(true);
					tvTitle.setEllipsize(android.text.TextUtils.TruncateAt.END);
					textCol.addView(tvTitle);
					
					android.widget.TextView tvArtist = new android.widget.TextView(ctx);
					tvArtist.setTextColor(textSecondaryColor);
					tvArtist.setTextSize(12.5f);
					if (tfRegular != null) tvArtist.setTypeface(tfRegular, android.graphics.Typeface.NORMAL);
					tvArtist.setSingleLine(true);
					tvArtist.setEllipsize(android.text.TextUtils.TruncateAt.END);
					android.widget.LinearLayout.LayoutParams artLp = new android.widget.LinearLayout.LayoutParams(
					android.widget.LinearLayout.LayoutParams.WRAP_CONTENT, android.widget.LinearLayout.LayoutParams.WRAP_CONTENT
					);
					artLp.topMargin = (int) (2 * density);
					textCol.addView(tvArtist, artLp);
					
					row.addView(textCol, textLp);
					
					android.widget.ImageView btnMore = new android.widget.ImageView(ctx);
					btnMore.setImageDrawable(new MoreVertIconDrawable(textSecondaryColor));
					btnMore.setScaleType(android.widget.ImageView.ScaleType.CENTER);
					if (borderlessRippleResId != 0) btnMore.setBackgroundResource(borderlessRippleResId);
					row.addView(btnMore, new android.widget.LinearLayout.LayoutParams((int) (32 * density), (int) (32 * density)));
					
					return new ViewHolder(row, img, tvTitle, tvArtist, btnMore);
				}
				
				@Override
				public void onBindViewHolder(ViewHolder holder, int position, java.util.List<Object> payloads) {
					if (payloads != null && !payloads.isEmpty()) {
						int pos = holder.getBindingAdapterPosition();
						if (pos != androidx.recyclerview.widget.RecyclerView.NO_POSITION && pos < data.size()) {
							java.util.HashMap<String, Object> item = data.get(pos);
							String itemVid = (item != null && item.get("videoId") != null) ? String.valueOf(item.get("videoId")).trim() : "";
							boolean isPlayingNow = !itemVid.isEmpty() && itemVid.equals(playbackHelper.getCurrentPlayingVideoId());
							holder.tvTitle.setTextColor(isPlayingNow ? primaryColor : textPrimaryColor);
						}
						return;
					}
					onBindViewHolder(holder, position);
				}
				
				@Override
				public void onBindViewHolder(ViewHolder holder, int position) {
					final int pos = holder.getBindingAdapterPosition();
					if (pos == androidx.recyclerview.widget.RecyclerView.NO_POSITION || pos >= data.size()) return;
					final java.util.HashMap<String, Object> item = data.get(pos);
					if (item == null) return;
					
					String itemVid = item.get("videoId") != null ? String.valueOf(item.get("videoId")).trim() : "";
					boolean isPlayingNow = !itemVid.isEmpty() && itemVid.equals(playbackHelper.getCurrentPlayingVideoId());
					
					holder.tvTitle.setText(item.get("title") != null ? String.valueOf(item.get("title")) : "");
					holder.tvTitle.setTextColor(isPlayingNow ? primaryColor : textPrimaryColor);
					
					String sub = item.get("artist") != null ? String.valueOf(item.get("artist")).trim() : "";
					holder.tvArtist.setText(sub);
					holder.tvArtist.setVisibility(sub.isEmpty() ? android.view.View.GONE : android.view.View.VISIBLE);
					
					String artUrl = item.get("artwork_url") != null ? String.valueOf(item.get("artwork_url")).trim() : "";
					if (!artUrl.isEmpty() && artUrl.startsWith("http")) {
						nox.sound.pdv.ImageLoader.loadOnlineAlbumArt(holder.itemView.getContext(), artUrl, holder.imgCover, R.drawable.default_music_image);
					} else {
						holder.imgCover.setImageResource(R.drawable.default_music_image);
					}
					
					holder.itemView.setOnClickListener(v -> {
						int clickPos = holder.getBindingAdapterPosition();
						if (clickPos == androidx.recyclerview.widget.RecyclerView.NO_POSITION || clickPos >= data.size()) return;
						playbackHelper.playQueue(v.getContext(), data, clickPos);
						updatePlayingState();
					});
					
					holder.btnMore.setOnClickListener(v -> {
						int clickPos = holder.getBindingAdapterPosition();
						if (clickPos == androidx.recyclerview.widget.RecyclerView.NO_POSITION || clickPos >= data.size()) return;
						playbackHelper.showSongOptionsPopup(v, data.get(clickPos), data, clickPos);
					});
				}
				
				@Override
				public int getItemCount() {
					return data.size();
				}
			}
			
			// ==================== 2. محول البطاقات المربعة النظيفة (New releases, All hits, Today's hits...) ====================
			class SquareShelfAdapter extends androidx.recyclerview.widget.RecyclerView.Adapter<SquareShelfAdapter.ViewHolder> {
				private java.util.ArrayList<java.util.HashMap<String, Object>> data = new java.util.ArrayList<>();
				private java.util.List<java.util.HashMap<String, Object>> sourceRef = null;
				private final int cardSizePx;
				private String lastHighlightedVid = "";
				
				SquareShelfAdapter() {
					this.cardSizePx = (int) (148 * density);
				}
				
				void setData(java.util.List<java.util.HashMap<String, Object>> newData) {
					if (newData != null && newData == sourceRef) {
						updatePlayingState();
						return;
					}
					this.sourceRef = newData;
					this.data = newData != null ? new java.util.ArrayList<>(newData) : new java.util.ArrayList<>();
					this.lastHighlightedVid = playbackHelper.getCurrentPlayingVideoId();
					notifyDataSetChanged();
				}
				
				void updatePlayingState() {
					String curVid = playbackHelper.getCurrentPlayingVideoId();
					if (curVid.equals(lastHighlightedVid)) return;
					String prevVid = lastHighlightedVid;
					lastHighlightedVid = curVid;
					for (int i = 0; i < data.size(); i++) {
						java.util.HashMap<String, Object> item = data.get(i);
						if (item == null) continue;
						String vid = item.get("videoId") != null ? String.valueOf(item.get("videoId")).trim() : "";
						if (!vid.isEmpty() && (vid.equals(prevVid) || vid.equals(curVid))) {
							notifyItemChanged(i, "PLAY_STATE");
						}
					}
				}
				
				class ViewHolder extends androidx.recyclerview.widget.RecyclerView.ViewHolder {
					android.widget.ImageView imgCover;
					android.widget.TextView tvTitle;
					android.widget.TextView tvSubtitle;
					
					ViewHolder(android.view.View v, android.widget.ImageView img, android.widget.TextView t, android.widget.TextView s) {
						super(v);
						this.imgCover = img;
						this.tvTitle = t;
						this.tvSubtitle = s;
					}
				}
				
				@Override
				public ViewHolder onCreateViewHolder(android.view.ViewGroup parent, int viewType) {
					android.content.Context ctx = parent.getContext();
					android.widget.LinearLayout container = new android.widget.LinearLayout(ctx);
					container.setOrientation(android.widget.LinearLayout.VERTICAL);
					android.view.ViewGroup.MarginLayoutParams lp = new android.view.ViewGroup.MarginLayoutParams(
					cardSizePx, android.view.ViewGroup.LayoutParams.WRAP_CONTENT
					);
					lp.setMarginEnd((int) (12 * density));
					container.setLayoutParams(lp);
					if (rippleResId != 0) container.setBackgroundResource(rippleResId);
					
					com.google.android.material.card.MaterialCardView cardCover = new com.google.android.material.card.MaterialCardView(ctx);
					cardCover.setRadius(12 * density);
					cardCover.setCardElevation(0f);
					cardCover.setStrokeWidth(0);
					cardCover.setCardBackgroundColor(cardColor);
					
					android.widget.ImageView img = new android.widget.ImageView(ctx);
					img.setScaleType(android.widget.ImageView.ScaleType.CENTER_CROP);
					cardCover.addView(img, new android.widget.FrameLayout.LayoutParams(
					android.view.ViewGroup.LayoutParams.MATCH_PARENT, android.view.ViewGroup.LayoutParams.MATCH_PARENT
					));
					container.addView(cardCover, new android.widget.LinearLayout.LayoutParams(cardSizePx, cardSizePx));
					
					android.widget.TextView tvTitle = new android.widget.TextView(ctx);
					tvTitle.setTextColor(textPrimaryColor);
					tvTitle.setTextSize(13.5f);
					if (tfBold != null) tvTitle.setTypeface(tfBold, android.graphics.Typeface.BOLD);
					else tvTitle.setTypeface(null, android.graphics.Typeface.BOLD);
					tvTitle.setMaxLines(2);
					tvTitle.setEllipsize(android.text.TextUtils.TruncateAt.END);
					tvTitle.setLineSpacing(1f * density, 1.0f);
					android.widget.LinearLayout.LayoutParams titleLp = new android.widget.LinearLayout.LayoutParams(
					android.view.ViewGroup.LayoutParams.MATCH_PARENT, android.view.ViewGroup.LayoutParams.WRAP_CONTENT
					);
					titleLp.topMargin = (int) (7 * density);
					container.addView(tvTitle, titleLp);
					
					android.widget.TextView tvSub = new android.widget.TextView(ctx);
					tvSub.setTextColor(textSecondaryColor);
					tvSub.setTextSize(12f);
					if (tfRegular != null) tvSub.setTypeface(tfRegular, android.graphics.Typeface.NORMAL);
					tvSub.setSingleLine(true);
					tvSub.setEllipsize(android.text.TextUtils.TruncateAt.END);
					android.widget.LinearLayout.LayoutParams subLp = new android.widget.LinearLayout.LayoutParams(
					android.view.ViewGroup.LayoutParams.MATCH_PARENT, android.view.ViewGroup.LayoutParams.WRAP_CONTENT
					);
					subLp.topMargin = (int) (2 * density);
					container.addView(tvSub, subLp);
					
					return new ViewHolder(container, img, tvTitle, tvSub);
				}
				
				@Override
				public void onBindViewHolder(ViewHolder holder, int position, java.util.List<Object> payloads) {
					if (payloads != null && !payloads.isEmpty()) {
						int pos = holder.getBindingAdapterPosition();
						if (pos != androidx.recyclerview.widget.RecyclerView.NO_POSITION && pos < data.size()) {
							java.util.HashMap<String, Object> item = data.get(pos);
							if (item != null) {
								boolean isCollection = playbackHelper.isCollectionItem(item);
								String itemVid = item.get("videoId") != null ? String.valueOf(item.get("videoId")).trim() : "";
								boolean isPlayingNow = !isCollection && !itemVid.isEmpty() && itemVid.equals(playbackHelper.getCurrentPlayingVideoId());
								holder.tvTitle.setTextColor(isPlayingNow ? primaryColor : textPrimaryColor);
							}
						}
						return;
					}
					onBindViewHolder(holder, position);
				}
				
				@Override
				public void onBindViewHolder(ViewHolder holder, int position) {
					final int pos = holder.getBindingAdapterPosition();
					if (pos == androidx.recyclerview.widget.RecyclerView.NO_POSITION || pos >= data.size()) return;
					final java.util.HashMap<String, Object> item = data.get(pos);
					if (item == null) return;
					
					String type = item.get("item_type") != null ? String.valueOf(item.get("item_type")).trim() : "song";
					String bid = item.get("browseId") != null ? String.valueOf(item.get("browseId")).trim() : "";
					String pid = item.get("playlistId") != null ? String.valueOf(item.get("playlistId")).trim() : "";
					final boolean isAlbum = "album".equalsIgnoreCase(type) || bid.startsWith("MPRE") || bid.startsWith("VLOLAK5uy_") || pid.startsWith("OLAK5uy_");
					final boolean isCollection = isAlbum || "playlist".equalsIgnoreCase(type);
					
					String title = item.get("title") != null ? String.valueOf(item.get("title")) : "";
					String itemVid = item.get("videoId") != null ? String.valueOf(item.get("videoId")).trim() : "";
					boolean isPlayingNow = !isCollection && !itemVid.isEmpty() && itemVid.equals(playbackHelper.getCurrentPlayingVideoId());
					
					holder.tvTitle.setText(title);
					holder.tvTitle.setTextColor(isPlayingNow ? primaryColor : textPrimaryColor);
					
					String sub = item.get("artist") != null ? String.valueOf(item.get("artist")).trim() : "";
					if (sub.isEmpty() && isCollection) {
						sub = isAlbum ? "Album • YouTube Music" : "Playlist • YouTube Music";
					}
					holder.tvSubtitle.setText(sub);
					holder.tvSubtitle.setVisibility(sub.isEmpty() ? android.view.View.GONE : android.view.View.VISIBLE);
					
					String artUrl = item.get("artwork_url") != null ? String.valueOf(item.get("artwork_url")).trim() : "";
					if (!artUrl.isEmpty() && artUrl.startsWith("http")) {
						holder.imgCover.setBackground(null);
						holder.imgCover.setScaleType(android.widget.ImageView.ScaleType.CENTER_CROP);
						holder.imgCover.clearColorFilter();
						nox.sound.pdv.ImageLoader.loadOnlineAlbumArt(holder.itemView.getContext(), artUrl, holder.imgCover, R.drawable.default_music_image);
					} else if (isCollection) {
						holder.imgCover.setBackground(nox.sound.pdv.YouTubeLibraryManager.createCoverGradient(title));
						holder.imgCover.setScaleType(android.widget.ImageView.ScaleType.CENTER);
						holder.imgCover.setImageResource(R.drawable.default_music_image);
						holder.imgCover.setColorFilter(0x88FFFFFF, android.graphics.PorterDuff.Mode.SRC_IN);
					} else {
						holder.imgCover.setBackground(null);
						holder.imgCover.setScaleType(android.widget.ImageView.ScaleType.CENTER_CROP);
						holder.imgCover.clearColorFilter();
						holder.imgCover.setImageResource(R.drawable.default_music_image);
					}
					
					holder.itemView.setOnClickListener(v -> {
						int clickPos = holder.getBindingAdapterPosition();
						if (clickPos == androidx.recyclerview.widget.RecyclerView.NO_POSITION || clickPos >= data.size()) return;
						java.util.HashMap<String, Object> clickedItem = data.get(clickPos);
						if (clickedItem == null) return;
						if (isCollection) {
							java.util.HashMap<String, Object> mixMeta = new java.util.HashMap<>(clickedItem);
							mixMeta.put("item_type", isAlbum ? "album" : "playlist");
							if (!mixMeta.containsKey("category_tag") || mixMeta.get("category_tag") == null || String.valueOf(mixMeta.get("category_tag")).trim().isEmpty()) {
								mixMeta.put("category_tag", isAlbum ? "Album" : "Mix");
							}
							playbackHelper.openMixPage(v.getContext(), mixMeta, data);
						} else {
							playbackHelper.playQueue(v.getContext(), data, clickPos);
							updatePlayingState();
						}
					});
				}
				
				@Override
				public int getItemCount() {
					return data.size();
				}
			}
			
			// ==================== 3. المحول العمودي الديناميكي الشامل لكل الرفوف مع حفظ السكرول الأفقي ====================
			class HomeShelvesAdapter extends androidx.recyclerview.widget.RecyclerView.Adapter<HomeShelvesAdapter.ShelfViewHolder> {
				private static final int TYPE_QUICK_PICKS = 0;
				private static final int TYPE_SQUARE_SHELF = 1;
				private final androidx.recyclerview.widget.RecyclerView.RecycledViewPool sharedSquarePool =
				new androidx.recyclerview.widget.RecyclerView.RecycledViewPool();
				
				String getShelfKey(int position, nox.sound.pdv.YouTubeLibraryManager.HomeShelf shelf) {
					String title = (shelf != null && shelf.title != null) ? shelf.title.trim() : "shelf";
					return position + "_" + title;
				}
				
				void saveAllVisibleHorizontalStates(androidx.recyclerview.widget.RecyclerView parentRv) {
					if (parentRv == null) return;
					for (int i = 0; i < parentRv.getChildCount(); i++) {
						android.view.View child = parentRv.getChildAt(i);
						androidx.recyclerview.widget.RecyclerView.ViewHolder vh = parentRv.getChildViewHolder(child);
						if (vh instanceof ShelfViewHolder) {
							ShelfViewHolder svh = (ShelfViewHolder) vh;
							if (svh.boundShelfKey != null && svh.rvHorizontal != null && svh.rvHorizontal.getLayoutManager() != null) {
								horizontalScrollStates.put(svh.boundShelfKey, svh.rvHorizontal.getLayoutManager().onSaveInstanceState());
							}
						}
					}
				}
				
				void updateVisiblePlayingStates(androidx.recyclerview.widget.RecyclerView parentRv) {
					if (parentRv == null) return;
					for (int i = 0; i < parentRv.getChildCount(); i++) {
						android.view.View child = parentRv.getChildAt(i);
						androidx.recyclerview.widget.RecyclerView.ViewHolder vh = parentRv.getChildViewHolder(child);
						if (vh instanceof ShelfViewHolder) {
							ShelfViewHolder svh = (ShelfViewHolder) vh;
							if (svh.quickAdapter != null) svh.quickAdapter.updatePlayingState();
							if (svh.squareAdapter != null) svh.squareAdapter.updatePlayingState();
						}
					}
				}
				
				class ShelfViewHolder extends androidx.recyclerview.widget.RecyclerView.ViewHolder {
					android.widget.TextView tvStrapline;
					android.widget.TextView tvTitle;
					androidx.recyclerview.widget.RecyclerView rvHorizontal;
					QuickPicksGridAdapter quickAdapter;
					SquareShelfAdapter squareAdapter;
					String boundShelfKey = null;
					
					ShelfViewHolder(android.view.View rootSection,
					android.widget.TextView strap,
					android.widget.TextView title,
					androidx.recyclerview.widget.RecyclerView rv,
					int viewType) {
						super(rootSection);
						this.tvStrapline = strap;
						this.tvTitle = title;
						this.rvHorizontal = rv;
						if (viewType == TYPE_QUICK_PICKS) {
							this.quickAdapter = new QuickPicksGridAdapter();
							rv.setLayoutManager(new androidx.recyclerview.widget.GridLayoutManager(
							rootSection.getContext(), 4, androidx.recyclerview.widget.GridLayoutManager.HORIZONTAL, false
							));
							rv.setAdapter(this.quickAdapter);
						} else {
							this.squareAdapter = new SquareShelfAdapter();
							rv.setRecycledViewPool(sharedSquarePool);
							rv.setLayoutManager(new androidx.recyclerview.widget.LinearLayoutManager(
							rootSection.getContext(), androidx.recyclerview.widget.LinearLayoutManager.HORIZONTAL, false
							));
							rv.setAdapter(this.squareAdapter);
						}
						
						rv.addOnScrollListener(new androidx.recyclerview.widget.RecyclerView.OnScrollListener() {
							@Override
							public void onScrollStateChanged(androidx.recyclerview.widget.RecyclerView recyclerView, int newState) {
								if (newState == androidx.recyclerview.widget.RecyclerView.SCROLL_STATE_IDLE
								&& boundShelfKey != null && recyclerView.getLayoutManager() != null) {
									horizontalScrollStates.put(boundShelfKey, recyclerView.getLayoutManager().onSaveInstanceState());
								}
							}
						});
					}
				}
				
				@Override
				public int getItemViewType(int position) {
					if (position == 0 && !homeShelvesData.isEmpty()) {
						nox.sound.pdv.YouTubeLibraryManager.HomeShelf first = homeShelvesData.get(0);
						if (first != null && first.items != null && !first.items.isEmpty()) {
							String t0 = first.items.get(0).get("item_type") != null
							? String.valueOf(first.items.get(0).get("item_type")) : "song";
							if ("song".equalsIgnoreCase(t0)) return TYPE_QUICK_PICKS;
						}
					}
					return TYPE_SQUARE_SHELF;
				}
				
				@Override
				public ShelfViewHolder onCreateViewHolder(android.view.ViewGroup parent, int viewType) {
					android.content.Context ctx = parent.getContext();
					android.widget.LinearLayout section = new android.widget.LinearLayout(ctx);
					section.setOrientation(android.widget.LinearLayout.VERTICAL);
					android.view.ViewGroup.MarginLayoutParams secLp = new android.view.ViewGroup.MarginLayoutParams(
					android.view.ViewGroup.LayoutParams.MATCH_PARENT, android.view.ViewGroup.LayoutParams.WRAP_CONTENT
					);
					secLp.bottomMargin = (int) (24 * density);
					section.setLayoutParams(secLp);
					
					android.widget.LinearLayout headerRow = new android.widget.LinearLayout(ctx);
					headerRow.setOrientation(android.widget.LinearLayout.HORIZONTAL);
					headerRow.setGravity(android.view.Gravity.CENTER_VERTICAL);
					headerRow.setPadding((int) (16 * density), 0, (int) (16 * density), (int) (10 * density));
					
					android.widget.LinearLayout titleCol = new android.widget.LinearLayout(ctx);
					titleCol.setOrientation(android.widget.LinearLayout.VERTICAL);
					android.widget.LinearLayout.LayoutParams colLp = new android.widget.LinearLayout.LayoutParams(
					0, android.view.ViewGroup.LayoutParams.WRAP_CONTENT, 1f
					);
					
					android.widget.TextView tvStrap = new android.widget.TextView(ctx);
					tvStrap.setTextColor(textSecondaryColor);
					tvStrap.setTextSize(11f);
					tvStrap.setAllCaps(true);
					tvStrap.setLetterSpacing(0.06f);
					if (tfBold != null) tvStrap.setTypeface(tfBold, android.graphics.Typeface.BOLD);
					else tvStrap.setTypeface(null, android.graphics.Typeface.BOLD);
					tvStrap.setSingleLine(true);
					tvStrap.setVisibility(android.view.View.GONE);
					titleCol.addView(tvStrap);
					
					android.widget.TextView tvTitle = new android.widget.TextView(ctx);
					tvTitle.setTextColor(textPrimaryColor);
					tvTitle.setTextSize(20f);
					if (tfBold != null) tvTitle.setTypeface(tfBold, android.graphics.Typeface.BOLD);
					else tvTitle.setTypeface(null, android.graphics.Typeface.BOLD);
					tvTitle.setSingleLine(true);
					tvTitle.setEllipsize(android.text.TextUtils.TruncateAt.END);
					titleCol.addView(tvTitle);
					
					headerRow.addView(titleCol, colLp);
					section.addView(headerRow);
					
					androidx.recyclerview.widget.RecyclerView rv = new androidx.recyclerview.widget.RecyclerView(ctx);
					rv.setFocusable(false);
					rv.setHasFixedSize(true);
					rv.setNestedScrollingEnabled(false);
					rv.setOverScrollMode(android.view.View.OVER_SCROLL_NEVER);
					rv.setClipToPadding(false);
					if (viewType == TYPE_QUICK_PICKS) {
						rv.setPadding((int) (12 * density), 0, (int) (24 * density), 0);
					} else {
						rv.setPadding((int) (16 * density), 0, (int) (16 * density), 0);
					}
					section.addView(rv, new android.widget.LinearLayout.LayoutParams(
					android.view.ViewGroup.LayoutParams.MATCH_PARENT, android.view.ViewGroup.LayoutParams.WRAP_CONTENT
					));
					
					return new ShelfViewHolder(section, tvStrap, tvTitle, rv, viewType);
				}
				
				@Override
				public void onBindViewHolder(ShelfViewHolder holder, int position) {
					int pos = holder.getBindingAdapterPosition();
					if (pos == androidx.recyclerview.widget.RecyclerView.NO_POSITION || pos >= homeShelvesData.size()) return;
					nox.sound.pdv.YouTubeLibraryManager.HomeShelf shelf = homeShelvesData.get(pos);
					if (shelf == null) return;
					
					String key = getShelfKey(pos, shelf);
					holder.boundShelfKey = key;
					
					String strap = shelf.strapline != null ? shelf.strapline.trim() : "";
					if (!strap.isEmpty()) {
						holder.tvStrapline.setText(strap);
						holder.tvStrapline.setVisibility(android.view.View.VISIBLE);
					} else {
						holder.tvStrapline.setVisibility(android.view.View.GONE);
					}
					
					holder.tvTitle.setText(shelf.title != null && !shelf.title.trim().isEmpty() ? shelf.title.trim() : "Recommended");
					
					if (holder.quickAdapter != null) {
						holder.quickAdapter.setData(shelf.items);
					} else if (holder.squareAdapter != null) {
						holder.squareAdapter.setData(shelf.items);
					}
					
					android.os.Parcelable savedHorizontal = horizontalScrollStates.get(key);
					if (holder.rvHorizontal.getLayoutManager() != null) {
						if (savedHorizontal != null) {
							holder.rvHorizontal.getLayoutManager().onRestoreInstanceState(savedHorizontal);
						} else {
							holder.rvHorizontal.getLayoutManager().scrollToPosition(0);
						}
					}
				}
				
				@Override
				public void onViewRecycled(ShelfViewHolder holder) {
					if (holder.boundShelfKey != null && holder.rvHorizontal != null && holder.rvHorizontal.getLayoutManager() != null) {
						horizontalScrollStates.put(holder.boundShelfKey, holder.rvHorizontal.getLayoutManager().onSaveInstanceState());
					}
					super.onViewRecycled(holder);
				}
				
				@Override
				public int getItemCount() {
					return homeShelvesData.size();
				}
			}
			
			final HomeShelvesAdapter homeShelvesAdapter = new HomeShelvesAdapter();
			if (rvHomeShelves != null) {
				rvHomeShelves.setFocusable(false);
				rvHomeShelves.setLayoutManager(new androidx.recyclerview.widget.LinearLayoutManager(root.getContext()));
				rvHomeShelves.setAdapter(homeShelvesAdapter);
			}
			
			// ==================== تحميل وتنظيم كل رفوف الهوم ====================
			final android.os.Handler homeUiHandler = new android.os.Handler(android.os.Looper.getMainLooper());
			final boolean[] isFetchingHome = {false};
			final int[] homeFetchGen = {0};
			
			class NetworkChecker {
				boolean isOnline(android.content.Context ctx) {
					if (ctx == null) return false;
					try {
						android.net.ConnectivityManager cm =
						(android.net.ConnectivityManager) ctx.getSystemService(android.content.Context.CONNECTIVITY_SERVICE);
						if (cm == null) return false;
						if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.M) {
							android.net.Network net = cm.getActiveNetwork();
							if (net == null) return false;
							android.net.NetworkCapabilities caps = cm.getNetworkCapabilities(net);
							return caps != null && (
							caps.hasTransport(android.net.NetworkCapabilities.TRANSPORT_WIFI)
							|| caps.hasTransport(android.net.NetworkCapabilities.TRANSPORT_CELLULAR)
							|| caps.hasTransport(android.net.NetworkCapabilities.TRANSPORT_ETHERNET)
							|| caps.hasTransport(android.net.NetworkCapabilities.TRANSPORT_VPN)
							);
						} else {
							android.net.NetworkInfo info = cm.getActiveNetworkInfo();
							return info != null && info.isConnected();
						}
					} catch (Exception ignored) {
						return false;
					}
				}
			}
			final NetworkChecker netChecker = new NetworkChecker();
			
			class HomeLoader {
				private boolean isCollectionItem(java.util.HashMap<String, Object> item) {
					return playbackHelper.isCollectionItem(item);
				}
				
				private boolean isSongDominantShelf(nox.sound.pdv.YouTubeLibraryManager.HomeShelf shelf) {
					if (shelf == null || shelf.items == null || shelf.items.isEmpty()) return false;
					int songCount = 0;
					for (java.util.HashMap<String, Object> item : shelf.items) {
						if (item != null && !isCollectionItem(item)) songCount++;
					}
					return songCount * 2 >= shelf.items.size();
				}
				
				private java.util.ArrayList<nox.sound.pdv.YouTubeLibraryManager.HomeShelf> organizeAllShelves(
				java.util.ArrayList<nox.sound.pdv.YouTubeLibraryManager.HomeShelf> rawShelves) {
					java.util.ArrayList<nox.sound.pdv.YouTubeLibraryManager.HomeShelf> result = new java.util.ArrayList<>();
					if (rawShelves == null || rawShelves.isEmpty()) return result;
					
					int quickIdx = -1;
					for (int i = 0; i < rawShelves.size(); i++) {
						nox.sound.pdv.YouTubeLibraryManager.HomeShelf s = rawShelves.get(i);
						if (s != null && s.items != null && !s.items.isEmpty() && isSongDominantShelf(s)) {
							String t = s.title != null ? s.title.toLowerCase(java.util.Locale.ROOT) : "";
							if (t.contains("quick") || t.contains("اختيارات") || quickIdx == -1) {
								quickIdx = i;
								if (t.contains("quick") || t.contains("اختيارات")) break;
							}
						}
					}
					
					if (quickIdx != -1) {
						nox.sound.pdv.YouTubeLibraryManager.HomeShelf qShelf = rawShelves.get(quickIdx);
						java.util.ArrayList<java.util.HashMap<String, Object>> qSongs = new java.util.ArrayList<>();
						for (java.util.HashMap<String, Object> item : qShelf.items) {
							if (item != null && !isCollectionItem(item)) qSongs.add(item);
						}
						if (!qSongs.isEmpty()) {
							result.add(new nox.sound.pdv.YouTubeLibraryManager.HomeShelf(qShelf.title, qShelf.strapline, qSongs));
						}
					}
					
					for (int i = 0; i < rawShelves.size(); i++) {
						if (i == quickIdx) continue;
						nox.sound.pdv.YouTubeLibraryManager.HomeShelf s = rawShelves.get(i);
						if (s != null && s.items != null && !s.items.isEmpty()) {
							result.add(s);
						}
					}
					return result;
				}
				
				void showLoggedOutState() {
					homeFetchGen[0]++;
					isFetchingHome[0] = false;
					savedScrollY[0] = 0;
					horizontalScrollStates.clear();
					if (!homeShelvesData.isEmpty()) {
						homeShelvesData.clear();
						homeShelvesAdapter.notifyDataSetChanged();
					}
					if (pullRefreshLayout != null) pullRefreshLayout.stopRefreshing();
					nox.sound.pdv.SkeletonLoadingHelper.hide(layoutHomeSkeleton);
					if (layoutSmartShelves != null && layoutSmartShelves.getVisibility() != android.view.View.GONE) {
						layoutSmartShelves.setVisibility(android.view.View.GONE);
					}
					if (noMusicFoundLayout != null && noMusicFoundLayout.getVisibility() != android.view.View.GONE) {
						noMusicFoundLayout.setVisibility(android.view.View.GONE);
					}
					if (scrollViewPage != null && scrollViewPage.getScrollY() != 0) {
						scrollViewPage.scrollTo(0, 0);
					}
					guestLoginController.show();
				}
				
				void showOfflineState() {
					guestLoginController.hide();
					nox.sound.pdv.SkeletonLoadingHelper.hide(layoutHomeSkeleton);
					if (layoutSmartShelves != null) layoutSmartShelves.setVisibility(android.view.View.GONE);
					if (noMusicFoundLayout != null) {
						noMusicFoundLayout.setVisibility(android.view.View.VISIBLE);
						if (ivEmptyIcon != null) {
							ivEmptyIcon.setImageResource(R.drawable.icon_wifi);
						}
						if (tvEmptyTitle != null) tvEmptyTitle.setText("Check Your Internet");
						if (tvEmptyDesc != null) tvEmptyDesc.setText("Swipe down to refresh");
						android.view.View.OnClickListener retryAction = v -> load(true);
						noMusicFoundLayout.setOnClickListener(retryAction);
						if (btnGoSettings != null) {
							btnGoSettings.setVisibility(android.view.View.VISIBLE);
							btnGoSettings.setOnClickListener(retryAction);
						}
						if (tvActionBtn != null) tvActionBtn.setText("Retry");
					}
				}
				
				void load(final boolean forceRefresh) {
					if (!isAdded() || getView() == null) return;
					
					final android.content.Context ctx = root.getContext();
					final boolean isLoggedIn = nox.sound.pdv.YouTubeAccountManager.isLoggedIn(ctx);
					final boolean authChanged = (isLoggedIn != lastKnownLoggedIn[0]);
					lastKnownLoggedIn[0] = isLoggedIn;
					
					if (!isLoggedIn) {
						showLoggedOutState();
						return;
					}
					
					guestIntroPlayed[0] = false;
					guestLoginController.hide();
					
					if (authChanged) {
						savedScrollY[0] = 0;
						horizontalScrollStates.clear();
						homeShelvesData.clear();
						homeShelvesAdapter.notifyDataSetChanged();
					}
					
					final boolean effectiveForceRefresh = forceRefresh || authChanged;
					
					if (!effectiveForceRefresh && !homeShelvesData.isEmpty()) {
						nox.sound.pdv.SkeletonLoadingHelper.hide(layoutHomeSkeleton);
						if (noMusicFoundLayout != null) noMusicFoundLayout.setVisibility(android.view.View.GONE);
						if (layoutSmartShelves != null) layoutSmartShelves.setVisibility(android.view.View.VISIBLE);
						restoreVerticalScrollTask.run();
						return;
					}
					
					if (!effectiveForceRefresh && isFetchingHome[0]) {
						return;
					}
					
					final boolean isOnline = netChecker.isOnline(ctx);
					if (!isOnline) {
						isFetchingHome[0] = false;
						if (pullRefreshLayout != null) pullRefreshLayout.stopRefreshing();
						nox.sound.pdv.SkeletonLoadingHelper.hide(layoutHomeSkeleton);
						if (homeShelvesData.isEmpty()) {
							showOfflineState();
						}
						return;
					}
					
					if (effectiveForceRefresh) {
						savedScrollY[0] = 0;
						horizontalScrollStates.clear();
					}
					
					final int reqGen = ++homeFetchGen[0];
					isFetchingHome[0] = true;
					if (noMusicFoundLayout != null) noMusicFoundLayout.setVisibility(android.view.View.GONE);
					
					if (homeShelvesData.isEmpty()) {
						if (layoutSmartShelves != null) layoutSmartShelves.setVisibility(android.view.View.GONE);
						nox.sound.pdv.SkeletonLoadingHelper.showHome(layoutHomeSkeleton);
					} else {
						if (layoutSmartShelves != null) layoutSmartShelves.setVisibility(android.view.View.VISIBLE);
					}
					
					nox.sound.pdv.YouTubeLibraryManager.fetchSmartHome(ctx, effectiveForceRefresh, new nox.sound.pdv.YouTubeLibraryManager.OnSmartHomeLoadedListener() {
						@Override
						public void onSmartHomeLoaded(java.util.ArrayList<nox.sound.pdv.YouTubeLibraryManager.HomeShelf> shelves) {
							if (reqGen != homeFetchGen[0]) return;
							isFetchingHome[0] = false;
							if (pullRefreshLayout != null) pullRefreshLayout.stopRefreshing();
							if (!isAdded() || getView() == null) return;
							
							if (!nox.sound.pdv.YouTubeAccountManager.isLoggedIn(root.getContext())) {
								showLoggedOutState();
								return;
							}
							
							nox.sound.pdv.SkeletonLoadingHelper.hide(layoutHomeSkeleton);
							
							java.util.ArrayList<nox.sound.pdv.YouTubeLibraryManager.HomeShelf> organized = organizeAllShelves(shelves);
							homeShelvesData.clear();
							homeShelvesData.addAll(organized);
							homeShelvesAdapter.notifyDataSetChanged();
							
							if (homeShelvesData.isEmpty() && !netChecker.isOnline(root.getContext())) {
								showOfflineState();
							} else {
								if (noMusicFoundLayout != null) noMusicFoundLayout.setVisibility(android.view.View.GONE);
								if (layoutSmartShelves != null) layoutSmartShelves.setVisibility(android.view.View.VISIBLE);
								restoreVerticalScrollTask.run();
							}
						}
						
						@Override
						public void onError(String error) {
							if (reqGen != homeFetchGen[0]) return;
							isFetchingHome[0] = false;
							if (pullRefreshLayout != null) pullRefreshLayout.stopRefreshing();
							if (!isAdded() || getView() == null) return;
							
							if (!nox.sound.pdv.YouTubeAccountManager.isLoggedIn(root.getContext())) {
								showLoggedOutState();
								return;
							}
							
							nox.sound.pdv.SkeletonLoadingHelper.hide(layoutHomeSkeleton);
							if (homeShelvesData.isEmpty()) {
								showOfflineState();
							}
						}
					});
				}
			}
			final HomeLoader homeLoader = new HomeLoader();
			
			final Runnable syncAuthAndReload = () -> {
				if (!isAdded() || getView() == null) return;
				android.content.Context ctx = root.getContext();
				if (ctx == null) return;
				boolean curLoggedIn = nox.sound.pdv.YouTubeAccountManager.isLoggedIn(ctx);
				if (curLoggedIn != lastKnownLoggedIn[0]) {
					homeLoader.load(true);
				} else if (!curLoggedIn) {
					homeLoader.showLoggedOutState();
				}
			};
			
			if (pullRefreshLayout != null) {
				pullRefreshLayout.setOnRefreshListener(() -> homeLoader.load(true));
			}
			
			final Runnable handleNetworkLost = () -> {
				if (!isAdded() || getView() == null) return;
				if (!nox.sound.pdv.YouTubeAccountManager.isLoggedIn(root.getContext())) return;
				if (!netChecker.isOnline(root.getContext())) {
					isFetchingHome[0] = false;
					if (pullRefreshLayout != null) pullRefreshLayout.stopRefreshing();
					nox.sound.pdv.SkeletonLoadingHelper.hide(layoutHomeSkeleton);
					if (homeShelvesData.isEmpty()) {
						homeLoader.showOfflineState();
					}
				}
			};
			
			final Runnable handleNetworkAvailable = () -> {
				if (!isAdded() || getView() == null) return;
				if (!nox.sound.pdv.YouTubeAccountManager.isLoggedIn(root.getContext())) return;
				if (netChecker.isOnline(root.getContext())) {
					if (homeShelvesData.isEmpty()
					|| (noMusicFoundLayout != null && noMusicFoundLayout.getVisibility() == android.view.View.VISIBLE)) {
						homeLoader.load(true);
					}
				}
			};
			
			android.net.ConnectivityManager.NetworkCallback tempNetCb = null;
			android.content.BroadcastReceiver tempNetRx = null;
			final android.net.ConnectivityManager cm =
			(android.net.ConnectivityManager) root.getContext().getSystemService(android.content.Context.CONNECTIVITY_SERVICE);
			
			if (cm != null && android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.N) {
				tempNetCb = new android.net.ConnectivityManager.NetworkCallback() {
					@Override
					public void onAvailable(android.net.Network network) {
						homeUiHandler.removeCallbacks(handleNetworkLost);
						homeUiHandler.removeCallbacks(handleNetworkAvailable);
						homeUiHandler.postDelayed(handleNetworkAvailable, 250L);
					}
					
					@Override
					public void onLost(android.net.Network network) {
						homeUiHandler.removeCallbacks(handleNetworkLost);
						homeUiHandler.postDelayed(handleNetworkLost, 250L);
					}
				};
				try {
					cm.registerDefaultNetworkCallback(tempNetCb);
				} catch (Exception ignored) {
					tempNetCb = null;
				}
			} else {
				tempNetRx = new android.content.BroadcastReceiver() {
					@Override
					public void onReceive(android.content.Context context, android.content.Intent intent) {
						if (netChecker.isOnline(context)) {
							homeUiHandler.removeCallbacks(handleNetworkLost);
							homeUiHandler.post(handleNetworkAvailable);
						} else {
							homeUiHandler.removeCallbacks(handleNetworkLost);
							homeUiHandler.postDelayed(handleNetworkLost, 200L);
						}
					}
				};
				try {
					root.getContext().registerReceiver(tempNetRx, new android.content.IntentFilter(android.net.ConnectivityManager.CONNECTIVITY_ACTION));
				} catch (Exception ignored) {
					tempNetRx = null;
				}
			}
			final android.net.ConnectivityManager.NetworkCallback networkCallback = tempNetCb;
			final android.content.BroadcastReceiver networkReceiver = tempNetRx;
			
			final android.content.BroadcastReceiver playerSyncReceiver = new android.content.BroadcastReceiver() {
				@Override
				public void onReceive(android.content.Context context, android.content.Intent intent) {
					if (!isAdded() || getView() == null) return;
					homeShelvesAdapter.updateVisiblePlayingStates(rvHomeShelves);
				}
			};
			android.content.IntentFilter uiFilter = new android.content.IntentFilter("MFLOW_UPDATE_PLAYER_UI");
			if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.TIRAMISU) {
				root.getContext().registerReceiver(playerSyncReceiver, uiFilter, android.content.Context.RECEIVER_EXPORTED);
			} else {
				root.getContext().registerReceiver(playerSyncReceiver, uiFilter);
			}
			
			try {
				getViewLifecycleOwner().getLifecycle().addObserver(new androidx.lifecycle.LifecycleEventObserver() {
					@Override
					public void onStateChanged(androidx.lifecycle.LifecycleOwner source, androidx.lifecycle.Lifecycle.Event event) {
						if (event == androidx.lifecycle.Lifecycle.Event.ON_RESUME) {
							syncAuthAndReload.run();
						}
					}
				});
			} catch (Throwable ignored) {}
			
			final android.view.ViewTreeObserver.OnWindowFocusChangeListener windowFocusListener = hasFocus -> {
				if (hasFocus && isAdded() && getView() != null) {
					boolean curLoggedIn = nox.sound.pdv.YouTubeAccountManager.isLoggedIn(root.getContext());
					if (curLoggedIn != lastKnownLoggedIn[0]) {
						homeLoader.load(true);
					} else if (!curLoggedIn) {
						homeLoader.showLoggedOutState();
					} else {
						homeShelvesAdapter.updateVisiblePlayingStates(rvHomeShelves);
						restoreVerticalScrollTask.run();
					}
				}
			};
			root.getViewTreeObserver().addOnWindowFocusChangeListener(windowFocusListener);
			
			final android.view.ViewTreeObserver.OnGlobalLayoutListener visibilityAuthListener = () -> {
				if (isAdded() && getView() != null && root.isShown()) {
					syncAuthAndReload.run();
				}
			};
			root.getViewTreeObserver().addOnGlobalLayoutListener(visibilityAuthListener);
			
			root.addOnAttachStateChangeListener(new android.view.View.OnAttachStateChangeListener() {
				@Override
				public void onViewAttachedToWindow(android.view.View v) {
					homeLoader.load(false);
				}
				
				@Override
				public void onViewDetachedFromWindow(android.view.View v) {
					guestLoginController.stopPulse();
					if (playbackHelper.activeSongPopup != null && playbackHelper.activeSongPopup.isShowing()) {
						try { playbackHelper.activeSongPopup.dismiss(); } catch (Exception ignored) {}
					}
					try {
						v.getViewTreeObserver().removeOnWindowFocusChangeListener(windowFocusListener);
						v.getViewTreeObserver().removeOnGlobalLayoutListener(visibilityAuthListener);
					} catch (Exception ignored) {}
					homeShelvesAdapter.saveAllVisibleHorizontalStates(rvHomeShelves);
					nox.sound.pdv.SkeletonLoadingHelper.hide(layoutHomeSkeleton);
					homeUiHandler.removeCallbacksAndMessages(null);
					try {
						root.getContext().unregisterReceiver(playerSyncReceiver);
					} catch (Exception ignored) {}
					if (cm != null && networkCallback != null && android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.N) {
						try {
							cm.unregisterNetworkCallback(networkCallback);
						} catch (Exception ignored) {}
					}
					if (networkReceiver != null) {
						try {
							root.getContext().unregisterReceiver(networkReceiver);
						} catch (Exception ignored) {}
					}
				}
			});
			
			homeLoader.load(false);
		}
		
	}
}