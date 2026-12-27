package nox.sound.pdv;

import android.content.Context;
import android.content.SharedPreferences;
import android.os.Handler;
import android.os.Looper;
import android.os.LocaleList;
import android.util.Base64;
import android.webkit.CookieManager;

import com.tencent.mmkv.MMKV;

import org.json.JSONArray;
import org.json.JSONObject;

import java.nio.charset.StandardCharsets;
import java.security.KeyStore;
import java.security.MessageDigest;
import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.Locale;
import java.util.Set;
import java.util.TimeZone;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.ThreadLocalRandom;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;

import javax.crypto.Cipher;
import javax.crypto.SecretKey;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;

import okhttp3.MediaType;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.RequestBody;
import okhttp3.Response;
import okhttp3.ResponseBody;

public class YouTubeAccountManager {

    private static final String LEGACY_PREF_YT_ACCOUNT = "mflow_secure_account_prefs";
    private static final String LEGACY_KEY_ENC_RAW_COOKIE = "enc_yt_raw_cookie";
    private static final String LEGACY_KEY_ENC_SAPISID = "enc_yt_sapisid";
    private static final String LEGACY_KEY_FALLBACK_AES_SEED = "enc_yt_fallback_seed";
    private static final String LEGACY_KEYSTORE_ALIAS = "lumina_yt_account_aes_gcm_v1";

    private static final String KEY_RAW_COOKIE = "yt_raw_cookie";
    private static final String KEY_SAPISID = "yt_sapisid";
    private static final String KEY_ACCOUNT_NAME = "yt_account_name";
    private static final String KEY_ACCOUNT_HANDLE = "yt_account_handle";
    private static final String KEY_ACCOUNT_AVATAR = "yt_account_avatar";
    private static final String KEY_LIKED_VIDEO_IDS = "yt_liked_video_ids_set";
    private static final String KEY_LEGACY_MIGRATED = "yt_legacy_prefs_migrated_v1";

    public static final String YT_MUSIC_ORIGIN = "https://music.youtube.com";
    public static final String YT_MUSIC_LOGIN_URL = "https://accounts.google.com/ServiceLogin?service=youtube&uilel=3&passive=true&continue=https%3A%2F%2Fwww.youtube.com%2Fsignin%3Faction_handle_signin%3Dtrue%26app%3Ddesktop%26hl%3Den%26next%3Dhttps%253A%252F%252Fmusic.youtube.com%252F&hl=en&ltmpl=music";
    public static final String WEB_USER_AGENT = "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/128.0.0.0 Safari/537.36";

    private static final String INNERTUBE_CLIENT_NAME = "WEB_REMIX";
    private static final String INNERTUBE_CLIENT_NAME_ID = "67";
    public static String INNERTUBE_CLIENT_VERSION = "1.20260101.01.00";
    private static final MediaType JSON_MEDIA_TYPE = MediaType.parse("application/json; charset=utf-8");
    private static final long RATE_DEBOUNCE_MS = 1500L;

    private static final Set<String> ARABIC_REGION_CODES = Collections.unmodifiableSet(new HashSet<>(Arrays.asList(
            "DZ", "EG", "MA", "TN", "LY", "MR", "SD", "SA", "AE", "KW", "QA", "BH", "OM", "JO", "LB", "SY", "IQ", "PS", "YE"
    )));
    private static final String[] SAPISID_COOKIE_KEYS = {"SAPISID", "__Secure-3PAPISID", "__Secure-1PAPISID"};
    private static final String CPN_ALPHABET = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789-_";
    private static final char[] HEX_CHARS = "0123456789abcdef".toCharArray();

    private static final ExecutorService NETWORK_EXECUTOR = createNetworkExecutor();
    private static final Handler MAIN_HANDLER = new Handler(Looper.getMainLooper());

    private static final ConcurrentHashMap<String, Long> activeRateRequests = new ConcurrentHashMap<>();
    private static final Object LIKED_LOCK = new Object();
    private static final Set<String> LIKED_VIDEO_IDS = ConcurrentHashMap.newKeySet();
    private static volatile boolean isLikedRegistryLoaded = false;
    private static volatile boolean isLegacyChecked = false;
    private static volatile SessionCredentials cachedCredentials = null;
    private static volatile Context cachedAppContext = null;
    private static volatile OkHttpClient innerTubeClient = null;

    private static final class SessionCredentials {
        final String cookie;
        final String sapisid;

        SessionCredentials(String cookie, String sapisid) {
            this.cookie = cookie != null ? cookie : "";
            this.sapisid = sapisid != null ? sapisid : "";
        }

        boolean isValid() {
            return !cookie.isEmpty() && !sapisid.isEmpty();
        }
    }

    public interface OnAccountProfileListener {
        void onProfileLoaded(String name, String handle, String avatarUrl);
        void onError(String error);
    }

    public interface OnInnerTubeResponseListener {
        void onSuccess(JSONObject response);
        void onError(int statusCode, String error);
    }

    private static ExecutorService createNetworkExecutor() {
        ThreadPoolExecutor executor = new ThreadPoolExecutor(
                4, 6, 30L, TimeUnit.SECONDS, new LinkedBlockingQueue<>());
        executor.allowCoreThreadTimeOut(true);
        return executor;
    }

    private static Context resolveContext(Context context) {
        if (context != null) cachedAppContext = context.getApplicationContext();
        return cachedAppContext;
    }

    private static MMKV getSessionVault(Context context) {
        Context appCtx = resolveContext(context);
        if (appCtx == null) return null;
        MMKV session = NoxVault.session(appCtx);
        ensureLegacyAccountMigrated(appCtx, session);
        return session;
    }

    private static MMKV getCacheVault(Context context) {
        Context appCtx = resolveContext(context);
        return appCtx != null ? NoxVault.cache(appCtx) : null;
    }

    private static void postToMain(Runnable action) {
        if (action != null) MAIN_HANDLER.post(action);
    }

    private static void notifySuccess(OnInnerTubeResponseListener listener, JSONObject response) {
        if (listener != null) postToMain(() -> listener.onSuccess(response));
    }

    private static void notifyError(OnInnerTubeResponseListener listener, int code, String error) {
        if (listener != null) postToMain(() -> listener.onError(code, error));
    }

    private static JSONObject optObj(JSONObject root, String... keys) {
        JSONObject cur = root;
        for (String k : keys) {
            if (cur == null) return null;
            cur = cur.optJSONObject(k);
        }
        return cur;
    }

    private static JSONObject jsonOf(Object... keyValues) {
        JSONObject obj = new JSONObject();
        for (int i = 0; i + 1 < keyValues.length; i += 2) {
            try {
                if (keyValues[i] != null && keyValues[i + 1] != null) {
                    obj.put(String.valueOf(keyValues[i]), keyValues[i + 1]);
                }
            } catch (Exception ignored) {}
        }
        return obj;
    }

    private static OkHttpClient getInnerTubeHttpClient() {
        OkHttpClient client = innerTubeClient;
        if (client != null) return client;
        synchronized (YouTubeAccountManager.class) {
            if (innerTubeClient == null) {
                innerTubeClient = OnlineMusicManager.getSharedHttpClient().newBuilder()
                        .connectTimeout(15, TimeUnit.SECONDS)
                        .readTimeout(15, TimeUnit.SECONDS)
                        .callTimeout(20, TimeUnit.SECONDS)
                        .build();
            }
            return innerTubeClient;
        }
    }

    private static void ensureLegacyAccountMigrated(Context appCtx, MMKV session) {
        if (isLegacyChecked || appCtx == null || session == null) return;
        synchronized (YouTubeAccountManager.class) {
            if (isLegacyChecked) return;
            if (session.decodeBool(KEY_LEGACY_MIGRATED, false)) {
                isLegacyChecked = true;
                return;
            }

            try {
                SharedPreferences legacyPrefs = appCtx.getSharedPreferences(LEGACY_PREF_YT_ACCOUNT, Context.MODE_PRIVATE);
                if (legacyPrefs != null && !legacyPrefs.getAll().isEmpty()) {
                    String encCookie = legacyPrefs.getString(LEGACY_KEY_ENC_RAW_COOKIE, "");
                    String encSapisid = legacyPrefs.getString(LEGACY_KEY_ENC_SAPISID, "");

                    if (!encCookie.isEmpty() && !encSapisid.isEmpty()) {
                        String cookie = decryptLegacySecret(legacyPrefs, encCookie);
                        String sapisid = decryptLegacySecret(legacyPrefs, encSapisid);
                        if (!cookie.isEmpty() && !sapisid.isEmpty()) {
                            session.encode(KEY_RAW_COOKIE, cookie);
                            session.encode(KEY_SAPISID, sapisid);
                            cachedCredentials = new SessionCredentials(cookie, sapisid);
                        }
                    }

                    String name = legacyPrefs.getString(KEY_ACCOUNT_NAME, "");
                    String handle = legacyPrefs.getString(KEY_ACCOUNT_HANDLE, "");
                    String avatar = legacyPrefs.getString(KEY_ACCOUNT_AVATAR, "");
                    if (!name.isEmpty()) session.encode(KEY_ACCOUNT_NAME, name);
                    if (!handle.isEmpty()) session.encode(KEY_ACCOUNT_HANDLE, handle);
                    if (!avatar.isEmpty()) session.encode(KEY_ACCOUNT_AVATAR, avatar);

                    Set<String> legacyLikes = legacyPrefs.getStringSet(KEY_LIKED_VIDEO_IDS, null);
                    if (legacyLikes != null && !legacyLikes.isEmpty()) {
                        NoxVault.cache(appCtx).encode(KEY_LIKED_VIDEO_IDS, new HashSet<>(legacyLikes));
                    }

                    legacyPrefs.edit().clear().apply();
                }
            } catch (Throwable ignored) {}

            session.encode(KEY_LEGACY_MIGRATED, true);
            isLegacyChecked = true;
        }
    }

    private static String decryptLegacySecret(SharedPreferences legacyPrefs, String encoded) {
        try {
            byte[] packed = Base64.decode(encoded, Base64.NO_WRAP);
            if (packed.length > 13 && packed[0] == 0x02) {
                SecretKey key = loadLegacyAesKey(legacyPrefs);
                if (key == null) return "";
                byte[] iv = Arrays.copyOfRange(packed, 1, 13);
                byte[] cipherBytes = Arrays.copyOfRange(packed, 13, packed.length);

                Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
                cipher.init(Cipher.DECRYPT_MODE, key, new GCMParameterSpec(128, iv));
                return new String(cipher.doFinal(cipherBytes), StandardCharsets.UTF_8);
            }
            for (int i = 0; i < packed.length; i++) {
                packed[i] = (byte) (packed[i] ^ 0x5A);
            }
            return new String(packed, StandardCharsets.UTF_8);
        } catch (Throwable e) {
            return "";
        }
    }

    private static SecretKey loadLegacyAesKey(SharedPreferences legacyPrefs) {
        try {
            KeyStore keyStore = KeyStore.getInstance("AndroidKeyStore");
            keyStore.load(null);
            if (keyStore.containsAlias(LEGACY_KEYSTORE_ALIAS)) {
                KeyStore.Entry entry = keyStore.getEntry(LEGACY_KEYSTORE_ALIAS, null);
                if (entry instanceof KeyStore.SecretKeyEntry) {
                    return ((KeyStore.SecretKeyEntry) entry).getSecretKey();
                }
            }
        } catch (Throwable ignored) {}

        try {
            String seedB64 = legacyPrefs.getString(LEGACY_KEY_FALLBACK_AES_SEED, "");
            if (!seedB64.isEmpty()) {
                return new SecretKeySpec(Base64.decode(seedB64, Base64.NO_WRAP), "AES");
            }
        } catch (Throwable ignored) {}
        return null;
    }

    private static boolean isValidIsoCountry(String code) {
        if (code == null) return false;
        String c = code.trim().toUpperCase(Locale.ROOT);
        return c.length() == 2
                && c.charAt(0) >= 'A' && c.charAt(0) <= 'Z'
                && c.charAt(1) >= 'A' && c.charAt(1) <= 'Z'
                && !"ZZ".equals(c) && !"XA".equals(c) && !"XB".equals(c);
    }

    public static String resolveRegionCode(Context context) {
        Context appCtx = resolveContext(context);
        try {
            String liveRegion = YouTubeLibraryManager.getCurrentRegionCode(appCtx);
            if (isValidIsoCountry(liveRegion)) {
                return liveRegion.trim().toUpperCase(Locale.ROOT);
            }
        } catch (Throwable ignored) {}

        if (appCtx != null) {
            try {
                LocaleList locales = appCtx.getResources().getConfiguration().getLocales();
                if (!locales.isEmpty()) {
                    Locale primary = locales.get(0);
                    if (primary != null && isValidIsoCountry(primary.getCountry())) {
                        return primary.getCountry().trim().toUpperCase(Locale.ROOT);
                    }
                }
            } catch (Exception ignored) {}
        }

        String defaultCountry = Locale.getDefault().getCountry();
        return isValidIsoCountry(defaultCountry) ? defaultCountry.trim().toUpperCase(Locale.ROOT) : "";
    }

    public static String getRegionDisplayName(Context context) {
        String code = resolveRegionCode(context);
        if (!isValidIsoCountry(code)) return "";
        try {
            String name = new Locale("", code).getDisplayCountry(Locale.ENGLISH);
            if (name != null && !name.trim().isEmpty() && !name.equalsIgnoreCase(code)) {
                return name.trim();
            }
        } catch (Exception ignored) {}
        return code;
    }

    public static String resolveLanguageCode() {
        return resolveLanguageCode(cachedAppContext);
    }

    public static String resolveLanguageCode(Context context) {
        String deviceLang = Locale.getDefault().getLanguage();
        String cleanLang = (deviceLang == null || deviceLang.trim().isEmpty())
                ? "en"
                : deviceLang.trim().toLowerCase(Locale.ROOT);

        Context appCtx = resolveContext(context);
        if (appCtx != null && isLoggedIn(appCtx)) {
            return cleanLang;
        }

        String region = resolveRegionCode(appCtx);
        if ("ar".equals(cleanLang) && !region.isEmpty() && !ARABIC_REGION_CODES.contains(region)) {
            return "en";
        }
        return cleanLang;
    }

    private static void ensureLikedRegistryLoaded(Context context) {
        if (isLikedRegistryLoaded) return;
        synchronized (LIKED_LOCK) {
            if (isLikedRegistryLoaded) return;
            Context appCtx = resolveContext(context);
            if (appCtx == null) return;
            getSessionVault(appCtx);
            MMKV cache = getCacheVault(appCtx);
            if (cache == null) return;
            try {
                Set<String> saved = cache.decodeStringSet(KEY_LIKED_VIDEO_IDS, null);
                if (saved != null) LIKED_VIDEO_IDS.addAll(saved);
                isLikedRegistryLoaded = true;
            } catch (Exception ignored) {}
        }
    }

    private static void persistLikedRegistry(Context context) {
        MMKV cache = getCacheVault(context);
        if (cache == null) return;
        try {
            cache.encode(KEY_LIKED_VIDEO_IDS, new HashSet<>(LIKED_VIDEO_IDS));
        } catch (Exception ignored) {}
    }

    public static boolean isSongLiked(Context context, String videoId) {
        if (videoId == null || videoId.trim().isEmpty()) return false;
        ensureLikedRegistryLoaded(context);
        return LIKED_VIDEO_IDS.contains(videoId.trim());
    }

    public static void markSongLiked(Context context, String videoId, boolean liked) {
        if (videoId == null || videoId.trim().isEmpty()) return;
        String cleanId = videoId.trim();
        synchronized (LIKED_LOCK) {
            ensureLikedRegistryLoaded(context);
            boolean changed = liked ? LIKED_VIDEO_IDS.add(cleanId) : LIKED_VIDEO_IDS.remove(cleanId);
            if (changed) persistLikedRegistry(context);
        }
    }

    public static void markSongsLikedBulk(Context context, Collection<String> videoIds) {
        if (videoIds == null || videoIds.isEmpty()) return;
        synchronized (LIKED_LOCK) {
            ensureLikedRegistryLoaded(context);
            boolean changed = false;
            for (String id : videoIds) {
                if (id != null && !id.trim().isEmpty() && LIKED_VIDEO_IDS.add(id.trim())) {
                    changed = true;
                }
            }
            if (changed) persistLikedRegistry(context);
        }
    }

    public static void clearLikedRegistry(Context context) {
        synchronized (LIKED_LOCK) {
            LIKED_VIDEO_IDS.clear();
            isLikedRegistryLoaded = false;
            MMKV cache = getCacheVault(context);
            if (cache != null) {
                try {
                    cache.removeValueForKey(KEY_LIKED_VIDEO_IDS);
                } catch (Exception ignored) {}
            }
        }
    }

    private static SessionCredentials loadSessionCredentials(Context context) {
        SessionCredentials memCreds = cachedCredentials;
        if (memCreds != null && memCreds.isValid()) {
            return memCreds;
        }
        MMKV session = getSessionVault(context);
        if (session == null) return new SessionCredentials("", "");

        String cookie = session.decodeString(KEY_RAW_COOKIE, "");
        String sapisid = session.decodeString(KEY_SAPISID, "");
        SessionCredentials loaded = new SessionCredentials(cookie, sapisid);
        if (loaded.isValid()) {
            cachedCredentials = loaded;
        }
        return loaded;
    }

    public static boolean saveSessionFromCookie(Context context, String rawCookie) {
        Context appCtx = resolveContext(context);
        MMKV session = getSessionVault(appCtx);
        if (session == null || rawCookie == null || rawCookie.trim().isEmpty()) return false;

        String cleanCookie = rawCookie.trim();
        String sapisid = extractFirstAvailableCookie(cleanCookie, SAPISID_COOKIE_KEYS);
        if (sapisid.isEmpty()) return false;

        boolean savedCookie = session.encode(KEY_RAW_COOKIE, cleanCookie);
        boolean savedSapisid = session.encode(KEY_SAPISID, sapisid);
        if (!savedCookie || !savedSapisid) return false;

        cachedCredentials = new SessionCredentials(cleanCookie, sapisid);
        YouTubeLibraryManager.clearMemoryCache();
        ensureLikedRegistryLoaded(appCtx);
        return true;
    }

    public static boolean isLoggedIn(Context context) {
        Context appCtx = resolveContext(context);
        if (appCtx == null) return false;
        if (loadSessionCredentials(appCtx).isValid()) {
            ensureLikedRegistryLoaded(appCtx);
            return true;
        }
        return false;
    }

    public static String getCookie(Context context) {
        return loadSessionCredentials(context).cookie;
    }

    public static String getSapisid(Context context) {
        return loadSessionCredentials(context).sapisid;
    }

    public static String getAccountName(Context context) {
        MMKV session = getSessionVault(context);
        return session != null ? session.decodeString(KEY_ACCOUNT_NAME, "") : "";
    }

    public static String getAccountHandle(Context context) {
        MMKV session = getSessionVault(context);
        return session != null ? session.decodeString(KEY_ACCOUNT_HANDLE, "") : "";
    }

    public static String getAccountAvatar(Context context) {
        MMKV session = getSessionVault(context);
        return session != null ? session.decodeString(KEY_ACCOUNT_AVATAR, "") : "";
    }

    public static void logout(Context context) {
        Context appCtx = resolveContext(context);
        cachedCredentials = null;
        activeRateRequests.clear();

        if (appCtx != null) {
            MMKV session = getSessionVault(appCtx);
            if (session != null) {
                session.clearAll();
                session.encode(KEY_LEGACY_MIGRATED, true);
            }
            clearLikedRegistry(appCtx);
            YouTubeLibraryManager.clearMemoryCache();
            YouTubeLibraryManager.clearPersistentHistory(appCtx);
        }

        try {
            CookieManager cookieManager = CookieManager.getInstance();
            cookieManager.removeAllCookies(null);
            cookieManager.flush();
        } catch (Exception ignored) {}
    }

    private static String extractFirstAvailableCookie(String rawCookie, String[] keys) {
        for (String key : keys) {
            String val = extractCookieValue(rawCookie, key);
            if (!val.isEmpty()) return val;
        }
        return "";
    }

    public static String extractCookieValue(String rawCookie, String key) {
        if (rawCookie == null || key == null || key.isEmpty()) return "";
        String prefix = key + "=";
        for (String part : rawCookie.split(";")) {
            String trimmed = part.trim();
            if (trimmed.startsWith(prefix)) {
                return trimmed.substring(prefix.length()).trim();
            }
        }
        return "";
    }

    public static String generateSapisidHash(String sapisid, String origin) {
        if (sapisid == null || sapisid.isEmpty()) return "";
        String targetOrigin = (origin != null && !origin.isEmpty()) ? origin : YT_MUSIC_ORIGIN;
        long timestamp = System.currentTimeMillis() / 1000L;
        String sha1 = sha1Hex(timestamp + " " + sapisid + " " + targetOrigin);
        return sha1.isEmpty() ? "" : (timestamp + "_" + sha1);
    }

    private static String buildAuthorizationHeaderFromCredentials(SessionCredentials creds) {
        if (creds == null || creds.cookie.isEmpty()) return "";
        StringBuilder authBuilder = new StringBuilder();
        String sapisid = extractCookieValue(creds.cookie, "SAPISID");
        if (sapisid.isEmpty()) sapisid = creds.sapisid;

        appendSapisidAuthPart(authBuilder, "SAPISIDHASH", sapisid);
        appendSapisidAuthPart(authBuilder, "SAPISID1PHASH", extractCookieValue(creds.cookie, "__Secure-1PAPISID"));
        appendSapisidAuthPart(authBuilder, "SAPISID3PHASH", extractCookieValue(creds.cookie, "__Secure-3PAPISID"));
        return authBuilder.toString();
    }

    private static void appendSapisidAuthPart(StringBuilder sb, String scheme, String token) {
        if (token == null || token.isEmpty()) return;
        String hash = generateSapisidHash(token, YT_MUSIC_ORIGIN);
        if (!hash.isEmpty()) {
            if (sb.length() > 0) sb.append(" ");
            sb.append(scheme).append(" ").append(hash);
        }
    }

    public static String buildAuthorizationHeader(Context context) {
        return buildAuthorizationHeaderFromCredentials(loadSessionCredentials(context));
    }

    private static Request.Builder applyBaseHeaders(Context context, Request.Builder builder) {
        String lang = resolveLanguageCode(context);
        String country = resolveRegionCode(context);
        String acceptLang = country.isEmpty()
                ? (lang + ",en;q=0.8")
                : (lang + "-" + country + "," + lang + ";q=0.9,en;q=0.8");

        return builder.header("User-Agent", WEB_USER_AGENT)
                .header("Origin", YT_MUSIC_ORIGIN)
                .header("Referer", YT_MUSIC_ORIGIN + "/")
                .header("X-Origin", YT_MUSIC_ORIGIN)
                .header("X-YouTube-Client-Name", INNERTUBE_CLIENT_NAME_ID)
                .header("X-YouTube-Client-Version", INNERTUBE_CLIENT_VERSION)
                .header("Accept-Language", acceptLang)
                .header("X-Goog-AuthUser", "0");
    }

    public static Request.Builder applyAuthHeaders(Context context, Request.Builder builder) {
        SessionCredentials creds = loadSessionCredentials(context);
        String authHeader = buildAuthorizationHeaderFromCredentials(creds);
        applyBaseHeaders(context, builder);
        if (!creds.cookie.isEmpty()) builder.header("Cookie", creds.cookie);
        if (!authHeader.isEmpty()) builder.header("Authorization", authHeader);
        return builder;
    }

    public static JSONObject buildInnerTubeContext() {
        return buildInnerTubeContext(cachedAppContext);
    }

    public static JSONObject buildInnerTubeContext(Context context) {
        try {
            String lang = resolveLanguageCode(context);
            String country = resolveRegionCode(context);
            TimeZone tz = TimeZone.getDefault();
            int utcOffsetMinutes = tz.getOffset(System.currentTimeMillis()) / 60000;

            JSONObject client = jsonOf(
                    "clientName", INNERTUBE_CLIENT_NAME,
                    "clientVersion", INNERTUBE_CLIENT_VERSION,
                    "hl", lang,
                    "timeZone", tz.getID(),
                    "utcOffsetMinutes", utcOffsetMinutes
            );
            if (!country.isEmpty()) client.put("gl", country);
            return jsonOf("client", client);
        } catch (Exception ignored) {
            return new JSONObject();
        }
    }

    private static JSONObject copyJsonObject(JSONObject source) {
        JSONObject copy = new JSONObject();
        if (source == null) return copy;
        Iterator<String> keys = source.keys();
        while (keys.hasNext()) {
            String key = keys.next();
            try {
                copy.put(key, source.opt(key));
            } catch (Exception ignored) {}
        }
        return copy;
    }

    public static void postInnerTubeEndpoint(Context context, String endpointPath, JSONObject extraBody, OnInnerTubeResponseListener listener) {
        final Context appCtx = resolveContext(context);
        if (!isLoggedIn(appCtx)) {
            notifyError(listener, 401, "Not logged in");
            return;
        }
        executeInnerTubeRequest(appCtx, endpointPath, extraBody, true, false, listener);
    }

    public static void postPublicInnerTubeEndpoint(Context context, String endpointPath, JSONObject extraBody, OnInnerTubeResponseListener listener) {
        final Context appCtx = resolveContext(context);
        boolean hasSession = appCtx != null && isLoggedIn(appCtx);
        executeInnerTubeRequest(appCtx, endpointPath, extraBody, hasSession, true, listener);
    }

    public static void postInnerTubeBrowse(Context context, String browseId, OnInnerTubeResponseListener listener) {
        postInnerTubeEndpoint(context, "browse", jsonOf("browseId", browseId), listener);
    }

    public static void postPublicInnerTubeBrowse(Context context, String browseId, OnInnerTubeResponseListener listener) {
        postPublicInnerTubeBrowse(context, browseId, null, listener);
    }

    public static void postPublicInnerTubeBrowse(Context context, String browseId, String params, OnInnerTubeResponseListener listener) {
        String cleanParams = (params != null && !params.trim().isEmpty()) ? params.trim() : null;
        postPublicInnerTubeEndpoint(context, "browse", jsonOf("browseId", browseId, "params", cleanParams), listener);
    }

    private static void executeInnerTubeRequest(Context appCtx, String endpointPath, JSONObject extraBody,
                                                boolean useAuth, boolean allowGuestFallbackOnAuthError,
                                                OnInnerTubeResponseListener listener) {
        final JSONObject payloadCopy = copyJsonObject(extraBody);
        final boolean[] authModes = (useAuth && allowGuestFallbackOnAuthError)
                ? new boolean[]{true, false}
                : new boolean[]{useAuth};

        NETWORK_EXECUTOR.execute(() -> {
            try {
                payloadCopy.put("context", buildInnerTubeContext(appCtx));
                String url = YT_MUSIC_ORIGIN + "/youtubei/v1/" + endpointPath + "?prettyPrint=false";
                String jsonBody = payloadCopy.toString();

                for (int i = 0; i < authModes.length; i++) {
                    boolean currentAuth = authModes[i];
                    Request.Builder reqBuilder = new Request.Builder()
                            .url(url)
                            .post(RequestBody.create(JSON_MEDIA_TYPE, jsonBody));

                    if (currentAuth && appCtx != null) applyAuthHeaders(appCtx, reqBuilder);
                    else applyBaseHeaders(appCtx, reqBuilder);

                    try (Response response = getInnerTubeHttpClient().newCall(reqBuilder.build()).execute()) {
                        int code = response.code();
                        if (code == 401 || code == 403) {
                            if (i + 1 < authModes.length) continue;
                            notifyError(listener, code, "Session expired (HTTP " + code + ")");
                            return;
                        }

                        ResponseBody resBody = response.body();
                        String rawText = resBody != null ? resBody.string() : "";
                        if (!response.isSuccessful() || rawText.isEmpty()) {
                            notifyError(listener, code, "HTTP Error " + code);
                            return;
                        }

                        try {
                            notifySuccess(listener, new JSONObject(rawText));
                        } catch (Exception jsonEx) {
                            notifyError(listener, -99, "Invalid JSON response");
                        }
                        return;
                    }
                }
            } catch (Exception e) {
                notifyError(listener, -1, e.getMessage() != null ? e.getMessage() : "Network request failed");
            }
        });
    }

    public static void rateSong(Context context, HashMap<String, Object> songMap, boolean like, OnInnerTubeResponseListener listener) {
        final Context appCtx = resolveContext(context);
        if (appCtx == null || songMap == null) return;

        String videoId = extractCleanVideoId(songMap);
        if (videoId.isEmpty()) {
            notifyError(listener, -2, "Invalid or local video ID");
            return;
        }

        final long now = System.currentTimeMillis();
        if (activeRateRequests.size() >= 20) {
            activeRateRequests.entrySet().removeIf(e -> e.getValue() == null || (now - e.getValue()) > (RATE_DEBOUNCE_MS * 4L));
        }

        final String requestKey = videoId + "_" + like;
        final boolean[] debounced = {false};
        activeRateRequests.compute(requestKey, (k, lastTime) -> {
            if (lastTime != null && (now - lastTime) < RATE_DEBOUNCE_MS) {
                debounced[0] = true;
                return lastTime;
            }
            return now;
        });
        if (debounced[0]) return;

        final boolean previousLikedState = isSongLiked(appCtx, videoId);
        songMap.put("is_liked", like);
        markSongLiked(appCtx, videoId, like);
        YouTubeLibraryManager.onSongLikeChanged(videoId, like);

        JSONObject payload = jsonOf("target", jsonOf("videoId", videoId));
        postInnerTubeEndpoint(appCtx, like ? "like/like" : "like/removelike", payload, new OnInnerTubeResponseListener() {
            @Override
            public void onSuccess(JSONObject response) {
                activeRateRequests.remove(requestKey);
                notifySuccess(listener, response);
            }

            @Override
            public void onError(int statusCode, String error) {
                activeRateRequests.remove(requestKey);
                songMap.put("is_liked", previousLikedState);
                markSongLiked(appCtx, videoId, previousLikedState);
                YouTubeLibraryManager.onSongLikeChanged(videoId, previousLikedState);
                notifyError(listener, statusCode, error);
            }
        });
    }

    public static void reportPlaybackHistory(Context context, HashMap<String, Object> songMap) {
        final Context appCtx = resolveContext(context);
        if (appCtx == null || !isLoggedIn(appCtx) || songMap == null) return;

        final String videoId = extractCleanVideoId(songMap);
        if (videoId.isEmpty()) return;

        YouTubeLibraryManager.recordPlayedSongInHistoryCache(appCtx, songMap);

        JSONObject payload = jsonOf(
                "videoId", videoId,
                "cpn", generateCpn(),
                "playbackContext", jsonOf("contentPlaybackContext", jsonOf("html5Preference", "HTML5_PREF_WANTS"))
        );
        postInnerTubeEndpoint(appCtx, "player", payload, null);
    }

    private static String extractCleanVideoId(HashMap<String, Object> songMap) {
        if (songMap == null) return "";
        String videoId = songMap.get("videoId") != null ? String.valueOf(songMap.get("videoId")).trim() : "";
        if (videoId.isEmpty() && songMap.get("stream_url") != null) {
            videoId = OnlineMusicManager.extractVideoIdFromUrl(String.valueOf(songMap.get("stream_url")));
        }
        if (videoId.isEmpty() && songMap.get("path") != null) {
            videoId = OnlineMusicManager.extractVideoIdFromUrl(String.valueOf(songMap.get("path")));
        }
        if (videoId.isEmpty()
                || OnlineMusicManager.isDummyYoutubeUrl(videoId)
                || videoId.startsWith("content://")
                || videoId.startsWith("file://")
                || videoId.startsWith("/")) {
            return "";
        }
        return videoId;
    }

    private static String generateCpn() {
        ThreadLocalRandom random = ThreadLocalRandom.current();
        int len = CPN_ALPHABET.length();
        char[] buf = new char[16];
        for (int i = 0; i < 16; i++) {
            buf[i] = CPN_ALPHABET.charAt(random.nextInt(len));
        }
        return new String(buf);
    }

    public static void fetchAccountProfile(Context context, OnAccountProfileListener listener) {
        final Context appCtx = resolveContext(context);
        if (appCtx == null) return;

        postInnerTubeEndpoint(appCtx, "account/account_menu", new JSONObject(), new OnInnerTubeResponseListener() {
            @Override
            public void onSuccess(JSONObject response) {
                NETWORK_EXECUTOR.execute(() -> {
                    try {
                        String name = "";
                        String handle = "";
                        String avatarUrl = "";

                        JSONArray actions = response.optJSONArray("actions");
                        JSONObject firstAction = (actions != null && actions.length() > 0) ? actions.optJSONObject(0) : null;
                        JSONObject accountHeader = optObj(firstAction,
                                "openPopupAction", "popup", "multiPageMenuRenderer", "header", "activeAccountHeaderRenderer");

                        if (accountHeader != null) {
                            name = extractRunsText(accountHeader.optJSONObject("accountName"));
                            handle = extractRunsText(accountHeader.optJSONObject("channelHandle"));
                            if (handle.isEmpty()) handle = extractRunsText(accountHeader.optJSONObject("email"));

                            JSONObject accountPhoto = accountHeader.optJSONObject("accountPhoto");
                            JSONArray thumbnails = accountPhoto != null ? accountPhoto.optJSONArray("thumbnails") : null;
                            if (thumbnails != null && thumbnails.length() > 0) {
                                JSONObject lastThumb = thumbnails.optJSONObject(thumbnails.length() - 1);
                                if (lastThumb != null) {
                                    avatarUrl = lastThumb.optString("url", "");
                                    if (avatarUrl.startsWith("//")) avatarUrl = "https:" + avatarUrl;
                                }
                            }
                        }

                        MMKV session = getSessionVault(appCtx);
                        if (session != null) {
                            if (!name.isEmpty()) {
                                session.encode(KEY_ACCOUNT_NAME, name);
                                session.encode(KEY_ACCOUNT_HANDLE, handle);
                                session.encode(KEY_ACCOUNT_AVATAR, avatarUrl);
                            } else {
                                name = session.decodeString(KEY_ACCOUNT_NAME, "");
                                handle = session.decodeString(KEY_ACCOUNT_HANDLE, "");
                                avatarUrl = session.decodeString(KEY_ACCOUNT_AVATAR, "");
                            }
                        }

                        final String finalName = name;
                        final String finalHandle = handle;
                        final String finalAvatar = avatarUrl;
                        if (listener != null) postToMain(() -> listener.onProfileLoaded(finalName, finalHandle, finalAvatar));
                    } catch (Exception e) {
                        if (listener != null) postToMain(() -> listener.onError("Failed to parse account profile"));
                    }
                });
            }

            @Override
            public void onError(int statusCode, String error) {
                String oldName = getAccountName(appCtx);
                if (!oldName.isEmpty() && listener != null) {
                    listener.onProfileLoaded(oldName, getAccountHandle(appCtx), getAccountAvatar(appCtx));
                } else if (listener != null) {
                    listener.onError(error);
                }
            }
        });
    }

    private static String extractRunsText(JSONObject textObj) {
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

    private static String sha1Hex(String input) {
        try {
            byte[] hashBytes = MessageDigest.getInstance("SHA-1").digest(input.getBytes(StandardCharsets.UTF_8));
            char[] hexChars = new char[hashBytes.length * 2];
            for (int i = 0; i < hashBytes.length; i++) {
                int v = hashBytes[i] & 0xFF;
                hexChars[i * 2] = HEX_CHARS[v >>> 4];
                hexChars[i * 2 + 1] = HEX_CHARS[v & 0x0F];
            }
            return new String(hexChars);
        } catch (Exception e) {
            return "";
        }
    }
}
