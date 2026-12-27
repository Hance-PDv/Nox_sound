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
import androidx.vectordrawable.*;
import androidx.vectordrawable.animated.*;
import com.bumptech.glide.*;
import com.bumptech.glide.disklrucache.*;
import com.bumptech.glide.gifdecoder.*;
import com.tencent.mmkv.*;
import java.io.*;
import java.text.*;
import java.util.*;
import java.util.Timer;
import java.util.TimerTask;
import java.util.regex.*;
import nox.sound.pdv.databinding.*;
import org.json.*;

public class MainActivity extends AppCompatActivity {
	
	private Timer _timer = new Timer();
	
	private MainBinding binding;
	
	private Intent intent = new Intent();
	private TimerTask timer;
	
	@Override
	protected void onCreate(Bundle _savedInstanceState) {
		super.onCreate(_savedInstanceState);
		binding = MainBinding.inflate(getLayoutInflater());
		setContentView(binding.getRoot());
		initialize(_savedInstanceState);
		initializeLogic();
	}
	
	private void initialize(Bundle _savedInstanceState) {
	}
	
	private void initializeLogic() {
		final android.os.Handler mainHandler = new android.os.Handler(android.os.Looper.getMainLooper());
		final long startTime = System.currentTimeMillis();
		
		final String currentVersionName = RemoteConfigManager.getInstalledVersionName(this);
		boolean detectedUpdate = false;
		try {
			android.content.pm.PackageInfo pInfo = getPackageManager().getPackageInfo(getPackageName(), 0);
			if (pInfo != null && pInfo.lastUpdateTime > pInfo.firstInstallTime + 10000L) {
				detectedUpdate = true;
			}
		} catch (Exception ignored) {}
		
		boolean hasInternet = false;
		try {
			android.net.ConnectivityManager cm = (android.net.ConnectivityManager) getSystemService(android.content.Context.CONNECTIVITY_SERVICE);
			if (cm != null) {
				if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.M) {
					android.net.Network activeNet = cm.getActiveNetwork();
					android.net.NetworkCapabilities caps = activeNet != null ? cm.getNetworkCapabilities(activeNet) : null;
					hasInternet = caps != null && (
					caps.hasTransport(android.net.NetworkCapabilities.TRANSPORT_WIFI)
					|| caps.hasTransport(android.net.NetworkCapabilities.TRANSPORT_CELLULAR)
					|| caps.hasTransport(android.net.NetworkCapabilities.TRANSPORT_ETHERNET)
					|| caps.hasTransport(android.net.NetworkCapabilities.TRANSPORT_VPN)
					);
				} else {
					@SuppressWarnings("deprecation")
					android.net.NetworkInfo netInfo = cm.getActiveNetworkInfo();
					hasInternet = netInfo != null && netInfo.isConnected();
				}
			}
		} catch (Exception ignored) {}
		final boolean isOnline = hasInternet;
		
		final java.util.concurrent.atomic.AtomicReference<RemoteConfigManager.ConfigData> pendingConfig = new java.util.concurrent.atomic.AtomicReference<>(null);
		final java.util.concurrent.atomic.AtomicBoolean earlyCheckDone = new java.util.concurrent.atomic.AtomicBoolean(false);
		final java.util.concurrent.atomic.AtomicReference<Runnable> onUpdateReadyCallback = new java.util.concurrent.atomic.AtomicReference<>(null);
		final java.util.concurrent.atomic.AtomicReference<Runnable> onProceedReadyCallback = new java.util.concurrent.atomic.AtomicReference<>(null);
		
		RemoteConfigManager.fetch(getApplicationContext(), new RemoteConfigManager.ConfigCallback() {
			@Override
			public void onConfigLoaded(@androidx.annotation.NonNull RemoteConfigManager.ConfigData config) {
				pendingConfig.set(config);
				earlyCheckDone.set(true);
				Runnable updateCb = onUpdateReadyCallback.get();
				if (updateCb != null) mainHandler.post(updateCb);
			}
			
			@Override
			public void onFetchFailed() {
				earlyCheckDone.set(true);
				Runnable proceedCb = onProceedReadyCallback.get();
				if (proceedCb != null) mainHandler.post(proceedCb);
			}
		});
		
		// Views
		final android.view.View rootSplashFrame = findViewById(R.id.root_splash_frame);
		final android.view.View canvasAmbientBg = findViewById(R.id.canvas_ambient_bg);
		final android.view.View splashContainer = findViewById(R.id.splash_content_container);
		final android.view.View maintenanceContainer = findViewById(R.id.maintenance_container);
		final android.view.View onboardingContainer = findViewById(R.id.onboarding_container);
		
		final android.view.View maintSpacerTop = findViewById(R.id.maint_spacer_top);
		final android.view.View maintSpacerBottom = findViewById(R.id.maint_spacer_bottom);
		final android.view.View updateHeroStage = findViewById(R.id.update_hero_stage);
		final android.view.View maintIconWrapper = findViewById(R.id.maint_icon_wrapper);
		final android.widget.TextView txtUpdateBadge = findViewById(R.id.txt_update_badge);
		final android.view.View layoutMaintTitleRow = findViewById(R.id.layout_maint_title_row);
		final android.widget.TextView txtMaintTitle = findViewById(R.id.txt_maint_title);
		final android.widget.TextView txtMaintVersion = findViewById(R.id.txt_maint_version);
		final android.view.View updateNotesCard = findViewById(R.id.update_notes_card);
		final android.widget.TextView txtWhatsNewLabel = findViewById(R.id.txt_whats_new_label);
		final android.widget.ScrollView vscroll2 = findViewById(R.id.vscroll2);
		final android.widget.TextView txtMaintMessage = findViewById(R.id.txt_maint_message);
		final android.view.View maintBottomContainer = findViewById(R.id.maint_bottom_container);
		final android.widget.FrameLayout btnMaintUpdate = findViewById(R.id.btn_maint_update);
		final android.widget.TextView txtBtnUpdate = findViewById(R.id.txt_btn_update);
		final android.widget.TextView btnMaintSkip = findViewById(R.id.btn_maint_skip);
		final android.view.View containerDontRemind = findViewById(R.id.container_dont_remind);
		final android.widget.CheckBox chkDontRemind = findViewById(R.id.chk_dont_remind);
		final android.widget.TextView txtDontRemind = findViewById(R.id.txt_dont_remind);
		final android.widget.TextView txtMaintFooter = findViewById(R.id.txt_maint_footer);
		
		final android.view.View txtM = findViewById(R.id.txt_m);
		final android.view.View fullNameContainer = findViewById(R.id.full_name_container);
		final android.view.View bottomContainer = findViewById(R.id.bottom_container);
		final android.widget.TextView textView8 = findViewById(R.id.textview8);
		final android.widget.TextView txtFlow = findViewById(R.id.txt_flow);
		final android.widget.TextView txtVersion = findViewById(R.id.txt_version);
		final android.widget.TextView textView9 = findViewById(R.id.textview9);
		final android.widget.TextView textView1 = findViewById(R.id.textview1);
		final android.view.View lottieLoading = findViewById(R.id.lottie_loading);
		
		final android.view.View btnOnboardBack = findViewById(R.id.btn_onboard_back);
		final android.widget.ImageView imgOnboardBack = findViewById(R.id.imageview4);
		final android.view.View onboardWavyProgress = findViewById(R.id.onboard_wavy_progress);
		final android.widget.TextView txtOnboardStep = findViewById(R.id.txt_onboard_step);
		final android.view.View onboardHeroBadge = findViewById(R.id.onboard_hero_badge);
		final android.widget.TextView txtOnboardTitle = findViewById(R.id.txt_onboard_title);
		final android.widget.TextView txtOnboardSubtitle = findViewById(R.id.txt_onboard_subtitle);
		final android.view.View layoutOnboardStep1 = findViewById(R.id.layout_onboard_step1);
		final android.view.View layoutOnboardStep2 = findViewById(R.id.layout_onboard_step2);
		final android.view.View cardFeat1 = findViewById(R.id.card_feat_1);
		final android.view.View cardFeat2 = findViewById(R.id.card_feat_2);
		final android.view.View cardFeat3 = findViewById(R.id.card_feat_3);
		final android.view.View iconFeat1 = findViewById(R.id.icon_feat_1);
		final android.view.View iconFeat2 = findViewById(R.id.icon_feat_2);
		final android.view.View iconFeat3 = findViewById(R.id.icon_feat_3);
		final android.view.View cardPermAudio = findViewById(R.id.card_perm_audio);
		final android.view.View cardPermNotif = findViewById(R.id.card_perm_notif);
		final android.view.View iconPermAudio = findViewById(R.id.icon_perm_audio);
		final android.view.View iconPermNotif = findViewById(R.id.icon_perm_notif);
		final android.widget.TextView badgePermAudio = findViewById(R.id.badge_perm_audio);
		final android.widget.TextView badgePermNotif = findViewById(R.id.badge_perm_notif);
		final android.widget.TextView txtOnboardPrivacy = findViewById(R.id.txt_onboard_privacy);
		final android.view.View btnOnboardPrimary = findViewById(R.id.btn_onboard_primary);
		final android.widget.TextView txtBtnOnboardPrimary = findViewById(R.id.txt_btn_onboard_primary);
		final android.widget.TextView btnOnboardSkipPerms = findViewById(R.id.btn_onboard_skip_perms);
		
		// Constants & Colors (unified with SettingHelper)
		final float density = getResources().getDisplayMetrics().density;
		final float OUTER_R = 22f;
		final float INNER_R = 6f;
		final long IDEAL_ANIMATION_MS = 2100L;
		final long EXTRA_CHECK_MS = isOnline ? 1000L : 0L;
		final long MAX_SPLASH_WAIT_MS = IDEAL_ANIMATION_MS + EXTRA_CHECK_MS;
		final String KEY_ONBOARDING_DONE = "key_onboarding_completed_v1";
		
		final int primaryColor = androidx.core.content.ContextCompat.getColor(this, R.color.lumina_primary);
		final int innerColor = androidx.core.content.ContextCompat.getColor(this, R.color.lumina_bg);
		final int textPrimaryColor = androidx.core.content.ContextCompat.getColor(this, R.color.lumina_text_primary);
		final int textSecondaryColor = androidx.core.content.ContextCompat.getColor(this, R.color.lumina_text_secondary);
		
		android.util.TypedValue tvOnPrimary = new android.util.TypedValue();
		getTheme().resolveAttribute(com.google.android.material.R.attr.colorOnPrimary, tvOnPrimary, true);
		final int onPrimaryColor = tvOnPrimary.resourceId != 0
		? androidx.core.content.ContextCompat.getColor(this, tvOnPrimary.resourceId)
		: (tvOnPrimary.data != 0 ? tvOnPrimary.data : android.graphics.Color.WHITE);
		
		final boolean isLight = androidx.core.graphics.ColorUtils.calculateLuminance(innerColor) > 0.5;
		final double bgLum = androidx.core.graphics.ColorUtils.calculateLuminance(innerColor);
		final int surfaceSegment = isLight
		? (bgLum > 0.94
		? androidx.core.graphics.ColorUtils.blendARGB(innerColor, 0xFF000000, 0.042f)
		: androidx.core.graphics.ColorUtils.blendARGB(innerColor, 0xFFFFFFFF, 0.80f))
		: androidx.core.graphics.ColorUtils.blendARGB(innerColor, 0xFFFFFFFF, 0.068f);
		final int surfaceHairline = androidx.core.graphics.ColorUtils.setAlphaComponent(
		isLight ? 0xFF000000 : 0xFFFFFFFF, isLight ? 20 : 22);
		final int accentBadgeBg = androidx.core.graphics.ColorUtils.setAlphaComponent(primaryColor, isLight ? 28 : 38);
		final int neutralBadgeBg = androidx.core.graphics.ColorUtils.setAlphaComponent(textPrimaryColor, isLight ? 16 : 20);
		final int rippleOverlayColor = androidx.core.graphics.ColorUtils.setAlphaComponent(textPrimaryColor, isLight ? 24 : 30);
		
		final boolean isRtlLayout = (rootSplashFrame != null
		? androidx.core.view.ViewCompat.getLayoutDirection(rootSplashFrame)
		: getResources().getConfiguration().getLayoutDirection()) == android.view.View.LAYOUT_DIRECTION_RTL;
		
		final class DesignSystem {
			float dp(float val) {
				return android.util.TypedValue.applyDimension(
				android.util.TypedValue.COMPLEX_UNIT_DIP, val, getResources().getDisplayMetrics());
			}
			
			float[] buildCornerRadii(float topStart, float topEnd, float botEnd, float botStart) {
				float ts = dp(topStart);
				float te = dp(topEnd);
				float be = dp(botEnd);
				float bs = dp(botStart);
				return isRtlLayout
				? new float[]{te, te, ts, ts, bs, bs, be, be}
				: new float[]{ts, ts, te, te, be, be, bs, bs};
			}
			
			android.graphics.drawable.GradientDrawable cornerBg(int fillColor, float topStart, float topEnd,
			float botEnd, float botStart,
			int strokeCol, float strokeWidthDp) {
				android.graphics.drawable.GradientDrawable gd = new android.graphics.drawable.GradientDrawable();
				gd.setColor(fillColor);
				gd.setCornerRadii(buildCornerRadii(topStart, topEnd, botEnd, botStart));
				if (strokeWidthDp > 0f) {
					gd.setStroke((int) Math.max(1f, dp(strokeWidthDp)), strokeCol);
				}
				return gd;
			}
			
			android.graphics.drawable.Drawable segmentedRipple(int fillColor, float topStart, float topEnd,
			float botEnd, float botStart,
			int strokeCol, float strokeWidthDp) {
				android.graphics.drawable.GradientDrawable content = cornerBg(
				fillColor, topStart, topEnd, botEnd, botStart, strokeCol, strokeWidthDp);
				android.graphics.drawable.GradientDrawable mask = cornerBg(
				0xFFFFFFFF, topStart, topEnd, botEnd, botStart, 0, 0f);
				return new android.graphics.drawable.RippleDrawable(
				android.content.res.ColorStateList.valueOf(rippleOverlayColor), content, mask);
			}
			
			void setBottomMarginDp(android.view.View v, float marginDp) {
				if (v == null || !(v.getLayoutParams() instanceof android.view.ViewGroup.MarginLayoutParams)) return;
				android.view.ViewGroup.MarginLayoutParams mlp = (android.view.ViewGroup.MarginLayoutParams) v.getLayoutParams();
				int targetPx = (int) dp(marginDp);
				if (mlp.bottomMargin != targetPx) {
					mlp.bottomMargin = targetPx;
					v.setLayoutParams(mlp);
				}
			}
		}
		final DesignSystem ds = new DesignSystem();
		
		// System bars & insets (unchanged)
		try {
			android.view.Window window = getWindow();
			if (window != null) {
				androidx.core.view.WindowCompat.setDecorFitsSystemWindows(window, false);
				if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.LOLLIPOP) {
					window.clearFlags(android.view.WindowManager.LayoutParams.FLAG_TRANSLUCENT_STATUS
					| android.view.WindowManager.LayoutParams.FLAG_TRANSLUCENT_NAVIGATION);
					window.addFlags(android.view.WindowManager.LayoutParams.FLAG_DRAWS_SYSTEM_BAR_BACKGROUNDS);
					window.setStatusBarColor(android.graphics.Color.TRANSPARENT);
					window.setNavigationBarColor(android.graphics.Color.TRANSPARENT);
				}
				if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.Q) {
					window.setStatusBarContrastEnforced(false);
					window.setNavigationBarContrastEnforced(false);
				}
				androidx.core.view.WindowInsetsControllerCompat insetsController =
				androidx.core.view.WindowCompat.getInsetsController(window, window.getDecorView());
				if (insetsController != null) {
					insetsController.setAppearanceLightStatusBars(isLight);
					insetsController.setAppearanceLightNavigationBars(isLight);
				}
			}
		} catch (Throwable ignored) {}
		
		for (android.view.View insetTarget : new android.view.View[]{splashContainer, maintenanceContainer, onboardingContainer}) {
			if (insetTarget == null) continue;
			final int pL = insetTarget.getPaddingLeft();
			final int pT = insetTarget.getPaddingTop();
			final int pR = insetTarget.getPaddingRight();
			final int pB = insetTarget.getPaddingBottom();
			androidx.core.view.ViewCompat.setOnApplyWindowInsetsListener(insetTarget, (v, insets) -> {
				androidx.core.graphics.Insets sys = insets.getInsets(
				androidx.core.view.WindowInsetsCompat.Type.systemBars()
				| androidx.core.view.WindowInsetsCompat.Type.displayCutout()
				);
				v.setPadding(pL + sys.left, pT + sys.top, pR + sys.right, pB + sys.bottom);
				return insets;
			});
			androidx.core.view.ViewCompat.requestApplyInsets(insetTarget);
		}
		
		// Typography (unified with SettingHelper)
		android.graphics.Typeface tempBold = android.graphics.Typeface.DEFAULT_BOLD;
		android.graphics.Typeface tempReg = android.graphics.Typeface.DEFAULT;
		try {
			tempBold = android.graphics.Typeface.createFromAsset(getAssets(), "fonts/bold.ttf");
			tempReg = android.graphics.Typeface.createFromAsset(getAssets(), "fonts/regular.ttf");
		} catch (Exception ignored) {}
		final android.graphics.Typeface fontBold = tempBold;
		final android.graphics.Typeface fontRegular = tempReg;
		
		for (int id : new int[]{
			R.id.textview8, R.id.txt_flow, R.id.txt_version,
			R.id.txt_onboard_step, R.id.txt_onboard_title,
			R.id.txt_feat1_title, R.id.txt_feat2_title, R.id.txt_feat3_title,
			R.id.txt_perm_audio_title, R.id.txt_perm_notif_title,
			R.id.badge_perm_audio, R.id.badge_perm_notif,
			R.id.txt_btn_onboard_primary, R.id.btn_onboard_skip_perms,
			R.id.txt_btn_update, R.id.btn_maint_skip,
			R.id.txt_update_badge, R.id.txt_maint_version, R.id.txt_maint_title,
			R.id.txt_whats_new_label
		}) {
			android.widget.TextView tv = findViewById(id);
			if (tv != null) tv.setTypeface(fontBold, android.graphics.Typeface.BOLD);
		}
		for (int id : new int[]{
			R.id.textview9, R.id.textview1,
			R.id.txt_onboard_subtitle, R.id.txt_feat1_desc, R.id.txt_feat2_desc, R.id.txt_feat3_desc,
			R.id.txt_perm_audio_desc, R.id.txt_perm_notif_desc, R.id.txt_onboard_privacy,
			R.id.txt_maint_message, R.id.txt_dont_remind, R.id.txt_maint_footer
		}) {
			android.widget.TextView tv = findViewById(id);
			if (tv != null) tv.setTypeface(fontRegular, android.graphics.Typeface.NORMAL);
		}
		
		for (int id : new int[]{
			R.id.txt_flow, R.id.txt_maint_title, R.id.txt_maint_version,
			R.id.btn_maint_skip, R.id.txt_onboard_title,
			R.id.txt_feat1_title, R.id.txt_feat2_title, R.id.txt_feat3_title,
			R.id.txt_perm_audio_title, R.id.txt_perm_notif_title,
			R.id.btn_onboard_skip_perms
		}) {
			android.widget.TextView tv = findViewById(id);
			if (tv != null) tv.setTextColor(textPrimaryColor);
		}
		for (int id : new int[]{
			R.id.txt_version, R.id.textview9, R.id.textview1,
			R.id.txt_whats_new_label, R.id.txt_maint_message,
			R.id.txt_dont_remind, R.id.txt_maint_footer,
			R.id.txt_onboard_step, R.id.txt_onboard_subtitle,
			R.id.txt_feat1_desc, R.id.txt_feat2_desc, R.id.txt_feat3_desc,
			R.id.txt_perm_audio_desc, R.id.txt_perm_notif_desc,
			R.id.txt_onboard_privacy
		}) {
			android.widget.TextView tv = findViewById(id);
			if (tv != null) tv.setTextColor(textSecondaryColor);
		}
		
		if (textView8 != null) textView8.setTextColor(android.graphics.Color.parseColor("#2563EB"));
		if (txtBtnUpdate != null) txtBtnUpdate.setTextColor(onPrimaryColor);
		if (txtBtnOnboardPrimary != null) txtBtnOnboardPrimary.setTextColor(onPrimaryColor);
		if (txtUpdateBadge != null) txtUpdateBadge.setTextColor(primaryColor);
		
		// Unified segmented surfaces & pills (matching SettingHelper)
		if (maintIconWrapper != null) {
			maintIconWrapper.setBackground(ds.cornerBg(surfaceSegment, 99f, 99f, 99f, 99f, surfaceHairline, 0.9f));
		}
		if (txtUpdateBadge != null) {
			txtUpdateBadge.setBackground(ds.cornerBg(accentBadgeBg, 99f, 99f, 99f, 99f, 0, 0f));
		}
		if (txtMaintVersion != null) {
			txtMaintVersion.setBackground(ds.cornerBg(neutralBadgeBg, 99f, 99f, 99f, 99f, 0, 0f));
		}
		if (updateNotesCard != null) {
			updateNotesCard.setBackground(ds.cornerBg(surfaceSegment, OUTER_R, OUTER_R, OUTER_R, OUTER_R, 0, 0f));
		}
		if (vscroll2 != null) {
			vscroll2.setScrollbarFadingEnabled(false);
			vscroll2.setVerticalScrollBarEnabled(false);
			vscroll2.setVerticalFadingEdgeEnabled(false);
			if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.Q) {
				android.graphics.drawable.GradientDrawable thumb = new android.graphics.drawable.GradientDrawable();
				thumb.setShape(android.graphics.drawable.GradientDrawable.RECTANGLE);
				thumb.setCornerRadius(ds.dp(99f));
				thumb.setSize((int) Math.max(2f, ds.dp(3f)), (int) ds.dp(36f));
				thumb.setColor(androidx.core.graphics.ColorUtils.setAlphaComponent(textPrimaryColor, isLight ? 72 : 90));
				vscroll2.setVerticalScrollbarThumbDrawable(thumb);
			}
		}
		if (txtWhatsNewLabel != null) txtWhatsNewLabel.setAlpha(1f);
		if (txtMaintFooter != null) txtMaintFooter.setAlpha(1f);
		if (btnMaintUpdate != null) {
			btnMaintUpdate.setBackground(ds.segmentedRipple(primaryColor, OUTER_R, OUTER_R, OUTER_R, OUTER_R, 0, 0f));
			if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.LOLLIPOP) {
				btnMaintUpdate.setClipToOutline(true);
			}
		}
		if (btnMaintSkip != null) {
			btnMaintSkip.setPadding((int) ds.dp(16f), (int) ds.dp(8f), (int) ds.dp(16f), (int) ds.dp(8f));
			btnMaintSkip.setBackground(ds.segmentedRipple(surfaceSegment, 99f, 99f, 99f, 99f, surfaceHairline, 0.9f));
		}
		if (chkDontRemind != null) {
			int[][] chkStates = {
				{android.R.attr.state_checked},
				{}
			};
			int[] chkColors = {
				primaryColor,
				androidx.core.graphics.ColorUtils.setAlphaComponent(textPrimaryColor, isLight ? 96 : 112)
			};
			androidx.core.widget.CompoundButtonCompat.setButtonTintList(
			chkDontRemind, new android.content.res.ColorStateList(chkStates, chkColors));
		}
		
		if (btnOnboardBack != null) {
			btnOnboardBack.setBackground(ds.segmentedRipple(surfaceSegment, 99f, 99f, 99f, 99f, surfaceHairline, 0.9f));
		}
		if (imgOnboardBack != null) {
			androidx.core.widget.ImageViewCompat.setImageTintList(
			imgOnboardBack, android.content.res.ColorStateList.valueOf(textPrimaryColor));
		}
		if (txtOnboardStep != null) {
			txtOnboardStep.setPadding((int) ds.dp(10f), (int) ds.dp(4f), (int) ds.dp(10f), (int) ds.dp(4f));
			txtOnboardStep.setBackground(ds.cornerBg(neutralBadgeBg, 99f, 99f, 99f, 99f, 0, 0f));
		}
		if (cardFeat1 != null) {
			cardFeat1.setBackground(ds.cornerBg(surfaceSegment, OUTER_R, OUTER_R, INNER_R, INNER_R, 0, 0f));
			ds.setBottomMarginDp(cardFeat1, 3f);
		}
		if (cardFeat2 != null) {
			cardFeat2.setBackground(ds.cornerBg(surfaceSegment, INNER_R, INNER_R, INNER_R, INNER_R, 0, 0f));
			ds.setBottomMarginDp(cardFeat2, 3f);
		}
		if (cardFeat3 != null) {
			cardFeat3.setBackground(ds.cornerBg(surfaceSegment, INNER_R, INNER_R, OUTER_R, OUTER_R, 0, 0f));
		}
		if (cardPermAudio != null) {
			cardPermAudio.setBackground(ds.segmentedRipple(surfaceSegment, OUTER_R, OUTER_R, INNER_R, INNER_R, 0, 0f));
			ds.setBottomMarginDp(cardPermAudio, 3f);
		}
		if (cardPermNotif != null) {
			cardPermNotif.setBackground(ds.segmentedRipple(surfaceSegment, INNER_R, INNER_R, OUTER_R, OUTER_R, 0, 0f));
		}
		if (btnOnboardPrimary != null) {
			btnOnboardPrimary.setBackground(ds.segmentedRipple(primaryColor, OUTER_R, OUTER_R, OUTER_R, OUTER_R, 0, 0f));
			if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.LOLLIPOP) {
				btnOnboardPrimary.setClipToOutline(true);
			}
		}
		if (btnOnboardSkipPerms != null) {
			btnOnboardSkipPerms.setPadding((int) ds.dp(16f), (int) ds.dp(8f), (int) ds.dp(16f), (int) ds.dp(8f));
			btnOnboardSkipPerms.setBackground(ds.segmentedRipple(surfaceSegment, 99f, 99f, 99f, 99f, surfaceHairline, 0.9f));
		}
		
		final com.tencent.mmkv.MMKV appPrefs = NoxVault.prefs(getApplicationContext());
		if (!detectedUpdate && appPrefs != null) {
			String[] allKeys = appPrefs.allKeys();
			if (allKeys != null && allKeys.length > 0) {
				for (String k : allKeys) {
					if (k != null && !KEY_ONBOARDING_DONE.equals(k)) {
						detectedUpdate = true;
						break;
					}
				}
			}
		}
		final boolean isFromUpdate = detectedUpdate;
		
		if (txtVersion != null) {
			txtVersion.setText(!currentVersionName.isEmpty()
			? (currentVersionName.startsWith("v") || currentVersionName.startsWith("V") ? currentVersionName : "v" + currentVersionName)
			: "");
		}
		
		// State
		final java.util.List<android.animation.Animator> activeAnimators = new java.util.ArrayList<>();
		final java.util.concurrent.atomic.AtomicBoolean isProceeded = new java.util.concurrent.atomic.AtomicBoolean(false);
		final java.util.concurrent.atomic.AtomicBoolean isMaintenanceShown = new java.util.concurrent.atomic.AtomicBoolean(false);
		final java.util.concurrent.atomic.AtomicBoolean isOnboardingShown = new java.util.concurrent.atomic.AtomicBoolean(false);
		final java.util.concurrent.atomic.AtomicBoolean isLaunchingHome = new java.util.concurrent.atomic.AtomicBoolean(false);
		final java.util.concurrent.atomic.AtomicBoolean isScreenActive = new java.util.concurrent.atomic.AtomicBoolean(true);
		final int[] onboardStepHolder = new int[]{1};
		final boolean[] hasPromptedPermissions = new boolean[]{false};
		final int[] ambientMode = new int[]{0}; // 0=Splash, 1=Update, 2=Onboarding
		final float[] ambientPhase = new float[]{0f};
		final float[] ambientPulseBoost = new float[]{0f};
		final float[] loaderMorphT = new float[]{0f};
		final float[] orbitAngle = new float[]{0f};
		final float[] shimmerT = new float[]{0f};
		final float[] badgeAmp = new float[]{0.075f};
		final int[] badgeGlyphType = new int[]{0};
		final android.animation.ValueAnimator[] badgeMorphAnimHolder = new android.animation.ValueAnimator[1];
		final android.view.ViewTreeObserver.OnWindowFocusChangeListener[] focusListenerHolder = new android.view.ViewTreeObserver.OnWindowFocusChangeListener[1];
		final android.view.View.OnLayoutChangeListener[] maintLayoutListenerHolder = new android.view.View.OnLayoutChangeListener[1];
		final int[] lastMaintBounds = new int[]{-1, -1, -1, -1};
		
		// Responsive cap for update_notes_card: wraps short notes, caps long notes & enables internal scroll
		final Runnable applyNotesCardBounds = () -> {
			if (!isScreenActive.get() || maintenanceContainer == null || updateNotesCard == null
			|| vscroll2 == null || txtMaintMessage == null) return;
			if (!(maintenanceContainer instanceof android.view.ViewGroup)) return;
			if (!(updateNotesCard.getLayoutParams() instanceof android.view.ViewGroup.MarginLayoutParams)) return;
			
			android.view.ViewGroup maintGroup = (android.view.ViewGroup) maintenanceContainer;
			int totalW = maintenanceContainer.getWidth() > 0
			? maintenanceContainer.getWidth()
			: (rootSplashFrame != null && rootSplashFrame.getWidth() > 0
			? rootSplashFrame.getWidth()
			: getResources().getDisplayMetrics().widthPixels);
			int contentW = totalW - maintenanceContainer.getPaddingLeft() - maintenanceContainer.getPaddingRight();
			if (contentW <= 0) return;
			
			int usableH;
			if (maintenanceContainer.getHeight() > 0) {
				usableH = maintenanceContainer.getHeight()
				- maintenanceContainer.getPaddingTop()
				- maintenanceContainer.getPaddingBottom();
			} else {
				int baseH = rootSplashFrame != null && rootSplashFrame.getHeight() > 0
				? rootSplashFrame.getHeight()
				: getResources().getDisplayMetrics().heightPixels;
				int insetV = 0;
				androidx.core.view.WindowInsetsCompat rootInsets = rootSplashFrame != null
				? androidx.core.view.ViewCompat.getRootWindowInsets(rootSplashFrame) : null;
				if (rootInsets != null) {
					androidx.core.graphics.Insets sys = rootInsets.getInsets(
					androidx.core.view.WindowInsetsCompat.Type.systemBars()
					| androidx.core.view.WindowInsetsCompat.Type.displayCutout());
					insetV = sys.top + sys.bottom;
				}
				usableH = baseH - insetV - (int) ds.dp(28f + 24f);
			}
			if (usableH <= 0) return;
			
			// Gently shrink hero stage only on compact displays so notes card stays readable
			boolean isCompactScreen = usableH < (int) ds.dp(640f);
			if (updateHeroStage != null && updateHeroStage.getLayoutParams() instanceof android.view.ViewGroup.MarginLayoutParams) {
				android.view.ViewGroup.MarginLayoutParams hLp =
				(android.view.ViewGroup.MarginLayoutParams) updateHeroStage.getLayoutParams();
				int targetHero = (int) ds.dp(isCompactScreen ? 108f : 144f);
				int targetTop = (int) ds.dp(isCompactScreen ? 4f : 12f);
				int targetBot = (int) ds.dp(isCompactScreen ? 8f : 14f);
				if (hLp.width != targetHero || hLp.height != targetHero
				|| hLp.topMargin != targetTop || hLp.bottomMargin != targetBot) {
					hLp.width = targetHero;
					hLp.height = targetHero;
					hLp.topMargin = targetTop;
					hLp.bottomMargin = targetBot;
					updateHeroStage.setLayoutParams(hLp);
				}
			}
			if (maintIconWrapper != null && maintIconWrapper.getLayoutParams() != null) {
				android.view.ViewGroup.LayoutParams iLp = maintIconWrapper.getLayoutParams();
				int targetIcon = (int) ds.dp(isCompactScreen ? 62f : 80f);
				int targetPad = (int) ds.dp(isCompactScreen ? 10f : 13f);
				if (iLp.width != targetIcon || iLp.height != targetIcon) {
					iLp.width = targetIcon;
					iLp.height = targetIcon;
					maintIconWrapper.setLayoutParams(iLp);
					maintIconWrapper.setPadding(targetPad, targetPad, targetPad, targetPad);
				}
			}
			
			int siblingsTotalH = 0;
			for (int i = 0; i < maintGroup.getChildCount(); i++) {
				android.view.View child = maintGroup.getChildAt(i);
				if (child == null || child.getVisibility() == android.view.View.GONE
				|| child == updateNotesCard || child == maintSpacerTop || child == maintSpacerBottom) {
					continue;
				}
				if (!(child.getLayoutParams() instanceof android.view.ViewGroup.MarginLayoutParams)) continue;
				android.view.ViewGroup.MarginLayoutParams clp =
				(android.view.ViewGroup.MarginLayoutParams) child.getLayoutParams();
				int availChildW = Math.max(0, contentW - clp.leftMargin - clp.rightMargin);
				int wSpec;
				if (clp.width == android.view.ViewGroup.LayoutParams.MATCH_PARENT) {
					wSpec = android.view.View.MeasureSpec.makeMeasureSpec(availChildW, android.view.View.MeasureSpec.EXACTLY);
				} else if (clp.width >= 0) {
					wSpec = android.view.View.MeasureSpec.makeMeasureSpec(clp.width, android.view.View.MeasureSpec.EXACTLY);
				} else {
					wSpec = android.view.View.MeasureSpec.makeMeasureSpec(availChildW, android.view.View.MeasureSpec.AT_MOST);
				}
				int hSpec = clp.height >= 0
				? android.view.View.MeasureSpec.makeMeasureSpec(clp.height, android.view.View.MeasureSpec.EXACTLY)
				: android.view.View.MeasureSpec.makeMeasureSpec(0, android.view.View.MeasureSpec.UNSPECIFIED);
				child.measure(wSpec, hSpec);
				siblingsTotalH += child.getMeasuredHeight() + clp.topMargin + clp.bottomMargin;
			}
			
			android.view.ViewGroup.MarginLayoutParams cardLp =
			(android.view.ViewGroup.MarginLayoutParams) updateNotesCard.getLayoutParams();
			int cardW = contentW - cardLp.leftMargin - cardLp.rightMargin;
			int cardInnerW = cardW - updateNotesCard.getPaddingLeft() - updateNotesCard.getPaddingRight();
			int scrollInnerW = cardInnerW - vscroll2.getPaddingLeft() - vscroll2.getPaddingRight();
			if (scrollInnerW <= 0) return;
			
			int cardChromeH = updateNotesCard.getPaddingTop() + updateNotesCard.getPaddingBottom();
			if (txtWhatsNewLabel != null && txtWhatsNewLabel.getVisibility() != android.view.View.GONE) {
				int lblTop = 0, lblBot = 0, lblHMar = 0;
				if (txtWhatsNewLabel.getLayoutParams() instanceof android.view.ViewGroup.MarginLayoutParams) {
					android.view.ViewGroup.MarginLayoutParams lblLp =
					(android.view.ViewGroup.MarginLayoutParams) txtWhatsNewLabel.getLayoutParams();
					lblTop = lblLp.topMargin;
					lblBot = lblLp.bottomMargin;
					lblHMar = lblLp.leftMargin + lblLp.rightMargin;
				}
				txtWhatsNewLabel.measure(
				android.view.View.MeasureSpec.makeMeasureSpec(
				Math.max(0, cardInnerW - lblHMar), android.view.View.MeasureSpec.AT_MOST),
				android.view.View.MeasureSpec.makeMeasureSpec(0, android.view.View.MeasureSpec.UNSPECIFIED));
				cardChromeH += txtWhatsNewLabel.getMeasuredHeight() + lblTop + lblBot;
			}
			
			int msgTopM = 0, msgBotM = 0, msgHMar = 0;
			if (txtMaintMessage.getLayoutParams() instanceof android.view.ViewGroup.MarginLayoutParams) {
				android.view.ViewGroup.MarginLayoutParams msgLp =
				(android.view.ViewGroup.MarginLayoutParams) txtMaintMessage.getLayoutParams();
				msgTopM = msgLp.topMargin;
				msgBotM = msgLp.bottomMargin;
				msgHMar = msgLp.leftMargin + msgLp.rightMargin;
			}
			txtMaintMessage.measure(
			android.view.View.MeasureSpec.makeMeasureSpec(
			Math.max(0, scrollInnerW - msgHMar), android.view.View.MeasureSpec.EXACTLY),
			android.view.View.MeasureSpec.makeMeasureSpec(0, android.view.View.MeasureSpec.UNSPECIFIED));
			int desiredScrollH = txtMaintMessage.getMeasuredHeight() + msgTopM + msgBotM
			+ vscroll2.getPaddingTop() + vscroll2.getPaddingBottom();
			
			int freeForCard = usableH - siblingsTotalH - cardLp.topMargin - cardLp.bottomMargin;
			int proportionCap = Math.round(usableH * 0.36f);
			int hardCap = (int) ds.dp(280f);
			int maxCardH = Math.min(freeForCard, Math.min(proportionCap, hardCap));
			int maxScrollH = Math.max((int) ds.dp(48f), maxCardH - cardChromeH);
			
			boolean needsScroll = desiredScrollH > maxScrollH;
			int targetLpH = needsScroll
			? Math.max(1, maxScrollH)
			: android.view.ViewGroup.LayoutParams.WRAP_CONTENT;
			
			android.view.ViewGroup.LayoutParams vLp = vscroll2.getLayoutParams();
			if (vLp != null && vLp.height != targetLpH) {
				vLp.height = targetLpH;
				vscroll2.setLayoutParams(vLp);
			}
			vscroll2.setVerticalScrollBarEnabled(needsScroll);
			vscroll2.setVerticalFadingEdgeEnabled(needsScroll);
			vscroll2.setOverScrollMode(needsScroll
			? android.view.View.OVER_SCROLL_IF_CONTENT_SCROLLS
			: android.view.View.OVER_SCROLL_NEVER);
		};
		
		// Reusable spring press feedback
		final java.util.function.Consumer<android.view.View> attachPressSpring = view -> {
			if (view == null) return;
			view.setOnTouchListener((v, event) -> {
				int a = event.getActionMasked();
				if (a == android.view.MotionEvent.ACTION_DOWN) {
					v.animate().scaleX(0.965f).scaleY(0.965f).setDuration(95L)
					.setInterpolator(new android.view.animation.DecelerateInterpolator()).start();
				} else if (a == android.view.MotionEvent.ACTION_UP || a == android.view.MotionEvent.ACTION_CANCEL) {
					v.animate().scaleX(1f).scaleY(1f).setDuration(210L)
					.setInterpolator(new android.view.animation.OvershootInterpolator(1.65f)).start();
				}
				return false;
			});
		};
		
		// Pure-Canvas organic morphing polygon helper (zero allocations, no graphics-shapes needed)
		final class CanvasGeom {
			void buildMorphPolygon(android.graphics.Path path, float cx, float cy, float baseR,
			int lobes, float amp, float rotRad, int steps) {
				path.reset();
				double stepAngle = (Math.PI * 2.0) / steps;
				for (int i = 0; i <= steps; i++) {
					double theta = i * stepAngle;
					float r = baseR * (1f + amp * (float) Math.cos(lobes * theta));
					double a = theta + rotRad;
					float x = cx + r * (float) Math.cos(a);
					float y = cy + r * (float) Math.sin(a);
					if (i == 0) path.moveTo(x, y);
					else path.lineTo(x, y);
				}
				path.close();
			}
		}
		final CanvasGeom geom = new CanvasGeom();
		
		// 1) Unified Canvas Ambient Backdrop (glow + soundwave pulse rings)
		if (canvasAmbientBg != null) {
			final android.graphics.drawable.Drawable ambientDrawable = new android.graphics.drawable.Drawable() {
				private final android.graphics.Paint glowPaint = new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG);
				private final android.graphics.Paint ringPaint = new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG);
				private android.graphics.RadialGradient grad;
				private float gradCx = -1f, gradCy = -1f, gradR = 0f;
				private int lastMode = -1;
				
				{
					ringPaint.setStyle(android.graphics.Paint.Style.STROKE);
					ringPaint.setStrokeWidth(1.5f * density);
				}
				
				private void ensureGradient(float cx, float cy, float r, int mode) {
					if (grad != null && lastMode == mode && Math.abs(cx - gradCx) < 1f && Math.abs(cy - gradCy) < 1f && Math.abs(r - gradR) < 1f) {
						return;
					}
					gradCx = cx; gradCy = cy; gradR = r; lastMode = mode;
					int centerAlpha = mode == 0 ? 44 : (mode == 1 ? 38 : 30);
					grad = new android.graphics.RadialGradient(
					cx, cy, Math.max(1f, r),
					new int[]{
						androidx.core.graphics.ColorUtils.setAlphaComponent(primaryColor, centerAlpha),
						androidx.core.graphics.ColorUtils.setAlphaComponent(primaryColor, centerAlpha / 3),
						android.graphics.Color.TRANSPARENT
					},
					new float[]{0f, 0.45f, 1f},
					android.graphics.Shader.TileMode.CLAMP
					);
					glowPaint.setShader(grad);
				}
				
				@Override
				public void draw(@androidx.annotation.NonNull android.graphics.Canvas canvas) {
					if (!isScreenActive.get()) return;
					android.graphics.Rect b = getBounds();
					int w = b.width(), h = b.height();
					if (w <= 0 || h <= 0) return;
					
					int mode = ambientMode[0];
					float minDim = Math.min(w, h);
					float t = ambientPhase[0];
					float breath = 0.94f + 0.08f * (float) Math.sin(t * Math.PI * 2.0) + ambientPulseBoost[0] * 0.14f;
					
					float cx = mode == 2 ? w * 0.20f : w * 0.5f;
					float cy = mode == 0 ? h * 0.46f : (mode == 1 ? h * 0.21f : h * 0.16f);
					float r = (mode == 0 ? minDim * 0.58f : minDim * 0.52f) * breath;
					
					ensureGradient(cx, cy, r, mode);
					canvas.save();
					canvas.translate(cx - gradCx, cy - gradCy);
					canvas.drawCircle(gradCx, gradCy, r, glowPaint);
					canvas.restore();
					
					if (mode == 0) {
						for (int i = 0; i < 2; i++) {
							float p = (t + i * 0.5f) % 1f;
							float ringR = minDim * (0.14f + p * 0.40f);
							int alpha = Math.round((1f - p) * (1f - p) * (34f + ambientPulseBoost[0] * 45f));
							if (alpha > 1) {
								ringPaint.setColor(androidx.core.graphics.ColorUtils.setAlphaComponent(primaryColor, alpha));
								canvas.drawCircle(cx, cy, ringR, ringPaint);
							}
						}
					}
				}
				
				@Override public void setAlpha(int a) {}
				@Override public void setColorFilter(@androidx.annotation.Nullable android.graphics.ColorFilter cf) {}
				@Override public int getOpacity() { return android.graphics.PixelFormat.TRANSLUCENT; }
			};
			canvasAmbientBg.setBackground(ambientDrawable);
			
			android.animation.ValueAnimator ambientLoop = android.animation.ValueAnimator.ofFloat(0f, 1f);
			ambientLoop.setDuration(4200L);
			ambientLoop.setRepeatCount(android.animation.ValueAnimator.INFINITE);
			ambientLoop.setInterpolator(new android.view.animation.LinearInterpolator());
			ambientLoop.addUpdateListener(anim -> {
				if (!isScreenActive.get()) return;
				ambientPhase[0] = (float) anim.getAnimatedValue();
				if (ambientPulseBoost[0] > 0.002f) ambientPulseBoost[0] *= 0.90f;
				else ambientPulseBoost[0] = 0f;
				canvasAmbientBg.invalidate();
			});
			ambientLoop.start();
			activeAnimators.add(ambientLoop);
		}
		
		// Open update website externally
		final java.util.function.Consumer<String> openUpdateSite = siteUrl -> {
			if (siteUrl == null || siteUrl.trim().isEmpty()) {
				android.widget.Toast.makeText(this, "Update link unavailable", android.widget.Toast.LENGTH_SHORT).show();
				return;
			}
			try {
				startActivity(new android.content.Intent(android.content.Intent.ACTION_VIEW, android.net.Uri.parse(siteUrl.trim())));
			} catch (Exception e) {
				android.widget.Toast.makeText(this, "Unable to open update page", android.widget.Toast.LENGTH_SHORT).show();
			}
		};
		
		// Cleanup
		final Runnable cleanupSplashVisuals = () -> {
			isScreenActive.set(false);
			if (badgeMorphAnimHolder[0] != null) {
				try { badgeMorphAnimHolder[0].cancel(); } catch (Throwable ignored) {}
				badgeMorphAnimHolder[0] = null;
			}
			mainHandler.removeCallbacksAndMessages(null);
			for (android.animation.Animator anim : activeAnimators) {
				try { if (anim != null && anim.isRunning()) anim.cancel(); } catch (Throwable ignored) {}
			}
			activeAnimators.clear();
			if (focusListenerHolder[0] != null) {
				try { getWindow().getDecorView().getViewTreeObserver().removeOnWindowFocusChangeListener(focusListenerHolder[0]); } catch (Throwable ignored) {}
				focusListenerHolder[0] = null;
			}
			if (maintenanceContainer != null && maintLayoutListenerHolder[0] != null) {
				try { maintenanceContainer.removeOnLayoutChangeListener(maintLayoutListenerHolder[0]); } catch (Throwable ignored) {}
				maintLayoutListenerHolder[0] = null;
			}
			for (android.view.View v : new android.view.View[]{
				canvasAmbientBg, lottieLoading, updateHeroStage,
				onboardWavyProgress, onboardHeroBadge
			}) {
				if (v != null) {
					v.animate().cancel();
					v.setBackground(null);
				}
			}
			if (btnMaintUpdate != null) {
				btnMaintUpdate.animate().cancel();
				btnMaintUpdate.setForeground(null);
			}
			for (android.view.View v : new android.view.View[]{
				txtM, fullNameContainer, textView8, txtFlow, bottomContainer,
				maintIconWrapper, splashContainer, maintenanceContainer, onboardingContainer,
				txtOnboardTitle, txtOnboardSubtitle
			}) {
				if (v != null) v.animate().cancel();
			}
		};
		
		final Runnable goDirectlyToHome = () -> {
			if (isFinishing() || (android.os.Build.VERSION.SDK_INT >= 17 && isDestroyed())) return;
			if (!isLaunchingHome.compareAndSet(false, true)) return;
			cleanupSplashVisuals.run();
			android.content.Intent intent = new android.content.Intent(getApplicationContext(), HomeworkActivity.class);
			intent.setFlags(android.content.Intent.FLAG_ACTIVITY_CLEAR_TOP | android.content.Intent.FLAG_ACTIVITY_NEW_TASK);
			startActivity(intent);
			finish();
		};
		
		// Vector Canvas Glyph Helper (iconType 4 = Dual Player / Background Play!)
		final java.util.function.BiConsumer<android.graphics.Canvas, float[]> drawGlyph = (canvas, args) -> {
			float cx = args[0], cy = args[1], baseR = args[2];
			int iconType = (int) args[3];
			int color = (int) args[4];
			
			android.graphics.Paint p = new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG);
			p.setColor(color);
			p.setStrokeWidth(Math.max(2f, baseR * 0.125f));
			p.setStrokeCap(android.graphics.Paint.Cap.ROUND);
			p.setStrokeJoin(android.graphics.Paint.Join.ROUND);
			p.setStyle(android.graphics.Paint.Style.STROKE);
			
			android.graphics.Path gp = new android.graphics.Path();
			android.graphics.RectF r = new android.graphics.RectF();
			
			if (iconType == 0) {
				// Equalizer bars
				float[] heights = new float[]{0.34f, 0.72f, 0.48f, 0.84f, 0.38f};
				float spacing = baseR * 0.21f;
				float startX = cx - spacing * 2f;
				for (int i = 0; i < heights.length; i++) {
					float x = startX + i * spacing;
					float hh = baseR * 0.42f * heights[i];
					canvas.drawLine(x, cy - hh, x, cy + hh, p);
				}
			} else if (iconType == 1) {
				// Shield + check
				gp.moveTo(cx, cy - baseR * 0.42f);
				gp.lineTo(cx + baseR * 0.34f, cy - baseR * 0.25f);
				gp.lineTo(cx + baseR * 0.30f, cy + baseR * 0.11f);
				gp.quadTo(cx + baseR * 0.21f, cy + baseR * 0.35f, cx, cy + baseR * 0.46f);
				gp.quadTo(cx - baseR * 0.21f, cy + baseR * 0.35f, cx - baseR * 0.30f, cy + baseR * 0.11f);
				gp.lineTo(cx - baseR * 0.34f, cy - baseR * 0.25f);
				gp.close();
				canvas.drawPath(gp, p);
				
				gp.reset();
				gp.moveTo(cx - baseR * 0.15f, cy + baseR * 0.02f);
				gp.lineTo(cx - baseR * 0.03f, cy + baseR * 0.14f);
				gp.lineTo(cx + baseR * 0.18f, cy - baseR * 0.11f);
				canvas.drawPath(gp, p);
			} else if (iconType == 2) {
				// Music note
				float stemX = cx + baseR * 0.13f;
				canvas.drawLine(stemX, cy + baseR * 0.22f, stemX, cy - baseR * 0.31f, p);
				canvas.drawLine(stemX, cy - baseR * 0.31f, stemX + baseR * 0.22f, cy - baseR * 0.20f, p);
				p.setStyle(android.graphics.Paint.Style.FILL);
				canvas.drawCircle(cx - baseR * 0.04f, cy + baseR * 0.24f, baseR * 0.17f, p);
			} else if (iconType == 3) {
				// Download
				canvas.drawLine(cx, cy - baseR * 0.31f, cx, cy + baseR * 0.15f, p);
				gp.moveTo(cx - baseR * 0.20f, cy - baseR * 0.04f);
				gp.lineTo(cx, cy + baseR * 0.17f);
				gp.lineTo(cx + baseR * 0.20f, cy - baseR * 0.04f);
				canvas.drawPath(gp, p);
				canvas.drawLine(cx - baseR * 0.24f, cy + baseR * 0.31f, cx + baseR * 0.24f, cy + baseR * 0.31f, p);
			} else if (iconType == 4) {
				// Dual Player Cards + Play Triangle
				int origAlpha = p.getAlpha();
				p.setAlpha(Math.round(origAlpha * 0.48f));
				gp.moveTo(cx - baseR * 0.14f, cy - baseR * 0.26f);
				gp.lineTo(cx + baseR * 0.20f, cy - baseR * 0.26f);
				gp.quadTo(cx + baseR * 0.30f, cy - baseR * 0.26f, cx + baseR * 0.30f, cy - baseR * 0.16f);
				gp.lineTo(cx + baseR * 0.30f, cy + baseR * 0.12f);
				canvas.drawPath(gp, p);
				
				p.setAlpha(origAlpha);
				float fCx = cx - baseR * 0.06f, fCy = cy + baseR * 0.07f;
				r.set(fCx - baseR * 0.24f, fCy - baseR * 0.21f, fCx + baseR * 0.24f, fCy + baseR * 0.21f);
				canvas.drawRoundRect(r, baseR * 0.08f, baseR * 0.08f, p);
				
				p.setStyle(android.graphics.Paint.Style.FILL);
				gp.reset();
				gp.moveTo(fCx - baseR * 0.06f, fCy - baseR * 0.095f);
				gp.lineTo(fCx + baseR * 0.10f, fCy);
				gp.lineTo(fCx - baseR * 0.06f, fCy + baseR * 0.095f);
				gp.close();
				canvas.drawPath(gp, p);
			} else {
				// Notification bell
				r.set(cx - baseR * 0.25f, cy - baseR * 0.29f, cx + baseR * 0.25f, cy + baseR * 0.22f);
				canvas.drawArc(r, 180f, 180f, false, p);
				canvas.drawLine(cx - baseR * 0.25f, cy - baseR * 0.04f, cx - baseR * 0.31f, cy + baseR * 0.18f, p);
				canvas.drawLine(cx + baseR * 0.25f, cy - baseR * 0.04f, cx + baseR * 0.31f, cy + baseR * 0.18f, p);
				canvas.drawLine(cx - baseR * 0.34f, cy + baseR * 0.18f, cx + baseR * 0.34f, cy + baseR * 0.18f, p);
				canvas.drawLine(cx - baseR * 0.09f, cy + baseR * 0.31f, cx + baseR * 0.09f, cy + baseR * 0.31f, p);
			}
		};
		
		// Circular badge icon matching SettingHelper row badges
		final class BadgeIconFactory {
			android.graphics.drawable.Drawable create(int iconType, int bgColor, int glyphColor) {
				return new android.graphics.drawable.Drawable() {
					private final android.graphics.Paint fillPaint = new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG);
					private final float[] glyphArgs = new float[5];
					
					{
						fillPaint.setStyle(android.graphics.Paint.Style.FILL);
						fillPaint.setColor(bgColor);
						glyphArgs[3] = iconType;
						glyphArgs[4] = glyphColor;
					}
					
					@Override
					public void draw(@androidx.annotation.NonNull android.graphics.Canvas canvas) {
						android.graphics.Rect b = getBounds();
						if (b.width() <= 0 || b.height() <= 0) return;
						float cx = b.exactCenterX(), cy = b.exactCenterY();
						float radius = Math.min(b.width(), b.height()) * 0.5f;
						canvas.drawCircle(cx, cy, radius, fillPaint);
						
						glyphArgs[0] = cx;
						glyphArgs[1] = cy;
						glyphArgs[2] = radius * 0.84f;
						drawGlyph.accept(canvas, glyphArgs);
					}
					
					@Override public void setAlpha(int a) {}
					@Override public void setColorFilter(@androidx.annotation.Nullable android.graphics.ColorFilter cf) {}
					@Override public int getOpacity() { return android.graphics.PixelFormat.TRANSLUCENT; }
				};
			}
		}
		final BadgeIconFactory badgeIcons = new BadgeIconFactory();
		
		// Permissions card state (matching SettingHelper pills & icon badges)
		final Runnable refreshPermissionCardsState = () -> {
			boolean audioGranted = android.os.Build.VERSION.SDK_INT >= 33
			? androidx.core.content.ContextCompat.checkSelfPermission(this, android.Manifest.permission.READ_MEDIA_AUDIO) == android.content.pm.PackageManager.PERMISSION_GRANTED
			: androidx.core.content.ContextCompat.checkSelfPermission(this, android.Manifest.permission.READ_EXTERNAL_STORAGE) == android.content.pm.PackageManager.PERMISSION_GRANTED;
			
			boolean notifGranted = android.os.Build.VERSION.SDK_INT < 33
			|| androidx.core.content.ContextCompat.checkSelfPermission(this, android.Manifest.permission.POST_NOTIFICATIONS) == android.content.pm.PackageManager.PERMISSION_GRANTED;
			
			if (iconPermAudio != null) {
				iconPermAudio.setBackground(badgeIcons.create(
				2, audioGranted ? accentBadgeBg : neutralBadgeBg,
				audioGranted ? primaryColor : textPrimaryColor));
			}
			if (iconPermNotif != null) {
				iconPermNotif.setBackground(badgeIcons.create(
				5, notifGranted ? accentBadgeBg : neutralBadgeBg,
				notifGranted ? primaryColor : textPrimaryColor));
			}
			
			if (badgePermAudio != null) {
				badgePermAudio.setText(audioGranted ? "Allowed ✓" : "Required");
				badgePermAudio.setTextColor(audioGranted ? primaryColor : textSecondaryColor);
				badgePermAudio.setBackground(ds.cornerBg(
				audioGranted ? accentBadgeBg : neutralBadgeBg, 99f, 99f, 99f, 99f, 0, 0f));
			}
			
			if (badgePermNotif != null) {
				badgePermNotif.setText(notifGranted ? "Allowed ✓" : "Recommended");
				badgePermNotif.setTextColor(notifGranted ? primaryColor : textSecondaryColor);
				badgePermNotif.setBackground(ds.cornerBg(
				notifGranted ? accentBadgeBg : neutralBadgeBg, 99f, 99f, 99f, 99f, 0, 0f));
			}
			
			if (onboardStepHolder[0] == 2 && txtBtnOnboardPrimary != null) {
				if (audioGranted && notifGranted) {
					txtBtnOnboardPrimary.setText("Start Listening");
					if (btnOnboardSkipPerms != null) btnOnboardSkipPerms.setVisibility(android.view.View.GONE);
				} else if (hasPromptedPermissions[0]) {
					txtBtnOnboardPrimary.setText("Continue to NOX");
					if (btnOnboardSkipPerms != null) btnOnboardSkipPerms.setVisibility(android.view.View.GONE);
				} else {
					txtBtnOnboardPrimary.setText("Allow Permissions");
					if (btnOnboardSkipPerms != null) btnOnboardSkipPerms.setVisibility(android.view.View.VISIBLE);
				}
			}
		};
		
		// Single unified window focus listener
		focusListenerHolder[0] = hasFocus -> {
			if (!hasFocus) return;
			if (isOnboardingShown.get() && onboardStepHolder[0] == 2) {
				refreshPermissionCardsState.run();
			}
		};
		getWindow().getDecorView().getViewTreeObserver().addOnWindowFocusChangeListener(focusListenerHolder[0]);
		
		final Runnable completeOnboardingAndProceed = () -> {
			if (appPrefs != null) appPrefs.edit().putBoolean(KEY_ONBOARDING_DONE, true).apply();
			isOnboardingShown.set(false);
			goDirectlyToHome.run();
		};
		
		// ONBOARDING 2.0
		final Runnable showOnboardingScreen = () -> {
			if (!isScreenActive.get() || isFinishing() || (android.os.Build.VERSION.SDK_INT >= 17 && isDestroyed())) return;
			if (!isOnboardingShown.compareAndSet(false, true)) return;
			
			mainHandler.removeCallbacksAndMessages(null);
			ambientMode[0] = 2;
			ambientPulseBoost[0] = 0.7f;
			
			if (splashContainer != null && splashContainer.getVisibility() == android.view.View.VISIBLE) {
				splashContainer.animate().alpha(0f).scaleX(0.95f).scaleY(0.95f).setDuration(240L)
				.withEndAction(() -> splashContainer.setVisibility(android.view.View.GONE)).start();
			}
			if (onboardingContainer == null) {
				completeOnboardingAndProceed.run();
				return;
			}
			
			// Tapered Wavy Progress Bar
			final float[] waveProgress = new float[]{0.5f};
			final float[] wavePhase = new float[]{0f};
			if (onboardWavyProgress != null) {
				onboardWavyProgress.setBackground(new android.graphics.drawable.Drawable() {
					private final android.graphics.Paint trackPaint = new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG);
					private final android.graphics.Paint wavePaint = new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG);
					private final android.graphics.Path path = new android.graphics.Path();
					
					{
						trackPaint.setColor(androidx.core.graphics.ColorUtils.setAlphaComponent(
						textPrimaryColor, isLight ? 28 : 38));
						trackPaint.setStyle(android.graphics.Paint.Style.STROKE);
						trackPaint.setStrokeWidth(3.2f * density);
						trackPaint.setStrokeCap(android.graphics.Paint.Cap.ROUND);
						
						wavePaint.setColor(primaryColor);
						wavePaint.setStyle(android.graphics.Paint.Style.STROKE);
						wavePaint.setStrokeWidth(3.6f * density);
						wavePaint.setStrokeCap(android.graphics.Paint.Cap.ROUND);
						wavePaint.setStrokeJoin(android.graphics.Paint.Join.ROUND);
					}
					
					@Override
					public void draw(@androidx.annotation.NonNull android.graphics.Canvas canvas) {
						if (!isScreenActive.get()) return;
						android.graphics.Rect b = getBounds();
						if (b.width() <= 0 || b.height() <= 0) return;
						
						float pad = 4f * density;
						float cy = b.exactCenterY();
						float startX = pad, endX = b.width() - pad;
						float activeEnd = startX + (endX - startX) * waveProgress[0];
						if (activeEnd < endX - 6f * density) canvas.drawLine(activeEnd + 6f * density, cy, endX, cy, trackPaint);
						
						path.reset();
						float amp = 3.1f * density;
						float freq = (float) (2.0 * Math.PI / (24f * density));
						float taperSpan = 10f * density;
						boolean first = true;
						for (float x = startX; x < activeEnd; x += 2f) {
							float taper = Math.min(1f, Math.min(x - startX, activeEnd - x) / taperSpan);
							float y = cy + (float) Math.sin((x - startX) * freq + wavePhase[0]) * amp * taper;
							if (first) { path.moveTo(x, y); first = false; }
							else path.lineTo(x, y);
						}
						path.lineTo(activeEnd, cy);
						canvas.drawPath(path, wavePaint);
					}
					
					@Override public void setAlpha(int a) {}
					@Override public void setColorFilter(@androidx.annotation.Nullable android.graphics.ColorFilter cf) {}
					@Override public int getOpacity() { return android.graphics.PixelFormat.TRANSLUCENT; }
				});
				
				android.animation.ValueAnimator waveLoop = android.animation.ValueAnimator.ofFloat(0f, (float) (Math.PI * 2.0));
				waveLoop.setDuration(2300L);
				waveLoop.setRepeatCount(android.animation.ValueAnimator.INFINITE);
				waveLoop.setInterpolator(new android.view.animation.LinearInterpolator());
				waveLoop.addUpdateListener(anim -> {
					if (!isScreenActive.get()) return;
					wavePhase[0] = (float) anim.getAnimatedValue();
					onboardWavyProgress.invalidate();
				});
				waveLoop.start();
				activeAnimators.add(waveLoop);
			}
			
			// Morphing Canvas Hero Badge
			if (onboardHeroBadge != null) {
				badgeGlyphType[0] = 0;
				badgeAmp[0] = 0.075f;
				onboardHeroBadge.setBackground(new android.graphics.drawable.Drawable() {
					private final android.graphics.Paint fillPaint = new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG);
					private final android.graphics.Path hexPath = new android.graphics.Path();
					private final float[] glyphArgs = new float[5];
					{
						fillPaint.setStyle(android.graphics.Paint.Style.FILL);
						fillPaint.setColor(primaryColor);
						glyphArgs[4] = onPrimaryColor;
					}
					@Override
					public void draw(@androidx.annotation.NonNull android.graphics.Canvas canvas) {
						android.graphics.Rect b = getBounds();
						if (b.width() <= 0 || b.height() <= 0) return;
						float cx = b.exactCenterX(), cy = b.exactCenterY();
						float baseR = Math.min(b.width(), b.height()) * 0.42f;
						geom.buildMorphPolygon(hexPath, cx, cy, baseR, 6, badgeAmp[0], (float) (-Math.PI / 2.0), 64);
						canvas.drawPath(hexPath, fillPaint);
						glyphArgs[0] = cx; glyphArgs[1] = cy; glyphArgs[2] = baseR; glyphArgs[3] = badgeGlyphType[0];
						drawGlyph.accept(canvas, glyphArgs);
					}
					@Override public void setAlpha(int a) {}
					@Override public void setColorFilter(@androidx.annotation.Nullable android.graphics.ColorFilter cf) {}
					@Override public int getOpacity() { return android.graphics.PixelFormat.TRANSLUCENT; }
				});
			}
			
			if (iconFeat1 != null) iconFeat1.setBackground(badgeIcons.create(2, neutralBadgeBg, textPrimaryColor));
			if (iconFeat2 != null) iconFeat2.setBackground(badgeIcons.create(3, neutralBadgeBg, textPrimaryColor));
			if (iconFeat3 != null) iconFeat3.setBackground(badgeIcons.create(4, neutralBadgeBg, textPrimaryColor));
			if (iconPermAudio != null) iconPermAudio.setBackground(badgeIcons.create(2, neutralBadgeBg, textPrimaryColor));
			if (iconPermNotif != null) iconPermNotif.setBackground(badgeIcons.create(5, neutralBadgeBg, textPrimaryColor));
			
			final java.util.function.Consumer<android.view.View[]> cascadeCards = cards -> {
				for (int i = 0; i < cards.length; i++) {
					android.view.View c = cards[i];
					if (c == null) continue;
					c.animate().cancel();
					c.setAlpha(0f);
					c.setTranslationY(18f * density);
					c.animate().alpha(1f).translationY(0f)
					.setStartDelay(i * 65L)
					.setDuration(360L)
					.setInterpolator(new androidx.interpolator.view.animation.FastOutSlowInInterpolator())
					.start();
				}
			};
			
			final java.util.function.BiConsumer<android.widget.TextView, String> animateTextSwap = (tv, newText) -> {
				if (tv == null) return;
				tv.animate().cancel();
				tv.animate().alpha(0f).translationY(-6f * density).setDuration(130L)
				.withEndAction(() -> {
					tv.setText(newText);
					tv.setTranslationY(8f * density);
					tv.animate().alpha(1f).translationY(0f).setDuration(240L)
					.setInterpolator(new android.view.animation.DecelerateInterpolator(2.0f)).start();
				}).start();
			};
			
			final java.util.function.Consumer<Integer> switchOnboardStep = targetStep -> {
				onboardStepHolder[0] = targetStep;
				boolean isStep2 = (targetStep == 2);
				ambientPulseBoost[0] = 0.6f;
				
				if (txtOnboardStep != null) txtOnboardStep.setText(isStep2 ? "2 / 2" : "1 / 2");
				if (btnOnboardBack != null) btnOnboardBack.setVisibility(isStep2 ? android.view.View.VISIBLE : android.view.View.GONE);
				if (txtOnboardPrivacy != null) txtOnboardPrivacy.setVisibility(isStep2 ? android.view.View.GONE : android.view.View.VISIBLE);
				
				android.animation.ValueAnimator pAnim = android.animation.ValueAnimator.ofFloat(waveProgress[0], isStep2 ? 1.0f : 0.5f);
				pAnim.setDuration(340L);
				pAnim.setInterpolator(new androidx.interpolator.view.animation.FastOutSlowInInterpolator());
				pAnim.addUpdateListener(a -> {
					waveProgress[0] = (float) a.getAnimatedValue();
					if (onboardWavyProgress != null) onboardWavyProgress.invalidate();
				});
				pAnim.start();
				activeAnimators.add(pAnim);
				
				if (onboardHeroBadge != null) {
					if (badgeMorphAnimHolder[0] != null) badgeMorphAnimHolder[0].cancel();
					badgeGlyphType[0] = isStep2 ? 1 : 0;
					android.animation.ValueAnimator mAnim = android.animation.ValueAnimator.ofFloat(0.075f, 0.145f, 0.075f);
					mAnim.setDuration(420L);
					mAnim.setInterpolator(new androidx.interpolator.view.animation.FastOutSlowInInterpolator());
					mAnim.addUpdateListener(a -> {
						badgeAmp[0] = (float) a.getAnimatedValue();
						onboardHeroBadge.invalidate();
					});
					mAnim.start();
					badgeMorphAnimHolder[0] = mAnim;
					
					onboardHeroBadge.animate().cancel();
					onboardHeroBadge.animate().scaleX(1.08f).scaleY(1.08f).rotationBy(isStep2 ? 12f : -12f).setDuration(190L)
					.withEndAction(() -> onboardHeroBadge.animate().scaleX(1f).scaleY(1f).rotation(0f).setDuration(220L)
					.setInterpolator(new android.view.animation.OvershootInterpolator(1.4f)).start())
					.start();
				}
				
				animateTextSwap.accept(txtOnboardTitle, isStep2 ? "Quick Permissions" : "Welcome to NOX");
				animateTextSwap.accept(txtOnboardSubtitle, isStep2
				? "Enable audio and notification access for seamless local playback and lock-screen controls."
				: "Your sleek, high-clarity music player — stream, sync, and listen offline effortlessly.");
				
				android.view.View showLayout = isStep2 ? layoutOnboardStep2 : layoutOnboardStep1;
				android.view.View hideLayout = isStep2 ? layoutOnboardStep1 : layoutOnboardStep2;
				if (hideLayout != null) {
					hideLayout.animate().cancel();
					hideLayout.animate().alpha(0f).translationX(isStep2 ? -22f * density : 22f * density).setDuration(160L)
					.withEndAction(() -> {
						hideLayout.setVisibility(android.view.View.GONE);
						if (showLayout != null) {
							showLayout.setAlpha(1f);
							showLayout.setTranslationX(0f);
							showLayout.setVisibility(android.view.View.VISIBLE);
							if (isStep2) cascadeCards.accept(new android.view.View[]{cardPermAudio, cardPermNotif});
							else cascadeCards.accept(new android.view.View[]{cardFeat1, cardFeat2, cardFeat3});
						}
					}).start();
				}
				
				if (isStep2) {
					refreshPermissionCardsState.run();
				} else {
					if (txtBtnOnboardPrimary != null) txtBtnOnboardPrimary.setText("Agree & Continue");
					if (btnOnboardSkipPerms != null) btnOnboardSkipPerms.setVisibility(android.view.View.GONE);
				}
			};
			
			attachPressSpring.accept(btnOnboardBack);
			attachPressSpring.accept(btnOnboardPrimary);
			attachPressSpring.accept(cardPermAudio);
			attachPressSpring.accept(cardPermNotif);
			
			if (btnOnboardBack != null) {
				btnOnboardBack.setOnClickListener(v -> {
					if (onboardStepHolder[0] == 2) {
						v.performHapticFeedback(android.view.HapticFeedbackConstants.KEYBOARD_TAP);
						switchOnboardStep.accept(1);
					}
				});
			}
			
			android.view.View.OnClickListener triggerPermissionsAction = v -> {
				v.performHapticFeedback(android.view.HapticFeedbackConstants.KEYBOARD_TAP);
				hasPromptedPermissions[0] = true;
				CustomPermissionHandler.requestFromButton(this);
				refreshPermissionCardsState.run();
			};
			if (cardPermAudio != null) cardPermAudio.setOnClickListener(triggerPermissionsAction);
			if (cardPermNotif != null) cardPermNotif.setOnClickListener(triggerPermissionsAction);
			
			if (btnOnboardPrimary != null) {
				btnOnboardPrimary.setOnClickListener(v -> {
					v.performHapticFeedback(android.view.HapticFeedbackConstants.VIRTUAL_KEY);
					if (onboardStepHolder[0] == 1) {
						switchOnboardStep.accept(2);
					} else {
						boolean audioGranted = android.os.Build.VERSION.SDK_INT >= 33
						? androidx.core.content.ContextCompat.checkSelfPermission(this, android.Manifest.permission.READ_MEDIA_AUDIO) == android.content.pm.PackageManager.PERMISSION_GRANTED
						: androidx.core.content.ContextCompat.checkSelfPermission(this, android.Manifest.permission.READ_EXTERNAL_STORAGE) == android.content.pm.PackageManager.PERMISSION_GRANTED;
						boolean notifGranted = android.os.Build.VERSION.SDK_INT < 33
						|| androidx.core.content.ContextCompat.checkSelfPermission(this, android.Manifest.permission.POST_NOTIFICATIONS) == android.content.pm.PackageManager.PERMISSION_GRANTED;
						if (!hasPromptedPermissions[0] && (!audioGranted || !notifGranted)) {
							hasPromptedPermissions[0] = true;
							CustomPermissionHandler.requestFromButton(this);
							refreshPermissionCardsState.run();
						} else {
							completeOnboardingAndProceed.run();
						}
					}
				});
			}
			
			if (btnOnboardSkipPerms != null) btnOnboardSkipPerms.setOnClickListener(v -> completeOnboardingAndProceed.run());
			
			onboardingContainer.setAlpha(0f);
			onboardingContainer.setTranslationY(18f * density);
			onboardingContainer.setVisibility(android.view.View.VISIBLE);
			androidx.core.view.ViewCompat.requestApplyInsets(onboardingContainer);
			onboardingContainer.animate().alpha(1f).translationY(0f).setDuration(360L)
			.setInterpolator(new android.view.animation.DecelerateInterpolator(2.0f)).start();
			cascadeCards.accept(new android.view.View[]{cardFeat1, cardFeat2, cardFeat3});
		};
		
		// Navigation Routing
		final Runnable navigateToHome = () -> {
			if (isFinishing() || (android.os.Build.VERSION.SDK_INT >= 17 && isDestroyed())) return;
			boolean onboardingCompleted = appPrefs != null && appPrefs.getBoolean(KEY_ONBOARDING_DONE, false);
			boolean audioGranted = android.os.Build.VERSION.SDK_INT >= 33
			? androidx.core.content.ContextCompat.checkSelfPermission(this, android.Manifest.permission.READ_MEDIA_AUDIO) == android.content.pm.PackageManager.PERMISSION_GRANTED
			: androidx.core.content.ContextCompat.checkSelfPermission(this, android.Manifest.permission.READ_EXTERNAL_STORAGE) == android.content.pm.PackageManager.PERMISSION_GRANTED;
			boolean notifGranted = android.os.Build.VERSION.SDK_INT < 33
			|| androidx.core.content.ContextCompat.checkSelfPermission(this, android.Manifest.permission.POST_NOTIFICATIONS) == android.content.pm.PackageManager.PERMISSION_GRANTED;
			
			if (!onboardingCompleted) {
				if (isFromUpdate && audioGranted && notifGranted) {
					if (appPrefs != null) appPrefs.edit().putBoolean(KEY_ONBOARDING_DONE, true).apply();
					goDirectlyToHome.run();
				} else {
					showOnboardingScreen.run();
				}
			} else {
				goDirectlyToHome.run();
			}
		};
		
		final Runnable launchHomeRunnable = () -> {
			if (isMaintenanceShown.get() || isOnboardingShown.get()) return;
			isProceeded.set(true);
			navigateToHome.run();
		};
		
		final Runnable proceedToAppRunnable = () -> {
			if (isMaintenanceShown.get() || isOnboardingShown.get() || !isProceeded.compareAndSet(false, true)) return;
			mainHandler.removeCallbacks(launchHomeRunnable);
			long remainingTime = Math.max(0L, IDEAL_ANIMATION_MS - (System.currentTimeMillis() - startTime));
			mainHandler.postDelayed(launchHomeRunnable, remainingTime);
		};
		
		mainHandler.postDelayed(launchHomeRunnable, MAX_SPLASH_WAIT_MS);
		
		// 2) Frame-rate independent Morphing Canvas Loader (circle <-> rounded hex <-> scalloped 6-lobe)
		if (lottieLoading != null) {
			lottieLoading.setBackground(new android.graphics.drawable.Drawable() {
				private final android.graphics.Paint outerPaint = new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG);
				private final android.graphics.Paint innerPaint = new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG);
				private final android.graphics.Path outerPath = new android.graphics.Path();
				private final android.graphics.Path innerPath = new android.graphics.Path();
				{
					outerPaint.setStyle(android.graphics.Paint.Style.FILL);
					outerPaint.setColor(primaryColor);
					innerPaint.setStyle(android.graphics.Paint.Style.FILL);
					innerPaint.setColor(innerColor);
				}
				@Override
				public void draw(@androidx.annotation.NonNull android.graphics.Canvas canvas) {
					if (!isScreenActive.get()) return;
					android.graphics.Rect b = getBounds();
					if (b.width() <= 0 || b.height() <= 0) return;
					
					float cx = b.exactCenterX(), cy = b.exactCenterY();
					float t = loaderMorphT[0]; // 0..1 continuous time
					float wave = 0.5f - 0.5f * (float) Math.cos(t * Math.PI * 4.0);
					float baseR = Math.min(b.width(), b.height()) * (0.39f + 0.025f * wave);
					float amp = 0.045f + 0.105f * wave;
					float rot = t * (float) (Math.PI * 2.0);
					
					geom.buildMorphPolygon(outerPath, cx, cy, baseR, 6, amp, rot, 64);
					canvas.drawPath(outerPath, outerPaint);
					
					float innerR = baseR * 0.45f;
					geom.buildMorphPolygon(innerPath, cx, cy, innerR, 4, 0.06f + 0.05f * (1f - wave), -rot * 1.5f, 44);
					canvas.drawPath(innerPath, innerPaint);
				}
				@Override public void setAlpha(int a) { outerPaint.setAlpha(a); innerPaint.setAlpha(a); }
				@Override public void setColorFilter(@androidx.annotation.Nullable android.graphics.ColorFilter cf) { outerPaint.setColorFilter(cf); innerPaint.setColorFilter(cf); }
				@Override public int getOpacity() { return android.graphics.PixelFormat.TRANSLUCENT; }
			});
			
			android.animation.ValueAnimator loaderAnim = android.animation.ValueAnimator.ofFloat(0f, 1f);
			loaderAnim.setDuration(3200L);
			loaderAnim.setRepeatCount(android.animation.ValueAnimator.INFINITE);
			loaderAnim.setInterpolator(new android.view.animation.LinearInterpolator());
			loaderAnim.addUpdateListener(anim -> {
				if (!isScreenActive.get()) return;
				loaderMorphT[0] = (float) anim.getAnimatedValue();
				lottieLoading.invalidate();
			});
			loaderAnim.start();
			activeAnimators.add(loaderAnim);
		}
		
		if (containerDontRemind != null && chkDontRemind != null) {
			containerDontRemind.setOnClickListener(v -> chkDontRemind.setChecked(!chkDontRemind.isChecked()));
		}
		
		// 3) SPLASH 2.0 Overlapping Cross-Morph Choreography
		if (txtM != null) {
			txtM.setVisibility(android.view.View.VISIBLE);
			txtM.setAlpha(0f);
			txtM.setScaleX(0.66f);
			txtM.setScaleY(0.66f);
			txtM.setRotation(-10f);
		}
		if (fullNameContainer != null) {
			fullNameContainer.setVisibility(android.view.View.GONE);
			fullNameContainer.setAlpha(0f);
			fullNameContainer.setScaleX(0.88f);
			fullNameContainer.setScaleY(0.88f);
			fullNameContainer.setTranslationY(10f * density);
		}
		if (textView8 != null) { textView8.setAlpha(0f); textView8.setTranslationX(-16f * density); }
		if (txtFlow != null) { txtFlow.setAlpha(0f); txtFlow.setTranslationX(18f * density); }
		if (bottomContainer != null) { bottomContainer.setAlpha(0f); bottomContainer.setTranslationY(20f * density); }
		
		final Runnable revealWordmark = () -> {
			if (!isScreenActive.get() || isMaintenanceShown.get() || isOnboardingShown.get()) return;
			ambientPulseBoost[0] = 1.0f;
			if (fullNameContainer != null) {
				fullNameContainer.setVisibility(android.view.View.VISIBLE);
				fullNameContainer.animate().alpha(1f).scaleX(1f).scaleY(1f).translationY(0f)
				.setDuration(360L).setInterpolator(new android.view.animation.OvershootInterpolator(1.08f)).start();
			}
			if (textView8 != null) {
				textView8.animate().alpha(1f).translationX(0f)
				.setDuration(320L).setInterpolator(new android.view.animation.DecelerateInterpolator(2.2f)).start();
			}
			if (txtFlow != null) {
				txtFlow.animate().alpha(1f).translationX(0f)
				.setStartDelay(55L).setDuration(380L).setInterpolator(new android.view.animation.DecelerateInterpolator(2.4f)).start();
			}
			if (bottomContainer != null) {
				bottomContainer.animate().alpha(1f).translationY(0f)
				.setStartDelay(110L).setDuration(380L).setInterpolator(new android.view.animation.DecelerateInterpolator(2.0f)).start();
			}
		};
		
		if (txtM != null) {
			txtM.post(() -> {
				if (!isScreenActive.get() || isMaintenanceShown.get() || isOnboardingShown.get()) return;
				txtM.animate().alpha(1f).scaleX(1.05f).scaleY(1.05f).rotation(0f)
				.setDuration(420L).setInterpolator(new android.view.animation.OvershootInterpolator(1.25f))
				.withEndAction(() -> {
					if (!isScreenActive.get() || isMaintenanceShown.get() || isOnboardingShown.get()) return;
					txtM.animate().alpha(0f).scaleX(1.18f).scaleY(1.18f)
					.setDuration(240L).setInterpolator(new android.view.animation.AccelerateInterpolator())
					.withEndAction(() -> txtM.setVisibility(android.view.View.GONE)).start();
					// Start wordmark 90ms BEFORE icon finishes fading out for seamless overlap
					mainHandler.postDelayed(revealWordmark, 90L);
				}).start();
			});
		}
		
		// 4) UPDATE / MAINTENANCE 2.0 (Counter-rotating dual Canvas orbit + foreground shimmer)
		final Runnable handleUpdateJsonRunnable = () -> {
			final RemoteConfigManager.ConfigData config = pendingConfig.get();
			if (config == null) {
				proceedToAppRunnable.run();
				return;
			}
			
			try {
				final String targetVersionName = !config.versionName.isEmpty() ? config.versionName : config.minVersionName;
				final boolean isForceUpdate = config.isForceUpdateRequired(currentVersionName);
				final String title = config.title;
				final String message = config.message;
				final String updateSiteUrl = config.updateUrl != null ? config.updateUrl.trim() : "";
				
				boolean isOutdated = config.isUpdateRequired(currentVersionName);
				String ignoredVersion = appPrefs != null ? appPrefs.getString("key_ignored_update_version", "") : "";
				boolean isIgnoredByPrefs = !isForceUpdate && !targetVersionName.isEmpty() && targetVersionName.equals(ignoredVersion);
				
				if (isOutdated && !isIgnoredByPrefs && !isProceeded.get()) {
					mainHandler.post(() -> {
						if (!isScreenActive.get() || isProceeded.get() || isFinishing() || (android.os.Build.VERSION.SDK_INT >= 17 && isDestroyed())) return;
						isMaintenanceShown.set(true);
						mainHandler.removeCallbacksAndMessages(null);
						ambientMode[0] = 1;
						ambientPulseBoost[0] = 0.8f;
						
						if (splashContainer != null && splashContainer.getVisibility() == android.view.View.VISIBLE) {
							splashContainer.animate().alpha(0f).scaleX(0.94f).scaleY(0.94f).setDuration(250L)
							.withEndAction(() -> splashContainer.setVisibility(android.view.View.GONE)).start();
						}
						
						if (maintenanceContainer == null) return;
						maintenanceContainer.setAlpha(0f);
						maintenanceContainer.setVisibility(android.view.View.VISIBLE);
						androidx.core.view.ViewCompat.requestApplyInsets(maintenanceContainer);
						
						if (txtMaintTitle != null) txtMaintTitle.setText(title);
						if (txtMaintVersion != null) {
							boolean hasVer = !targetVersionName.isEmpty() && !targetVersionName.equals("0.0");
							txtMaintVersion.setVisibility(hasVer ? android.view.View.VISIBLE : android.view.View.GONE);
							if (hasVer) {
								txtMaintVersion.setText(targetVersionName.startsWith("v") || targetVersionName.startsWith("V")
								? targetVersionName : "v" + targetVersionName);
							}
						}
						if (txtMaintMessage != null) txtMaintMessage.setText(message);
						if (txtBtnUpdate != null) txtBtnUpdate.setText("UPDATE NOX");
						
						if (isForceUpdate) {
							if (btnMaintSkip != null) btnMaintSkip.setVisibility(android.view.View.GONE);
							if (containerDontRemind != null) containerDontRemind.setVisibility(android.view.View.GONE);
						} else {
							if (containerDontRemind != null) containerDontRemind.setVisibility(android.view.View.VISIBLE);
							if (chkDontRemind != null) chkDontRemind.setChecked(false);
							if (btnMaintSkip != null) {
								btnMaintSkip.setVisibility(android.view.View.VISIBLE);
								btnMaintSkip.setClickable(true);
								btnMaintSkip.setOnClickListener(v -> {
									if (chkDontRemind != null && chkDontRemind.isChecked() && appPrefs != null && !targetVersionName.isEmpty()) {
										appPrefs.edit().putString("key_ignored_update_version", targetVersionName).apply();
									}
									maintenanceContainer.animate().alpha(0f).scaleX(0.96f).scaleY(0.96f).setDuration(210L)
									.setInterpolator(new android.view.animation.AccelerateInterpolator())
									.withEndAction(() -> {
										maintenanceContainer.setVisibility(android.view.View.GONE);
										isMaintenanceShown.set(false);
										navigateToHome.run();
									}).start();
								});
							}
						}
						
						if (vscroll2 != null) vscroll2.scrollTo(0, 0);
						if (maintLayoutListenerHolder[0] == null) {
							maintLayoutListenerHolder[0] = (v, left, top, right, bottom, oldL, oldT, oldR, oldB) -> {
								if (!isScreenActive.get()) return;
								int w = right - left;
								int h = bottom - top;
								int pT = v.getPaddingTop();
								int pB = v.getPaddingBottom();
								if (w == lastMaintBounds[0] && h == lastMaintBounds[1]
								&& pT == lastMaintBounds[2] && pB == lastMaintBounds[3]) {
									return;
								}
								lastMaintBounds[0] = w;
								lastMaintBounds[1] = h;
								lastMaintBounds[2] = pT;
								lastMaintBounds[3] = pB;
								v.post(applyNotesCardBounds);
							};
							maintenanceContainer.addOnLayoutChangeListener(maintLayoutListenerHolder[0]);
						}
						applyNotesCardBounds.run();
						maintenanceContainer.post(applyNotesCardBounds);
						maintenanceContainer.animate().alpha(1f).setDuration(260L).start();
						
						// Dual counter-rotating Canvas orbit on update_hero_stage
						if (updateHeroStage != null) {
							updateHeroStage.setBackground(new android.graphics.drawable.Drawable() {
								private final android.graphics.Paint trackPaint = new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG);
								private final android.graphics.Paint arcPaint = new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG);
								private final android.graphics.Paint nodePaint = new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG);
								private final android.graphics.Paint haloPaint = new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG);
								private final android.graphics.RectF arcRect = new android.graphics.RectF();
								
								{
									trackPaint.setStyle(android.graphics.Paint.Style.STROKE);
									arcPaint.setStyle(android.graphics.Paint.Style.STROKE);
									arcPaint.setStrokeCap(android.graphics.Paint.Cap.ROUND);
									nodePaint.setStyle(android.graphics.Paint.Style.FILL);
									nodePaint.setColor(primaryColor);
									haloPaint.setStyle(android.graphics.Paint.Style.FILL);
									haloPaint.setColor(androidx.core.graphics.ColorUtils.setAlphaComponent(primaryColor, 55));
								}
								
								@Override
								public void draw(@androidx.annotation.NonNull android.graphics.Canvas canvas) {
									if (!isScreenActive.get()) return;
									android.graphics.Rect b = getBounds();
									if (b.width() <= 0 || b.height() <= 0) return;
									
									float cx = b.exactCenterX(), cy = b.exactCenterY();
									float rOuter = Math.min(b.width(), b.height()) * 0.45f;
									float rInner = rOuter * 0.77f;
									float deg = orbitAngle[0];
									
									trackPaint.setStrokeWidth(1.2f * density);
									trackPaint.setColor(androidx.core.graphics.ColorUtils.setAlphaComponent(primaryColor, 34));
									canvas.drawCircle(cx, cy, rOuter, trackPaint);
									
									trackPaint.setStrokeWidth(1.0f * density);
									trackPaint.setColor(androidx.core.graphics.ColorUtils.setAlphaComponent(primaryColor, 24));
									canvas.drawCircle(cx, cy, rInner, trackPaint);
									
									canvas.save();
									canvas.rotate(deg, cx, cy);
									arcRect.set(cx - rOuter, cy - rOuter, cx + rOuter, cy + rOuter);
									arcPaint.setStrokeWidth(2.6f * density);
									arcPaint.setColor(androidx.core.graphics.ColorUtils.setAlphaComponent(primaryColor, 215));
									canvas.drawArc(arcRect, -40f, 108f, false, arcPaint);
									
									arcPaint.setStrokeWidth(1.8f * density);
									arcPaint.setColor(androidx.core.graphics.ColorUtils.setAlphaComponent(primaryColor, 110));
									canvas.drawArc(arcRect, 145f, 70f, false, arcPaint);
									
									double rad = Math.toRadians(68.0);
									float nx = cx + (float) Math.cos(rad) * rOuter;
									float ny = cy + (float) Math.sin(rad) * rOuter;
									canvas.drawCircle(nx, ny, 5.2f * density, haloPaint);
									canvas.drawCircle(nx, ny, 2.7f * density, nodePaint);
									canvas.restore();
									
									canvas.save();
									canvas.rotate(-deg * 1.5f, cx, cy);
									arcRect.set(cx - rInner, cy - rInner, cx + rInner, cy + rInner);
									arcPaint.setStrokeWidth(1.8f * density);
									arcPaint.setColor(androidx.core.graphics.ColorUtils.setAlphaComponent(primaryColor, 145));
									canvas.drawArc(arcRect, 25f, 90f, false, arcPaint);
									canvas.drawArc(arcRect, 215f, 55f, false, arcPaint);
									
									double radIn = Math.toRadians(115.0);
									canvas.drawCircle(cx + (float) Math.cos(radIn) * rInner, cy + (float) Math.sin(radIn) * rInner, 2.0f * density, nodePaint);
									canvas.restore();
								}
								
								@Override public void setAlpha(int a) {}
								@Override public void setColorFilter(@androidx.annotation.Nullable android.graphics.ColorFilter cf) {}
								@Override public int getOpacity() { return android.graphics.PixelFormat.TRANSLUCENT; }
							});
							
							android.animation.ValueAnimator orbitAnim = android.animation.ValueAnimator.ofFloat(0f, 360f);
							orbitAnim.setDuration(7600L);
							orbitAnim.setRepeatCount(android.animation.ValueAnimator.INFINITE);
							orbitAnim.setInterpolator(new android.view.animation.LinearInterpolator());
							orbitAnim.addUpdateListener(anim -> {
								if (!isScreenActive.get()) return;
								orbitAngle[0] = (float) anim.getAnimatedValue();
								updateHeroStage.invalidate();
							});
							orbitAnim.start();
							activeAnimators.add(orbitAnim);
							
							updateHeroStage.setAlpha(0f);
							updateHeroStage.setScaleX(0.60f);
							updateHeroStage.setScaleY(0.60f);
							updateHeroStage.animate().alpha(1f).scaleX(1f).scaleY(1f)
							.setDuration(500L).setStartDelay(40L)
							.setInterpolator(new android.view.animation.OvershootInterpolator(1.25f)).start();
						}
						
						if (maintIconWrapper != null) {
							android.animation.ObjectAnimator px = android.animation.ObjectAnimator.ofFloat(maintIconWrapper, "scaleX", 1f, 1.055f);
							android.animation.ObjectAnimator py = android.animation.ObjectAnimator.ofFloat(maintIconWrapper, "scaleY", 1f, 1.055f);
							px.setDuration(1500L); px.setRepeatCount(android.animation.ValueAnimator.INFINITE); px.setRepeatMode(android.animation.ValueAnimator.REVERSE);
							py.setDuration(1500L); py.setRepeatCount(android.animation.ValueAnimator.INFINITE); py.setRepeatMode(android.animation.ValueAnimator.REVERSE);
							px.setInterpolator(new android.view.animation.AccelerateDecelerateInterpolator());
							py.setInterpolator(new android.view.animation.AccelerateDecelerateInterpolator());
							android.animation.AnimatorSet pulseSet = new android.animation.AnimatorSet();
							pulseSet.playTogether(px, py);
							pulseSet.setStartDelay(520L);
							pulseSet.start();
							activeAnimators.add(pulseSet);
						}
						
						android.view.View[] staggered = new android.view.View[]{
							txtUpdateBadge, layoutMaintTitleRow, updateNotesCard, maintBottomContainer
						};
						for (int i = 0; i < staggered.length; i++) {
							android.view.View v = staggered[i];
							if (v == null) continue;
							v.setAlpha(0f);
							v.setTranslationY((20f + i * 6f) * density);
							v.animate().alpha(1f).translationY(0f)
							.setDuration(420L).setStartDelay(120L + i * 65L)
							.setInterpolator(new androidx.interpolator.view.animation.FastOutSlowInInterpolator()).start();
						}
						
						// Primary Update button with Canvas foreground shimmer
						if (btnMaintUpdate != null) {
							attachPressSpring.accept(btnMaintUpdate);
							btnMaintUpdate.setOnClickListener(v -> openUpdateSite.accept(updateSiteUrl));
							
							btnMaintUpdate.setForeground(new android.graphics.drawable.Drawable() {
								private final android.graphics.Paint shimPaint = new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG);
								private float lastW = -1f, bandHalf = 0f;
								
								@Override
								protected void onBoundsChange(android.graphics.Rect bounds) {
									super.onBoundsChange(bounds);
									float w = bounds.width();
									if (w > 0 && Math.abs(w - lastW) > 1f) {
										lastW = w;
										bandHalf = w * 0.22f;
										shimPaint.setShader(new android.graphics.LinearGradient(
										-bandHalf, 0f, bandHalf, bounds.height() * 0.35f,
										new int[]{0x00FFFFFF, 0x4DFFFFFF, 0x00FFFFFF},
										new float[]{0f, 0.5f, 1f},
										android.graphics.Shader.TileMode.CLAMP
										));
									}
								}
								
								@Override
								public void draw(@androidx.annotation.NonNull android.graphics.Canvas canvas) {
									if (!isScreenActive.get() || lastW <= 0) return;
									float t = shimmerT[0];
									if (t > 0.42f) return;
									float p = t / 0.42f;
									android.graphics.Rect b = getBounds();
									float shiftX = -bandHalf + p * (b.width() + bandHalf * 2f);
									canvas.save();
									canvas.clipRect(b);
									canvas.translate(shiftX, 0f);
									canvas.drawRect(-bandHalf, b.top, bandHalf, b.bottom, shimPaint);
									canvas.restore();
								}
								
								@Override public void setAlpha(int a) {}
								@Override public void setColorFilter(@androidx.annotation.Nullable android.graphics.ColorFilter cf) {}
								@Override public int getOpacity() { return android.graphics.PixelFormat.TRANSLUCENT; }
							});
							
							android.animation.ValueAnimator shimmerAnim = android.animation.ValueAnimator.ofFloat(0f, 1f);
							shimmerAnim.setDuration(2700L);
							shimmerAnim.setRepeatCount(android.animation.ValueAnimator.INFINITE);
							shimmerAnim.setInterpolator(new android.view.animation.AccelerateDecelerateInterpolator());
							shimmerAnim.addUpdateListener(anim -> {
								if (!isScreenActive.get()) return;
								shimmerT[0] = (float) anim.getAnimatedValue();
								btnMaintUpdate.invalidate();
							});
							shimmerAnim.setStartDelay(650L);
							shimmerAnim.start();
							activeAnimators.add(shimmerAnim);
						}
					});
					return;
				}
			} catch (Exception ignored) {}
			proceedToAppRunnable.run();
		};
		
		onUpdateReadyCallback.set(handleUpdateJsonRunnable);
		onProceedReadyCallback.set(proceedToAppRunnable);
		
		if (earlyCheckDone.get()) {
			if (pendingConfig.get() != null) handleUpdateJsonRunnable.run();
			else proceedToAppRunnable.run();
		}
		
		binding.textview8.setTypeface(Typeface.createFromAsset(getAssets(),"fonts/bold.ttf"), 1);
		binding.txtFlow.setTypeface(Typeface.createFromAsset(getAssets(),"fonts/bold.ttf"), 1);
		binding.txtVersion.setTypeface(Typeface.createFromAsset(getAssets(),"fonts/regular.ttf"), 0);
	}
	
}