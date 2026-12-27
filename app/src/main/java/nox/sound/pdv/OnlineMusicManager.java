package nox.sound.pdv;

import android.content.Context;
import android.net.ConnectivityManager;
import android.net.Network;
import android.net.NetworkCapabilities;
import android.os.Handler;
import android.os.Looper;
import android.telephony.TelephonyManager;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.tencent.mmkv.MMKV;

import org.json.JSONObject;
import org.schabi.newpipe.extractor.MediaFormat;
import org.schabi.newpipe.extractor.NewPipe;
import org.schabi.newpipe.extractor.ServiceList;
import org.schabi.newpipe.extractor.downloader.Downloader;
import org.schabi.newpipe.extractor.downloader.Request;
import org.schabi.newpipe.extractor.downloader.Response;
import org.schabi.newpipe.extractor.exceptions.ReCaptchaException;
import org.schabi.newpipe.extractor.localization.ContentCountry;
import org.schabi.newpipe.extractor.localization.Localization;
import org.schabi.newpipe.extractor.stream.AudioStream;
import org.schabi.newpipe.extractor.stream.DeliveryMethod;
import org.schabi.newpipe.extractor.stream.StreamInfo;
import org.schabi.newpipe.extractor.stream.StreamType;

import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.ThreadFactory;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Consumer;

import okhttp3.ConnectionPool;
import okhttp3.OkHttpClient;
import okhttp3.RequestBody;
import okhttp3.ResponseBody;

public class OnlineMusicManager {

    public static final String DEFAULT_USER_AGENT = "Mozilla/5.0 (Windows NT 10.0; Win64; x64; rv:128.0) Gecko/20100101 Firefox/128.0";

    public static final String KEY_AUDIO_QUALITY = "key_audio_quality";
    public static final String QUALITY_AUTO = "auto";
    @Deprecated
    public static final String QUALITY_48 = "48";
    public static final String QUALITY_64 = "64";
    public static final String QUALITY_128 = "128";
    public static final String QUALITY_160 = "160";

    private static final String[] KNOWN_QUALITY_TIERS = {QUALITY_160, QUALITY_128, QUALITY_64};
    private static final String[] ALL_CACHE_SUFFIXES = {
            "",
            "_" + QUALITY_AUTO,
            "_" + QUALITY_AUTO + "_wifi",
            "_" + QUALITY_AUTO + "_mobile",
            "_" + QUALITY_48,
            "_" + QUALITY_64,
            "_" + QUALITY_128,
            "_" + QUALITY_160
    };

    private static final long STREAM_CACHE_TTL_MS = 45L * 60L * 1000L;
    private static final long MIN_EXPIRE_BUFFER_MS = 3L * 60L * 1000L;
    private static final long PLAYER_JS_DISK_TTL_MS = 24L * 60L * 60L * 1000L;
    private static final int MAX_STREAM_CACHE_ENTRIES = 120;
    private static final int MAX_PLAYER_JS_CACHE_ENTRIES = 2;

    private static final String KEY_STREAM_PREFIX = "stream_cache_";
    private static final String KEY_AUDIO_SIZE_PREFIX = "audio_cache_size_";
    private static final String AUDIO_CACHE_FOLDER = "audio_cache";
    private static final String PLAYER_JS_CACHE_FOLDER = "yt_player_js";

    // حد أدنى آمن للملفات مجهولة المدة (~512KB)، وحد أدنى محسوب من المدة (~44kbps) لكشف الملفات المقطوعة دون رفض VBR الهادئة
    private static final long MIN_UNKNOWN_DURATION_BYTES = 512L * 1024L;
    private static final long MIN_SHORT_AUDIO_BYTES = 16L * 1024L;
    private static final long MIN_BYTES_PER_SECOND_FLOOR = 5500L;
    private static final int MAX_EXTRACTION_RETRIES = 2;

    private static final String[] SUPPORTED_AUDIO_EXTENSIONS = {"webm", "ogg", "m4a", "mp3", "aac"};
    private static final String[] MUSIC_SERVICE_CLASSES = {
            "nox.sound.pdv.MusicService"
    };

    public static class CachedStream {
        public final String streamUrl;
        public final String userAgent;
        public final String title;
        public final long durationSeconds;
        public final long timestamp;
        public final String formatExtension;

        public CachedStream(String streamUrl, String userAgent, String title, long durationSeconds, long timestamp, String formatExtension) {
            this.streamUrl = streamUrl != null ? streamUrl.trim() : "";
            this.userAgent = (userAgent != null && !userAgent.trim().isEmpty()) ? userAgent.trim() : DEFAULT_USER_AGENT;
            this.title = title != null ? title : "";
            this.durationSeconds = Math.max(0L, durationSeconds);
            this.timestamp = timestamp > 0L ? timestamp : System.currentTimeMillis();
            this.formatExtension = sanitizeExtension(formatExtension);
        }

        public boolean isValid() {
            if (!isPlayableHttpUrl(streamUrl)) {
                return false;
            }
            long now = System.currentTimeMillis();
            long age = now - timestamp;
            if (age < 0L || age >= STREAM_CACHE_TTL_MS) {
                return false;
            }
            return !isStreamUrlExpired(streamUrl);
        }
    }

    public static long extractStreamExpireTimestampMs(@Nullable String url) {
        if (url == null || url.isEmpty()) return 0L;
        try {
            int searchFrom = 0;
            while (searchFrom < url.length()) {
                int idx = url.indexOf("expire=", searchFrom);
                if (idx == -1) return 0L;
                if (idx == 0 || url.charAt(idx - 1) == '?' || url.charAt(idx - 1) == '&') {
                    String part = url.substring(idx + 7);
                    int amp = part.indexOf('&');
                    int hash = part.indexOf('#');
                    int end = (amp != -1 && hash != -1) ? Math.min(amp, hash) : Math.max(amp, hash);
                    if (end != -1) part = part.substring(0, end);
                    long sec = Long.parseLong(part.trim());
                    return sec > 0L ? sec * 1000L : 0L;
                }
                searchFrom = idx + 7;
            }
        } catch (Exception ignored) {}
        return 0L;
    }

    public static boolean isStreamUrlExpired(@Nullable String url) {
        long expireMs = extractStreamExpireTimestampMs(url);
        return expireMs > 0L && (expireMs - System.currentTimeMillis()) < MIN_EXPIRE_BUFFER_MS;
    }

    private static final class WaiterList extends CopyOnWriteArrayList<OnStreamDetailsListener> {
    }

    private static final ConnectionPool SHARED_CONNECTION_POOL =
            new ConnectionPool(5, 90, TimeUnit.SECONDS);

    private static final OkHttpClient SHARED_HTTP_CLIENT = new OkHttpClient.Builder()
            .connectionPool(SHARED_CONNECTION_POOL)
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(30, TimeUnit.SECONDS)
            .writeTimeout(15, TimeUnit.SECONDS)
            .followRedirects(true)
            .followSslRedirects(true)
            .retryOnConnectionFailure(true)
            .build();

    // عميل مخصص للبث والتحميل يتشارك نفس الـ ConnectionPool وبمهل أطول للإنترنت الضعيف دون callTimeout يقطع المقاطع الطويلة
    private static final OkHttpClient STREAMING_HTTP_CLIENT = SHARED_HTTP_CLIENT.newBuilder()
            .connectTimeout(18, TimeUnit.SECONDS)
            .readTimeout(35, TimeUnit.SECONDS)
            .writeTimeout(15, TimeUnit.SECONDS)
            .build();

    private static final ConcurrentHashMap<String, CachedStream> STREAM_CACHE = new ConcurrentHashMap<>();
    private static final ConcurrentHashMap<String, String> JS_PLAYER_CACHE = new ConcurrentHashMap<>();
    private static final ConcurrentHashMap<String, WaiterList> IN_FLIGHT_REQUESTS = new ConcurrentHashMap<>();
    private static final CopyOnWriteArrayList<OnSongUrlUpdatedListener> SONG_UPDATE_LISTENERS = new CopyOnWriteArrayList<>();

    private static final AtomicInteger THREAD_COUNTER = new AtomicInteger(1);
    private static final ThreadFactory STREAM_THREAD_FACTORY = r -> {
        Thread t = new Thread(r, "nox-stream-" + THREAD_COUNTER.getAndIncrement());
        t.setDaemon(true);
        return t;
    };
    private static final ExecutorService STREAM_EXECUTOR = Executors.newFixedThreadPool(4, STREAM_THREAD_FACTORY);
    private static final Handler MAIN_HANDLER = new Handler(Looper.getMainLooper());

    private static final Object NEWPIPE_LOCK = new Object();
    private static final Object CACHE_LOAD_LOCK = new Object();
    private static final Object JS_CACHE_LOCK = new Object();

    private static volatile boolean isNewPipeInitialized = false;
    private static volatile boolean isPersistentCacheLoaded = false;
    private static volatile Context appContext;

    private final YouTubeSearchManager searchManager;
    private volatile List<HashMap<String, Object>> cachedSongList;

    public interface OnSongsFetchedListener {
        void onSuccess(List<HashMap<String, Object>> songs);
        void onError(Exception e);
    }

    public interface OnStreamReadyListener {
        void onStreamReady(String streamUrl);
        void onError(String error);
    }

    public interface OnStreamDetailsListener {
        void onStreamReady(String streamUrl, String userAgent, String title, long durationSeconds);
        void onError(String error);
    }

    public interface OnSongUrlUpdatedListener {
        void onSongUrlUpdated(String videoId, String newPlayablePath, long durationSeconds);
    }

    public OnlineMusicManager(Context context) {
        resolveAppContext(context);
        this.searchManager = new YouTubeSearchManager(appContext);
        this.cachedSongList = new ArrayList<>();
        if (!isNewPipeInitialized || !isPersistentCacheLoaded) {
            executeStreamTask(() -> {
                ensureNewPipeInitialized();
                loadPersistentStreamCache();
            });
        }
    }

    public YouTubeSearchManager getSearchManager() {
        return searchManager;
    }

    public static OkHttpClient getSharedHttpClient() {
        return SHARED_HTTP_CLIENT;
    }

    public static OkHttpClient getStreamingHttpClient() {
        return STREAMING_HTTP_CLIENT;
    }

    public static void registerSongUpdateListener(OnSongUrlUpdatedListener listener) {
        if (listener != null && !SONG_UPDATE_LISTENERS.contains(listener)) {
            SONG_UPDATE_LISTENERS.add(listener);
        }
    }

    public static void unregisterSongUpdateListener(OnSongUrlUpdatedListener listener) {
        if (listener != null) {
            SONG_UPDATE_LISTENERS.remove(listener);
        }
    }

    private static String normalizeAudioQuality(@Nullable String quality) {
        String clean = optTrimmed(quality);
        if (QUALITY_48.equals(clean) || QUALITY_64.equals(clean)) {
            return QUALITY_64;
        }
        if (QUALITY_128.equals(clean) || QUALITY_160.equals(clean)) {
            return clean;
        }
        return QUALITY_AUTO;
    }

    public static String getSelectedAudioQuality(@Nullable Context context) {
        Context ctx = resolveAppContext(context);
        if (ctx == null) return QUALITY_AUTO;
        try {
            MMKV prefs = NoxVault.prefs(ctx);
            if (prefs == null) return QUALITY_AUTO;
            String raw = prefs.decodeString(KEY_AUDIO_QUALITY, QUALITY_AUTO);
            String normalized = normalizeAudioQuality(raw);
            if (QUALITY_48.equals(optTrimmed(raw))) {
                prefs.encode(KEY_AUDIO_QUALITY, QUALITY_64);
            }
            return normalized;
        } catch (Exception ignored) {
            return QUALITY_AUTO;
        }
    }

    public static void setSelectedAudioQuality(@Nullable Context context, @Nullable String quality) {
        Context ctx = resolveAppContext(context);
        if (ctx == null) return;
        try {
            MMKV prefs = NoxVault.prefs(ctx);
            if (prefs != null) {
                prefs.encode(KEY_AUDIO_QUALITY, normalizeAudioQuality(quality));
            }
        } catch (Exception ignored) {}
        resetAllListsToCanonical();
    }

    public static String[] getKnownQualityTiers() {
        return KNOWN_QUALITY_TIERS.clone();
    }

    public static String getEffectiveQualityTier(@Nullable Context context) {
        resolveAppContext(context);
        return String.valueOf(resolveTargetBitrateKbps());
    }

    public static String buildQualityCacheKey(@Nullable String videoId, @Nullable Context context) {
        String cleanId = optTrimmed(videoId);
        if (cleanId.isEmpty()) return "";
        return cleanId + "_" + getEffectiveQualityTier(context);
    }

    public static void clearAllStreamCaches(@Nullable Context context) {
        STREAM_CACHE.clear();
        Context ctx = resolveAppContext(context);
        if (ctx != null) {
            try {
                MMKV cache = safeGetCacheMmkv(ctx);
                if (cache != null) {
                    String[] allKeys = cache.allKeys();
                    if (allKeys != null) {
                        for (String key : allKeys) {
                            if (key != null && key.startsWith(KEY_STREAM_PREFIX)) {
                                cache.removeValueForKey(key);
                            }
                        }
                    }
                }
            } catch (Exception ignored) {}
        }
        resetAllListsToCanonical();
    }

    private static void resetAllListsToCanonical() {
        resetListUrlsToCanonical(YouTubeSearchManager.getSharedTrendingCache());
        applyToMusicServiceSongList(OnlineMusicManager::resetListUrlsToCanonical);
    }

    private static void resetListUrlsToCanonical(@Nullable List<HashMap<String, Object>> list) {
        if (list == null) return;
        final List<HashMap<String, Object>> snapshot;
        try {
            snapshot = new ArrayList<>(list);
        } catch (Exception ignored) {
            return;
        }
        for (HashMap<String, Object> song : snapshot) {
            if (song == null || isProtectedLocalSong(song)) continue;
            String vId = optTrimmed(song.get("videoId"));
            if (!vId.isEmpty() && getValidCachedAudioFile(vId) == null) {
                String canonical = canonicalYoutubeUrl(vId);
                song.put("stream_url", canonical);
                song.put("path", canonical);
            }
        }
    }

    @SuppressWarnings("unchecked")
    private static void applyToMusicServiceSongList(Consumer<List<HashMap<String, Object>>> action) {
        if (action == null) return;
        for (String className : MUSIC_SERVICE_CLASSES) {
            try {
                Class<?> serviceClass = Class.forName(className);
                Field songListField = serviceClass.getDeclaredField("songList");
                if (!Modifier.isStatic(songListField.getModifiers())) continue;
                songListField.setAccessible(true);
                Object listObj = songListField.get(null);
                if (listObj instanceof List) {
                    action.accept((List<HashMap<String, Object>>) listObj);
                    return;
                }
            } catch (Exception ignored) {}
        }
    }

    @Nullable
    private static ConnectivityManager getConnectivityManager() {
        Context ctx = appContext;
        if (ctx == null) return null;
        try {
            return (ConnectivityManager) ctx.getSystemService(Context.CONNECTIVITY_SERVICE);
        } catch (Exception ignored) {
            return null;
        }
    }

    private static String buildStreamCacheKey(String videoId) {
        String cleanId = optTrimmed(videoId);
        return cleanId + "_" + resolveTargetBitrateKbps();
    }

    private static int resolveTargetBitrateKbps() {
        String quality = getSelectedAudioQuality(appContext);
        if (QUALITY_64.equals(quality)) return 64;
        if (QUALITY_128.equals(quality)) return 128;
        if (QUALITY_160.equals(quality)) return 160;

        ConnectivityManager cm = getConnectivityManager();
        if (cm != null) {
            try {
                Network activeNetwork = cm.getActiveNetwork();
                if (activeNetwork == null) {
                    return 64;
                }
                NetworkCapabilities caps = cm.getNetworkCapabilities(activeNetwork);
                boolean isMetered = cm.isActiveNetworkMetered()
                        || (caps != null && !caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_NOT_METERED));

                if (caps != null) {
                    int downKbps = caps.getLinkDownstreamBandwidthKbps();
                    if (caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)
                            || caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET)) {
                        if (isMetered) {
                            return downKbps >= 3000 ? 128 : 64;
                        }
                        return 160;
                    }
                    if (caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR)) {
                        return downKbps >= 2500 ? 128 : 64;
                    }
                    if (caps.hasTransport(NetworkCapabilities.TRANSPORT_VPN)) {
                        return isMetered ? 64 : 160;
                    }
                }
                return isMetered ? 64 : 128;
            } catch (Exception ignored) {}
        }
        return 128;
    }

    private static String detectDeviceCountry() {
        String country = "";
        try {
            Context ctx = appContext;
            if (ctx != null) {
                TelephonyManager tm = (TelephonyManager) ctx.getSystemService(Context.TELEPHONY_SERVICE);
                if (tm != null) {
                    String simCountry = optTrimmed(tm.getSimCountryIso());
                    if (simCountry.length() == 2) {
                        country = simCountry.toUpperCase(Locale.US);
                    } else {
                        String netCountry = optTrimmed(tm.getNetworkCountryIso());
                        if (netCountry.length() == 2) {
                            country = netCountry.toUpperCase(Locale.US);
                        }
                    }
                }
            }
        } catch (Exception ignored) {}

        if (country.isEmpty()) {
            try {
                String localeCountry = optTrimmed(Locale.getDefault().getCountry());
                if (localeCountry.length() == 2) {
                    country = localeCountry.toUpperCase(Locale.US);
                }
            } catch (Exception ignored) {}
        }
        return country;
    }

    private static void ensureNewPipeInitialized() {
        if (isNewPipeInitialized) return;
        synchronized (NEWPIPE_LOCK) {
            if (isNewPipeInitialized) return;
            String lang = "en";
            try {
                String detected = optTrimmed(Locale.getDefault().getLanguage());
                if (!detected.isEmpty()) lang = detected;
            } catch (Exception ignored) {}

            String country = detectDeviceCountry();
            try {
                if (!country.isEmpty()) {
                    NewPipe.init(new OkHttpDownloader(), new Localization(lang, country), new ContentCountry(country));
                } else {
                    NewPipe.init(new OkHttpDownloader(), new Localization(lang));
                }
                isNewPipeInitialized = true;
            } catch (Exception ignored) {}
        }
    }

    public static void enrichSongFromCache(@Nullable HashMap<String, Object> songMap) {
        if (songMap == null) return;

        String videoId = optTrimmed(songMap.get("videoId"));
        if (videoId.isEmpty()) {
            videoId = extractVideoIdFromUrl(optTrimmed(songMap.get("stream_url")));
        }
        if (videoId.isEmpty()) {
            videoId = extractVideoIdFromUrl(optTrimmed(songMap.get("path")));
        }
        if (videoId.isEmpty()) return;

        songMap.put("videoId", videoId);

        try {
            if (Boolean.TRUE.equals(songMap.get("is_liked"))) {
                YouTubeAccountManager.markSongLiked(appContext, videoId, true);
            } else if (YouTubeAccountManager.isSongLiked(appContext, videoId)) {
                songMap.put("is_liked", true);
            } else if (!songMap.containsKey("is_liked")) {
                songMap.put("is_liked", false);
            }
        } catch (Exception ignored) {}

        // لا تستبدل أبداً مسار أغنية محمّلة أوفلاين أو ملف محلي سليم برابط بث
        if (isProtectedLocalSong(songMap)) {
            return;
        }

        songMap.put("is_online", true);

        long knownDurationMs = parseLongSafe(songMap.get("duration"));
        File validLocalFile = getValidCachedAudioFile(videoId, knownDurationMs);
        if (validLocalFile != null) {
            String localPath = validLocalFile.getAbsolutePath();
            songMap.put("stream_url", localPath);
            songMap.put("path", localPath);
            return;
        }

        loadPersistentStreamCache();
        String cacheKey = buildStreamCacheKey(videoId);
        CachedStream cached = STREAM_CACHE.get(cacheKey);
        if (cached != null) {
            if (cached.isValid()) {
                songMap.put("stream_url", cached.streamUrl);
                songMap.put("path", cached.streamUrl);
                if (cached.durationSeconds > 0L) {
                    songMap.put("duration", cached.durationSeconds * 1000L);
                }
            } else {
                STREAM_CACHE.remove(cacheKey);
                removeCacheMmkvKey(KEY_STREAM_PREFIX + cacheKey);
            }
        }
    }

    private static void loadPersistentStreamCache() {
        Context ctx = appContext;
        if (ctx == null || isPersistentCacheLoaded) return;
        synchronized (CACHE_LOAD_LOCK) {
            if (isPersistentCacheLoaded) return;
            try {
                MMKV cache = safeGetCacheMmkv(ctx);
                if (cache == null) return;
                String[] allKeys = cache.allKeys();

                if (allKeys != null) {
                    for (String mmkvKey : allKeys) {
                        if (mmkvKey == null || !mmkvKey.startsWith(KEY_STREAM_PREFIX)) continue;

                        String cacheKey = mmkvKey.substring(KEY_STREAM_PREFIX.length());
                        String rawVal = cache.decodeString(mmkvKey, "");
                        if (cacheKey.isEmpty() || rawVal == null || rawVal.isEmpty()) {
                            cache.removeValueForKey(mmkvKey);
                            continue;
                        }

                        try {
                            JSONObject json = new JSONObject(rawVal);
                            CachedStream cs = new CachedStream(
                                    json.optString("streamUrl", ""),
                                    json.optString("userAgent", DEFAULT_USER_AGENT),
                                    json.optString("title", ""),
                                    json.optLong("durationSeconds", 0L),
                                    json.optLong("timestamp", 0L),
                                    json.optString("formatExtension", "webm")
                            );
                            if (cs.isValid()) {
                                STREAM_CACHE.put(cacheKey, cs);
                            } else {
                                cache.removeValueForKey(mmkvKey);
                            }
                        } catch (Exception parseError) {
                            cache.removeValueForKey(mmkvKey);
                        }
                    }
                }

                pruneStreamCacheIfNeeded(cache);
                isPersistentCacheLoaded = true;
            } catch (Exception ignored) {}
        }
    }

    private static void pruneStreamCacheIfNeeded(@Nullable MMKV cache) {
        if (STREAM_CACHE.size() <= MAX_STREAM_CACHE_ENTRIES) return;

        for (String key : new ArrayList<>(STREAM_CACHE.keySet())) {
            CachedStream val = STREAM_CACHE.get(key);
            if (val == null || !val.isValid()) {
                STREAM_CACHE.remove(key);
                if (cache != null) {
                    try { cache.removeValueForKey(KEY_STREAM_PREFIX + key); } catch (Exception ignored) {}
                }
            }
        }

        while (STREAM_CACHE.size() > MAX_STREAM_CACHE_ENTRIES) {
            String oldestKey = null;
            long oldestTs = Long.MAX_VALUE;
            for (Map.Entry<String, CachedStream> entry : STREAM_CACHE.entrySet()) {
                CachedStream val = entry.getValue();
                if (val != null && val.timestamp < oldestTs) {
                    oldestTs = val.timestamp;
                    oldestKey = entry.getKey();
                }
            }
            if (oldestKey == null) break;
            STREAM_CACHE.remove(oldestKey);
            if (cache != null) {
                try { cache.removeValueForKey(KEY_STREAM_PREFIX + oldestKey); } catch (Exception ignored) {}
            }
        }
    }

    public static void savePersistentStreamCache(@Nullable String cacheKey, @Nullable CachedStream cs) {
        Context ctx = appContext;
        if (ctx == null || cacheKey == null || cacheKey.trim().isEmpty() || cs == null || !cs.isValid()) {
            return;
        }
        try {
            JSONObject json = new JSONObject();
            json.put("streamUrl", cs.streamUrl);
            json.put("userAgent", cs.userAgent);
            json.put("title", cs.title);
            json.put("durationSeconds", cs.durationSeconds);
            json.put("timestamp", cs.timestamp);
            json.put("formatExtension", cs.formatExtension);

            MMKV cache = safeGetCacheMmkv(ctx);
            if (cache != null) {
                cache.encode(KEY_STREAM_PREFIX + cacheKey.trim(), json.toString());
                pruneStreamCacheIfNeeded(cache);
            }
        } catch (Exception ignored) {}
    }

    public static void invalidateStreamCache(@Nullable String videoId) {
        String cleanId = optTrimmed(videoId);
        if (cleanId.isEmpty()) return;

        MMKV cache = safeGetCacheMmkv(appContext);
        for (String suffix : ALL_CACHE_SUFFIXES) {
            String key = cleanId + suffix;
            STREAM_CACHE.remove(key);
            if (cache != null) {
                try { cache.removeValueForKey(KEY_STREAM_PREFIX + key); } catch (Exception ignored) {}
            }
        }

        updateGlobalListsStatic(cleanId, canonicalYoutubeUrl(cleanId), 0L, true);
    }

    public void handlePlaybackHttpError(@Nullable String videoId, int httpStatusCode, @Nullable OnStreamDetailsListener listener) {
        if (optTrimmed(videoId).isEmpty()) {
            notifyErrorOnMain(listener, "Invalid video ID for recovery");
            return;
        }

        if (httpStatusCode == 403 || httpStatusCode == 410) {
            invalidateStreamCache(videoId);
            refreshStreamDetails(videoId, listener);
        } else {
            notifyErrorOnMain(listener, "Playback HTTP error: " + httpStatusCode);
        }
    }

    public void refreshStreamDetails(@Nullable String videoId, @Nullable OnStreamDetailsListener listener) {
        invalidateStreamCache(videoId);
        extractStreamDetailsInternal(videoId, true, listener);
    }

    @Nullable
    public static File getAudioCacheDir() {
        Context ctx = appContext;
        if (ctx == null) return null;
        try {
            File dir = new File(ctx.getFilesDir(), AUDIO_CACHE_FOLDER);
            if (!dir.exists()) {
                dir.mkdirs();
            }
            return (dir.exists() && dir.isDirectory()) ? dir : null;
        } catch (Exception ignored) {
            return null;
        }
    }

    private static long lookupKnownDurationMs(String cleanId) {
        if (cleanId.isEmpty()) return 0L;
        CachedStream active = STREAM_CACHE.get(buildStreamCacheKey(cleanId));
        if (active != null && active.durationSeconds > 0L) {
            return active.durationSeconds * 1000L;
        }
        String prefix = cleanId + "_";
        for (Map.Entry<String, CachedStream> entry : STREAM_CACHE.entrySet()) {
            String k = entry.getKey();
            CachedStream v = entry.getValue();
            if (k != null && k.startsWith(prefix) && v != null && v.durationSeconds > 0L) {
                return v.durationSeconds * 1000L;
            }
        }
        return 0L;
    }

    private static long getRecordedAudioFileSize(String cleanId) {
        if (cleanId.isEmpty()) return 0L;
        MMKV cache = safeGetCacheMmkv(appContext);
        if (cache == null) return 0L;
        try {
            return Math.max(0L, cache.decodeLong(KEY_AUDIO_SIZE_PREFIX + cleanId, 0L));
        } catch (Exception ignored) {
            return 0L;
        }
    }

    private static void saveRecordedAudioFileSize(String cleanId, long byteSize) {
        if (cleanId.isEmpty()) return;
        MMKV cache = safeGetCacheMmkv(appContext);
        if (cache == null) return;
        try {
            if (byteSize > 0L) {
                cache.encode(KEY_AUDIO_SIZE_PREFIX + cleanId, byteSize);
            } else {
                cache.removeValueForKey(KEY_AUDIO_SIZE_PREFIX + cleanId);
            }
        } catch (Exception ignored) {}
    }

    public static boolean isValidCachedAudioFile(@Nullable File file) {
        return isValidCachedAudioFile(file, 0L);
    }

    public static boolean isValidCachedAudioFile(@Nullable File file, long knownDurationMs) {
        return isValidCachedAudioFileInternal(file, knownDurationMs, 0L);
    }

    private static boolean isValidCachedAudioFileInternal(@Nullable File file, long knownDurationMs, long expectedExactBytes) {
        if (file == null) return false;
        try {
            if (!file.exists() || !file.isFile() || !file.canRead()) {
                return false;
            }
            String name = file.getName().toLowerCase(Locale.US);
            if (name.endsWith(".tmp") || name.endsWith(".part")) {
                return false;
            }

            long actualLength = file.length();
            if (actualLength <= 0L) {
                return false;
            }

            if (expectedExactBytes > 0L && actualLength != expectedExactBytes) {
                return false;
            }

            long minRequiredBytes;
            if (knownDurationMs > 0L) {
                long durationFloorBytes = (knownDurationMs / 1000L) * MIN_BYTES_PER_SECOND_FLOOR;
                minRequiredBytes = Math.max(MIN_SHORT_AUDIO_BYTES, durationFloorBytes);
            } else {
                minRequiredBytes = MIN_UNKNOWN_DURATION_BYTES;
            }

            if (actualLength < minRequiredBytes) {
                return false;
            }

            try (FileInputStream fis = new FileInputStream(file)) {
                byte[] header = new byte[24];
                int read = fis.read(header);
                if (read < 8) return false;
                String prefix = new String(header, 0, read, StandardCharsets.UTF_8).trim().toLowerCase(Locale.US);
                return !prefix.startsWith("<!doctype")
                        && !prefix.startsWith("<html")
                        && !prefix.startsWith("<?xml")
                        && !prefix.startsWith("{")
                        && !prefix.startsWith("[");
            }
        } catch (Exception ignored) {
            return false;
        }
    }

    @Nullable
    public static File getValidCachedAudioFile(@Nullable String videoId) {
        return getValidCachedAudioFile(videoId, 0L);
    }

    @Nullable
    public static File getValidCachedAudioFile(@Nullable String videoId, long knownDurationMs) {
        String cleanId = optTrimmed(videoId);
        if (appContext == null || !isSafeIdToken(cleanId)) return null;

        File cacheDir = getAudioCacheDir();
        if (cacheDir == null) return null;

        long effectiveDurationMs = knownDurationMs > 0L ? knownDurationMs : lookupKnownDurationMs(cleanId);
        long expectedExactBytes = getRecordedAudioFileSize(cleanId);

        for (String ext : SUPPORTED_AUDIO_EXTENSIONS) {
            File candidate = new File(cacheDir, cleanId + "." + ext);
            if (candidate.exists()) {
                if (isValidCachedAudioFileInternal(candidate, effectiveDurationMs, expectedExactBytes)) {
                    return candidate;
                }
                deleteQuietly(candidate);
                saveRecordedAudioFileSize(cleanId, 0L);
            }
        }
        return null;
    }

    @Nullable
    public static File getTempCacheFile(@Nullable String videoId, @Nullable String extension) {
        File cacheDir = getAudioCacheDir();
        String cleanId = optTrimmed(videoId);
        if (cacheDir == null || !isSafeIdToken(cleanId)) return null;

        String safeExt = sanitizeExtension(extension);
        return new File(cacheDir, cleanId + "_" + System.nanoTime() + "." + safeExt + ".tmp");
    }

    @Nullable
    public static File commitTempFileToCache(@Nullable File tempFile, @Nullable String videoId, @Nullable String extension) {
        return commitTempFileToCache(tempFile, videoId, extension, 0L);
    }

    @Nullable
    public static File commitTempFileToCache(
            @Nullable File tempFile,
            @Nullable String videoId,
            @Nullable String extension,
            long expectedContentLength
    ) {
        String cleanId = optTrimmed(videoId);
        if (tempFile == null || !tempFile.exists() || !isSafeIdToken(cleanId)) {
            deleteQuietly(tempFile);
            return null;
        }

        File cacheDir = getAudioCacheDir();
        if (cacheDir == null) {
            deleteQuietly(tempFile);
            return null;
        }

        File finalFile = new File(cacheDir, cleanId + "." + sanitizeExtension(extension));
        long expectedDurationMs = lookupKnownDurationMs(cleanId);
        long exactBytes = expectedContentLength > 0L ? expectedContentLength : 0L;

        if (!isValidCachedAudioFileInternal(tempFile, expectedDurationMs, exactBytes)) {
            deleteQuietly(tempFile);
            return null;
        }

        try {
            moveFileAtomically(tempFile, finalFile);
            long committedSize = exactBytes > 0L ? exactBytes : finalFile.length();
            if (isValidCachedAudioFileInternal(finalFile, expectedDurationMs, exactBytes)) {
                saveRecordedAudioFileSize(cleanId, committedSize);
                updateGlobalListsStatic(cleanId, finalFile.getAbsolutePath(), 0L, true);
                return finalFile;
            }
            deleteQuietly(finalFile);
            saveRecordedAudioFileSize(cleanId, 0L);
        } catch (Exception ignored) {
            deleteQuietly(finalFile);
            deleteQuietly(tempFile);
            saveRecordedAudioFileSize(cleanId, 0L);
        }
        return null;
    }

    public static boolean isDummyYoutubeUrl(@Nullable String url) {
        if (url == null || url.isEmpty()) return false;
        String lower = url.toLowerCase(Locale.US);
        return lower.contains("youtube.com/watch")
                || lower.contains("youtu.be/")
                || lower.contains("youtube.com/shorts/")
                || lower.contains("youtube.com/embed/")
                || lower.contains("music.youtube.com/watch");
    }

    public static String extractVideoIdFromUrl(@Nullable String url) {
        String cleanUrl = optTrimmed(url);
        if (cleanUrl.isEmpty()) return "";
        String lower = cleanUrl.toLowerCase(Locale.US);

        if (lower.contains("youtube.com/")) {
            int qIdx = cleanUrl.indexOf("?v=");
            if (qIdx != -1) {
                return sanitizeExtractedId(trimAtDelimiters(cleanUrl.substring(qIdx + 3)));
            }
            int ampIdx = cleanUrl.indexOf("&v=");
            if (ampIdx != -1) {
                return sanitizeExtractedId(trimAtDelimiters(cleanUrl.substring(ampIdx + 3)));
            }
            int shortsIdx = lower.indexOf("/shorts/");
            if (shortsIdx != -1) {
                return sanitizeExtractedId(trimAtDelimiters(cleanUrl.substring(shortsIdx + 8)));
            }
            int embedIdx = lower.indexOf("/embed/");
            if (embedIdx != -1) {
                return sanitizeExtractedId(trimAtDelimiters(cleanUrl.substring(embedIdx + 7)));
            }
        }
        int youtuBeIdx = lower.indexOf("youtu.be/");
        if (youtuBeIdx != -1) {
            return sanitizeExtractedId(trimAtDelimiters(cleanUrl.substring(youtuBeIdx + 9)));
        }
        return "";
    }

    private static String trimAtDelimiters(String value) {
        int end = value.length();
        for (char d : new char[]{'&', '?', '/', '#'}) {
            int idx = value.indexOf(d);
            if (idx != -1 && idx < end) {
                end = idx;
            }
        }
        return value.substring(0, end);
    }

    private static String sanitizeExtractedId(@Nullable String rawId) {
        String clean = optTrimmed(rawId);
        return isSafeIdToken(clean) ? clean : "";
    }

    public void fetchOnlineSongs(OnSongsFetchedListener listener) {
        fetchOnlineSongs(25, listener);
    }

    public void fetchOnlineSongs(int limit, @Nullable final OnSongsFetchedListener listener) {
        if (searchManager == null) {
            if (listener != null) listener.onError(new IllegalStateException("Search manager unavailable"));
            return;
        }
        searchManager.fetchTrendingSongs(Math.max(1, limit), wrapSongsListener(listener));
    }

    public void searchSongs(String query, @Nullable final OnSongsFetchedListener listener) {
        if (searchManager == null) {
            if (listener != null) listener.onError(new IllegalStateException("Search manager unavailable"));
            return;
        }
        searchManager.searchSongs(query, wrapSongsListener(listener));
    }

    private OnSongsFetchedListener wrapSongsListener(@Nullable final OnSongsFetchedListener listener) {
        return new OnSongsFetchedListener() {
            @Override
            public void onSuccess(List<HashMap<String, Object>> songs) {
                cachedSongList = songs != null ? new ArrayList<>(songs) : new ArrayList<>();
                if (listener != null) listener.onSuccess(songs);
            }

            @Override
            public void onError(Exception e) {
                if (listener != null) listener.onError(e);
            }
        };
    }

    private List<HashMap<String, Object>> sliceList(@Nullable List<HashMap<String, Object>> source, int limit) {
        if (source == null || limit <= 0) return new ArrayList<>();
        try {
            List<HashMap<String, Object>> copy = new ArrayList<>(source);
            if (copy.size() <= limit) return copy;
            return new ArrayList<>(copy.subList(0, limit));
        } catch (Exception ignored) {
            return new ArrayList<>();
        }
    }

    public void extractStreamUrl(@Nullable String videoId, @Nullable final OnStreamReadyListener listener) {
        extractStreamDetails(videoId, new OnStreamDetailsListener() {
            @Override
            public void onStreamReady(String streamUrl, String userAgent, String title, long durationSeconds) {
                if (listener != null) listener.onStreamReady(streamUrl);
            }

            @Override
            public void onError(String error) {
                if (listener != null) listener.onError(error);
            }
        });
    }

    public void extractStreamDetails(@Nullable String videoId, @Nullable OnStreamDetailsListener listener) {
        extractStreamDetailsInternal(videoId, false, listener);
    }

    private void extractStreamDetailsInternal(@Nullable String videoId, final boolean forceRefresh, @Nullable final OnStreamDetailsListener listener) {
        final String cleanId = optTrimmed(videoId);
        if (cleanId.isEmpty() || !isSafeIdToken(cleanId)) {
            notifyErrorOnMain(listener, "Video ID is missing or invalid");
            return;
        }

        final String qualityCacheKey = buildStreamCacheKey(cleanId);

        File validLocalFile = getValidCachedAudioFile(cleanId);
        if (validLocalFile != null) {
            final String localPath = validLocalFile.getAbsolutePath();
            final long durSec = lookupKnownDurationMs(cleanId) / 1000L;
            updateAllSongLists(cleanId, localPath, durSec);
            if (listener != null) {
                MAIN_HANDLER.post(() -> listener.onStreamReady(localPath, DEFAULT_USER_AGENT, "", durSec));
            }
            return;
        }

        if (!forceRefresh) {
            if (!isPersistentCacheLoaded) {
                loadPersistentStreamCache();
            }
            final CachedStream cached = STREAM_CACHE.get(qualityCacheKey);
            if (cached != null) {
                if (cached.isValid()) {
                    updateAllSongLists(cleanId, cached.streamUrl, cached.durationSeconds);
                    if (listener != null) {
                        MAIN_HANDLER.post(() -> listener.onStreamReady(cached.streamUrl, cached.userAgent, cached.title, cached.durationSeconds));
                    }
                    return;
                }
                STREAM_CACHE.remove(qualityCacheKey);
                removeCacheMmkvKey(KEY_STREAM_PREFIX + qualityCacheKey);
            }
        }

        final String inFlightKey = forceRefresh ? (qualityCacheKey + "_refresh") : qualityCacheKey;
        synchronized (IN_FLIGHT_REQUESTS) {
            WaiterList existingWaiters = IN_FLIGHT_REQUESTS.get(inFlightKey);
            if (existingWaiters != null) {
                if (listener != null) existingWaiters.add(listener);
                return;
            }
            WaiterList newWaiters = new WaiterList();
            if (listener != null) newWaiters.add(listener);
            IN_FLIGHT_REQUESTS.put(inFlightKey, newWaiters);
        }

        boolean scheduled = executeStreamTask(() -> {
            WaiterList waiters = null;
            boolean notified = false;
            try {
                Throwable lastError = null;
                StreamInfo streamInfo = null;
                boolean clearedJsOnThisRun = false;

                if (forceRefresh) {
                    clearPlayerJsCaches();
                    clearedJsOnThisRun = true;
                }

                for (int attempt = 0; attempt <= MAX_EXTRACTION_RETRIES; attempt++) {
                    try {
                        ensureNewPipeInitialized();
                        streamInfo = StreamInfo.getInfo(ServiceList.YouTube, canonicalYoutubeUrl(cleanId));
                        lastError = null;
                        break;
                    } catch (ReCaptchaException reCaptcha) {
                        lastError = reCaptcha;
                        break;
                    } catch (IOException networkEx) {
                        lastError = networkEx;
                        if (attempt < MAX_EXTRACTION_RETRIES) {
                            try {
                                Thread.sleep(400L * (attempt + 1));
                            } catch (InterruptedException ie) {
                                Thread.currentThread().interrupt();
                                break;
                            }
                        }
                    } catch (Exception parseOrSignatureEx) {
                        lastError = parseOrSignatureEx;
                        if (!clearedJsOnThisRun && attempt < MAX_EXTRACTION_RETRIES) {
                            clearPlayerJsCaches();
                            clearedJsOnThisRun = true;
                        } else {
                            break;
                        }
                    }
                }

                synchronized (IN_FLIGHT_REQUESTS) {
                    waiters = IN_FLIGHT_REQUESTS.remove(inFlightKey);
                }

                if (lastError != null || streamInfo == null) {
                    String msg = (lastError != null && lastError.getMessage() != null && !lastError.getMessage().isEmpty())
                            ? lastError.getMessage()
                            : "Failed to extract audio stream";
                    notifyWaitersError(waiters, msg);
                    notified = true;
                    return;
                }

                StreamType type = streamInfo.getStreamType();
                if (type == StreamType.LIVE_STREAM || type == StreamType.AUDIO_LIVE_STREAM) {
                    notifyWaitersError(waiters, "Live streams are not supported");
                    notified = true;
                    return;
                }

                final StreamSelection selection = selectBestAudioStream(streamInfo);
                if (selection != null && selection.isPlayable()) {
                    final String title = streamInfo.getName() != null ? streamInfo.getName() : "";
                    final long duration = Math.max(0L, streamInfo.getDuration());

                    CachedStream result = new CachedStream(
                            selection.url,
                            DEFAULT_USER_AGENT,
                            title,
                            duration,
                            System.currentTimeMillis(),
                            selection.extension
                    );

                    if (result.isValid()) {
                        STREAM_CACHE.put(qualityCacheKey, result);
                        savePersistentStreamCache(qualityCacheKey, result);
                        updateAllSongLists(cleanId, selection.url, duration);

                        final WaiterList readyWaiters = waiters;
                        if (readyWaiters != null && !readyWaiters.isEmpty()) {
                            MAIN_HANDLER.post(() -> {
                                for (OnStreamDetailsListener w : readyWaiters) {
                                    if (w != null) {
                                        w.onStreamReady(selection.url, DEFAULT_USER_AGENT, title, duration);
                                    }
                                }
                            });
                        }
                        notified = true;
                    } else {
                        notifyWaitersError(waiters, "Extracted stream URL failed validation");
                        notified = true;
                    }
                } else {
                    notifyWaitersError(waiters, "No compatible direct audio stream found");
                    notified = true;
                }
            } catch (Throwable unexpected) {
                if (waiters == null) {
                    synchronized (IN_FLIGHT_REQUESTS) {
                        waiters = IN_FLIGHT_REQUESTS.remove(inFlightKey);
                    }
                }
                if (!notified) {
                    String msg = (unexpected.getMessage() != null && !unexpected.getMessage().isEmpty())
                            ? unexpected.getMessage()
                            : "Unexpected extraction failure";
                    notifyWaitersError(waiters, msg);
                    notified = true;
                }
            } finally {
                if (!notified) {
                    WaiterList stranded;
                    synchronized (IN_FLIGHT_REQUESTS) {
                        stranded = IN_FLIGHT_REQUESTS.remove(inFlightKey);
                    }
                    notifyWaitersError(stranded, "Extraction terminated unexpectedly");
                }
            }
        });

        if (!scheduled) {
            WaiterList failedWaiters;
            synchronized (IN_FLIGHT_REQUESTS) {
                failedWaiters = IN_FLIGHT_REQUESTS.remove(inFlightKey);
            }
            notifyWaitersError(failedWaiters, "Stream executor unavailable");
        }
    }

    private static boolean executeStreamTask(@NonNull Runnable task) {
        try {
            STREAM_EXECUTOR.execute(task);
            return true;
        } catch (RuntimeException ignored) {
            return false;
        }
    }

    private static void notifyErrorOnMain(@Nullable final OnStreamDetailsListener listener, final String error) {
        if (listener == null) return;
        MAIN_HANDLER.post(() -> listener.onError(error != null ? error : "Unknown error"));
    }

    private static void notifyWaitersError(@Nullable final WaiterList waiters, final String error) {
        if (waiters == null || waiters.isEmpty()) return;
        final String safeError = error != null ? error : "Unknown error";
        MAIN_HANDLER.post(() -> {
            for (OnStreamDetailsListener w : waiters) {
                if (w != null) {
                    w.onError(safeError);
                }
            }
        });
    }

    private static final class StreamSelection {
        final String url;
        final String extension;
        final boolean isProgressive;
        final int compatibilityRank;
        final int bitrateDiff;

        StreamSelection(String url, String extension, boolean isProgressive, int compatibilityRank, int bitrateDiff) {
            this.url = url;
            this.extension = extension;
            this.isProgressive = isProgressive;
            this.compatibilityRank = compatibilityRank;
            this.bitrateDiff = bitrateDiff;
        }

        boolean isPlayable() {
            return isPlayableHttpUrl(url);
        }
    }

    @Nullable
    private StreamSelection selectBestAudioStream(@Nullable StreamInfo streamInfo) {
        if (streamInfo == null) return null;

        List<AudioStream> audioStreams;
        try {
            audioStreams = streamInfo.getAudioStreams();
        } catch (Exception ignored) {
            return null;
        }
        if (audioStreams == null || audioStreams.isEmpty()) return null;

        int targetBitrate = resolveTargetBitrateKbps();
        StreamSelection bestCandidate = null;

        for (AudioStream stream : audioStreams) {
            try {
                if (stream == null || !stream.isUrl()) continue;

                String url = stream.getContent();
                if (!isPlayableHttpUrl(url)) continue;

                String lowerUrl = url.toLowerCase(Locale.US);
                if (lowerUrl.contains(".m3u8") || lowerUrl.contains(".mpd") || lowerUrl.contains("manifest.googlevideo.com")) {
                    continue;
                }

                DeliveryMethod method = stream.getDeliveryMethod();
                if (method != DeliveryMethod.PROGRESSIVE_HTTP && method != DeliveryMethod.DASH) {
                    continue;
                }

                boolean isProgressive = (method == DeliveryMethod.PROGRESSIVE_HTTP);
                MediaFormat format = stream.getFormat();
                String ext = resolveExtensionFromMediaFormat(format);
                int compatRank = getFormatCompatibilityRank(format, method);

                int bitrate = stream.getAverageBitrate();
                if (bitrate > 1000) bitrate /= 1000;

                int bitrateDiff = computeBitratePenalty(bitrate, targetBitrate);
                StreamSelection candidate = new StreamSelection(url, ext, isProgressive, compatRank, bitrateDiff);
                if (bestCandidate == null || isBetterCandidate(candidate, bestCandidate)) {
                    bestCandidate = candidate;
                }
            } catch (Exception ignored) {}
        }

        return bestCandidate;
    }

    private static int computeBitratePenalty(int bitrateKbps, int targetBitrateKbps) {
        if (bitrateKbps <= 0) {
            return 999;
        }
        if (targetBitrateKbps >= 160) {
            // في الجودة العالية: تفضيل أعلى دفق متاح حول 160kbps (وOpus 135-160 يتقدم على 128)
            if (bitrateKbps <= 160) {
                return 160 - bitrateKbps;
            }
            return Math.min(20, (bitrateKbps - 160) / 4);
        }
        if (targetBitrateKbps >= 128) {
            // في الجودة المتوسطة: تفضيل 128-160 بدلاً من الهبوط إلى 70kbps
            if (bitrateKbps <= 160) {
                return Math.abs(128 - bitrateKbps);
            }
            return 32 + (bitrateKbps - 160) * 2;
        }
        // في الجودة المنخفضة (64kbps): السماح بـ 70kbps قبل الهبوط إلى 48kbps
        if (bitrateKbps <= targetBitrateKbps) {
            return targetBitrateKbps - bitrateKbps;
        }
        return (int) Math.ceil((bitrateKbps - targetBitrateKbps) * 1.25);
    }

    private boolean isBetterCandidate(StreamSelection candidate, StreamSelection currentBest) {
        if (candidate.isProgressive != currentBest.isProgressive) {
            return candidate.isProgressive;
        }
        if (candidate.bitrateDiff != currentBest.bitrateDiff) {
            return candidate.bitrateDiff < currentBest.bitrateDiff;
        }
        return candidate.compatibilityRank > currentBest.compatibilityRank;
    }

    private String resolveExtensionFromMediaFormat(@Nullable MediaFormat format) {
        if (format == null) return "webm";
        switch (format) {
            case WEBMA:
            case OPUS:
                return "webm";
            case OGG:
                return "ogg";
            case M4A:
            case MPEG_4:
                return "m4a";
            case MP3:
                return "mp3";
            default:
                String suffix = optTrimmed(format.getSuffix()).toLowerCase(Locale.US);
                if (suffix.contains("webma") || suffix.contains("opus")) return "webm";
                return suffix.isEmpty() ? "webm" : suffix;
        }
    }

    private int getFormatCompatibilityRank(@Nullable MediaFormat format, DeliveryMethod method) {
        int score = (method == DeliveryMethod.PROGRESSIVE_HTTP) ? 10 : 0;
        if (format == null) return score + 1;

        switch (format) {
            case OPUS:
            case WEBMA:
                return score + 6;
            case M4A:
            case MPEG_4:
                return score + 4;
            case MP3:
                return score + 3;
            default:
                return score + 1;
        }
    }

    private void updateAllSongLists(String videoId, String newPlayablePath, long durationSeconds) {
        updateListEntry(cachedSongList, videoId, newPlayablePath, durationSeconds, true);
        updateGlobalListsStatic(videoId, newPlayablePath, durationSeconds, true);
    }

    private static void updateGlobalListsStatic(
            final String videoId,
            final String newPlayablePath,
            final long durationSeconds,
            final boolean preserveLocalFiles
    ) {
        updateListEntry(YouTubeSearchManager.getSharedTrendingCache(), videoId, newPlayablePath, durationSeconds, preserveLocalFiles);
        applyToMusicServiceSongList(list -> updateListEntry(list, videoId, newPlayablePath, durationSeconds, preserveLocalFiles));
        try {
            YouTubeLibraryManager.updateCachedListsStreamUrl(videoId, newPlayablePath, durationSeconds);
        } catch (Exception ignored) {}

        for (OnSongUrlUpdatedListener listener : SONG_UPDATE_LISTENERS) {
            try {
                if (listener != null) {
                    listener.onSongUrlUpdated(videoId, newPlayablePath, durationSeconds);
                }
            } catch (Exception ignored) {}
        }
    }

    private static void updateListEntry(
            @Nullable List<HashMap<String, Object>> list,
            @Nullable String videoId,
            @Nullable String newPlayablePath,
            long durationSeconds,
            boolean preserveLocalFiles
    ) {
        if (list == null || videoId == null || newPlayablePath == null) return;
        final List<HashMap<String, Object>> snapshot;
        try {
            snapshot = new ArrayList<>(list);
        } catch (Exception ignored) {
            return;
        }
        for (HashMap<String, Object> song : snapshot) {
            if (song == null) continue;
            if (!videoId.equals(optTrimmed(song.get("videoId")))) continue;
            if (preserveLocalFiles && isProtectedLocalSong(song)) continue;
            song.put("stream_url", newPlayablePath);
            song.put("path", newPlayablePath);
            if (durationSeconds > 0L) {
                song.put("duration", durationSeconds * 1000L);
            }
        }
    }

    private static boolean isProtectedLocalSong(@Nullable HashMap<String, Object> song) {
        if (song == null) return false;
        if (Boolean.TRUE.equals(song.get("is_offline_download"))) {
            return true;
        }
        for (String key : new String[]{"stream_url", "path", "audio"}) {
            String p = optTrimmed(song.get(key));
            if (p.isEmpty() || p.startsWith("http://") || p.startsWith("https://") || p.startsWith("mflow://")) {
                continue;
            }
            if (p.startsWith("content://")) {
                return true;
            }
            if (p.contains("/offline_downloads/")) {
                return true;
            }
            try {
                File f = new File(p);
                if (f.exists() && f.isFile() && f.length() > 0L && !p.contains("/" + AUDIO_CACHE_FOLDER + "/")) {
                    return true;
                }
            } catch (Exception ignored) {}
        }
        return false;
    }

    @Nullable
    private static File getPlayerJsCacheDir() {
        Context ctx = appContext;
        if (ctx == null) return null;
        try {
            File dir = new File(ctx.getCacheDir(), PLAYER_JS_CACHE_FOLDER);
            if (!dir.exists()) {
                dir.mkdirs();
            }
            return (dir.exists() && dir.isDirectory()) ? dir : null;
        } catch (Exception ignored) {
            return null;
        }
    }

    private static String buildPlayerJsFileName(String url) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            byte[] digest = md.digest(url.getBytes(StandardCharsets.UTF_8));
            StringBuilder sb = new StringBuilder(20);
            sb.append("js_");
            for (int i = 0; i < 8; i++) {
                sb.append(String.format(Locale.US, "%02x", digest[i] & 0xFF));
            }
            sb.append(".js");
            return sb.toString();
        } catch (Exception ignored) {
            return "js_" + Integer.toUnsignedString(url.hashCode()) + ".js";
        }
    }

    @Nullable
    private static String readCachedPlayerJs(@Nullable String url) {
        if (url == null || url.isEmpty()) return null;
        String memCached = JS_PLAYER_CACHE.get(url);
        if (memCached != null && !memCached.isEmpty()) {
            return memCached;
        }

        File dir = getPlayerJsCacheDir();
        if (dir == null) return null;

        File file = new File(dir, buildPlayerJsFileName(url));
        synchronized (JS_CACHE_LOCK) {
            try {
                if (!file.exists() || !file.isFile() || file.length() < 1024L) {
                    return null;
                }
                if ((System.currentTimeMillis() - file.lastModified()) > PLAYER_JS_DISK_TTL_MS) {
                    deleteQuietly(file);
                    return null;
                }
                String content = new String(Files.readAllBytes(file.toPath()), StandardCharsets.UTF_8);
                if (isValidPlayerJsContent(content)) {
                    cachePlayerJsInMemory(url, content);
                    return content;
                }
                deleteQuietly(file);
            } catch (Exception ignored) {}
        }
        return null;
    }

    private static void writeCachedPlayerJs(@Nullable String url, @Nullable String content) {
        if (url == null || url.isEmpty() || !isValidPlayerJsContent(content)) return;
        cachePlayerJsInMemory(url, content);

        File dir = getPlayerJsCacheDir();
        if (dir == null) return;

        synchronized (JS_CACHE_LOCK) {
            File[] existing = dir.listFiles();
            if (existing != null && existing.length >= MAX_PLAYER_JS_CACHE_ENTRIES) {
                for (File f : existing) deleteQuietly(f);
            }

            File target = new File(dir, buildPlayerJsFileName(url));
            File temp = new File(dir, target.getName() + "." + System.nanoTime() + ".tmp");
            try {
                Files.write(temp.toPath(), content.getBytes(StandardCharsets.UTF_8));
                moveFileAtomically(temp, target);
            } catch (Exception ignored) {
                deleteQuietly(temp);
            }
        }
    }

    private static boolean isValidPlayerJsContent(@Nullable String content) {
        if (content == null || content.length() < 1024) return false;
        String head = content.substring(0, Math.min(content.length(), 64)).trim().toLowerCase(Locale.US);
        return !head.startsWith("<!doctype") && !head.startsWith("<html") && !head.startsWith("<?xml");
    }

    private static void cachePlayerJsInMemory(String url, String content) {
        if (JS_PLAYER_CACHE.size() >= MAX_PLAYER_JS_CACHE_ENTRIES) {
            JS_PLAYER_CACHE.clear();
        }
        JS_PLAYER_CACHE.put(url, content);
    }

    private static void clearPlayerJsCaches() {
        JS_PLAYER_CACHE.clear();
        synchronized (JS_CACHE_LOCK) {
            File dir = getPlayerJsCacheDir();
            if (dir == null) return;
            File[] files = dir.listFiles();
            if (files != null) {
                for (File f : files) deleteQuietly(f);
            }
        }
    }

    private static final class OkHttpDownloader extends Downloader {
        @Override
        public Response execute(@NonNull Request request) throws IOException, ReCaptchaException {
            String httpMethod = optTrimmed(request.httpMethod());
            String url = optTrimmed(request.url());
            if (url.isEmpty()) {
                throw new IOException("Empty request URL");
            }
            if (httpMethod.isEmpty()) {
                httpMethod = "GET";
            }

            String lowerUrl = url.toLowerCase(Locale.US);
            boolean isPlayerJs = "GET".equalsIgnoreCase(httpMethod)
                    && lowerUrl.contains("/s/player/")
                    && lowerUrl.endsWith(".js");

            if (isPlayerJs) {
                String cachedJs = readCachedPlayerJs(url);
                if (cachedJs != null && !cachedJs.isEmpty()) {
                    Map<String, List<String>> fakeHeaders = Collections.singletonMap(
                            "Content-Type",
                            Collections.singletonList("text/javascript; charset=UTF-8")
                    );
                    return new Response(200, "OK", fakeHeaders, cachedJs, url);
                }
            }

            okhttp3.Request.Builder reqBuilder = new okhttp3.Request.Builder().url(url);

            boolean hasUserAgent = false;
            boolean hasOrigin = false;
            boolean hasReferer = false;

            Map<String, List<String>> headers = request.headers();
            if (headers != null) {
                for (Map.Entry<String, List<String>> entry : headers.entrySet()) {
                    String key = entry.getKey();
                    if (key == null || key.trim().isEmpty()) continue;
                    if ("User-Agent".equalsIgnoreCase(key)) hasUserAgent = true;
                    if ("Origin".equalsIgnoreCase(key)) hasOrigin = true;
                    if ("Referer".equalsIgnoreCase(key)) hasReferer = true;

                    List<String> values = entry.getValue();
                    if (values != null) {
                        for (String value : values) {
                            if (value == null) continue;
                            try {
                                reqBuilder.addHeader(key, value);
                            } catch (IllegalArgumentException ignored) {}
                        }
                    }
                }
            }

            if (!hasUserAgent) {
                reqBuilder.header("User-Agent", DEFAULT_USER_AGENT);
            }
            if (lowerUrl.contains("youtube.com") || lowerUrl.contains("googlevideo.com")) {
                if (!hasOrigin) reqBuilder.header("Origin", "https://www.youtube.com");
                if (!hasReferer) reqBuilder.header("Referer", "https://www.youtube.com/");
            }

            byte[] dataToSend = request.dataToSend();
            RequestBody body = null;
            if (dataToSend != null) {
                body = RequestBody.create(null, dataToSend);
            } else if ("POST".equalsIgnoreCase(httpMethod) || "PUT".equalsIgnoreCase(httpMethod) || "PATCH".equalsIgnoreCase(httpMethod)) {
                body = RequestBody.create(null, new byte[0]);
            }
            reqBuilder.method(httpMethod, body);

            try (okhttp3.Response okResponse = SHARED_HTTP_CLIENT.newCall(reqBuilder.build()).execute()) {
                int responseCode = okResponse.code();
                if (responseCode == 429) {
                    throw new ReCaptchaException("reCaptcha Challenge requested", url);
                }

                ResponseBody resBody = okResponse.body();
                String responseBody = resBody != null ? resBody.string() : "";

                if (isPlayerJs && responseCode == 200 && isValidPlayerJsContent(responseBody)) {
                    writeCachedPlayerJs(url, responseBody);
                }

                Map<String, List<String>> cleanHeaders = okResponse.headers().toMultimap();
                String latestUrl = okResponse.request().url().toString();
                String responseMessage = okResponse.message() != null ? okResponse.message() : "";

                return new Response(responseCode, responseMessage, cleanHeaders, responseBody, latestUrl);
            }
        }
    }

    public List<HashMap<String, Object>> getRecentSongsList(int limit) {
        return sliceList(cachedSongList, limit);
    }

    public List<HashMap<String, Object>> getNewThisWeekSongs(int limit) {
        return getRecentSongsList(limit);
    }

    public static String generateSongKey(@Nullable String title, @Nullable String artist) {
        return (optTrimmed(title) + "_" + optTrimmed(artist)).trim().toLowerCase(Locale.US);
    }

    // ==================== أدوات مساعدة داخلية ====================

    @Nullable
    private static Context resolveAppContext(@Nullable Context context) {
        if (context != null) {
            try {
                Context resolved = context.getApplicationContext();
                if (resolved != null) {
                    appContext = resolved;
                }
            } catch (Exception ignored) {}
        }
        return appContext;
    }

    @Nullable
    private static MMKV safeGetCacheMmkv(@Nullable Context context) {
        if (context == null) return null;
        try {
            return NoxVault.cache(context);
        } catch (Exception ignored) {
            return null;
        }
    }

    private static void removeCacheMmkvKey(String key) {
        MMKV cache = safeGetCacheMmkv(appContext);
        if (cache == null) return;
        try {
            cache.removeValueForKey(key);
        } catch (Exception ignored) {}
    }

    private static String canonicalYoutubeUrl(String videoId) {
        return "https://www.youtube.com/watch?v=" + videoId;
    }

    private static boolean isPlayableHttpUrl(@Nullable String url) {
        if (url == null) return false;
        String lower = url.toLowerCase(Locale.US);
        return (lower.startsWith("http://") || lower.startsWith("https://")) && !isDummyYoutubeUrl(url);
    }

    private static boolean isSafeIdToken(@Nullable String id) {
        if (id == null || id.isEmpty()) return false;
        return !id.contains("/") && !id.contains("\\") && !id.contains("..") && !id.contains("=");
    }

    private static String sanitizeExtension(@Nullable String extension) {
        String clean = optTrimmed(extension).toLowerCase(Locale.US).replaceAll("[^a-z0-9]", "");
        return clean.isEmpty() ? "webm" : clean;
    }

    private static void moveFileAtomically(File source, File target) throws IOException {
        try {
            Files.move(source.toPath(), target.toPath(), StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
        } catch (AtomicMoveNotSupportedException ignored) {
            Files.move(source.toPath(), target.toPath(), StandardCopyOption.REPLACE_EXISTING);
        }
    }

    private static long parseLongSafe(@Nullable Object value) {
        if (value == null) return 0L;
        if (value instanceof Number) {
            return Math.max(0L, ((Number) value).longValue());
        }
        String str = value.toString().trim();
        if (str.isEmpty()) return 0L;
        try {
            return Math.max(0L, Long.parseLong(str));
        } catch (NumberFormatException ignored) {
            try {
                return Math.max(0L, (long) Double.parseDouble(str));
            } catch (Exception ignoredAgain) {
                return 0L;
            }
        }
    }

    private static void deleteQuietly(@Nullable File file) {
        if (file == null) return;
        try {
            Files.deleteIfExists(file.toPath());
        } catch (Exception ignored) {}
    }

    private static String optTrimmed(@Nullable Object value) {
        return value != null ? value.toString().trim() : "";
    }
}
