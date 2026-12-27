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

public class LibraryFragmentActivity extends Fragment {
	
	private LibraryFragmentBinding binding;
	
	private ArrayList<HashMap<String, Object>> playlist = new ArrayList<>();
	
	private Intent intent = new Intent();
	
	@NonNull
	@Override
	public View onCreateView(@NonNull LayoutInflater _inflater, @Nullable ViewGroup _container, @Nullable Bundle _savedInstanceState) {
		binding = LibraryFragmentBinding.inflate(_inflater, _container, false);
		initialize(_savedInstanceState, binding.getRoot());
		initializeLogic();
		return binding.getRoot();
	}
	
	private void initialize(Bundle _savedInstanceState, View _view) {
		binding.vscrollMain.setVerticalFadingEdgeEnabled(true);
		binding.vscrollMain.setFadingEdgeLength(70);
		
	}
	
	private void initializeLogic() {
	}
	
	@Override
	public void onResume() {
		super.onResume();
		final android.view.View root = getView();
		final android.app.Activity act = getActivity();
		if (root != null && act != null && isAdded() && !isDetached() && !act.isFinishing() && !act.isDestroyed()) {
			final android.content.Context ctx = root.getContext();
			final float density = ctx.getResources().getDisplayMetrics().density;
			
			final java.util.function.Function<Integer, View> findV = (id) -> root.findViewById(id);
			
			final androidx.core.widget.NestedScrollView vscrollMain = (androidx.core.widget.NestedScrollView) findV.apply(R.id.vscrollMain);
			final android.widget.LinearLayout containerRoot = (android.widget.LinearLayout) findV.apply(R.id.linear39);
			final android.widget.LinearLayout layoutBento = (android.widget.LinearLayout) findV.apply(R.id.layoutBentoQuickAccess);
			final android.widget.LinearLayout layoutPlaylistsHeader = (android.widget.LinearLayout) findV.apply(R.id.linear57);
			final android.widget.LinearLayout containerPlaylists = (android.widget.LinearLayout) findV.apply(R.id.containerPlaylistsCards);
			
			final TextView tvPlaylistsBadge = (TextView) findV.apply(R.id.tvPlaylistsCountBadge);
			final android.widget.FrameLayout cardFavorites = (android.widget.FrameLayout) findV.apply(R.id.cardFavorites);
			final android.widget.FrameLayout cardDownloadManager = (android.widget.FrameLayout) findV.apply(R.id.cardDownloadManager);
			
			final TextView tvLocalTitle = (TextView) findV.apply(R.id.textview12);
			final TextView tvLocalSub = (TextView) findV.apply(R.id.tvLocalSubtitle);
			final TextView tvDownloadTitle = (TextView) findV.apply(R.id.tvDownloadManagerTitle);
			final TextView tvDownloadSub = (TextView) findV.apply(R.id.tvDownloadManagerSubtitle);
			final TextView tvSectionTitle = (TextView) findV.apply(R.id.textview18);
			
			final int bgColor = androidx.core.content.ContextCompat.getColor(ctx, R.color.lumina_bg);
			final int cardBgColor = androidx.core.content.ContextCompat.getColor(ctx, R.color.lumina_card);
			final int strokeColor = androidx.core.content.ContextCompat.getColor(ctx, R.color.lumina_stroke);
			final int titleTextColor = androidx.core.content.ContextCompat.getColor(ctx, R.color.lumina_text_primary);
			final int subtitleTextColor = androidx.core.content.ContextCompat.getColor(ctx, R.color.lumina_text_secondary);
			final int primaryColor = androidx.core.content.ContextCompat.getColor(ctx, R.color.lumina_primary);
			final int onPrimaryColor = androidx.core.content.ContextCompat.getColor(ctx, R.color.lumina_on_primary);
			
			android.graphics.Typeface fontBold;
			android.graphics.Typeface fontRegular;
			try {
				fontBold = android.graphics.Typeface.createFromAsset(ctx.getAssets(), "fonts/bold.ttf");
				fontRegular = android.graphics.Typeface.createFromAsset(ctx.getAssets(), "fonts/regular.ttf");
			} catch (Exception ignored) {
				fontBold = android.graphics.Typeface.DEFAULT_BOLD;
				fontRegular = android.graphics.Typeface.DEFAULT;
			}
			final android.graphics.Typeface tfBold = fontBold;
			final android.graphics.Typeface tfRegular = fontRegular;
			
			if (tvLocalTitle != null) {
				tvLocalTitle.setTypeface(tfBold);
				tvLocalTitle.setTextColor(onPrimaryColor);
			}
			if (tvLocalSub != null) {
				tvLocalSub.setTypeface(tfRegular);
				tvLocalSub.setTextColor(onPrimaryColor);
			}
			if (tvDownloadTitle != null) {
				tvDownloadTitle.setTypeface(tfBold);
				tvDownloadTitle.setTextColor(titleTextColor);
			}
			if (tvDownloadSub != null) {
				tvDownloadSub.setTypeface(tfRegular);
				tvDownloadSub.setTextColor(subtitleTextColor);
			}
			if (tvSectionTitle != null) {
				tvSectionTitle.setTypeface(tfBold);
				tvSectionTitle.setTextColor(titleTextColor);
			}
			if (tvPlaylistsBadge != null) {
				tvPlaylistsBadge.setTypeface(tfBold);
				tvPlaylistsBadge.setTextColor(subtitleTextColor);
			}
			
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
					float r = 1.6f * density;
					float gap = 5.0f * density;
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
			
			class CloseIconDrawable extends android.graphics.drawable.Drawable {
				private final android.graphics.Paint p = new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG);
				
				CloseIconDrawable(int color) {
					p.setColor(color);
					p.setStyle(android.graphics.Paint.Style.STROKE);
					p.setStrokeWidth(1.8f * density);
					p.setStrokeCap(android.graphics.Paint.Cap.ROUND);
				}
				
				@Override
				public void draw(android.graphics.Canvas c) {
					float w = getBounds().width();
					float h = getBounds().height();
					c.drawLine(w * 0.28f, h * 0.28f, w * 0.72f, h * 0.72f, p);
					c.drawLine(w * 0.72f, h * 0.28f, w * 0.28f, h * 0.72f, p);
				}
				
				@Override public void setAlpha(int alpha) { p.setAlpha(alpha); }
				@Override public void setColorFilter(android.graphics.ColorFilter cf) { p.setColorFilter(cf); }
				@Override public int getOpacity() { return android.graphics.PixelFormat.TRANSLUCENT; }
			}
			
			class EditIconDrawable extends android.graphics.drawable.Drawable {
				private final android.graphics.Paint p = new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG);
				private final android.graphics.Path path = new android.graphics.Path();
				
				EditIconDrawable(int color) {
					p.setColor(color);
					p.setStyle(android.graphics.Paint.Style.STROKE);
					p.setStrokeWidth(1.65f * density);
					p.setStrokeCap(android.graphics.Paint.Cap.ROUND);
					p.setStrokeJoin(android.graphics.Paint.Join.ROUND);
				}
				
				@Override
				public void draw(android.graphics.Canvas c) {
					float w = getBounds().width();
					float h = getBounds().height();
					float s = Math.min(w, h);
					c.save();
					c.translate(w * 0.5f, h * 0.5f);
					c.rotate(-45f);
					path.reset();
					path.moveTo(-s * 0.41f, 0f);
					path.lineTo(-s * 0.22f, -s * 0.135f);
					path.lineTo(s * 0.37f, -s * 0.135f);
					path.lineTo(s * 0.37f, s * 0.135f);
					path.lineTo(-s * 0.22f, s * 0.135f);
					path.close();
					c.drawPath(path, p);
					c.drawLine(s * 0.20f, -s * 0.135f, s * 0.20f, s * 0.135f, p);
					c.restore();
				}
				
				@Override public void setAlpha(int alpha) { p.setAlpha(alpha); }
				@Override public void setColorFilter(android.graphics.ColorFilter cf) { p.setColorFilter(cf); }
				@Override public int getOpacity() { return android.graphics.PixelFormat.TRANSLUCENT; }
			}
			
			class TrashIconDrawable extends android.graphics.drawable.Drawable {
				private final android.graphics.Paint linePaint = new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG);
				private final android.graphics.Paint bodyPaint = new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG);
				private final android.graphics.Path body = new android.graphics.Path();
				private final android.graphics.Path handle = new android.graphics.Path();
				
				TrashIconDrawable(int color) {
					linePaint.setColor(color);
					linePaint.setStyle(android.graphics.Paint.Style.STROKE);
					linePaint.setStrokeWidth(1.6f * density);
					linePaint.setStrokeCap(android.graphics.Paint.Cap.ROUND);
					linePaint.setStrokeJoin(android.graphics.Paint.Join.ROUND);
					
					bodyPaint.setColor(color);
					bodyPaint.setStyle(android.graphics.Paint.Style.STROKE);
					bodyPaint.setStrokeWidth(1.6f * density);
					bodyPaint.setStrokeCap(android.graphics.Paint.Cap.ROUND);
					bodyPaint.setStrokeJoin(android.graphics.Paint.Join.ROUND);
					bodyPaint.setPathEffect(new android.graphics.CornerPathEffect(1.6f * density));
				}
				
				@Override
				public void draw(android.graphics.Canvas c) {
					float w = getBounds().width();
					float h = getBounds().height();
					handle.reset();
					handle.moveTo(w * 0.39f, h * 0.27f);
					handle.lineTo(w * 0.39f, h * 0.18f);
					handle.lineTo(w * 0.61f, h * 0.18f);
					handle.lineTo(w * 0.61f, h * 0.27f);
					c.drawPath(handle, linePaint);
					
					c.drawLine(w * 0.19f, h * 0.27f, w * 0.81f, h * 0.27f, linePaint);
					
					body.reset();
					body.moveTo(w * 0.27f, h * 0.28f);
					body.lineTo(w * 0.31f, h * 0.80f);
					body.lineTo(w * 0.69f, h * 0.80f);
					body.lineTo(w * 0.73f, h * 0.28f);
					c.drawPath(body, bodyPaint);
					
					c.drawLine(w * 0.43f, h * 0.43f, w * 0.43f, h * 0.67f, linePaint);
					c.drawLine(w * 0.57f, h * 0.43f, w * 0.57f, h * 0.67f, linePaint);
				}
				
				@Override
				public void setAlpha(int alpha) {
					linePaint.setAlpha(alpha);
					bodyPaint.setAlpha(alpha);
				}
				
				@Override
				public void setColorFilter(android.graphics.ColorFilter cf) {
					linePaint.setColorFilter(cf);
					bodyPaint.setColorFilter(cf);
				}
				
				@Override public int getOpacity() { return android.graphics.PixelFormat.TRANSLUCENT; }
			}
			
			class PlaylistIconDrawable extends android.graphics.drawable.Drawable {
				private final android.graphics.Paint linePaint = new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG);
				private final android.graphics.Paint fillPaint = new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG);
				
				PlaylistIconDrawable(int color) {
					linePaint.setColor(color);
					linePaint.setStyle(android.graphics.Paint.Style.STROKE);
					linePaint.setStrokeWidth(1.7f * density);
					linePaint.setStrokeCap(android.graphics.Paint.Cap.ROUND);
					linePaint.setStrokeJoin(android.graphics.Paint.Join.ROUND);
					
					fillPaint.setColor(color);
					fillPaint.setStyle(android.graphics.Paint.Style.FILL);
				}
				
				@Override
				public void draw(android.graphics.Canvas c) {
					float w = getBounds().width();
					float h = getBounds().height();
					float s = Math.min(w, h);
					c.drawLine(w * 0.16f, h * 0.30f, w * 0.58f, h * 0.30f, linePaint);
					c.drawLine(w * 0.16f, h * 0.50f, w * 0.58f, h * 0.50f, linePaint);
					c.drawLine(w * 0.16f, h * 0.70f, w * 0.45f, h * 0.70f, linePaint);
					
					c.drawCircle(w * 0.64f, h * 0.70f, s * 0.105f, fillPaint);
					c.drawLine(w * 0.73f, h * 0.70f, w * 0.73f, h * 0.28f, linePaint);
					c.drawLine(w * 0.73f, h * 0.28f, w * 0.86f, h * 0.36f, linePaint);
				}
				
				@Override
				public void setAlpha(int alpha) {
					linePaint.setAlpha(alpha);
					fillPaint.setAlpha(alpha);
				}
				
				@Override
				public void setColorFilter(android.graphics.ColorFilter cf) {
					linePaint.setColorFilter(cf);
					fillPaint.setColorFilter(cf);
				}
				
				@Override public int getOpacity() { return android.graphics.PixelFormat.TRANSLUCENT; }
			}
			
			class EditorialTileDrawable extends android.graphics.drawable.Drawable {
				private final android.graphics.Paint bgPaint = new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG);
				private final android.graphics.Paint orbPaint = new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG);
				private final android.graphics.Paint strokePaint = new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG);
				private final android.graphics.RectF rect = new android.graphics.RectF();
				private final android.graphics.Path clipPath = new android.graphics.Path();
				private final int cStart, cEnd, variant, orbPrimary, orbSecondary;
				private final float cornerRad;
				
				EditorialTileDrawable(int startColor, int endColor, int seed, float radius,
				int orbCol1, int orbCol2, int strokeCol) {
					this.cStart = startColor;
					this.cEnd = endColor;
					this.variant = Math.abs(seed) % 3;
					this.cornerRad = radius;
					this.orbPrimary = orbCol1;
					this.orbSecondary = orbCol2;
					orbPaint.setStyle(android.graphics.Paint.Style.FILL);
					strokePaint.setStyle(android.graphics.Paint.Style.STROKE);
					strokePaint.setStrokeWidth(1f * density);
					strokePaint.setColor(strokeCol);
				}
				
				@Override
				protected void onBoundsChange(android.graphics.Rect bounds) {
					super.onBoundsChange(bounds);
					rect.set(bounds);
					if (bounds.width() > 0 && bounds.height() > 0) {
						bgPaint.setShader(new android.graphics.LinearGradient(
						0f, 0f, bounds.width(), bounds.height(),
						cStart, cEnd, android.graphics.Shader.TileMode.CLAMP
						));
					}
				}
				
				@Override
				public void draw(android.graphics.Canvas c) {
					float w = getBounds().width();
					float h = getBounds().height();
					if (w <= 0f || h <= 0f) return;
					
					c.drawRoundRect(rect, cornerRad, cornerRad, bgPaint);
					
					c.save();
					clipPath.reset();
					clipPath.addRoundRect(rect, cornerRad, cornerRad, android.graphics.Path.Direction.CW);
					c.clipPath(clipPath);
					
					if (variant == 0) {
						orbPaint.setColor(orbPrimary);
						c.drawCircle(w * 0.88f, h * 0.18f, Math.min(w, h) * 0.44f, orbPaint);
						orbPaint.setColor(orbSecondary);
						c.drawCircle(w * 0.65f, h * 0.05f, Math.min(w, h) * 0.28f, orbPaint);
					} else if (variant == 1) {
						orbPaint.setColor(orbPrimary);
						c.drawCircle(w * 0.92f, h * 0.82f, Math.min(w, h) * 0.48f, orbPaint);
						orbPaint.setColor(orbSecondary);
						c.drawCircle(w * 0.15f, h * 0.15f, Math.min(w, h) * 0.32f, orbPaint);
					} else {
						orbPaint.setColor(orbPrimary);
						c.drawCircle(w * 0.85f, h * 0.25f, Math.min(w, h) * 0.38f, orbPaint);
						orbPaint.setColor(orbSecondary);
						c.drawCircle(w * 0.22f, h * 0.88f, Math.min(w, h) * 0.34f, orbPaint);
					}
					c.restore();
					
					float inset = 0.5f * density;
					android.graphics.RectF strokeRect = new android.graphics.RectF(inset, inset, w - inset, h - inset);
					c.drawRoundRect(strokeRect, cornerRad, cornerRad, strokePaint);
				}
				
				@Override public void setAlpha(int alpha) {}
				@Override public void setColorFilter(android.graphics.ColorFilter cf) {}
				@Override public int getOpacity() { return android.graphics.PixelFormat.TRANSLUCENT; }
			}
			
			final java.util.function.BiConsumer<View, Float> attachSpringTouch = (target, pressedScale) -> {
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
						.scaleX(1.0f)
						.scaleY(1.0f)
						.setDuration(230L)
						.setInterpolator(new android.view.animation.OvershootInterpolator(1.6f))
						.start();
					}
					return false;
				});
			};
			
			if (containerRoot != null) {
				final int baseTop = containerRoot.getPaddingTop();
				final int baseBottom = (int) (148 * density);
				androidx.core.view.ViewCompat.setOnApplyWindowInsetsListener(containerRoot, (v, insets) -> {
					androidx.core.graphics.Insets bars = insets.getInsets(androidx.core.view.WindowInsetsCompat.Type.systemBars());
					v.setPadding(v.getPaddingLeft(), baseTop, v.getPaddingRight(), baseBottom + bars.bottom);
					return insets;
				});
				androidx.core.view.ViewCompat.requestApplyInsets(containerRoot);
			}
			
			final float bentoRadius = 22f * density;
			if (cardFavorites != null) {
				int favEndColor = androidx.core.graphics.ColorUtils.blendARGB(primaryColor, 0xFF090B10, 0.24f);
				int favOrb1 = androidx.core.graphics.ColorUtils.setAlphaComponent(onPrimaryColor, 30);
				int favOrb2 = androidx.core.graphics.ColorUtils.setAlphaComponent(onPrimaryColor, 18);
				int favStroke = androidx.core.graphics.ColorUtils.setAlphaComponent(onPrimaryColor, 40);
				cardFavorites.setBackground(new EditorialTileDrawable(
				primaryColor, favEndColor, 0, bentoRadius, favOrb1, favOrb2, favStroke));
				cardFavorites.setClipToOutline(true);
				cardFavorites.setOutlineProvider(new android.view.ViewOutlineProvider() {
					@Override
					public void getOutline(View view, android.graphics.Outline outline) {
						outline.setRoundRect(0, 0, view.getWidth(), view.getHeight(), bentoRadius);
					}
				});
				attachSpringTouch.accept(cardFavorites, 0.95f);
				cardFavorites.setOnClickListener(v -> {
					Intent intent = new Intent(ctx, MostActivity.class);
					ctx.startActivity(intent);
				});
			}
			
			if (cardDownloadManager != null) {
				int dlEndColor = androidx.core.graphics.ColorUtils.blendARGB(cardBgColor, primaryColor, 0.10f);
				int dlOrb1 = androidx.core.graphics.ColorUtils.setAlphaComponent(primaryColor, 26);
				int dlOrb2 = androidx.core.graphics.ColorUtils.setAlphaComponent(primaryColor, 14);
				cardDownloadManager.setBackground(new EditorialTileDrawable(
				cardBgColor, dlEndColor, 1, bentoRadius, dlOrb1, dlOrb2, strokeColor));
				cardDownloadManager.setClipToOutline(true);
				cardDownloadManager.setOutlineProvider(new android.view.ViewOutlineProvider() {
					@Override
					public void getOutline(View view, android.graphics.Outline outline) {
						outline.setRoundRect(0, 0, view.getWidth(), view.getHeight(), bentoRadius);
					}
				});
				attachSpringTouch.accept(cardDownloadManager, 0.95f);
				cardDownloadManager.setOnClickListener(v -> {
					Intent intent = new Intent(ctx, ShoeActivity.class);
					ctx.startActivity(intent);
				});
			}
			
			if (tvLocalSub != null || tvDownloadSub != null) {
				final android.content.Context appCtx = getContext().getApplicationContext();
				final android.os.Handler mainHandler = new android.os.Handler(android.os.Looper.getMainLooper());
				new Thread(() -> {
					int localCount = 0;
					boolean localCountLoaded = false;
					if (tvLocalSub != null) {
						try {
							java.util.ArrayList<java.util.HashMap<String, Object>> cachedSongs =
							nox.sound.pdv.MusicCache.getSongs(appCtx);
							localCount = cachedSongs != null ? cachedSongs.size() : 0;
							localCountLoaded = true;
						} catch (Exception ignored) {}
					}
					
					int downloadedCount = 0;
					if (tvDownloadSub != null) {
						String[] candidateClasses = new String[]{
							"nox.sound.pdv.OnlineMusicManager",
							"nox.sound.pdv.DownloadManager",
							"nox.sound.pdv.OfflineMusicManager",
							"nox.sound.pdv.DownloadTracker"
						};
						String[] candidateMethods = new String[]{
							"getDownloadedSongs",
							"getOfflineSongs",
							"getDownloads",
							"getDownloadedList"
						};
						for (String clsName : candidateClasses) {
							if (downloadedCount > 0) break;
							try {
								Class<?> cls = Class.forName(clsName);
								for (String mName : candidateMethods) {
									try {
										java.lang.reflect.Method m = cls.getMethod(mName, android.content.Context.class);
										Object res = m.invoke(null, appCtx);
										if (res instanceof java.util.Collection) {
											downloadedCount = ((java.util.Collection<?>) res).size();
											break;
										}
									} catch (NoSuchMethodException ignored) {}
								}
							} catch (Exception ignored) {}
						}
						
						if (downloadedCount == 0) {
							try {
								com.tencent.mmkv.MMKV cache = NoxVault.cache(appCtx);
								if (cache != null) {
									String[] keys = new String[]{"downloaded_songs", "offline_songs", "downloads_list", "nox_downloads"};
									for (String k : keys) {
										String raw = cache.decodeString(k, "");
										if (raw != null && raw.startsWith("[")) {
											int len = new org.json.JSONArray(raw).length();
											if (len > 0) {
												downloadedCount = len;
												break;
											}
										}
									}
								}
							} catch (Exception ignored) {}
						}
					}
					
					final int finalLocalCount = localCount;
					final boolean finalLocalLoaded = localCountLoaded;
					final int finalDlCount = downloadedCount;
					if (finalLocalLoaded || finalDlCount > 0) {
						mainHandler.post(() -> {
							if (isAdded() && !isDetached() && root.isAttachedToWindow()) {
								if (finalLocalLoaded && tvLocalSub != null) {
									tvLocalSub.setText(finalLocalCount + (finalLocalCount == 1 ? " track" : " tracks"));
								}
								if (finalDlCount > 0 && tvDownloadSub != null) {
									tvDownloadSub.setText(finalDlCount + (finalDlCount == 1 ? " offline track" : " offline tracks"));
								}
							}
						});
					}
				}).start();
			}
			
			// ==================== نظام تصميم الديالوجات الموحد مع Popup الثلاث نقاط ====================
			class PlaylistDialogUi {
				final boolean isLightTheme = androidx.core.graphics.ColorUtils.calculateLuminance(bgColor) > 0.5;
				final int dangerColor = 0xFFEF4444;
				final int surfaceHairline = isLightTheme
				? androidx.core.graphics.ColorUtils.setAlphaComponent(0xFF000000, 20)
				: androidx.core.graphics.ColorUtils.setAlphaComponent(0xFFFFFFFF, 22);
				final int accentBadgeBg = androidx.core.graphics.ColorUtils.setAlphaComponent(primaryColor, isLightTheme ? 28 : 38);
				final int neutralBadgeBg = androidx.core.graphics.ColorUtils.setAlphaComponent(titleTextColor, isLightTheme ? 16 : 20);
				final int dangerBadgeBg = androidx.core.graphics.ColorUtils.setAlphaComponent(dangerColor, isLightTheme ? 26 : 38);
				final int dangerTileBg = androidx.core.graphics.ColorUtils.setAlphaComponent(dangerColor, isLightTheme ? 22 : 34);
				final int dangerRipple = androidx.core.graphics.ColorUtils.setAlphaComponent(dangerColor, isLightTheme ? 36 : 48);
				final int floatFill = isLightTheme
				? androidx.core.graphics.ColorUtils.blendARGB(bgColor, 0xFFFFFFFF, 0.92f)
				: androidx.core.graphics.ColorUtils.blendARGB(bgColor, 0xFFFFFFFF, 0.11f);
				final int popupTileColor = isLightTheme
				? androidx.core.graphics.ColorUtils.blendARGB(floatFill, 0xFF000000, 0.045f)
				: androidx.core.graphics.ColorUtils.blendARGB(floatFill, 0xFFFFFFFF, 0.06f);
				final int popupRippleColor = androidx.core.graphics.ColorUtils.setAlphaComponent(titleTextColor, isLightTheme ? 24 : 30);
				final int onPrimaryRipple = androidx.core.graphics.ColorUtils.setAlphaComponent(onPrimaryColor, 46);
				
				final int shadowPad = (int) (10 * density);
				final int outerPad = (int) (6 * density);
				final int innerGap = (int) (4 * density);
				final int strokeW = Math.max(1, Math.round(0.9f * density));
				final int focusStrokeW = Math.max(1, Math.round(1.5f * density));
				final float cardRadius = 22f * density;
				final float tileOuterR = 16f * density;
				final float tileInnerR = 6f * density;
				
				final float[] headerRadii = {tileOuterR, tileOuterR, tileOuterR, tileOuterR, tileInnerR, tileInnerR, tileInnerR, tileInnerR};
				final float[] middleRadii = {tileInnerR, tileInnerR, tileInnerR, tileInnerR, tileInnerR, tileInnerR, tileInnerR, tileInnerR};
				final float[] bottomRadii = {tileInnerR, tileInnerR, tileInnerR, tileInnerR, tileOuterR, tileOuterR, tileOuterR, tileOuterR};
				final float[] leftBtnRadii = {tileInnerR, tileInnerR, tileInnerR, tileInnerR, tileInnerR, tileInnerR, tileOuterR, tileOuterR};
				final float[] rightBtnRadii = {tileInnerR, tileInnerR, tileInnerR, tileInnerR, tileOuterR, tileOuterR, tileInnerR, tileInnerR};
				
				android.graphics.drawable.Drawable makeTileDrawable(float[] radii, int fillCol, int borderCol, int borderW, int rippleCol) {
					android.graphics.drawable.GradientDrawable tileBg = new android.graphics.drawable.GradientDrawable();
					tileBg.setColor(fillCol);
					tileBg.setCornerRadii(radii);
					if (borderW > 0) tileBg.setStroke(borderW, borderCol);
					if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.LOLLIPOP) {
						android.graphics.drawable.GradientDrawable mask = new android.graphics.drawable.GradientDrawable();
						mask.setColor(0xFFFFFFFF);
						mask.setCornerRadii(radii);
						return new android.graphics.drawable.RippleDrawable(
						android.content.res.ColorStateList.valueOf(rippleCol), tileBg, mask
						);
					}
					return tileBg;
				}
				
				android.graphics.drawable.Drawable makeCircleDrawable(int fillCol, int borderCol, int borderW, int rippleCol) {
					android.graphics.drawable.GradientDrawable bg = new android.graphics.drawable.GradientDrawable();
					bg.setShape(android.graphics.drawable.GradientDrawable.OVAL);
					bg.setColor(fillCol);
					if (borderW > 0) bg.setStroke(borderW, borderCol);
					if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.LOLLIPOP) {
						android.graphics.drawable.GradientDrawable mask = new android.graphics.drawable.GradientDrawable();
						mask.setShape(android.graphics.drawable.GradientDrawable.OVAL);
						mask.setColor(0xFFFFFFFF);
						return new android.graphics.drawable.RippleDrawable(
						android.content.res.ColorStateList.valueOf(rippleCol), bg, mask
						);
					}
					return bg;
				}
				
				void attachTilePress(View target) {
					target.setOnTouchListener((v, event) -> {
						if (!v.isEnabled()) return false;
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
				}
				
				android.widget.LinearLayout createCardShell() {
					android.widget.LinearLayout card = new android.widget.LinearLayout(ctx);
					card.setOrientation(android.widget.LinearLayout.VERTICAL);
					card.setLayoutDirection(android.view.View.LAYOUT_DIRECTION_LTR);
					card.setPadding(outerPad, outerPad, outerPad, outerPad);
					
					android.graphics.drawable.GradientDrawable bg = new android.graphics.drawable.GradientDrawable();
					bg.setColor(floatFill);
					bg.setCornerRadius(cardRadius);
					bg.setStroke(strokeW, surfaceHairline);
					card.setBackground(bg);
					if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.LOLLIPOP) {
						card.setElevation(8f * density);
					}
					if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.P) {
						int shadowColor = androidx.core.graphics.ColorUtils.setAlphaComponent(0xFF000000, isLightTheme ? 42 : 130);
						card.setOutlineAmbientShadowColor(shadowColor);
						card.setOutlineSpotShadowColor(shadowColor);
					}
					return card;
				}
				
				android.widget.FrameLayout wrapCard(android.widget.LinearLayout card) {
					android.widget.FrameLayout wrapper = new android.widget.FrameLayout(ctx);
					wrapper.setPadding(shadowPad, shadowPad, shadowPad, shadowPad);
					wrapper.setClipChildren(false);
					wrapper.setClipToPadding(false);
					wrapper.addView(card, new android.widget.FrameLayout.LayoutParams(
					android.view.ViewGroup.LayoutParams.MATCH_PARENT,
					android.view.ViewGroup.LayoutParams.WRAP_CONTENT
					));
					return wrapper;
				}
				
				android.widget.LinearLayout createHeaderTile(
				String title,
				String subtitle,
				android.graphics.drawable.Drawable badgeIcon,
				int badgeBgColor,
				Runnable onClose
				) {
					android.widget.LinearLayout header = new android.widget.LinearLayout(ctx);
					header.setOrientation(android.widget.LinearLayout.HORIZONTAL);
					header.setGravity(android.view.Gravity.CENTER_VERTICAL);
					header.setPadding((int) (12 * density), (int) (12 * density), (int) (12 * density), (int) (12 * density));
					
					android.graphics.drawable.GradientDrawable headerBg = new android.graphics.drawable.GradientDrawable();
					headerBg.setColor(popupTileColor);
					headerBg.setCornerRadii(headerRadii);
					headerBg.setStroke(strokeW, surfaceHairline);
					header.setBackground(headerBg);
					
					android.widget.FrameLayout iconBadge = new android.widget.FrameLayout(ctx);
					android.graphics.drawable.GradientDrawable badgeDrawable = new android.graphics.drawable.GradientDrawable();
					badgeDrawable.setShape(android.graphics.drawable.GradientDrawable.OVAL);
					badgeDrawable.setColor(badgeBgColor);
					iconBadge.setBackground(badgeDrawable);
					
					ImageView ivIcon = new ImageView(ctx);
					ivIcon.setImageDrawable(badgeIcon);
					ivIcon.setScaleType(ImageView.ScaleType.FIT_CENTER);
					android.widget.FrameLayout.LayoutParams icLp =
					new android.widget.FrameLayout.LayoutParams((int) (20 * density), (int) (20 * density));
					icLp.gravity = android.view.Gravity.CENTER;
					iconBadge.addView(ivIcon, icLp);
					header.addView(iconBadge, new android.widget.LinearLayout.LayoutParams((int) (38 * density), (int) (38 * density)));
					
					android.widget.LinearLayout textCol = new android.widget.LinearLayout(ctx);
					textCol.setOrientation(android.widget.LinearLayout.VERTICAL);
					android.widget.LinearLayout.LayoutParams textLp =
					new android.widget.LinearLayout.LayoutParams(0, android.widget.LinearLayout.LayoutParams.WRAP_CONTENT, 1.0f);
					textLp.setMarginStart((int) (12 * density));
					textLp.setMarginEnd((int) (8 * density));
					textCol.setLayoutParams(textLp);
					
					TextView tvTitle = new TextView(ctx);
					tvTitle.setText(title);
					tvTitle.setTextSize(16f);
					tvTitle.setTypeface(tfBold);
					tvTitle.setTextColor(titleTextColor);
					tvTitle.setMaxLines(1);
					tvTitle.setEllipsize(android.text.TextUtils.TruncateAt.END);
					textCol.addView(tvTitle);
					
					if (subtitle != null && !subtitle.isEmpty()) {
						TextView tvSub = new TextView(ctx);
						tvSub.setText(subtitle);
						tvSub.setTextSize(12f);
						tvSub.setTypeface(tfRegular);
						tvSub.setTextColor(subtitleTextColor);
						tvSub.setMaxLines(1);
						tvSub.setEllipsize(android.text.TextUtils.TruncateAt.END);
						android.widget.LinearLayout.LayoutParams subLp = new android.widget.LinearLayout.LayoutParams(
						android.widget.LinearLayout.LayoutParams.MATCH_PARENT, android.widget.LinearLayout.LayoutParams.WRAP_CONTENT);
						subLp.topMargin = (int) (1 * density);
						textCol.addView(tvSub, subLp);
					}
					header.addView(textCol);
					
					android.widget.FrameLayout btnClose = new android.widget.FrameLayout(ctx);
					btnClose.setClickable(true);
					btnClose.setFocusable(true);
					btnClose.setBackground(makeCircleDrawable(neutralBadgeBg, surfaceHairline, strokeW, popupRippleColor));
					attachTilePress(btnClose);
					
					ImageView ivClose = new ImageView(ctx);
					ivClose.setImageDrawable(new CloseIconDrawable(titleTextColor));
					ivClose.setScaleType(ImageView.ScaleType.FIT_CENTER);
					android.widget.FrameLayout.LayoutParams closeIcLp =
					new android.widget.FrameLayout.LayoutParams((int) (18 * density), (int) (18 * density));
					closeIcLp.gravity = android.view.Gravity.CENTER;
					btnClose.addView(ivClose, closeIcLp);
					btnClose.setOnClickListener(v -> {
						if (onClose != null) onClose.run();
					});
					header.addView(btnClose, new android.widget.LinearLayout.LayoutParams((int) (34 * density), (int) (34 * density)));
					return header;
				}
				
				void animateShow(View card) {
					card.setScaleX(0.92f);
					card.setScaleY(0.92f);
					card.setAlpha(0f);
					card.animate()
					.scaleX(1f)
					.scaleY(1f)
					.alpha(1f)
					.setDuration(180L)
					.setInterpolator(new androidx.interpolator.view.animation.FastOutSlowInInterpolator())
					.start();
				}
			}
			final PlaylistDialogUi dlgUi = new PlaylistDialogUi();
			
			final java.util.function.BiConsumer<androidx.appcompat.app.AlertDialog, Boolean> applyAdaptiveDialogWindow =
			(dialog, withKeyboard) -> {
				if (dialog == null || dialog.getWindow() == null) return;
				android.view.Window win = dialog.getWindow();
				win.setBackgroundDrawable(new android.graphics.drawable.ColorDrawable(android.graphics.Color.TRANSPARENT));
				win.getDecorView().setPadding(0, 0, 0, 0);
				win.setGravity(android.view.Gravity.CENTER);
				int screenWidth = ctx.getResources().getDisplayMetrics().widthPixels;
				int maxDialogWidth = (int) (390 * density);
				int adaptiveWidth = Math.min((int) (screenWidth * 0.88f), maxDialogWidth);
				int totalWidth = Math.min(screenWidth, adaptiveWidth + dlgUi.shadowPad * 2);
				win.setLayout(totalWidth, android.view.ViewGroup.LayoutParams.WRAP_CONTENT);
				if (withKeyboard) {
					win.setSoftInputMode(android.view.WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE
					| android.view.WindowManager.LayoutParams.SOFT_INPUT_STATE_VISIBLE);
				}
			};
			
			final java.util.function.BiConsumer<String, String> renamePlaylistSafely = (oldName, newName) -> {
				if (oldName == null || newName == null || newName.trim().isEmpty() || oldName.equals(newName)) return;
				String cleanNew = newName.trim();
				
				try {
					java.lang.reflect.Method m = PlaylistManager.class.getMethod(
					"renamePlaylist", android.content.Context.class, String.class, String.class);
					m.invoke(null, ctx, oldName, cleanNew);
					return;
				} catch (Exception ignored) {}
				
				ArrayList<HashMap<String, Object>> existingSongs = PlaylistManager.getPlaylistSongs(ctx, oldName);
				PlaylistManager.createPlaylist(ctx, cleanNew);
				
				if (existingSongs != null && !existingSongs.isEmpty()) {
					boolean migrated = false;
					try {
						java.lang.reflect.Method saveM = PlaylistManager.class.getMethod(
						"savePlaylistSongs", android.content.Context.class, String.class, ArrayList.class);
						saveM.invoke(null, ctx, cleanNew, existingSongs);
						migrated = true;
					} catch (Exception ignored) {}
					
					if (!migrated) {
						try {
							java.lang.reflect.Method addM = PlaylistManager.class.getMethod(
							"addSongToPlaylist", android.content.Context.class, String.class, HashMap.class);
							for (HashMap<String, Object> s : existingSongs) {
								addM.invoke(null, ctx, cleanNew, s);
							}
							migrated = true;
						} catch (Exception ignored) {}
					}
					
					if (!migrated) {
						try {
							java.lang.reflect.Method addM2 = PlaylistManager.class.getMethod(
							"addToPlaylist", android.content.Context.class, String.class, HashMap.class);
							for (HashMap<String, Object> s : existingSongs) {
								addM2.invoke(null, ctx, cleanNew, s);
							}
						} catch (Exception ignored) {}
					}
				}
				
				PlaylistManager.deletePlaylist(ctx, oldName);
			};
			
			final Runnable[] renderPlaylistsRef = new Runnable[1];
			
			final Runnable openCreatePlaylistDialog = () -> {
				final androidx.appcompat.app.AlertDialog[] dialogHolder = new androidx.appcompat.app.AlertDialog[1];
				final android.widget.LinearLayout dialogCard = dlgUi.createCardShell();
				
				android.graphics.drawable.Drawable addIcon = androidx.core.content.ContextCompat.getDrawable(ctx, R.drawable.ic_add);
				if (addIcon != null) {
					addIcon = androidx.core.graphics.drawable.DrawableCompat.wrap(addIcon.mutate());
					androidx.core.graphics.drawable.DrawableCompat.setTint(addIcon, primaryColor);
				}
				
				dialogCard.addView(dlgUi.createHeaderTile(
				"New Playlist",
				"Enter a name for your playlist",
				addIcon,
				dlgUi.accentBadgeBg,
				() -> { if (dialogHolder[0] != null) dialogHolder[0].dismiss(); }
				));
				
				final EditText inputName = new EditText(ctx);
				inputName.setHint("Playlist Name");
				inputName.setHintTextColor(subtitleTextColor);
				inputName.setTextColor(titleTextColor);
				inputName.setTextSize(14.5f);
				inputName.setTypeface(tfRegular);
				inputName.setSingleLine(true);
				inputName.setGravity(android.view.Gravity.CENTER_VERTICAL);
				inputName.setMinHeight((int) (50 * density));
				inputName.setImeOptions(android.view.inputmethod.EditorInfo.IME_ACTION_DONE);
				inputName.setPadding((int) (16 * density), (int) (12 * density), (int) (16 * density), (int) (12 * density));
				
				final android.graphics.drawable.GradientDrawable inputBg = new android.graphics.drawable.GradientDrawable();
				inputBg.setColor(dlgUi.popupTileColor);
				inputBg.setCornerRadii(dlgUi.middleRadii);
				inputBg.setStroke(dlgUi.focusStrokeW, primaryColor);
				inputName.setBackground(inputBg);
				
				inputName.setOnFocusChangeListener((v, hasFocus) -> {
					inputBg.setStroke(hasFocus ? dlgUi.focusStrokeW : dlgUi.strokeW,
					hasFocus ? primaryColor : dlgUi.surfaceHairline);
					v.invalidate();
				});
				
				android.widget.LinearLayout.LayoutParams inputLp = new android.widget.LinearLayout.LayoutParams(
				android.widget.LinearLayout.LayoutParams.MATCH_PARENT, android.widget.LinearLayout.LayoutParams.WRAP_CONTENT);
				inputLp.topMargin = dlgUi.innerGap;
				inputName.setLayoutParams(inputLp);
				dialogCard.addView(inputName);
				
				android.widget.LinearLayout bottomButtonsLayout = new android.widget.LinearLayout(ctx);
				bottomButtonsLayout.setOrientation(android.widget.LinearLayout.HORIZONTAL);
				android.widget.LinearLayout.LayoutParams rowLp = new android.widget.LinearLayout.LayoutParams(
				android.widget.LinearLayout.LayoutParams.MATCH_PARENT, android.widget.LinearLayout.LayoutParams.WRAP_CONTENT);
				rowLp.topMargin = dlgUi.innerGap;
				bottomButtonsLayout.setLayoutParams(rowLp);
				
				TextView btnCancelDialog = new TextView(ctx);
				btnCancelDialog.setText("Cancel");
				btnCancelDialog.setTextSize(14f);
				btnCancelDialog.setTypeface(tfBold);
				btnCancelDialog.setTextColor(titleTextColor);
				btnCancelDialog.setSingleLine(true);
				btnCancelDialog.setGravity(android.view.Gravity.CENTER);
				btnCancelDialog.setClickable(true);
				btnCancelDialog.setFocusable(true);
				btnCancelDialog.setBackground(dlgUi.makeTileDrawable(
				dlgUi.leftBtnRadii, dlgUi.popupTileColor, dlgUi.surfaceHairline, dlgUi.strokeW, dlgUi.popupRippleColor));
				dlgUi.attachTilePress(btnCancelDialog);
				android.widget.LinearLayout.LayoutParams cancelLp =
				new android.widget.LinearLayout.LayoutParams(0, (int) (46 * density), 1.0f);
				cancelLp.setMarginEnd(dlgUi.innerGap);
				btnCancelDialog.setLayoutParams(cancelLp);
				
				final TextView btnCreateDialog = new TextView(ctx);
				btnCreateDialog.setText("Create");
				btnCreateDialog.setTextSize(14f);
				btnCreateDialog.setTypeface(tfBold);
				btnCreateDialog.setTextColor(onPrimaryColor);
				btnCreateDialog.setSingleLine(true);
				btnCreateDialog.setGravity(android.view.Gravity.CENTER);
				btnCreateDialog.setClickable(true);
				btnCreateDialog.setFocusable(true);
				btnCreateDialog.setAlpha(0.45f);
				btnCreateDialog.setEnabled(false);
				btnCreateDialog.setBackground(dlgUi.makeTileDrawable(
				dlgUi.rightBtnRadii, primaryColor, 0, 0, dlgUi.onPrimaryRipple));
				dlgUi.attachTilePress(btnCreateDialog);
				btnCreateDialog.setLayoutParams(new android.widget.LinearLayout.LayoutParams(0, (int) (46 * density), 1.0f));
				
				inputName.addTextChangedListener(new android.text.TextWatcher() {
					@Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
					@Override public void afterTextChanged(android.text.Editable s) {}
					@Override
					public void onTextChanged(CharSequence s, int start, int before, int count) {
						boolean valid = s != null && !s.toString().trim().isEmpty();
						btnCreateDialog.setEnabled(valid);
						btnCreateDialog.animate().alpha(valid ? 1.0f : 0.45f).setDuration(140L).start();
					}
				});
				
				final androidx.appcompat.app.AlertDialog createDialog =
				new com.google.android.material.dialog.MaterialAlertDialogBuilder(ctx)
				.setView(dlgUi.wrapCard(dialogCard))
				.create();
				createDialog.setCanceledOnTouchOutside(true);
				dialogHolder[0] = createDialog;
				
				final Runnable submitCreate = () -> {
					String name = inputName.getText().toString().trim();
					if (!name.isEmpty()) {
						PlaylistManager.createPlaylist(ctx, name);
						if (renderPlaylistsRef[0] != null) {
							renderPlaylistsRef[0].run();
						}
						createDialog.dismiss();
					}
				};
				
				inputName.setOnEditorActionListener((v, actionId, event) -> {
					if (actionId == android.view.inputmethod.EditorInfo.IME_ACTION_DONE) {
						submitCreate.run();
						return true;
					}
					return false;
				});
				
				bottomButtonsLayout.addView(btnCancelDialog);
				bottomButtonsLayout.addView(btnCreateDialog);
				dialogCard.addView(bottomButtonsLayout);
				
				btnCancelDialog.setOnClickListener(v1 -> createDialog.dismiss());
				btnCreateDialog.setOnClickListener(v12 -> submitCreate.run());
				
				createDialog.show();
				applyAdaptiveDialogWindow.accept(createDialog, true);
				dlgUi.animateShow(dialogCard);
				inputName.requestFocus();
			};
			
			final java.util.function.Consumer<String> openRenamePlaylistDialog = (currentName) -> {
				final androidx.appcompat.app.AlertDialog[] dialogHolder = new androidx.appcompat.app.AlertDialog[1];
				final android.widget.LinearLayout dialogCard = dlgUi.createCardShell();
				
				dialogCard.addView(dlgUi.createHeaderTile(
				"Rename Playlist",
				"Current: " + currentName,
				new EditIconDrawable(primaryColor),
				dlgUi.accentBadgeBg,
				() -> { if (dialogHolder[0] != null) dialogHolder[0].dismiss(); }
				));
				
				final EditText etRename = new EditText(ctx);
				etRename.setText(currentName);
				etRename.setSelection(currentName.length());
				etRename.setHint("Playlist Name");
				etRename.setHintTextColor(subtitleTextColor);
				etRename.setTextColor(titleTextColor);
				etRename.setTextSize(14.5f);
				etRename.setTypeface(tfRegular);
				etRename.setSingleLine(true);
				etRename.setGravity(android.view.Gravity.CENTER_VERTICAL);
				etRename.setMinHeight((int) (50 * density));
				etRename.setImeOptions(android.view.inputmethod.EditorInfo.IME_ACTION_DONE);
				etRename.setPadding((int) (16 * density), (int) (12 * density), (int) (16 * density), (int) (12 * density));
				
				final android.graphics.drawable.GradientDrawable rInputBg = new android.graphics.drawable.GradientDrawable();
				rInputBg.setColor(dlgUi.popupTileColor);
				rInputBg.setCornerRadii(dlgUi.middleRadii);
				rInputBg.setStroke(dlgUi.focusStrokeW, primaryColor);
				etRename.setBackground(rInputBg);
				
				etRename.setOnFocusChangeListener((v, hasFocus) -> {
					rInputBg.setStroke(hasFocus ? dlgUi.focusStrokeW : dlgUi.strokeW,
					hasFocus ? primaryColor : dlgUi.surfaceHairline);
					v.invalidate();
				});
				
				android.widget.LinearLayout.LayoutParams rInputLp = new android.widget.LinearLayout.LayoutParams(
				android.widget.LinearLayout.LayoutParams.MATCH_PARENT, android.widget.LinearLayout.LayoutParams.WRAP_CONTENT);
				rInputLp.topMargin = dlgUi.innerGap;
				etRename.setLayoutParams(rInputLp);
				dialogCard.addView(etRename);
				
				android.widget.LinearLayout btnRow = new android.widget.LinearLayout(ctx);
				btnRow.setOrientation(android.widget.LinearLayout.HORIZONTAL);
				android.widget.LinearLayout.LayoutParams rowLp = new android.widget.LinearLayout.LayoutParams(
				android.widget.LinearLayout.LayoutParams.MATCH_PARENT, android.widget.LinearLayout.LayoutParams.WRAP_CONTENT);
				rowLp.topMargin = dlgUi.innerGap;
				btnRow.setLayoutParams(rowLp);
				
				TextView btnCancel = new TextView(ctx);
				btnCancel.setText("Cancel");
				btnCancel.setTextSize(14f);
				btnCancel.setTypeface(tfBold);
				btnCancel.setTextColor(titleTextColor);
				btnCancel.setSingleLine(true);
				btnCancel.setGravity(android.view.Gravity.CENTER);
				btnCancel.setClickable(true);
				btnCancel.setFocusable(true);
				btnCancel.setBackground(dlgUi.makeTileDrawable(
				dlgUi.leftBtnRadii, dlgUi.popupTileColor, dlgUi.surfaceHairline, dlgUi.strokeW, dlgUi.popupRippleColor));
				dlgUi.attachTilePress(btnCancel);
				android.widget.LinearLayout.LayoutParams cancelLp =
				new android.widget.LinearLayout.LayoutParams(0, (int) (46 * density), 1.0f);
				cancelLp.setMarginEnd(dlgUi.innerGap);
				btnCancel.setLayoutParams(cancelLp);
				
				final TextView btnSave = new TextView(ctx);
				boolean initValid = !currentName.trim().isEmpty();
				btnSave.setText("Save");
				btnSave.setTextSize(14f);
				btnSave.setTypeface(tfBold);
				btnSave.setTextColor(onPrimaryColor);
				btnSave.setSingleLine(true);
				btnSave.setGravity(android.view.Gravity.CENTER);
				btnSave.setClickable(true);
				btnSave.setFocusable(true);
				btnSave.setEnabled(initValid);
				btnSave.setAlpha(initValid ? 1.0f : 0.45f);
				btnSave.setBackground(dlgUi.makeTileDrawable(
				dlgUi.rightBtnRadii, primaryColor, 0, 0, dlgUi.onPrimaryRipple));
				dlgUi.attachTilePress(btnSave);
				btnSave.setLayoutParams(new android.widget.LinearLayout.LayoutParams(0, (int) (46 * density), 1.0f));
				
				etRename.addTextChangedListener(new android.text.TextWatcher() {
					@Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
					@Override public void afterTextChanged(android.text.Editable s) {}
					@Override
					public void onTextChanged(CharSequence s, int start, int before, int count) {
						boolean valid = s != null && !s.toString().trim().isEmpty();
						btnSave.setEnabled(valid);
						btnSave.animate().alpha(valid ? 1.0f : 0.45f).setDuration(140L).start();
					}
				});
				
				final androidx.appcompat.app.AlertDialog renameDialog =
				new com.google.android.material.dialog.MaterialAlertDialogBuilder(ctx)
				.setView(dlgUi.wrapCard(dialogCard))
				.create();
				renameDialog.setCanceledOnTouchOutside(true);
				dialogHolder[0] = renameDialog;
				
				final Runnable submitRename = () -> {
					String newName = etRename.getText().toString().trim();
					if (!newName.isEmpty()) {
						if (!newName.equals(currentName)) {
							renamePlaylistSafely.accept(currentName, newName);
							if (renderPlaylistsRef[0] != null) renderPlaylistsRef[0].run();
						}
						renameDialog.dismiss();
					}
				};
				
				etRename.setOnEditorActionListener((v, actionId, event) -> {
					if (actionId == android.view.inputmethod.EditorInfo.IME_ACTION_DONE) {
						submitRename.run();
						return true;
					}
					return false;
				});
				
				btnRow.addView(btnCancel);
				btnRow.addView(btnSave);
				dialogCard.addView(btnRow);
				
				btnCancel.setOnClickListener(v -> renameDialog.dismiss());
				btnSave.setOnClickListener(v -> submitRename.run());
				
				renameDialog.show();
				applyAdaptiveDialogWindow.accept(renameDialog, true);
				dlgUi.animateShow(dialogCard);
				etRename.requestFocus();
			};
			
			final java.util.function.BiConsumer<String, ArrayList<HashMap<String, Object>>> openPlaylistOptionsDialog =
			(playlistName, pSongs) -> {
				final androidx.appcompat.app.AlertDialog[] dialogHolder = new androidx.appcompat.app.AlertDialog[1];
				final android.widget.LinearLayout dialogCard = dlgUi.createCardShell();
				
				int songCount = pSongs != null ? pSongs.size() : 0;
				dialogCard.addView(dlgUi.createHeaderTile(
				playlistName,
				songCount + (songCount == 1 ? " Track" : " Tracks"),
				new PlaylistIconDrawable(primaryColor),
				dlgUi.accentBadgeBg,
				() -> { if (dialogHolder[0] != null) dialogHolder[0].dismiss(); }
				));
				
				final androidx.appcompat.app.AlertDialog optionsDialog =
				new com.google.android.material.dialog.MaterialAlertDialogBuilder(ctx)
				.setView(dlgUi.wrapCard(dialogCard))
				.create();
				optionsDialog.setCanceledOnTouchOutside(true);
				dialogHolder[0] = optionsDialog;
				
				final java.util.function.BiFunction<String, Integer, android.widget.LinearLayout> buildActionTile = (label, txtColor) -> {
					android.widget.LinearLayout row = new android.widget.LinearLayout(ctx);
					row.setOrientation(android.widget.LinearLayout.HORIZONTAL);
					row.setGravity(android.view.Gravity.CENTER_VERTICAL);
					row.setClickable(true);
					row.setFocusable(true);
					row.setPadding((int) (12 * density), (int) (10 * density), (int) (16 * density), (int) (10 * density));
					android.widget.LinearLayout.LayoutParams rLp = new android.widget.LinearLayout.LayoutParams(
					android.widget.LinearLayout.LayoutParams.MATCH_PARENT, android.widget.LinearLayout.LayoutParams.WRAP_CONTENT);
					rLp.topMargin = dlgUi.innerGap;
					row.setLayoutParams(rLp);
					dlgUi.attachTilePress(row);
					
					android.widget.FrameLayout iconBadge = new android.widget.FrameLayout(ctx);
					row.addView(iconBadge, new android.widget.LinearLayout.LayoutParams((int) (34 * density), (int) (34 * density)));
					
					TextView tvOpt = new TextView(ctx);
					tvOpt.setText(label);
					tvOpt.setTextColor(txtColor);
					tvOpt.setTextSize(14f);
					tvOpt.setTypeface(tfBold);
					tvOpt.setSingleLine(true);
					tvOpt.setEllipsize(android.text.TextUtils.TruncateAt.END);
					android.widget.LinearLayout.LayoutParams lblLp = new android.widget.LinearLayout.LayoutParams(
					0, android.widget.LinearLayout.LayoutParams.WRAP_CONTENT, 1.0f);
					lblLp.setMarginStart((int) (12 * density));
					row.addView(tvOpt, lblLp);
					return row;
				};
				
				if (songCount > 0) {
					android.widget.LinearLayout rowPlay = buildActionTile.apply("Play Playlist", titleTextColor);
					rowPlay.setBackground(dlgUi.makeTileDrawable(
					dlgUi.middleRadii, dlgUi.popupTileColor, dlgUi.surfaceHairline, dlgUi.strokeW, dlgUi.popupRippleColor));
					android.widget.FrameLayout playBadge = (android.widget.FrameLayout) rowPlay.getChildAt(0);
					android.graphics.drawable.GradientDrawable playBadgeBg = new android.graphics.drawable.GradientDrawable();
					playBadgeBg.setShape(android.graphics.drawable.GradientDrawable.OVAL);
					playBadgeBg.setColor(dlgUi.accentBadgeBg);
					playBadge.setBackground(playBadgeBg);
					ImageView ivPlay = new ImageView(ctx);
					ivPlay.setImageDrawable(new PlayNowIconDrawable(primaryColor));
					ivPlay.setScaleType(ImageView.ScaleType.FIT_CENTER);
					android.widget.FrameLayout.LayoutParams playIcLp =
					new android.widget.FrameLayout.LayoutParams((int) (18 * density), (int) (18 * density));
					playIcLp.gravity = android.view.Gravity.CENTER;
					playBadge.addView(ivPlay, playIcLp);
					
					rowPlay.setOnClickListener(v -> {
						optionsDialog.dismiss();
						MusicService.songList = new ArrayList<>(pSongs);
						MusicService.currentIndex = 0;
						Intent playIntent = new Intent(ctx, MusicService.class);
						playIntent.setAction("ACTION_PLAY");
						playIntent.putExtra("index", 0);
						androidx.core.content.ContextCompat.startForegroundService(ctx, playIntent);
					});
					dialogCard.addView(rowPlay);
				}
				
				android.widget.LinearLayout rowRename = buildActionTile.apply("Rename Playlist", titleTextColor);
				rowRename.setBackground(dlgUi.makeTileDrawable(
				dlgUi.middleRadii, dlgUi.popupTileColor, dlgUi.surfaceHairline, dlgUi.strokeW, dlgUi.popupRippleColor));
				android.widget.FrameLayout renameBadge = (android.widget.FrameLayout) rowRename.getChildAt(0);
				android.graphics.drawable.GradientDrawable renameBadgeBg = new android.graphics.drawable.GradientDrawable();
				renameBadgeBg.setShape(android.graphics.drawable.GradientDrawable.OVAL);
				renameBadgeBg.setColor(dlgUi.neutralBadgeBg);
				renameBadge.setBackground(renameBadgeBg);
				ImageView ivRename = new ImageView(ctx);
				ivRename.setImageDrawable(new EditIconDrawable(titleTextColor));
				ivRename.setScaleType(ImageView.ScaleType.FIT_CENTER);
				android.widget.FrameLayout.LayoutParams renameIcLp =
				new android.widget.FrameLayout.LayoutParams((int) (18 * density), (int) (18 * density));
				renameIcLp.gravity = android.view.Gravity.CENTER;
				renameBadge.addView(ivRename, renameIcLp);
				
				rowRename.setOnClickListener(v -> {
					optionsDialog.dismiss();
					openRenamePlaylistDialog.accept(playlistName);
				});
				dialogCard.addView(rowRename);
				
				final boolean[] deleteArmed = {false};
				final android.widget.LinearLayout rowDelete = buildActionTile.apply("Delete Playlist", dlgUi.dangerColor);
				rowDelete.setBackground(dlgUi.makeTileDrawable(
				dlgUi.bottomRadii, dlgUi.popupTileColor, dlgUi.surfaceHairline, dlgUi.strokeW, dlgUi.dangerRipple));
				final android.widget.FrameLayout delBadge = (android.widget.FrameLayout) rowDelete.getChildAt(0);
				final android.graphics.drawable.GradientDrawable delBadgeBg = new android.graphics.drawable.GradientDrawable();
				delBadgeBg.setShape(android.graphics.drawable.GradientDrawable.OVAL);
				delBadgeBg.setColor(dlgUi.dangerBadgeBg);
				delBadge.setBackground(delBadgeBg);
				ImageView ivDel = new ImageView(ctx);
				ivDel.setImageDrawable(new TrashIconDrawable(dlgUi.dangerColor));
				ivDel.setScaleType(ImageView.ScaleType.FIT_CENTER);
				android.widget.FrameLayout.LayoutParams delIcLp =
				new android.widget.FrameLayout.LayoutParams((int) (18 * density), (int) (18 * density));
				delIcLp.gravity = android.view.Gravity.CENTER;
				delBadge.addView(ivDel, delIcLp);
				final TextView tvDelete = (TextView) rowDelete.getChildAt(1);
				
				rowDelete.setOnClickListener(v -> {
					if (!deleteArmed[0]) {
						deleteArmed[0] = true;
						tvDelete.setText("Confirm Delete \"" + playlistName + "\"");
						delBadgeBg.setColor(androidx.core.graphics.ColorUtils.setAlphaComponent(
						dlgUi.dangerColor, dlgUi.isLightTheme ? 42 : 56));
						rowDelete.setBackground(dlgUi.makeTileDrawable(
						dlgUi.bottomRadii,
						dlgUi.dangerTileBg,
						dlgUi.dangerColor,
						Math.max(1, Math.round(1.2f * density)),
						dlgUi.dangerRipple
						));
					} else {
						PlaylistManager.deletePlaylist(ctx, playlistName);
						optionsDialog.dismiss();
						if (renderPlaylistsRef[0] != null) {
							renderPlaylistsRef[0].run();
						}
					}
				});
				dialogCard.addView(rowDelete);
				
				optionsDialog.show();
				applyAdaptiveDialogWindow.accept(optionsDialog, false);
				dlgUi.animateShow(dialogCard);
			};
			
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
			
			final Runnable renderPlaylists = () -> {
				if (containerPlaylists == null || !isAdded() || !root.isAttachedToWindow()) return;
				
				ArrayList<HashMap<String, Object>> rawPlaylists = PlaylistManager.getPlaylistsListMap(ctx);
				containerPlaylists.removeAllViews();
				playlist.clear();
				
				int totalLists = rawPlaylists != null ? rawPlaylists.size() : 0;
				if (tvPlaylistsBadge != null) {
					tvPlaylistsBadge.setText(totalLists + (totalLists == 1 ? " List" : " Lists"));
				}
				
				final int cardSize = (int) (152 * density);
				final int cardMarginEnd = (int) (12 * density);
				final float cardRadius = 22 * density;
				
				if (rawPlaylists != null) {
					for (int pIdx = 0; pIdx < rawPlaylists.size(); pIdx++) {
						HashMap<String, Object> pMap = rawPlaylists.get(pIdx);
						if (pMap == null) continue;
						final String name = pMap.containsKey("name") && pMap.get("name") != null ? pMap.get("name").toString() : "";
						final String count = pMap.containsKey("count") && pMap.get("count") != null ? pMap.get("count").toString() : "0";
						final ArrayList<HashMap<String, Object>> pSongs = PlaylistManager.getPlaylistSongs(ctx, name);
						
						final ArrayList<String> coverUrls = new ArrayList<>();
						final ArrayList<Long> coverAlbumIds = new ArrayList<>();
						final java.util.HashSet<String> seenCoverKeys = new java.util.HashSet<>();
						long latestAlbumId = -1L;
						
						if (pSongs != null && !pSongs.isEmpty()) {
							for (int i = pSongs.size() - 1; i >= 0; i--) {
								HashMap<String, Object> s = pSongs.get(i);
								if (s == null) continue;
								
								String artUrl = "";
								if (s.get("artwork_url") != null) artUrl = s.get("artwork_url").toString().trim();
								else if (s.get("artwork") != null) artUrl = s.get("artwork").toString().trim();
								
								long aid = -1L;
								if (s.get("album_id") != null) {
									try { aid = Long.parseLong(s.get("album_id").toString()); } catch (Exception ignored) {}
								} else if (s.get("albumId") != null) {
									try { aid = Long.parseLong(s.get("albumId").toString()); } catch (Exception ignored) {}
								}
								if (latestAlbumId <= 0 && aid > 0) latestAlbumId = aid;
								
								if (artUrl.startsWith("http")) {
									String key = "url:" + artUrl;
									if (seenCoverKeys.add(key) && coverUrls.size() < 4) {
										coverUrls.add(artUrl);
										coverAlbumIds.add(-1L);
									}
								} else if (aid > 0) {
									String key = "id:" + aid;
									if (seenCoverKeys.add(key) && coverUrls.size() < 4) {
										coverUrls.add("");
										coverAlbumIds.add(aid);
									}
								}
							}
						}
						
						if (latestAlbumId <= 0 && pMap.containsKey("last_album_id") && pMap.get("last_album_id") != null) {
							try { latestAlbumId = Long.parseLong(pMap.get("last_album_id").toString()); } catch (Exception ignored) {}
						}
						pMap.put("lastAlbumId", latestAlbumId);
						playlist.add(pMap);
						
						android.widget.FrameLayout squareCard = new android.widget.FrameLayout(ctx);
						android.widget.LinearLayout.LayoutParams cardLp =
						new android.widget.LinearLayout.LayoutParams(cardSize, cardSize);
						cardLp.setMarginEnd(cardMarginEnd);
						squareCard.setLayoutParams(cardLp);
						squareCard.setBackgroundResource(R.drawable.bg_lumina_card);
						squareCard.setClipToOutline(true);
						squareCard.setOutlineProvider(new android.view.ViewOutlineProvider() {
							@Override
							public void getOutline(View view, android.graphics.Outline outline) {
								outline.setRoundRect(0, 0, view.getWidth(), view.getHeight(), cardRadius);
							}
						});
						squareCard.setClickable(true);
						squareCard.setFocusable(true);
						attachSpringTouch.accept(squareCard, 0.96f);
						
						int gradIndex = Math.abs(name.hashCode() + pIdx * 3) % discoveryPalettes.length;
						final int[] palettePair = discoveryPalettes[gradIndex];
						
						if (coverUrls.size() >= 4) {
							android.widget.LinearLayout collageRoot = new android.widget.LinearLayout(ctx);
							collageRoot.setOrientation(android.widget.LinearLayout.VERTICAL);
							collageRoot.setLayoutParams(new android.widget.FrameLayout.LayoutParams(
							android.widget.FrameLayout.LayoutParams.MATCH_PARENT,
							android.widget.FrameLayout.LayoutParams.MATCH_PARENT));
							
							int innerGap = Math.max(1, (int) (1.5f * density));
							for (int r = 0; r < 2; r++) {
								android.widget.LinearLayout collageRow = new android.widget.LinearLayout(ctx);
								collageRow.setOrientation(android.widget.LinearLayout.HORIZONTAL);
								android.widget.LinearLayout.LayoutParams crLp = new android.widget.LinearLayout.LayoutParams(
								android.widget.LinearLayout.LayoutParams.MATCH_PARENT, 0, 1.0f);
								if (r == 0) crLp.bottomMargin = innerGap;
								collageRow.setLayoutParams(crLp);
								
								for (int c = 0; c < 2; c++) {
									int idx = r * 2 + c;
									ImageView cellImg = new ImageView(ctx);
									android.widget.LinearLayout.LayoutParams cellLp = new android.widget.LinearLayout.LayoutParams(
									0, android.widget.LinearLayout.LayoutParams.MATCH_PARENT, 1.0f);
									if (c == 0) cellLp.setMarginEnd(innerGap);
									cellImg.setLayoutParams(cellLp);
									cellImg.setScaleType(ImageView.ScaleType.CENTER_CROP);
									
									String u = coverUrls.get(idx);
									long a = coverAlbumIds.get(idx);
									if (!u.isEmpty()) {
										ImageLoader.loadOnlineAlbumArt(ctx, u, cellImg, R.drawable.default_music_image);
									} else if (a > 0) {
										ImageLoader.loadAlbumArt(ctx, a, cellImg, R.drawable.default_music_image);
									}
									collageRow.addView(cellImg);
								}
								collageRoot.addView(collageRow);
							}
							squareCard.addView(collageRoot);
						} else if (!coverUrls.isEmpty()) {
							ImageView imgCover = new ImageView(ctx);
							imgCover.setLayoutParams(new android.widget.FrameLayout.LayoutParams(
							android.widget.FrameLayout.LayoutParams.MATCH_PARENT,
							android.widget.FrameLayout.LayoutParams.MATCH_PARENT));
							imgCover.setScaleType(ImageView.ScaleType.CENTER_CROP);
							String u = coverUrls.get(0);
							long a = coverAlbumIds.get(0);
							if (!u.isEmpty()) {
								ImageLoader.loadOnlineAlbumArt(ctx, u, imgCover, R.drawable.default_music_image);
							} else if (a > 0) {
								ImageLoader.loadAlbumArt(ctx, a, imgCover, R.drawable.default_music_image);
							}
							squareCard.addView(imgCover);
						} else {
							View editorialTileView = new View(ctx);
							editorialTileView.setLayoutParams(new android.widget.FrameLayout.LayoutParams(
							android.widget.FrameLayout.LayoutParams.MATCH_PARENT,
							android.widget.FrameLayout.LayoutParams.MATCH_PARENT));
							editorialTileView.setBackground(new EditorialTileDrawable(
							palettePair[0], palettePair[1], name.hashCode() + pIdx, cardRadius,
							0x1EFFFFFF, 0x12FFFFFF, 0x26FFFFFF));
							squareCard.addView(editorialTileView);
						}
						
						View scrim = new View(ctx);
						scrim.setLayoutParams(new android.widget.FrameLayout.LayoutParams(
						android.widget.FrameLayout.LayoutParams.MATCH_PARENT,
						android.widget.FrameLayout.LayoutParams.MATCH_PARENT));
						android.graphics.drawable.GradientDrawable scrimGrad = new android.graphics.drawable.GradientDrawable(
						android.graphics.drawable.GradientDrawable.Orientation.TOP_BOTTOM,
						coverUrls.isEmpty()
						? new int[]{0x00000000, 0x1E090B10, 0x9C090B10}
						: new int[]{0x14090B10, 0x72090B10, 0xE6090B10});
						scrim.setBackground(scrimGrad);
						squareCard.addView(scrim);
						
						android.widget.ImageView btnMore = new android.widget.ImageView(ctx);
						btnMore.setImageDrawable(new MoreVertIconDrawable(0xFFFFFFFF));
						btnMore.setScaleType(android.widget.ImageView.ScaleType.CENTER);
						android.graphics.drawable.GradientDrawable moreBg = new android.graphics.drawable.GradientDrawable();
						moreBg.setShape(android.graphics.drawable.GradientDrawable.OVAL);
						moreBg.setColor(0x8A121216);
						btnMore.setBackground(moreBg);
						int moreSize = (int) (30 * density);
						android.widget.FrameLayout.LayoutParams moreLp =
						new android.widget.FrameLayout.LayoutParams(moreSize, moreSize);
						moreLp.gravity = android.view.Gravity.TOP | android.view.Gravity.END;
						moreLp.setMargins(0, (int) (9 * density), (int) (9 * density), 0);
						btnMore.setLayoutParams(moreLp);
						btnMore.setOnClickListener(v -> openPlaylistOptionsDialog.accept(name, pSongs));
						squareCard.addView(btnMore);
						
						android.widget.LinearLayout infoBox = new android.widget.LinearLayout(ctx);
						infoBox.setOrientation(android.widget.LinearLayout.VERTICAL);
						android.widget.FrameLayout.LayoutParams infoLp = new android.widget.FrameLayout.LayoutParams(
						android.widget.FrameLayout.LayoutParams.MATCH_PARENT,
						android.widget.FrameLayout.LayoutParams.WRAP_CONTENT);
						infoLp.gravity = android.view.Gravity.BOTTOM;
						int infoPad = (int) (12 * density);
						infoBox.setPadding(infoPad, infoPad, infoPad, infoPad);
						infoBox.setLayoutParams(infoLp);
						
						TextView tvName = new TextView(ctx);
						tvName.setText(name);
						tvName.setTextSize(14);
						tvName.setTypeface(tfBold);
						tvName.setTextColor(0xFFFFFFFF);
						tvName.setMaxLines(1);
						tvName.setEllipsize(android.text.TextUtils.TruncateAt.END);
						
						TextView tvCount = new TextView(ctx);
						tvCount.setText(count + ("1".equals(count) ? " Track" : " Tracks"));
						tvCount.setTextSize(11);
						tvCount.setTypeface(tfRegular);
						tvCount.setTextColor(0xFFE2E8F0);
						tvCount.setMaxLines(1);
						
						infoBox.addView(tvName);
						infoBox.addView(tvCount);
						squareCard.addView(infoBox);
						
						squareCard.setOnClickListener(v -> {
							PlaylistManager.setSelectedPlaylistName(name);
							Intent intent = new Intent(ctx, PlaylistActivity.class);
							intent.putExtra("playlist_name", name);
							intent.putExtra("palette_start", palettePair[0]);
							intent.putExtra("palette_end", palettePair[1]);
							ctx.startActivity(intent);
						});
						
						squareCard.setOnLongClickListener(v -> {
							openPlaylistOptionsDialog.accept(name, pSongs);
							return true;
						});
						
						containerPlaylists.addView(squareCard);
					}
				}
				
				android.widget.FrameLayout addCard = new android.widget.FrameLayout(ctx);
				addCard.setLayoutParams(new android.widget.LinearLayout.LayoutParams(cardSize, cardSize));
				addCard.setBackgroundResource(R.drawable.bg_lumina_card);
				addCard.setClipToOutline(true);
				addCard.setOutlineProvider(new android.view.ViewOutlineProvider() {
					@Override
					public void getOutline(View view, android.graphics.Outline outline) {
						outline.setRoundRect(0, 0, view.getWidth(), view.getHeight(), cardRadius);
					}
				});
				addCard.setClickable(true);
				addCard.setFocusable(true);
				attachSpringTouch.accept(addCard, 0.95f);
				
				ImageView imgFullPlus = new ImageView(ctx);
				imgFullPlus.setLayoutParams(new android.widget.FrameLayout.LayoutParams(
				android.widget.FrameLayout.LayoutParams.MATCH_PARENT,
				android.widget.FrameLayout.LayoutParams.MATCH_PARENT));
				int fullPlusPad = (int) (36 * density);
				imgFullPlus.setPadding(fullPlusPad, fullPlusPad, fullPlusPad, fullPlusPad);
				imgFullPlus.setImageResource(R.drawable.ic_add);
				imgFullPlus.setScaleType(ImageView.ScaleType.FIT_CENTER);
				androidx.core.widget.ImageViewCompat.setImageTintList(imgFullPlus,
				android.content.res.ColorStateList.valueOf(primaryColor));
				addCard.addView(imgFullPlus);
				
				addCard.setOnClickListener(v -> openCreatePlaylistDialog.run());
				containerPlaylists.addView(addCard);
			};
			
			renderPlaylistsRef[0] = renderPlaylists;
			root.post(renderPlaylists);
			
			View[] entranceStages = new View[]{layoutBento, layoutPlaylistsHeader, containerPlaylists};
			for (int i = 0; i < entranceStages.length; i++) {
				View stage = entranceStages[i];
				if (stage == null) continue;
				stage.animate().cancel();
				stage.setAlpha(1f);
				stage.setTranslationY(0f);
			}
		}
		
	}
}