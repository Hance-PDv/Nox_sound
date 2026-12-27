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
import java.util.ArrayList;
import java.util.HashMap;
import java.util.regex.*;
import nox.sound.pdv.databinding.*;
import org.json.*;

public class FavFragmentActivity extends Fragment {
	
	private FavFragmentBinding binding;
	private android.content.BroadcastReceiver favReceiver;
	private double old_size = 0;
	
	private ArrayList<HashMap<String, Object>> list_music = new ArrayList<>();
	
	private Intent intent = new Intent();
	
	@NonNull
	@Override
	public View onCreateView(@NonNull LayoutInflater _inflater, @Nullable ViewGroup _container, @Nullable Bundle _savedInstanceState) {
		binding = FavFragmentBinding.inflate(_inflater, _container, false);
		initialize(_savedInstanceState, binding.getRoot());
		initializeLogic();
		return binding.getRoot();
	}
	
	private void initialize(Bundle _savedInstanceState, View _view) {
		binding.vscroll2.setVerticalFadingEdgeEnabled(true);
		binding.vscroll2.setFadingEdgeLength(70);
		
	}
	
	private void initializeLogic() {
	}
	
	@Override
	public void onResume() {
		super.onResume();
		final android.view.View root = getView();
		if (root != null && isAdded()) {
			final android.content.Context ctx = root.getContext();
			final float density = getResources().getDisplayMetrics().density;
			final int screenWidth = getResources().getDisplayMetrics().widthPixels;
			final int screenHeight = getResources().getDisplayMetrics().heightPixels;
			
			if (list_music == null) {
				list_music = new java.util.ArrayList<>();
			}
			
			final java.util.HashMap<String, Object> viewState = nox.sound.pdv.MixManager.getDiscoveryState();
			if (!(viewState.get("forYouItems") instanceof java.util.ArrayList)) {
				viewState.put("forYouItems", new java.util.ArrayList<java.util.HashMap<String, Object>>());
			}
			if (!(viewState.get("newReleaseItems") instanceof java.util.ArrayList)) {
				viewState.put("newReleaseItems", new java.util.ArrayList<java.util.HashMap<String, Object>>());
			}
			if (!(viewState.get("moodCards") instanceof java.util.ArrayList)) {
				viewState.put("moodCards", new java.util.ArrayList<java.util.HashMap<String, Object>>());
			}
			if (!(viewState.get("genreCards") instanceof java.util.ArrayList)) {
				viewState.put("genreCards", new java.util.ArrayList<java.util.HashMap<String, Object>>());
			}
			if (!(viewState.get("tabScrollY") instanceof int[])) {
				viewState.put("tabScrollY", new int[4]);
			}
			if (!(viewState.get("lastRenderSig") instanceof String[])) {
				viewState.put("lastRenderSig", new String[]{""});
			}
			if (!(viewState.get("realInternetBlocked") instanceof boolean[])) {
				viewState.put("realInternetBlocked", new boolean[]{false});
			}
			
			final java.util.ArrayList<java.util.HashMap<String, Object>> forYouItems =
			(java.util.ArrayList<java.util.HashMap<String, Object>>) viewState.get("forYouItems");
			final java.util.ArrayList<java.util.HashMap<String, Object>> newReleaseItems =
			(java.util.ArrayList<java.util.HashMap<String, Object>>) viewState.get("newReleaseItems");
			final java.util.ArrayList<java.util.HashMap<String, Object>> moodCards =
			(java.util.ArrayList<java.util.HashMap<String, Object>>) viewState.get("moodCards");
			final java.util.ArrayList<java.util.HashMap<String, Object>> genreCards =
			(java.util.ArrayList<java.util.HashMap<String, Object>>) viewState.get("genreCards");
			final int[] tabScrollY = (int[]) viewState.get("tabScrollY");
			final String[] lastRenderSig = (String[]) viewState.get("lastRenderSig");
			final boolean[] realInternetBlocked = (boolean[]) viewState.get("realInternetBlocked");
			
			if (!viewState.containsKey("lastLoginState")) {
				viewState.put("lastLoginState", nox.sound.pdv.YouTubeAccountManager.isLoggedIn(ctx));
			}
			
			final nox.sound.pdv.MixManager mixManager = new nox.sound.pdv.MixManager();
			final java.util.ArrayList<java.util.HashMap<String, Object>> displayItems = new java.util.ArrayList<>();
			
			android.graphics.Typeface fB, fR;
			try {
				fB = android.graphics.Typeface.createFromAsset(ctx.getAssets(), "fonts/bold.ttf");
				fR = android.graphics.Typeface.createFromAsset(ctx.getAssets(), "fonts/regular.ttf");
			} catch (Exception ignored) {
				fB = android.graphics.Typeface.DEFAULT_BOLD;
				fR = android.graphics.Typeface.DEFAULT;
			}
			final android.graphics.Typeface tfBold = fB, tfRegular = fR;
			
			final int bgColor = androidx.core.content.ContextCompat.getColor(ctx, R.color.lumina_bg);
			final int cardColor = androidx.core.content.ContextCompat.getColor(ctx, R.color.lumina_card);
			final int textPrimaryColor = androidx.core.content.ContextCompat.getColor(ctx, R.color.lumina_text_primary);
			final int textSecondaryColor = androidx.core.content.ContextCompat.getColor(ctx, R.color.lumina_text_secondary);
			final int primaryColor = androidx.core.content.ContextCompat.getColor(ctx, R.color.lumina_primary);
			final int onPrimaryColor = androidx.core.graphics.ColorUtils.calculateLuminance(primaryColor) > 0.45
			? 0xFF10131A : 0xFFFFFFFF;
			final int adaptiveStrokeColor = (textSecondaryColor & 0x00FFFFFF) | 0x26000000;
			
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
			
			final android.util.TypedValue tvRipple = new android.util.TypedValue();
			ctx.getTheme().resolveAttribute(android.R.attr.selectableItemBackground, tvRipple, true);
			final int rippleResId = tvRipple.resourceId;
			
			final android.util.TypedValue tvBorderlessRipple = new android.util.TypedValue();
			ctx.getTheme().resolveAttribute(android.R.attr.selectableItemBackgroundBorderless, tvBorderlessRipple, true);
			final int borderlessRippleResId = tvBorderlessRipple.resourceId;
			
			final android.widget.HorizontalScrollView hsvCategoryChips = root.findViewById(R.id.hsvCategoryChips);
			final androidx.core.widget.NestedScrollView vscroll2 = root.findViewById(R.id.vscroll2);
			final androidx.recyclerview.widget.RecyclerView recyclerview1 = root.findViewById(R.id.recyclerview1);
			final android.widget.LinearLayout layoutDiscoverySkeleton = root.findViewById(R.id.layoutDiscoverySkeleton);
			final android.view.View noMusicFoundLayout = root.findViewById(R.id.NoMusicFoundLayout);
			final android.widget.TextView tvEmptyTitle = root.findViewById(R.id.NoMusicFoundLayoutTitle);
			final android.widget.TextView tvEmptyDesc = root.findViewById(R.id.NoMusicFoundLayoutDesc);
			
			final android.widget.TextView chipForYou = root.findViewById(R.id.chipForYou);
			final android.widget.TextView chipNewReleases = root.findViewById(R.id.chipNewReleases);
			final android.widget.TextView chipMoods = root.findViewById(R.id.chipMoods);
			final android.widget.TextView chipGenres = root.findViewById(R.id.chipGenres);
			final android.widget.TextView[] tabChips = {chipForYou, chipNewReleases, chipMoods, chipGenres};
			
			for (android.widget.TextView c : tabChips) {
				if (c != null) c.setTypeface(tfBold, android.graphics.Typeface.BOLD);
			}
			if (tvEmptyTitle != null) tvEmptyTitle.setTypeface(tfBold, android.graphics.Typeface.BOLD);
			if (tvEmptyDesc != null) tvEmptyDesc.setTypeface(tfRegular, android.graphics.Typeface.NORMAL);
			if (vscroll2 != null) {
				try { nox.sound.pdv.IosBounceHelper.attach(vscroll2); } catch (Throwable ignored) {}
			}
			
			if (noMusicFoundLayout != null) {
				android.graphics.drawable.GradientDrawable emptyBg = new android.graphics.drawable.GradientDrawable();
				emptyBg.setColor(cardColor);
				emptyBg.setCornerRadius(20f * density);
				emptyBg.setStroke((int) (1f * density), adaptiveStrokeColor);
				noMusicFoundLayout.setBackground(emptyBg);
			}
			
			// ==================== فحص الاتصال بالإنترنت ====================
			class NetworkChecker {
				private java.util.concurrent.ExecutorService executor;
				
				private java.util.concurrent.ExecutorService getExecutor() {
					if (executor == null || executor.isShutdown()) {
						executor = java.util.concurrent.Executors.newSingleThreadExecutor(r -> {
							Thread t = new Thread(r, "nox-discovery-net-check");
							t.setDaemon(true);
							return t;
						});
					}
					return executor;
				}
				
				void shutdown() {
					if (executor != null) {
						executor.shutdownNow();
						executor = null;
					}
				}
				
				boolean isUsableCapabilities(android.net.NetworkCapabilities caps) {
					if (caps == null) return false;
					boolean hasTransport = caps.hasTransport(android.net.NetworkCapabilities.TRANSPORT_WIFI)
					|| caps.hasTransport(android.net.NetworkCapabilities.TRANSPORT_CELLULAR)
					|| caps.hasTransport(android.net.NetworkCapabilities.TRANSPORT_ETHERNET)
					|| caps.hasTransport(android.net.NetworkCapabilities.TRANSPORT_VPN);
					if (!hasTransport) return false;
					if (!caps.hasCapability(android.net.NetworkCapabilities.NET_CAPABILITY_INTERNET)) {
						return false;
					}
					if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.P
					&& !caps.hasCapability(android.net.NetworkCapabilities.NET_CAPABILITY_NOT_SUSPENDED)) {
						return false;
					}
					return caps.hasCapability(android.net.NetworkCapabilities.NET_CAPABILITY_VALIDATED)
					|| caps.hasTransport(android.net.NetworkCapabilities.TRANSPORT_VPN);
				}
				
				boolean isOnline(android.content.Context c) {
					if (c == null) return false;
					try {
						android.net.ConnectivityManager cm =
						(android.net.ConnectivityManager) c.getSystemService(android.content.Context.CONNECTIVITY_SERVICE);
						if (cm == null) return false;
						if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.M) {
							android.net.Network net = cm.getActiveNetwork();
							if (net == null) return false;
							return isUsableCapabilities(cm.getNetworkCapabilities(net));
						} else {
							android.net.NetworkInfo info = cm.getActiveNetworkInfo();
							return info != null && info.isConnected();
						}
					} catch (Exception ignored) {
						return false;
					}
				}
				
				void checkRealInternetAsync(final android.content.Context c, final int reqGen,
				final int[] genRef, final android.os.Handler uiHandler,
				final Runnable onReachable, final Runnable onUnreachable) {
					if (!isOnline(c)) {
						onUnreachable.run();
						return;
					}
					try {
						getExecutor().execute(() -> {
							if (reqGen != genRef[0] || Thread.currentThread().isInterrupted()) return;
							boolean reachable = false;
							java.net.HttpURLConnection conn = null;
							try {
								java.net.URL url = new java.net.URL("https://connectivitycheck.gstatic.com/generate_204");
								conn = (java.net.HttpURLConnection) url.openConnection();
								conn.setRequestMethod("GET");
								conn.setUseCaches(false);
								conn.setInstanceFollowRedirects(false);
								conn.setConnectTimeout(2500);
								conn.setReadTimeout(2500);
								reachable = (conn.getResponseCode() == java.net.HttpURLConnection.HTTP_NO_CONTENT);
							} catch (Exception ignored) {
								reachable = false;
							} finally {
								if (conn != null) conn.disconnect();
							}
							if (reqGen != genRef[0]) return;
							final boolean ok = reachable;
							uiHandler.post(() -> {
								if (reqGen != genRef[0]) return;
								if (ok) onReachable.run();
								else onUnreachable.run();
							});
						});
					} catch (Exception ignored) {
						onUnreachable.run();
					}
				}
			}
			final NetworkChecker netChecker = new NetworkChecker();
			
			// ==================== أيقونات Canvas الموحدة مع Home ====================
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
				
				@Override public void setAlpha(int alpha) { fillPaint.setAlpha(alpha); linePaint.setAlpha(alpha); }
				@Override public void setColorFilter(android.graphics.ColorFilter cf) { fillPaint.setColorFilter(cf); linePaint.setColorFilter(cf); }
				@Override public int getOpacity() { return android.graphics.PixelFormat.TRANSLUCENT; }
			}
			
			// ==================== زخرفة بطاقات Moods & Genres ====================
			class EditorialTileDrawable extends android.graphics.drawable.Drawable {
				private final android.graphics.Paint bgPaint = new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG);
				private final android.graphics.Paint orbPaint = new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG);
				private final android.graphics.Paint strokePaint = new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG);
				private final android.graphics.RectF rect = new android.graphics.RectF();
				private final int cStart, cEnd, variant;
				
				EditorialTileDrawable(int startColor, int endColor, int seed) {
					this.cStart = startColor;
					this.cEnd = endColor;
					this.variant = Math.abs(seed) % 3;
					orbPaint.setStyle(android.graphics.Paint.Style.FILL);
					orbPaint.setColor(0x1EFFFFFF);
					strokePaint.setStyle(android.graphics.Paint.Style.STROKE);
					strokePaint.setStrokeWidth(1f * density);
					strokePaint.setColor(0x26FFFFFF);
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
					
					float rad = 18f * density;
					c.drawRoundRect(rect, rad, rad, bgPaint);
					
					c.save();
					android.graphics.Path clip = new android.graphics.Path();
					clip.addRoundRect(rect, rad, rad, android.graphics.Path.Direction.CW);
					c.clipPath(clip);
					
					if (variant == 0) {
						c.drawCircle(w * 0.88f, h * 0.18f, Math.min(w, h) * 0.44f, orbPaint);
						orbPaint.setColor(0x12FFFFFF);
						c.drawCircle(w * 0.65f, h * 0.05f, Math.min(w, h) * 0.28f, orbPaint);
					} else if (variant == 1) {
						c.drawCircle(w * 0.92f, h * 0.82f, Math.min(w, h) * 0.48f, orbPaint);
						orbPaint.setColor(0x12000000);
						c.drawCircle(w * 0.15f, h * 0.15f, Math.min(w, h) * 0.32f, orbPaint);
					} else {
						c.drawCircle(w * 0.85f, h * 0.25f, Math.min(w, h) * 0.38f, orbPaint);
						orbPaint.setColor(0x14FFFFFF);
						c.drawCircle(w * 0.22f, h * 0.88f, Math.min(w, h) * 0.34f, orbPaint);
					}
					c.restore();
					
					float inset = 0.5f * density;
					android.graphics.RectF strokeRect = new android.graphics.RectF(inset, inset, w - inset, h - inset);
					c.drawRoundRect(strokeRect, rad, rad, strokePaint);
				}
				
				@Override public void setAlpha(int alpha) {}
				@Override public void setColorFilter(android.graphics.ColorFilter cf) {}
				@Override public int getOpacity() { return android.graphics.PixelFormat.TRANSLUCENT; }
			}
			
			// ==================== أدوات مساعدة للبيانات ====================
			class DiscoveryHelpers {
				String str(java.util.HashMap<String, Object> m, String k) {
					if (m == null || m.get(k) == null) return "";
					String v = String.valueOf(m.get(k)).trim();
					return "null".equalsIgnoreCase(v) ? "" : v;
				}
				
				boolean isAlbumItem(java.util.HashMap<String, Object> m) {
					String type = str(m, "item_type");
					String bid = str(m, "browseId");
					String pid = str(m, "playlistId");
					return "album".equalsIgnoreCase(type)
					|| bid.startsWith("MPRE")
					|| bid.startsWith("VLOLAK5uy_")
					|| pid.startsWith("OLAK5uy_");
				}
				
				boolean isCollectionItem(java.util.HashMap<String, Object> m) {
					String type = str(m, "item_type");
					return "editorial".equals(str(m, "card_kind"))
					|| isAlbumItem(m)
					|| "playlist".equalsIgnoreCase(type)
					|| (!str(m, "browseId").isEmpty() && str(m, "videoId").isEmpty());
				}
				
				String uniqueKey(java.util.HashMap<String, Object> m) {
					if (m == null) return "";
					if (!isCollectionItem(m)) {
						String vid = str(m, "videoId");
						if (!vid.isEmpty()) return "v:" + vid;
					}
					String pid = str(m, "playlistId");
					if (!pid.isEmpty()) return "p:" + pid;
					String bid = str(m, "browseId");
					if (!bid.isEmpty()) return "b:" + bid + "|" + str(m, "browse_params");
					String title = str(m, "title").toLowerCase(java.util.Locale.US);
					return title.isEmpty() ? "" : ("t:" + title + "|" + str(m, "artist").toLowerCase(java.util.Locale.US));
				}
				
				int[] resolveGradientColors(java.util.HashMap<String, Object> map, String seed) {
					if (map.get("grad_start") instanceof Integer && map.get("grad_end") instanceof Integer) {
						return new int[]{(Integer) map.get("grad_start"), (Integer) map.get("grad_end")};
					}
					int[][] palettes = {
						{0xFF3A1C71, 0xFFD76D77},
						{0xFF0F2027, 0xFF2C5364},
						{0xFF1D4350, 0xFFA43931},
						{0xFF134E5E, 0xFF71B280},
						{0xFF42275A, 0xFF734B6D},
						{0xFF1F1C2C, 0xFF928DAB},
						{0xFF232526, 0xFF414345},
						{0xFF16222A, 0xFF3A6073}
					};
					int idx = Math.abs((seed != null ? seed : "mix").hashCode()) % palettes.length;
					return palettes[idx];
				}
			}
			final DiscoveryHelpers helper = new DiscoveryHelpers();
			
			// ==================== مساعد التشغيل الفوري + قائمة الثلاث نقاط ====================
			class DiscoveryPlaybackHelper {
				int playClickGeneration = 0;
				final android.os.Handler uiHandler = new android.os.Handler(android.os.Looper.getMainLooper());
				Runnable pendingQueueSwap = null;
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
				
				private java.util.HashMap<String, Object> prepareSongMap(java.util.HashMap<String, Object> raw) {
					if (raw == null) return null;
					java.util.HashMap<String, Object> song = new java.util.HashMap<>(raw);
					String videoId = helper.str(song, "videoId");
					String streamUrl = helper.str(song, "stream_url");
					String path = helper.str(song, "path");
					
					if (videoId.isEmpty()) {
						videoId = nox.sound.pdv.OnlineMusicManager.extractVideoIdFromUrl(!streamUrl.isEmpty() ? streamUrl : path);
						if (!videoId.isEmpty()) song.put("videoId", videoId);
					}
					String mediaPath = !streamUrl.isEmpty() ? streamUrl : path;
					if (mediaPath.isEmpty() && !videoId.isEmpty()) {
						mediaPath = "https://www.youtube.com/watch?v=" + videoId;
						song.put("stream_url", mediaPath);
						song.put("path", mediaPath);
					}
					return mediaPath.isEmpty() ? null : song;
				}
				
				void playSingleRadio(final android.content.Context c, final java.util.HashMap<String, Object> rawSong) {
					java.util.ArrayList<java.util.HashMap<String, Object>> single = new java.util.ArrayList<>(1);
					single.add(rawSong);
					playQueueInstant(c, single, 0);
				}
				
				void playQueueInstant(final android.content.Context c, final java.util.ArrayList<java.util.HashMap<String, Object>> items, final int startIndex) {
					if (c == null || items == null || items.isEmpty()) return;
					
					final java.util.ArrayList<java.util.HashMap<String, Object>> playableQueue = new java.util.ArrayList<>();
					int targetIdx = 0;
					
					for (int i = 0; i < items.size(); i++) {
						java.util.HashMap<String, Object> item = items.get(i);
						if (item == null || helper.isCollectionItem(item)) continue;
						java.util.HashMap<String, Object> prepared = prepareSongMap(item);
						if (prepared != null) {
							if (i == startIndex) targetIdx = playableQueue.size();
							playableQueue.add(prepared);
						}
					}
					
					if (playableQueue.isEmpty()) return;
					if (targetIdx < 0 || targetIdx >= playableQueue.size()) targetIdx = 0;
					
					final int finalIdx = targetIdx;
					final java.util.HashMap<String, Object> selectedSong = playableQueue.get(finalIdx);
					final String mediaPath = String.valueOf(selectedSong.get("path"));
					
					final int currentGen = ++playClickGeneration;
					if (pendingQueueSwap != null) {
						uiHandler.removeCallbacks(pendingQueueSwap);
						pendingQueueSwap = null;
					}
					
					java.util.ArrayList<java.util.HashMap<String, Object>> instantQueue = new java.util.ArrayList<>(1);
					instantQueue.add(selectedSong);
					nox.sound.pdv.MusicService.songList = instantQueue;
					nox.sound.pdv.MusicService.currentIndex = 0;
					
					android.content.Intent playIntent = new android.content.Intent(c, nox.sound.pdv.MusicService.class);
					playIntent.setAction("ACTION_PLAY");
					playIntent.putExtra("index", 0);
					playIntent.putExtra("path", mediaPath);
					androidx.core.content.ContextCompat.startForegroundService(c, playIntent);
					
					if (playableQueue.size() > 1) {
						pendingQueueSwap = () -> {
							if (currentGen == playClickGeneration
							&& nox.sound.pdv.MusicService.songList != null
							&& nox.sound.pdv.MusicService.songList.size() == 1
							&& nox.sound.pdv.MusicService.songList.get(0) == selectedSong) {
								nox.sound.pdv.MusicService.songList = playableQueue;
								nox.sound.pdv.MusicService.currentIndex = finalIdx;
							}
						};
						uiHandler.postDelayed(pendingQueueSwap, 350L);
					}
				}
				
				void enqueuePlayNext(final android.content.Context c, final java.util.HashMap<String, Object> rawSong) {
					java.util.HashMap<String, Object> song = prepareSongMap(rawSong);
					if (c == null || song == null) return;
					
					java.util.ArrayList<java.util.HashMap<String, Object>> list = nox.sound.pdv.MusicService.songList;
					if (list == null || list.isEmpty()) {
						playSingleRadio(c, song);
						return;
					}
					int curIdx = nox.sound.pdv.MusicService.currentIndex;
					if (curIdx >= 0 && curIdx < list.size()) {
						list.add(curIdx + 1, song);
					} else {
						list.add(song);
					}
					android.widget.Toast.makeText(c, "Playing next", android.widget.Toast.LENGTH_SHORT).show();
				}
				
				void showSongOptionsPopup(final android.view.View anchorView, final java.util.HashMap<String, Object> song) {
					if (anchorView == null || song == null) return;
					final android.content.Context c = anchorView.getContext();
					if (c == null) return;
					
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
					
					final android.widget.FrameLayout popupWrapper = new android.widget.FrameLayout(c);
					popupWrapper.setPadding(shadowPad, shadowPad, shadowPad, shadowPad);
					popupWrapper.setClipChildren(false);
					popupWrapper.setClipToPadding(false);
					
					final android.widget.LinearLayout menuBox = new android.widget.LinearLayout(c);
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
						android.widget.LinearLayout row = new android.widget.LinearLayout(c);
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
						
						android.widget.FrameLayout iconBadge = new android.widget.FrameLayout(c);
						android.graphics.drawable.GradientDrawable badgeDrawable = new android.graphics.drawable.GradientDrawable();
						badgeDrawable.setShape(android.graphics.drawable.GradientDrawable.OVAL);
						badgeDrawable.setColor(badgeBgs[i]);
						iconBadge.setBackground(badgeDrawable);
						
						android.widget.ImageView ivIcon = new android.widget.ImageView(c);
						ivIcon.setImageDrawable(icons[i]);
						ivIcon.setScaleType(android.widget.ImageView.ScaleType.FIT_CENTER);
						android.widget.FrameLayout.LayoutParams icLp =
						new android.widget.FrameLayout.LayoutParams((int) (18 * density), (int) (18 * density));
						icLp.gravity = android.view.Gravity.CENTER;
						iconBadge.addView(ivIcon, icLp);
						
						row.addView(iconBadge, new android.widget.LinearLayout.LayoutParams((int) (32 * density), (int) (32 * density)));
						
						android.widget.TextView tvOpt = new android.widget.TextView(c);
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
								playSingleRadio(c, song);
							} else {
								enqueuePlayNext(c, song);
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
			}
			final DiscoveryPlaybackHelper playbackHelper = new DiscoveryPlaybackHelper();
			
			// ==================== شارة السحب للتحديث (الموحدة مع Home) ====================
			class MaterialMorphBadge extends android.widget.FrameLayout {
				private final android.graphics.Paint paint = new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG);
				private final android.graphics.Path path = new android.graphics.Path();
				private final android.view.View shapeCanvas;
				private android.animation.ValueAnimator spinAnimator;
				private float morphProgress = 0f;
				private float rotationDeg = 0f;
				
				MaterialMorphBadge(android.content.Context c) {
					super(c);
					paint.setStyle(android.graphics.Paint.Style.FILL);
					paint.setColor(onPrimaryColor);
					
					android.graphics.drawable.GradientDrawable circleBg = new android.graphics.drawable.GradientDrawable();
					circleBg.setShape(android.graphics.drawable.GradientDrawable.OVAL);
					circleBg.setColor(primaryColor);
					setBackground(circleBg);
					
					shapeCanvas = new android.view.View(c) {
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
				private final float restingY = 14f * density;
				private final int touchSlop;
				
				private float downX, downY, pullOffset;
				private boolean dragging, horizontalGesture, refreshing;
				private Runnable onRefreshListener;
				
				MaterialPullRefreshLayout(android.content.Context c, androidx.core.widget.NestedScrollView s) {
					super(c);
					this.scroll = s;
					this.touchSlop = android.view.ViewConfiguration.get(c).getScaledTouchSlop();
					setClipChildren(false);
					setClipToPadding(false);
					
					badge = new MaterialMorphBadge(c);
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
				
				void startRefreshing(boolean triggerCallback) {
					if (refreshing) return;
					refreshing = true;
					badge.bringToFront();
					badge.animate().cancel();
					badge.animate().translationY(restingY).scaleX(1f).scaleY(1f).alpha(1f).setDuration(180L).start();
					if (scroll != null) scroll.animate().translationY(0f).setDuration(180L).start();
					badge.startSpin();
					if (triggerCallback && onRefreshListener != null) onRefreshListener.run();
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
							startRefreshing(true);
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
			
			MaterialPullRefreshLayout tPull = null;
			if (vscroll2 != null && vscroll2.getParent() instanceof android.view.ViewGroup) {
				if (vscroll2.getParent() instanceof MaterialPullRefreshLayout) {
					tPull = (MaterialPullRefreshLayout) vscroll2.getParent();
				} else {
					android.view.ViewGroup pg = (android.view.ViewGroup) vscroll2.getParent();
					int ci = pg.indexOfChild(vscroll2);
					android.view.ViewGroup.LayoutParams slp = vscroll2.getLayoutParams();
					pg.removeView(vscroll2);
					tPull = new MaterialPullRefreshLayout(ctx, vscroll2);
					tPull.addView(vscroll2, 0, new android.widget.FrameLayout.LayoutParams(
					android.view.ViewGroup.LayoutParams.MATCH_PARENT, android.view.ViewGroup.LayoutParams.MATCH_PARENT));
					pg.addView(tPull, ci, slp);
				}
			}
			final MaterialPullRefreshLayout pullRefreshLayout = tPull;
			
			if (recyclerview1 != null) {
				androidx.recyclerview.widget.StaggeredGridLayoutManager sgm =
				new androidx.recyclerview.widget.StaggeredGridLayoutManager(2, androidx.recyclerview.widget.StaggeredGridLayoutManager.VERTICAL);
				sgm.setGapStrategy(androidx.recyclerview.widget.StaggeredGridLayoutManager.GAP_HANDLING_MOVE_ITEMS_BETWEEN_SPANS);
				recyclerview1.setLayoutManager(sgm);
				recyclerview1.setNestedScrollingEnabled(false);
				recyclerview1.setItemAnimator(null);
			}
			
			final android.view.View.OnTouchListener pressTouch = (v, ev) -> {
				int act = ev.getActionMasked();
				if (act == android.view.MotionEvent.ACTION_DOWN) v.animate().scaleX(0.96f).scaleY(0.96f).setDuration(90L).start();
				else if (act == android.view.MotionEvent.ACTION_UP || act == android.view.MotionEvent.ACTION_CANCEL)
				v.animate().scaleX(1f).scaleY(1f).setDuration(130L).start();
				return false;
			};
			
			final boolean[] isFetchingExplore = {false};
			final int[] fetchGeneration = {0};
			final int[] lastAppliedTab = {-1};
			final Runnable[] triggerOfflineStateRef = {null};
			
			// ==================== محول البطاقات المتدرجة (Staggered Discovery Board) ====================
			class DiscoveryStaggeredAdapter extends androidx.recyclerview.widget.RecyclerView.Adapter<DiscoveryStaggeredAdapter.ViewHolder> {
				private final java.util.ArrayList<java.util.HashMap<String, Object>> _data;
				private String lastHighlightedVid = "";
				
				DiscoveryStaggeredAdapter(java.util.ArrayList<java.util.HashMap<String, Object>> d) {
					_data = d;
					lastHighlightedVid = playbackHelper.getCurrentPlayingVideoId();
				}
				
				void updatePlayingState() {
					String curVid = playbackHelper.getCurrentPlayingVideoId();
					if (curVid.equals(lastHighlightedVid)) return;
					String prevVid = lastHighlightedVid;
					lastHighlightedVid = curVid;
					for (int i = 0; i < _data.size(); i++) {
						java.util.HashMap<String, Object> item = _data.get(i);
						if (item == null || helper.isCollectionItem(item)) continue;
						String vid = helper.str(item, "videoId");
						if (!vid.isEmpty() && (vid.equals(prevVid) || vid.equals(curVid))) {
							notifyItemChanged(i, "PLAY_STATE");
						}
					}
				}
				
				class ViewHolder extends androidx.recyclerview.widget.RecyclerView.ViewHolder {
					com.google.android.material.card.MaterialCardView cardVisual;
					android.widget.ImageView imgArt;
					android.view.View viewScrim;
					android.widget.TextView tvBadge, tvOverlayLabel, tvTitle, tvSubtitle;
					android.widget.ImageView btnMore;
					android.widget.LinearLayout metaLayout;
					
					ViewHolder(android.view.View r, com.google.android.material.card.MaterialCardView c, android.widget.ImageView i,
					android.view.View s, android.widget.TextView b, android.widget.ImageView more,
					android.widget.TextView o, android.widget.LinearLayout m, android.widget.TextView t, android.widget.TextView sub) {
						super(r);
						cardVisual = c;
						imgArt = i;
						viewScrim = s;
						tvBadge = b;
						btnMore = more;
						tvOverlayLabel = o;
						metaLayout = m;
						tvTitle = t;
						tvSubtitle = sub;
					}
				}
				
				@Override
				public ViewHolder onCreateViewHolder(android.view.ViewGroup parent, int viewType) {
					android.content.Context c = parent.getContext();
					android.widget.LinearLayout cont = new android.widget.LinearLayout(c);
					cont.setOrientation(android.widget.LinearLayout.VERTICAL);
					android.view.ViewGroup.MarginLayoutParams rLp = new android.view.ViewGroup.MarginLayoutParams(
					android.view.ViewGroup.LayoutParams.MATCH_PARENT, android.view.ViewGroup.LayoutParams.WRAP_CONTENT);
					int mg = (int) (6 * density);
					rLp.setMargins(mg, mg, mg, (int) (10 * density));
					cont.setLayoutParams(rLp);
					cont.setOnTouchListener(pressTouch);
					
					com.google.android.material.card.MaterialCardView card = new com.google.android.material.card.MaterialCardView(c);
					card.setRadius(18 * density);
					card.setCardElevation(0f);
					card.setStrokeWidth(0);
					card.setCardBackgroundColor(cardColor);
					
					android.widget.FrameLayout frame = new android.widget.FrameLayout(c);
					android.widget.ImageView img = new android.widget.ImageView(c);
					img.setScaleType(android.widget.ImageView.ScaleType.CENTER_CROP);
					frame.addView(img, new android.widget.FrameLayout.LayoutParams(
					android.view.ViewGroup.LayoutParams.MATCH_PARENT, android.view.ViewGroup.LayoutParams.MATCH_PARENT));
					
					android.view.View scrim = new android.view.View(c);
					frame.addView(scrim, new android.widget.FrameLayout.LayoutParams(
					android.view.ViewGroup.LayoutParams.MATCH_PARENT, android.view.ViewGroup.LayoutParams.MATCH_PARENT));
					
					android.widget.TextView tvBdg = new android.widget.TextView(c);
					tvBdg.setTextColor(android.graphics.Color.WHITE);
					tvBdg.setTextSize(10.5f);
					tvBdg.setTypeface(tfBold, android.graphics.Typeface.BOLD);
					android.graphics.drawable.GradientDrawable bBg = new android.graphics.drawable.GradientDrawable();
					bBg.setColor(0x9E121216);
					bBg.setCornerRadius(12 * density);
					tvBdg.setBackground(bBg);
					tvBdg.setPadding((int) (10 * density), (int) (4 * density), (int) (10 * density), (int) (4 * density));
					android.widget.FrameLayout.LayoutParams bLp = new android.widget.FrameLayout.LayoutParams(
					android.widget.FrameLayout.LayoutParams.WRAP_CONTENT, android.widget.FrameLayout.LayoutParams.WRAP_CONTENT);
					bLp.gravity = android.view.Gravity.TOP | android.view.Gravity.START;
					bLp.setMargins((int) (10 * density), (int) (10 * density), 0, 0);
					frame.addView(tvBdg, bLp);
					
					android.widget.ImageView btnMore = new android.widget.ImageView(c);
					btnMore.setImageDrawable(new MoreVertIconDrawable(android.graphics.Color.WHITE));
					btnMore.setScaleType(android.widget.ImageView.ScaleType.CENTER);
					android.graphics.drawable.GradientDrawable moreBg = new android.graphics.drawable.GradientDrawable();
					moreBg.setShape(android.graphics.drawable.GradientDrawable.OVAL);
					moreBg.setColor(0x8A121216);
					btnMore.setBackground(moreBg);
					int moreSize = (int) (30 * density);
					android.widget.FrameLayout.LayoutParams moreLp = new android.widget.FrameLayout.LayoutParams(moreSize, moreSize);
					moreLp.gravity = android.view.Gravity.TOP | android.view.Gravity.END;
					moreLp.setMargins(0, (int) (9 * density), (int) (9 * density), 0);
					frame.addView(btnMore, moreLp);
					
					android.widget.TextView tvOv = new android.widget.TextView(c);
					tvOv.setTextColor(android.graphics.Color.WHITE);
					tvOv.setTextSize(17.5f);
					tvOv.setTypeface(tfBold, android.graphics.Typeface.BOLD);
					tvOv.setMaxLines(2);
					tvOv.setEllipsize(android.text.TextUtils.TruncateAt.END);
					android.widget.FrameLayout.LayoutParams oLp = new android.widget.FrameLayout.LayoutParams(
					android.view.ViewGroup.LayoutParams.MATCH_PARENT, android.view.ViewGroup.LayoutParams.WRAP_CONTENT);
					oLp.gravity = android.view.Gravity.BOTTOM | android.view.Gravity.START;
					oLp.setMargins((int) (14 * density), 0, (int) (14 * density), (int) (14 * density));
					frame.addView(tvOv, oLp);
					
					card.addView(frame, new android.view.ViewGroup.LayoutParams(
					android.view.ViewGroup.LayoutParams.MATCH_PARENT, android.view.ViewGroup.LayoutParams.MATCH_PARENT));
					cont.addView(card, new android.widget.LinearLayout.LayoutParams(
					android.view.ViewGroup.LayoutParams.MATCH_PARENT, (int) (176 * density)));
					
					android.widget.LinearLayout meta = new android.widget.LinearLayout(c);
					meta.setOrientation(android.widget.LinearLayout.VERTICAL);
					android.widget.LinearLayout.LayoutParams mLp = new android.widget.LinearLayout.LayoutParams(
					android.view.ViewGroup.LayoutParams.MATCH_PARENT, android.view.ViewGroup.LayoutParams.WRAP_CONTENT);
					mLp.topMargin = (int) (8 * density);
					meta.setPadding((int) (2 * density), 0, (int) (2 * density), 0);
					
					android.widget.TextView tvT = new android.widget.TextView(c);
					tvT.setTextColor(textPrimaryColor);
					tvT.setTextSize(14f);
					tvT.setTypeface(tfBold, android.graphics.Typeface.BOLD);
					tvT.setMaxLines(2);
					tvT.setEllipsize(android.text.TextUtils.TruncateAt.END);
					meta.addView(tvT);
					
					android.widget.TextView tvS = new android.widget.TextView(c);
					tvS.setTextColor(textSecondaryColor);
					tvS.setTextSize(12f);
					tvS.setTypeface(tfRegular, android.graphics.Typeface.NORMAL);
					tvS.setSingleLine(true);
					tvS.setEllipsize(android.text.TextUtils.TruncateAt.END);
					android.widget.LinearLayout.LayoutParams sLp = new android.widget.LinearLayout.LayoutParams(
					android.view.ViewGroup.LayoutParams.MATCH_PARENT, android.view.ViewGroup.LayoutParams.WRAP_CONTENT);
					sLp.topMargin = (int) (2 * density);
					meta.addView(tvS, sLp);
					
					cont.addView(meta, mLp);
					return new ViewHolder(cont, card, img, scrim, tvBdg, btnMore, tvOv, meta, tvT, tvS);
				}
				
				@Override
				public void onBindViewHolder(final ViewHolder h, int position, java.util.List<Object> payloads) {
					if (payloads != null && !payloads.isEmpty()) {
						int pos = h.getBindingAdapterPosition();
						if (pos != androidx.recyclerview.widget.RecyclerView.NO_POSITION && pos < _data.size()) {
							java.util.HashMap<String, Object> map = _data.get(pos);
							if (map != null && !helper.isCollectionItem(map)) {
								String vid = helper.str(map, "videoId");
								boolean isPlayingNow = !vid.isEmpty() && vid.equals(playbackHelper.getCurrentPlayingVideoId());
								h.tvTitle.setTextColor(isPlayingNow ? primaryColor : textPrimaryColor);
							}
						}
						return;
					}
					onBindViewHolder(h, position);
				}
				
				@Override
				public void onBindViewHolder(final ViewHolder h, int position) {
					final int pos = h.getBindingAdapterPosition();
					if (pos == androidx.recyclerview.widget.RecyclerView.NO_POSITION || pos >= _data.size()) return;
					final java.util.HashMap<String, Object> map = _data.get(pos);
					if (map == null) return;
					
					final int curTab = viewState.get("activeTab") instanceof Integer ? (Integer) viewState.get("activeTab") : 0;
					final boolean isEditorial = "editorial".equals(helper.str(map, "card_kind"));
					final boolean isAlbum = helper.isAlbumItem(map);
					final boolean isCollection = helper.isCollectionItem(map);
					
					android.content.Context c = h.itemView.getContext();
					android.view.ViewGroup.LayoutParams cLp = h.cardVisual.getLayoutParams();
					String cleanTitle = nox.sound.pdv.YouTubeLibraryManager.cleanMusicTitle(helper.str(map, "title"));
					
					if (isEditorial) {
						int targetH = (int) ((pos % 2 == 0 ? 154 : 138) * density);
						if (cLp.height != targetH) {
							cLp.height = targetH;
							h.cardVisual.setLayoutParams(cLp);
						}
						h.imgArt.setVisibility(android.view.View.GONE);
						nox.sound.pdv.ImageLoader.clear(h.imgArt);
						h.btnMore.setVisibility(android.view.View.GONE);
						
						h.tvBadge.setVisibility(curTab == 0 ? android.view.View.VISIBLE : android.view.View.GONE);
						if (curTab == 0) {
							String cat = helper.str(map, "category_tag");
							h.tvBadge.setText(cat.isEmpty() ? "Mix" : cat);
						}
						h.metaLayout.setVisibility(android.view.View.GONE);
						h.tvOverlayLabel.setVisibility(android.view.View.VISIBLE);
						h.viewScrim.setVisibility(android.view.View.VISIBLE);
						h.tvOverlayLabel.setText(cleanTitle);
						
						int[] cols = helper.resolveGradientColors(map, cleanTitle + pos);
						h.viewScrim.setBackground(new EditorialTileDrawable(cols[0], cols[1], cleanTitle.hashCode() + pos));
						
						h.itemView.setOnClickListener(v -> {
							if (!netChecker.isOnline(v.getContext())) {
								if (triggerOfflineStateRef[0] != null) triggerOfflineStateRef[0].run();
								return;
							}
							java.util.HashMap<String, Object> mixMeta = new java.util.HashMap<>(map);
							mixMeta.remove("artwork_url");
							nox.sound.pdv.MixManager.openMix(v.getContext(), mixMeta, list_music);
						});
					} else if (isCollection) {
						int targetH = (int) ((pos % 2 == 0 ? 176 : 160) * density);
						if (cLp.height != targetH) {
							cLp.height = targetH;
							h.cardVisual.setLayoutParams(cLp);
						}
						h.btnMore.setVisibility(android.view.View.GONE);
						
						String ownArt = helper.str(map, "artwork_url");
						boolean hasCover = ownArt.startsWith("http") && !ownArt.contains("default_music");
						if (hasCover) {
							h.imgArt.setVisibility(android.view.View.VISIBLE);
							h.viewScrim.setVisibility(android.view.View.GONE);
							nox.sound.pdv.ImageLoader.loadOnlineAlbumArt(c, ownArt, h.imgArt, R.drawable.default_music_image);
						} else {
							h.imgArt.setVisibility(android.view.View.GONE);
							nox.sound.pdv.ImageLoader.clear(h.imgArt);
							h.viewScrim.setVisibility(android.view.View.VISIBLE);
							int[] cols = helper.resolveGradientColors(map, cleanTitle);
							h.viewScrim.setBackground(new EditorialTileDrawable(cols[0], cols[1], cleanTitle.hashCode()));
						}
						
						final String badgeLabel = isAlbum ? "Album" : "Mix";
						h.tvBadge.setVisibility(android.view.View.VISIBLE);
						h.tvBadge.setText(badgeLabel);
						
						h.metaLayout.setVisibility(android.view.View.VISIBLE);
						h.tvOverlayLabel.setVisibility(android.view.View.GONE);
						h.tvTitle.setText(cleanTitle);
						h.tvTitle.setTextColor(textPrimaryColor);
						
						String cleanSub = nox.sound.pdv.YouTubeLibraryManager.cleanSubtitleText(helper.str(map, "artist"), cleanTitle);
						if (cleanSub.isEmpty()) {
							cleanSub = isAlbum ? "Album • YouTube Music" : "Playlist • YouTube Music";
						}
						h.tvSubtitle.setText(cleanSub);
						h.tvSubtitle.setVisibility(android.view.View.VISIBLE);
						
						h.itemView.setOnClickListener(v -> {
							if (!netChecker.isOnline(v.getContext())) {
								if (triggerOfflineStateRef[0] != null) triggerOfflineStateRef[0].run();
								return;
							}
							java.util.HashMap<String, Object> mixMeta = new java.util.HashMap<>(map);
							mixMeta.put("item_type", isAlbum ? "album" : "playlist");
							mixMeta.put("category_tag", badgeLabel);
							nox.sound.pdv.MixManager.openMix(v.getContext(), mixMeta, list_music);
						});
					} else {
						int targetH = (int) ((pos % 3 == 0 ? 184 : 166) * density);
						if (cLp.height != targetH) {
							cLp.height = targetH;
							h.cardVisual.setLayoutParams(cLp);
						}
						h.imgArt.setVisibility(android.view.View.VISIBLE);
						h.viewScrim.setVisibility(android.view.View.GONE);
						
						h.tvBadge.setVisibility(curTab == 1 ? android.view.View.VISIBLE : android.view.View.GONE);
						if (curTab == 1) h.tvBadge.setText("New");
						
						h.btnMore.setVisibility(android.view.View.VISIBLE);
						h.btnMore.setOnClickListener(v -> playbackHelper.showSongOptionsPopup(v, map));
						
						String itemVid = helper.str(map, "videoId");
						boolean isPlayingNow = !itemVid.isEmpty() && itemVid.equals(playbackHelper.getCurrentPlayingVideoId());
						
						h.metaLayout.setVisibility(android.view.View.VISIBLE);
						h.tvOverlayLabel.setVisibility(android.view.View.GONE);
						h.tvTitle.setText(cleanTitle);
						h.tvTitle.setTextColor(isPlayingNow ? primaryColor : textPrimaryColor);
						
						String cleanArtist = nox.sound.pdv.YouTubeLibraryManager.cleanSubtitleText(helper.str(map, "artist"), cleanTitle);
						h.tvSubtitle.setText(cleanArtist);
						h.tvSubtitle.setVisibility(cleanArtist.isEmpty() ? android.view.View.GONE : android.view.View.VISIBLE);
						
						String art = helper.str(map, "artwork_url");
						if (art.isEmpty()) art = helper.str(map, "artwork");
						if (art.startsWith("http")) {
							nox.sound.pdv.ImageLoader.loadOnlineAlbumArt(c, art, h.imgArt, R.drawable.default_music_image);
						} else {
							h.imgArt.setImageResource(R.drawable.default_music_image);
						}
						
						h.itemView.setOnClickListener(v -> {
							if (!netChecker.isOnline(v.getContext())) {
								if (triggerOfflineStateRef[0] != null) triggerOfflineStateRef[0].run();
								return;
							}
							java.util.ArrayList<java.util.HashMap<String, Object>> queue = new java.util.ArrayList<>();
							queue.add(map);
							java.util.ArrayList<java.util.HashMap<String, Object>> pool =
							(curTab == 1 && !newReleaseItems.isEmpty()) ? newReleaseItems : list_music;
							if (pool != null) {
								for (java.util.HashMap<String, Object> s : pool) {
									if (s != null && s != map && !helper.isCollectionItem(s) && queue.size() < nox.sound.pdv.MixManager.MAX_MIX_TRACKS) {
										queue.add(s);
									}
								}
							}
							playbackHelper.playQueueInstant(v.getContext(), queue, 0);
							updatePlayingState();
						});
					}
				}
				
				@Override
				public int getItemCount() {
					return _data != null ? _data.size() : 0;
				}
			}
			
			final DiscoveryStaggeredAdapter adapter = new DiscoveryStaggeredAdapter(displayItems);
			if (recyclerview1 != null) {
				recyclerview1.setItemViewCacheSize(16);
				recyclerview1.setAdapter(adapter);
			}
			
			if (vscroll2 != null) {
				vscroll2.setOnScrollChangeListener((androidx.core.widget.NestedScrollView.OnScrollChangeListener) (v, scrollX, scrollY, oldScrollX, oldScrollY) -> {
					if (!Boolean.TRUE.equals(viewState.get("restoringScroll"))) {
						int tab = viewState.get("activeTab") instanceof Integer ? (Integer) viewState.get("activeTab") : 0;
						if (tab >= 0 && tab < tabScrollY.length) {
							tabScrollY[tab] = scrollY;
						}
					}
				});
			}
			
			final java.util.function.Consumer<Integer> scrollChipIntoView = (tabIdx) -> {
				if (hsvCategoryChips == null || tabIdx < 0 || tabIdx >= tabChips.length || tabChips[tabIdx] == null) return;
				final android.widget.TextView chip = tabChips[tabIdx];
				hsvCategoryChips.post(() -> {
					if (hsvCategoryChips == null || chip == null) return;
					int targetX = chip.getLeft() - ((hsvCategoryChips.getWidth() - chip.getWidth()) / 2);
					hsvCategoryChips.smoothScrollTo(Math.max(0, targetX), 0);
				});
			};
			
			// ==================== بناء وتحديث شبكة الاستكشاف في الحالتين (زائر ومسجّل) ====================
			final java.util.function.BiConsumer<Boolean, Boolean> rebuildDisplayGrid = (animateTransition, forceScrollRestore) -> {
				final int currentTab = viewState.get("activeTab") instanceof Integer ? (Integer) viewState.get("activeTab") : 0;
				if (lastAppliedTab[0] != currentTab) {
					lastAppliedTab[0] = currentTab;
					for (int i = 0; i < tabChips.length; i++) {
						if (tabChips[i] == null) continue;
						android.graphics.drawable.GradientDrawable bg = new android.graphics.drawable.GradientDrawable();
						bg.setCornerRadius(20 * density);
						if (currentTab == i) {
							bg.setColor(primaryColor);
							tabChips[i].setTextColor(onPrimaryColor);
						} else {
							bg.setColor(cardColor);
							bg.setStroke((int) (1 * density), adaptiveStrokeColor);
							tabChips[i].setTextColor(textPrimaryColor);
						}
						tabChips[i].setBackground(bg);
					}
					scrollChipIntoView.accept(currentTab);
				}
				
				boolean isOnlineNow = netChecker.isOnline(root.getContext()) && !realInternetBlocked[0];
				java.util.ArrayList<java.util.HashMap<String, Object>> nextItems = new java.util.ArrayList<>();
				
				if (isOnlineNow) {
					java.util.Set<String> seenKeys = new java.util.HashSet<>();
					final int MAX_ITEMS = nox.sound.pdv.YouTubeLibraryManager.DISCOVERY_LIMIT;
					final int MAX_MIXES = nox.sound.pdv.YouTubeLibraryManager.MAX_MIX_CARDS;
					
					if (currentTab == 0) {
						// For You: لوحة شاملة تجمع التوصيات + الإصدارات الجديدة + المزاجات والتصنيفات للزائر والمسجّل
						java.util.ArrayList<java.util.HashMap<String, Object>> editorialMixes = new java.util.ArrayList<>();
						int maxEdLen = Math.max(Math.min(moodCards.size(), MAX_MIXES), Math.min(genreCards.size(), MAX_MIXES));
						for (int k = 0; k < maxEdLen && editorialMixes.size() < MAX_MIXES; k++) {
							if (k < moodCards.size()) editorialMixes.add(moodCards.get(k));
							if (k < genreCards.size() && editorialMixes.size() < MAX_MIXES) editorialMixes.add(genreCards.get(k));
						}
						
						java.util.ArrayList<java.util.HashMap<String, Object>> primaryStream = new java.util.ArrayList<>();
						for (java.util.HashMap<String, Object> item : forYouItems) {
							if (item != null && !"editorial".equals(helper.str(item, "card_kind"))) primaryStream.add(item);
						}
						for (java.util.HashMap<String, Object> rel : newReleaseItems) {
							if (rel != null && !"editorial".equals(helper.str(rel, "card_kind"))) primaryStream.add(rel);
						}
						if (primaryStream.isEmpty() && list_music != null) {
							for (java.util.HashMap<String, Object> s : list_music) {
								if (s != null && !"editorial".equals(helper.str(s, "card_kind"))) primaryStream.add(s);
							}
						}
						
						if (!primaryStream.isEmpty()) {
							int mixIdx = 0, collectionCount = 0;
							for (int i = 0; i < primaryStream.size() && nextItems.size() < MAX_ITEMS; i++) {
								java.util.HashMap<String, Object> item = primaryStream.get(i);
								String key = helper.uniqueKey(item);
								if (key.isEmpty() || !seenKeys.add(key)) continue;
								
								boolean isCol = helper.isCollectionItem(item);
								if (isCol) {
									if (collectionCount >= MAX_MIXES) continue;
									collectionCount++;
								}
								nextItems.add(item);
								
								if ((i + 1) % 3 == 0 && collectionCount < MAX_MIXES && nextItems.size() < MAX_ITEMS && !editorialMixes.isEmpty()) {
									java.util.HashMap<String, Object> ed = editorialMixes.get(mixIdx++ % editorialMixes.size());
									String edKey = helper.uniqueKey(ed);
									if (!edKey.isEmpty() && seenKeys.add(edKey)) {
										nextItems.add(ed);
										collectionCount++;
									}
								}
							}
							while (collectionCount < Math.min(4, MAX_MIXES) && mixIdx < editorialMixes.size() && nextItems.size() < MAX_ITEMS) {
								java.util.HashMap<String, Object> ed = editorialMixes.get(mixIdx++);
								String edKey = helper.uniqueKey(ed);
								if (!edKey.isEmpty() && seenKeys.add(edKey)) {
									nextItems.add(ed);
									collectionCount++;
								}
							}
						}
					} else if (currentTab == 1) {
						// New releases: يعرض الألبومات الجديدة والأغاني المنفردة معاً
						java.util.Set<String> editorialKeys = new java.util.HashSet<>();
						for (java.util.HashMap<String, Object> card : moodCards) {
							String k = helper.uniqueKey(card);
							if (!k.isEmpty()) editorialKeys.add(k);
						}
						for (java.util.HashMap<String, Object> card : genreCards) {
							String k = helper.uniqueKey(card);
							if (!k.isEmpty()) editorialKeys.add(k);
						}
						java.util.ArrayList<java.util.HashMap<String, Object>> src = !newReleaseItems.isEmpty() ? newReleaseItems : list_music;
						if (src != null) {
							for (int i = 0; i < src.size() && nextItems.size() < MAX_ITEMS; i++) {
								java.util.HashMap<String, Object> item = src.get(i);
								if (item == null || "editorial".equals(helper.str(item, "card_kind"))) continue;
								String key = helper.uniqueKey(item);
								if (!key.isEmpty() && !editorialKeys.contains(key) && seenKeys.add(key)) nextItems.add(item);
							}
						}
					} else {
						// Moods (2) / Genres (3)
						java.util.ArrayList<java.util.HashMap<String, Object>> cards = (currentTab == 2) ? moodCards : genreCards;
						for (int i = 0; i < cards.size() && nextItems.size() < MAX_MIXES; i++) {
							java.util.HashMap<String, Object> card = cards.get(i);
							String key = helper.uniqueKey(card);
							if (!key.isEmpty() && seenKeys.add(key)) nextItems.add(card);
						}
					}
				}
				
				boolean isEmpty = nextItems.isEmpty();
				boolean isFetchingNow = isOnlineNow && isFetchingExplore[0];
				boolean showSkeleton = isOnlineNow && isEmpty && isFetchingNow;
				boolean showEmpty = !showSkeleton && isEmpty;
				boolean showGrid = !showSkeleton && !isEmpty;
				
				StringBuilder sigSb = new StringBuilder();
				sigSb.append(currentTab).append('|').append(isOnlineNow).append('|').append(showSkeleton).append('|').append(nextItems.size());
				for (int i = 0; i < nextItems.size(); i++) {
					sigSb.append(';').append(helper.uniqueKey(nextItems.get(i))).append(':').append(helper.str(nextItems.get(i), "title"));
				}
				String newSig = sigSb.toString();
				boolean contentChanged = !newSig.equals(lastRenderSig[0]);
				
				if (!contentChanged && displayItems.isEmpty() && !nextItems.isEmpty()) {
					displayItems.addAll(nextItems);
					contentChanged = true;
				}
				
				if (!contentChanged && !forceScrollRestore) {
					adapter.updatePlayingState();
					return;
				}
				
				if (contentChanged) {
					lastRenderSig[0] = newSig;
					displayItems.clear();
					displayItems.addAll(nextItems);
				}
				
				if (showSkeleton) {
					if (noMusicFoundLayout != null) noMusicFoundLayout.setVisibility(android.view.View.GONE);
					if (recyclerview1 != null) {
						recyclerview1.animate().cancel();
						recyclerview1.setAlpha(1f);
						recyclerview1.setVisibility(android.view.View.GONE);
					}
					nox.sound.pdv.SkeletonLoadingHelper.showDiscovery(layoutDiscoverySkeleton, false);
				} else {
					nox.sound.pdv.SkeletonLoadingHelper.hide(layoutDiscoverySkeleton);
					if (noMusicFoundLayout != null) {
						noMusicFoundLayout.setVisibility(showEmpty ? android.view.View.VISIBLE : android.view.View.GONE);
					}
					if (recyclerview1 != null) {
						recyclerview1.animate().cancel();
						recyclerview1.setVisibility(showGrid ? android.view.View.VISIBLE : android.view.View.GONE);
						if (contentChanged) {
							adapter.notifyDataSetChanged();
							if (animateTransition && showGrid) {
								recyclerview1.setAlpha(0.82f);
								recyclerview1.animate().alpha(1f).setDuration(150L)
								.setInterpolator(new androidx.interpolator.view.animation.FastOutSlowInInterpolator()).start();
							} else {
								recyclerview1.setAlpha(1f);
							}
						} else {
							recyclerview1.setAlpha(1f);
							adapter.updatePlayingState();
						}
					}
				}
				
				if (vscroll2 != null && (contentChanged || forceScrollRestore)) {
					final int targetY = (currentTab >= 0 && currentTab < tabScrollY.length) ? tabScrollY[currentTab] : 0;
					viewState.put("restoringScroll", true);
					vscroll2.post(() -> {
						if (vscroll2 != null) {
							vscroll2.scrollTo(0, Math.max(0, targetY));
						}
						viewState.put("restoringScroll", false);
					});
				}
			};
			
			for (int i = 0; i < tabChips.length; i++) {
				final int tabIdx = i;
				if (tabChips[i] != null) {
					tabChips[i].setOnTouchListener(pressTouch);
					tabChips[i].setOnClickListener(v -> {
						int current = viewState.get("activeTab") instanceof Integer ? (Integer) viewState.get("activeTab") : 0;
						if (current != tabIdx) {
							if (vscroll2 != null && current >= 0 && current < tabScrollY.length) {
								tabScrollY[current] = vscroll2.getScrollY();
							}
							viewState.put("activeTab", tabIdx);
							rebuildDisplayGrid.accept(true, true);
						}
					});
				}
			}
			
			final android.os.Handler refreshHandler = new android.os.Handler(android.os.Looper.getMainLooper());
			
			final java.util.function.Consumer<Boolean> executeExploreLoad = (isForce) -> {
				if (!isAdded() || getView() == null) return;
				final android.content.Context context = root.getContext();
				viewState.put("lastLoginState", nox.sound.pdv.YouTubeAccountManager.isLoggedIn(context));
				
				if (!netChecker.isOnline(context)) {
					realInternetBlocked[0] = true;
					fetchGeneration[0]++;
					isFetchingExplore[0] = false;
					viewState.put("isFetching", false);
					nox.sound.pdv.SkeletonLoadingHelper.hide(layoutDiscoverySkeleton);
					if (pullRefreshLayout != null) {
						refreshHandler.postDelayed(() -> pullRefreshLayout.stopRefreshing(), 140L);
					}
					rebuildDisplayGrid.accept(false, false);
					return;
				}
				
				final int reqGen = ++fetchGeneration[0];
				isFetchingExplore[0] = true;
				viewState.put("isFetching", true);
				if (!displayItems.isEmpty()) {
					if (pullRefreshLayout != null) pullRefreshLayout.startRefreshing(false);
				} else {
					rebuildDisplayGrid.accept(false, false);
				}
				
				netChecker.checkRealInternetAsync(context, reqGen, fetchGeneration, refreshHandler, () -> {
					if (reqGen != fetchGeneration[0] || !isAdded() || getView() == null) return;
					realInternetBlocked[0] = false;
					if (displayItems.isEmpty()) {
						rebuildDisplayGrid.accept(false, false);
					}
					
					nox.sound.pdv.YouTubeLibraryManager.fetchExploreData(context, isForce, new nox.sound.pdv.YouTubeLibraryManager.OnExploreLoadedListener() {
						@Override
						public void onExploreLoaded(nox.sound.pdv.YouTubeLibraryManager.ExploreData data) {
							if (reqGen != fetchGeneration[0] || !isAdded() || getView() == null) return;
							isFetchingExplore[0] = false;
							viewState.put("isFetching", false);
							nox.sound.pdv.SkeletonLoadingHelper.hide(layoutDiscoverySkeleton);
							
							if (!netChecker.isOnline(root.getContext())) {
								realInternetBlocked[0] = true;
								rebuildDisplayGrid.accept(false, false);
								if (pullRefreshLayout != null) {
									refreshHandler.postDelayed(() -> pullRefreshLayout.stopRefreshing(), 140L);
								}
								return;
							}
							
							forYouItems.clear();
							newReleaseItems.clear();
							moodCards.clear();
							genreCards.clear();
							list_music.clear();
							
							if (data != null) {
								if (data.forYouItems != null) forYouItems.addAll(data.forYouItems);
								if (data.newReleases != null) newReleaseItems.addAll(data.newReleases);
								if (data.moodCards != null) moodCards.addAll(data.moodCards);
								if (data.genreCards != null) genreCards.addAll(data.genreCards);
								if (data.allPlayableSongs != null) list_music.addAll(data.allPlayableSongs);
							}
							
							if (isForce) {
								java.util.Arrays.fill(tabScrollY, 0);
							}
							
							rebuildDisplayGrid.accept(true, isForce);
							if (pullRefreshLayout != null) {
								refreshHandler.postDelayed(() -> pullRefreshLayout.stopRefreshing(), 180L);
							}
						}
						
						@Override
						public void onError(String error) {
							if (reqGen != fetchGeneration[0] || !isAdded() || getView() == null) return;
							isFetchingExplore[0] = false;
							viewState.put("isFetching", false);
							if (!netChecker.isOnline(root.getContext())) {
								realInternetBlocked[0] = true;
							}
							nox.sound.pdv.SkeletonLoadingHelper.hide(layoutDiscoverySkeleton);
							rebuildDisplayGrid.accept(false, false);
							if (pullRefreshLayout != null) {
								refreshHandler.postDelayed(() -> pullRefreshLayout.stopRefreshing(), 180L);
							}
						}
					});
				}, () -> {
					if (reqGen != fetchGeneration[0] || !isAdded() || getView() == null) return;
					realInternetBlocked[0] = true;
					isFetchingExplore[0] = false;
					viewState.put("isFetching", false);
					nox.sound.pdv.SkeletonLoadingHelper.hide(layoutDiscoverySkeleton);
					if (pullRefreshLayout != null) {
						refreshHandler.postDelayed(() -> pullRefreshLayout.stopRefreshing(), 140L);
					}
					rebuildDisplayGrid.accept(false, false);
				});
			};
			
			final Runnable syncLoginAndReload = () -> {
				if (!isAdded() || getView() == null) return;
				boolean cur = nox.sound.pdv.YouTubeAccountManager.isLoggedIn(root.getContext());
				boolean prev = Boolean.TRUE.equals(viewState.get("lastLoginState"));
				if (cur != prev) {
					fetchGeneration[0]++;
					isFetchingExplore[0] = false;
					viewState.put("isFetching", false);
					viewState.put("lastLoginState", cur);
					viewState.put("activeTab", 0);
					lastRenderSig[0] = "";
					nox.sound.pdv.YouTubeLibraryManager.clearMemoryCache();
					java.util.Arrays.fill(tabScrollY, 0);
					list_music.clear();
					forYouItems.clear();
					newReleaseItems.clear();
					moodCards.clear();
					genreCards.clear();
					displayItems.clear();
					if (pullRefreshLayout != null) pullRefreshLayout.stopRefreshing();
					if (netChecker.isOnline(root.getContext())) {
						isFetchingExplore[0] = true;
						viewState.put("isFetching", true);
						rebuildDisplayGrid.accept(false, true);
						executeExploreLoad.accept(true);
					} else {
						realInternetBlocked[0] = true;
						rebuildDisplayGrid.accept(false, true);
					}
				}
			};
			
			// ==================== مراقبة الشبكة وتحديث حالة المشغل ====================
			final Runnable onNetLost = () -> {
				if (!isAdded() || getView() == null) return;
				if (!netChecker.isOnline(root.getContext())) {
					realInternetBlocked[0] = true;
					fetchGeneration[0]++;
					isFetchingExplore[0] = false;
					viewState.put("isFetching", false);
					nox.sound.pdv.SkeletonLoadingHelper.hide(layoutDiscoverySkeleton);
					if (pullRefreshLayout != null) pullRefreshLayout.stopRefreshing();
					rebuildDisplayGrid.accept(false, false);
				}
			};
			triggerOfflineStateRef[0] = onNetLost;
			
			final java.util.function.Consumer<Integer> onNetRestoredAttempt = new java.util.function.Consumer<Integer>() {
				@Override
				public void accept(Integer retryLeft) {
					if (!isAdded() || getView() == null) return;
					android.content.Context context = root.getContext();
					if (!netChecker.isOnline(context)) {
						if (retryLeft > 0) {
							refreshHandler.postDelayed(() -> accept(retryLeft - 1), 350L);
						}
						return;
					}
					if ((forYouItems.isEmpty() && newReleaseItems.isEmpty() && moodCards.isEmpty() && genreCards.isEmpty())
					|| realInternetBlocked[0]) {
						if (!isFetchingExplore[0]) {
							executeExploreLoad.accept(true);
						} else {
							rebuildDisplayGrid.accept(false, false);
						}
					} else {
						rebuildDisplayGrid.accept(false, false);
					}
				}
			};
			final Runnable triggerNetRestore = () -> onNetRestoredAttempt.accept(2);
			final Runnable triggerNetRestoreNow = () -> onNetRestoredAttempt.accept(0);
			
			final android.net.ConnectivityManager cm =
			(android.net.ConnectivityManager) ctx.getSystemService(android.content.Context.CONNECTIVITY_SERVICE);
			final android.net.ConnectivityManager.NetworkCallback[] activeNetCb = {null};
			final android.content.BroadcastReceiver[] activeNetRx = {null};
			
			final Runnable registerNetworkObserver = () -> {
				if (cm != null && android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.N) {
					if (activeNetCb[0] != null) return;
					android.net.ConnectivityManager.NetworkCallback cb = new android.net.ConnectivityManager.NetworkCallback() {
						@Override
						public void onAvailable(android.net.Network network) {
							refreshHandler.removeCallbacks(onNetLost);
							refreshHandler.removeCallbacks(triggerNetRestore);
							refreshHandler.removeCallbacks(triggerNetRestoreNow);
							refreshHandler.postDelayed(triggerNetRestore, 150L);
						}
						
						@Override
						public void onCapabilitiesChanged(android.net.Network network, android.net.NetworkCapabilities caps) {
							boolean usable = netChecker.isUsableCapabilities(caps);
							refreshHandler.removeCallbacks(onNetLost);
							refreshHandler.removeCallbacks(triggerNetRestore);
							refreshHandler.removeCallbacks(triggerNetRestoreNow);
							if (usable) {
								refreshHandler.postDelayed(triggerNetRestoreNow, 200L);
							} else {
								refreshHandler.postDelayed(onNetLost, 150L);
							}
						}
						
						@Override
						public void onLost(android.net.Network network) {
							refreshHandler.removeCallbacks(triggerNetRestore);
							refreshHandler.removeCallbacks(triggerNetRestoreNow);
							refreshHandler.removeCallbacks(onNetLost);
							refreshHandler.postDelayed(onNetLost, 120L);
						}
					};
					try {
						cm.registerDefaultNetworkCallback(cb);
						activeNetCb[0] = cb;
					} catch (Exception ignored) {}
				} else {
					if (activeNetRx[0] != null) return;
					android.content.BroadcastReceiver rx = new android.content.BroadcastReceiver() {
						@Override
						public void onReceive(android.content.Context context, android.content.Intent intent) {
							refreshHandler.removeCallbacks(onNetLost);
							refreshHandler.removeCallbacks(triggerNetRestore);
							refreshHandler.removeCallbacks(triggerNetRestoreNow);
							if (netChecker.isOnline(context)) {
								refreshHandler.post(() -> onNetRestoredAttempt.accept(1));
							} else {
								refreshHandler.postDelayed(onNetLost, 120L);
							}
						}
					};
					try {
						ctx.registerReceiver(rx, new android.content.IntentFilter(android.net.ConnectivityManager.CONNECTIVITY_ACTION));
						activeNetRx[0] = rx;
					} catch (Exception ignored) {}
				}
			};
			
			final Runnable unregisterNetworkObserver = () -> {
				if (cm != null && activeNetCb[0] != null && android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.N) {
					try {
						cm.unregisterNetworkCallback(activeNetCb[0]);
					} catch (Exception ignored) {}
					activeNetCb[0] = null;
				}
				if (activeNetRx[0] != null) {
					try {
						ctx.unregisterReceiver(activeNetRx[0]);
					} catch (Exception ignored) {}
					activeNetRx[0] = null;
				}
			};
			
			registerNetworkObserver.run();
			
			final android.content.BroadcastReceiver playerSyncReceiver = new android.content.BroadcastReceiver() {
				@Override
				public void onReceive(android.content.Context context, android.content.Intent intent) {
					if (!isAdded() || getView() == null) return;
					adapter.updatePlayingState();
				}
			};
			android.content.IntentFilter uiFilter = new android.content.IntentFilter("MFLOW_UPDATE_PLAYER_UI");
			if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.TIRAMISU) {
				ctx.registerReceiver(playerSyncReceiver, uiFilter, android.content.Context.RECEIVER_EXPORTED);
			} else {
				ctx.registerReceiver(playerSyncReceiver, uiFilter);
			}
			
			if (pullRefreshLayout != null) {
				pullRefreshLayout.setOnRefreshListener(() -> executeExploreLoad.accept(true));
			}
			if (noMusicFoundLayout != null) {
				noMusicFoundLayout.setOnClickListener(v -> executeExploreLoad.accept(true));
			}
			
			final android.view.ViewTreeObserver.OnWindowFocusChangeListener windowFocusListener = hasFocus -> {
				if (hasFocus && isAdded() && getView() != null) {
					syncLoginAndReload.run();
					adapter.updatePlayingState();
					if (netChecker.isOnline(root.getContext())) {
						onNetRestoredAttempt.accept(0);
					} else {
						onNetLost.run();
					}
				}
			};
			root.getViewTreeObserver().addOnWindowFocusChangeListener(windowFocusListener);
			
			root.addOnAttachStateChangeListener(new android.view.View.OnAttachStateChangeListener() {
				@Override
				public void onViewAttachedToWindow(android.view.View v) {
					registerNetworkObserver.run();
					syncLoginAndReload.run();
					adapter.updatePlayingState();
					if (netChecker.isOnline(v.getContext())) {
						if (((forYouItems.isEmpty() && newReleaseItems.isEmpty() && moodCards.isEmpty() && genreCards.isEmpty()) || realInternetBlocked[0])
						&& !isFetchingExplore[0]) {
							executeExploreLoad.accept(false);
						} else {
							rebuildDisplayGrid.accept(false, false);
						}
					} else {
						onNetLost.run();
					}
				}
				
				@Override
				public void onViewDetachedFromWindow(android.view.View v) {
					if (playbackHelper.activeSongPopup != null && playbackHelper.activeSongPopup.isShowing()) {
						try { playbackHelper.activeSongPopup.dismiss(); } catch (Exception ignored) {}
					}
					if (playbackHelper.pendingQueueSwap != null) {
						playbackHelper.uiHandler.removeCallbacks(playbackHelper.pendingQueueSwap);
						playbackHelper.pendingQueueSwap = null;
					}
					try {
						v.getViewTreeObserver().removeOnWindowFocusChangeListener(windowFocusListener);
					} catch (Exception ignored) {}
					try {
						ctx.unregisterReceiver(playerSyncReceiver);
					} catch (Exception ignored) {}
					fetchGeneration[0]++;
					isFetchingExplore[0] = false;
					viewState.put("isFetching", false);
					netChecker.shutdown();
					nox.sound.pdv.SkeletonLoadingHelper.hide(layoutDiscoverySkeleton);
					mixManager.release();
					refreshHandler.removeCallbacksAndMessages(null);
					unregisterNetworkObserver.run();
				}
			});
			
			syncLoginAndReload.run();
			rebuildDisplayGrid.accept(false, true);
			if (netChecker.isOnline(ctx)
			&& ((forYouItems.isEmpty() && newReleaseItems.isEmpty() && moodCards.isEmpty() && genreCards.isEmpty()) || realInternetBlocked[0])
			&& !isFetchingExplore[0]) {
				executeExploreLoad.accept(false);
			}
		}
		
	}
}