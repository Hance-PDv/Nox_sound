package nox.sound.pdv;

import android.animation.*;
import android.app.*;
import android.content.*;
import android.content.res.*;
import android.graphics.*;
import android.graphics.Typeface;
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

public class FullplayerActivity extends AppCompatActivity {
	
	private FullplayerBinding binding;
	
	private ArrayList<HashMap<String, Object>> list_play = new ArrayList<>();
	
	@Override
	protected void onCreate(Bundle _savedInstanceState) {
		super.onCreate(_savedInstanceState);
		binding = FullplayerBinding.inflate(getLayoutInflater());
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
		
		boolean isDarkTheme = (getResources().getConfiguration().uiMode & 
		android.content.res.Configuration.UI_MODE_NIGHT_MASK) == 
		android.content.res.Configuration.UI_MODE_NIGHT_YES;
		
		androidx.core.view.WindowInsetsControllerCompat controller = 
		androidx.core.view.WindowCompat.getInsetsController(getWindow(), getWindow().getDecorView());
		
		if (controller != null) {
			controller.setAppearanceLightStatusBars(!isDarkTheme);
			controller.setAppearanceLightNavigationBars(!isDarkTheme);
		}
		
		binding.titlef.setTypeface(Typeface.createFromAsset(getAssets(),"fonts/bold.ttf"), 1);
		binding.artf.setTypeface(Typeface.createFromAsset(getAssets(),"fonts/regular.ttf"), 0);
		binding.pros.setTypeface(Typeface.createFromAsset(getAssets(),"fonts/regular.ttf"), 0);
		binding.time.setTypeface(Typeface.createFromAsset(getAssets(),"fonts/regular.ttf"), 0);
		binding.text1.setTypeface(Typeface.createFromAsset(getAssets(),"fonts/regular.ttf"), 1);
		final nox.sound.pdv.FullPlayerHelper playerHelper = new nox.sound.pdv.FullPlayerHelper(this);
		playerHelper.attach();
		
		final nox.sound.pdv.SleepTimerHelper sleepHelper = new nox.sound.pdv.SleepTimerHelper(this, playerHelper);
		sleepHelper.attach();
		
		getWindow().getDecorView().addOnAttachStateChangeListener(new android.view.View.OnAttachStateChangeListener() {
			@Override
			public void onViewAttachedToWindow(android.view.View v) {
				playerHelper.syncPlayerUI();
			}
			
			@Override
			public void onViewDetachedFromWindow(android.view.View v) {
				playerHelper.detach();
				sleepHelper.detach();
			}
		});
		
		final android.view.View rootForAccent = findViewById(R.id.root_layout);
		final android.widget.FrameLayout btnDownload = findViewById(R.id.btn_download);
		final android.widget.ImageView imgDownload = findViewById(R.id.img_download);
		final float dlDensity = getResources().getDisplayMetrics().density;
		
		class MaterialDownloadRingView extends android.view.View {
			private final android.graphics.Paint trackPaint = new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG);
			private final android.graphics.Paint arcPaint = new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG);
			private final android.graphics.RectF oval = new android.graphics.RectF();
			private final android.view.animation.Interpolator m3Ease = new androidx.interpolator.view.animation.FastOutSlowInInterpolator();
			
			private android.animation.ValueAnimator spinAnimator;
			private android.animation.ValueAnimator finishAnimator;
			private float rotationAngle = -90f;
			private float sweepAngle = 36f;
			private boolean active = false;
			private int ringColor;
			
			MaterialDownloadRingView(android.content.Context ctx, int initialColor) {
				super(ctx);
				this.ringColor = initialColor;
				setClickable(false);
				setFocusable(false);
				
				float strokePx = 2.6f * dlDensity;
				trackPaint.setStyle(android.graphics.Paint.Style.STROKE);
				trackPaint.setStrokeWidth(strokePx);
				
				arcPaint.setStyle(android.graphics.Paint.Style.STROKE);
				arcPaint.setStrokeWidth(strokePx);
				arcPaint.setStrokeCap(android.graphics.Paint.Cap.ROUND);
			}
			
			void setRingColor(int color) {
				if (this.ringColor != color) {
					this.ringColor = color;
					invalidate();
				}
			}
			
			void startLoadingRing() {
				if (finishAnimator != null) {
					finishAnimator.cancel();
					finishAnimator = null;
				}
				setVisibility(android.view.View.VISIBLE);
				setAlpha(1f);
				if (active && spinAnimator != null && spinAnimator.isRunning()) return;
				active = true;
				
				spinAnimator = android.animation.ValueAnimator.ofFloat(0f, 1f);
				spinAnimator.setDuration(1350L);
				spinAnimator.setRepeatCount(android.animation.ValueAnimator.INFINITE);
				spinAnimator.setInterpolator(new android.view.animation.LinearInterpolator());
				spinAnimator.addUpdateListener(anim -> {
					float t = (Float) anim.getAnimatedValue();
					float head = m3Ease.getInterpolation(Math.min(1f, t * 2f));
					float tail = m3Ease.getInterpolation(Math.max(0f, (t - 0.5f) * 2f));
					float arcSpan = 26f + (head - tail) * 255f;
					sweepAngle = arcSpan;
					rotationAngle = -90f + (t * 360f) + (tail * 260f);
					invalidate();
				});
				spinAnimator.start();
			}
			
			void completeAndHide(boolean success) {
				active = false;
				if (spinAnimator != null) {
					spinAnimator.cancel();
					spinAnimator = null;
				}
				if (getVisibility() != android.view.View.VISIBLE) return;
				
				if (!success) {
					animate().alpha(0f).setDuration(180L).withEndAction(() -> {
						setVisibility(android.view.View.GONE);
						setAlpha(1f);
					}).start();
					return;
				}
				
				final float startSweep = sweepAngle;
				finishAnimator = android.animation.ValueAnimator.ofFloat(0f, 1f);
				finishAnimator.setDuration(280L);
				finishAnimator.setInterpolator(m3Ease);
				finishAnimator.addUpdateListener(anim -> {
					float f = (Float) anim.getAnimatedValue();
					sweepAngle = startSweep + (360f - startSweep) * f;
					invalidate();
				});
				finishAnimator.addListener(new android.animation.AnimatorListenerAdapter() {
					@Override
					public void onAnimationEnd(android.animation.Animator animation) {
						animate().alpha(0f).setDuration(220L).withEndAction(() -> {
							setVisibility(android.view.View.GONE);
							setAlpha(1f);
						}).start();
					}
				});
				finishAnimator.start();
			}
			
			void stopImmediately() {
				active = false;
				if (spinAnimator != null) {
					spinAnimator.cancel();
					spinAnimator = null;
				}
				if (finishAnimator != null) {
					finishAnimator.cancel();
					finishAnimator = null;
				}
				setVisibility(android.view.View.GONE);
			}
			
			@Override
			protected void onDraw(android.graphics.Canvas canvas) {
				float pad = 1.6f * dlDensity;
				oval.set(pad, pad, getWidth() - pad, getHeight() - pad);
				trackPaint.setColor(androidx.core.graphics.ColorUtils.setAlphaComponent(ringColor, 55));
				arcPaint.setColor(ringColor);
				canvas.drawOval(oval, trackPaint);
				canvas.drawArc(oval, rotationAngle, sweepAngle, false, arcPaint);
			}
			
			@Override
			protected void onDetachedFromWindow() {
				stopImmediately();
				super.onDetachedFromWindow();
			}
		}
		
		final int initFallbackAccent = androidx.core.content.ContextCompat.getColor(this, R.color.lumina_primary);
		final int initDlColor = nox.sound.pdv.ApplePlayerStyler.getDownloadActiveTintColor(this, initFallbackAccent);
		MaterialDownloadRingView tempRingView = null;
		if (btnDownload != null) {
			nox.sound.pdv.ApplePlayerStyler.applyDownloadGlassBackground(this, btnDownload);
			tempRingView = new MaterialDownloadRingView(this, initDlColor);
			tempRingView.setVisibility(android.view.View.GONE);
			btnDownload.addView(tempRingView, new android.widget.FrameLayout.LayoutParams(
			android.view.ViewGroup.LayoutParams.MATCH_PARENT,
			android.view.ViewGroup.LayoutParams.MATCH_PARENT
			));
		}
		final MaterialDownloadRingView downloadRingView = tempRingView;
		final boolean[] wasBusyLastTick = {false};
		
		final Runnable syncDownloadIconState = new Runnable() {
			@Override
			public void run() {
				if (imgDownload == null) return;
				final android.content.Context iconCtx = imgDownload.getContext();
				nox.sound.pdv.ApplePlayerStyler.applyDownloadGlassBackground(iconCtx, btnDownload);
				
				int fallbackAccent = (rootForAccent != null && rootForAccent.getTag() instanceof Integer)
				? (Integer) rootForAccent.getTag()
				: androidx.core.content.ContextCompat.getColor(iconCtx, R.color.lumina_primary);
				
				int activeTint = nox.sound.pdv.ApplePlayerStyler.getDownloadActiveTintColor(iconCtx, fallbackAccent);
				int idleTint = nox.sound.pdv.ApplePlayerStyler.getDownloadIdleIconColor(iconCtx);
				
				if (downloadRingView != null) {
					downloadRingView.setRingColor(activeTint);
				}
				
				java.util.ArrayList<java.util.HashMap<String, Object>> list = nox.sound.pdv.MusicService.songList;
				int idx = nox.sound.pdv.MusicService.currentIndex;
				if (list == null || idx < 0 || idx >= list.size()) {
					imgDownload.clearColorFilter();
					androidx.core.widget.ImageViewCompat.setImageTintMode(imgDownload, android.graphics.PorterDuff.Mode.SRC_IN);
					androidx.core.widget.ImageViewCompat.setImageTintList(
					imgDownload,
					android.content.res.ColorStateList.valueOf(idleTint)
					);
					return;
				}
				
				java.util.HashMap<String, Object> song = list.get(idx);
				String vId = song.get("videoId") != null ? song.get("videoId").toString().trim() : "";
				if (vId.isEmpty() && song.get("offline_id") != null) {
					vId = song.get("offline_id").toString().trim();
				}
				if (vId.isEmpty() && song.get("path") != null) {
					vId = nox.sound.pdv.OnlineMusicManager.extractVideoIdFromUrl(song.get("path").toString());
				}
				
				boolean saved = nox.sound.pdv.OfflineDownloadManager.isDownloaded(iconCtx, vId)
				|| Boolean.TRUE.equals(song.get("is_offline_download"));
				boolean busy = nox.sound.pdv.OfflineDownloadManager.isDownloading(vId);
				
				imgDownload.clearColorFilter();
				androidx.core.widget.ImageViewCompat.setImageTintMode(imgDownload, android.graphics.PorterDuff.Mode.SRC_IN);
				
				if (saved) {
					if (downloadRingView != null) {
						if (wasBusyLastTick[0]) {
							downloadRingView.completeAndHide(true);
						} else {
							downloadRingView.stopImmediately();
						}
					}
					imgDownload.setImageResource(R.drawable.icon_download_done);
					imgDownload.setAlpha(1.0f);
					if (wasBusyLastTick[0]) {
						imgDownload.setScaleX(0.65f);
						imgDownload.setScaleY(0.65f);
						imgDownload.animate()
						.scaleX(1.0f)
						.scaleY(1.0f)
						.setDuration(280L)
						.setInterpolator(new android.view.animation.OvershootInterpolator(1.8f))
						.start();
					} else {
						imgDownload.setScaleX(1.0f);
						imgDownload.setScaleY(1.0f);
					}
					androidx.core.widget.ImageViewCompat.setImageTintList(
					imgDownload,
					android.content.res.ColorStateList.valueOf(activeTint)
					);
					wasBusyLastTick[0] = false;
				} else if (busy) {
					wasBusyLastTick[0] = true;
					if (downloadRingView != null) {
						downloadRingView.startLoadingRing();
					}
					imgDownload.setImageResource(R.drawable.ic_download);
					imgDownload.setAlpha(0.75f);
					imgDownload.animate().scaleX(0.84f).scaleY(0.84f).setDuration(180L).start();
					androidx.core.widget.ImageViewCompat.setImageTintList(
					imgDownload,
					android.content.res.ColorStateList.valueOf(activeTint)
					);
				} else {
					if (downloadRingView != null) {
						if (wasBusyLastTick[0]) {
							downloadRingView.completeAndHide(false);
						} else {
							downloadRingView.stopImmediately();
						}
					}
					wasBusyLastTick[0] = false;
					imgDownload.setImageResource(R.drawable.ic_download);
					imgDownload.setAlpha(1.0f);
					imgDownload.animate().scaleX(1.0f).scaleY(1.0f).setDuration(180L).start();
					androidx.core.widget.ImageViewCompat.setImageTintList(
					imgDownload,
					android.content.res.ColorStateList.valueOf(idleTint)
					);
				}
			}
		};
		
		syncDownloadIconState.run();
		
		final android.content.BroadcastReceiver downloadStateReceiver = new android.content.BroadcastReceiver() {
			@Override
			public void onReceive(android.content.Context context, android.content.Intent intent) {
				syncDownloadIconState.run();
			}
		};
		
		if (android.os.Build.VERSION.SDK_INT >= 33) {
			registerReceiver(downloadStateReceiver, new android.content.IntentFilter("MFLOW_UPDATE_PLAYER_UI"), android.content.Context.RECEIVER_NOT_EXPORTED);
		} else {
			registerReceiver(downloadStateReceiver, new android.content.IntentFilter("MFLOW_UPDATE_PLAYER_UI"));
		}
		
		getWindow().getDecorView().addOnAttachStateChangeListener(new android.view.View.OnAttachStateChangeListener() {
			@Override
			public void onViewAttachedToWindow(android.view.View v) {
				syncDownloadIconState.run();
			}
			@Override
			public void onViewDetachedFromWindow(android.view.View v) {
				try { unregisterReceiver(downloadStateReceiver); } catch (Exception ignored) {}
				if (downloadRingView != null) downloadRingView.stopImmediately();
			}
		});
		
		if (btnDownload != null) {
			btnDownload.setOnClickListener(new android.view.View.OnClickListener() {
				@Override
				public void onClick(android.view.View v) {
					final android.content.Context ctx = v.getContext();
					java.util.ArrayList<java.util.HashMap<String, Object>> list = nox.sound.pdv.MusicService.songList;
					int idx = nox.sound.pdv.MusicService.currentIndex;
					
					if (list == null || idx < 0 || idx >= list.size()) return;
					
					final java.util.HashMap<String, Object> currentSong = new java.util.HashMap<>(list.get(idx));
					String vId = currentSong.get("videoId") != null ? currentSong.get("videoId").toString().trim() : "";
					if (vId.isEmpty() && currentSong.get("offline_id") != null) {
						vId = currentSong.get("offline_id").toString().trim();
					}
					if (vId.isEmpty() && currentSong.get("path") != null) {
						vId = nox.sound.pdv.OnlineMusicManager.extractVideoIdFromUrl(currentSong.get("path").toString());
					}
					
					if (vId.isEmpty()) {
						android.widget.Toast.makeText(ctx.getApplicationContext(), "Local track already on device", android.widget.Toast.LENGTH_SHORT).show();
						return;
					}
					
					if (nox.sound.pdv.OfflineDownloadManager.isDownloaded(ctx, vId)
					|| Boolean.TRUE.equals(currentSong.get("is_offline_download"))) {
						syncDownloadIconState.run();
						android.widget.Toast.makeText(ctx.getApplicationContext(), "Already saved in Downloads", android.widget.Toast.LENGTH_SHORT).show();
						return;
					}
					
					if (nox.sound.pdv.OfflineDownloadManager.isDownloading(vId)) {
						android.widget.Toast.makeText(ctx.getApplicationContext(), "Saving offline...", android.widget.Toast.LENGTH_SHORT).show();
						return;
					}
					
					int fallbackAccent = (rootForAccent != null && rootForAccent.getTag() instanceof Integer)
					? (Integer) rootForAccent.getTag()
					: androidx.core.content.ContextCompat.getColor(ctx, R.color.lumina_primary);
					int activeTint = nox.sound.pdv.ApplePlayerStyler.getDownloadActiveTintColor(ctx, fallbackAccent);
					
					wasBusyLastTick[0] = true;
					if (downloadRingView != null) {
						downloadRingView.setRingColor(activeTint);
						downloadRingView.startLoadingRing();
					}
					if (imgDownload != null) {
						imgDownload.clearColorFilter();
						imgDownload.setAlpha(0.75f);
						imgDownload.animate().scaleX(0.84f).scaleY(0.84f).setDuration(180L).start();
						androidx.core.widget.ImageViewCompat.setImageTintMode(imgDownload, android.graphics.PorterDuff.Mode.SRC_IN);
						androidx.core.widget.ImageViewCompat.setImageTintList(
						imgDownload,
						android.content.res.ColorStateList.valueOf(activeTint)
						);
					}
					android.widget.Toast.makeText(ctx.getApplicationContext(), "Saving for offline playback...", android.widget.Toast.LENGTH_SHORT).show();
					
					nox.sound.pdv.OfflineDownloadManager.saveTrackOffline(
					ctx,
					currentSong,
					null,
					new nox.sound.pdv.OfflineDownloadManager.SaveCallback() {
						@Override
						public void onComplete(boolean fromCache, String localAudioPath) {
							syncDownloadIconState.run();
							android.widget.Toast.makeText(
							ctx.getApplicationContext(),
							"Saved to Downloads",
							android.widget.Toast.LENGTH_SHORT
							).show();
						}
						
						@Override
						public void onError(String message) {
							wasBusyLastTick[0] = false;
							if (downloadRingView != null) {
								downloadRingView.completeAndHide(false);
							}
							syncDownloadIconState.run();
							android.widget.Toast.makeText(
							ctx.getApplicationContext(),
							"Could not save track: " + message,
							android.widget.Toast.LENGTH_SHORT
							).show();
						}
					}
					);
				}
			});
		}
		
	}
	
}
