package nox.sound.pdv;

import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.net.ConnectivityManager;
import android.net.NetworkCapabilities;
import android.os.Handler;
import android.os.Looper;

import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.core.graphics.ColorUtils;

import org.json.JSONObject;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class MixManager {

    public static final int MAX_MIX_TRACKS = 12;
    private static final int MAX_ALBUM_TRACKS = 50;
    private static final int DEFAULT_GRAD_START = 0xFF283854;
    private static final int DEFAULT_GRAD_END = 0xFF121929;
    private static final String SONG_SEARCH_PARAMS = "EgWKAQIIAWoKEAMQBBAJEAoQBQ%3D%3D";
    private static final Pattern YT_ID_PATTERN = Pattern.compile("(?:v=|youtu\\.be/|embed/|shorts/)([A-Za-z0-9_-]{11})");

    private static final String[][] MIX_EXTRA_KEYS = {
            {"title", "mix_title"},
            {"category_tag", "mix_category"},
            {"item_type", "mix_item_type"},
            {"search_query", "mix_query"},
            {"browseId", "mix_browse_id"},
            {"playlistId", "mix_playlist_id"},
            {"browse_params", "mix_browse_params"},
            {"artwork_url", "mix_artwork"}
    };

    private static HashMap<String, Object> pendingMixMeta;
    private static HashMap<String, Object> discoveryStateCache;

    private final Handler uiHandler = new Handler(Looper.getMainLooper());
    private int playClickGeneration = 0;
    private Runnable pendingQueueSwap;

    public interface OnMixTracksLoadedListener {
        void onTracksLoaded(ArrayList<HashMap<String, Object>> tracks);
        void onError(String message);
    }

    public static HashMap<String, Object> getDiscoveryState() {
        if (discoveryStateCache == null) {
            discoveryStateCache = new HashMap<>();
            discoveryStateCache.put("activeTab", 0);
            discoveryStateCache.put("tabScrollY", new int[]{0, 0, 0, 0});
            discoveryStateCache.put("forYouItems", new ArrayList<HashMap<String, Object>>());
            discoveryStateCache.put("newReleaseItems", new ArrayList<HashMap<String, Object>>());
            discoveryStateCache.put("moodCards", new ArrayList<HashMap<String, Object>>());
            discoveryStateCache.put("genreCards", new ArrayList<HashMap<String, Object>>());
            discoveryStateCache.put("isFetching", false);
        }
        return discoveryStateCache;
    }

    public static void clearDiscoveryState() {
        discoveryStateCache = null;
        pendingMixMeta = null;
    }

    public static void openMix(Context context, HashMap<String, Object> mixMeta) {
        openMix(context, mixMeta, null);
    }

    public static void openMix(Context context, HashMap<String, Object> mixMeta, @Nullable List<HashMap<String, Object>> fallbackSongs) {
        if (context == null || mixMeta == null) return;

        final Context appCtx = context.getApplicationContext();
        HashMap<String, Object> metaCopy = new HashMap<>(mixMeta);
        String itemType = str(metaCopy, "item_type");
        String playlistId = str(metaCopy, "playlistId");
        String browseId = resolveBrowseId(str(metaCopy, "browseId"), playlistId);
        String videoId = str(metaCopy, "videoId");
        boolean isSingle = Boolean.TRUE.equals(metaCopy.get("is_single_release")) || "single".equalsIgnoreCase(itemType);

        if ("song".equalsIgnoreCase(itemType) || isSingle) {
            if (!videoId.isEmpty()) {
                new MixManager().playQueue(appCtx, Collections.singletonList(metaCopy), 0, false);
                return;
            }
            if (isSingle && !browseId.isEmpty()) {
                YouTubeLibraryManager.fetchBrowseTracks(appCtx, browseId, str(metaCopy, "browse_params"), new YouTubeLibraryManager.OnSongsLoadedListener() {
                    @Override
                    public void onSongsLoaded(ArrayList<HashMap<String, Object>> songs) {
                        if (songs != null && !songs.isEmpty()) new MixManager().playQueue(appCtx, songs, 0, false);
                    }

                    @Override
                    public void onError(String error) {}
                });
                return;
            }
        }

        if (!browseId.isEmpty()) metaCopy.put("browseId", browseId);
        if (str(metaCopy, "category_tag").isEmpty()) {
            metaCopy.put("category_tag", "album".equalsIgnoreCase(itemType) ? "Album" : "Mix");
        }

        pendingMixMeta = metaCopy;

        Intent intent = new Intent(context, MixActivity.class);
        for (String[] pair : MIX_EXTRA_KEYS) {
            intent.putExtra(pair[1], str(metaCopy, pair[0]));
        }
        for (String gradKey : new String[]{"grad_start", "grad_end"}) {
            if (metaCopy.get(gradKey) instanceof Integer) {
                intent.putExtra(gradKey, (Integer) metaCopy.get(gradKey));
            }
        }
        context.startActivity(intent);
    }

    public static HashMap<String, Object> consumeMixMeta(@Nullable Intent intent) {
        HashMap<String, Object> result = new HashMap<>();
        if (pendingMixMeta != null) {
            result.putAll(pendingMixMeta);
            pendingMixMeta = null;
        }
        if (intent != null) {
            for (String[] pair : MIX_EXTRA_KEYS) {
                if (!result.containsKey(pair[0]) && intent.hasExtra(pair[1])) {
                    String v = intent.getStringExtra(pair[1]);
                    if (v != null) result.put(pair[0], v);
                }
            }
            if (!result.containsKey("grad_start") && intent.hasExtra("grad_start")) {
                result.put("grad_start", intent.getIntExtra("grad_start", DEFAULT_GRAD_START));
            }
            if (!result.containsKey("grad_end") && intent.hasExtra("grad_end")) {
                result.put("grad_end", intent.getIntExtra("grad_end", DEFAULT_GRAD_END));
            }
        }
        return result;
    }

    public static GradientDrawable buildCoverGradientDrawable(@Nullable Context context, @Nullable Bitmap bitmap, int fallbackStart, int fallbackEnd) {
        int bg = context != null ? ContextCompat.getColor(context, R.color.lumina_bg) : 0xFF10131A;
        int start = fallbackStart;
        int end = ColorUtils.setAlphaComponent(bg, 255);

        if (bitmap != null && !bitmap.isRecycled()) {
            Bitmap scaled = Bitmap.createScaledBitmap(bitmap, 24, 24, true);
            int[] pixels = new int[24 * 24];
            scaled.getPixels(pixels, 0, 24, 0, 0, 24, 24);
            if (scaled != bitmap) scaled.recycle();

            long r = 0, g = 0, b = 0;
            for (int px : pixels) {
                r += Color.red(px);
                g += Color.green(px);
                b += Color.blue(px);
            }
            float[] hsl = new float[3];
            ColorUtils.colorToHSL(Color.rgb((int) (r / pixels.length), (int) (g / pixels.length), (int) (b / pixels.length)), hsl);
            hsl[1] = Math.min(0.75f, Math.max(0.28f, hsl[1] * 1.15f));
            hsl[2] = Math.min(0.36f, Math.max(0.14f, hsl[2] * 0.85f));
            start = ColorUtils.setAlphaComponent(ColorUtils.HSLToColor(hsl), 215);
        }
        return new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, new int[]{start, end});
    }

    public void loadMixTracks(final Context context, final HashMap<String, Object> mixMeta, final OnMixTracksLoadedListener listener) {
        if (context == null || mixMeta == null) {
            if (listener != null) listener.onError("Invalid mix data");
            return;
        }

        final Context appCtx = context.getApplicationContext();
        final String playlistId = str(mixMeta, "playlistId");
        final String browseId = resolveBrowseId(str(mixMeta, "browseId"), playlistId);
        final String title = str(mixMeta, "title");
        final String artist = str(mixMeta, "artist");
        final boolean isAlbum = "album".equalsIgnoreCase(str(mixMeta, "item_type"))
                || browseId.startsWith("MPRE")
                || browseId.startsWith("VLOLAK5uy_")
                || playlistId.startsWith("OLAK5uy_");
        final int trackCap = isAlbum ? MAX_ALBUM_TRACKS : MAX_MIX_TRACKS;

        String rawQuery = str(mixMeta, "search_query");
        final String query = !rawQuery.isEmpty() ? rawQuery : (artist.isEmpty() ? title : (title + " " + artist));

        if (!browseId.isEmpty()) {
            YouTubeLibraryManager.fetchBrowseTracks(appCtx, browseId, str(mixMeta, "browse_params"), new YouTubeLibraryManager.OnSongsLoadedListener() {
                @Override
                public void onSongsLoaded(ArrayList<HashMap<String, Object>> songs) {
                    ArrayList<HashMap<String, Object>> capped = limitTracks(songs, trackCap);
                    if (!capped.isEmpty()) {
                        if (listener != null) listener.onTracksLoaded(capped);
                    } else if (!isAlbum && !query.isEmpty() && isNetworkAvailable(appCtx)) {
                        executeSearchFallback(appCtx, query, trackCap, listener);
                    } else if (listener != null) {
                        listener.onError("No tracks found");
                    }
                }

                @Override
                public void onError(String error) {
                    if (listener != null) listener.onError(error != null ? error : "Unable to load mix");
                }
            });
            return;
        }

        if (!isNetworkAvailable(appCtx)) {
            if (listener != null) listener.onError("No internet connection");
        } else if (isAlbum || query.isEmpty()) {
            if (listener != null) listener.onError("No tracks found");
        } else {
            executeSearchFallback(appCtx, query, trackCap, listener);
        }
    }

    private void executeSearchFallback(Context appCtx, String query, int trackCap, @Nullable OnMixTracksLoadedListener listener) {
        try {
            JSONObject payload = new JSONObject().put("query", query).put("params", SONG_SEARCH_PARAMS);
            YouTubeAccountManager.postPublicInnerTubeEndpoint(appCtx, "search", payload, new YouTubeAccountManager.OnInnerTubeResponseListener() {
                @Override
                public void onSuccess(JSONObject response) {
                    ArrayList<HashMap<String, Object>> parsed = new ArrayList<>();
                    YouTubeLibraryManager.collectItemsFromNode(response, parsed, new HashSet<>(), trackCap, true, false, true, true, "");
                    if (!parsed.isEmpty()) {
                        if (listener != null) listener.onTracksLoaded(parsed);
                    } else if (listener != null) {
                        listener.onError("No tracks found");
                    }
                }

                @Override
                public void onError(int statusCode, String error) {
                    if (listener != null) listener.onError(error != null ? error : "Search failed");
                }
            });
        } catch (Exception e) {
            if (listener != null) listener.onError("Search failed");
        }
    }

    public void playQueue(final Context context, final List<HashMap<String, Object>> tracks, final int startIndex, final boolean shuffleFirst) {
        if (context == null || tracks == null || tracks.isEmpty()) return;

        final ArrayList<HashMap<String, Object>> queue = limitTracks(tracks, MAX_ALBUM_TRACKS);
        if (queue.isEmpty()) return;

        int pos = Math.max(0, Math.min(startIndex, queue.size() - 1));
        if (shuffleFirst) {
            Collections.shuffle(queue);
            pos = 0;
        }

        final HashMap<String, Object> selected = queue.get(pos);
        if (selected == null) return;

        String vid = str(selected, "videoId");
        String media = !str(selected, "stream_url").isEmpty() ? str(selected, "stream_url") : str(selected, "path");

        if (vid.isEmpty()) {
            vid = extractYouTubeVideoId(media);
            if (!vid.isEmpty()) selected.put("videoId", vid);
        }
        if (media.isEmpty() && !vid.isEmpty()) {
            media = "https://www.youtube.com/watch?v=" + vid;
            selected.put("stream_url", media);
            selected.put("path", media);
        }
        if (media.isEmpty()) return;

        final int gen = ++playClickGeneration;
        if (pendingQueueSwap != null) {
            uiHandler.removeCallbacks(pendingQueueSwap);
            pendingQueueSwap = null;
        }

        MusicService.songList = new ArrayList<>(Collections.singletonList(selected));
        MusicService.currentIndex = 0;

        try {
            Intent playIntent = new Intent(context, MusicService.class)
                    .setAction("ACTION_PLAY")
                    .putExtra("index", 0)
                    .putExtra("path", media);
            ContextCompat.startForegroundService(context, playIntent);
        } catch (Exception ignored) {}

        final int finalIdx = pos;
        if (queue.size() > 1) {
            pendingQueueSwap = () -> {
                if (gen == playClickGeneration
                        && MusicService.songList != null
                        && MusicService.songList.size() == 1
                        && MusicService.songList.get(0) == selected) {
                    MusicService.songList = queue;
                    MusicService.currentIndex = finalIdx;
                }
            };
            uiHandler.postDelayed(pendingQueueSwap, 350L);
        }
    }

    public String getCurrentPlayingVideoId() {
        try {
            ArrayList<HashMap<String, Object>> list = MusicService.songList;
            int idx = MusicService.currentIndex;
            if (list != null && idx >= 0 && idx < list.size()) {
                return str(list.get(idx), "videoId");
            }
        } catch (Exception ignored) {}
        return "";
    }

    public void release() {
        if (pendingQueueSwap != null) {
            uiHandler.removeCallbacks(pendingQueueSwap);
            pendingQueueSwap = null;
        }
        uiHandler.removeCallbacksAndMessages(null);
    }

    // ==================== أدوات مساعدة داخلية ====================

    private static String resolveBrowseId(String browseId, String playlistId) {
        if (!browseId.isEmpty()) return browseId;
        if (playlistId.isEmpty()) return "";
        return playlistId.startsWith("VL") ? playlistId : ("VL" + playlistId);
    }

    private static boolean isNetworkAvailable(@Nullable Context context) {
        if (context == null) return false;
        try {
            ConnectivityManager cm = (ConnectivityManager) context.getSystemService(Context.CONNECTIVITY_SERVICE);
            if (cm == null) return false;
            NetworkCapabilities caps = cm.getNetworkCapabilities(cm.getActiveNetwork());
            return caps != null
                    && caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
                    && (caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)
                    || caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR)
                    || caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET)
                    || caps.hasTransport(NetworkCapabilities.TRANSPORT_VPN));
        } catch (Exception ignored) {
            return false;
        }
    }

    private static String extractYouTubeVideoId(@Nullable String raw) {
        if (raw == null || raw.trim().isEmpty()) return "";
        String s = raw.trim();
        if (s.matches("[A-Za-z0-9_-]{11}")) return s;
        Matcher m = YT_ID_PATTERN.matcher(s);
        return m.find() ? m.group(1) : "";
    }

    private static ArrayList<HashMap<String, Object>> limitTracks(@Nullable List<HashMap<String, Object>> src, int maxCount) {
        ArrayList<HashMap<String, Object>> out = new ArrayList<>();
        if (src == null) return out;
        Set<String> seen = new HashSet<>();
        for (HashMap<String, Object> item : src) {
            if (out.size() >= maxCount) break;
            if (item == null || "editorial".equals(str(item, "card_kind"))) continue;
            String vid = str(item, "videoId");
            if (!vid.isEmpty() && !seen.add(vid)) continue;
            out.add(item);
        }
        return out;
    }

    private static String str(@Nullable Map<String, Object> map, String key) {
        if (map == null || map.get(key) == null) return "";
        String v = String.valueOf(map.get(key)).trim();
        return "null".equalsIgnoreCase(v) ? "" : v;
    }
}
