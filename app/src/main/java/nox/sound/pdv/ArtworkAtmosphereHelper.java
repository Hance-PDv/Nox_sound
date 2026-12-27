package nox.sound.pdv;

import android.app.Activity;
import android.content.ContentUris;
import android.content.Context;
import android.content.ContextWrapper;
import android.graphics.Bitmap;
import android.graphics.Color;
import android.graphics.drawable.BitmapDrawable;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.LayerDrawable;
import android.graphics.drawable.TransitionDrawable;
import android.net.Uri;
import android.os.Build;
import android.util.LruCache;
import android.widget.ImageView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.core.graphics.ColorUtils;

import com.bumptech.glide.Glide;
import com.bumptech.glide.load.engine.DiskCacheStrategy;
import com.bumptech.glide.request.target.CustomTarget;
import com.bumptech.glide.request.transition.Transition;

import java.util.ArrayList;
import java.util.HashMap;

public final class ArtworkAtmosphereHelper {

    private static final int SAMPLE_SIZE = 64;
    private static final int GRID_SIZE = 16;
    private static final LruCache<String, AmbientPalette> PALETTE_CACHE = new LruCache<>(64);
    private static Bitmap sDefaultBitmap;

    public interface OnAmbientColorsListener {
        void onColorsReady(int topColor, int centerColor, int bottomColor, GradientDrawable gradientDrawable);
    }

    public static final class AmbientPalette {
        public final int topColor, centerColor, bottomColor;

        public AmbientPalette(int topColor, int centerColor, int bottomColor) {
            this.topColor = topColor;
            this.centerColor = centerColor;
            this.bottomColor = bottomColor;
        }

        public GradientDrawable toGradientDrawable() {
            return new GradientDrawable(
                    GradientDrawable.Orientation.TOP_BOTTOM,
                    new int[]{topColor, centerColor, bottomColor}
            );
        }
    }

    public static final class SurfaceTheme {
        public final int cardStart, cardEnd, glowColor, strokeColor, accentColor, opaqueNavColor;

        public SurfaceTheme(int cardStart, int cardEnd, int glowColor, int strokeColor, int accentColor, int opaqueNavColor) {
            this.cardStart = cardStart;
            this.cardEnd = cardEnd;
            this.glowColor = glowColor;
            this.strokeColor = strokeColor;
            this.accentColor = accentColor;
            this.opaqueNavColor = opaqueNavColor;
        }
    }

    private static final AmbientPalette FALLBACK_PALETTE = new AmbientPalette(0xFF1C1B1F, 0xFF141316, 0xFF0E0D10);

    private ArtworkAtmosphereHelper() {}

    public static void extractCurrentSongColors(
            @NonNull Context context,
            @Nullable ImageView currentAlbumImageView,
            @NonNull OnAmbientColorsListener listener
    ) {
        if (!isContextInvalid(context)) {
            extractGlideAmbientColors(context, resolveCurrentSongArtworkSource(context, currentAlbumImageView), listener);
        }
    }

    public static void extractGlideAmbientColors(
            @NonNull Context context,
            @Nullable Object imageSource,
            @NonNull OnAmbientColorsListener listener
    ) {
        if (isContextInvalid(context)) return;

        Object validSource = resolveValidSource(imageSource);
        if (validSource instanceof Integer && ((Integer) validSource) == R.drawable.default_music_image) {
            deliverPalette(listener, FALLBACK_PALETTE);
            return;
        }

        String cacheKey = buildCacheKey(validSource);
        if (cacheKey != null) {
            AmbientPalette cached = PALETTE_CACHE.get(cacheKey);
            if (cached != null) {
                deliverPalette(listener, cached);
                return;
            }
        }

        if (validSource instanceof Bitmap) {
            Bitmap bmp = (Bitmap) validSource;
            AmbientPalette palette = (!bmp.isRecycled() && !isDefaultBitmap(context, bmp))
                    ? computePaletteFromBitmap(bmp)
                    : FALLBACK_PALETTE;
            if (cacheKey != null && palette != FALLBACK_PALETTE) PALETTE_CACHE.put(cacheKey, palette);
            deliverPalette(listener, palette);
            return;
        }

        Glide.with(context)
                .asBitmap()
                .load(validSource)
                .override(SAMPLE_SIZE, SAMPLE_SIZE)
                .disallowHardwareConfig()
                .diskCacheStrategy(DiskCacheStrategy.AUTOMATIC)
                .into(new CustomTarget<Bitmap>() {
                    @Override
                    public void onResourceReady(@NonNull Bitmap res, @Nullable Transition<? super Bitmap> t) {
                        AmbientPalette palette = (!res.isRecycled() && res.getWidth() > 0 && !isDefaultBitmap(context, res))
                                ? computePaletteFromBitmap(res)
                                : FALLBACK_PALETTE;
                        if (cacheKey != null && palette != FALLBACK_PALETTE) PALETTE_CACHE.put(cacheKey, palette);
                        deliverPalette(listener, palette);
                    }

                    @Override
                    public void onLoadCleared(@Nullable Drawable p) {}

                    @Override
                    public void onLoadFailed(@Nullable Drawable e) {
                        deliverPalette(listener, FALLBACK_PALETTE);
                    }
                });
    }

    public static int computeVibrantAccent(int topColor, int centerColor, boolean isLight, int fallbackColor) {
        float[] hsv = new float[3];
        Color.colorToHSV(topColor, hsv);
        if (hsv[1] < 0.16f) {
            Color.colorToHSV(centerColor, hsv);
        }
        if (hsv[1] < 0.16f) {
            return fallbackColor != 0 ? fallbackColor : (isLight ? 0xFF475569 : 0xFF94A3B8);
        }

        if (isLight) {
            hsv[1] = Math.min(0.90f, Math.max(0.48f, hsv[1] * 1.18f));
            hsv[2] = Math.max(0.52f, Math.min(0.78f, hsv[2] * 1.65f));
        } else {
            hsv[1] = Math.min(0.85f, Math.max(0.45f, hsv[1] * 1.15f));
            hsv[2] = Math.max(0.78f, Math.min(0.95f, hsv[2] * 2.10f));
        }
        return Color.HSVToColor(hsv);
    }

    public static SurfaceTheme buildSurfaceTheme(int topColor, int centerColor, int bottomColor, boolean isLight, int fallbackAccent) {
        int defaultAccent = isLight ? 0xFF475569 : 0xFF94A3B8;
        int resolvedFallback = fallbackAccent != 0 ? fallbackAccent : defaultAccent;
        int accent = computeVibrantAccent(topColor, centerColor, isLight, resolvedFallback);

        int cardStart;
        int cardEnd;
        int stroke;

        if (isLight) {
            cardStart = ColorUtils.blendARGB(0xFFF4F6FA, accent, 0.14f);
            cardEnd = ColorUtils.blendARGB(0xFFECEFF5, accent, 0.10f);
            stroke = ColorUtils.blendARGB(0x160F172A, accent, 0.25f);
        } else {
            cardStart = ColorUtils.blendARGB(0xFF151922, accent, 0.20f);
            cardEnd = ColorUtils.blendARGB(0xFF0E1219, accent, 0.14f);
            stroke = ColorUtils.blendARGB(0x22FFFFFF, accent, 0.25f);
        }

        int glow = ColorUtils.setAlphaComponent(accent, isLight ? 84 : 136);
        return new SurfaceTheme(cardStart, cardEnd, glow, stroke, accent, ColorUtils.setAlphaComponent(cardEnd, 255));
    }

    public static void clearCache() {
        PALETTE_CACHE.evictAll();
    }

    private static AmbientPalette computePaletteFromBitmap(@NonNull Bitmap source) {
        Bitmap software = (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && source.getConfig() == Bitmap.Config.HARDWARE)
                ? source.copy(Bitmap.Config.ARGB_8888, false)
                : source;
        if (software == null || software.isRecycled()) return FALLBACK_PALETTE;

        Bitmap tiny = null;
        try {
            tiny = (software.getWidth() == GRID_SIZE && software.getHeight() == GRID_SIZE)
                    ? software
                    : Bitmap.createScaledBitmap(software, GRID_SIZE, GRID_SIZE, true);

            long rAll = 0, gAll = 0, bAll = 0, countAll = 0;
            int bestVibrantColor = 0;
            float bestSaturation = -1f;
            float[] hsv = new float[3];

            for (int y = 1; y < GRID_SIZE - 1; y++) {
                for (int x = 1; x < GRID_SIZE - 1; x++) {
                    int px = tiny.getPixel(x, y);
                    int r = Color.red(px);
                    int g = Color.green(px);
                    int b = Color.blue(px);
                    rAll += r;
                    gAll += g;
                    bAll += b;
                    countAll++;

                    Color.RGBToHSV(r, g, b, hsv);
                    if (hsv[2] > 0.22f && hsv[2] < 0.94f && hsv[1] > bestSaturation) {
                        bestSaturation = hsv[1];
                        bestVibrantColor = px;
                    }
                }
            }

            int avgColor = countAll > 0
                    ? Color.rgb((int) (rAll / countAll), (int) (gAll / countAll), (int) (bAll / countAll))
                    : 0xFF334155;
            int vibrantColor = (bestSaturation > 0.18f && bestVibrantColor != 0) ? bestVibrantColor : avgColor;

            int bottomColor = ColorUtils.blendARGB(0xFF080B10, avgColor, 0.16f);
            int centerColor = ColorUtils.blendARGB(bottomColor, avgColor, 0.22f);
            int topColor = ColorUtils.blendARGB(bottomColor, vibrantColor, 0.34f);

            return new AmbientPalette(topColor, centerColor, bottomColor);
        } catch (Exception ignored) {
            return FALLBACK_PALETTE;
        } finally {
            if (tiny != null && tiny != software && !tiny.isRecycled()) tiny.recycle();
            if (software != source && !software.isRecycled()) software.recycle();
        }
    }

    private static Object resolveCurrentSongArtworkSource(@NonNull Context context, @Nullable ImageView iv) {
        if (iv != null) {
            Drawable d = unwrapLastLayer(iv.getDrawable());
            if (d instanceof BitmapDrawable) {
                Bitmap b = ((BitmapDrawable) d).getBitmap();
                if (b != null && !b.isRecycled() && b.getWidth() > 0 && !isDefaultBitmap(context, b)) {
                    return b;
                }
            }
        }
        ArrayList<HashMap<String, Object>> list = (MusicService.songList != null && !MusicService.songList.isEmpty())
                ? MusicService.songList : MusicCache.getSongs(context);
        int idx = MusicService.currentIndex >= 0 ? MusicService.currentIndex : new PlaybackStateManager(context).getLastIndex();

        if (list != null && idx >= 0 && idx < list.size() && list.get(idx) != null) {
            HashMap<String, Object> song = list.get(idx);
            Object art = song.get("artwork_url") != null ? song.get("artwork_url") : song.get("artwork");
            if (art != null && !art.toString().trim().isEmpty() && !"null".equalsIgnoreCase(art.toString().trim())) {
                return art.toString().trim();
            }
            if (song.get("album_id") != null) {
                try {
                    long id = Long.parseLong(song.get("album_id").toString());
                    if (id > 0L) return ContentUris.withAppendedId(Uri.parse("content://media/external/audio/albumart"), id);
                } catch (Exception ignored) {}
            }
        }
        return R.drawable.default_music_image;
    }

    private static boolean isDefaultBitmap(@NonNull Context context, @Nullable Bitmap bmp) {
        if (bmp == null || bmp.isRecycled()) return true;
        if (sDefaultBitmap == null || sDefaultBitmap.isRecycled()) {
            Drawable raw = ContextCompat.getDrawable(context.getApplicationContext(), R.drawable.default_music_image);
            if (raw instanceof BitmapDrawable) {
                sDefaultBitmap = ((BitmapDrawable) raw).getBitmap();
            }
        }
        if (sDefaultBitmap != null && !sDefaultBitmap.isRecycled()) {
            if (bmp == sDefaultBitmap) return true;
            if (bmp.getWidth() == sDefaultBitmap.getWidth()
                    && bmp.getHeight() == sDefaultBitmap.getHeight()
                    && bmp.sameAs(sDefaultBitmap)) {
                return true;
            }
        }
        return false;
    }

    private static void deliverPalette(@NonNull OnAmbientColorsListener l, @NonNull AmbientPalette p) {
        l.onColorsReady(p.topColor, p.centerColor, p.bottomColor, p.toGradientDrawable());
    }

    @Nullable
    private static String buildCacheKey(@Nullable Object src) {
        if (src instanceof String) return "url:" + src;
        if (src instanceof Integer) return "res:" + src;
        if (src instanceof Uri) return "uri:" + src;
        if (src instanceof Bitmap && !((Bitmap) src).isRecycled()) {
            return "bmp:" + System.identityHashCode(src) + ":" + ((Bitmap) src).getGenerationId();
        }
        return src != null ? "obj:" + src.hashCode() : null;
    }

    @NonNull
    private static Object resolveValidSource(@Nullable Object src) {
        if (src == null) return R.drawable.default_music_image;
        if (src instanceof Bitmap && ((Bitmap) src).isRecycled()) return R.drawable.default_music_image;
        if (src instanceof String && ((String) src).trim().isEmpty()) return R.drawable.default_music_image;
        return src;
    }

    @Nullable
    private static Drawable unwrapLastLayer(@Nullable Drawable d) {
        if (d instanceof TransitionDrawable) {
            int count = ((TransitionDrawable) d).getNumberOfLayers();
            if (count > 0) return unwrapLastLayer(((TransitionDrawable) d).getDrawable(count - 1));
        }
        if (d instanceof LayerDrawable) {
            int count = ((LayerDrawable) d).getNumberOfLayers();
            if (count > 0) return unwrapLastLayer(((LayerDrawable) d).getDrawable(count - 1));
        }
        return d;
    }

    private static boolean isContextInvalid(@Nullable Context ctx) {
        if (ctx == null) return true;
        if (ctx instanceof Activity) return ((Activity) ctx).isFinishing() || ((Activity) ctx).isDestroyed();
        return (ctx instanceof ContextWrapper) && isContextInvalid(((ContextWrapper) ctx).getBaseContext());
    }
}
