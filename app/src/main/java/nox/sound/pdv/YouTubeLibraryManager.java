package nox.sound.pdv;

import android.content.Context;
import android.graphics.drawable.GradientDrawable;
import android.net.ConnectivityManager;
import android.net.Network;
import android.net.NetworkCapabilities;

import androidx.annotation.Nullable;
import androidx.core.graphics.ColorUtils;
import androidx.core.os.ConfigurationCompat;
import androidx.core.os.LocaleListCompat;

import com.tencent.mmkv.MMKV;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Consumer;
import java.util.function.Predicate;
import java.util.regex.Pattern;

public class YouTubeLibraryManager {

    public static final String BROWSE_HISTORY = "FEmusic_history";
    public static final String BROWSE_HOME = "FEmusic_home";
    public static final String BROWSE_LIKED = "FEmusic_liked_videos";
    public static final String BROWSE_DISCOVERY = "FEmusic_explore";
    public static final String BROWSE_NEW_RELEASES = "FEmusic_new_releases_albums";
    public static final String BROWSE_MOODS_AND_GENRES = "FEmusic_moods_and_genres";
    public static final String BROWSE_CHARTS = "FEmusic_charts";

    private static final String KEY_CACHED_REGION_CODE = "yt_cached_ip_region_code";
    private static final String KEY_CACHED_NETWORK_FP = "yt_cached_network_fp";
    private static final String KEY_CACHED_REGION_TS = "yt_cached_region_ts";

    private static final int HISTORY_LIMIT = 30;
    public static final int DISCOVERY_LIMIT = 20;
    public static final int MAX_MIX_CARDS = 12;
    private static final int BROWSE_TRACKS_LIMIT = 50;
    private static final int HOME_SHELVES_LIMIT = 12;
    private static final int[] HOME_SHELF_CAPS = {24, 14, 14, 14, 14, 14, 14, 14, 14, 14, 14, 14};
    private static final long MAX_SINGLE_TRACK_DURATION_MS = 15L * 60L * 1000L;
    private static final long BROWSE_CACHE_TTL_MS = 15L * 60L * 1000L;
    private static final long REGION_CACHE_TTL_MS = 30L * 60L * 1000L;
    private static final int MAX_BROWSE_CACHE_ENTRIES = 20;
    private static final String LIST_THUMB_SIZE = "=w320-h320";
    private static final String SONG_SEARCH_PARAMS = "EgWKAQIIAWoKEAMQBBAJEAoQBQ%3D%3D";

    private static final String[] ALBUM_HEADER_KEYS = {
            "musicDetailHeaderRenderer",
            "musicResponsiveHeaderRenderer",
            "musicEditablePlaylistDetailHeaderRenderer"
    };

    private static final Pattern DURATION_PATTERN = Pattern.compile("\\d{1,2}:\\d{2}(:\\d{2})?");
    private static final Pattern SONG_COUNT_PATTERN = Pattern.compile("\\d+\\s*(songs?|tracks?|أغاني|أغنية)");
    private static final Pattern THUMB_SIZE_PATTERN = Pattern.compile("=w\\d+-h\\d+");
    private static final Pattern TITLE_NOISE_PATTERN = Pattern.compile(
            "(?i)\\s*[\\(\\[](official\\s*(music\\s*)?(video|audio|lyric\\s*video|visualizer)|lyrics?|audio|hd|4k|explicit)[\\)\\]]"
    );
    private static final Pattern YT_MUSIC_SUFFIX_PATTERN = Pattern.compile("(?i)\\s*\\|\\s*youtube\\s*music$");
    private static final Pattern SHELF_PREFIX_PATTERN = Pattern.compile(
            "(?i)^(start radio from a song|discover the hits|don't miss a beat|tailored for you)\\s*[:•-]?\\s*"
    );
    private static final Pattern COMPILATION_COUNT_PATTERN = Pattern.compile(
            "(?i)(?:^|[\\s\\(\\[\\|\\-•:])(?:top|best|hits|mix|mashup|medley|nonstop|collection|playlist|أجمل|اجمل|أفضل|افضل|أقوى|اقوى|أشهر|اشهر|باقة|مجموعة)?\\s*(?:[1-9]\\d{1,2})\\s*(?:songs?|tracks?|hits?|mins?|minutes?|hours?|hrs?|أغنية|اغنية|أغاني|اغاني|تراك|مهرجان|مهرجانات|دقيقة|ساعة|ساعات)(?:$|[\\s\\)\\]\\|\\-•:])"
    );
    private static final Pattern COMPILATION_KEYWORD_PATTERN = Pattern.compile(
            "(?i)(?:^|[\\s\\(\\[\\|\\-•:])(?:non[\\s-]?stop(?:\\s+mix|\\s+hits|\\s+songs)?|mega[\\s-]?mix|dj\\s+mix|continuous\\s+mix|audio\\s+jukebox|jukebox|full\\s+album|mashup\\s+mix|compilation|songs?\\s+playlist|music\\s+mix|chill\\s+mix|workout\\s+mix|party\\s+mix|study\\s+mix|كوكتيل|تجميعة|بدون\\s+توقف|متواصلة|ساعة\\s+كاملة|ساعتين|ألبوم\\s+كامل|البوم\\s+كامل|ميكس\\s+أغاني|ميكس\\s+اغاني)(?:$|[\\s\\)\\]\\|\\-•:])"
    );

    private static final Set<String> SUBTITLE_SKIP_TOKENS = wordSet(
            "song", "single", "album", "ep", "playlist", "mix", "video", "music video",
            "youtube music", "various artists", "auto-generated",
            "أغنية", "أغنية منفردة", "ألبوم", "قائمة تشغيل"
    );
    private static final Set<String> LIVE_STRAPLINES = wordSet(
            "station", "stations", "live", "live now", "radio", "on air",
            "محطة", "محطات", "مباشر", "بث مباشر", "راديو"
    );
    private static final Set<String> LIVE_TITLES = wordSet(
            "live", "live now", "live streams", "stations", "live stations",
            "بث مباشر", "مباشر", "محطات مباشرة"
    );
    private static final Set<String> VIDEO_RUN_TOKENS = wordSet("video", "music video", "فيديو", "فيديو موسيقي");
    private static final Set<String> SINGLE_RELEASE_TOKENS = wordSet("single", "1 song", "1 track", "أغنية منفردة", "أغنية واحدة");
    private static final Set<String> ALBUM_SUBTITLE_TOKENS = wordSet("album", "ep", "ألبوم");
    private static final Set<String> COMPILATION_SEGMENT_TOKENS = wordSet("mix", "playlist", "compilation", "jukebox", "كوكتيل", "تجميعة");

    private static Set<String> wordSet(String... items) {
        return Collections.unmodifiableSet(new HashSet<>(Arrays.asList(items)));
    }

    public static class HomeShelf {
        public String title;
        public String strapline;
        public ArrayList<HashMap<String, Object>> items;

        public HomeShelf(String title, String strapline, ArrayList<HashMap<String, Object>> items) {
            this.title = title != null ? title : "";
            this.strapline = strapline != null ? strapline : "";
            this.items = items != null ? items : new ArrayList<>();
        }
    }

    public static class ExploreData {
        public ArrayList<HashMap<String, Object>> forYouItems = new ArrayList<>();
        public ArrayList<HashMap<String, Object>> newReleases = new ArrayList<>();
        public ArrayList<HashMap<String, Object>> moodCards = new ArrayList<>();
        public ArrayList<HashMap<String, Object>> genreCards = new ArrayList<>();
        public ArrayList<HashMap<String, Object>> allPlayableSongs = new ArrayList<>();
    }

    private static final class CachedBrowseEntry {
        final ArrayList<HashMap<String, Object>> tracks;
        final long timestampMs = System.currentTimeMillis();

        CachedBrowseEntry(ArrayList<HashMap<String, Object>> tracks) {
            this.tracks = tracks;
        }

        boolean isExpired() {
            return (System.currentTimeMillis() - timestampMs) > BROWSE_CACHE_TTL_MS;
        }
    }

    private static final ExecutorService REGION_EXECUTOR = Executors.newSingleThreadExecutor();

    private static volatile Context cachedAppContext;
    private static volatile String cachedIpRegionCode = "";
    private static volatile String cachedNetworkFingerprint = "";

    private static ArrayList<HashMap<String, Object>> cachedHistory;
    private static ArrayList<HomeShelf> cachedSmartShelves;
    private static ExploreData cachedExploreData;
    private static String cachedExploreStateKey = "";
    private static ArrayList<HashMap<String, Object>> cachedLikedSongs;
    private static String cachedLikedNextToken = "";

    private static final LinkedHashMap<String, CachedBrowseEntry> cachedBrowseTracks =
            new LinkedHashMap<String, CachedBrowseEntry>(MAX_BROWSE_CACHE_ENTRIES + 2, 0.75f, true) {
                @Override
                protected boolean removeEldestEntry(Map.Entry<String, CachedBrowseEntry> eldest) {
                    return size() > MAX_BROWSE_CACHE_ENTRIES;
                }
            };

    private static final Object REQUEST_LOCK = new Object();
    private static final List<OnSmartHomeLoadedListener> inFlightHomeListeners = new ArrayList<>();
    private static final List<OnExploreLoadedListener> inFlightExploreListeners = new ArrayList<>();
    private static final Map<String, List<OnSongsLoadedListener>> inFlightBrowseListeners = new HashMap<>();

    public interface OnSongsLoadedListener {
        void onSongsLoaded(ArrayList<HashMap<String, Object>> songs);
        void onError(String error);
    }

    public interface OnSmartHomeLoadedListener {
        void onSmartHomeLoaded(ArrayList<HomeShelf> shelves);
        void onError(String error);
    }

    public interface OnExploreLoadedListener {
        void onExploreLoaded(ExploreData data);
        void onError(String error);
    }

    public interface OnPagedSongsLoadedListener {
        void onPageLoaded(ArrayList<HashMap<String, Object>> newSongs, String nextContinuationToken);
        void onError(String error);
    }

    @Nullable
    private static Context resolveContext(@Nullable Context context) {
        if (context != null) cachedAppContext = context.getApplicationContext();
        return cachedAppContext;
    }

    @Nullable
    private static MMKV getCacheVault(@Nullable Context context) {
        Context appCtx = resolveContext(context);
        return appCtx != null ? NoxVault.cache(appCtx) : null;
    }

    @Nullable
    private static ConnectivityManager getConnectivityManager(@Nullable Context context) {
        Context appCtx = resolveContext(context);
        if (appCtx == null) return null;
        try {
            return (ConnectivityManager) appCtx.getSystemService(Context.CONNECTIVITY_SERVICE);
        } catch (Exception ignored) {
            return null;
        }
    }

    private static boolean isValidIsoCountry(@Nullable String code) {
        if (code == null) return false;
        String c = code.trim().toUpperCase(Locale.US);
        return c.length() == 2
                && c.charAt(0) >= 'A' && c.charAt(0) <= 'Z'
                && c.charAt(1) >= 'A' && c.charAt(1) <= 'Z'
                && !"ZZ".equals(c) && !"XA".equals(c) && !"XB".equals(c);
    }

    private static String getNetworkFingerprint(@Nullable Context context) {
        ConnectivityManager cm = getConnectivityManager(context);
        if (cm == null) return "none";
        try {
            Network net = cm.getActiveNetwork();
            if (net == null) return "offline";
            NetworkCapabilities caps = cm.getNetworkCapabilities(net);
            boolean vpn = caps != null && caps.hasTransport(NetworkCapabilities.TRANSPORT_VPN);
            boolean wifi = caps != null && caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI);
            boolean cell = caps != null && caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR);
            return net + "|vpn=" + vpn + "|w=" + wifi + "|c=" + cell;
        } catch (Exception ignored) {
            return "unknown";
        }
    }

    private static String getPersistedRegionForFingerprint(@Nullable Context context, String currentFp) {
        if (currentFp == null || currentFp.isEmpty() || "offline".equals(currentFp) || "none".equals(currentFp)) {
            return "";
        }
        if (currentFp.equals(cachedNetworkFingerprint) && isValidIsoCountry(cachedIpRegionCode)) {
            return cachedIpRegionCode;
        }
        MMKV cache = getCacheVault(context);
        if (cache == null) return "";

        long savedTs = cache.decodeLong(KEY_CACHED_REGION_TS, 0L);
        if (savedTs <= 0L || (System.currentTimeMillis() - savedTs) > REGION_CACHE_TTL_MS) {
            return "";
        }
        String savedFp = cache.decodeString(KEY_CACHED_NETWORK_FP, "");
        String savedCode = cache.decodeString(KEY_CACHED_REGION_CODE, "");
        if (currentFp.equals(savedFp) && isValidIsoCountry(savedCode)) {
            cachedNetworkFingerprint = savedFp;
            cachedIpRegionCode = savedCode;
            return savedCode;
        }
        return "";
    }

    private static void saveRegionState(@Nullable Context context, String regionCode, @Nullable String netFp) {
        if (!isValidIsoCountry(regionCode)) return;
        cachedIpRegionCode = regionCode;
        cachedNetworkFingerprint = netFp != null ? netFp : "";
        MMKV cache = getCacheVault(context);
        if (cache != null) {
            cache.encode(KEY_CACHED_REGION_CODE, regionCode);
            cache.encode(KEY_CACHED_NETWORK_FP, cachedNetworkFingerprint);
            cache.encode(KEY_CACHED_REGION_TS, System.currentTimeMillis());
        }
    }

    public static String getCurrentRegionCode(Context context) {
        Context appCtx = resolveContext(context);
        String fp = getNetworkFingerprint(appCtx);
        String cached = getPersistedRegionForFingerprint(appCtx, fp);
        return isValidIsoCountry(cached) ? cached : resolveLocaleFallbackCountry(appCtx);
    }

    private static String resolveLocaleFallbackCountry(@Nullable Context context) {
        Context appCtx = resolveContext(context);
        if (appCtx != null) {
            try {
                LocaleListCompat locales = ConfigurationCompat.getLocales(appCtx.getResources().getConfiguration());
                for (int i = 0; i < locales.size(); i++) {
                    Locale loc = locales.get(i);
                    if (loc != null && isValidIsoCountry(loc.getCountry())) {
                        return loc.getCountry().trim().toUpperCase(Locale.US);
                    }
                }
            } catch (Throwable ignored) {}
        }
        String def = Locale.getDefault().getCountry();
        return isValidIsoCountry(def) ? def.trim().toUpperCase(Locale.US) : "";
    }

    private static void resolveNetworkIpRegionAsync(@Nullable Context context, Consumer<String> onResolved) {
        final Context appCtx = resolveContext(context);
        final String currentFp = getNetworkFingerprint(appCtx);
        String persisted = getPersistedRegionForFingerprint(appCtx, currentFp);
        if (isValidIsoCountry(persisted)) {
            onResolved.accept(persisted);
            return;
        }

        REGION_EXECUTOR.execute(() -> {
            String detected = fetchCountryFromTraceEndpoint("https://www.cloudflare.com/cdn-cgi/trace");
            if (!isValidIsoCountry(detected)) {
                detected = fetchCountryFromTraceEndpoint("https://1.1.1.1/cdn-cgi/trace");
            }
            if (isValidIsoCountry(detected)) {
                saveRegionState(appCtx, detected, currentFp);
                onResolved.accept(detected);
            } else {
                onResolved.accept(resolveLocaleFallbackCountry(appCtx));
            }
        });
    }

    private static String fetchCountryFromTraceEndpoint(String traceUrl) {
        HttpURLConnection conn = null;
        try {
            conn = (HttpURLConnection) new URL(traceUrl).openConnection();
            conn.setRequestMethod("GET");
            conn.setConnectTimeout(1500);
            conn.setReadTimeout(1500);
            conn.setUseCaches(false);
            if (conn.getResponseCode() == 200) {
                try (BufferedReader reader = new BufferedReader(
                        new InputStreamReader(conn.getInputStream(), StandardCharsets.UTF_8))) {
                    String line;
                    while ((line = reader.readLine()) != null) {
                        if (line.startsWith("loc=")) {
                            String code = line.substring(4).trim().toUpperCase(Locale.US);
                            if (isValidIsoCountry(code)) return code;
                        }
                    }
                }
            }
        } catch (Exception ignored) {
        } finally {
            if (conn != null) conn.disconnect();
        }
        return "";
    }

    private static String extractYouTubeResponseGl(@Nullable JSONObject response) {
        if (response == null) return "";
        JSONObject respCtx = response.optJSONObject("responseContext");
        JSONArray params = respCtx != null ? respCtx.optJSONArray("serviceTrackingParams") : null;
        if (params == null) return "";
        for (int i = 0; i < params.length(); i++) {
            JSONObject service = params.optJSONObject(i);
            JSONArray kv = service != null ? service.optJSONArray("params") : null;
            if (kv == null) continue;
            for (int j = 0; j < kv.length(); j++) {
                JSONObject pair = kv.optJSONObject(j);
                if (pair == null) continue;
                String key = pair.optString("key", "");
                if ("gl".equalsIgnoreCase(key) || "country".equalsIgnoreCase(key)) {
                    String val = pair.optString("value", "").trim().toUpperCase(Locale.US);
                    if (isValidIsoCountry(val)) return val;
                }
            }
        }
        return "";
    }

    private static String getEnglishCountryName(String isoCode) {
        if (!isValidIsoCountry(isoCode)) return "";
        String display = new Locale("", isoCode).getDisplayCountry(Locale.ENGLISH).trim();
        return (!display.isEmpty() && !display.equalsIgnoreCase(isoCode)) ? display : "";
    }

    public static void clearMemoryCache() {
        cachedIpRegionCode = "";
        cachedNetworkFingerprint = "";
        cachedHistory = null;
        cachedSmartShelves = null;
        cachedExploreData = null;
        cachedExploreStateKey = "";
        cachedLikedSongs = null;
        cachedLikedNextToken = "";

        MMKV cache = getCacheVault(null);
        if (cache != null) {
            cache.removeValueForKey(KEY_CACHED_REGION_CODE);
            cache.removeValueForKey(KEY_CACHED_NETWORK_FP);
            cache.removeValueForKey(KEY_CACHED_REGION_TS);
        }

        synchronized (cachedBrowseTracks) {
            cachedBrowseTracks.clear();
        }
        synchronized (REQUEST_LOCK) {
            inFlightHomeListeners.clear();
            inFlightExploreListeners.clear();
            inFlightBrowseListeners.clear();
        }
        try {
            MixManager.clearDiscoveryState();
        } catch (Throwable ignored) {}
    }

    public static void clearPersistentHistory(Context context) {
        cachedHistory = null;
    }

    public static GradientDrawable createCoverGradient(String seedText) {
        int[][] palettes = {
                {0xFF3A4F7A, 0xFF1D263B}, {0xFF5C3D6E, 0xFF23192D}, {0xFF2B5B6C, 0xFF132A33},
                {0xFF6B444E, 0xFF2B1A1F}, {0xFF3B5E4D, 0xFF172820}, {0xFF4B4978, 0xFF1E1D33}
        };
        int hash = Math.abs((seedText != null && !seedText.isEmpty() ? seedText : "mix").hashCode());
        return new GradientDrawable(GradientDrawable.Orientation.TL_BR, palettes[hash % palettes.length]);
    }

    private static boolean isNetworkAvailable(@Nullable Context context) {
        Context appCtx = resolveContext(context);
        if (appCtx == null) return true;
        ConnectivityManager cm = getConnectivityManager(appCtx);
        if (cm == null) return false;
        try {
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

    private static <T> void notifyListeners(List<T> sourceList, Consumer<T> action) {
        List<T> waiters;
        synchronized (REQUEST_LOCK) {
            waiters = new ArrayList<>(sourceList);
            sourceList.clear();
        }
        for (T l : waiters) {
            if (l != null) action.accept(l);
        }
    }

    private static List<ArrayList<HashMap<String, Object>>> getAllCachedSongLists(boolean includeLiked) {
        List<ArrayList<HashMap<String, Object>>> lists = new ArrayList<>();
        if (cachedHistory != null) lists.add(cachedHistory);
        if (cachedExploreData != null) {
            lists.add(cachedExploreData.forYouItems);
            lists.add(cachedExploreData.newReleases);
            lists.add(cachedExploreData.allPlayableSongs);
        }
        if (includeLiked && cachedLikedSongs != null) lists.add(cachedLikedSongs);
        if (cachedSmartShelves != null) {
            for (HomeShelf shelf : cachedSmartShelves) {
                if (shelf != null && shelf.items != null) lists.add(shelf.items);
            }
        }
        synchronized (cachedBrowseTracks) {
            for (CachedBrowseEntry entry : cachedBrowseTracks.values()) {
                if (entry != null && entry.tracks != null) lists.add(entry.tracks);
            }
        }
        return lists;
    }

    private static void forEachMatchingSong(boolean includeLiked, String videoId, Consumer<HashMap<String, Object>> action) {
        for (ArrayList<HashMap<String, Object>> list : getAllCachedSongLists(includeLiked)) {
            for (HashMap<String, Object> song : list) {
                if (videoId.equals(getStr(song, "videoId"))) action.accept(song);
            }
        }
    }

    public static void onSongLikeChanged(String videoId, boolean liked) {
        if (videoId == null || videoId.trim().isEmpty()) return;
        String cleanId = videoId.trim();

        forEachMatchingSong(false, cleanId, song -> song.put("is_liked", liked));

        if (cachedLikedSongs != null) {
            if (!liked) {
                cachedLikedSongs.removeIf(s -> cleanId.equals(getStr(s, "videoId")));
            } else {
                for (HashMap<String, Object> item : cachedLikedSongs) {
                    if (cleanId.equals(getStr(item, "videoId"))) {
                        item.put("is_liked", true);
                        return;
                    }
                }
                HashMap<String, Object> found = findSongInCaches(cleanId);
                if (found != null) {
                    HashMap<String, Object> copy = new HashMap<>(found);
                    copy.put("is_liked", true);
                    cachedLikedSongs.add(0, copy);
                }
            }
        }
    }

    public static void recordPlayedSongInHistoryCache(HashMap<String, Object> songMap) {
        recordPlayedSongInHistoryCache(cachedAppContext, songMap);
    }

    public static void recordPlayedSongInHistoryCache(Context context, HashMap<String, Object> songMap) {
        resolveContext(context);
        if (cachedHistory == null) return;
        String cleanId = getStr(songMap, "videoId");
        if (cleanId.isEmpty()) return;

        cachedHistory.removeIf(s -> cleanId.equals(getStr(s, "videoId")));
        cachedHistory.add(0, new HashMap<>(songMap));
        while (cachedHistory.size() > HISTORY_LIMIT) {
            cachedHistory.remove(cachedHistory.size() - 1);
        }
    }

    public static void updateCachedListsStreamUrl(String videoId, String newPlayablePath, long durationSeconds) {
        if (videoId == null || newPlayablePath == null) return;
        String cleanId = videoId.trim();
        forEachMatchingSong(true, cleanId, song -> {
            song.put("stream_url", newPlayablePath);
            song.put("path", newPlayablePath);
            if (durationSeconds > 0L) song.put("duration", durationSeconds * 1000L);
        });
    }

    private static ArrayList<HashMap<String, Object>> copyAndSyncSongs(@Nullable Context context, @Nullable List<HashMap<String, Object>> source) {
        Context appCtx = resolveContext(context);
        ArrayList<HashMap<String, Object>> copy = new ArrayList<>(source != null ? source.size() : 0);
        if (source == null) return copy;
        for (HashMap<String, Object> item : source) {
            if (item == null) continue;
            HashMap<String, Object> cloned = new HashMap<>(item);
            String vid = getStr(cloned, "videoId");
            if (!vid.isEmpty() && YouTubeAccountManager.isSongLiked(appCtx, vid)) cloned.put("is_liked", true);
            copy.add(cloned);
        }
        return copy;
    }

    @Nullable
    private static HashMap<String, Object> findSongInCaches(String videoId) {
        for (ArrayList<HashMap<String, Object>> pool : getAllCachedSongLists(false)) {
            for (HashMap<String, Object> item : pool) {
                if (videoId.equals(getStr(item, "videoId"))) return item;
            }
        }
        return null;
    }

    public static void fetchSmartHome(Context context, boolean forceRefresh, OnSmartHomeLoadedListener listener) {
        final Context appCtx = resolveContext(context);

        if (!forceRefresh && cachedSmartShelves != null && !cachedSmartShelves.isEmpty()) {
            if (listener != null) listener.onSmartHomeLoaded(copyAndSyncShelves(appCtx, cachedSmartShelves));
            return;
        }
        if (!isNetworkAvailable(appCtx)) {
            if (listener != null) listener.onError("No internet connection");
            return;
        }

        final boolean shouldStartNetwork;
        synchronized (REQUEST_LOCK) {
            shouldStartNetwork = inFlightHomeListeners.isEmpty();
            if (listener != null) inFlightHomeListeners.add(listener);
        }
        if (!shouldStartNetwork) return;

        resolveNetworkIpRegionAsync(appCtx, resolvedRegion -> {
            YouTubeAccountManager.postPublicInnerTubeBrowse(appCtx, BROWSE_HOME, new YouTubeAccountManager.OnInnerTubeResponseListener() {
                @Override
                public void onSuccess(JSONObject response) {
                    String ytGl = extractYouTubeResponseGl(response);
                    if (isValidIsoCountry(ytGl)) {
                        saveRegionState(appCtx, ytGl, getNetworkFingerprint(appCtx));
                    }

                    ArrayList<HomeShelf> shelves = new ArrayList<>();
                    Set<String> seenKeys = new HashSet<>();
                    Set<String> seenTitles = new HashSet<>();
                    collectSmartShelves(response, shelves, seenKeys, seenTitles, HOME_SHELVES_LIMIT);

                    String nextToken = findNextContinuationToken(response);
                    if (!nextToken.isEmpty() && shelves.size() < HOME_SHELVES_LIMIT) {
                        fetchSmartHomeContinuation(appCtx, nextToken, shelves, seenKeys, seenTitles, 2);
                    } else {
                        cachedSmartShelves = shelves;
                        notifyListeners(inFlightHomeListeners, l -> l.onSmartHomeLoaded(copyAndSyncShelves(appCtx, shelves)));
                    }
                }

                @Override
                public void onError(int statusCode, String error) {
                    notifyListeners(inFlightHomeListeners, l -> l.onError(error));
                }
            });
        });
    }

    private static void fetchSmartHomeContinuation(@Nullable Context appCtx, String continuationToken,
                                                   ArrayList<HomeShelf> shelves, Set<String> seenKeys,
                                                   Set<String> seenTitles, int remainingPages) {
        JSONObject payload = new JSONObject();
        try {
            payload.put("continuation", continuationToken);
        } catch (Exception ignored) {}

        YouTubeAccountManager.postPublicInnerTubeEndpoint(appCtx, "browse", payload, new YouTubeAccountManager.OnInnerTubeResponseListener() {
            @Override
            public void onSuccess(JSONObject response) {
                collectSmartShelves(response, shelves, seenKeys, seenTitles, HOME_SHELVES_LIMIT);
                String nextToken = findNextContinuationToken(response);
                if (remainingPages > 1 && !nextToken.isEmpty() && !nextToken.equals(continuationToken) && shelves.size() < HOME_SHELVES_LIMIT) {
                    fetchSmartHomeContinuation(appCtx, nextToken, shelves, seenKeys, seenTitles, remainingPages - 1);
                } else {
                    cachedSmartShelves = shelves;
                    notifyListeners(inFlightHomeListeners, l -> l.onSmartHomeLoaded(copyAndSyncShelves(appCtx, shelves)));
                }
            }

            @Override
            public void onError(int statusCode, String error) {
                cachedSmartShelves = shelves;
                notifyListeners(inFlightHomeListeners, l -> l.onSmartHomeLoaded(copyAndSyncShelves(appCtx, shelves)));
            }
        });
    }

    private static ArrayList<HomeShelf> copyAndSyncShelves(@Nullable Context context, List<HomeShelf> shelves) {
        ArrayList<HomeShelf> result = new ArrayList<>();
        for (HomeShelf shelf : shelves) {
            if (shelf != null && !isStationOrLiveShelf(shelf.title, shelf.strapline)) {
                result.add(new HomeShelf(shelf.title, shelf.strapline, copyAndSyncSongs(context, shelf.items)));
            }
        }
        return result;
    }

    public static void fetchBrowseTracks(Context context, String browseId, OnSongsLoadedListener listener) {
        fetchBrowseTracks(context, browseId, null, listener);
    }

    public static void fetchBrowseTracks(Context context, String browseId, @Nullable String browseParams, OnSongsLoadedListener listener) {
        if (browseId == null || browseId.trim().isEmpty()) {
            if (listener != null) listener.onError("Invalid browseId");
            return;
        }
        final Context appCtx = resolveContext(context);
        final String rawId = browseId.trim();
        final String normalizedId = isRawPlaylistId(rawId) ? ("VL" + rawId) : rawId;
        final String cleanParams = browseParams != null ? browseParams.trim() : "";
        final String cacheKey = normalizedId + "|" + cleanParams;
        final boolean isAlbumPage = normalizedId.startsWith("MPRE") || normalizedId.startsWith("VLOLAK5uy_");

        synchronized (cachedBrowseTracks) {
            CachedBrowseEntry cached = cachedBrowseTracks.get(cacheKey);
            if (cached != null && !cached.isExpired() && cached.tracks != null && !cached.tracks.isEmpty()) {
                if (listener != null) listener.onSongsLoaded(copyAndSyncSongs(appCtx, cached.tracks));
                return;
            }
        }
        if (!isNetworkAvailable(appCtx)) {
            if (listener != null) listener.onError("No internet connection");
            return;
        }

        final boolean shouldStartNetwork;
        synchronized (REQUEST_LOCK) {
            List<OnSongsLoadedListener> waiters = inFlightBrowseListeners.computeIfAbsent(cacheKey, k -> new ArrayList<>());
            shouldStartNetwork = waiters.isEmpty();
            if (listener != null) waiters.add(listener);
        }
        if (!shouldStartNetwork) return;

        YouTubeAccountManager.postPublicInnerTubeBrowse(appCtx, normalizedId, browseParams, new YouTubeAccountManager.OnInnerTubeResponseListener() {
            @Override
            public void onSuccess(JSONObject response) {
                ArrayList<HashMap<String, Object>> tracks = new ArrayList<>();
                Set<String> seenIds = new HashSet<>();

                if (isAlbumPage) {
                    extractAlbumOrPlaylistTracks(response, tracks, seenIds, BROWSE_TRACKS_LIMIT);
                    if (tracks.isEmpty()) {
                        String olakId = findAlbumPlaylistId(response);
                        String fallbackId = olakId.isEmpty() ? "" : (olakId.startsWith("VL") ? olakId : "VL" + olakId);
                        if (!fallbackId.isEmpty() && !fallbackId.equals(normalizedId)) {
                            fetchNestedBrowseFallback(appCtx, cacheKey, fallbackId, true, tracks, seenIds);
                            return;
                        }
                    }
                } else {
                    collectItemsFromNode(response, tracks, seenIds, BROWSE_TRACKS_LIMIT, true, false, true, false, "");
                    if (tracks.isEmpty() && !normalizedId.startsWith("VL")) {
                        String nestedPlaylistId = findFirstPlaylistBrowseId(response);
                        if (!nestedPlaylistId.isEmpty() && !nestedPlaylistId.equals(normalizedId)) {
                            fetchNestedBrowseFallback(appCtx, cacheKey, nestedPlaylistId, false, tracks, seenIds);
                            return;
                        }
                    }
                }
                completeBrowseRequest(appCtx, cacheKey, tracks, null);
            }

            @Override
            public void onError(int statusCode, String error) {
                completeBrowseRequest(appCtx, cacheKey, null, error);
            }
        });
    }

    private static void fetchNestedBrowseFallback(@Nullable Context appCtx, String cacheKey, String fallbackBrowseId,
                                                  boolean isAlbum, ArrayList<HashMap<String, Object>> tracks, Set<String> seenIds) {
        YouTubeAccountManager.postPublicInnerTubeBrowse(appCtx, fallbackBrowseId, null, new YouTubeAccountManager.OnInnerTubeResponseListener() {
            @Override
            public void onSuccess(JSONObject nestedRes) {
                if (isAlbum) extractAlbumOrPlaylistTracks(nestedRes, tracks, seenIds, BROWSE_TRACKS_LIMIT);
                else collectItemsFromNode(nestedRes, tracks, seenIds, BROWSE_TRACKS_LIMIT, true, false, true, false, "");
                completeBrowseRequest(appCtx, cacheKey, tracks, null);
            }

            @Override
            public void onError(int code, String err) {
                completeBrowseRequest(appCtx, cacheKey, tracks, null);
            }
        });
    }

    private static void completeBrowseRequest(@Nullable Context appCtx, String cacheKey, @Nullable ArrayList<HashMap<String, Object>> tracks, @Nullable String error) {
        if (tracks != null && !tracks.isEmpty()) {
            synchronized (cachedBrowseTracks) {
                cachedBrowseTracks.put(cacheKey, new CachedBrowseEntry(new ArrayList<>(tracks)));
            }
        }
        List<OnSongsLoadedListener> waiters;
        synchronized (REQUEST_LOCK) {
            waiters = inFlightBrowseListeners.remove(cacheKey);
        }
        if (waiters == null) return;
        for (OnSongsLoadedListener l : waiters) {
            if (l == null) continue;
            if (tracks != null) l.onSongsLoaded(copyAndSyncSongs(appCtx, tracks));
            else l.onError(error != null ? error : "Failed to load browse tracks");
        }
    }

    public static void fetchHistory(Context context, boolean forceRefresh, OnSongsLoadedListener listener) {
        final Context appCtx = resolveContext(context);

        if (!forceRefresh && cachedHistory != null && !cachedHistory.isEmpty()) {
            if (listener != null) listener.onSongsLoaded(copyAndSyncSongs(appCtx, cachedHistory));
            return;
        }
        if (appCtx == null || !YouTubeAccountManager.isLoggedIn(appCtx)) {
            cachedHistory = null;
            if (listener != null) listener.onSongsLoaded(new ArrayList<>());
            return;
        }
        if (!isNetworkAvailable(appCtx)) {
            if (listener != null) listener.onError("No internet connection");
            return;
        }

        YouTubeAccountManager.postInnerTubeBrowse(appCtx, BROWSE_HISTORY, new YouTubeAccountManager.OnInnerTubeResponseListener() {
            @Override
            public void onSuccess(JSONObject response) {
                ArrayList<HashMap<String, Object>> cloudExtracted = new ArrayList<>();
                collectItemsFromNode(response, cloudExtracted, new HashSet<>(), HISTORY_LIMIT, true, false, false, false, "");
                cachedHistory = cloudExtracted;
                if (listener != null) listener.onSongsLoaded(copyAndSyncSongs(appCtx, cloudExtracted));
            }

            @Override
            public void onError(int statusCode, String error) {
                if (listener != null) listener.onError(error);
            }
        });
    }

    public static void fetchLikedSongsPage(Context context, @Nullable String continuationToken, @Nullable Set<String> existingVideoIds, OnPagedSongsLoadedListener listener) {
        final Context appCtx = resolveContext(context);
        final boolean isFirstPage = (continuationToken == null || continuationToken.trim().isEmpty());

        if (isFirstPage && cachedLikedSongs != null && !cachedLikedSongs.isEmpty()) {
            if (existingVideoIds != null) {
                for (HashMap<String, Object> item : cachedLikedSongs) {
                    String vid = getStr(item, "videoId");
                    if (!vid.isEmpty()) existingVideoIds.add(vid);
                }
            }
            if (listener != null) {
                listener.onPageLoaded(copyAndSyncSongs(appCtx, cachedLikedSongs), cachedLikedNextToken != null ? cachedLikedNextToken : "");
            }
            return;
        }
        if (!isNetworkAvailable(appCtx)) {
            if (listener != null) listener.onError("No internet connection");
            return;
        }

        JSONObject payload = new JSONObject();
        try {
            if (!isFirstPage) payload.put("continuation", continuationToken.trim());
            else payload.put("browseId", BROWSE_LIKED);
        } catch (Exception ignored) {}

        YouTubeAccountManager.postInnerTubeEndpoint(appCtx, "browse", payload, new YouTubeAccountManager.OnInnerTubeResponseListener() {
            @Override
            public void onSuccess(JSONObject response) {
                Set<String> seenIds = existingVideoIds != null ? existingVideoIds : new HashSet<>();
                ArrayList<HashMap<String, Object>> pageSongs = new ArrayList<>();
                collectItemsFromNode(response, pageSongs, seenIds, 100, true, true, false, false, "");

                List<String> extractedIds = new ArrayList<>();
                for (HashMap<String, Object> s : pageSongs) {
                    String vid = getStr(s, "videoId");
                    if (!vid.isEmpty()) extractedIds.add(vid);
                }
                YouTubeAccountManager.markSongsLikedBulk(appCtx, extractedIds);

                String nextToken = findNextContinuationToken(response);
                if (nextToken.equals(continuationToken)) nextToken = "";

                if (isFirstPage) {
                    cachedLikedSongs = new ArrayList<>(pageSongs);
                    cachedLikedNextToken = nextToken;
                } else if (cachedLikedSongs != null) {
                    cachedLikedSongs.addAll(pageSongs);
                    cachedLikedNextToken = nextToken;
                }
                if (listener != null) listener.onPageLoaded(pageSongs, nextToken);
            }

            @Override
            public void onError(int statusCode, String error) {
                if (listener != null) listener.onError(error);
            }
        });
    }

    public static void fetchExploreData(Context context, boolean forceRefresh, OnExploreLoadedListener listener) {
        final Context appCtx = resolveContext(context);
        if (!isNetworkAvailable(appCtx)) {
            if (listener != null) listener.onError("No internet connection");
            return;
        }

        final boolean shouldStartNetwork;
        synchronized (REQUEST_LOCK) {
            shouldStartNetwork = inFlightExploreListeners.isEmpty();
            if (listener != null) inFlightExploreListeners.add(listener);
        }
        if (!shouldStartNetwork) return;

        resolveNetworkIpRegionAsync(appCtx, resolvedRegion -> {
            final boolean isLoggedIn = appCtx != null && YouTubeAccountManager.isLoggedIn(appCtx);
            final String netFp = getNetworkFingerprint(appCtx);
            final String exploreStateKey = isLoggedIn + "|" + resolvedRegion + "|" + netFp;

            if (!forceRefresh && cachedExploreData != null && exploreStateKey.equals(cachedExploreStateKey)
                    && (!cachedExploreData.forYouItems.isEmpty() || !cachedExploreData.newReleases.isEmpty())) {
                notifyListeners(inFlightExploreListeners, l -> l.onExploreLoaded(cloneExploreData(appCtx, cachedExploreData)));
                return;
            }

            final boolean reuseCachedHome = isLoggedIn && !forceRefresh && cachedSmartShelves != null && !cachedSmartShelves.isEmpty();
            final int totalCalls = reuseCachedHome ? 3 : 4;
            final JSONObject[] responses = new JSONObject[4];
            final String[] errors = new String[4];
            final AtomicInteger remaining = new AtomicInteger(totalCalls);

            final Runnable finalizeExplore = () -> {
                String ytDetectedGl = "";
                for (JSONObject r : responses) {
                    ytDetectedGl = extractYouTubeResponseGl(r);
                    if (isValidIsoCountry(ytDetectedGl)) {
                        saveRegionState(appCtx, ytDetectedGl, netFp);
                        break;
                    }
                }
                final String finalRegionCode = isValidIsoCountry(ytDetectedGl) ? ytDetectedGl : resolvedRegion;
                final String regionName = getEnglishCountryName(finalRegionCode);
                final String finalStateKey = isLoggedIn + "|" + finalRegionCode + "|" + netFp;

                ExploreData data = new ExploreData();
                Set<String> seenForYou = new HashSet<>();
                Set<String> seenNewRel = new HashSet<>();
                Set<String> seenPlayable = new HashSet<>();
                Set<String> seenMoods = new HashSet<>();
                Set<String> seenGenres = new HashSet<>();
                int[] mixCount = {0};

                if (responses[1] != null) {
                    parseMoodsAndGenresSections(responses[1], data.moodCards, data.genreCards, seenMoods, seenGenres);
                }
                if (!isLoggedIn && responses[3] != null) {
                    ArrayList<HashMap<String, Object>> chartItems = new ArrayList<>();
                    collectItemsFromNode(responses[3], chartItems, new HashSet<>(), DISCOVERY_LIMIT, false, false, true, true, regionName);
                    appendExploreItems(chartItems, data.forYouItems, seenForYou, data.allPlayableSongs, seenPlayable, mixCount, DISCOVERY_LIMIT, MAX_MIX_CARDS);
                }
                if (responses[0] != null) {
                    parseExploreRootResponse(responses[0], data, seenForYou, seenNewRel, seenPlayable, seenMoods, seenGenres, mixCount);
                }
                if (isLoggedIn && data.forYouItems.size() < DISCOVERY_LIMIT) {
                    if (reuseCachedHome && cachedSmartShelves != null) {
                        for (HomeShelf shelf : cachedSmartShelves) {
                            if (shelf == null || shelf.items == null || data.forYouItems.size() >= DISCOVERY_LIMIT) break;
                            appendExploreItems(shelf.items, data.forYouItems, seenForYou, data.allPlayableSongs, seenPlayable, mixCount, DISCOVERY_LIMIT, MAX_MIX_CARDS);
                        }
                    } else if (responses[3] != null) {
                        ArrayList<HashMap<String, Object>> homeItems = new ArrayList<>();
                        collectItemsFromNode(responses[3], homeItems, new HashSet<>(), DISCOVERY_LIMIT, false, false, true, true, "");
                        appendExploreItems(homeItems, data.forYouItems, seenForYou, data.allPlayableSongs, seenPlayable, mixCount, DISCOVERY_LIMIT, MAX_MIX_CARDS);
                    }
                }
                if (responses[2] != null) {
                    ArrayList<HashMap<String, Object>> nrTracks = new ArrayList<>();
                    collectItemsFromNode(responses[2], nrTracks, seenNewRel, DISCOVERY_LIMIT, true, false, true, true, "");
                    for (HashMap<String, Object> track : nrTracks) {
                        if (data.newReleases.size() >= DISCOVERY_LIMIT) break;
                        data.newReleases.add(track);
                        String key = buildItemUniqueKey(track);
                        if (!key.isEmpty() && seenForYou.add(key) && data.forYouItems.size() < DISCOVERY_LIMIT) {
                            data.forYouItems.add(track);
                        }
                        addIfPlayableSong(track, data.allPlayableSongs, seenPlayable);
                    }
                }

                boolean needTopFallback = !isLoggedIn && data.forYouItems.size() < DISCOVERY_LIMIT;
                boolean needNewFallback = data.newReleases.size() < DISCOVERY_LIMIT;

                if (!needTopFallback && !needNewFallback) {
                    completeExploreRequest(appCtx, data, finalStateKey, errors[0]);
                    return;
                }

                AtomicInteger fallbackRemaining = new AtomicInteger((needTopFallback ? 1 : 0) + (needNewFallback ? 1 : 0));
                Runnable finishAfterFallback = () -> completeExploreRequest(appCtx, data, finalStateKey, errors[0]);

                if (needTopFallback) {
                    String topQuery = regionName.isEmpty() ? "Top songs hits" : ("Top hits " + regionName);
                    postConditionalSongSearch(appCtx, topQuery, items -> {
                        synchronized (data) {
                            appendExploreItems(items, data.forYouItems, seenForYou, data.allPlayableSongs, seenPlayable, mixCount, DISCOVERY_LIMIT, MAX_MIX_CARDS);
                        }
                        if (fallbackRemaining.decrementAndGet() == 0) finishAfterFallback.run();
                    });
                }

                if (needNewFallback) {
                    String newSongsQuery = (!isLoggedIn && !regionName.isEmpty())
                            ? ("New songs " + regionName)
                            : "New music releases songs";
                    postConditionalSongSearch(appCtx, newSongsQuery, items -> {
                        synchronized (data) {
                            for (HashMap<String, Object> track : items) {
                                if (data.newReleases.size() >= DISCOVERY_LIMIT) break;
                                String vid = getStr(track, "videoId");
                                if (!vid.isEmpty() && seenNewRel.add(vid)) {
                                    data.newReleases.add(track);
                                    addIfPlayableSong(track, data.allPlayableSongs, seenPlayable);
                                }
                            }
                        }
                        if (fallbackRemaining.decrementAndGet() == 0) finishAfterFallback.run();
                    });
                }
            };

            YouTubeAccountManager.postPublicInnerTubeBrowse(appCtx, BROWSE_DISCOVERY, createIndexedListener(0, responses, errors, remaining, finalizeExplore));
            YouTubeAccountManager.postPublicInnerTubeBrowse(appCtx, BROWSE_MOODS_AND_GENRES, createIndexedListener(1, responses, errors, remaining, finalizeExplore));
            YouTubeAccountManager.postPublicInnerTubeBrowse(appCtx, BROWSE_NEW_RELEASES, createIndexedListener(2, responses, errors, remaining, finalizeExplore));
            if (!reuseCachedHome) {
                YouTubeAccountManager.postPublicInnerTubeBrowse(appCtx, isLoggedIn ? BROWSE_HOME : BROWSE_CHARTS, createIndexedListener(3, responses, errors, remaining, finalizeExplore));
            }
        });
    }

    private static void postConditionalSongSearch(@Nullable Context appCtx, String query, Consumer<ArrayList<HashMap<String, Object>>> callback) {
        try {
            JSONObject payload = new JSONObject().put("query", query).put("params", SONG_SEARCH_PARAMS);
            YouTubeAccountManager.postPublicInnerTubeEndpoint(appCtx, "search", payload, new YouTubeAccountManager.OnInnerTubeResponseListener() {
                @Override
                public void onSuccess(JSONObject response) {
                    ArrayList<HashMap<String, Object>> parsed = new ArrayList<>();
                    collectItemsFromNode(response, parsed, new HashSet<>(), DISCOVERY_LIMIT, true, false, true, true, "");
                    callback.accept(parsed);
                }

                @Override
                public void onError(int statusCode, String error) {
                    callback.accept(new ArrayList<>());
                }
            });
        } catch (Exception e) {
            callback.accept(new ArrayList<>());
        }
    }

    private static ExploreData cloneExploreData(@Nullable Context context, @Nullable ExploreData src) {
        ExploreData copy = new ExploreData();
        if (src == null) return copy;
        copy.forYouItems = copyAndSyncSongs(context, src.forYouItems);
        copy.newReleases = copyAndSyncSongs(context, src.newReleases);
        copy.allPlayableSongs = copyAndSyncSongs(context, src.allPlayableSongs);
        copy.moodCards = new ArrayList<>(src.moodCards);
        copy.genreCards = new ArrayList<>(src.genreCards);
        return copy;
    }

    private static void completeExploreRequest(@Nullable Context appCtx, ExploreData data, String stateKey, @Nullable String fallbackError) {
        if (data.forYouItems.isEmpty() && data.newReleases.isEmpty() && data.moodCards.isEmpty()) {
            String err = fallbackError != null ? fallbackError : "Unable to load Explore";
            notifyListeners(inFlightExploreListeners, l -> l.onError(err));
            return;
        }
        data.forYouItems = copyAndSyncSongs(appCtx, data.forYouItems);
        data.newReleases = copyAndSyncSongs(appCtx, data.newReleases);
        data.allPlayableSongs = copyAndSyncSongs(appCtx, data.allPlayableSongs);
        cachedExploreData = data;
        cachedExploreStateKey = stateKey;
        notifyListeners(inFlightExploreListeners, l -> l.onExploreLoaded(cloneExploreData(appCtx, data)));
    }

    private static YouTubeAccountManager.OnInnerTubeResponseListener createIndexedListener(
            int index, JSONObject[] responses, String[] errors, AtomicInteger remaining, Runnable onAllDone) {
        return new YouTubeAccountManager.OnInnerTubeResponseListener() {
            @Override
            public void onSuccess(JSONObject res) {
                responses[index] = res;
                if (remaining.decrementAndGet() == 0) onAllDone.run();
            }

            @Override
            public void onError(int code, String err) {
                errors[index] = err;
                if (remaining.decrementAndGet() == 0) onAllDone.run();
            }
        };
    }

    public static void fetchDiscovery(Context context, boolean forceRefresh, OnSongsLoadedListener listener) {
        fetchExploreData(context, forceRefresh, new OnExploreLoadedListener() {
            @Override
            public void onExploreLoaded(ExploreData data) {
                if (listener != null) listener.onSongsLoaded(data != null ? new ArrayList<>(data.forYouItems) : new ArrayList<>());
            }

            @Override
            public void onError(String error) {
                if (listener != null) listener.onError(error);
            }
        });
    }

    @Nullable
    private static JSONObject optObj(@Nullable JSONObject root, String... keys) {
        JSONObject cur = root;
        for (String k : keys) {
            if (cur == null) return null;
            cur = cur.optJSONObject(k);
        }
        return cur;
    }

    private static String optNestedString(@Nullable JSONObject root, String targetKey, String... path) {
        JSONObject obj = optObj(root, path);
        return obj != null ? obj.optString(targetKey, "").trim() : "";
    }

    private static void traverseJson(@Nullable Object node, Predicate<JSONObject> visitor) {
        if (node == null) return;
        if (node instanceof JSONObject) {
            JSONObject obj = (JSONObject) node;
            if (!visitor.test(obj)) return;
            Iterator<String> keys = obj.keys();
            while (keys.hasNext()) traverseJson(obj.opt(keys.next()), visitor);
        } else if (node instanceof JSONArray) {
            JSONArray arr = (JSONArray) node;
            for (int i = 0; i < arr.length(); i++) traverseJson(arr.opt(i), visitor);
        }
    }

    private static String findStringValueByKey(@Nullable Object node, String targetKey) {
        final String[] result = {""};
        traverseJson(node, obj -> {
            if (!result[0].isEmpty()) return false;
            if (obj.has(targetKey)) {
                String val = obj.optString(targetKey, "").trim();
                if (!val.isEmpty()) {
                    result[0] = val;
                    return false;
                }
            }
            return true;
        });
        return result[0];
    }

    private static String findNextContinuationToken(@Nullable Object node) {
        final String[] tokenOut = {""};
        traverseJson(node, obj -> {
            if (!tokenOut[0].isEmpty()) return false;
            String t = optNestedString(obj, "continuation", "nextContinuationData");
            if (t.isEmpty()) {
                t = optNestedString(obj, "token", "continuationCommand");
            }
            if (!t.isEmpty()) {
                tokenOut[0] = t;
                return false;
            }
            return true;
        });
        return tokenOut[0];
    }

    private static void extractAlbumOrPlaylistTracks(@Nullable JSONObject response, ArrayList<HashMap<String, Object>> outTracks, Set<String> seenIds, int limit) {
        if (response == null) return;
        final String[] headerMeta = {"", "", "", ""};

        traverseJson(response, obj -> {
            if (!headerMeta[0].isEmpty() && !headerMeta[1].isEmpty() && !headerMeta[2].isEmpty() && !headerMeta[3].isEmpty()) {
                return false;
            }
            for (String hk : ALBUM_HEADER_KEYS) {
                if (obj.has(hk)) {
                    JSONObject h = obj.optJSONObject(hk);
                    if (h != null) extractAlbumHeaderFields(h.has("header") ? h.optJSONObject("header") : h, headerMeta);
                    return false;
                }
            }
            return true;
        });

        traverseJson(response, obj -> {
            if (outTracks.size() >= limit || obj.has("musicCarouselShelfRenderer")) return false;
            if (obj.has("musicShelfRenderer") || obj.has("musicPlaylistShelfRenderer")) {
                JSONObject shelf = obj.has("musicShelfRenderer")
                        ? obj.optJSONObject("musicShelfRenderer")
                        : obj.optJSONObject("musicPlaylistShelfRenderer");
                JSONArray contents = shelf != null ? shelf.optJSONArray("contents") : null;
                if (contents != null) {
                    for (int i = 0; i < contents.length() && outTracks.size() < limit; i++) {
                        JSONObject wrapper = contents.optJSONObject(i);
                        if (wrapper != null && wrapper.has("musicResponsiveListItemRenderer")) {
                            addSongIfUnique(parseResponsiveListItem(wrapper.optJSONObject("musicResponsiveListItemRenderer"), false, false, false), outTracks, seenIds, limit);
                        }
                    }
                }
                return false;
            }
            return true;
        });

        if (outTracks.isEmpty() && !headerMeta[3].isEmpty() && !headerMeta[0].isEmpty()) {
            String art = !headerMeta[2].isEmpty() ? headerMeta[2] : defaultThumbUrl(headerMeta[3]);
            addSongIfUnique(buildSongMap(headerMeta[3], headerMeta[0], headerMeta[1], art, 0L, false), outTracks, seenIds, limit);
        }

        for (HashMap<String, Object> track : outTracks) {
            if (!headerMeta[0].isEmpty()) track.put("album", headerMeta[0]);
            if (getStr(track, "artist").isEmpty() && !headerMeta[1].isEmpty()) track.put("artist", headerMeta[1]);
            String currentArt = getStr(track, "artwork_url");
            if (!headerMeta[2].isEmpty() && (currentArt.isEmpty() || currentArt.contains("hqdefault.jpg"))) {
                track.put("artwork_url", headerMeta[2]);
                track.put("artwork", headerMeta[2]);
            }
        }
    }

    private static void extractAlbumHeaderFields(@Nullable JSONObject h, String[] metaOut) {
        if (h == null) return;
        if (metaOut[0].isEmpty()) metaOut[0] = cleanMusicTitle(extractRunsText(h.optJSONObject("title")));
        if (metaOut[1].isEmpty()) {
            String sub = cleanSubtitleText(extractRunsText(h.optJSONObject("subtitle")), metaOut[0]);
            metaOut[1] = sub.isEmpty() ? cleanSubtitleText(extractRunsText(h.optJSONObject("straplineTextOne")), metaOut[0]) : sub;
        }
        if (metaOut[2].isEmpty()) metaOut[2] = extractBestThumbnail(h.optJSONObject("thumbnail"), "");
        if (metaOut[3].isEmpty()) metaOut[3] = findStringValueByKey(h, "videoId");
    }

    private static String findAlbumPlaylistId(@Nullable Object node) {
        final String[] found = {""};
        traverseJson(node, obj -> {
            if (!found[0].isEmpty() || obj.has("musicCarouselShelfRenderer")) return false;
            String pid = obj.optString("playlistId", "").trim();
            if (pid.startsWith("OLAK5uy_")) {
                found[0] = pid;
                return false;
            }
            return true;
        });
        return found[0];
    }

    private static String findFirstPlaylistBrowseId(@Nullable Object node) {
        final String[] found = {""};
        traverseJson(node, obj -> {
            if (!found[0].isEmpty()) return false;
            if (obj.has("musicTwoRowItemRenderer")) {
                HashMap<String, Object> item = parseTwoRowUnified(obj.optJSONObject("musicTwoRowItemRenderer"), false, true, false);
                if (item != null && isCollectionType(getStr(item, "item_type"))) {
                    String bid = getStr(item, "browseId");
                    if (!bid.isEmpty() && !bid.startsWith("FEmusic_moods")) {
                        found[0] = bid;
                        return false;
                    }
                }
            }
            return true;
        });
        return found[0];
    }

    private static boolean isQuickPicksTitle(@Nullable String title) {
        if (title == null) return false;
        String t = title.trim().toLowerCase(Locale.US);
        return t.contains("quick pick") || t.contains("اختيارات سريعة") || t.contains("اختيارات");
    }

    private static void collectSmartShelves(@Nullable Object node, ArrayList<HomeShelf> shelvesOut, Set<String> globalSeenKeys, Set<String> seenTitles, int maxShelves) {
        traverseJson(node, obj -> {
            if (shelvesOut.size() >= maxShelves) return false;
            if (obj.has("musicCarouselShelfRenderer")) {
                JSONObject shelfObj = obj.optJSONObject("musicCarouselShelfRenderer");
                if (shelfObj != null) {
                    String[] header = extractCarouselShelfHeader(shelfObj);
                    if (shouldSkipShelf(header[0], header[1], true)) return false;

                    int idx = shelvesOut.size();
                    String title = cleanShelfTitle(header[0], idx);
                    if (!seenTitles.add(title.toLowerCase(Locale.US))) return false;

                    boolean quickPicks = isQuickPicksTitle(title);
                    ArrayList<HashMap<String, Object>> shelfItems = new ArrayList<>();
                    int itemLimit = quickPicks ? 24 : (idx < HOME_SHELF_CAPS.length ? HOME_SHELF_CAPS[idx] : 14);
                    collectShelfContentItems(shelfObj.optJSONArray("contents"), shelfItems, globalSeenKeys, itemLimit, !quickPicks);
                    if (!shelfItems.isEmpty()) shelvesOut.add(new HomeShelf(title, header[1], shelfItems));
                }
                return false;
            }
            return true;
        });
    }

    private static void collectShelfContentItems(@Nullable JSONArray contents, ArrayList<HashMap<String, Object>> outList, Set<String> seenKeys, int maxLimit, boolean allowCollections) {
        if (contents == null || outList.size() >= maxLimit) return;
        for (int i = 0; i < contents.length() && outList.size() < maxLimit; i++) {
            HashMap<String, Object> parsed = parseWrapperItem(contents.optJSONObject(i), false, true, true);
            if (parsed == null || (isCollectionType(getStr(parsed, "item_type")) && !allowCollections)) continue;

            String key = buildItemUniqueKey(parsed);
            String titleArtistKey = "ta:" + getStr(parsed, "title").toLowerCase(Locale.US) + "|" + getStr(parsed, "artist").toLowerCase(Locale.US);
            if (!key.isEmpty() && !seenKeys.contains(key) && !seenKeys.contains(titleArtistKey)) {
                seenKeys.add(key);
                seenKeys.add(titleArtistKey);
                outList.add(parsed);
            }
        }
    }

    private static void parseExploreRootResponse(@Nullable Object node, ExploreData data, Set<String> seenForYou, Set<String> seenNewRel, Set<String> seenPlayable, Set<String> seenMoods, Set<String> seenGenres, int[] mixCounter) {
        traverseJson(node, obj -> {
            if (obj.has("musicCarouselShelfRenderer")) {
                JSONObject shelfObj = obj.optJSONObject("musicCarouselShelfRenderer");
                if (shelfObj != null) {
                    String[] header = extractCarouselShelfHeader(shelfObj);
                    if (shouldSkipShelf(header[0], header[1], true)) return false;

                    JSONArray contents = shelfObj.optJSONArray("contents");
                    if (contents != null) {
                        collectNavButtons(contents, header[0], data.moodCards, data.genreCards, seenMoods, seenGenres);
                        ArrayList<HashMap<String, Object>> extracted = new ArrayList<>();
                        collectItemsFromNode(contents, extracted, new HashSet<>(), DISCOVERY_LIMIT, false, false, true, true, "");

                        if (isNewReleaseShelfTitle(header[0])) {
                            for (HashMap<String, Object> item : extracted) {
                                String vid = getStr(item, "videoId");
                                if (!isCollectionType(getStr(item, "item_type")) && !vid.isEmpty()
                                        && data.newReleases.size() < DISCOVERY_LIMIT && seenNewRel.add(vid)) {
                                    data.newReleases.add(item);
                                }
                            }
                        }
                        appendExploreItems(extracted, data.forYouItems, seenForYou, data.allPlayableSongs, seenPlayable, mixCounter, DISCOVERY_LIMIT, MAX_MIX_CARDS);
                    }
                }
                return false;
            }
            if (obj.has("gridRenderer")) {
                JSONObject grid = obj.optJSONObject("gridRenderer");
                if (grid != null) collectNavButtons(grid.optJSONArray("items"), "", data.moodCards, data.genreCards, seenMoods, seenGenres);
                return false;
            }
            return true;
        });
    }

    private static void parseMoodsAndGenresSections(@Nullable Object node, ArrayList<HashMap<String, Object>> moodOut, ArrayList<HashMap<String, Object>> genreOut, Set<String> seenMoods, Set<String> seenGenres) {
        traverseJson(node, obj -> {
            if (moodOut.size() >= MAX_MIX_CARDS && genreOut.size() >= MAX_MIX_CARDS) return false;
            if (obj.has("musicCarouselShelfRenderer")) {
                JSONObject shelf = obj.optJSONObject("musicCarouselShelfRenderer");
                if (shelf != null) collectNavButtons(shelf.optJSONArray("contents"), extractCarouselShelfHeader(shelf)[0], moodOut, genreOut, seenMoods, seenGenres);
                return false;
            }
            if (obj.has("gridRenderer")) {
                JSONObject grid = obj.optJSONObject("gridRenderer");
                if (grid != null) {
                    JSONObject gridHeader = optObj(grid, "header", "gridHeaderRenderer");
                    String title = gridHeader != null ? extractRunsText(gridHeader.optJSONObject("title")) : "";
                    collectNavButtons(grid.optJSONArray("items"), title, moodOut, genreOut, seenMoods, seenGenres);
                }
                return false;
            }
            return true;
        });
    }

    private static void collectNavButtons(@Nullable JSONArray items, @Nullable String sectionTitle, ArrayList<HashMap<String, Object>> moodOut, ArrayList<HashMap<String, Object>> genreOut, Set<String> seenMoods, Set<String> seenGenres) {
        if (items == null) return;
        String lowerSec = sectionTitle != null ? sectionTitle.toLowerCase(Locale.US) : "";
        boolean isGenreSection = lowerSec.contains("genre") || lowerSec.contains("أنواع") || lowerSec.contains("الأنواع");
        boolean isMoodSection = lowerSec.contains("mood") || lowerSec.contains("moment") || lowerSec.contains("مزاج") || lowerSec.contains("الحالات");

        for (int i = 0; i < items.length(); i++) {
            if (moodOut.size() >= MAX_MIX_CARDS && genreOut.size() >= MAX_MIX_CARDS) return;
            JSONObject btn = optObj(items.optJSONObject(i), "musicNavigationButtonRenderer");
            if (btn == null) continue;

            String title = extractRunsText(btn.optJSONObject("buttonText"));
            JSONObject browseEp = optObj(btn, "clickCommand", "browseEndpoint");
            String browseId = browseEp != null ? browseEp.optString("browseId", "").trim() : "";
            String params = browseEp != null ? browseEp.optString("params", "").trim() : "";
            if (title.isEmpty() || browseId.isEmpty() || browseId.equals(BROWSE_CHARTS)
                    || browseId.equals(BROWSE_NEW_RELEASES) || browseId.equals("FEmusic_new_releases")) {
                continue;
            }

            JSONObject solid = btn.optJSONObject("solid");
            int baseColor = solid != null ? solid.optInt("leftStripeColor", 0xFF283854) : 0xFF283854;

            float[] hsl = new float[3];
            ColorUtils.colorToHSL(baseColor, hsl);
            hsl[1] = Math.min(0.80f, Math.max(0.42f, hsl[1]));
            hsl[2] = Math.min(0.38f, Math.max(0.22f, hsl[2] * 0.72f));
            int startColor = ColorUtils.setAlphaComponent(ColorUtils.HSLToColor(hsl), 255);
            hsl[2] = Math.max(0.12f, hsl[2] * 0.52f);
            int endColor = ColorUtils.setAlphaComponent(ColorUtils.HSLToColor(hsl), 255);

            boolean targetIsGenre = isGenreSection || (!isMoodSection && moodOut.size() > genreOut.size());
            String uniqueKey = browseId + "|" + params + "|" + title.toLowerCase(Locale.US);

            HashMap<String, Object> card = new HashMap<>();
            card.put("card_kind", "editorial");
            card.put("item_type", "playlist");
            card.put("title", title);
            card.put("browseId", browseId);
            if (!params.isEmpty()) card.put("browse_params", params);
            card.put("search_query", title + " music mix");
            card.put("category_tag", targetIsGenre ? "GENRE" : "MOOD");
            card.put("grad_start", startColor);
            card.put("grad_end", endColor);

            if (targetIsGenre) {
                if (genreOut.size() < MAX_MIX_CARDS && seenGenres.add(uniqueKey)) genreOut.add(card);
            } else if (moodOut.size() < MAX_MIX_CARDS && seenMoods.add(uniqueKey)) {
                moodOut.add(card);
            }
        }
    }

    static void collectItemsFromNode(@Nullable Object node, ArrayList<HashMap<String, Object>> outList, Set<String> seenKeys,
                                     int maxLimit, boolean songsOnly, boolean markAsLiked, boolean excludeVideos,
                                     boolean filterCompilations, @Nullable String shelfTag) {
        traverseJson(node, obj -> {
            if (outList.size() >= maxLimit) return false;

            if (obj.has("musicCarouselShelfRenderer")) {
                JSONObject shelfObj = obj.optJSONObject("musicCarouselShelfRenderer");
                if (shelfObj != null) {
                    String[] header = extractCarouselShelfHeader(shelfObj);
                    if (shouldSkipShelf(header[0], header[1], excludeVideos)) return false;
                    collectItemsFromNode(shelfObj.optJSONArray("contents"), outList, seenKeys, maxLimit, songsOnly, markAsLiked, excludeVideos, filterCompilations, shelfTag);
                }
                return false;
            }
            if (obj.has("musicShelfRenderer")) {
                JSONObject shelfObj = obj.optJSONObject("musicShelfRenderer");
                if (shelfObj != null) {
                    if (shouldSkipShelf(extractRunsText(shelfObj.optJSONObject("title")), "", excludeVideos)) return false;
                    collectItemsFromNode(shelfObj.optJSONArray("contents"), outList, seenKeys, maxLimit, songsOnly, markAsLiked, excludeVideos, filterCompilations, shelfTag);
                }
                return false;
            }
            if (obj.has("musicResponsiveListItemRenderer") || obj.has("musicTwoRowItemRenderer")) {
                HashMap<String, Object> parsed = parseWrapperItem(obj, markAsLiked, excludeVideos, filterCompilations);
                if (parsed != null && (!songsOnly || "song".equalsIgnoreCase(getStr(parsed, "item_type")))) {
                    String key = songsOnly ? getStr(parsed, "videoId") : buildItemUniqueKey(parsed);
                    if (!key.isEmpty() && seenKeys.add(key)) {
                        if (shelfTag != null && !shelfTag.isEmpty()) parsed.put("shelf_tag", shelfTag);
                        outList.add(parsed);
                    }
                }
                return false;
            }
            return true;
        });
    }

    @Nullable
    private static HashMap<String, Object> parseWrapperItem(@Nullable JSONObject wrapper, boolean markAsLiked, boolean excludeVideos, boolean filterCompilations) {
        if (wrapper == null) return null;
        if (wrapper.has("musicResponsiveListItemRenderer")) {
            return parseResponsiveListItem(wrapper.optJSONObject("musicResponsiveListItemRenderer"), markAsLiked, excludeVideos, filterCompilations);
        }
        if (wrapper.has("musicTwoRowItemRenderer")) {
            return parseTwoRowUnified(wrapper.optJSONObject("musicTwoRowItemRenderer"), markAsLiked, excludeVideos, filterCompilations);
        }
        return null;
    }

    @Nullable
    private static HashMap<String, Object> parseTwoRowUnified(@Nullable JSONObject renderer, boolean markAsLiked, boolean excludeVideos, boolean filterCompilations) {
        if (renderer == null || isLiveStream(renderer) || (excludeVideos && isMusicVideoItem(renderer))) return null;

        String rawTitle = extractRunsText(renderer.optJSONObject("title"));
        String title = cleanMusicTitle(rawTitle);
        if (title.isEmpty()) return null;

        String rawSubtitle = extractRunsText(renderer.optJSONObject("subtitle"));
        String artist = cleanSubtitleText(rawSubtitle, title);
        if (artist.isEmpty() && !rawSubtitle.isEmpty()) {
            artist = YT_MUSIC_SUFFIX_PATTERN.matcher(rawSubtitle).replaceAll("").trim();
        }
        long durationMs = extractDurationFromRuns(renderer.optJSONObject("subtitle"));
        boolean likedInMenu = hasLikedMenuState(renderer.optJSONObject("menu"));

        JSONObject navBrowse = optObj(renderer, "navigationEndpoint", "browseEndpoint");
        String navVideoId = optNestedString(renderer, "videoId", "navigationEndpoint", "watchEndpoint");
        String browseId = navBrowse != null ? navBrowse.optString("browseId", "").trim() : "";
        String browseParams = navBrowse != null ? navBrowse.optString("params", "").trim() : "";
        String overlayVideoId = extractOverlayVideoId(renderer);

        if (!navVideoId.isEmpty()) {
            if (filterCompilations && isCompilationTrack(rawTitle, rawSubtitle, durationMs)) return null;
            return buildSongMap(navVideoId, title, artist, extractBestThumbnail(renderer.optJSONObject("thumbnailRenderer"), navVideoId), durationMs, markAsLiked || likedInMenu);
        }

        if (!browseId.isEmpty()) {
            if (browseId.startsWith("UC")) return null;
            String pageType = extractBrowsePageType(navBrowse);
            if ("MUSIC_PAGE_TYPE_ARTIST".equals(pageType)) return null;

            boolean isSingleRelease = "MUSIC_PAGE_TYPE_SINGLE".equals(pageType) || isSingleTrackRelease(renderer);
            if (isSingleRelease && !overlayVideoId.isEmpty()) {
                if (filterCompilations && isCompilationTrack(rawTitle, rawSubtitle, durationMs)) return null;
                String singleSub = !artist.isEmpty() ? ("Single • " + artist) : "Single";
                return buildSongMap(overlayVideoId, title, singleSub, extractBestThumbnail(renderer.optJSONObject("thumbnailRenderer"), overlayVideoId), durationMs, markAsLiked || likedInMenu);
            }

            boolean isAlbum = isSingleRelease || "MUSIC_PAGE_TYPE_ALBUM".equals(pageType)
                    || browseId.startsWith("MPRE") || browseId.startsWith("VLOLAK5uy_")
                    || hasAnySegmentToken(rawSubtitle, ALBUM_SUBTITLE_TOKENS);

            String playlistId = "";
            if (browseId.startsWith("VL") || isRawPlaylistId(browseId)) {
                playlistId = browseId.startsWith("VL") ? browseId.substring(2) : browseId;
            } else {
                String ovPid = findStringValueByKey(renderer.optJSONObject("overlay"), "playlistId");
                if (isRawPlaylistId(ovPid)) playlistId = ovPid;
            }

            String artworkUrl = extractBestThumbnail(renderer.optJSONObject("thumbnailRenderer"), "");
            HashMap<String, Object> map = new HashMap<>();
            map.put("item_type", isAlbum ? "album" : "playlist");
            if (isSingleRelease) map.put("is_single_release", true);
            map.put("browseId", browseId);
            if (!playlistId.isEmpty()) map.put("playlistId", playlistId);
            if (!browseParams.isEmpty()) map.put("browse_params", browseParams);
            map.put("title", title);
            map.put("artist", artist);
            map.put("artwork_url", artworkUrl);
            map.put("artwork", artworkUrl);
            map.put("is_online", true);
            return map;
        }

        if (!overlayVideoId.isEmpty()) {
            if (filterCompilations && isCompilationTrack(rawTitle, rawSubtitle, durationMs)) return null;
            return buildSongMap(overlayVideoId, title, artist, extractBestThumbnail(renderer.optJSONObject("thumbnailRenderer"), overlayVideoId), durationMs, markAsLiked || likedInMenu);
        }
        return null;
    }

    @Nullable
    private static HashMap<String, Object> parseResponsiveListItem(@Nullable JSONObject renderer, boolean markAsLiked, boolean excludeVideos, boolean filterCompilations) {
        if (renderer == null || isLiveStream(renderer) || (excludeVideos && isMusicVideoItem(renderer))) return null;

        String videoId = extractVideoId(renderer);
        if (videoId.isEmpty()) return null;

        String rawTitle = "";
        String rawSecondCol = "";
        long durationMs = 0L;

        JSONArray flexColumns = renderer.optJSONArray("flexColumns");
        if (flexColumns != null) {
            if (flexColumns.length() > 0) rawTitle = extractColumnRunsText(flexColumns.optJSONObject(0));
            if (flexColumns.length() > 1) {
                JSONObject secondCol = flexColumns.optJSONObject(1);
                rawSecondCol = extractColumnRunsText(secondCol);
                durationMs = extractDurationFromRuns(secondCol);
            }
        }
        if (durationMs <= 0L) {
            JSONArray fixedColumns = renderer.optJSONArray("fixedColumns");
            if (fixedColumns != null && fixedColumns.length() > 0) durationMs = extractDurationFromRuns(fixedColumns.optJSONObject(0));
        }

        if (filterCompilations && isCompilationTrack(rawTitle, rawSecondCol, durationMs)) return null;

        String title = cleanMusicTitle(rawTitle);
        if (title.isEmpty()) return null;

        String artist = cleanSubtitleText(rawSecondCol, title);
        boolean likedInMenu = hasLikedMenuState(renderer.optJSONObject("menu"));
        return buildSongMap(videoId, title, artist, extractBestThumbnail(renderer.optJSONObject("thumbnail"), videoId), durationMs, markAsLiked || likedInMenu);
    }

    private static boolean hasAnySegmentToken(@Nullable String text, Set<String> tokens) {
        if (text == null || text.isEmpty()) return false;
        for (String part : text.split("•")) {
            if (tokens.contains(part.trim().toLowerCase(Locale.US))) return true;
        }
        return false;
    }

    private static boolean isCompilationTrack(@Nullable String rawTitle, @Nullable String rawSubtitle, long durationMs) {
        if (durationMs > MAX_SINGLE_TRACK_DURATION_MS) return true;
        if (rawTitle != null && !rawTitle.isEmpty()
                && (COMPILATION_COUNT_PATTERN.matcher(rawTitle).find() || COMPILATION_KEYWORD_PATTERN.matcher(rawTitle).find())) {
            return true;
        }
        return rawSubtitle != null && !rawSubtitle.isEmpty()
                && (COMPILATION_COUNT_PATTERN.matcher(rawSubtitle).find()
                || COMPILATION_KEYWORD_PATTERN.matcher(rawSubtitle).find()
                || hasAnySegmentToken(rawSubtitle, COMPILATION_SEGMENT_TOKENS));
    }

    private static boolean shouldSkipShelf(@Nullable String title, @Nullable String strapline, boolean excludeVideos) {
        return isStationOrLiveShelf(title, strapline) || (excludeVideos && isMusicVideoShelf(title));
    }

    private static boolean isStationOrLiveShelf(@Nullable String title, @Nullable String strapline) {
        String s = strapline != null ? strapline.trim().toLowerCase(Locale.US) : "";
        String t = title != null ? title.trim().toLowerCase(Locale.US) : "";
        return LIVE_STRAPLINES.contains(s) || LIVE_TITLES.contains(t)
                || t.contains("listen together") || t.contains("الاستماع مع");
    }

    private static boolean isMusicVideoShelf(@Nullable String title) {
        if (title == null || title.trim().isEmpty()) return false;
        String t = title.trim().toLowerCase(Locale.US);
        return t.contains("music video") || t.contains("new video") || t.equals("videos")
                || t.equals("trending videos") || t.contains("فيديو موسيقي")
                || t.contains("فيديوهات موسيقية") || t.contains("أحدث الفيديوهات");
    }

    private static boolean isMusicVideoItem(@Nullable JSONObject renderer) {
        if (renderer == null) return false;
        String vType = extractMusicVideoType(renderer);
        if ("MUSIC_VIDEO_TYPE_OMV".equals(vType) || "MUSIC_VIDEO_TYPE_UGC".equals(vType) || "MUSIC_VIDEO_TYPE_PODCAST_EPISODE".equals(vType)) {
            return true;
        }
        if (hasAnySegmentToken(extractRunsText(renderer.optJSONObject("subtitle")), VIDEO_RUN_TOKENS)) return true;

        JSONArray flexColumns = renderer.optJSONArray("flexColumns");
        if (flexColumns != null && flexColumns.length() > 1) {
            JSONObject flexRenderer = optObj(flexColumns.optJSONObject(1), "musicResponsiveListItemFlexColumnRenderer");
            return flexRenderer != null && hasAnySegmentToken(extractRunsText(flexRenderer.optJSONObject("text")), VIDEO_RUN_TOKENS);
        }
        return false;
    }

    private static String extractMusicVideoType(JSONObject renderer) {
        JSONObject w = optObj(renderer, "navigationEndpoint", "watchEndpoint");
        if (w == null) {
            w = optObj(renderer, "overlay", "musicItemThumbnailOverlayRenderer", "content", "musicPlayButtonRenderer", "playNavigationEndpoint", "watchEndpoint");
        }
        return optNestedString(w, "musicVideoType", "watchEndpointMusicSupportedConfigs", "watchEndpointMusicConfig");
    }

    private static boolean isLiveStream(@Nullable JSONObject renderer) {
        if (renderer == null || renderer.has("upcomingEventData") || renderer.has("liveBroadcastDetails")) return true;
        if (renderer.optBoolean("isLive", false) || renderer.optBoolean("isLiveContent", false)) return true;

        final boolean[] hasLiveSignal = {false};
        traverseJson(renderer, obj -> {
            if (hasLiveSignal[0]) return false;
            if (obj.has("liveBadgeRenderer") || obj.has("upcomingEventData")
                    || obj.optBoolean("isLive", false) || obj.optBoolean("isLiveContent", false)
                    || "LIVE".equals(obj.optString("style", ""))
                    || "BADGE_STYLE_TYPE_LIVE".equals(obj.optString("style", ""))
                    || "LIVE".equals(obj.optString("iconType", ""))
                    || (obj.has("simpleText") && isLiveTextBadge(obj.optString("simpleText", "")))) {
                hasLiveSignal[0] = true;
                return false;
            }
            JSONArray runs = obj.optJSONArray("runs");
            if (runs != null) {
                for (int i = 0; i < runs.length(); i++) {
                    JSONObject run = runs.optJSONObject(i);
                    if (run != null && isLiveTextBadge(run.optString("text", ""))) {
                        hasLiveSignal[0] = true;
                        return false;
                    }
                }
            }
            return true;
        });
        return hasLiveSignal[0];
    }

    private static boolean isLiveTextBadge(@Nullable String rawText) {
        if (rawText == null || rawText.isEmpty()) return false;
        String t = rawText.trim().toLowerCase(Locale.US);
        return t.equals("live") || t.equals("live now") || t.equals("live stream") || t.equals("livestream")
                || t.equals("مباشر") || t.equals("بث مباشر") || t.equals("premiere") || t.equals("عرض أول")
                || t.contains("• live") || t.contains("live •") || t.contains("24/7")
                || t.endsWith(" watching") || t.endsWith(" watching now") || t.contains("يشاهد");
    }

    private static String[] extractCarouselShelfHeader(JSONObject shelfObj) {
        JSONObject basicHeader = optObj(shelfObj, "header", "musicCarouselShelfBasicHeaderRenderer");
        return new String[]{
                basicHeader != null ? extractRunsText(basicHeader.optJSONObject("title")) : "",
                basicHeader != null ? extractRunsText(basicHeader.optJSONObject("strapline")) : ""
        };
    }

    private static boolean isRawPlaylistId(@Nullable String id) {
        return id != null && (id.startsWith("OLAK5uy_") || id.startsWith("PL") || id.startsWith("RDCLAK"));
    }

    private static boolean isCollectionType(String type) {
        return "playlist".equalsIgnoreCase(type) || "album".equalsIgnoreCase(type);
    }

    private static boolean isSingleTrackRelease(@Nullable JSONObject renderer) {
        return renderer != null && hasAnySegmentToken(extractRunsText(renderer.optJSONObject("subtitle")), SINGLE_RELEASE_TOKENS);
    }

    private static boolean isNewReleaseShelfTitle(@Nullable String title) {
        if (title == null || title.isEmpty()) return false;
        String t = title.toLowerCase(Locale.US);
        return t.contains("new release") || t.contains("new album") || t.contains("new single")
                || t.contains("new song") || t.contains("إصدارات جديدة") || t.contains("ألبومات") || t.contains("جديد");
    }

    public static String cleanMusicTitle(@Nullable String rawTitle) {
        if (rawTitle == null) return "";
        String t = rawTitle.trim();
        if (t.isEmpty()) return "";
        t = TITLE_NOISE_PATTERN.matcher(t).replaceAll("");
        return YT_MUSIC_SUFFIX_PATTERN.matcher(t).replaceAll("").trim();
    }

    public static String cleanSubtitleText(@Nullable String rawSubtitle, @Nullable String titleToCompare) {
        if (rawSubtitle == null) return "";
        String s = rawSubtitle.trim();
        if (s.isEmpty() || "null".equalsIgnoreCase(s)) return "";

        for (String p : s.split("•")) {
            String seg = p.trim();
            String low = seg.toLowerCase(Locale.US);
            if (seg.isEmpty() || SUBTITLE_SKIP_TOKENS.contains(low)
                    || DURATION_PATTERN.matcher(seg).matches()
                    || SONG_COUNT_PATTERN.matcher(seg).matches()
                    || low.contains("views") || low.contains("plays") || low.contains("مشاهدة")) {
                continue;
            }
            if (titleToCompare != null && !titleToCompare.isEmpty() && seg.equalsIgnoreCase(titleToCompare.trim())) {
                continue;
            }
            return seg;
        }
        return "";
    }

    private static String cleanShelfTitle(@Nullable String rawTitle, int shelfIndex) {
        String[] fallbacks = {"Quick picks", "Today's hits", "New & Now", "Mixed for you"};
        String fb = shelfIndex >= 0 && shelfIndex < fallbacks.length ? fallbacks[shelfIndex] : "Recommended";
        if (rawTitle == null) return fb;
        String t = SHELF_PREFIX_PATTERN.matcher(rawTitle.trim()).replaceAll("");
        return t.isEmpty() ? fb : t;
    }

    private static void appendExploreItems(@Nullable List<HashMap<String, Object>> source, ArrayList<HashMap<String, Object>> target,
                                         Set<String> seenTargetKeys, ArrayList<HashMap<String, Object>> playableOut,
                                         Set<String> seenPlayable, int[] mixCounter, int maxTotal, int maxMixes) {
        if (source == null) return;
        for (HashMap<String, Object> item : source) {
            if (target.size() >= maxTotal) break;
            String key = buildItemUniqueKey(item);
            if (key.isEmpty()) continue;
            if (isCollectionType(getStr(item, "item_type"))) {
                if (mixCounter[0] >= maxMixes || !seenTargetKeys.add(key)) continue;
                mixCounter[0]++;
                target.add(item);
            } else if (seenTargetKeys.add(key)) {
                target.add(item);
                addIfPlayableSong(item, playableOut, seenPlayable);
            }
        }
    }

    private static String buildItemUniqueKey(@Nullable HashMap<String, Object> item) {
        if (item == null) return "";
        if (!isCollectionType(getStr(item, "item_type"))) {
            String vid = getStr(item, "videoId");
            if (!vid.isEmpty()) return "vid:" + vid;
        }
        String pid = getStr(item, "playlistId");
        if (!pid.isEmpty()) return "pid:" + pid;
        String bid = getStr(item, "browseId");
        if (!bid.isEmpty()) return "bid:" + bid;
        String vid = getStr(item, "videoId");
        return vid.isEmpty() ? "" : "vid:" + vid;
    }

    private static void addIfPlayableSong(@Nullable HashMap<String, Object> item, ArrayList<HashMap<String, Object>> outSongs, Set<String> seenVideoIds) {
        if (item == null || isCollectionType(getStr(item, "item_type"))) return;
        String vid = getStr(item, "videoId");
        if (!vid.isEmpty() && seenVideoIds.add(vid)) outSongs.add(item);
    }

    private static void addSongIfUnique(@Nullable HashMap<String, Object> song, ArrayList<HashMap<String, Object>> outList, Set<String> seenVideoIds, int maxLimit) {
        if (song == null || outList.size() >= maxLimit) return;
        String videoId = getStr(song, "videoId");
        if (!videoId.isEmpty() && seenVideoIds.add(videoId)) outList.add(song);
    }

    private static String canonicalWatchUrl(String videoId) {
        return "https://www.youtube.com/watch?v=" + videoId;
    }

    private static String defaultThumbUrl(String videoId) {
        return "https://i.ytimg.com/vi/" + videoId + "/hqdefault.jpg";
    }

    private static HashMap<String, Object> buildSongMap(String videoId, String title, @Nullable String artist, String artworkUrl, long durationMs, boolean markAsLiked) {
        HashMap<String, Object> map = new HashMap<>();
        String watchUrl = canonicalWatchUrl(videoId);
        map.put("item_type", "song");
        map.put("videoId", videoId);
        map.put("song_key", videoId);
        map.put("title", title);
        map.put("artist", artist != null ? artist : "");
        map.put("album", "");
        map.put("artwork_url", artworkUrl);
        map.put("artwork", artworkUrl);
        map.put("stream_url", watchUrl);
        map.put("path", watchUrl);
        map.put("is_online", true);

        if (markAsLiked) YouTubeAccountManager.markSongLiked(cachedAppContext, videoId, true);
        map.put("is_liked", markAsLiked || YouTubeAccountManager.isSongLiked(cachedAppContext, videoId));
        if (durationMs > 0L) map.put("duration", durationMs);
        return map;
    }

    private static boolean hasLikedMenuState(@Nullable Object node) {
        final boolean[] liked = {false};
        traverseJson(node, obj -> {
            if (liked[0]) return false;
            JSONObject toggle = obj.optJSONObject("toggleMenuServiceItemRenderer");
            if (toggle != null) {
                String iconType = optNestedString(toggle, "iconType", "defaultIcon");
                if ("LIKE".equalsIgnoreCase(iconType) && toggle.optBoolean("isSelected", false)) {
                    liked[0] = true;
                    return false;
                }
            }
            return true;
        });
        return liked[0];
    }

    private static String extractBrowsePageType(@Nullable JSONObject browseEndpoint) {
        return optNestedString(browseEndpoint, "pageType", "browseEndpointContextSupportedConfigs", "browseEndpointContextMusicConfig");
    }

    private static String extractOverlayVideoId(@Nullable JSONObject renderer) {
        JSONObject overlay = renderer != null ? renderer.optJSONObject("overlay") : null;
        return overlay != null ? findStringValueByKey(overlay, "videoId") : "";
    }

    private static String extractVideoId(@Nullable JSONObject renderer) {
        if (renderer == null) return "";
        String ovVid = extractOverlayVideoId(renderer);
        if (!ovVid.isEmpty()) return ovVid;

        String navVid = optNestedString(renderer, "videoId", "navigationEndpoint", "watchEndpoint");
        if (!navVid.isEmpty()) return navVid;

        String playlistVid = optNestedString(renderer, "videoId", "playlistItemData");
        if (!playlistVid.isEmpty()) return playlistVid;

        return findStringValueByKey(renderer.optJSONObject("menu"), "videoId");
    }

    private static String extractColumnRunsText(@Nullable JSONObject container) {
        if (container == null) return "";
        JSONObject textObj = container;
        if (container.has("musicResponsiveListItemFlexColumnRenderer")) {
            textObj = optObj(container, "musicResponsiveListItemFlexColumnRenderer", "text");
        } else if (container.has("musicResponsiveListItemFixedColumnRenderer")) {
            textObj = optObj(container, "musicResponsiveListItemFixedColumnRenderer", "text");
        }
        return extractRunsText(textObj);
    }

    private static long extractDurationFromRuns(@Nullable JSONObject container) {
        String fullText = extractColumnRunsText(container);
        if (fullText.isEmpty()) return 0L;
        for (String part : fullText.split("•")) {
            String trimmed = part.trim();
            if (DURATION_PATTERN.matcher(trimmed).matches()) return parseDurationToMs(trimmed);
        }
        return 0L;
    }

    private static long parseDurationToMs(String formatted) {
        try {
            long totalSeconds = 0L;
            for (String seg : formatted.split(":")) totalSeconds = totalSeconds * 60L + Long.parseLong(seg.trim());
            return totalSeconds * 1000L;
        } catch (Exception e) {
            return 0L;
        }
    }

    private static String extractBestThumbnail(@Nullable JSONObject thumbContainer, @Nullable String fallbackId) {
        String fallback = (fallbackId != null && fallbackId.length() == 11) ? defaultThumbUrl(fallbackId) : "";
        if (thumbContainer == null) return fallback;

        JSONObject renderer = thumbContainer.optJSONObject("musicThumbnailRenderer");
        JSONObject thumbObj = renderer != null ? renderer.optJSONObject("thumbnail") : thumbContainer.optJSONObject("thumbnail");
        JSONArray thumbnails = thumbObj != null ? thumbObj.optJSONArray("thumbnails") : null;

        if (thumbnails != null && thumbnails.length() > 0) {
            JSONObject best = thumbnails.optJSONObject(thumbnails.length() - 1);
            if (best != null) {
                String url = best.optString("url", "").trim();
                if (!url.isEmpty()) {
                    if (url.startsWith("//")) url = "https:" + url;
                    return THUMB_SIZE_PATTERN.matcher(url).replaceAll(LIST_THUMB_SIZE);
                }
            }
        }
        return fallback;
    }

    private static String extractRunsText(@Nullable JSONObject textObj) {
        if (textObj == null) return "";
        if (textObj.has("simpleText")) return textObj.optString("simpleText", "").trim();
        JSONArray runs = textObj.optJSONArray("runs");
        if (runs == null) return "";
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < runs.length(); i++) {
            JSONObject run = runs.optJSONObject(i);
            if (run != null) sb.append(run.optString("text", ""));
        }
        return sb.toString().trim();
    }

    private static String getStr(@Nullable HashMap<String, Object> map, String key) {
        if (map == null || !map.containsKey(key) || map.get(key) == null) return "";
        String val = String.valueOf(map.get(key)).trim();
        return "null".equalsIgnoreCase(val) ? "" : val;
    }
}
