package nox.sound.pdv;

import android.content.Context;
import android.net.Uri;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.media3.common.C;
import androidx.media3.common.MediaItem;
import androidx.media3.common.MediaMetadata;
import androidx.media3.database.StandaloneDatabaseProvider;
import androidx.media3.datasource.DataSource;
import androidx.media3.datasource.DataSpec;
import androidx.media3.datasource.DefaultDataSource;
import androidx.media3.datasource.HttpDataSource;
import androidx.media3.datasource.ResolvingDataSource;
import androidx.media3.datasource.TransferListener;
import androidx.media3.datasource.cache.CacheDataSource;
import androidx.media3.datasource.cache.CacheSpan;
import androidx.media3.datasource.cache.CacheWriter;
import androidx.media3.datasource.cache.ContentMetadata;
import androidx.media3.datasource.cache.LeastRecentlyUsedCacheEvictor;
import androidx.media3.datasource.cache.SimpleCache;
import androidx.media3.datasource.okhttp.OkHttpDataSource;

import java.io.BufferedOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.NavigableSet;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.ThreadFactory;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Consumer;

public class OnlinePlaybackHelper {

    private static final String CUSTOM_SCHEME = "mflow";
    private static final String CUSTOM_HOST = "stream";
    static final String YOUTUBE_ORIGIN = "https://www.youtube.com";
    static final String YOUTUBE_REFERER = "https://www.youtube.com/";

    public static final long MAX_CACHE_SIZE = 1024L * 1024L * 1024L;
    private static final long PREWARM_BYTES = 64L * 1024L;
    private static final long MIN_COMPLETE_CACHE_BYTES = 16L * 1024L;
    static final int IO_BUFFER_BYTES = 64 * 1024;
    private static final long RESOLVED_URL_TTL_MS = 45L * 60L * 1000L;
    private static final long RESOLVE_TIMEOUT_SEC = 28L;
    private static final int MAX_DOWNLOAD_RETRIES = 2;

    private static volatile SimpleCache sharedCache;
    private static final Object CACHE_LOCK = new Object();

    private static volatile OnlinePlaybackHelper sharedInstance;
    private static final Object INSTANCE_LOCK = new Object();

    private static final DataSource.Factory FAILING_UPSTREAM_FACTORY = () -> new DataSource() {
        @Override
        public void addTransferListener(@NonNull TransferListener transferListener) {}

        @Override
        public long open(@NonNull DataSpec dataSpec) throws IOException {
            throw new IOException("Cache read-only miss");
        }

        @Override
        public int read(@NonNull byte[] buffer, int offset, int length) throws IOException {
            throw new IOException("Cache read-only miss");
        }

        @Nullable
        @Override
        public Uri getUri() {
            return null;
        }

        @NonNull
        @Override
        public Map<String, List<String>> getResponseHeaders() {
            return Collections.emptyMap();
        }

        @Override
        public void close() {}
    };

    private final Context appContext;
    private final OnlineMusicManager onlineMusicManager;
    private final ExecutorService prewarmExecutor;
    @Nullable
    private final CacheDataSource.Factory cacheDataSourceFactory;
    @Nullable
    private final CacheDataSource.Factory strictWriteCacheDataSourceFactory;
    private final DataSource.Factory localDataSourceFactory;
    private final DataSource.Factory routingDataSourceFactory;

    private final ConcurrentHashMap<String, StreamDetails> keyToSeededStreamMap = new ConcurrentHashMap<>();
    private final ConcurrentHashMap<String, String> keyToVideoIdMap = new ConcurrentHashMap<>();
    private final ConcurrentHashMap<String, String> urlToKeyMap = new ConcurrentHashMap<>();
    private final ConcurrentHashMap<String, StreamDetails> resolvedUrlCache = new ConcurrentHashMap<>();
    private final ConcurrentHashMap<String, CountDownLatch> inFlightLatches = new ConcurrentHashMap<>();
    private final ConcurrentHashMap<String, StreamDetails> inFlightResults = new ConcurrentHashMap<>();

    private volatile Future<?> activePrewarmFuture;
    private volatile CacheWriter activePrewarmWriter;
    private final Set<String> activePrewarmKeys = ConcurrentHashMap.newKeySet();
    private final AtomicInteger generationToken = new AtomicInteger(0);

    static final class StreamDetails {
        final String url;
        final String userAgent;
        final long durationMs;
        private final long resolvedAtMs;

        StreamDetails(String url, @Nullable String userAgent, long durationMs) {
            this.url = url != null ? url.trim() : "";
            this.userAgent = (userAgent != null && !userAgent.trim().isEmpty())
                    ? userAgent.trim()
                    : OnlineMusicManager.DEFAULT_USER_AGENT;
            this.durationMs = Math.max(0L, durationMs);
            this.resolvedAtMs = System.currentTimeMillis();
        }

        boolean isExpired() {
            return (System.currentTimeMillis() - resolvedAtMs) > RESOLVED_URL_TTL_MS;
        }
    }

    static final class CachedExport {
        final String cacheKey;
        final long exportedBytes;
        final long totalBytes;
        final boolean complete;

        CachedExport(String cacheKey, long exportedBytes, long totalBytes, boolean complete) {
            this.cacheKey = cacheKey;
            this.exportedBytes = exportedBytes;
            this.totalBytes = totalBytes;
            this.complete = complete;
        }
    }

    private static final class ContentLengthMismatchException extends IOException {
        ContentLengthMismatchException(String message) {
            super(message);
        }

        ContentLengthMismatchException(String message, Throwable cause) {
            super(message, cause);
        }
    }

    public static OnlinePlaybackHelper getSharedInstance(Context context) {
        if (sharedInstance != null) {
            return sharedInstance;
        }
        synchronized (INSTANCE_LOCK) {
            if (sharedInstance == null) {
                sharedInstance = new OnlinePlaybackHelper(context.getApplicationContext());
            }
            return sharedInstance;
        }
    }

    public OnlinePlaybackHelper(Context context) {
        this.appContext = context.getApplicationContext();
        this.onlineMusicManager = new OnlineMusicManager(this.appContext);
        ThreadFactory prewarmThreadFactory = r -> {
            Thread t = new Thread(r, "nox-prewarm");
            t.setDaemon(true);
            return t;
        };
        this.prewarmExecutor = Executors.newSingleThreadExecutor(prewarmThreadFactory);

        SimpleCache cache = getSharedCache(this.appContext);

        Map<String, String> defaultHeaders = new HashMap<>(2);
        defaultHeaders.put("Origin", YOUTUBE_ORIGIN);
        defaultHeaders.put("Referer", YOUTUBE_REFERER);

        OkHttpDataSource.Factory httpFactory = new OkHttpDataSource.Factory(OnlineMusicManager.getStreamingHttpClient())
                .setUserAgent(OnlineMusicManager.DEFAULT_USER_AGENT)
                .setDefaultRequestProperties(defaultHeaders);

        DefaultDataSource.Factory baseDataSourceFactory = new DefaultDataSource.Factory(this.appContext, httpFactory);
        this.localDataSourceFactory = baseDataSourceFactory;

        DataSource.Factory autoRefreshFactory =
                () -> new AutoRefreshingDataSource(baseDataSourceFactory.createDataSource());

        ResolvingDataSource.Factory resolvingFactory =
                new ResolvingDataSource.Factory(autoRefreshFactory, new StreamUrlResolver());

        if (cache != null) {
            this.cacheDataSourceFactory = new CacheDataSource.Factory()
                    .setCache(cache)
                    .setUpstreamDataSourceFactory(resolvingFactory)
                    .setFlags(CacheDataSource.FLAG_IGNORE_CACHE_ON_ERROR);

            this.strictWriteCacheDataSourceFactory = new CacheDataSource.Factory()
                    .setCache(cache)
                    .setUpstreamDataSourceFactory(resolvingFactory)
                    .setFlags(0);

            this.routingDataSourceFactory = () -> new RoutingDataSource(
                    cacheDataSourceFactory.createDataSource(),
                    localDataSourceFactory.createDataSource()
            );
        } else {
            this.cacheDataSourceFactory = null;
            this.strictWriteCacheDataSourceFactory = null;
            this.routingDataSourceFactory = () -> new RoutingDataSource(
                    resolvingFactory.createDataSource(),
                    localDataSourceFactory.createDataSource()
            );
        }

        executePrewarmSafely(this::purgePollutedCacheEntries);
    }

    @Nullable
    public static SimpleCache getSharedCache(Context context) {
        if (sharedCache != null) {
            return sharedCache;
        }
        if (context == null) return null;
        synchronized (CACHE_LOCK) {
            if (sharedCache == null) {
                try {
                    Context appCtx = context.getApplicationContext();
                    File cacheDir = new File(appCtx.getCacheDir(), "exo_audio_cache");
                    if (!cacheDir.exists()) {
                        cacheDir.mkdirs();
                    }
                    sharedCache = new SimpleCache(
                            cacheDir,
                            new LeastRecentlyUsedCacheEvictor(MAX_CACHE_SIZE),
                            new StandaloneDatabaseProvider(appCtx)
                    );
                } catch (Throwable ignored) {
                    sharedCache = null;
                }
            }
            return sharedCache;
        }
    }

    static long getSharedCacheSpaceBytes(Context context) {
        if (context == null) return 0L;
        try {
            SimpleCache cache = getSharedCache(context);
            if (cache != null) {
                return cache.getCacheSpace();
            }
        } catch (Exception ignored) {}
        return getFolderSize(new File(context.getCacheDir(), "exo_audio_cache"));
    }

    public void purgePollutedCacheEntries() {
        try {
            SimpleCache cache = getSharedCache(appContext);
            if (cache == null) return;
            Set<String> offlineIds = OfflineDownloadManager.loadValidDownloadedIds(appContext);
            for (String key : new HashSet<>(cache.getKeys())) {
                if (isPollutedCacheKey(key, offlineIds)) {
                    clearCacheEntry(cache, key, true);
                }
            }
        } catch (Exception ignored) {}
    }

    private boolean isPollutedCacheKey(@Nullable String key, Set<String> offlineIds) {
        if (key == null || key.isEmpty()) return false;
        String lower = key.toLowerCase(Locale.US);
        if (lower.startsWith("file:")
                || lower.startsWith("content:")
                || lower.startsWith("/")
                || lower.startsWith("asset:")
                || lower.startsWith("android.resource:")) {
            return true;
        }
        String baseVideoId = extractBaseVideoId(key);
        if (!baseVideoId.isEmpty() && !baseVideoId.startsWith("direct_") && offlineIds.contains(baseVideoId)) {
            return true;
        }
        return !key.startsWith("direct_") && !hasKnownQualitySuffix(key);
    }

    public void removeFromCache(@Nullable String videoIdOrKey) {
        String cleanInput = optTrimmed(videoIdOrKey);
        if (cleanInput.isEmpty()) return;

        String baseVideoId = extractBaseVideoId(cleanInput);
        Set<String> targets = collectCandidateCacheKeys(cleanInput, baseVideoId);

        for (String key : targets) {
            if (activePrewarmKeys.contains(key)) {
                cancelActivePrewarm();
                break;
            }
        }

        SimpleCache cache = getSharedCache(appContext);
        for (String key : targets) {
            clearCacheEntry(cache, key, true);
            keyToVideoIdMap.remove(key);
        }
        urlToKeyMap.values().removeAll(targets);
    }

    public long getCachedByteCount(@Nullable String videoIdOrKey) {
        String cleanInput = optTrimmed(videoIdOrKey);
        if (cleanInput.isEmpty()) return 0L;
        SimpleCache cache = getSharedCache(appContext);
        if (cache == null) return 0L;

        String baseVideoId = extractBaseVideoId(cleanInput);
        long maxContiguous = 0L;
        for (String key : collectCandidateCacheKeys(cleanInput, baseVideoId)) {
            long bytes = getContiguousCachedBytesFromZero(cache, key);
            if (bytes > maxContiguous) {
                maxContiguous = bytes;
            }
        }
        return maxContiguous;
    }

    public long getContiguousCachedBytes(@Nullable String cacheKey) {
        String cleanKey = optTrimmed(cacheKey);
        if (cleanKey.isEmpty()) return 0L;
        SimpleCache cache = getSharedCache(appContext);
        return cache != null ? getContiguousCachedBytesFromZero(cache, cleanKey) : 0L;
    }

    public boolean isKeyFullyCached(@Nullable String cacheKey) {
        String cleanKey = optTrimmed(cacheKey);
        if (cleanKey.isEmpty()) return false;
        SimpleCache cache = getSharedCache(appContext);
        return cache != null && isKeyFullyCached(cache, cleanKey);
    }

    public boolean isFullyCached(@Nullable String videoId) {
        return !findFullyCachedKey(videoId).isEmpty();
    }

    public String findFullyCachedKey(@Nullable String videoId) {
        String cleanId = optTrimmed(videoId);
        if (cleanId.isEmpty()) return "";
        SimpleCache cache = getSharedCache(appContext);
        if (cache == null) return "";

        String activeKey = buildEffectiveCacheKey(cleanId);
        if (isKeyFullyCached(cache, activeKey)) {
            return activeKey;
        }
        for (String tier : OnlineMusicManager.getKnownQualityTiers()) {
            String candidate = cleanId + "_" + tier;
            if (!candidate.equals(activeKey) && isKeyFullyCached(cache, candidate)) {
                return candidate;
            }
        }
        return isKeyFullyCached(cache, cleanId) ? cleanId : "";
    }

    public boolean downloadToCacheSync(@Nullable String videoId, @Nullable String rawStreamUrl) {
        return !downloadToCacheAndGetKeySync(videoId, rawStreamUrl).isEmpty();
    }

    public String downloadToCacheAndGetKeySync(@Nullable String videoId, @Nullable String rawStreamUrl) {
        String cleanId = optTrimmed(videoId);
        if (cleanId.isEmpty()) return "";

        SimpleCache cache = getSharedCache(appContext);
        if (cache == null || strictWriteCacheDataSourceFactory == null) {
            return "";
        }

        String alreadyCompleteKey = findFullyCachedKey(cleanId);
        if (!alreadyCompleteKey.isEmpty()) {
            return alreadyCompleteKey;
        }

        String targetKey = buildEffectiveCacheKey(cleanId);
        String cleanUrl = optTrimmed(rawStreamUrl);
        boolean usableInputUrl = isPlayableHttpUrl(cleanUrl) && !OnlineMusicManager.isStreamUrlExpired(cleanUrl);

        if (usableInputUrl) {
            long existingBytes = getContiguousCachedBytesFromZero(cache, targetKey);
            StreamDetails previous = getKnownStream(targetKey);
            if (existingBytes > 0L && previous != null && areItagsIncompatible(previous.url, cleanUrl)) {
                clearCacheEntry(cache, targetKey, true);
            }
            registerUrlMapping(targetKey, cleanId, cleanUrl, null);
        } else {
            keyToVideoIdMap.put(targetKey, cleanId);
        }

        if (activePrewarmKeys.contains(targetKey) || activePrewarmKeys.contains(cleanId)) {
            cancelActivePrewarm();
        }

        for (int attempt = 0; attempt <= MAX_DOWNLOAD_RETRIES; attempt++) {
            if (Thread.currentThread().isInterrupted()) {
                return "";
            }
            try {
                DataSpec dataSpec = buildCacheDataSpec(targetKey, C.LENGTH_UNSET);
                CacheWriter writer = new CacheWriter(
                        strictWriteCacheDataSourceFactory.createDataSource(),
                        dataSpec,
                        null,
                        null
                );
                writer.cache();

                if (isKeyFullyCached(cache, targetKey)) {
                    return targetKey;
                }
                clearCacheEntry(cache, targetKey, true);
            } catch (Exception e) {
                if (hasCause(e, ContentLengthMismatchException.class)) {
                    clearCacheEntry(cache, targetKey, true);
                }
                if (attempt >= MAX_DOWNLOAD_RETRIES) {
                    return "";
                }
                try {
                    Thread.sleep(600L * (attempt + 1));
                } catch (InterruptedException ie) {
                    Thread.currentThread().interrupt();
                    return "";
                }
            }
        }
        return isKeyFullyCached(cache, targetKey) ? targetKey : "";
    }

    public boolean exportCachedTrackToFile(@Nullable String videoIdOrKey, @Nullable File outFile) {
        if (outFile == null) return false;
        String cleanInput = optTrimmed(videoIdOrKey);
        if (cleanInput.isEmpty()) return false;

        SimpleCache cache = getSharedCache(appContext);
        if (cache == null) {
            deleteQuietly(outFile);
            return false;
        }

        String cacheKey = isKeyFullyCached(cache, cleanInput)
                ? cleanInput
                : findFullyCachedKey(extractBaseVideoId(cleanInput));
        if (cacheKey.isEmpty()) {
            deleteQuietly(outFile);
            return false;
        }

        long totalLength = getKnownContentLength(cache, cacheKey);
        if (totalLength >= MIN_COMPLETE_CACHE_BYTES && exportExactRange(cache, cacheKey, totalLength, outFile)) {
            return true;
        }
        deleteQuietly(outFile);
        return false;
    }

    @Nullable
    CachedExport exportCachedForDownload(@Nullable String videoId, @Nullable File outFile, long minPartialBytes) {
        if (outFile == null) return null;
        String cleanId = optTrimmed(videoId);
        if (cleanId.isEmpty()) return null;

        SimpleCache cache = getSharedCache(appContext);
        if (cache == null) {
            deleteQuietly(outFile);
            return null;
        }

        String fullKey = findFullyCachedKey(cleanId);
        if (!fullKey.isEmpty()) {
            long totalLen = getKnownContentLength(cache, fullKey);
            if (totalLen >= MIN_COMPLETE_CACHE_BYTES && exportExactRange(cache, fullKey, totalLen, outFile)) {
                return new CachedExport(fullKey, totalLen, totalLen, true);
            }
        }

        if (minPartialBytes > 0L) {
            String activeKey = buildEffectiveCacheKey(cleanId);
            long totalLen = getKnownContentLength(cache, activeKey);
            long contiguous = getContiguousCachedBytesFromZero(cache, activeKey);
            if (totalLen >= MIN_COMPLETE_CACHE_BYTES && contiguous >= minPartialBytes) {
                long bytesToSeed = Math.min(contiguous, totalLen);
                if (exportExactRange(cache, activeKey, bytesToSeed, outFile)) {
                    return new CachedExport(activeKey, bytesToSeed, totalLen, bytesToSeed == totalLen);
                }
            }
        }

        deleteQuietly(outFile);
        return null;
    }

    private boolean exportExactRange(SimpleCache cache, String cacheKey, long bytesToExport, File outFile) {
        if (bytesToExport <= 0L || getContiguousCachedBytesFromZero(cache, cacheKey) < bytesToExport) {
            return false;
        }

        CacheDataSource exportSource = new CacheDataSource.Factory()
                .setCache(cache)
                .setUpstreamDataSourceFactory(FAILING_UPSTREAM_FACTORY)
                .setCacheWriteDataSinkFactory(null)
                .setFlags(0)
                .createDataSource();

        DataSpec readSpec = new DataSpec.Builder()
                .setUri(buildCustomUri(cacheKey))
                .setKey(cacheKey)
                .setPosition(0L)
                .setLength(bytesToExport)
                .build();

        long written = 0L;
        boolean opened = false;
        try {
            exportSource.open(readSpec);
            opened = true;
            try (BufferedOutputStream out = new BufferedOutputStream(new FileOutputStream(outFile), IO_BUFFER_BYTES)) {
                byte[] buffer = new byte[IO_BUFFER_BYTES];
                while (written < bytesToExport) {
                    int r = exportSource.read(buffer, 0, (int) Math.min(buffer.length, bytesToExport - written));
                    if (r == C.RESULT_END_OF_INPUT || r <= 0) {
                        break;
                    }
                    out.write(buffer, 0, r);
                    written += r;
                }
                out.flush();
            }
            if (written == bytesToExport && outFile.exists() && outFile.length() == bytesToExport) {
                return true;
            }
        } catch (Throwable ignored) {
        } finally {
            if (opened) {
                try {
                    exportSource.close();
                } catch (Exception ignored) {}
            }
        }

        deleteQuietly(outFile);
        return false;
    }

    boolean isUrlCompatibleWithCache(@Nullable String cacheKey, @Nullable String candidateUrl) {
        if (cacheKey == null || cacheKey.isEmpty() || !isPlayableHttpUrl(candidateUrl)) {
            return false;
        }
        StreamDetails existing = getKnownStream(cacheKey);
        return existing == null || existing.url.isEmpty() || !areItagsIncompatible(existing.url, candidateUrl);
    }

    @Nullable
    StreamDetails resolveStreamSync(@Nullable String videoId, boolean forceRefresh, int httpErrorCode) {
        String cleanId = optTrimmed(videoId);
        if (cleanId.isEmpty()) return null;
        String cacheKey = buildEffectiveCacheKey(cleanId);
        keyToVideoIdMap.put(cacheKey, cleanId);
        if (httpErrorCode == 403 || httpErrorCode == 410) {
            resolvedUrlCache.remove(cacheKey);
            keyToSeededStreamMap.remove(cacheKey);
        }
        return getOrResolveStreamInternal(cacheKey, forceRefresh, httpErrorCode);
    }

    public void clearAllCache() {
        cancelActivePrewarm();
        resolvedUrlCache.clear();
        keyToSeededStreamMap.clear();
        keyToVideoIdMap.clear();
        urlToKeyMap.clear();
        try {
            SimpleCache cache = getSharedCache(appContext);
            if (cache == null) return;
            for (String key : new HashSet<>(cache.getKeys())) {
                safeRemoveSingleCacheKey(cache, key);
            }
        } catch (Exception ignored) {}
    }

    public OnlineMusicManager getOnlineMusicManager() {
        return onlineMusicManager;
    }

    public DataSource.Factory getDataSourceFactory() {
        return routingDataSourceFactory;
    }

    public MediaItem buildMediaItem(@Nullable String playablePath) {
        return buildMediaItem(playablePath, null);
    }

    public MediaItem buildMediaItem(@Nullable String playablePath, @Nullable MediaMetadata metadata) {
        String safePath = optTrimmed(playablePath);
        Uri uri = hasExplicitScheme(safePath)
                ? Uri.parse(safePath)
                : Uri.fromFile(new File(safePath));

        MediaItem.Builder builder = new MediaItem.Builder()
                .setUri(uri)
                .setMediaId(safePath);

        if (CUSTOM_SCHEME.equals(uri.getScheme())) {
            String cacheKey = uri.getLastPathSegment();
            if (cacheKey != null && !cacheKey.isEmpty()) {
                builder.setCustomCacheKey(cacheKey);
                builder.setMediaId(cacheKey);
            }
        }
        if (metadata != null) {
            builder.setMediaMetadata(metadata);
        }
        return builder.build();
    }

    public void prewarmSong(@Nullable HashMap<String, Object> song) {
        if (song != null) {
            prewarmSongs(Collections.singletonList(song), PREWARM_BYTES);
        }
    }

    public void prewarmSongs(@Nullable List<HashMap<String, Object>> songs, long bytesPerSong) {
        if (songs == null || songs.isEmpty()) return;

        SimpleCache cache = getSharedCache(appContext);
        if (cache == null || strictWriteCacheDataSourceFactory == null) return;

        final long targetBytes = bytesPerSong > 0L ? Math.min(bytesPerSong, PREWARM_BYTES) : PREWARM_BYTES;
        final ArrayList<HashMap<String, Object>> snapshot = new ArrayList<>(songs.size());
        for (HashMap<String, Object> s : songs) {
            if (s != null) snapshot.add(new HashMap<>(s));
        }
        if (snapshot.isEmpty()) return;

        cancelActivePrewarm();
        final int currentGen = generationToken.incrementAndGet();

        try {
            activePrewarmFuture = prewarmExecutor.submit(() -> {
                try {
                    Set<String> seenKeys = new HashSet<>(snapshot.size());
                    Set<String> offlineIds = OfflineDownloadManager.loadValidDownloadedIds(appContext);

                    for (HashMap<String, Object> song : snapshot) {
                        if (isPrewarmCancelled(currentGen)) return;

                        String rawPath = extractRawPathFromSong(song);
                        if (!isHttpUrl(rawPath)) continue;

                        String baseVideoId = resolveBaseVideoIdFromSong(song, rawPath);
                        if (baseVideoId.isEmpty() || baseVideoId.startsWith("direct_")) continue;

                        String cacheKey = buildEffectiveCacheKey(baseVideoId);
                        if (!seenKeys.add(cacheKey)) continue;
                        if (offlineIds.contains(baseVideoId)) continue;
                        if (OnlineMusicManager.getValidCachedAudioFile(baseVideoId, parseLongSafe(song.get("duration"))) != null) continue;
                        if (isKeyFullyCached(cache, cacheKey)) continue;
                        if (getContiguousCachedBytesFromZero(cache, cacheKey) >= targetBytes) continue;

                        registerUrlMapping(cacheKey, baseVideoId, rawPath, optTrimmed(song.get("user_agent")));

                        if (isPrewarmCancelled(currentGen)) return;
                        activePrewarmKeys.add(cacheKey);
                        DataSpec dataSpec = buildCacheDataSpec(cacheKey, targetBytes);
                        CacheWriter writer = new CacheWriter(
                                strictWriteCacheDataSourceFactory.createDataSource(),
                                dataSpec,
                                null,
                                null
                        );
                        activePrewarmWriter = writer;
                        try {
                            writer.cache();
                        } catch (Exception e) {
                            if (hasCause(e, ContentLengthMismatchException.class)) {
                                clearCacheEntry(cache, cacheKey, true);
                            }
                        } finally {
                            activePrewarmKeys.remove(cacheKey);
                            if (activePrewarmWriter == writer) {
                                activePrewarmWriter = null;
                            }
                        }
                    }
                } catch (Throwable ignored) {
                } finally {
                    if (currentGen == generationToken.get()) {
                        activePrewarmKeys.clear();
                        activePrewarmWriter = null;
                        activePrewarmFuture = null;
                    }
                }
            });
        } catch (RejectedExecutionException ignored) {
            activePrewarmKeys.clear();
        }
    }

    private boolean isPrewarmCancelled(int expectedGen) {
        return expectedGen != generationToken.get() || Thread.currentThread().isInterrupted();
    }

    public void cancelActivePrewarm() {
        generationToken.incrementAndGet();
        CacheWriter writer = activePrewarmWriter;
        if (writer != null) {
            try {
                writer.cancel();
            } catch (Exception ignored) {}
            activePrewarmWriter = null;
        }
        Future<?> future = activePrewarmFuture;
        if (future != null) {
            try {
                future.cancel(true);
            } catch (Exception ignored) {}
            activePrewarmFuture = null;
        }
        activePrewarmKeys.clear();
    }

    public String getPlayablePath(@Nullable HashMap<String, Object> song) {
        if (song == null) return "";
        String rawPath = extractRawPathFromSong(song);
        if (rawPath.isEmpty() || !isHttpUrl(rawPath)) return rawPath;
        String baseVideoId = resolveBaseVideoIdFromSong(song, rawPath);
        long knownDurationMs = parseLongSafe(song.get("duration"));
        return getPlayablePathInternal(baseVideoId, rawPath, optTrimmed(song.get("user_agent")), knownDurationMs);
    }

    public String getPlayablePath(@Nullable String rawPath) {
        String cleanPath = optTrimmed(rawPath);
        if (cleanPath.isEmpty() || !isHttpUrl(cleanPath)) return cleanPath;
        String baseVideoId = resolveStableBaseVideoId(cleanPath);
        return getPlayablePathInternal(baseVideoId, cleanPath, null, 0L);
    }

    private String getPlayablePathInternal(String baseVideoId, String rawPath, @Nullable String userAgent, long knownDurationMs) {
        cancelActivePrewarm();

        if (!baseVideoId.isEmpty() && !baseVideoId.startsWith("direct_")) {
            String offlineLocalPath = safeGetOfflinePath(baseVideoId);
            if (!offlineLocalPath.isEmpty()) {
                return offlineLocalPath;
            }

            File cachedFile = OnlineMusicManager.getValidCachedAudioFile(baseVideoId, knownDurationMs);
            if (cachedFile != null) {
                return cachedFile.getAbsolutePath();
            }

            String fullyCachedKey = findFullyCachedKey(baseVideoId);
            if (!fullyCachedKey.isEmpty()) {
                registerUrlMapping(fullyCachedKey, baseVideoId, rawPath, userAgent);
                return buildCustomUri(fullyCachedKey).toString();
            }
        }

        String activeKey = buildEffectiveCacheKey(baseVideoId);
        registerUrlMapping(activeKey, baseVideoId, rawPath, userAgent);
        return buildCustomUri(activeKey).toString();
    }

    private Uri buildCustomUri(String cacheKey) {
        return new Uri.Builder()
                .scheme(CUSTOM_SCHEME)
                .authority(CUSTOM_HOST)
                .appendPath(cacheKey)
                .build();
    }

    private DataSpec buildCacheDataSpec(String cacheKey, long length) {
        return new DataSpec.Builder()
                .setUri(buildCustomUri(cacheKey))
                .setKey(cacheKey)
                .setPosition(0L)
                .setLength(length)
                .build();
    }

    @Nullable
    private StreamDetails getKnownStream(String cacheKey) {
        StreamDetails cached = resolvedUrlCache.get(cacheKey);
        return cached != null ? cached : keyToSeededStreamMap.get(cacheKey);
    }

    private void registerUrlMapping(String cacheKey, String baseVideoId, String rawUrl, @Nullable String rawUserAgent) {
        if (cacheKey == null || cacheKey.isEmpty()) return;
        if (baseVideoId != null && !baseVideoId.isEmpty()) {
            keyToVideoIdMap.put(cacheKey, baseVideoId);
        }
        if (rawUrl != null && !rawUrl.isEmpty()) {
            if (isPlayableHttpUrl(rawUrl) && !OnlineMusicManager.isStreamUrlExpired(rawUrl)) {
                StreamDetails existing = getKnownStream(cacheKey);
                boolean compatibleWithExisting = existing == null || !areItagsIncompatible(existing.url, rawUrl);
                if (!compatibleWithExisting) {
                    SimpleCache cache = getSharedCache(appContext);
                    if (cache != null && getContiguousCachedBytesFromZero(cache, cacheKey) > 0L) {
                        return;
                    }
                    resolvedUrlCache.remove(cacheKey);
                }
                String effectiveUa = (rawUserAgent != null && !rawUserAgent.trim().isEmpty())
                        ? rawUserAgent.trim()
                        : ((compatibleWithExisting && existing != null) ? existing.userAgent : OnlineMusicManager.DEFAULT_USER_AGENT);
                long effectiveDuration = (compatibleWithExisting && existing != null) ? existing.durationMs : 0L;
                keyToSeededStreamMap.put(cacheKey, new StreamDetails(rawUrl, effectiveUa, effectiveDuration));
            }
            urlToKeyMap.put(rawUrl, cacheKey);
        }
    }

    public boolean isCached(@Nullable HashMap<String, Object> song) {
        if (song == null) return false;
        String rawPath = extractRawPathFromSong(song);
        if (rawPath.isEmpty()) return false;
        if (!isHttpUrl(rawPath) && !isCustomSchemeUrl(rawPath)) {
            return isExistingLocalPath(rawPath);
        }
        String baseVideoId = isCustomSchemeUrl(rawPath)
                ? extractBaseVideoId(extractCustomUriKey(rawPath))
                : resolveBaseVideoIdFromSong(song, rawPath);
        return isSongFullyCachedOrOffline(baseVideoId, parseLongSafe(song.get("duration")));
    }

    public boolean isCached(@Nullable String rawPath) {
        String cleanPath = optTrimmed(rawPath);
        if (cleanPath.isEmpty()) return false;
        if (!isHttpUrl(cleanPath) && !isCustomSchemeUrl(cleanPath)) {
            return isExistingLocalPath(cleanPath);
        }
        String baseVideoId = isCustomSchemeUrl(cleanPath)
                ? extractBaseVideoId(extractCustomUriKey(cleanPath))
                : resolveStableBaseVideoId(cleanPath);
        return isSongFullyCachedOrOffline(baseVideoId, 0L);
    }

    private boolean isSongFullyCachedOrOffline(String baseVideoId, long knownDurationMs) {
        if (baseVideoId == null || baseVideoId.isEmpty()) return false;
        if (!baseVideoId.startsWith("direct_")) {
            if (safeIsOfflineDownloaded(baseVideoId)) return true;
            if (OnlineMusicManager.getValidCachedAudioFile(baseVideoId, knownDurationMs) != null) return true;
        }
        return !findFullyCachedKey(baseVideoId).isEmpty();
    }

    public void invalidateResolvedUrl(@Nullable String videoIdOrKey) {
        String cleanInput = optTrimmed(videoIdOrKey);
        if (cleanInput.isEmpty()) return;
        String baseVideoId = extractBaseVideoId(cleanInput);
        for (String key : collectCandidateCacheKeys(cleanInput, baseVideoId)) {
            resolvedUrlCache.remove(key);
            keyToSeededStreamMap.remove(key);
        }
    }

    private String buildEffectiveCacheKey(String baseVideoId) {
        String cleanBase = optTrimmed(baseVideoId);
        if (cleanBase.isEmpty() || cleanBase.startsWith("direct_")) {
            return cleanBase;
        }
        String keyed = OnlineMusicManager.buildQualityCacheKey(cleanBase, appContext);
        return (keyed != null && !keyed.isEmpty()) ? keyed : cleanBase;
    }

    private Set<String> collectCandidateCacheKeys(String cleanInput, String baseVideoId) {
        Set<String> keys = new HashSet<>();
        if (!cleanInput.isEmpty()) keys.add(cleanInput);
        if (!baseVideoId.isEmpty()) {
            keys.add(baseVideoId);
            if (!baseVideoId.startsWith("direct_")) {
                for (String tier : OnlineMusicManager.getKnownQualityTiers()) {
                    keys.add(baseVideoId + "_" + tier);
                }
            }
        }
        return keys;
    }

    private String extractBaseVideoId(@Nullable String cacheKey) {
        String clean = optTrimmed(cacheKey);
        if (clean.isEmpty()) return "";
        String mapped = keyToVideoIdMap.get(clean);
        if (mapped != null && !mapped.isEmpty()) {
            return mapped;
        }
        if (clean.startsWith("direct_")) {
            return clean;
        }
        for (String tier : OnlineMusicManager.getKnownQualityTiers()) {
            String suffix = "_" + tier;
            if (clean.endsWith(suffix) && clean.length() > suffix.length()) {
                return clean.substring(0, clean.length() - suffix.length());
            }
        }
        return clean;
    }

    private static boolean hasKnownQualitySuffix(String key) {
        for (String tier : OnlineMusicManager.getKnownQualityTiers()) {
            String suffix = "_" + tier;
            if (key.endsWith(suffix) && key.length() > suffix.length()) {
                return true;
            }
        }
        return false;
    }

    private static boolean isKeyFullyCached(@NonNull SimpleCache cache, @NonNull String cacheKey) {
        long totalLength = getKnownContentLength(cache, cacheKey);
        return totalLength >= MIN_COMPLETE_CACHE_BYTES
                && getContiguousCachedBytesFromZero(cache, cacheKey) >= totalLength;
    }

    private static long getKnownContentLength(@NonNull SimpleCache cache, @NonNull String cacheKey) {
        try {
            return ContentMetadata.getContentLength(cache.getContentMetadata(cacheKey));
        } catch (Exception ignored) {
            return C.LENGTH_UNSET;
        }
    }

    private static long getContiguousCachedBytesFromZero(@NonNull SimpleCache cache, @NonNull String cacheKey) {
        try {
            NavigableSet<CacheSpan> spans = cache.getCachedSpans(cacheKey);
            if (spans == null || spans.isEmpty()) {
                return 0L;
            }
            long contiguousEnd = 0L;
            for (CacheSpan span : spans) {
                if (span == null || !span.isCached || span.length <= 0L) {
                    continue;
                }
                if (span.position > contiguousEnd) {
                    break;
                }
                long spanEnd = span.position + span.length;
                if (spanEnd > contiguousEnd) {
                    contiguousEnd = spanEnd;
                }
            }
            return contiguousEnd;
        } catch (Exception ignored) {
            return 0L;
        }
    }

    private void clearCacheEntry(@Nullable SimpleCache cache, @Nullable String key, boolean clearUrls) {
        if (key == null || key.isEmpty()) return;
        if (clearUrls) {
            resolvedUrlCache.remove(key);
            keyToSeededStreamMap.remove(key);
        }
        safeRemoveSingleCacheKey(cache, key);
    }

    private static void safeRemoveSingleCacheKey(@Nullable SimpleCache cache, @Nullable String key) {
        if (cache == null || key == null || key.isEmpty()) return;
        try {
            cache.removeResource(key);
        } catch (Exception ignored) {}
    }

    private String extractRawPathFromSong(HashMap<String, Object> song) {
        for (String key : new String[]{"stream_url", "path", "audio"}) {
            String trimmed = optTrimmed(song.get(key));
            if (!trimmed.isEmpty()) return trimmed;
        }
        String vId = optTrimmed(song.get("videoId"));
        return vId.isEmpty() ? "" : "https://www.youtube.com/watch?v=" + vId;
    }

    private String resolveBaseVideoIdFromSong(HashMap<String, Object> song, String rawPath) {
        String id = optTrimmed(song.get("videoId"));
        return !id.isEmpty() ? id : resolveStableBaseVideoId(rawPath);
    }

    private String resolveStableBaseVideoId(String rawPath) {
        String videoId = OnlineMusicManager.extractVideoIdFromUrl(rawPath);
        if (videoId != null && !videoId.isEmpty()) {
            return videoId;
        }

        String mappedKey = urlToKeyMap.get(rawPath);
        if (mappedKey != null && !mappedKey.isEmpty()) {
            return extractBaseVideoId(mappedKey);
        }

        try {
            ArrayList<HashMap<String, Object>> currentList = MusicService.songList;
            if (currentList != null) {
                for (HashMap<String, Object> item : new ArrayList<>(currentList)) {
                    if (item == null) continue;
                    if (rawPath.equals(optTrimmed(item.get("stream_url")))
                            || rawPath.equals(optTrimmed(item.get("path")))) {
                        String id = optTrimmed(item.get("videoId"));
                        if (!id.isEmpty()) return id;
                    }
                }
            }
        } catch (Exception ignored) {}

        return "direct_" + Integer.toUnsignedString(rawPath.hashCode());
    }

    private boolean safeIsOfflineDownloaded(String videoId) {
        try {
            return OfflineDownloadManager.isDownloaded(appContext, videoId);
        } catch (Exception ignored) {
            return false;
        }
    }

    private String safeGetOfflinePath(String videoId) {
        try {
            String p = OfflineDownloadManager.getDownloadedFilePath(appContext, videoId);
            return p != null ? p : "";
        } catch (Exception ignored) {
            return "";
        }
    }

    private static Map<String, String> buildYoutubeHeaders(@Nullable Map<String, String> baseHeaders, String userAgent) {
        Map<String, String> headers = (baseHeaders != null) ? new HashMap<>(baseHeaders) : new HashMap<>();
        headers.put("User-Agent", userAgent);
        headers.put("Origin", YOUTUBE_ORIGIN);
        headers.put("Referer", YOUTUBE_REFERER);
        return headers;
    }

    private static String extractCustomUriKey(String uriStr) {
        try {
            String seg = Uri.parse(uriStr).getLastPathSegment();
            return seg != null ? seg : "";
        } catch (Exception ignored) {
            return "";
        }
    }

    private static boolean isCustomSchemeUrl(@Nullable String path) {
        return path != null && path.toLowerCase(Locale.US).startsWith(CUSTOM_SCHEME + "://");
    }

    static boolean isHttpUrl(@Nullable String path) {
        if (path == null) return false;
        String lower = path.toLowerCase(Locale.US);
        return lower.startsWith("http://") || lower.startsWith("https://");
    }

    static boolean isPlayableHttpUrl(@Nullable String url) {
        return isHttpUrl(url) && !OnlineMusicManager.isDummyYoutubeUrl(url);
    }

    private static boolean isExistingLocalPath(String path) {
        if (path.startsWith("content://")) {
            return true;
        }
        try {
            String filePath = path.startsWith("file://") ? Uri.parse(path).getPath() : path;
            if (filePath == null || filePath.isEmpty()) return false;
            File f = new File(filePath);
            return f.exists() && f.isFile() && f.length() > 0L;
        } catch (Exception ignored) {
            return false;
        }
    }

    private static boolean hasExplicitScheme(String path) {
        String lower = path.toLowerCase(Locale.US);
        return lower.startsWith(CUSTOM_SCHEME + "://")
                || lower.startsWith("http://")
                || lower.startsWith("https://")
                || lower.startsWith("content://")
                || lower.startsWith("file://");
    }

    private static boolean areItagsIncompatible(@Nullable String urlA, @Nullable String urlB) {
        String itagA = extractQueryParam(urlA, "itag");
        String itagB = extractQueryParam(urlB, "itag");
        return !itagA.isEmpty() && !itagB.isEmpty() && !itagA.equals(itagB);
    }

    private static String extractQueryParam(@Nullable String url, String paramName) {
        if (url == null || url.isEmpty() || paramName == null || paramName.isEmpty()) return "";
        String needle = paramName + "=";
        int searchFrom = 0;
        while (searchFrom < url.length()) {
            int idx = url.indexOf(needle, searchFrom);
            if (idx == -1) return "";
            if (idx == 0 || url.charAt(idx - 1) == '?' || url.charAt(idx - 1) == '&') {
                String part = url.substring(idx + needle.length());
                int amp = part.indexOf('&');
                int hash = part.indexOf('#');
                int end = (amp != -1 && hash != -1) ? Math.min(amp, hash) : Math.max(amp, hash);
                if (end != -1) part = part.substring(0, end);
                return part.trim();
            }
            searchFrom = idx + needle.length();
        }
        return "";
    }

    static long parseContentRangeStart(@Nullable String contentRange) {
        if (contentRange == null) return -1L;
        String lower = contentRange.trim().toLowerCase(Locale.US);
        if (!lower.startsWith("bytes ")) return -1L;
        int dash = lower.indexOf('-');
        if (dash <= 6) return -1L;
        return parseNonNegativeLong(lower.substring(6, dash).trim(), -1L);
    }

    static long parseContentRangeEnd(@Nullable String contentRange) {
        if (contentRange == null) return -1L;
        String lower = contentRange.trim().toLowerCase(Locale.US);
        if (!lower.startsWith("bytes ")) return -1L;
        int dash = lower.indexOf('-');
        int slash = lower.indexOf('/');
        if (dash <= 6 || slash <= dash + 1) return -1L;
        return parseNonNegativeLong(lower.substring(dash + 1, slash).trim(), -1L);
    }

    static long parseContentRangeTotal(@Nullable String contentRange) {
        if (contentRange == null) return -1L;
        int slash = contentRange.indexOf('/');
        if (slash == -1 || slash >= contentRange.length() - 1) return -1L;
        String totalPart = contentRange.substring(slash + 1).trim();
        if ("*".equals(totalPart)) return -1L;
        long val = parseNonNegativeLong(totalPart, -1L);
        return val > 0L ? val : -1L;
    }

    private static long parseNonNegativeLong(String raw, long fallback) {
        try {
            long val = Long.parseLong(raw);
            return val >= 0L ? val : fallback;
        } catch (NumberFormatException ignored) {
            return fallback;
        }
    }

    private static long extractTotalLengthFromHeaders(@Nullable Map<String, List<String>> headers, long requestPosition) {
        if (headers == null || headers.isEmpty()) return C.LENGTH_UNSET;
        long fromRange = parseContentRangeTotal(findHeaderValueIgnoreCase(headers, "Content-Range"));
        if (fromRange > 0L) return fromRange;
        if (requestPosition == 0L) {
            String contentLength = findHeaderValueIgnoreCase(headers, "Content-Length");
            if (contentLength != null) {
                long parsed = parseLongSafe(contentLength);
                if (parsed > 0L) return parsed;
            }
        }
        return C.LENGTH_UNSET;
    }

    @Nullable
    private static String findHeaderValueIgnoreCase(Map<String, List<String>> headers, String targetName) {
        for (Map.Entry<String, List<String>> entry : headers.entrySet()) {
            String k = entry.getKey();
            if (k != null && targetName.equalsIgnoreCase(k)) {
                List<String> values = entry.getValue();
                if (values != null && !values.isEmpty() && values.get(0) != null) {
                    return values.get(0).trim();
                }
            }
        }
        return null;
    }

    private static boolean hasCause(@Nullable Throwable error, Class<? extends Throwable> targetType) {
        Throwable current = error;
        int depth = 0;
        while (current != null && depth < 8) {
            if (targetType.isInstance(current)) {
                return true;
            }
            current = current.getCause();
            depth++;
        }
        return false;
    }

    static long parseLongSafe(@Nullable Object value) {
        if (value == null) return 0L;
        if (value instanceof Number) {
            return Math.max(0L, ((Number) value).longValue());
        }
        String s = value.toString().trim();
        if (s.isEmpty()) return 0L;
        try {
            return Math.max(0L, Long.parseLong(s));
        } catch (NumberFormatException ignored) {
            try {
                return Math.max(0L, (long) Double.parseDouble(s));
            } catch (Exception ignoredAgain) {
                return 0L;
            }
        }
    }

    static long getFolderSize(@Nullable File dir) {
        if (dir == null || !dir.exists()) return 0L;
        long size = 0L;
        File[] files = dir.listFiles();
        if (files != null) {
            for (File f : files) {
                if (f != null) {
                    size += f.isDirectory() ? getFolderSize(f) : f.length();
                }
            }
        }
        return size;
    }

    static void deleteQuietly(@Nullable File file) {
        if (file == null) return;
        try {
            Files.deleteIfExists(file.toPath());
        } catch (Exception ignored) {}
    }

    static String optTrimmed(@Nullable Object value) {
        return value != null ? value.toString().trim() : "";
    }

    private void executePrewarmSafely(Runnable task) {
        if (task == null) return;
        try {
            if (!prewarmExecutor.isShutdown()) {
                prewarmExecutor.execute(task);
            }
        } catch (RuntimeException ignored) {}
    }

    private static class RoutingDataSource implements DataSource {
        private final DataSource cacheDelegate;
        private final DataSource localDelegate;
        private DataSource activeDelegate;
        private final List<TransferListener> transferListeners = new ArrayList<>();

        RoutingDataSource(DataSource cacheDelegate, DataSource localDelegate) {
            this.cacheDelegate = cacheDelegate;
            this.localDelegate = localDelegate;
        }

        @Override
        public void addTransferListener(@NonNull TransferListener transferListener) {
            if (!transferListeners.contains(transferListener)) {
                transferListeners.add(transferListener);
                cacheDelegate.addTransferListener(transferListener);
                localDelegate.addTransferListener(transferListener);
            }
        }

        @Override
        public long open(@NonNull DataSpec dataSpec) throws IOException {
            Uri uri = dataSpec.uri;
            String scheme = (uri != null && uri.getScheme() != null)
                    ? uri.getScheme().toLowerCase(Locale.US)
                    : "";
            boolean isRemoteStream = CUSTOM_SCHEME.equals(scheme)
                    || "http".equals(scheme)
                    || "https".equals(scheme);

            activeDelegate = isRemoteStream ? cacheDelegate : localDelegate;
            return activeDelegate.open(dataSpec);
        }

        @Override
        public int read(@NonNull byte[] buffer, int offset, int length) throws IOException {
            if (activeDelegate == null) {
                throw new IOException("DataSource not opened");
            }
            return activeDelegate.read(buffer, offset, length);
        }

        @Nullable
        @Override
        public Uri getUri() {
            return activeDelegate != null ? activeDelegate.getUri() : null;
        }

        @NonNull
        @Override
        public Map<String, List<String>> getResponseHeaders() {
            return activeDelegate != null ? activeDelegate.getResponseHeaders() : Collections.emptyMap();
        }

        @Override
        public void close() throws IOException {
            if (activeDelegate != null) {
                try {
                    activeDelegate.close();
                } finally {
                    activeDelegate = null;
                }
            }
        }
    }

    private class StreamUrlResolver implements ResolvingDataSource.Resolver {
        @NonNull
        @Override
        public DataSpec resolveDataSpec(@NonNull DataSpec dataSpec) throws IOException {
            Uri uri = dataSpec.uri;
            if (uri == null || !CUSTOM_SCHEME.equals(uri.getScheme())) {
                return dataSpec;
            }

            String cacheKey = uri.getLastPathSegment();
            if (cacheKey == null || cacheKey.isEmpty()) {
                throw new IOException("Missing stream cacheKey");
            }

            StreamDetails resolution = getOrResolveStreamInternal(cacheKey, false, 0);
            if (resolution == null || !isPlayableHttpUrl(resolution.url)) {
                throw new IOException("Unable to resolve stream URL for: " + cacheKey);
            }

            return dataSpec.buildUpon()
                    .setUri(Uri.parse(resolution.url))
                    .setKey(cacheKey)
                    .setHttpRequestHeaders(buildYoutubeHeaders(dataSpec.httpRequestHeaders, resolution.userAgent))
                    .build();
        }
    }

    private class AutoRefreshingDataSource implements DataSource {
        private final DataSource delegate;
        private Uri lastResolvedUri;

        AutoRefreshingDataSource(DataSource delegate) {
            this.delegate = delegate;
        }

        @Override
        public void addTransferListener(@NonNull TransferListener transferListener) {
            delegate.addTransferListener(transferListener);
        }

        @Override
        public long open(@NonNull DataSpec dataSpec) throws IOException {
            String cacheKey = dataSpec.key;
            long expectedLength = getExpectedCacheLength(cacheKey);
            try {
                long len = delegate.open(dataSpec);
                verifyTotalLengthCompatibility(cacheKey, expectedLength, dataSpec.position);
                lastResolvedUri = delegate.getUri();
                return len;
            } catch (HttpDataSource.InvalidResponseCodeException e) {
                if (e.responseCode == 416 && cacheKey != null && !cacheKey.isEmpty()) {
                    safeCloseDelegate();
                    throw new ContentLengthMismatchException("HTTP 416 range mismatch for: " + cacheKey, e);
                }

                if ((e.responseCode == 403 || e.responseCode == 410)
                        && cacheKey != null
                        && !cacheKey.isEmpty()
                        && !cacheKey.startsWith("direct_")) {
                    safeCloseDelegate();

                    resolvedUrlCache.remove(cacheKey);
                    keyToSeededStreamMap.remove(cacheKey);

                    StreamDetails refreshed = getOrResolveStreamInternal(cacheKey, true, e.responseCode);
                    if (refreshed != null && isPlayableHttpUrl(refreshed.url)) {
                        DataSpec retrySpec = dataSpec.buildUpon()
                                .setUri(Uri.parse(refreshed.url))
                                .setHttpRequestHeaders(buildYoutubeHeaders(dataSpec.httpRequestHeaders, refreshed.userAgent))
                                .build();

                        long len = delegate.open(retrySpec);
                        verifyTotalLengthCompatibility(cacheKey, expectedLength, dataSpec.position);
                        lastResolvedUri = delegate.getUri();
                        return len;
                    }
                }
                throw e;
            }
        }

        private long getExpectedCacheLength(@Nullable String cacheKey) {
            if (cacheKey == null || cacheKey.isEmpty()) return C.LENGTH_UNSET;
            SimpleCache cache = getSharedCache(appContext);
            return cache != null ? getKnownContentLength(cache, cacheKey) : C.LENGTH_UNSET;
        }

        private void verifyTotalLengthCompatibility(@Nullable String cacheKey, long expectedLength, long requestPosition) throws IOException {
            if (cacheKey == null || cacheKey.isEmpty() || expectedLength <= 0L) return;
            long actualTotal = extractTotalLengthFromHeaders(delegate.getResponseHeaders(), requestPosition);
            if (actualTotal > 0L && actualTotal != expectedLength) {
                safeCloseDelegate();
                throw new ContentLengthMismatchException(
                        "Stream length changed for " + cacheKey + " (expected=" + expectedLength + ", actual=" + actualTotal + ")"
                );
            }
        }

        private void safeCloseDelegate() {
            try {
                delegate.close();
            } catch (Exception ignored) {}
        }

        @Override
        public int read(@NonNull byte[] buffer, int offset, int length) throws IOException {
            return delegate.read(buffer, offset, length);
        }

        @Nullable
        @Override
        public Uri getUri() {
            Uri uri = delegate.getUri();
            return uri != null ? uri : lastResolvedUri;
        }

        @NonNull
        @Override
        public Map<String, List<String>> getResponseHeaders() {
            return delegate.getResponseHeaders();
        }

        @Override
        public void close() throws IOException {
            delegate.close();
        }
    }

    @Nullable
    private StreamDetails getOrResolveStreamInternal(String cacheKey, boolean forceRefresh, int httpErrorCode) {
        if (!forceRefresh && httpErrorCode <= 0) {
            StreamDetails cached = resolvedUrlCache.get(cacheKey);
            if (cached != null) {
                if (!cached.isExpired() && !OnlineMusicManager.isStreamUrlExpired(cached.url)) {
                    return cached;
                }
                resolvedUrlCache.remove(cacheKey);
            }
        }

        StreamDetails seeded = keyToSeededStreamMap.get(cacheKey);
        String rawUrl = seeded != null ? seeded.url : null;
        if (cacheKey.startsWith("direct_")) {
            if (isPlayableHttpUrl(rawUrl) && !OnlineMusicManager.isStreamUrlExpired(rawUrl)) {
                resolvedUrlCache.put(cacheKey, seeded);
                return seeded;
            }
            return null;
        }

        if (!forceRefresh && httpErrorCode <= 0) {
            if (isPlayableHttpUrl(rawUrl) && !OnlineMusicManager.isStreamUrlExpired(rawUrl)) {
                StreamDetails promoted = new StreamDetails(seeded.url, seeded.userAgent, seeded.durationMs);
                resolvedUrlCache.put(cacheKey, promoted);
                return promoted;
            } else if (rawUrl != null && OnlineMusicManager.isStreamUrlExpired(rawUrl)) {
                keyToSeededStreamMap.remove(cacheKey);
            }
        }

        String latchKey = (httpErrorCode > 0)
                ? (cacheKey + "#err_" + httpErrorCode)
                : (forceRefresh ? (cacheKey + "#refresh") : cacheKey);

        CountDownLatch existingLatch = inFlightLatches.get(latchKey);
        if (existingLatch != null) {
            awaitLatchQuietly(existingLatch);
            StreamDetails shared = inFlightResults.get(latchKey);
            return shared != null ? shared : resolvedUrlCache.get(cacheKey);
        }

        CountDownLatch newLatch = new CountDownLatch(1);
        CountDownLatch previous = inFlightLatches.putIfAbsent(latchKey, newLatch);
        if (previous != null) {
            awaitLatchQuietly(previous);
            StreamDetails shared = inFlightResults.get(latchKey);
            return shared != null ? shared : resolvedUrlCache.get(cacheKey);
        }

        try {
            String baseVideoId = extractBaseVideoId(cacheKey);
            StreamDetails resolved = awaitStreamResolution(callback -> {
                if (httpErrorCode > 0) {
                    onlineMusicManager.handlePlaybackHttpError(baseVideoId, httpErrorCode, callback);
                } else if (forceRefresh) {
                    onlineMusicManager.refreshStreamDetails(baseVideoId, callback);
                } else {
                    onlineMusicManager.extractStreamDetails(baseVideoId, callback);
                }
            });
            if (resolved != null && isPlayableHttpUrl(resolved.url)) {
                resolvedUrlCache.put(cacheKey, resolved);
                keyToSeededStreamMap.put(cacheKey, resolved);
                inFlightResults.put(latchKey, resolved);
            }
            return resolved;
        } finally {
            newLatch.countDown();
            inFlightLatches.remove(latchKey);
            inFlightResults.remove(latchKey);
        }
    }

    private static void awaitLatchQuietly(CountDownLatch latch) {
        try {
            latch.await(RESOLVE_TIMEOUT_SEC, TimeUnit.SECONDS);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    @Nullable
    private StreamDetails awaitStreamResolution(Consumer<OnlineMusicManager.OnStreamDetailsListener> requestStarter) {
        CountDownLatch latch = new CountDownLatch(1);
        AtomicReference<StreamDetails> resultRef = new AtomicReference<>();

        try {
            requestStarter.accept(new OnlineMusicManager.OnStreamDetailsListener() {
                @Override
                public void onStreamReady(String streamUrl, String userAgent, String title, long durationSeconds) {
                    if (isPlayableHttpUrl(streamUrl)) {
                        resultRef.set(new StreamDetails(streamUrl, userAgent, Math.max(0L, durationSeconds) * 1000L));
                    }
                    latch.countDown();
                }

                @Override
                public void onError(String error) {
                    latch.countDown();
                }
            });
            awaitLatchQuietly(latch);
        } catch (Exception ignored) {}

        return resultRef.get();
    }

    public void release() {
        cancelActivePrewarm();
        if (this == sharedInstance) {
            return;
        }
        try {
            if (!prewarmExecutor.isShutdown()) {
                prewarmExecutor.shutdownNow();
            }
        } catch (Exception ignored) {}
    }
}
