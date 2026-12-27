package nox.sound.pdv;

import android.content.Context;
import android.os.Handler;
import android.os.Looper;
import android.telephony.TelephonyManager;

import com.tencent.mmkv.MMKV;

import org.apache.commons.text.similarity.FuzzyScore;
import org.apache.commons.text.similarity.JaroWinklerSimilarity;
import org.apache.commons.text.similarity.LevenshteinDistance;
import org.json.JSONArray;
import org.json.JSONObject;

import java.io.IOException;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.text.Normalizer;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TimeZone;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Future;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.ThreadLocalRandom;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import okhttp3.Call;
import okhttp3.MediaType;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.RequestBody;
import okhttp3.Response;
import okhttp3.ResponseBody;

public class YouTubeSearchManager {

    private static final String YTM_SEARCH = "https://music.youtube.com/youtubei/v1/search?prettyPrint=false";
    private static final String YTM_BROWSE = "https://music.youtube.com/youtubei/v1/browse?prettyPrint=false";
    private static final String YTM_SUGGEST = "https://music.youtube.com/youtubei/v1/music/get_search_suggestions?prettyPrint=false";
    private static final String YT_SUGGEST_FALLBACK = "https://suggestqueries.google.com/complete/search?client=firefox&ds=yt&q=";

    private static final String PARAM_SONGS = "EgWKAQIIAWoKEAMQBBAJEAoQBQ%3D%3D";
    private static final String PARAM_ALBUMS = "EgWKAQIYAWoKEAMQBBAJEAoQBQ%3D%3D";
    private static final String FLEX_RENDERER = "musicResponsiveListItemFlexColumnRenderer";
    private static final String CLIENT_NAME = "WEB_REMIX";
    private static final String CLIENT_VERSION = "1.20260101.01.00";
    private static final String GUEST_CONSENT_COOKIE = "SOCS=CAI";
    private static final String THUMB_SIZE = "=w320-h320";
    private static final int MAX_RESULTS = 10;
    public static final int MAX_ALBUM_RESULTS = 5;

    private static final long TRENDING_TTL_MS = 15L * 60L * 1000L;
    private static final long SEARCH_TTL_MS = 10L * 60L * 1000L;
    private static final long RAW_SEARCH_CACHE_TTL_MS = 20L * 1000L;
    private static final int RAW_SEARCH_CACHE_MAX = 8;
    private static final long VISITOR_TTL_MS = 12L * 60L * 60L * 1000L;
    private static final long AUTH_FALLBACK_COOLDOWN_MS = 2L * 60L * 1000L;
    private static final long DEFAULT_RATE_LIMIT_COOLDOWN_MS = 8L * 1000L;
    private static final long SEARCH_DEADLINE_SEC = 11L;

    private static final String KEY_TRENDING_DATA = "ytm_trending_v4";
    private static final String KEY_TRENDING_TS = "ytm_trending_ts_v4";
    private static final String KEY_TRENDING_TAG = "ytm_trending_tag_v4";
    private static final String KEY_GUEST_VISITOR_DATA = "ytm_guest_visitor_v1";
    private static final String KEY_GUEST_VISITOR_TS = "ytm_guest_visitor_ts_v1";
    private static final String PREFIX_SEARCH = "ytm_s_v4_";
    private static final String PREFIX_ALBUMS = "ytm_alb_v4_";
    private static final String PREFIX_SUGGEST = "ytm_g_v4_";
    private static final MediaType JSON_TYPE = MediaType.parse("application/json; charset=utf-8");

    private static final Pattern INST_PATTERN = Pattern.compile(
            "(?i)(\\b|_)(instrumental|karaoke|no vocals|without vocals|backing track|off vocal|type beat|free beat|ringtone|acapella)(\\b|_)|(لحن|بدون كلمات|بدون صوت|موسيقى فقط|عزف|كاريوكي|نغم[ةه]|اكابيلا)"
    );
    private static final Pattern MOD_PATTERN = Pattern.compile(
            "(?i)(\\b|_)(slowed|reverb|sped up|nightcore|daycore|8d|bass boosted|remix|rmx|mashup|cover|acoustic|live|concert|teaser|snippet|reaction|fanmade|edit|lofi|phonk|tiktok)(\\b|_)|(مسرع[ةه]?|مبطئ[ةه]?|بطي[ئء][ةه]?|تسريع|ريمكس|كوفر|كفر|مقتطف|رد[ةه] فعل|حفل[ةه]|مباشر|لايف|تيك توك|مهرجان)"
    );
    private static final Pattern NOISE_PATTERN = Pattern.compile(
            "(?i)(\\b|_)(lyrics?|lyric|paroles|mp3|download|official video|music video|audio|video)(\\b|_)|(كلمات|مترجم[ةه]?|تحميل|فيديو كليب)"
    );
    private static final Pattern PODCAST_PATTERN = Pattern.compile("(?i)^(episode|podcast|حلقة|بودكاست)$");
    private static final Pattern SINGLE_TYPE_PATTERN = Pattern.compile("(?i)^(single|أغنية منفردة)$");
    private static final Pattern ALBUM_TYPE_PATTERN = Pattern.compile("(?i)^(album|ep|ألبوم)$");
    private static final Pattern GENERIC_ARTIST_PATTERN = Pattern.compile("(?i)^(youtube music|unknown artist|various artists|فنانون متعددون)$");
    private static final Pattern FEAT_PATTERN = Pattern.compile("(\\b(feat|ft|featuring|with)\\b|\\s+x\\s+|\\s*&\\s+|\\bمع\\b|\\bبمشاركة\\b)");
    private static final Pattern TITLE_NOISE = Pattern.compile("(?i)[\\(\\[](official\\s*(music\\s*)?(video|audio)|lyrics?|lyric\\s*video|audio|hd|4k|visualizer|mv)[\\)\\]]");
    private static final Pattern VISITOR_DATA_PATTERN = Pattern.compile("\"visitorData\"\\s*:\\s*\"([A-Za-z0-9._\\-=%+/]{8,512})\"");

    private static final Pattern BULLET_SPLIT_P = Pattern.compile("\\s*[•·]\\s*");
    private static final Pattern MEDIA_TYPE_SKIP_P = Pattern.compile("^(song|video|single|ep|album|أغنية|فيديو|ألبوم)$");
    private static final Pattern VIEWS_P = Pattern.compile("^[0-9.,KMBkmb]+\\s*(views|plays|مشاهدة|مليون|ألف).*");
    private static final Pattern YEAR_P = Pattern.compile("^(19|20)\\d{2}$");
    private static final Pattern DUR_P = Pattern.compile("^\\d{1,2}:\\d{2}(:\\d{2})?$");
    private static final Pattern THUMB_SIZE_P = Pattern.compile("=w\\d+-h\\d+");
    private static final Pattern DIACRITICS_P = Pattern.compile("\\p{InCombiningDiacriticalMarks}+");
    private static final Pattern NON_WORD_P = Pattern.compile("[^a-z0-9\\u0600-\\u06FF\\u0900-\\u097F\\u0400-\\u04FF\\u3040-\\u30FF\\u4E00-\\u9FFF\\uAC00-\\uD7AF\\s]");
    private static final Pattern WS_P = Pattern.compile("\\s+");

    private static final Pattern AR_P = Pattern.compile("[\\u0600-\\u06FF]");
    private static final Pattern HI_P = Pattern.compile("[\\u0900-\\u097F]");
    private static final Pattern RU_P = Pattern.compile("[\\u0400-\\u04FF]");
    private static final Pattern JA_P = Pattern.compile("[\\u3040-\\u30FF]");
    private static final Pattern KO_P = Pattern.compile("[\\uAC00-\\uD7AF]");
    private static final Pattern LATIN_P = Pattern.compile("[A-Za-z]");

    private static final JaroWinklerSimilarity JW = new JaroWinklerSimilarity();
    private static final LevenshteinDistance LEV = LevenshteinDistance.getDefaultInstance();
    private static final FuzzyScore FUZZY = new FuzzyScore(Locale.ENGLISH);

    private static final ExecutorService COORD_POOL = createBoundedPool(4, "NoxSearchCoord");
    private static final ExecutorService NET_POOL = createBoundedPool(6, "NoxSearchNet");
    private static final Handler MAIN = new Handler(Looper.getMainLooper());

    private static final CallGroup SEARCH_CALLS = new CallGroup();
    private static final CallGroup ALBUM_CALLS = new CallGroup();
    private static final CallGroup CATALOG_CALLS = new CallGroup();
    private static final CallGroup SUGGEST_CALLS = new CallGroup();

    private static final Object RAW_CACHE_LOCK = new Object();
    private static final LinkedHashMap<String, RawCacheEntry> RAW_SEARCH_CACHE =
            new LinkedHashMap<String, RawCacheEntry>(16, 0.75f, true) {
                @Override
                protected boolean removeEldestEntry(Map.Entry<String, RawCacheEntry> eldest) {
                    return size() > RAW_SEARCH_CACHE_MAX;
                }
            };

    private static volatile OkHttpClient searchHttpClient = null;
    private static volatile List<HashMap<String, Object>> sharedTrendingCache = new ArrayList<>();
    private static volatile long lastTrendingFetchTime = 0L;
    private static volatile String lastTrendingCacheTag = "";

    private static volatile String cachedGuestVisitorData = "";
    private static volatile long cachedGuestVisitorTs = 0L;
    private static volatile long authFallbackUntilMs = 0L;
    private static volatile int lastAuthCookieHash = 0;
    private static volatile long authRateLimitUntilMs = 0L;
    private static volatile long guestRateLimitUntilMs = 0L;

    private final Context appContext;

    @FunctionalInterface
    private interface GenCheck {
        boolean isCurrent();
    }

    private static final class RawCacheEntry {
        final String json;
        final long ts;

        RawCacheEntry(String json, long ts) {
            this.json = json;
            this.ts = ts;
        }
    }

    private static final class FetchResult {
        final String json;
        final Exception error;

        FetchResult(String json, Exception error) {
            this.json = json != null ? json : "";
            this.error = error;
        }
    }

    private static final class CallGroup {
        private final Object lock = new Object();
        private final AtomicInteger genCounter = new AtomicInteger(0);
        private int currentGen = -1;
        private final Set<Call> activeCalls = new HashSet<>();

        int nextGen() {
            int gen = genCounter.incrementAndGet();
            List<Call> toCancel;
            synchronized (lock) {
                if (gen < currentGen) return gen;
                currentGen = gen;
                if (activeCalls.isEmpty()) return gen;
                toCancel = new ArrayList<>(activeCalls);
                activeCalls.clear();
            }
            for (Call call : toCancel) {
                try { call.cancel(); } catch (Exception ignored) {}
            }
            return gen;
        }

        boolean isCurrent(int gen) {
            return gen == genCounter.get();
        }

        boolean register(int gen, Call call) {
            boolean cancelNow;
            synchronized (lock) {
                if (gen != currentGen) {
                    cancelNow = true;
                } else {
                    activeCalls.add(call);
                    cancelNow = false;
                }
            }
            if (cancelNow) {
                try { call.cancel(); } catch (Exception ignored) {}
                return false;
            }
            return true;
        }

        void unregister(Call call) {
            synchronized (lock) {
                activeCalls.remove(call);
            }
        }
    }

    public interface OnSuggestionsListener {
        void onSuggestionsReady(List<String> suggestions);
    }

    public static class SearchBundle {
        public final List<HashMap<String, Object>> albums;
        public final List<HashMap<String, Object>> songs;

        public SearchBundle(List<HashMap<String, Object>> albums, List<HashMap<String, Object>> songs) {
            this.albums = albums != null ? albums : new ArrayList<>();
            this.songs = songs != null ? songs : new ArrayList<>();
        }
    }

    public interface OnSearchBundleListener {
        void onSuccess(SearchBundle bundle);
        void onError(Exception e);
    }

    public YouTubeSearchManager(Context context) {
        this.appContext = context != null ? context.getApplicationContext() : null;
    }

    private static ExecutorService createBoundedPool(int size, String namePrefix) {
        final AtomicInteger idx = new AtomicInteger(1);
        ThreadPoolExecutor executor = new ThreadPoolExecutor(
                size, size, 30L, TimeUnit.SECONDS,
                new LinkedBlockingQueue<>(),
                r -> {
                    Thread t = new Thread(r, namePrefix + "-" + idx.getAndIncrement());
                    t.setDaemon(true);
                    return t;
                }
        );
        executor.allowCoreThreadTimeOut(true);
        return executor;
    }

    private static OkHttpClient getSearchHttpClient() {
        OkHttpClient client = searchHttpClient;
        if (client != null) return client;
        synchronized (YouTubeSearchManager.class) {
            if (searchHttpClient == null) {
                searchHttpClient = OnlineMusicManager.getSharedHttpClient().newBuilder()
                        .connectTimeout(7, TimeUnit.SECONDS)
                        .readTimeout(9, TimeUnit.SECONDS)
                        .callTimeout(10, TimeUnit.SECONDS)
                        .retryOnConnectionFailure(true)
                        .build();
            }
            return searchHttpClient;
        }
    }

    private static String getClientVersion() {
        try {
            return nonEmptyOr(YouTubeAccountManager.INNERTUBE_CLIENT_VERSION, CLIENT_VERSION);
        } catch (Throwable ignored) {
            return CLIENT_VERSION;
        }
    }

    private static String getUserAgent() {
        try {
            return nonEmptyOr(YouTubeAccountManager.WEB_USER_AGENT, OnlineMusicManager.DEFAULT_USER_AGENT);
        } catch (Throwable ignored) {
            return OnlineMusicManager.DEFAULT_USER_AGENT;
        }
    }

    public static List<HashMap<String, Object>> getSharedTrendingCache() {
        return sharedTrendingCache;
    }

    private MMKV vault() {
        return appContext != null ? NoxVault.cache(appContext) : null;
    }

    private void postIfActive(GenCheck isActive, Runnable action) {
        if (isActive == null || isActive.isCurrent()) {
            MAIN.post(() -> {
                if (isActive == null || isActive.isCurrent()) action.run();
            });
        }
    }

    private void deliverSongs(GenCheck isActive, OnlineMusicManager.OnSongsFetchedListener l, List<HashMap<String, Object>> list) {
        if (l != null) postIfActive(isActive, () -> l.onSuccess(list));
    }

    private void deliverError(GenCheck isActive, OnlineMusicManager.OnSongsFetchedListener l, Exception e) {
        if (l != null) postIfActive(isActive, () -> l.onError(e));
    }

    private static void checkActive(GenCheck isActive) throws IOException {
        if (isActive != null && !isActive.isCurrent()) {
            throw new IOException("Search cancelled");
        }
    }

    private static void sleepInterruptibly(long ms, GenCheck isActive) throws InterruptedException {
        if (ms <= 0L) return;
        long end = System.currentTimeMillis() + ms;
        while (true) {
            if (isActive != null && !isActive.isCurrent()) throw new InterruptedException("Superseded");
            long rem = end - System.currentTimeMillis();
            if (rem <= 0L) return;
            Thread.sleep(Math.min(rem, 40L));
        }
    }

    private static long jitter(int minMs, int maxMs) {
        return ThreadLocalRandom.current().nextInt(minMs, maxMs + 1);
    }

    private static String trimOrEmpty(String s) {
        return s != null ? s.trim() : "";
    }

    private static String nonEmptyOr(String s, String fallback) {
        String t = trimOrEmpty(s);
        return t.isEmpty() ? fallback : t;
    }

    private static boolean matchesPattern(Pattern p, String raw, String norm) {
        return p.matcher(raw).find() || (!norm.isEmpty() && p.matcher(norm).find());
    }

    private static boolean isRateLimited(boolean useAuth) {
        return System.currentTimeMillis() < (useAuth ? authRateLimitUntilMs : guestRateLimitUntilMs);
    }

    private static Exception pickError(FetchResult a, FetchResult b, String fallback) {
        if (a.error != null) return a.error;
        if (b.error != null) return b.error;
        return new IOException(fallback);
    }

    private static void enrichSongs(List<HashMap<String, Object>> list) {
        list.forEach(OnlineMusicManager::enrichSongFromCache);
    }

    private String detectHl(String text) {
        if (!trimOrEmpty(text).isEmpty()) {
            if (AR_P.matcher(text).find()) return "ar";
            if (HI_P.matcher(text).find()) return "hi";
            if (RU_P.matcher(text).find()) return "ru";
            if (JA_P.matcher(text).find()) return "ja";
            if (KO_P.matcher(text).find()) return "ko";
            if (LATIN_P.matcher(text).find()) return "en";
        }
        try {
            if (appContext != null) {
                String resolved = trimOrEmpty(YouTubeAccountManager.resolveLanguageCode(appContext));
                if (!resolved.isEmpty()) return resolved;
            }
        } catch (Throwable ignored) {}
        return nonEmptyOr(Locale.getDefault().getLanguage(), "en");
    }

    private String resolveCountryCode() {
        try {
            if (appContext != null) {
                String region = trimOrEmpty(YouTubeAccountManager.resolveRegionCode(appContext));
                if (region.length() == 2) return region.toUpperCase(Locale.ROOT);
            }
        } catch (Throwable ignored) {}
        String detected = detectCountry();
        return detected.isEmpty() ? "US" : detected;
    }

    private String getActiveCookie() {
        if (appContext == null) return null;
        try {
            if (!YouTubeAccountManager.isLoggedIn(appContext)) return "";
            String cookie = YouTubeAccountManager.getCookie(appContext);
            return cookie != null ? cookie : "";
        } catch (Throwable ignored) {
            return null;
        }
    }

    private boolean hasActiveCookie() {
        String cookie = getActiveCookie();
        return cookie != null && !cookie.isEmpty();
    }

    private boolean shouldUseAuth() {
        String cookie = getActiveCookie();
        if (cookie == null) return false;
        if (cookie.isEmpty()) {
            lastAuthCookieHash = 0;
            return false;
        }
        int hash = cookie.hashCode();
        if (hash != lastAuthCookieHash) {
            lastAuthCookieHash = hash;
            authFallbackUntilMs = 0L;
            clearRawSearchCache();
        }
        return System.currentTimeMillis() >= authFallbackUntilMs;
    }

    private String getValidGuestVisitorData() {
        long now = System.currentTimeMillis();
        String vd = cachedGuestVisitorData;
        if (vd != null && !vd.isEmpty()) {
            if ((now - cachedGuestVisitorTs) < VISITOR_TTL_MS) return vd;
            clearGuestVisitorData();
            return "";
        }
        MMKV mmkv = vault();
        if (mmkv != null) {
            long ts = mmkv.decodeLong(KEY_GUEST_VISITOR_TS, 0L);
            String saved = mmkv.decodeString(KEY_GUEST_VISITOR_DATA, "");
            if (saved != null && !saved.isEmpty() && (now - ts) < VISITOR_TTL_MS) {
                cachedGuestVisitorData = saved;
                cachedGuestVisitorTs = ts;
                return saved;
            }
        }
        return "";
    }

    private void harvestVisitorData(String rawText) {
        if (rawText == null || rawText.isEmpty() || !rawText.contains("visitorData")) return;
        try {
            Matcher m = VISITOR_DATA_PATTERN.matcher(rawText);
            if (!m.find()) return;
            String vd = m.group(1);
            if (vd == null || vd.isEmpty()) return;
            long now = System.currentTimeMillis();
            if (vd.equals(cachedGuestVisitorData) && (now - cachedGuestVisitorTs) < (VISITOR_TTL_MS / 2L)) return;
            cachedGuestVisitorData = vd;
            cachedGuestVisitorTs = now;
            MMKV mmkv = vault();
            if (mmkv != null) {
                mmkv.encode(KEY_GUEST_VISITOR_DATA, vd);
                mmkv.encode(KEY_GUEST_VISITOR_TS, now);
            }
        } catch (Exception ignored) {}
    }

    private void clearGuestVisitorData() {
        cachedGuestVisitorData = "";
        cachedGuestVisitorTs = 0L;
        MMKV mmkv = vault();
        if (mmkv != null) {
            try {
                mmkv.removeValueForKey(KEY_GUEST_VISITOR_DATA);
                mmkv.removeValueForKey(KEY_GUEST_VISITOR_TS);
            } catch (Exception ignored) {}
        }
    }

    private static String getRawSearchCache(String key) {
        long now = System.currentTimeMillis();
        synchronized (RAW_CACHE_LOCK) {
            RawCacheEntry entry = RAW_SEARCH_CACHE.get(key);
            if (entry == null) return null;
            if ((now - entry.ts) > RAW_SEARCH_CACHE_TTL_MS) {
                RAW_SEARCH_CACHE.remove(key);
                return null;
            }
            return entry.json;
        }
    }

    private static void putRawSearchCache(String key, String json) {
        if (json == null || json.isEmpty()) return;
        synchronized (RAW_CACHE_LOCK) {
            RAW_SEARCH_CACHE.put(key, new RawCacheEntry(json, System.currentTimeMillis()));
        }
    }

    private static void clearRawSearchCache() {
        synchronized (RAW_CACHE_LOCK) {
            RAW_SEARCH_CACHE.clear();
        }
    }

    private boolean isInnerTubeAuthError(String rawText) {
        if (rawText == null || !rawText.contains("\"error\"")) return false;
        try {
            JSONObject err = new JSONObject(rawText).optJSONObject("error");
            if (err == null) return false;
            int errCode = err.optInt("code", 0);
            String status = err.optString("status", "");
            return errCode == 401 || errCode == 403 || "UNAUTHENTICATED".equalsIgnoreCase(status);
        } catch (Exception ignored) {
            return false;
        }
    }

    private long parseRetryAfterMs(String header) {
        if (header != null) {
            try {
                long sec = Long.parseLong(header.trim());
                if (sec > 0L) return Math.max(4_000L, Math.min(sec * 1000L, 15_000L));
            } catch (Exception ignored) {}
        }
        return DEFAULT_RATE_LIMIT_COOLDOWN_MS;
    }

    private String buildAcceptLanguage(String hl, String gl) {
        String lang = nonEmptyOr(hl, "en");
        String cc = trimOrEmpty(gl).toUpperCase(Locale.ROOT);
        if (cc.isEmpty()) {
            return lang.equals("en") ? "en-US,en;q=0.9" : (lang + ",en;q=0.8");
        }
        return lang.equals("en")
                ? ("en-" + cc + ",en;q=0.9")
                : (lang + "-" + cc + "," + lang + ";q=0.9,en;q=0.8");
    }

    private void applyRequestHeaders(Request.Builder builder, String hl, String gl, boolean useAuth, String visitorData) {
        String acceptLang = buildAcceptLanguage(hl, gl);
        if (useAuth && hasActiveCookie()) {
            YouTubeAccountManager.applyAuthHeaders(appContext, builder);
            builder.header("Accept-Language", acceptLang)
                    .header("Accept", "application/json");
            return;
        }
        builder.header("User-Agent", getUserAgent())
                .header("Origin", YouTubeAccountManager.YT_MUSIC_ORIGIN)
                .header("Referer", YouTubeAccountManager.YT_MUSIC_ORIGIN + "/")
                .header("X-Origin", YouTubeAccountManager.YT_MUSIC_ORIGIN)
                .header("X-YouTube-Client-Name", "67")
                .header("X-YouTube-Client-Version", getClientVersion())
                .header("Accept-Language", acceptLang)
                .header("Accept", "application/json")
                .header("Cookie", GUEST_CONSENT_COOKIE);
        if (visitorData != null && !visitorData.isEmpty()) {
            builder.header("X-Goog-Visitor-Id", visitorData);
        }
    }

    private static double jwSim(String a, String b) {
        Double v = JW.apply(a, b);
        return v != null ? v : 0.0;
    }

    private static double levSim(String a, String b, int maxLen) {
        Integer d = LEV.apply(a, b);
        return (d != null && d >= 0 && maxLen > 0) ? Math.max(0.0, 1.0 - ((double) d / maxLen)) : 0.0;
    }

    private boolean fuzzyMatch(String a, String b, double minScore) {
        if (a == null || b == null || a.isEmpty() || b.isEmpty()) return false;
        if (a.equals(b)) return true;
        double sim = jwSim(a, b);
        int maxLen = Math.max(a.length(), b.length());
        if (maxLen >= 3) sim = Math.max(sim, levSim(a, b, maxLen));
        return sim >= minScore;
    }

    public void fetchTrendingSongs(int limit, OnlineMusicManager.OnSongsFetchedListener listener) {
        final int safeLimit = limit > 0 ? Math.min(limit, MAX_RESULTS) : MAX_RESULTS;
        final long now = System.currentTimeMillis();
        final boolean useAuth = shouldUseAuth();
        final String gl = resolveCountryCode();
        final String cacheTag = (useAuth ? "a" : "g") + "_" + gl;

        if (!sharedTrendingCache.isEmpty()
                && cacheTag.equals(lastTrendingCacheTag)
                && (now - lastTrendingFetchTime) < TRENDING_TTL_MS) {
            enrichAndSend(sharedTrendingCache, safeLimit, listener);
            return;
        }

        MMKV mmkv = vault();
        if (mmkv != null
                && cacheTag.equals(mmkv.decodeString(KEY_TRENDING_TAG, ""))
                && (now - mmkv.decodeLong(KEY_TRENDING_TS, 0L)) < TRENDING_TTL_MS) {
            List<HashMap<String, Object>> restored = fromMmkvList(mmkv, KEY_TRENDING_DATA);
            if (!restored.isEmpty()) {
                sharedTrendingCache = slice(restored, MAX_RESULTS);
                lastTrendingFetchTime = mmkv.decodeLong(KEY_TRENDING_TS, now);
                lastTrendingCacheTag = cacheTag;
                enrichAndSend(sharedTrendingCache, safeLimit, listener);
                return;
            }
        }

        COORD_POOL.execute(() -> {
            Exception lastErr = null;
            try {
                String hl = detectHl("");
                List<HashMap<String, Object>> songs = new ArrayList<>();
                Set<String> seenIds = new HashSet<>();

                for (String browseId : Arrays.asList("FEmusic_charts", "FEmusic_explore")) {
                    try {
                        JSONObject extra = new JSONObject().put("browseId", browseId);
                        String raw = postInnerTubeJson(YTM_BROWSE, hl, gl, extra, useAuth, null, 0, null);
                        parseItems(raw, songs, seenIds, false, false);
                        if (songs.size() >= MAX_RESULTS * 2) break;
                    } catch (Exception ex) {
                        lastErr = ex;
                    }
                }

                if (songs.isEmpty()) {
                    try {
                        String cn = gl.isEmpty() ? "" : new Locale("", gl).getDisplayCountry(Locale.ENGLISH);
                        songs = searchTypedCore(cn.isEmpty() ? "Top Hits Songs" : "Top Hits Songs " + cn, hl, MAX_RESULTS, null, 0, null, false);
                    } catch (Exception ex) {
                        lastErr = ex;
                    }
                } else {
                    songs = rank("", songs, false, safeLimit);
                }

                if (songs.isEmpty()) {
                    List<HashMap<String, Object>> stale = loadStaleTrending();
                    if (!stale.isEmpty()) {
                        enrichAndSend(stale, safeLimit, listener);
                        return;
                    }
                    if (lastErr != null) throw lastErr;
                }

                sharedTrendingCache = slice(songs, MAX_RESULTS);
                lastTrendingFetchTime = System.currentTimeMillis();
                lastTrendingCacheTag = cacheTag;

                MMKV store = vault();
                if (store != null && !sharedTrendingCache.isEmpty()) {
                    toMmkvList(store, KEY_TRENDING_DATA, sharedTrendingCache);
                    store.encode(KEY_TRENDING_TS, lastTrendingFetchTime);
                    store.encode(KEY_TRENDING_TAG, cacheTag);
                }

                deliverSongs(null, listener, slice(sharedTrendingCache, safeLimit));
            } catch (Exception e) {
                List<HashMap<String, Object>> stale = loadStaleTrending();
                if (!stale.isEmpty()) {
                    enrichAndSend(stale, safeLimit, listener);
                    return;
                }
                deliverError(null, listener, e);
            }
        });
    }

    private List<HashMap<String, Object>> loadStaleTrending() {
        return !sharedTrendingCache.isEmpty() ? sharedTrendingCache : loadMmkvList(KEY_TRENDING_DATA, false);
    }

    public void searchSongs(String query, OnlineMusicManager.OnSongsFetchedListener listener) {
        executeTypedSearch(query, "Top Songs", PREFIX_SEARCH, MAX_RESULTS, SEARCH_CALLS, false, listener);
    }

    public void searchAlbums(String query, OnlineMusicManager.OnSongsFetchedListener listener) {
        executeTypedSearch(query, "Top Albums", PREFIX_ALBUMS, MAX_ALBUM_RESULTS, ALBUM_CALLS, true, listener);
    }

    private void executeTypedSearch(
            String query, String defaultQuery, String keyPrefix, int maxResults,
            CallGroup calls, boolean isAlbum, OnlineMusicManager.OnSongsFetchedListener listener
    ) {
        final int gen = calls.nextGen();
        final GenCheck isActive = () -> calls.isCurrent(gen);
        final String q = nonEmptyOr(query, defaultQuery);
        final String key = keyPrefix + Integer.toHexString(normalizeText(q).hashCode());

        List<HashMap<String, Object>> cached = loadFreshCachedList(key, !isAlbum);
        if (cached != null) {
            deliverSongs(isActive, listener, cached);
            return;
        }

        COORD_POOL.execute(() -> {
            if (!isActive.isCurrent()) return;
            try {
                List<HashMap<String, Object>> res = searchTypedCore(q, detectHl(q), maxResults, calls, gen, isActive, isAlbum);
                if (!isActive.isCurrent()) return;
                saveMmkvList(key, res);
                deliverSongs(isActive, listener, res);
            } catch (Exception e) {
                if (!isActive.isCurrent()) return;
                List<HashMap<String, Object>> stale = loadMmkvList(key, !isAlbum);
                if (!stale.isEmpty()) {
                    deliverSongs(isActive, listener, stale);
                    return;
                }
                deliverError(isActive, listener, e);
            }
        });
    }

    public void fetchSearchSuggestions(String query, OnSuggestionsListener listener) {
        final int gen = SUGGEST_CALLS.nextGen();
        final GenCheck isActive = () -> SUGGEST_CALLS.isCurrent(gen);

        final String q = trimOrEmpty(query);
        if (q.isEmpty()) {
            postIfActive(isActive, () -> { if (listener != null) listener.onSuggestionsReady(Collections.emptyList()); });
            return;
        }

        final String normQ = normalizeText(q);
        final String key = PREFIX_SUGGEST + Integer.toHexString(normQ.hashCode());
        final boolean allowMod = isModifiedOrInst(q);
        final boolean allowNoise = NOISE_PATTERN.matcher(q).find();

        MMKV mmkv = vault();
        if (mmkv != null) {
            String raw = mmkv.decodeString(key, "");
            if (raw != null && !raw.isEmpty()) {
                List<String> list = Arrays.asList(raw.split("\\n"));
                postIfActive(isActive, () -> { if (listener != null) listener.onSuggestionsReady(list); });
                return;
            }
        }

        NET_POOL.execute(() -> {
            if (!isActive.isCurrent()) return;
            List<String> out = new ArrayList<>();
            Set<String> seen = new HashSet<>(Collections.singletonList(normQ));
            String hl = detectHl(q);
            String gl = resolveCountryCode();
            boolean useAuth = shouldUseAuth();

            if (!isRateLimited(useAuth) && isActive.isCurrent()) {
                try {
                    JSONObject extra = new JSONObject().put("input", q);
                    String raw = postInnerTubeJson(YTM_SUGGEST, hl, gl, extra, useAuth, SUGGEST_CALLS, gen, isActive);
                    List<JSONObject> renderers = new ArrayList<>();
                    collectRenderers(new JSONObject(raw), "searchSuggestionRenderer", renderers);
                    for (JSONObject r : renderers) {
                        if (out.size() >= 6) break;
                        addSuggestion(textRuns(r.optJSONObject("suggestion")), out, seen, allowMod, allowNoise);
                    }
                } catch (Exception ignored) {}
            }

            if (out.isEmpty() && isActive.isCurrent()) {
                Call fallbackCall = null;
                try {
                    String url = YT_SUGGEST_FALLBACK + URLEncoder.encode(q, "UTF-8") + "&hl=" + URLEncoder.encode(hl, "UTF-8");
                    Request req = new Request.Builder()
                            .url(url)
                            .header("User-Agent", getUserAgent())
                            .header("Accept-Language", buildAcceptLanguage(hl, gl))
                            .get()
                            .build();
                    fallbackCall = getSearchHttpClient().newCall(req);
                    if (SUGGEST_CALLS.register(gen, fallbackCall)) {
                        try (Response res = fallbackCall.execute()) {
                            if (res.isSuccessful() && res.body() != null) {
                                JSONArray arr = new JSONArray(res.body().string());
                                if (arr.length() > 1) {
                                    JSONArray items = arr.getJSONArray(1);
                                    for (int i = 0; i < items.length() && out.size() < 6; i++) {
                                        addSuggestion(items.optString(i, ""), out, seen, allowMod, allowNoise);
                                    }
                                }
                            }
                        }
                    }
                } catch (Exception ignored) {
                } finally {
                    if (fallbackCall != null) SUGGEST_CALLS.unregister(fallbackCall);
                }
            }

            if (!isActive.isCurrent()) return;
            MMKV store = vault();
            if (store != null && !out.isEmpty()) store.encode(key, String.join("\n", out));
            postIfActive(isActive, () -> { if (listener != null) listener.onSuggestionsReady(out); });
        });
    }

    private void addSuggestion(String s, List<String> out, Set<String> seen, boolean allowMod, boolean allowNoise) {
        String clean = trimOrEmpty(s);
        if (clean.isEmpty()) return;
        if (!allowMod && isModifiedOrInst(clean)) return;
        if (!allowNoise && NOISE_PATTERN.matcher(clean).find()) return;
        String norm = normalizeText(clean);
        if (!norm.isEmpty() && seen.add(norm)) out.add(clean);
    }

    private void enrichAndSend(List<HashMap<String, Object>> list, int limit, OnlineMusicManager.OnSongsFetchedListener l) {
        enrichSongs(list);
        deliverSongs(null, l, slice(list, limit));
    }

    private Future<String> submitDelayedSearch(
            String q, String hl, String params, CallGroup group, int gen, GenCheck isActive,
            boolean shouldDelay, int minDelay, int maxDelay
    ) {
        return NET_POOL.submit(() -> {
            if (shouldDelay) sleepInterruptibly(jitter(minDelay, maxDelay), isActive);
            return postSearch(q, hl, params, group, gen, isActive);
        });
    }

    private List<HashMap<String, Object>> searchTypedCore(
            String query, String hl, int limit, CallGroup group, int gen, GenCheck isActive, boolean isAlbum
    ) throws Exception {
        if (isActive != null && !isActive.isCurrent()) return Collections.emptyList();

        final boolean useAuth = shouldUseAuth();
        final String param = isAlbum ? PARAM_ALBUMS : PARAM_SONGS;
        Future<String> tabF = submitDelayedSearch(query, hl, param, group, gen, isActive, false, 0, 0);
        Future<String> genF = submitDelayedSearch(query, hl, null, group, gen, isActive, !useAuth, 70, 140);

        long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(SEARCH_DEADLINE_SEC);
        FetchResult tabRes = getQuietly(tabF, deadline);
        FetchResult genRes = getQuietly(genF, deadline);
        if (isActive != null && !isActive.isCurrent()) return Collections.emptyList();

        if (tabRes.json.isEmpty() && genRes.json.isEmpty()) {
            throw pickError(tabRes, genRes, isAlbum ? "Album search failed" : "Search failed");
        }
        return buildResults(query, tabRes.json, genRes.json, limit, isAlbum);
    }

    private List<HashMap<String, Object>> buildResults(
            String query, String tabJson, String genJson, int limit, boolean isAlbum
    ) {
        List<HashMap<String, Object>> candidates = new ArrayList<>();
        Set<String> ids = new HashSet<>();
        parseItems(tabJson, candidates, ids, true, isAlbum);
        parseItems(genJson, candidates, ids, false, isAlbum);
        return isAlbum ? rankAlbums(query, candidates, limit) : rank(query, candidates, true, limit);
    }

    private String postSearch(
            String q, String hl, String params, CallGroup group, int gen, GenCheck isActive
    ) throws Exception {
        checkActive(isActive);
        String gl = resolveCountryCode();
        boolean useAuth = shouldUseAuth();
        String cacheKey = (useAuth ? "a" : "g") + "|" + gl + "|" + hl + "|" + normalizeText(q) + "|" + nonEmptyOr(params, "ALL");

        String cached = getRawSearchCache(cacheKey);
        if (cached != null && !cached.isEmpty()) return cached;

        JSONObject extra = new JSONObject().put("query", q);
        if (params != null && !params.isEmpty()) extra.put("params", params);
        String raw = postInnerTubeJson(YTM_SEARCH, hl, gl, extra, useAuth, group, gen, isActive);
        putRawSearchCache(cacheKey, raw);
        return raw;
    }

    private String postInnerTubeJson(
            String url, String hl, String gl, JSONObject bodyExtra,
            boolean preferAuth, CallGroup group, int gen, GenCheck isActive
    ) throws IOException {
        boolean[] authModes = preferAuth ? new boolean[]{true, false} : new boolean[]{false};
        boolean triedGuest = false;
        boolean retriedWithoutVisitor = false;
        IOException lastError = null;

        for (int i = 0; i < authModes.length; i++) {
            checkActive(isActive);

            boolean currentAuth = authModes[i] && hasActiveCookie();
            if (!currentAuth) {
                if (triedGuest) break;
                triedGuest = true;
            }
            if (isRateLimited(currentAuth)) {
                lastError = new IOException("Rate limited (cooldown)");
                break;
            }

            String visitor = currentAuth ? "" : getValidGuestVisitorData();
            JSONObject payload;
            try {
                payload = buildContext(hl, gl, currentAuth, visitor);
                if (bodyExtra != null) {
                    Iterator<String> keys = bodyExtra.keys();
                    while (keys.hasNext()) {
                        String k = keys.next();
                        if (!"context".equals(k)) payload.put(k, bodyExtra.opt(k));
                    }
                }
            } catch (Exception e) {
                throw new IOException("Failed to build request payload", e);
            }

            Request.Builder reqBuilder = new Request.Builder()
                    .url(url)
                    .post(RequestBody.create(JSON_TYPE, payload.toString().getBytes(StandardCharsets.UTF_8)));
            applyRequestHeaders(reqBuilder, hl, gl, currentAuth, visitor);

            Call call = getSearchHttpClient().newCall(reqBuilder.build());
            if (group != null && !group.register(gen, call)) {
                throw new IOException("Search cancelled");
            }

            try (Response res = call.execute()) {
                int code = res.code();
                if (code == 401 || code == 403) {
                    if (currentAuth) {
                        authFallbackUntilMs = System.currentTimeMillis() + AUTH_FALLBACK_COOLDOWN_MS;
                        lastError = new IOException("Session rejected (HTTP " + code + ")");
                        continue;
                    }
                    clearGuestVisitorData();
                    throw new IOException("HTTP " + code);
                }

                if (code == 429) {
                    long until = System.currentTimeMillis() + parseRetryAfterMs(res.header("Retry-After"));
                    if (currentAuth) {
                        authRateLimitUntilMs = until;
                    } else {
                        clearGuestVisitorData();
                        guestRateLimitUntilMs = until;
                    }
                    throw new IOException("HTTP 429 (rate limited)");
                }

                if (code == 400 && !currentAuth && !visitor.isEmpty() && !retriedWithoutVisitor) {
                    clearGuestVisitorData();
                    retriedWithoutVisitor = true;
                    triedGuest = false;
                    i--;
                    continue;
                }

                ResponseBody body = res.body();
                if (!res.isSuccessful() || body == null) throw new IOException("HTTP " + code);

                String rawText = body.string();
                if (rawText == null || rawText.isEmpty()) throw new IOException("Empty response");

                if (currentAuth && isInnerTubeAuthError(rawText)) {
                    authFallbackUntilMs = System.currentTimeMillis() + AUTH_FALLBACK_COOLDOWN_MS;
                    lastError = new IOException("InnerTube session error");
                    continue;
                }

                if (!currentAuth) harvestVisitorData(rawText);
                return rawText;
            } catch (IOException ioEx) {
                if (isActive != null && !isActive.isCurrent()) throw new IOException("Search cancelled");
                throw ioEx;
            } finally {
                if (group != null) group.unregister(call);
            }
        }

        throw lastError != null ? lastError : new IOException("Request failed");
    }

    private void parseItems(String raw, List<HashMap<String, Object>> out, Set<String> ids, boolean tabFlag, boolean isAlbum) {
        if (raw == null || raw.isEmpty()) return;
        try {
            JSONObject root = new JSONObject(raw);
            List<JSONObject> cards = new ArrayList<>();
            collectRenderers(root, "musicCardShelfRenderer", cards);
            for (JSONObject c : cards) {
                HashMap<String, Object> m = isAlbum ? parseAlbumCard(c, ids) : parseCard(c, ids);
                if (m != null) out.add(m);
            }
            List<JSONObject> rows = new ArrayList<>();
            collectRenderers(root, "musicResponsiveListItemRenderer", rows);
            for (JSONObject r : rows) {
                HashMap<String, Object> m = isAlbum ? parseAlbumRow(r, ids, tabFlag) : parseRow(r, ids, tabFlag);
                if (m != null) out.add(m);
            }
        } catch (Exception ignored) {}
    }

    private HashMap<String, Object> parseCard(JSONObject card, Set<String> ids) {
        JSONArray runs = objRuns(card, "title");
        if (runs == null || runs.length() == 0) return null;

        String vid = "", vType = "";
        for (int i = 0; i < runs.length(); i++) {
            JSONObject r = runs.optJSONObject(i);
            JSONObject watch = r != null ? optChild(r.optJSONObject("navigationEndpoint"), "watchEndpoint") : null;
            if (watch != null) {
                vid = trimOrEmpty(watch.optString("videoId", ""));
                vType = videoType(watch);
            }
        }
        String title = runsText(runs);
        if (vid.isEmpty() || title.isEmpty()) return null;

        String[] meta = parseMeta(card.optJSONObject("subtitle"));
        if ("1".equals(meta[4]) || !ids.add(vid)) return null;

        return makeSong(vid, title, meta[0], meta[1], parseLong(meta[2]),
                bestThumb(card.optJSONObject("thumbnail"), vid), vType, true, false, "1".equals(meta[3]));
    }

    private HashMap<String, Object> parseRow(JSONObject row, Set<String> ids, boolean songsTab) {
        JSONArray flex = row != null ? row.optJSONArray("flexColumns") : null;
        if (flex == null || flex.length() == 0) return null;

        JSONObject pid = row.optJSONObject("playlistItemData");
        String vid = pid != null ? trimOrEmpty(pid.optString("videoId", "")) : "";
        String vType = "";

        JSONObject watch = resolveItemEndpoint(row, flex, "watchEndpoint");
        if (watch != null) {
            if (vid.isEmpty()) vid = trimOrEmpty(watch.optString("videoId", ""));
            vType = videoType(watch);
        }
        if (vid.isEmpty()) return null;

        String title = colText(flex.optJSONObject(0), FLEX_RENDERER);
        if (title.isEmpty()) return null;

        JSONObject subObj = flex.length() > 1 ? colTextObj(flex.optJSONObject(1), FLEX_RENDERER) : null;
        String[] meta = parseMeta(subObj);
        if ("1".equals(meta[4]) || !ids.add(vid)) return null;

        long dur = parseLong(meta[2]);
        if (dur == 0L && row.has("fixedColumns")) {
            JSONArray fixed = row.optJSONArray("fixedColumns");
            if (fixed != null && fixed.length() > 0) {
                dur = parseDurMs(colText(fixed.optJSONObject(0), "musicResponsiveListItemFixedColumnRenderer"));
            }
        }

        return makeSong(vid, title, meta[0], meta[1], dur,
                bestThumb(row.optJSONObject("thumbnail"), vid), vType, false, songsTab, "1".equals(meta[3]));
    }

    private HashMap<String, Object> makeSong(
            String vid, String title, String artist, String album, long durMs,
            String art, String vType, boolean top, boolean songsTab, boolean pop
    ) {
        HashMap<String, Object> m = new HashMap<>();
        String url = "https://www.youtube.com/watch?v=" + vid;
        m.put("item_type", "song");
        m.put("title", title);
        m.put("artist", artist);
        m.put("album", album);
        m.put("duration", durMs);
        m.put("videoId", vid);
        m.put("song_key", vid);
        m.put("artwork_url", art);
        m.put("artwork", art);
        m.put("raw_download_url", "");
        m.put("is_online", true);
        m.put("stream_url", url);
        m.put("path", url);
        m.put("_type", vType);
        m.put("_top", top);
        m.put("_songsTab", songsTab);
        m.put("_pop", pop);
        OnlineMusicManager.enrichSongFromCache(m);
        return m;
    }

    private static boolean isModifiedOrInst(String raw) {
        if (trimOrEmpty(raw).isEmpty()) return false;
        String norm = normalizeText(raw);
        return matchesPattern(MOD_PATTERN, raw, norm) || matchesPattern(INST_PATTERN, raw, norm);
    }

    private List<String> tokens(String norm) {
        if (norm.isEmpty()) return Collections.emptyList();
        LinkedHashSet<String> set = new LinkedHashSet<>();
        for (String w : WS_P.split(norm)) {
            if (w.length() >= 2 && !w.equals("feat") && !w.equals("ft") && !w.equals("the")) set.add(w);
        }
        return new ArrayList<>(set);
    }

    private String cleanTitle(String rawTitle, String normArtist) {
        if (rawTitle == null) return "";
        String norm = normalizeText(TITLE_NOISE.matcher(rawTitle).replaceAll(" "));
        if (!normArtist.isEmpty() && norm.contains(normArtist) && norm.length() > normArtist.length() + 2) {
            norm = WS_P.matcher(norm.replace(normArtist, " ")).replaceAll(" ").trim();
        }
        return norm;
    }

    private String stripArtist(String q, String artist) {
        if (q.isEmpty() || artist.isEmpty()) return q;
        Set<String> drop = new HashSet<>(tokens(artist));
        if (drop.isEmpty()) return q;
        List<String> kept = new ArrayList<>();
        for (String w : WS_P.split(q)) {
            if (!drop.contains(w)) kept.add(w);
        }
        return String.join(" ", kept).trim();
    }

    private boolean startsMatch(String s, String normQ, List<String> toks, boolean emptyDefault) {
        if (normQ.isEmpty()) return emptyDefault;
        if (s.startsWith(normQ)) return true;
        if (!toks.isEmpty()) {
            String first = toks.get(0);
            if (s.equals(first) || s.startsWith(first + " ") || (first.length() >= 3 && s.startsWith(first))) return true;
            String w0 = WS_P.split(s)[0];
            return first.length() >= 3 && w0.length() >= 3 && fuzzyMatch(w0, first, 0.82);
        }
        return false;
    }

    private boolean tokenMatch(String hay, String tok) {
        if (hay.isEmpty() || tok.isEmpty()) return false;
        if (hay.equals(tok) || hay.startsWith(tok + " ") || hay.endsWith(" " + tok)
                || hay.contains(" " + tok + " ") || (tok.length() >= 3 && hay.contains(tok))) return true;
        if (tok.length() >= 3) {
            for (String w : WS_P.split(hay)) {
                if (w.length() >= 3 && fuzzyMatch(w, tok, 0.80)) return true;
            }
        }
        return false;
    }

    private List<HashMap<String, Object>> rank(String query, List<HashMap<String, Object>> list, boolean strict, int max) {
        String safeQ = query != null ? query : "";
        String normQ = normalizeText(query);
        List<String> toks = tokens(normQ);
        boolean allowInst = matchesPattern(INST_PATTERN, safeQ, normQ);
        boolean allowMod = matchesPattern(MOD_PATTERN, safeQ, normQ);

        List<HashMap<String, Object>> primary = new ArrayList<>();
        List<HashMap<String, Object>> fallback = new ArrayList<>();
        Set<String> dedup = new HashSet<>();

        for (int i = 0; i < list.size(); i++) {
            HashMap<String, Object> item = list.get(i);
            if (item == null) continue;

            String rawT = String.valueOf(item.get("title"));
            String rawA = String.valueOf(item.get("artist"));
            String rawAl = String.valueOf(item.get("album"));
            String normT = normalizeText(rawT);
            String normA = normalizeText(rawA);
            String canonT = cleanTitle(rawT, normA);
            String type = String.valueOf(item.get("_type"));

            if (PODCAST_PATTERN.matcher(rawA.trim()).find()) continue;
            boolean isInst = matchesPattern(INST_PATTERN, rawT + " " + rawA, normT + " " + normA);
            boolean isMod = matchesPattern(MOD_PATTERN, rawT + " " + rawAl, normT)
                    || normA.contains("remix") || normA.contains("nightcore") || normA.contains("slowed") || normA.contains("sped up");
            if ((!allowInst && isInst) || (!allowMod && isMod)) continue;

            String dTitle = !canonT.isEmpty() ? canonT : normT;
            String dKey = dTitle + "|" + normA;
            if (!dKey.equals("|") && !dedup.add(dKey)) continue;

            int score = -Math.min(i, 15);
            boolean isFeat = FEAT_PATTERN.matcher((rawT + " " + rawA).toLowerCase(Locale.US)).find();
            boolean isUgc = "MUSIC_VIDEO_TYPE_UGC".equals(type);

            if ("MUSIC_VIDEO_TYPE_ATV".equals(type)) score += 135;
            else if ("MUSIC_VIDEO_TYPE_OMV".equals(type)) score += 120;
            else if (isUgc) score -= 240;

            if (Boolean.TRUE.equals(item.get("_songsTab"))) score += 50;
            if (Boolean.TRUE.equals(item.get("_top"))) score += 65;
            if (Boolean.TRUE.equals(item.get("_pop"))) score += 30;

            boolean matched = normQ.isEmpty();
            if (!normQ.isEmpty()) {
                boolean tStart = startsMatch(dTitle, normQ, toks, true);
                boolean aStart = startsMatch(normA, normQ, toks, false);
                boolean tFuzzy = fuzzyMatch(dTitle, normQ, 0.88) || fuzzyMatch(normT, normQ, 0.88);
                boolean aFuzzy = fuzzyMatch(normA, normQ, 0.88);

                if (dTitle.equals(normQ) || normT.equals(normQ)) score += 320;
                else if (dTitle.startsWith(normQ + " ")) score += 230;
                else if (dTitle.startsWith(normQ)) score += 190;
                else if (tFuzzy) score += 175;
                else if (tStart) score += 130;

                String resTitle = stripArtist(normQ, normA);
                boolean hasArtist = !normA.isEmpty() && !resTitle.equals(normQ);
                if (hasArtist && !resTitle.isEmpty()) {
                    if (dTitle.equals(resTitle) || normT.equals(resTitle)) score += 380;
                    else if (dTitle.startsWith(resTitle + " ") || dTitle.contains(resTitle)) score += 240;
                }

                if (aStart || aFuzzy) score += 110 + (isFeat ? -25 : 65);
                else if (!tStart && !hasArtist && !tFuzzy) score -= 180;

                int tHits = 0, aHits = 0, miss = 0, nonArtHits = 0, nonArtTotal = 0;
                for (String t : toks) {
                    boolean inT = tokenMatch(dTitle, t) || tokenMatch(normT, t);
                    boolean inA = tokenMatch(normA, t);
                    if (inT) tHits++;
                    if (inA) aHits++;
                    if (!inT && !inA) miss++;
                    if (!inA) {
                        nonArtTotal++;
                        if (inT) nonArtHits++;
                    }
                }
                score += tHits * 35 + aHits * 95 - miss * 160 + (!toks.isEmpty() && miss == 0 ? 90 : 0);
                int need = nonArtTotal <= 1 ? 1 : (int) Math.ceil(nonArtTotal * 0.6);
                matched = nonArtTotal > 0 ? (nonArtHits >= need || tStart || tFuzzy) : (tStart || aStart || aHits > 0 || aFuzzy);
            }

            long dur = parseLong(String.valueOf(item.get("duration")));
            if (dur > 0L && dur < 45_000L) score -= 110;

            item.put("_score", score);
            if ((!strict || matched) && (allowMod || !isUgc)) primary.add(item);
            else fallback.add(item);
        }

        return finalizeRanked(!primary.isEmpty() ? primary : fallback, max, "_score", "_type", "_top", "_songsTab", "_pop");
    }

    private List<HashMap<String, Object>> finalizeRanked(List<HashMap<String, Object>> pool, int max, String... tempKeys) {
        pool.sort(Comparator.comparingInt((HashMap<String, Object> m) -> (Integer) m.get("_score")).reversed());
        List<HashMap<String, Object>> out = new ArrayList<>(Math.min(pool.size(), Math.max(0, max)));
        for (int i = 0; i < pool.size() && out.size() < max; i++) {
            HashMap<String, Object> m = pool.get(i);
            for (String k : tempKeys) m.remove(k);
            out.add(m);
        }
        return out;
    }

    private List<HashMap<String, Object>> loadFreshCachedList(String key, boolean enrich) {
        MMKV mmkv = vault();
        if (mmkv == null || (System.currentTimeMillis() - mmkv.decodeLong(key + "_ts", 0L)) >= SEARCH_TTL_MS) {
            return null;
        }
        List<HashMap<String, Object>> cached = fromMmkvList(mmkv, key);
        if (cached.isEmpty()) return null;
        if (enrich) enrichSongs(cached);
        return cached;
    }

    private List<HashMap<String, Object>> loadMmkvList(String key, boolean enrich) {
        MMKV store = vault();
        if (store == null) return Collections.emptyList();
        List<HashMap<String, Object>> list = fromMmkvList(store, key);
        if (enrich) enrichSongs(list);
        return list;
    }

    private void saveMmkvList(String key, List<HashMap<String, Object>> list) {
        MMKV store = vault();
        if (store == null || list == null || list.isEmpty()) return;
        toMmkvList(store, key, list);
        store.encode(key + "_ts", System.currentTimeMillis());
    }

    private void toMmkvList(MMKV mmkv, String key, List<HashMap<String, Object>> list) {
        JSONArray arr = new JSONArray();
        for (HashMap<String, Object> m : list) {
            if (m == null) continue;
            JSONObject obj = new JSONObject();
            for (Map.Entry<String, Object> e : m.entrySet()) {
                if (e.getKey() != null && !e.getKey().startsWith("_") && e.getValue() != null) {
                    try { obj.put(e.getKey(), e.getValue()); } catch (Exception ignored) {}
                }
            }
            arr.put(obj);
        }
        mmkv.encode(key, arr.toString());
    }

    private List<HashMap<String, Object>> fromMmkvList(MMKV mmkv, String key) {
        List<HashMap<String, Object>> out = new ArrayList<>();
        String raw = mmkv.decodeString(key, "");
        if (raw == null || raw.isEmpty()) return out;
        try {
            JSONArray arr = new JSONArray(raw);
            for (int i = 0; i < arr.length(); i++) {
                JSONObject obj = arr.optJSONObject(i);
                if (obj == null) continue;
                HashMap<String, Object> m = new HashMap<>();
                Iterator<String> it = obj.keys();
                while (it.hasNext()) {
                    String k = it.next();
                    m.put(k, obj.opt(k));
                }
                out.add(m);
            }
        } catch (Exception ignored) {}
        return out;
    }

    private JSONObject buildContext(String hl, String gl, boolean useAuth, String visitorData) throws Exception {
        JSONObject client = new JSONObject()
                .put("clientName", CLIENT_NAME)
                .put("clientVersion", getClientVersion())
                .put("hl", nonEmptyOr(hl, "en"))
                .put("gl", nonEmptyOr(gl, "US"));
        try {
            TimeZone tz = TimeZone.getDefault();
            client.put("timeZone", tz.getID());
            client.put("utcOffsetMinutes", tz.getOffset(System.currentTimeMillis()) / 60000);
        } catch (Exception ignored) {}
        if (!useAuth && visitorData != null && !visitorData.isEmpty()) {
            client.put("visitorData", visitorData);
        }
        return new JSONObject().put("context", new JSONObject().put("client", client));
    }

    private void collectRenderers(Object node, String key, List<JSONObject> out) {
        if (node instanceof JSONObject) {
            JSONObject obj = (JSONObject) node;
            JSONObject found = obj.optJSONObject(key);
            if (found != null) out.add(found);
            Iterator<String> it = obj.keys();
            while (it.hasNext()) {
                String k = it.next();
                if (!key.equals(k)) collectRenderers(obj.opt(k), key, out);
            }
        } else if (node instanceof JSONArray) {
            JSONArray arr = (JSONArray) node;
            for (int i = 0; i < arr.length(); i++) collectRenderers(arr.opt(i), key, out);
        }
    }

    private static JSONObject optChild(JSONObject parent, String key) {
        return parent != null ? parent.optJSONObject(key) : null;
    }

    private static JSONArray objRuns(JSONObject parent, String key) {
        JSONObject obj = optChild(parent, key);
        return obj != null ? obj.optJSONArray("runs") : null;
    }

    private static JSONObject colTextObj(JSONObject col, String key) {
        return optChild(optChild(col, key), "text");
    }

    private static JSONArray colRuns(JSONObject col, String key) {
        JSONObject txt = colTextObj(col, key);
        return txt != null ? txt.optJSONArray("runs") : null;
    }

    private static String runsText(JSONArray runs) {
        if (runs == null) return "";
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < runs.length(); i++) {
            JSONObject r = runs.optJSONObject(i);
            if (r != null) sb.append(r.optString("text", ""));
        }
        return sb.toString().trim();
    }

    private static String textRuns(JSONObject textObj) {
        return runsText(textObj != null ? textObj.optJSONArray("runs") : null);
    }

    private static String colText(JSONObject col, String key) {
        return runsText(colRuns(col, key));
    }

    private static JSONObject resolveItemEndpoint(JSONObject row, JSONArray flex, String endpointKey) {
        JSONObject ep = optChild(row.optJSONObject("navigationEndpoint"), endpointKey);
        if (ep != null) return ep;
        JSONArray runs = colRuns(flex.optJSONObject(0), FLEX_RENDERER);
        return (runs != null && runs.length() > 0 && runs.optJSONObject(0) != null)
                ? optChild(runs.optJSONObject(0).optJSONObject("navigationEndpoint"), endpointKey)
                : null;
    }

    private String[] parseMeta(JSONObject textObj) {
        String artist = "Unknown Artist", album = "YouTube Music";
        long dur = 0L;
        boolean pop = false, podcast = false;
        String full = textRuns(textObj);
        if (!full.isEmpty()) {
            List<String> parts = new ArrayList<>();
            for (String p : BULLET_SPLIT_P.split(full)) {
                String t = p.trim(), l = t.toLowerCase(Locale.US);
                if (t.isEmpty()) continue;
                if (PODCAST_PATTERN.matcher(l).find()) { podcast = true; continue; }
                if (MEDIA_TYPE_SKIP_P.matcher(l).matches()) continue;
                long d = parseDurMs(t);
                if (d > 0L) dur = d;
                else if (VIEWS_P.matcher(t).matches() || l.contains("views") || l.contains("plays") || l.contains("مشاهدة")) pop = true;
                else if (!YEAR_P.matcher(t).matches()) parts.add(t);
            }
            if (!parts.isEmpty()) artist = parts.get(0);
            if (parts.size() > 1) album = parts.get(1);
        }
        return new String[]{artist, album, String.valueOf(dur), pop ? "1" : "0", podcast ? "1" : "0"};
    }

    private String videoType(JSONObject watch) {
        JSONObject cfg = optChild(optChild(watch, "watchEndpointMusicSupportedConfigs"), "watchEndpointMusicConfig");
        return cfg != null ? trimOrEmpty(cfg.optString("musicVideoType", "")) : "";
    }

    private static String bestThumb(JSONObject container, String vid) {
        String fallback = (vid != null && vid.length() == 11) ? "https://i.ytimg.com/vi/" + vid + "/hqdefault.jpg" : "";
        if (container == null) return fallback;
        JSONObject r = container.optJSONObject("musicThumbnailRenderer");
        JSONObject obj = r != null ? r.optJSONObject("thumbnail") : container.optJSONObject("thumbnail");
        JSONArray thumbs = obj != null ? obj.optJSONArray("thumbnails") : null;
        if (thumbs != null && thumbs.length() > 0) {
            JSONObject best = thumbs.optJSONObject(thumbs.length() - 1);
            String url = best != null ? trimOrEmpty(best.optString("url", "")) : "";
            if (!url.isEmpty()) {
                if (url.startsWith("//")) url = "https:" + url;
                return THUMB_SIZE_P.matcher(url).replaceAll(THUMB_SIZE);
            }
        }
        return fallback;
    }

    public static String normalizeText(String s) {
        if (s == null) return "";
        String decomposed = DIACRITICS_P.matcher(Normalizer.normalize(s, Normalizer.Form.NFD)).replaceAll("");
        String folded = decomposed.toLowerCase(Locale.US)
                .replace('أ', 'ا').replace('إ', 'ا').replace('آ', 'ا')
                .replace('ة', 'ه').replace('ى', 'ي');
        return WS_P.matcher(NON_WORD_P.matcher(folded).replaceAll(" ")).replaceAll(" ").trim();
    }

    private long parseDurMs(String text) {
        if (text == null || !DUR_P.matcher(text).matches()) return 0L;
        try {
            long sec = 0L;
            for (String p : text.split(":")) sec = sec * 60L + Long.parseLong(p);
            return sec * 1000L;
        } catch (Exception e) {
            return 0L;
        }
    }

    private long parseLong(String s) {
        try { return Long.parseLong(s); } catch (Exception e) { return 0L; }
    }

    private FetchResult getQuietly(Future<String> f, long deadlineNanos) {
        try {
            if (f.isDone()) return new FetchResult(f.get(), null);
            long rem = deadlineNanos - System.nanoTime();
            if (rem <= 0L) {
                f.cancel(true);
                return new FetchResult("", new IOException("Search timed out"));
            }
            return new FetchResult(f.get(rem, TimeUnit.NANOSECONDS), null);
        } catch (Exception e) {
            f.cancel(true);
            Throwable cause = e.getCause();
            return new FetchResult("", (cause instanceof Exception) ? (Exception) cause : e);
        }
    }

    private String detectCountry() {
        try {
            TelephonyManager tm = appContext != null ? (TelephonyManager) appContext.getSystemService(Context.TELEPHONY_SERVICE) : null;
            if (tm != null) {
                for (String cc : Arrays.asList(tm.getSimCountryIso(), tm.getNetworkCountryIso())) {
                    String clean = trimOrEmpty(cc);
                    if (clean.length() == 2) return clean.toUpperCase(Locale.US);
                }
            }
        } catch (Exception ignored) {}
        String loc = trimOrEmpty(Locale.getDefault().getCountry());
        return loc.length() == 2 ? loc.toUpperCase(Locale.US) : "";
    }

    private List<HashMap<String, Object>> slice(List<HashMap<String, Object>> src, int limit) {
        if (src == null) return new ArrayList<>();
        return src.size() <= limit ? new ArrayList<>(src) : new ArrayList<>(src.subList(0, limit));
    }

    // ==================== Isolated Albums Search Pipeline ====================

    public void searchCatalog(String query, OnSearchBundleListener listener) {
        final int gen = CATALOG_CALLS.nextGen();
        final GenCheck isActive = () -> CATALOG_CALLS.isCurrent(gen);

        final String trimmed = trimOrEmpty(query);
        final String songQ = !trimmed.isEmpty() ? trimmed : "Top Songs";
        final String albumQ = !trimmed.isEmpty() ? trimmed : "Top Albums";
        final String songKey = PREFIX_SEARCH + Integer.toHexString(normalizeText(songQ).hashCode());
        final String albumKey = PREFIX_ALBUMS + Integer.toHexString(normalizeText(albumQ).hashCode());

        final List<HashMap<String, Object>> freshSongs = loadFreshCachedList(songKey, true);
        final List<HashMap<String, Object>> freshAlbums = loadFreshCachedList(albumKey, false);

        if (freshSongs != null && freshAlbums != null) {
            SearchBundle bundle = new SearchBundle(freshAlbums, freshSongs);
            postIfActive(isActive, () -> { if (listener != null) listener.onSuccess(bundle); });
            return;
        }

        COORD_POOL.execute(() -> {
            if (!isActive.isCurrent()) return;

            final boolean needSongs = (freshSongs == null);
            final boolean needAlbums = (freshAlbums == null);
            final boolean shareGeneral = needSongs && needAlbums && songQ.equals(albumQ);
            final boolean useAuth = shouldUseAuth();
            final String songHl = detectHl(songQ);
            final String albumHl = detectHl(albumQ);

            Future<String> songsF = needSongs
                    ? submitDelayedSearch(songQ, songHl, PARAM_SONGS, CATALOG_CALLS, gen, isActive, false, 0, 0) : null;
            Future<String> sharedGenF = shareGeneral
                    ? submitDelayedSearch(songQ, songHl, null, CATALOG_CALLS, gen, isActive, !useAuth, 70, 140) : null;
            Future<String> songGenF = (needSongs && !shareGeneral)
                    ? submitDelayedSearch(songQ, songHl, null, CATALOG_CALLS, gen, isActive, !useAuth, 70, 140) : sharedGenF;
            Future<String> albumsF = needAlbums
                    ? submitDelayedSearch(albumQ, albumHl, PARAM_ALBUMS, CATALOG_CALLS, gen, isActive,
                            !useAuth, shareGeneral ? 150 : 70, shareGeneral ? 230 : 140) : null;
            Future<String> albumGenF = (needAlbums && !shareGeneral)
                    ? submitDelayedSearch(albumQ, albumHl, null, CATALOG_CALLS, gen, isActive, !useAuth, 150, 230) : sharedGenF;

            long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(SEARCH_DEADLINE_SEC);
            FetchResult sRes = songsF != null ? getQuietly(songsF, deadline) : new FetchResult("", null);
            FetchResult sgRes = songGenF != null ? getQuietly(songGenF, deadline) : new FetchResult("", null);
            FetchResult aRes = albumsF != null ? getQuietly(albumsF, deadline) : new FetchResult("", null);
            FetchResult agRes = (albumGenF == songGenF)
                    ? sgRes : (albumGenF != null ? getQuietly(albumGenF, deadline) : new FetchResult("", null));

            if (!isActive.isCurrent()) return;

            List<HashMap<String, Object>> songsOut = freshSongs != null ? freshSongs : new ArrayList<>();
            List<HashMap<String, Object>> albumsOut = freshAlbums != null ? freshAlbums : new ArrayList<>();
            Exception songErr = null, albumErr = null;

            if (needSongs) {
                if (!sRes.json.isEmpty() || !sgRes.json.isEmpty()) {
                    songsOut = buildResults(songQ, sRes.json, sgRes.json, MAX_RESULTS, false);
                    saveMmkvList(songKey, songsOut);
                } else {
                    List<HashMap<String, Object>> stale = loadMmkvList(songKey, true);
                    if (!stale.isEmpty()) songsOut = stale;
                    else songErr = pickError(sRes, sgRes, "Search failed");
                }
            }

            if (needAlbums) {
                if (!aRes.json.isEmpty() || !agRes.json.isEmpty()) {
                    albumsOut = buildResults(albumQ, aRes.json, agRes.json, MAX_ALBUM_RESULTS, true);
                    saveMmkvList(albumKey, albumsOut);
                } else {
                    List<HashMap<String, Object>> stale = loadMmkvList(albumKey, false);
                    if (!stale.isEmpty()) albumsOut = stale;
                    else albumErr = pickError(aRes, agRes, "Album search failed");
                }
            }

            if (!isActive.isCurrent()) return;

            if (songErr != null && albumErr != null && songsOut.isEmpty() && albumsOut.isEmpty()) {
                final Exception err = songErr;
                postIfActive(isActive, () -> { if (listener != null) listener.onError(err); });
            } else {
                final SearchBundle bundle = new SearchBundle(albumsOut, songsOut);
                postIfActive(isActive, () -> { if (listener != null) listener.onSuccess(bundle); });
            }
        });
    }

    private HashMap<String, Object> parseAlbumCard(JSONObject card, Set<String> ids) {
        JSONArray runs = objRuns(card, "title");
        if (runs == null || runs.length() == 0) return null;

        JSONObject browse = optChild(card.optJSONObject("onTap"), "browseEndpoint");
        for (int i = 0; i < runs.length() && browse == null; i++) {
            JSONObject r = runs.optJSONObject(i);
            if (r != null) browse = optChild(r.optJSONObject("navigationEndpoint"), "browseEndpoint");
        }

        String title = runsText(runs);
        JSONObject subObj = card.optJSONObject("subtitle");
        if (title.isEmpty() || !isAlbumBrowse(browse, subObj, false)) return null;

        String browseId = trimOrEmpty(browse.optString("browseId", ""));
        if (browseId.isEmpty() || !ids.add(browseId)) return null;

        String[] albMeta = parseAlbumMeta(subObj);
        return makeAlbum(browseId, trimOrEmpty(browse.optString("params", "")), extractPlaylistId(card),
                title, albMeta[0], albMeta[1], bestThumb(card.optJSONObject("thumbnail"), ""),
                true, false, "1".equals(albMeta[2]));
    }

    private HashMap<String, Object> parseAlbumRow(JSONObject row, Set<String> ids, boolean albumsTab) {
        JSONArray flex = row != null ? row.optJSONArray("flexColumns") : null;
        if (flex == null || flex.length() == 0) return null;

        JSONObject browse = resolveItemEndpoint(row, flex, "browseEndpoint");
        String title = colText(flex.optJSONObject(0), FLEX_RENDERER);
        if (title.isEmpty()) return null;

        JSONObject subObj = flex.length() > 1 ? colTextObj(flex.optJSONObject(1), FLEX_RENDERER) : null;
        if (!albumsTab && !isAlbumBrowse(browse, subObj, false)) return null;

        String browseId = browse != null ? trimOrEmpty(browse.optString("browseId", "")) : "";
        if (browseId.isEmpty() || !ids.add(browseId)) return null;

        String[] albMeta = parseAlbumMeta(subObj);
        return makeAlbum(browseId, trimOrEmpty(browse.optString("params", "")), extractPlaylistId(row),
                title, albMeta[0], albMeta[1], bestThumb(row.optJSONObject("thumbnail"), ""),
                false, albumsTab, "1".equals(albMeta[2]));
    }

    private boolean isAlbumBrowse(JSONObject browse, JSONObject subObj, boolean forceTab) {
        if (browse == null) return false;
        String bid = trimOrEmpty(browse.optString("browseId", ""));
        if (bid.isEmpty() || bid.startsWith("UC")) return false;
        if (forceTab || bid.startsWith("MPRE") || bid.startsWith("VLOLAK5uy_")) return true;

        JSONObject cfg = optChild(optChild(browse, "browseEndpointContextSupportedConfigs"), "browseEndpointContextMusicConfig");
        if ("MUSIC_PAGE_TYPE_ALBUM".equals(cfg != null ? trimOrEmpty(cfg.optString("pageType", "")) : "")) return true;

        String sub = textRuns(subObj);
        return !sub.isEmpty() && ALBUM_TYPE_PATTERN.matcher(BULLET_SPLIT_P.split(sub)[0].trim()).find();
    }

    private String[] parseAlbumMeta(JSONObject textObj) {
        String artist = "YouTube Music", year = "";
        boolean isSingle = false;
        String full = textRuns(textObj);
        if (!full.isEmpty()) {
            List<String> parts = new ArrayList<>();
            for (String p : BULLET_SPLIT_P.split(full)) {
                String t = p.trim();
                if (t.isEmpty() || ALBUM_TYPE_PATTERN.matcher(t).find()) continue;
                if (SINGLE_TYPE_PATTERN.matcher(t).find()) { isSingle = true; continue; }
                if (YEAR_P.matcher(t).matches()) { year = t; continue; }
                parts.add(t);
            }
            if (!parts.isEmpty()) artist = parts.get(0);
        }
        return new String[]{artist, year, isSingle ? "1" : "0"};
    }

    private String extractPlaylistId(JSONObject node) {
        if (node == null) return "";
        List<JSONObject> endpoints = new ArrayList<>();
        collectRenderers(node, "watchPlaylistEndpoint", endpoints);
        for (JSONObject ep : endpoints) {
            String pid = trimOrEmpty(ep.optString("playlistId", ""));
            if (!pid.isEmpty()) return pid;
        }
        return "";
    }

    private HashMap<String, Object> makeAlbum(
            String browseId, String browseParams, String playlistId, String title,
            String artist, String year, String art, boolean top, boolean albumsTab, boolean isSingle
    ) {
        HashMap<String, Object> m = new HashMap<>();
        m.put("item_type", "album");
        m.put("category_tag", "Album");
        m.put("title", title);
        m.put("artist", artist);
        m.put("album", title);
        m.put("year", year);
        m.put("browseId", browseId);
        if (!browseParams.isEmpty()) m.put("browse_params", browseParams);
        if (!playlistId.isEmpty()) m.put("playlistId", playlistId);
        m.put("artwork_url", art);
        m.put("artwork", art);
        m.put("is_online", true);
        m.put("_top", top);
        m.put("_albumsTab", albumsTab);
        m.put("_isSingle", isSingle);
        return m;
    }

    private int maxAllowedEdits(int len) {
        if (len <= 2) return 0;
        if (len <= 4) return 1;
        if (len <= 8) return 2;
        return 3;
    }

    private double albumTokenSimilarity(String a, String b) {
        if (a == null || b == null || a.isEmpty() || b.isEmpty()) return 0.0;
        if (a.equals(b)) return 1.0;

        int maxLen = Math.max(a.length(), b.length());
        int minLen = Math.min(a.length(), b.length());
        if (Math.abs(a.length() - b.length()) > maxAllowedEdits(maxLen) + 1) return 0.0;

        double jw = jwSim(a, b);
        Integer distVal = LEV.apply(a, b);
        double lev = 0.0;
        if (distVal != null && distVal >= 0) {
            if (distVal > maxAllowedEdits(maxLen)) {
                return jw >= 0.90 && minLen >= 4 ? jw * 0.88 : 0.0;
            }
            lev = 1.0 - ((double) distVal / maxLen);
        }
        return Math.max(jw, (jw * 0.55) + (lev * 0.45));
    }

    private double albumPhraseSimilarity(String candidate, String query) {
        if (candidate == null || query == null || candidate.isEmpty() || query.isEmpty()) return 0.0;
        if (candidate.equals(query)) return 1.0;

        double jw = jwSim(candidate, query);
        double lev = levSim(candidate, query, Math.max(candidate.length(), query.length()));
        double fuzzyNorm = 0.0;
        if (candidate.length() >= query.length()) {
            Integer selfScore = FUZZY.fuzzyScore(query, query);
            Integer fScore = FUZZY.fuzzyScore(candidate, query);
            if (selfScore != null && selfScore > 0 && fScore != null && fScore > 0) {
                fuzzyNorm = Math.min(1.0, (double) fScore / selfScore);
            }
        }
        return Math.max(jw, (jw * 0.50) + (lev * 0.35) + (fuzzyNorm * 0.15));
    }

    private static class ArtistMatchResult {
        final boolean matched;
        final double confidence;
        final List<String> leftoverQueryTokens;

        ArtistMatchResult(boolean matched, double confidence, List<String> leftoverQueryTokens) {
            this.matched = matched;
            this.confidence = confidence;
            this.leftoverQueryTokens = leftoverQueryTokens;
        }
    }

    private ArtistMatchResult matchArtistSlice(
            String normArtist, List<String> artistTokens, List<String> queryTokens,
            int startIdx, int endIdx, List<String> leftover
    ) {
        List<String> slice = queryTokens.subList(startIdx, endIdx);
        double sim = albumPhraseSimilarity(normArtist, String.join(" ", slice));
        boolean allMatch = true;
        for (int i = 0; i < artistTokens.size(); i++) {
            if (albumTokenSimilarity(artistTokens.get(i), slice.get(i)) < 0.80) {
                allMatch = false;
                break;
            }
        }
        return (allMatch || sim >= 0.84)
                ? new ArtistMatchResult(true, Math.max(sim, 0.88), new ArrayList<>(leftover))
                : null;
    }

    private ArtistMatchResult evaluateArtistInQuery(String rawArtist, String normArtist, String normQuery, List<String> queryTokens) {
        if (normArtist.isEmpty() || normQuery.isEmpty() || queryTokens.isEmpty()
                || GENERIC_ARTIST_PATTERN.matcher(rawArtist.trim()).find()) {
            return new ArtistMatchResult(false, 0.0, queryTokens);
        }

        List<String> artistTokens = tokens(normArtist);
        if (artistTokens.isEmpty()) return new ArtistMatchResult(false, 0.0, queryTokens);

        double fullSim = albumPhraseSimilarity(normArtist, normQuery);
        if (normArtist.equals(normQuery) || fullSim >= 0.83) {
            return new ArtistMatchResult(true, fullSim, Collections.emptyList());
        }

        int aCount = artistTokens.size();
        if (queryTokens.size() >= aCount) {
            ArtistMatchResult prefix = matchArtistSlice(normArtist, artistTokens, queryTokens,
                    0, aCount, queryTokens.subList(aCount, queryTokens.size()));
            if (prefix != null) return prefix;
        }
        if (queryTokens.size() > aCount) {
            int startIdx = queryTokens.size() - aCount;
            ArtistMatchResult suffix = matchArtistSlice(normArtist, artistTokens, queryTokens,
                    startIdx, queryTokens.size(), queryTokens.subList(0, startIdx));
            if (suffix != null) return suffix;
        }
        return new ArtistMatchResult(false, 0.0, queryTokens);
    }

    private double evaluateAlbumTitleTokens(String cleanTitle, String normTitle, List<String> targetTokens) {
        if (targetTokens == null || targetTokens.isEmpty()) return 1.0;
        String joinedTarget = String.join(" ", targetTokens);

        if (cleanTitle.equals(joinedTarget) || normTitle.equals(joinedTarget)) return 1.0;
        if (cleanTitle.startsWith(joinedTarget + " ") || normTitle.startsWith(joinedTarget + " ")) return 0.94;

        double wholeSim = Math.max(albumPhraseSimilarity(cleanTitle, joinedTarget), albumPhraseSimilarity(normTitle, joinedTarget));
        if (wholeSim >= 0.82) return wholeSim;

        List<String> titleWords = tokens(!cleanTitle.isEmpty() ? cleanTitle : normTitle);
        if (titleWords.isEmpty()) return 0.0;

        int matchedCount = 0;
        double sumSim = 0.0;
        for (String qt : targetTokens) {
            double bestWordSim = 0.0;
            for (String tw : titleWords) {
                double s = albumTokenSimilarity(tw, qt);
                if (s > bestWordSim) bestWordSim = s;
            }
            if (bestWordSim >= 0.80) {
                matchedCount++;
                sumSim += bestWordSim;
            }
        }
        return matchedCount == targetTokens.size() ? (sumSim / targetTokens.size()) : 0.0;
    }

    private List<HashMap<String, Object>> rankAlbums(String query, List<HashMap<String, Object>> list, int max) {
        if (list == null || list.isEmpty() || max <= 0) return new ArrayList<>();

        String safeQ = query != null ? query : "";
        String normQ = normalizeText(query);
        List<String> toks = tokens(normQ);
        boolean allowMod = matchesPattern(MOD_PATTERN, safeQ, normQ);

        String detectedTargetArtist = "";
        double bestArtistConfidence = 0.0;
        if (!normQ.isEmpty()) {
            for (HashMap<String, Object> item : list) {
                if (item == null) continue;
                String rawA = String.valueOf(item.get("artist"));
                String normA = normalizeText(rawA);
                ArtistMatchResult am = evaluateArtistInQuery(rawA, normA, normQ, toks);
                if (am.matched && am.confidence > bestArtistConfidence) {
                    bestArtistConfidence = am.confidence;
                    detectedTargetArtist = normA;
                }
            }
        }

        List<HashMap<String, Object>> fullAlbums = new ArrayList<>();
        List<HashMap<String, Object>> singlesFallback = new ArrayList<>();
        Set<String> dedup = new HashSet<>();

        for (int i = 0; i < list.size(); i++) {
            HashMap<String, Object> item = list.get(i);
            if (item == null) continue;

            String rawT = String.valueOf(item.get("title"));
            String rawA = String.valueOf(item.get("artist"));
            String normT = normalizeText(rawT);
            String normA = normalizeText(rawA);
            String canonT = cleanTitle(rawT, normA);
            String dTitle = !canonT.isEmpty() ? canonT : normT;

            if (PODCAST_PATTERN.matcher(rawA.trim()).find()) continue;
            if (!allowMod && matchesPattern(MOD_PATTERN, rawT, normT)) continue;

            String dKey = dTitle + "|" + normA;
            if (!dKey.equals("|") && !dedup.add(dKey)) continue;

            int score = -Math.min(i, 15) * 4;
            if (Boolean.TRUE.equals(item.get("_top"))) score += 110;
            if (Boolean.TRUE.equals(item.get("_albumsTab"))) score += 55;

            boolean isSingle = Boolean.TRUE.equals(item.get("_isSingle"));
            if (!isSingle) score += 130;

            boolean accepted = normQ.isEmpty();
            if (!normQ.isEmpty()) {
                ArtistMatchResult artistRes = evaluateArtistInQuery(rawA, normA, normQ, toks);
                if (artistRes.matched) {
                    score += (int) Math.round(artistRes.confidence * 320);
                    if (artistRes.leftoverQueryTokens.isEmpty()) {
                        accepted = true;
                        score += 180;
                    } else {
                        double albumMatchScore = evaluateAlbumTitleTokens(dTitle, normT, artistRes.leftoverQueryTokens);
                        if (albumMatchScore >= 0.80) {
                            accepted = true;
                            score += (int) Math.round(albumMatchScore * 420);
                        }
                    }
                } else if (detectedTargetArtist.isEmpty()) {
                    double titleMatchScore = evaluateAlbumTitleTokens(dTitle, normT, toks);
                    if (titleMatchScore >= 0.83) {
                        accepted = true;
                        score += (int) Math.round(titleMatchScore * 380);
                    }
                }
            }

            if (!accepted) continue;
            item.put("_score", score);
            if (isSingle) singlesFallback.add(item);
            else fullAlbums.add(item);
        }

        return finalizeRanked(!fullAlbums.isEmpty() ? fullAlbums : singlesFallback, max, "_score", "_top", "_albumsTab", "_isSingle");
    }
}
