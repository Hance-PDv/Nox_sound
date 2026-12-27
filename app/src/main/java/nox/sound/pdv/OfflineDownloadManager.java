package nox.sound.pdv;

import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.net.Uri;
import android.os.Handler;
import android.os.Looper;

import androidx.annotation.Nullable;

import com.bumptech.glide.Glide;
import com.bumptech.glide.load.engine.DiskCacheStrategy;
import com.bumptech.glide.request.FutureTarget;
import com.tencent.mmkv.MMKV;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.BufferedInputStream;
import java.io.BufferedOutputStream;
import java.io.Closeable;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.ThreadFactory;
import java.util.concurrent.TimeUnit;

import javax.crypto.Cipher;
import javax.crypto.CipherInputStream;
import javax.crypto.CipherOutputStream;
import javax.crypto.spec.IvParameterSpec;
import javax.crypto.spec.SecretKeySpec;

import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.Response;
import okhttp3.ResponseBody;

public class OfflineDownloadManager {

    private static final String DOWNLOADS_DIR_NAME = "offline_downloads";
    private static final String LEGACY_INDEX_FILE_NAME = "downloads_index.json";
    private static final String KEY_DOWNLOADS_INDEX = "offline_downloads_index_json";
    private static final String ACTION_DOWNLOADS_UPDATED = "MFLOW_OFFLINE_DOWNLOADS_UPDATED";

    private static final int IO_BUFFER_BYTES = OnlinePlaybackHelper.IO_BUFFER_BYTES;
    private static final long CHUNK_BYTES = 2L * 1024L * 1024L;
    private static final long MIN_PARTIAL_CACHE_SEED_BYTES = 256L * 1024L;
    private static final int DOWNLOAD_CONCURRENCY = 3;
    private static final int COVER_CONCURRENCY = 2;

    private static final int MAX_DOWNLOAD_RETRIES = 4;
    private static final int MAX_FULL_RESETS = 2;
    private static final int MAX_AUTH_REFRESHES = 2;
    private static final int MAX_RESUME_STALLS = 6;
    private static final int MAX_TOTAL_HTTP_REQUESTS = 512;
    private static final long GLIDE_CACHE_TOTAL_BUDGET_MS = 1200L;
    private static final long GLIDE_CACHE_PER_URL_MS = 600L;
    private static final long GLIDE_REMOTE_TIMEOUT_SEC = 8L;

    private static final long MIN_SHORT_AUDIO_BYTES = 16L * 1024L;
    private static final long MIN_LEGACY_UNKNOWN_DURATION_BYTES = 4096L;
    private static final long MIN_UNKNOWN_DURATION_BYTES = 512L * 1024L;
    private static final long MIN_NEW_BYTES_PER_SECOND = 5500L;
    private static final long MIN_LEGACY_BYTES_PER_SECOND = 4500L;
    private static final long MAX_BACKUP_META_BYTES = 25L * 1024L * 1024L;
    private static final long MAX_BACKUP_AUDIO_BYTES = 600L * 1024L * 1024L;
    private static final long MAX_BACKUP_COVER_BYTES = 30L * 1024L * 1024L;

    public static final String VAULT_FILE_EXTENSION = ".noxbak";
    private static final byte[] VAULT_MAGIC = "NOX_VAULT_V1".getBytes(StandardCharsets.UTF_8);
    private static final byte[] VAULT_INNER_CHECK = "NOX_HEADER_OK".getBytes(StandardCharsets.UTF_8);
    private static final int VAULT_END_MARKER = 0x4E4F5821;
    private static final String VAULT_SECRET_SEED = "NoxSound#HancePDv@OfflineVault2026";

    private static final ExecutorService DOWNLOAD_EXECUTOR =
            Executors.newFixedThreadPool(DOWNLOAD_CONCURRENCY, createDaemonFactory("nox-offline-dl"));
    private static final ExecutorService COVER_EXECUTOR =
            Executors.newFixedThreadPool(COVER_CONCURRENCY, createDaemonFactory("nox-offline-cover"));
    private static final ExecutorService VAULT_EXECUTOR =
            Executors.newSingleThreadExecutor(createDaemonFactory("nox-offline-vault"));
    private static final Handler MAIN_HANDLER = new Handler(Looper.getMainLooper());
    private static final Object INDEX_LOCK = new Object();
    private static final Set<String> ACTIVE_IDS = ConcurrentHashMap.newKeySet();

    public interface SaveCallback {
        void onComplete(boolean fromCache, String localAudioPath);
        void onError(String message);
    }

    public interface VaultProgressCallback {
        void onProgress(int current, int total, String trackTitle);
        void onComplete(int processedCount, int skippedCount);
        void onError(String message);
    }

    private static final class NonRetryableDownloadException extends IOException {
        NonRetryableDownloadException(String message) {
            super(message);
        }
    }

    private static final class StreamDownloadResult {
        final long expectedExactBytes;
        final boolean usedSeededCache;

        StreamDownloadResult(long expectedExactBytes, boolean usedSeededCache) {
            this.expectedExactBytes = expectedExactBytes;
            this.usedSeededCache = usedSeededCache;
        }
    }

    private static final class DownloadState {
        String url;
        String userAgent;
        long startByte;
        long knownTotal;
        boolean seededPendingVerify;
        boolean usedSeededCache;
        int ioRetries;
        int fullResets;
        int authRefreshes;
        int resumeStalls;
        int totalRequests;

        DownloadState(String url, String userAgent, @Nullable OnlinePlaybackHelper.CachedExport seed) {
            this.url = url;
            this.userAgent = (userAgent != null && !userAgent.trim().isEmpty())
                    ? userAgent.trim()
                    : OnlineMusicManager.DEFAULT_USER_AGENT;
            if (seed != null && seed.exportedBytes > 0L && seed.totalBytes > 0L) {
                this.startByte = seed.exportedBytes;
                this.knownTotal = seed.totalBytes;
                this.seededPendingVerify = true;
                this.usedSeededCache = true;
            } else {
                this.startByte = 0L;
                this.knownTotal = -1L;
            }
        }

        void reset(File outFile, String reason) throws NonRetryableDownloadException {
            if (fullResets >= MAX_FULL_RESETS) {
                throw new NonRetryableDownloadException(reason);
            }
            fullResets++;
            startByte = 0L;
            knownTotal = -1L;
            seededPendingVerify = false;
            usedSeededCache = false;
            OnlinePlaybackHelper.deleteQuietly(outFile);
        }

        boolean applyResolved(@Nullable OnlinePlaybackHelper.StreamDetails refreshed, long[] durationMsHolder) {
            if (refreshed == null || !OnlinePlaybackHelper.isPlayableHttpUrl(refreshed.url)) {
                return false;
            }
            this.url = refreshed.url;
            this.userAgent = refreshed.userAgent;
            if (refreshed.durationMs > 0L && durationMsHolder[0] <= 0L) {
                durationMsHolder[0] = refreshed.durationMs;
            }
            return true;
        }
    }

    private static ThreadFactory createDaemonFactory(final String name) {
        return r -> {
            Thread t = new Thread(r, name);
            t.setDaemon(true);
            return t;
        };
    }

    public static File getDownloadsDir(Context context) {
        File dir = new File(context.getApplicationContext().getFilesDir(), DOWNLOADS_DIR_NAME);
        if (!dir.exists()) {
            dir.mkdirs();
        }
        return dir;
    }

    public static boolean isDownloading(String videoId) {
        return videoId != null && !videoId.trim().isEmpty() && ACTIVE_IDS.contains(videoId.trim());
    }

    public static boolean isDownloaded(Context context, String videoId) {
        return !getDownloadedFilePath(context, videoId).isEmpty();
    }

    public static String getDownloadedFilePath(Context context, String videoId) {
        if (context == null || videoId == null || videoId.trim().isEmpty()) return "";
        String cleanId = videoId.trim();
        synchronized (INDEX_LOCK) {
            try {
                JSONArray arr = readIndexArray(context);
                for (int i = 0; i < arr.length(); i++) {
                    JSONObject obj = arr.optJSONObject(i);
                    if (obj != null && cleanId.equals(obj.optString("videoId", "").trim())) {
                        String path = getValidEntryAudioPath(obj);
                        if (!path.isEmpty()) {
                            return path;
                        }
                    }
                }
            } catch (Exception ignored) {}
        }
        return "";
    }

    public static void saveTrackOffline(
            final Context context,
            final HashMap<String, Object> songMap,
            final Bitmap playerCoverSnapshot,
            final SaveCallback callback
    ) {
        if (context == null || songMap == null) {
            notifyError(callback, "Invalid track");
            return;
        }

        final Context appCtx = context.getApplicationContext();
        final HashMap<String, Object> workMap = new HashMap<>(songMap);
        final String initialVideoId = extractVideoId(workMap);
        if (!initialVideoId.isEmpty() && !ACTIVE_IDS.add(initialVideoId)) {
            return;
        }

        final Bitmap safeSnapshot = cloneBitmapSafely(playerCoverSnapshot);
        boolean scheduled = false;

        try {
            DOWNLOAD_EXECUTOR.execute(() -> {
                String activeId = initialVideoId;
                boolean ownsActiveId = !initialVideoId.isEmpty();
                File tempAudio = null;
                boolean completed = false;
                try {
                    try {
                        OnlineMusicManager.enrichSongFromCache(workMap);
                    } catch (Exception ignored) {}

                    if (activeId.isEmpty()) {
                        activeId = extractVideoId(workMap);
                        if (activeId.isEmpty()) {
                            notifyError(callback, "Track cannot be saved offline");
                            return;
                        }
                        if (!ACTIVE_IDS.add(activeId)) {
                            return;
                        }
                        ownsActiveId = true;
                    }

                    String existingLocal = getDownloadedFilePath(appCtx, activeId);
                    if (!existingLocal.isEmpty()) {
                        completed = true;
                        notifyComplete(callback, true, existingLocal);
                        return;
                    }

                    final String videoId = activeId;
                    final String title = getStr(workMap, "title", "Unknown Track");
                    final String artist = getStr(workMap, "artist", "Unknown Artist");
                    final long[] durationMsHolder = new long[]{OnlinePlaybackHelper.parseLongSafe(workMap.get("duration"))};
                    String resolvedStreamUrl = getDirectHttpStream(workMap);
                    String resolvedUserAgent = getStr(workMap, "user_agent", OnlineMusicManager.DEFAULT_USER_AGENT);
                    final ArrayList<String> candidateArtUrls = collectArtworkUrls(workMap, videoId);
                    final String primaryRemoteArt = candidateArtUrls.isEmpty() ? "" : candidateArtUrls.get(0);

                    File downloadsDir = getDownloadsDir(appCtx);
                    String safeId = sanitizeId(videoId);
                    tempAudio = new File(appCtx.getCacheDir(), "offline_stage_" + safeId + "_" + System.nanoTime() + ".tmp");
                    File finalCoverFile = new File(downloadsDir, safeId + ".jpg");

                    OnlinePlaybackHelper playbackHelper = OnlinePlaybackHelper.getSharedInstance(appCtx);
                    boolean audioStaged = false;
                    boolean usedAnyCache = false;
                    File usedDirectCachedFile = null;

                    // 1. النقل الفوري من كاش الملفات في OnlineMusicManager
                    File directCached = OnlineMusicManager.getValidCachedAudioFile(videoId, durationMsHolder[0]);
                    if (stageLocalFile(directCached, tempAudio, durationMsHolder[0])) {
                        audioStaged = true;
                        usedAnyCache = true;
                        usedDirectCachedFile = directCached;
                    }

                    // 2. تصدير الكاش الكامل أو البداية المتتابعة عبر OnlinePlaybackHelper
                    OnlinePlaybackHelper.CachedExport cacheExport = null;
                    if (!audioStaged) {
                        cacheExport = playbackHelper.exportCachedForDownload(videoId, tempAudio, MIN_PARTIAL_CACHE_SEED_BYTES);
                        if (cacheExport != null && cacheExport.complete) {
                            if (isValidAudioFile(tempAudio, durationMsHolder[0], cacheExport.totalBytes, false)) {
                                audioStaged = true;
                                usedAnyCache = true;
                            } else {
                                OnlinePlaybackHelper.deleteQuietly(tempAudio);
                                cacheExport = null;
                            }
                        }
                    }

                    // 3. التحميل المباشر المجزّأ (2MB Range) مع إكمال البداية المتتابعة إن توافقت
                    if (!audioStaged) {
                        if (needsStreamResolution(resolvedStreamUrl)) {
                            OnlinePlaybackHelper.StreamDetails res = playbackHelper.resolveStreamSync(videoId, false, 0);
                            if (res != null) {
                                resolvedStreamUrl = res.url;
                                resolvedUserAgent = res.userAgent;
                                if (res.durationMs > 0L && durationMsHolder[0] <= 0L) {
                                    durationMsHolder[0] = res.durationMs;
                                }
                            }
                        }

                        if (resolvedStreamUrl.isEmpty()) {
                            throw new IOException("Unable to resolve audio stream");
                        }

                        if (!OnlinePlaybackHelper.isHttpUrl(resolvedStreamUrl)) {
                            OnlinePlaybackHelper.deleteQuietly(tempAudio);
                            File localResolved = new File(resolvedStreamUrl);
                            if (stageLocalFile(localResolved, tempAudio, durationMsHolder[0])) {
                                audioStaged = true;
                                usedAnyCache = true;
                                usedDirectCachedFile = localResolved;
                            }
                        } else {
                            if (cacheExport != null && !playbackHelper.isUrlCompatibleWithCache(cacheExport.cacheKey, resolvedStreamUrl)) {
                                OnlinePlaybackHelper.deleteQuietly(tempAudio);
                                cacheExport = null;
                            }

                            StreamDownloadResult dlResult = downloadStreamToFile(
                                    playbackHelper,
                                    videoId,
                                    resolvedStreamUrl,
                                    resolvedUserAgent,
                                    tempAudio,
                                    cacheExport,
                                    durationMsHolder
                            );
                            if (isValidAudioFile(tempAudio, durationMsHolder[0], dlResult.expectedExactBytes, false)) {
                                audioStaged = true;
                                usedAnyCache = dlResult.usedSeededCache;
                            } else {
                                OnlinePlaybackHelper.deleteQuietly(tempAudio);
                                throw new IOException("Downloaded audio appears incomplete or corrupted");
                            }
                        }
                    }

                    if (!audioStaged || !isValidAudioFile(tempAudio, durationMsHolder[0], 0L, false)) {
                        OnlinePlaybackHelper.deleteQuietly(tempAudio);
                        throw new IOException("Audio transfer failed");
                    }

                    String audioExt = detectAudioExtension(tempAudio, usedDirectCachedFile, resolvedStreamUrl);
                    File finalAudioFile = new File(downloadsDir, safeId + "." + audioExt);
                    moveFileSafely(tempAudio, finalAudioFile);
                    tempAudio = null;

                    long committedSize = finalAudioFile.length();
                    if (!isValidAudioFile(finalAudioFile, durationMsHolder[0], committedSize, true)) {
                        OnlinePlaybackHelper.deleteQuietly(finalAudioFile);
                        throw new IOException("Audio commit failed");
                    }

                    deleteOldAudioVariants(downloadsDir, safeId, finalAudioFile);

                    // 4. حفظ الغلاف محلياً فوراً (كاش Glide ثم لقطة المشغل) وإشعار المستخدم قبل أي جلب شبكي
                    String localCoverPath = extractLocalCoverFast(appCtx, safeSnapshot, candidateArtUrls, finalCoverFile);

                    upsertIndexEntry(
                            appCtx,
                            videoId,
                            title,
                            artist,
                            finalAudioFile.getAbsolutePath(),
                            localCoverPath,
                            primaryRemoteArt,
                            durationMsHolder[0],
                            committedSize
                    );

                    cleanupStreamCacheForTrack(appCtx, playbackHelper, videoId, usedDirectCachedFile);

                    completed = true;
                    notifyComplete(callback, usedAnyCache, finalAudioFile.getAbsolutePath());

                    if (localCoverPath.isEmpty() && !candidateArtUrls.isEmpty()) {
                        scheduleRemoteCoverFetch(appCtx, videoId, candidateArtUrls, finalCoverFile);
                    }
                } catch (final Throwable t) {
                    if (!completed) {
                        notifyError(callback, extractErrorMessage(t, "Save failed"));
                    }
                } finally {
                    if (ownsActiveId) {
                        ACTIVE_IDS.remove(activeId);
                    }
                    recycleQuietly(safeSnapshot);
                    OnlinePlaybackHelper.deleteQuietly(tempAudio);
                }
            });
            scheduled = true;
        } catch (RuntimeException e) {
            notifyError(callback, "Download service unavailable");
        } finally {
            if (!scheduled) {
                if (!initialVideoId.isEmpty()) {
                    ACTIVE_IDS.remove(initialVideoId);
                }
                recycleQuietly(safeSnapshot);
            }
        }
    }

    // ==================== تصدير واستيراد الخزنة المشفّرة (.noxbak) ====================

    public static void exportOfflineVault(
            final Context context,
            final OutputStream rawOut,
            final VaultProgressCallback callback
    ) {
        exportSelectedVault(context, null, rawOut, callback);
    }

    public static void exportSelectedVault(
            final Context context,
            @Nullable final List<HashMap<String, Object>> selectedTracks,
            final OutputStream rawOut,
            final VaultProgressCallback callback
    ) {
        if (context == null || rawOut == null) {
            closeQuietly(rawOut);
            notifyVaultError(callback, "Invalid output destination");
            return;
        }
        if (selectedTracks != null && selectedTracks.isEmpty()) {
            closeQuietly(rawOut);
            notifyVaultError(callback, "No offline tracks selected to export");
            return;
        }

        final Context appCtx = context.getApplicationContext();
        final ArrayList<HashMap<String, Object>> requestedCopy =
                selectedTracks != null ? new ArrayList<>(selectedTracks) : null;

        try {
            VAULT_EXECUTOR.execute(() -> {
                try {
                    final JSONArray validEntries = new JSONArray();
                    final ArrayList<File> audioFiles = new ArrayList<>();
                    final ArrayList<File> coverFiles = new ArrayList<>();

                    synchronized (INDEX_LOCK) {
                        File downloadsDir = getDownloadsDir(appCtx);
                        JSONArray arr = readIndexArray(appCtx);
                        for (JSONObject obj : collectExportCandidates(arr, requestedCopy)) {
                            String vId = obj.optString("videoId", "").trim();
                            String audioPath = getValidEntryAudioPath(obj);
                            if (vId.isEmpty() || audioPath.isEmpty()) continue;

                            File audioFile = new File(audioPath);
                            File coverFile = resolveExistingCoverFile(downloadsDir, vId, obj.optString("artwork", "").trim());

                            JSONObject meta = new JSONObject();
                            meta.put("videoId", vId);
                            meta.put("title", obj.optString("title", "Unknown Track"));
                            meta.put("artist", obj.optString("artist", "Unknown Artist"));
                            meta.put("remote_artwork", obj.optString("remote_artwork", ""));
                            meta.put("duration", Math.max(0L, obj.optLong("duration", 0L)));
                            meta.put("saved_at", obj.optLong("saved_at", System.currentTimeMillis()));
                            meta.put("audio_ext", extractFileExtension(audioFile, "m4a"));
                            meta.put("audio_size", audioFile.length());
                            meta.put("cover_size", coverFile != null ? coverFile.length() : 0L);

                            validEntries.put(meta);
                            audioFiles.add(audioFile);
                            coverFiles.add(coverFile);
                        }
                    }

                    int total = validEntries.length();
                    if (total == 0) {
                        closeQuietly(rawOut);
                        notifyVaultError(callback, "No offline tracks available to export");
                        return;
                    }

                    byte[] iv = new byte[16];
                    new SecureRandom().nextBytes(iv);
                    Cipher cipher = buildVaultCipher(Cipher.ENCRYPT_MODE, iv);

                    try (BufferedOutputStream baseOut = new BufferedOutputStream(rawOut, IO_BUFFER_BYTES)) {
                        baseOut.write(VAULT_MAGIC);
                        baseOut.write(iv);
                        baseOut.flush();

                        try (CipherOutputStream cipherOut = new CipherOutputStream(baseOut, cipher);
                             DataOutputStream dos = new DataOutputStream(new BufferedOutputStream(cipherOut, IO_BUFFER_BYTES))) {

                            dos.write(VAULT_INNER_CHECK);
                            byte[] metaBytes = validEntries.toString().getBytes(StandardCharsets.UTF_8);
                            dos.writeInt(metaBytes.length);
                            dos.write(metaBytes);

                            byte[] buffer = new byte[IO_BUFFER_BYTES];
                            for (int i = 0; i < total; i++) {
                                JSONObject meta = validEntries.getJSONObject(i);
                                notifyVaultProgress(callback, i + 1, total, meta.optString("title", "Track"));

                                long expectedAudioSize = meta.getLong("audio_size");
                                dos.writeLong(expectedAudioSize);
                                streamFileToDataOutStrict(audioFiles.get(i), dos, expectedAudioSize, buffer);

                                File cf = coverFiles.get(i);
                                long expectedCoverSize = meta.getLong("cover_size");
                                dos.writeLong(expectedCoverSize);
                                if (cf != null && expectedCoverSize > 0L) {
                                    streamFileToDataOutStrict(cf, dos, expectedCoverSize, buffer);
                                }
                            }

                            dos.writeInt(VAULT_END_MARKER);
                            dos.flush();
                        }
                    }

                    notifyVaultComplete(callback, total, 0);
                } catch (final Throwable t) {
                    closeQuietly(rawOut);
                    notifyVaultError(callback, extractErrorMessage(t, "Export failed"));
                }
            });
        } catch (RuntimeException ignored) {
            closeQuietly(rawOut);
            notifyVaultError(callback, "Export service unavailable");
        }
    }

    public static void importOfflineVault(
            final Context context,
            final InputStream rawIn,
            final VaultProgressCallback callback
    ) {
        if (context == null || rawIn == null) {
            closeQuietly(rawIn);
            notifyVaultError(callback, "Invalid backup file");
            return;
        }
        final Context appCtx = context.getApplicationContext();

        try {
            VAULT_EXECUTOR.execute(() -> {
                File stagingAudio = null;
                File stagingCover = null;
                try (BufferedInputStream baseIn = new BufferedInputStream(rawIn, IO_BUFFER_BYTES)) {
                    byte[] magic = new byte[VAULT_MAGIC.length];
                    readFullyBytes(baseIn, magic);
                    if (!Arrays.equals(magic, VAULT_MAGIC)) {
                        throw new IOException("Unsupported or invalid .noxbak file");
                    }

                    byte[] iv = new byte[16];
                    readFullyBytes(baseIn, iv);
                    Cipher cipher = buildVaultCipher(Cipher.DECRYPT_MODE, iv);

                    int restoredCount = 0;
                    int skippedCount = 0;
                    ArrayList<JSONObject> newlyImportedEntries = new ArrayList<>();
                    Set<String> existingIds = loadValidDownloadedIds(appCtx);

                    try (CipherInputStream cipherIn = new CipherInputStream(baseIn, cipher);
                         DataInputStream dis = new DataInputStream(new BufferedInputStream(cipherIn, IO_BUFFER_BYTES))) {

                        byte[] innerCheck = new byte[VAULT_INNER_CHECK.length];
                        dis.readFully(innerCheck);
                        if (!Arrays.equals(innerCheck, VAULT_INNER_CHECK)) {
                            throw new IOException("Backup integrity verification failed");
                        }

                        int metaLen = dis.readInt();
                        if (metaLen <= 0 || metaLen > MAX_BACKUP_META_BYTES) {
                            throw new IOException("Corrupted backup metadata");
                        }
                        byte[] metaBytes = new byte[metaLen];
                        dis.readFully(metaBytes);
                        JSONArray metaArray = new JSONArray(new String(metaBytes, StandardCharsets.UTF_8));

                        int total = metaArray.length();
                        if (total <= 0) {
                            throw new IOException("Backup archive is empty");
                        }

                        File downloadsDir = getDownloadsDir(appCtx);
                        byte[] buffer = new byte[IO_BUFFER_BYTES];

                        for (int i = 0; i < total; i++) {
                            JSONObject meta = metaArray.optJSONObject(i);
                            if (meta == null) continue;

                            String videoId = meta.optString("videoId", "").trim();
                            String title = meta.optString("title", "Unknown Track");
                            String artist = meta.optString("artist", "Unknown Artist");
                            String remoteArtwork = meta.optString("remote_artwork", "");
                            long durationMs = Math.max(0L, meta.optLong("duration", 0L));
                            long savedAt = meta.optLong("saved_at", System.currentTimeMillis());
                            String ext = meta.optString("audio_ext", "m4a").replaceAll("[^a-zA-Z0-9]", "").toLowerCase(Locale.US);
                            if (ext.isEmpty()) ext = "m4a";

                            notifyVaultProgress(callback, i + 1, total, title);

                            long audioSize = dis.readLong();
                            if (audioSize < 0L || audioSize > MAX_BACKUP_AUDIO_BYTES) {
                                throw new IOException("Invalid audio payload in backup");
                            }

                            boolean alreadyPresent = !videoId.isEmpty() && existingIds.contains(videoId);
                            if (alreadyPresent || videoId.isEmpty() || audioSize < 1024L) {
                                skipStreamBytes(dis, audioSize, buffer);
                                long coverSize = dis.readLong();
                                if (coverSize < 0L || coverSize > MAX_BACKUP_COVER_BYTES) {
                                    throw new IOException("Invalid cover payload in backup");
                                }
                                if (coverSize > 0L) {
                                    skipStreamBytes(dis, coverSize, buffer);
                                }
                                if (alreadyPresent) skippedCount++;
                                continue;
                            }

                            String safeId = sanitizeId(videoId);
                            stagingAudio = new File(appCtx.getCacheDir(), "vault_imp_a_" + System.nanoTime() + ".tmp");
                            streamDataInToFile(dis, stagingAudio, audioSize, buffer);

                            long coverSize = dis.readLong();
                            if (coverSize < 0L || coverSize > MAX_BACKUP_COVER_BYTES) {
                                throw new IOException("Invalid cover payload in backup");
                            }
                            if (coverSize > 0L) {
                                stagingCover = new File(appCtx.getCacheDir(), "vault_imp_c_" + System.nanoTime() + ".tmp");
                                streamDataInToFile(dis, stagingCover, coverSize, buffer);
                            }

                            if (!isValidFile(stagingAudio, 1024L) || !hasValidAudioHeader(stagingAudio)) {
                                OnlinePlaybackHelper.deleteQuietly(stagingAudio);
                                stagingAudio = null;
                                OnlinePlaybackHelper.deleteQuietly(stagingCover);
                                stagingCover = null;
                                skippedCount++;
                                continue;
                            }

                            File destAudio = new File(downloadsDir, safeId + "." + ext);
                            moveFileSafely(stagingAudio, destAudio);
                            stagingAudio = null;
                            deleteOldAudioVariants(downloadsDir, safeId, destAudio);

                            String finalCoverPath = "";
                            if (stagingCover != null && isValidFile(stagingCover, 256L)) {
                                File destCover = new File(downloadsDir, safeId + ".jpg");
                                moveFileSafely(stagingCover, destCover);
                                finalCoverPath = destCover.getAbsolutePath();
                            }
                            OnlinePlaybackHelper.deleteQuietly(stagingCover);
                            stagingCover = null;

                            if (isValidFile(destAudio, 1024L) && destAudio.length() == audioSize) {
                                newlyImportedEntries.add(buildIndexEntry(
                                        videoId,
                                        title,
                                        artist,
                                        destAudio.getAbsolutePath(),
                                        finalCoverPath,
                                        remoteArtwork,
                                        durationMs,
                                        destAudio.length(),
                                        savedAt
                                ));
                                existingIds.add(videoId);
                                restoredCount++;
                            } else {
                                OnlinePlaybackHelper.deleteQuietly(destAudio);
                            }
                        }

                        int endMarker = dis.readInt();
                        if (endMarker != VAULT_END_MARKER) {
                            throw new IOException("Backup file appears incomplete");
                        }
                    }

                    if (!newlyImportedEntries.isEmpty()) {
                        mergeIndexEntries(appCtx, newlyImportedEntries);
                        sendDownloadsUpdatedBroadcast(appCtx);
                    }

                    notifyVaultComplete(callback, restoredCount, skippedCount);
                } catch (final Throwable t) {
                    notifyVaultError(callback, extractErrorMessage(t, "Restore failed"));
                } finally {
                    OnlinePlaybackHelper.deleteQuietly(stagingAudio);
                    OnlinePlaybackHelper.deleteQuietly(stagingCover);
                }
            });
        } catch (RuntimeException ignored) {
            closeQuietly(rawIn);
            notifyVaultError(callback, "Restore service unavailable");
        }
    }

    static Set<String> loadValidDownloadedIds(Context context) {
        Set<String> ids = new HashSet<>();
        synchronized (INDEX_LOCK) {
            JSONArray arr = readIndexArray(context);
            for (int i = 0; i < arr.length(); i++) {
                JSONObject obj = arr.optJSONObject(i);
                if (obj == null) continue;
                String vId = obj.optString("videoId", "").trim();
                if (!vId.isEmpty() && !getValidEntryAudioPath(obj).isEmpty()) {
                    ids.add(vId);
                }
            }
        }
        return ids;
    }

    private static ArrayList<JSONObject> collectExportCandidates(
            JSONArray indexArr,
            @Nullable List<HashMap<String, Object>> requestedCopy
    ) {
        ArrayList<JSONObject> ordered = new ArrayList<>();
        if (requestedCopy == null) {
            for (int i = 0; i < indexArr.length(); i++) {
                JSONObject obj = indexArr.optJSONObject(i);
                if (obj != null) ordered.add(obj);
            }
            return ordered;
        }

        HashMap<String, JSONObject> byId = new HashMap<>();
        for (int i = 0; i < indexArr.length(); i++) {
            JSONObject obj = indexArr.optJSONObject(i);
            if (obj == null) continue;
            String vId = obj.optString("videoId", "").trim();
            if (!vId.isEmpty()) byId.put(vId, obj);
        }

        HashSet<String> addedIds = new HashSet<>();
        for (HashMap<String, Object> item : requestedCopy) {
            if (item == null) continue;
            String id = extractVideoId(item);
            if (!id.isEmpty() && addedIds.add(id)) {
                JSONObject found = byId.get(id);
                if (found != null) ordered.add(found);
            }
        }
        return ordered;
    }

    private static Cipher buildVaultCipher(int mode, byte[] iv) throws Exception {
        byte[] keyBytes = MessageDigest.getInstance("SHA-256")
                .digest(VAULT_SECRET_SEED.getBytes(StandardCharsets.UTF_8));
        Cipher cipher = Cipher.getInstance("AES/CTR/NoPadding");
        cipher.init(mode, new SecretKeySpec(keyBytes, "AES"), new IvParameterSpec(iv));
        return cipher;
    }

    private static void streamFileToDataOutStrict(File file, DataOutputStream dos, long expectedBytes, byte[] buffer) throws IOException {
        long written = 0L;
        try (FileInputStream fis = new FileInputStream(file)) {
            while (written < expectedBytes) {
                int r = fis.read(buffer, 0, (int) Math.min(buffer.length, expectedBytes - written));
                if (r <= 0) {
                    throw new IOException("Audio file changed during export: " + file.getName());
                }
                dos.write(buffer, 0, r);
                written += r;
            }
        }
        if (written != expectedBytes) {
            throw new IOException("Incomplete file read during export");
        }
    }

    private static void streamDataInToFile(DataInputStream dis, File outFile, long totalBytes, byte[] buffer) throws IOException {
        long remaining = totalBytes;
        try (BufferedOutputStream bos = new BufferedOutputStream(new FileOutputStream(outFile), IO_BUFFER_BYTES)) {
            while (remaining > 0L) {
                int r = dis.read(buffer, 0, (int) Math.min(buffer.length, remaining));
                if (r <= 0) {
                    throw new IOException("Unexpected end of backup stream");
                }
                bos.write(buffer, 0, r);
                remaining -= r;
            }
            bos.flush();
        }
        if (outFile.length() != totalBytes) {
            throw new IOException("Backup entry length mismatch");
        }
    }

    private static void skipStreamBytes(DataInputStream dis, long bytesToSkip, byte[] buffer) throws IOException {
        long remaining = bytesToSkip;
        while (remaining > 0L) {
            int r = dis.read(buffer, 0, (int) Math.min(buffer.length, remaining));
            if (r <= 0) {
                throw new IOException("Unexpected end of backup stream");
            }
            remaining -= r;
        }
    }

    private static void readFullyBytes(InputStream in, byte[] dst) throws IOException {
        int offset = 0;
        while (offset < dst.length) {
            int r = in.read(dst, offset, dst.length - offset);
            if (r <= 0) {
                throw new IOException("Unexpected end of file header");
            }
            offset += r;
        }
    }

    // ==================== الغلاف وتنظيف الكاش ====================

    private static void cleanupStreamCacheForTrack(
            Context context,
            OnlinePlaybackHelper playbackHelper,
            String videoId,
            @Nullable File directCachedFile
    ) {
        try {
            playbackHelper.removeFromCache(videoId);
        } catch (Exception ignored) {}

        OnlinePlaybackHelper.deleteQuietly(directCachedFile);

        String safeId = sanitizeId(videoId);
        for (File dir : getUniqueAudioCacheDirs(context)) {
            if (!dir.isDirectory()) continue;
            File[] files = dir.listFiles();
            if (files == null) continue;
            for (File f : files) {
                if (f == null || !f.isFile()) continue;
                String name = f.getName();
                if (name.equals(videoId)
                        || name.startsWith(videoId + ".")
                        || name.startsWith(videoId + "_")
                        || name.startsWith(safeId + ".")
                        || name.startsWith(safeId + "_")) {
                    OnlinePlaybackHelper.deleteQuietly(f);
                }
            }
        }
    }

    private static void deleteOldAudioVariants(File downloadsDir, String safeId, File keepFile) {
        try {
            File[] files = downloadsDir.listFiles();
            if (files == null) return;
            String keepName = keepFile.getName();
            String prefix = safeId + ".";
            for (File f : files) {
                if (f == null || !f.isFile()) continue;
                String name = f.getName();
                if (name.startsWith(prefix) && !name.equals(keepName) && !name.toLowerCase(Locale.US).endsWith(".jpg")) {
                    OnlinePlaybackHelper.deleteQuietly(f);
                }
            }
        } catch (Exception ignored) {}
    }

    private static String extractLocalCoverFast(
            Context context,
            @Nullable Bitmap snapshot,
            ArrayList<String> urls,
            File destCoverFile
    ) {
        String cachedCover = tryFetchCoverFromUrls(context, urls, destCoverFile, true);
        if (!cachedCover.isEmpty()) return cachedCover;

        if (snapshot != null && writeNormalizedSquareJpeg(snapshot, destCoverFile)) {
            return destCoverFile.getAbsolutePath();
        }

        return isValidFile(destCoverFile, 512L) ? destCoverFile.getAbsolutePath() : "";
    }

    private static void scheduleRemoteCoverFetch(
            final Context appCtx,
            final String videoId,
            final ArrayList<String> urls,
            final File destCoverFile
    ) {
        try {
            COVER_EXECUTOR.execute(() -> {
                if (!isDownloaded(appCtx, videoId)) return;
                String fetched = tryFetchCoverFromUrls(appCtx, urls, destCoverFile, false);
                if (!fetched.isEmpty()) {
                    if (updateCoverPathIfPresent(appCtx, videoId, fetched)) {
                        sendDownloadsUpdatedBroadcast(appCtx);
                    } else {
                        OnlinePlaybackHelper.deleteQuietly(new File(fetched));
                    }
                }
            });
        } catch (RuntimeException ignored) {}
    }

    private static String tryFetchCoverFromUrls(Context context, List<String> urls, File destFile, boolean cacheOnly) {
        Context appCtx = context.getApplicationContext();
        long deadlineNs = cacheOnly
                ? System.nanoTime() + TimeUnit.MILLISECONDS.toNanos(GLIDE_CACHE_TOTAL_BUDGET_MS)
                : Long.MAX_VALUE;

        for (String u : urls) {
            if (!OnlinePlaybackHelper.isHttpUrl(u)) continue;
            long timeoutMs;
            if (cacheOnly) {
                long remainingMs = TimeUnit.NANOSECONDS.toMillis(deadlineNs - System.nanoTime());
                if (remainingMs <= 50L) break;
                timeoutMs = Math.min(GLIDE_CACHE_PER_URL_MS, remainingMs);
            } else {
                timeoutMs = TimeUnit.SECONDS.toMillis(GLIDE_REMOTE_TIMEOUT_SEC);
            }

            FutureTarget<Bitmap> future = null;
            try {
                future = cacheOnly
                        ? Glide.with(appCtx).asBitmap().load(u).onlyRetrieveFromCache(true).submit()
                        : Glide.with(appCtx).asBitmap().load(u).diskCacheStrategy(DiskCacheStrategy.ALL).submit(500, 500);
                Bitmap bmp = future.get(timeoutMs, TimeUnit.MILLISECONDS);
                if (bmp != null && writeNormalizedSquareJpeg(bmp, destFile)) {
                    return destFile.getAbsolutePath();
                }
            } catch (Throwable ignored) {
            } finally {
                if (future != null) {
                    final FutureTarget<Bitmap> toClear = future;
                    MAIN_HANDLER.post(() -> {
                        try {
                            Glide.with(appCtx).clear(toClear);
                        } catch (Exception ignored) {}
                    });
                }
            }
        }
        return "";
    }

    private static boolean writeNormalizedSquareJpeg(Bitmap rawBmp, File destFile) {
        if (rawBmp == null || rawBmp.isRecycled()) return false;
        Bitmap square = null;
        Bitmap scaled = null;
        File tempJpg = null;
        try {
            int w = rawBmp.getWidth();
            int h = rawBmp.getHeight();
            if (w <= 0 || h <= 0) return false;

            int side = Math.min(w, h);
            square = Bitmap.createBitmap(rawBmp, (w - side) / 2, (h - side) / 2, side, side);
            scaled = Bitmap.createScaledBitmap(square, 500, 500, true);

            File parent = destFile.getParentFile();
            tempJpg = new File(parent != null ? parent : destFile.getAbsoluteFile().getParentFile(),
                    destFile.getName() + "." + System.nanoTime() + ".tmp");
            try (FileOutputStream fos = new FileOutputStream(tempJpg)) {
                if (!scaled.compress(Bitmap.CompressFormat.JPEG, 92, fos)) {
                    return false;
                }
                fos.flush();
            }
            if (!isValidFile(tempJpg, 512L)) {
                return false;
            }
            moveFileSafely(tempJpg, destFile);
            tempJpg = null;
            return isValidFile(destFile, 512L);
        } catch (Throwable ignored) {
            return false;
        } finally {
            OnlinePlaybackHelper.deleteQuietly(tempJpg);
            if (scaled != null && scaled != square) {
                recycleQuietly(scaled);
            }
            if (square != null && square != rawBmp) {
                recycleQuietly(square);
            }
        }
    }

    // ==================== التحميل المباشر المجزّأ ====================

    private static StreamDownloadResult downloadStreamToFile(
            OnlinePlaybackHelper playbackHelper,
            String videoId,
            String initialUrl,
            String initialUserAgent,
            File outFile,
            @Nullable OnlinePlaybackHelper.CachedExport seed,
            long[] durationMsHolder
    ) throws IOException {
        OkHttpClient client = OnlineMusicManager.getStreamingHttpClient();
        DownloadState state = new DownloadState(initialUrl, initialUserAgent, seed);
        byte[] buffer = new byte[IO_BUFFER_BYTES];

        while (true) {
            if (Thread.currentThread().isInterrupted()) {
                throw new NonRetryableDownloadException("Download cancelled");
            }
            if (state.knownTotal > 0L && state.startByte == state.knownTotal && outFile.length() == state.knownTotal) {
                return new StreamDownloadResult(state.knownTotal, state.usedSeededCache);
            }
            if (state.knownTotal > 0L && state.startByte > state.knownTotal) {
                state.reset(outFile, "Downloaded size exceeded expected length");
                continue;
            }
            if (++state.totalRequests > MAX_TOTAL_HTTP_REQUESTS) {
                throw new NonRetryableDownloadException("Exceeded maximum download requests");
            }

            if (needsStreamResolution(state.url)) {
                if (state.authRefreshes >= MAX_AUTH_REFRESHES) {
                    throw new NonRetryableDownloadException("Stream URL expired");
                }
                state.authRefreshes++;
                if (!state.applyResolved(playbackHelper.resolveStreamSync(videoId, true, 0), durationMsHolder)) {
                    throw new NonRetryableDownloadException("Unable to refresh expired stream URL");
                }
            }

            long chunkEnd = (state.knownTotal > 0L)
                    ? Math.min(state.knownTotal - 1L, state.startByte + CHUNK_BYTES - 1L)
                    : (state.startByte + CHUNK_BYTES - 1L);
            long expectedChunkLen = chunkEnd - state.startByte + 1L;

            Request req = new Request.Builder()
                    .url(state.url)
                    .header("User-Agent", state.userAgent)
                    .header("Origin", OnlinePlaybackHelper.YOUTUBE_ORIGIN)
                    .header("Referer", OnlinePlaybackHelper.YOUTUBE_REFERER)
                    .header("Range", "bytes=" + state.startByte + "-" + chunkEnd)
                    .build();

            try (Response res = client.newCall(req).execute()) {
                int code = res.code();

                if (code == 403 || code == 410) {
                    if (state.authRefreshes < MAX_AUTH_REFRESHES) {
                        state.authRefreshes++;
                        if (state.applyResolved(playbackHelper.resolveStreamSync(videoId, true, code), durationMsHolder)) {
                            continue;
                        }
                    }
                    throw new NonRetryableDownloadException("HTTP " + code);
                }

                if (code == 416) {
                    long totalFrom416 = OnlinePlaybackHelper.parseContentRangeTotal(res.header("Content-Range"));
                    if (state.startByte > 0L && totalFrom416 > 0L && state.startByte == totalFrom416 && outFile.length() == totalFrom416) {
                        return new StreamDownloadResult(totalFrom416, state.usedSeededCache);
                    }
                    state.reset(outFile, "HTTP 416 range error");
                    continue;
                }

                if (code == 500 || code == 502 || code == 503 || code == 504) {
                    throw new IOException("Transient HTTP " + code);
                }

                ResponseBody body = res.body();
                if ((code != 200 && code != 206) || body == null) {
                    throw new NonRetryableDownloadException("HTTP " + code);
                }

                String contentType = res.header("Content-Type");
                if (isInvalidAudioContentType(contentType)) {
                    if (state.authRefreshes < MAX_AUTH_REFRESHES) {
                        state.authRefreshes++;
                        if (state.applyResolved(playbackHelper.resolveStreamSync(videoId, true, 0), durationMsHolder)) {
                            continue;
                        }
                    }
                    throw new NonRetryableDownloadException("Invalid content type: " + contentType);
                }

                String contentRange = res.header("Content-Range");
                long responseTotal = OnlinePlaybackHelper.parseContentRangeTotal(contentRange);
                if (responseTotal <= 0L && code == 200 && body.contentLength() > 0L) {
                    responseTotal = body.contentLength();
                }

                long expectedResponseLen = expectedChunkLen;
                boolean append;
                if (code == 200) {
                    if (state.startByte > 0L) {
                        state.reset(outFile, "Server refused range resume");
                    }
                    state.knownTotal = responseTotal > 0L ? responseTotal : -1L;
                    append = false;
                } else {
                    long rangeStart = OnlinePlaybackHelper.parseContentRangeStart(contentRange);
                    long rangeEnd = OnlinePlaybackHelper.parseContentRangeEnd(contentRange);
                    if (state.startByte > 0L && rangeStart >= 0L && rangeStart != state.startByte) {
                        state.reset(outFile, "Range start mismatch");
                        continue;
                    }
                    if (rangeStart >= 0L && rangeEnd >= rangeStart) {
                        expectedResponseLen = rangeEnd - rangeStart + 1L;
                    }
                    if (state.seededPendingVerify) {
                        if (responseTotal <= 0L || responseTotal != state.knownTotal) {
                            state.reset(outFile, "Cached prefix mismatch");
                            continue;
                        }
                        state.seededPendingVerify = false;
                    } else if (state.knownTotal > 0L && responseTotal > 0L && responseTotal != state.knownTotal) {
                        state.reset(outFile, "Stream size changed during download");
                        continue;
                    }
                    if (responseTotal > 0L) {
                        state.knownTotal = responseTotal;
                    }
                    append = state.startByte > 0L;
                }

                long writtenThisCall = 0L;
                try (InputStream in = body.byteStream();
                     BufferedOutputStream out = new BufferedOutputStream(new FileOutputStream(outFile, append), IO_BUFFER_BYTES)) {
                    int r;
                    while ((r = in.read(buffer)) != -1) {
                        if (Thread.currentThread().isInterrupted()) {
                            throw new NonRetryableDownloadException("Download cancelled");
                        }
                        out.write(buffer, 0, r);
                        state.startByte += r;
                        writtenThisCall += r;
                    }
                    out.flush();
                }

                if (state.knownTotal > 0L) {
                    if (state.startByte == state.knownTotal && outFile.length() == state.knownTotal) {
                        return new StreamDownloadResult(state.knownTotal, state.usedSeededCache);
                    }
                    if (state.startByte > state.knownTotal) {
                        state.reset(outFile, "Downloaded size exceeded expected length");
                        continue;
                    }
                    if (code == 206 && writtenThisCall > 0L && writtenThisCall >= expectedResponseLen) {
                        state.ioRetries = 0;
                        continue;
                    }
                    if (writtenThisCall > 0L && state.resumeStalls < MAX_RESUME_STALLS) {
                        state.resumeStalls++;
                        sleepBackoff(state.resumeStalls);
                        continue;
                    }
                    if (state.ioRetries < MAX_DOWNLOAD_RETRIES) {
                        state.ioRetries++;
                        sleepBackoff(state.ioRetries);
                        continue;
                    }
                    throw new NonRetryableDownloadException("Incomplete download (" + state.startByte + "/" + state.knownTotal + ")");
                }

                if (code == 200 || writtenThisCall == 0L) {
                    return new StreamDownloadResult(-1L, state.usedSeededCache);
                }
                if (writtenThisCall >= expectedResponseLen) {
                    state.ioRetries = 0;
                    continue;
                }
                if (state.resumeStalls < MAX_RESUME_STALLS) {
                    state.resumeStalls++;
                    sleepBackoff(state.resumeStalls);
                    continue;
                }
                return new StreamDownloadResult(-1L, state.usedSeededCache);
            } catch (NonRetryableDownloadException fatal) {
                throw fatal;
            } catch (IOException ioEx) {
                if (Thread.currentThread().isInterrupted()) {
                    throw ioEx;
                }
                state.startByte = (outFile.exists() && outFile.isFile()) ? outFile.length() : 0L;
                if (state.ioRetries < MAX_DOWNLOAD_RETRIES) {
                    state.ioRetries++;
                    sleepBackoff(state.ioRetries);
                    continue;
                }
                throw ioEx;
            }
        }
    }

    private static boolean isInvalidAudioContentType(@Nullable String contentType) {
        if (contentType == null) return false;
        String lower = contentType.toLowerCase(Locale.US);
        return lower.contains("text/html") || lower.contains("application/json") || lower.contains("text/xml");
    }

    private static void sleepBackoff(int attempt) throws IOException {
        try {
            Thread.sleep(250L * Math.max(1, attempt));
        } catch (InterruptedException ie) {
            Thread.currentThread().interrupt();
            throw new NonRetryableDownloadException("Download interrupted");
        }
    }

    private static String detectAudioExtension(File audioFile, @Nullable File directCached, @Nullable String rawStreamUrl) {
        if (isValidFile(audioFile, 12L)) {
            try (FileInputStream fis = new FileInputStream(audioFile)) {
                byte[] h = new byte[12];
                int n = fis.read(h);
                if (n >= 4) {
                    if ((h[0] & 0xFF) == 0x1A && (h[1] & 0xFF) == 0x45
                            && (h[2] & 0xFF) == 0xDF && (h[3] & 0xFF) == 0xA3) {
                        return "webm";
                    }
                    if (h[0] == 'O' && h[1] == 'g' && h[2] == 'g' && h[3] == 'S') {
                        return "ogg";
                    }
                    if (n >= 8 && h[4] == 'f' && h[5] == 't' && h[6] == 'y' && h[7] == 'p') {
                        return "m4a";
                    }
                    if ((h[0] == 'I' && h[1] == 'D' && h[2] == '3')
                            || ((h[0] & 0xFF) == 0xFF && (h[1] & 0xE0) == 0xE0)) {
                        return "mp3";
                    }
                }
            } catch (Exception ignored) {}
        }

        if (directCached != null) {
            String ext = extractFileExtension(directCached, "");
            if (!ext.isEmpty()) return ext;
        }

        if (rawStreamUrl != null) {
            String lower = rawStreamUrl.toLowerCase(Locale.US);
            if (lower.contains("mime=audio%2fwebm") || lower.contains("mime=audio/webm")) return "webm";
            if (lower.contains("mime=audio%2fogg") || lower.contains("mime=audio/ogg")) return "ogg";
            if (lower.contains("mime=audio%2fmp4") || lower.contains("mime=audio/mp4")) return "m4a";
        }
        return "m4a";
    }

    // ==================== إدارة القائمة والملفات الأوفلاين ====================

    public static ArrayList<HashMap<String, Object>> getDownloadedTracks(Context context) {
        ArrayList<HashMap<String, Object>> list = new ArrayList<>();
        if (context == null) return list;

        synchronized (INDEX_LOCK) {
            File downloadsDir = getDownloadsDir(context);
            JSONArray arr = readIndexArray(context);
            JSONArray cleanedArr = new JSONArray();
            boolean changed = false;

            for (int i = 0; i < arr.length(); i++) {
                JSONObject obj = arr.optJSONObject(i);
                if (obj == null) {
                    changed = true;
                    continue;
                }

                String audioPath = getValidEntryAudioPath(obj);
                if (audioPath.isEmpty()) {
                    changed = true;
                    continue;
                }

                cleanedArr.put(obj);

                String vId = obj.optString("videoId", "").trim();
                File audioFile = new File(audioPath);
                File coverFile = resolveExistingCoverFile(downloadsDir, vId, obj.optString("artwork", "").trim());
                String coverPath = coverFile != null ? coverFile.getAbsolutePath() : "";
                String coverUriStr = !coverPath.isEmpty() ? Uri.fromFile(coverFile).toString() : "";

                HashMap<String, Object> map = new HashMap<>();
                map.put("offline_id", vId);
                map.put("title", obj.optString("title", "Unknown Track"));
                map.put("artist", obj.optString("artist", "Unknown Artist"));
                map.put("path", audioPath);
                map.put("stream_url", audioPath);
                map.put("audio", audioPath);
                map.put("artwork", coverPath);
                map.put("artwork_url", coverUriStr);
                map.put("remote_artwork", obj.optString("remote_artwork", ""));
                map.put("duration", Math.max(0L, obj.optLong("duration", 0L)));
                map.put("file_size", audioFile.length());
                map.put("is_offline_download", true);
                list.add(map);
            }

            if (changed) {
                writeIndexArray(context, cleanedArr);
            }
            Collections.reverse(list);
        }
        return list;
    }

    public static void deleteTracksByIds(Context context, Collection<String> videoIds) {
        if (context == null || videoIds == null || videoIds.isEmpty()) return;
        Set<String> targetSet = new HashSet<>();
        for (String id : videoIds) {
            if (id != null && !id.trim().isEmpty()) {
                targetSet.add(id.trim());
            }
        }
        if (targetSet.isEmpty()) return;

        synchronized (INDEX_LOCK) {
            JSONArray arr = readIndexArray(context);
            JSONArray updated = new JSONArray();
            for (int i = 0; i < arr.length(); i++) {
                JSONObject obj = arr.optJSONObject(i);
                if (obj == null) continue;
                String id = obj.optString("videoId", "").trim();
                if (targetSet.contains(id)) {
                    String audioPath = obj.optString("path", "");
                    String artPath = obj.optString("artwork", "");
                    if (!audioPath.isEmpty()) OnlinePlaybackHelper.deleteQuietly(new File(audioPath));
                    if (!artPath.isEmpty()) OnlinePlaybackHelper.deleteQuietly(new File(artPath));
                } else {
                    updated.put(obj);
                }
            }
            writeIndexArray(context, updated);
        }
    }

    public static void clearAllDownloads(Context context) {
        if (context == null) return;
        synchronized (INDEX_LOCK) {
            File[] files = getDownloadsDir(context).listFiles();
            if (files != null) {
                for (File f : files) OnlinePlaybackHelper.deleteQuietly(f);
            }
            writeIndexArray(context, new JSONArray());
        }
    }

    public static long getStreamCacheSizeBytes(Context context) {
        if (context == null) return 0L;
        long total = OnlinePlaybackHelper.getSharedCacheSpaceBytes(context);
        for (File dir : getUniqueAudioCacheDirs(context)) {
            total += OnlinePlaybackHelper.getFolderSize(dir);
        }
        return total;
    }

    public static void clearStreamCache(Context context) {
        if (context == null) return;
        try {
            OnlinePlaybackHelper.getSharedInstance(context).clearAllCache();
        } catch (Exception ignored) {}

        for (File dir : getUniqueAudioCacheDirs(context)) {
            if (!dir.isDirectory()) continue;
            File[] files = dir.listFiles();
            if (files != null) {
                for (File f : files) OnlinePlaybackHelper.deleteQuietly(f);
            }
        }
    }

    public static String formatBytes(long bytes) {
        if (bytes <= 0L) return "0.0 MB";
        double kb = bytes / 1024.0;
        if (kb < 1024.0) return String.format(Locale.US, "%.0f KB", kb);
        return String.format(Locale.US, "%.1f MB", kb / 1024.0);
    }

    // ==================== أدوات التحقق والفهرس والملفات الداخلية ====================

    private static boolean stageLocalFile(@Nullable File src, File dst, long durationMs) {
        if (!isValidFile(src, MIN_SHORT_AUDIO_BYTES)) {
            return false;
        }
        try {
            copyFile(src, dst);
            if (dst.length() == src.length() && isValidAudioFile(dst, durationMs, src.length(), false)) {
                return true;
            }
        } catch (IOException ignored) {}
        OnlinePlaybackHelper.deleteQuietly(dst);
        return false;
    }

    private static boolean isValidAudioFile(@Nullable File file, long knownDurationMs, long expectedExactBytes, boolean legacyMode) {
        if (file == null) return false;
        try {
            if (!file.exists() || !file.isFile() || !file.canRead()) {
                return false;
            }
            if (legacyMode) {
                String name = file.getName().toLowerCase(Locale.US);
                if (name.endsWith(".tmp") || name.endsWith(".part")) {
                    return false;
                }
            }

            long actualLen = file.length();
            if (actualLen <= 0L) {
                return false;
            }
            if (expectedExactBytes > 0L && actualLen != expectedExactBytes) {
                return false;
            }

            long minBytes;
            if (knownDurationMs > 0L) {
                long bps = legacyMode ? MIN_LEGACY_BYTES_PER_SECOND : MIN_NEW_BYTES_PER_SECOND;
                minBytes = Math.max(MIN_SHORT_AUDIO_BYTES, (knownDurationMs / 1000L) * bps);
            } else if (legacyMode) {
                minBytes = MIN_LEGACY_UNKNOWN_DURATION_BYTES;
            } else {
                minBytes = expectedExactBytes > 0L ? MIN_SHORT_AUDIO_BYTES : MIN_UNKNOWN_DURATION_BYTES;
            }

            return actualLen >= minBytes && hasValidAudioHeader(file);
        } catch (Exception ignored) {
            return false;
        }
    }

    private static String getValidEntryAudioPath(JSONObject obj) {
        String path = obj.optString("path", "").trim();
        if (path.isEmpty()) return "";
        File f = new File(path);
        long recordedSize = Math.max(0L, obj.optLong("file_size", 0L));
        long durationMs = Math.max(0L, obj.optLong("duration", 0L));
        return isValidAudioFile(f, durationMs, recordedSize, true) ? f.getAbsolutePath() : "";
    }

    @Nullable
    private static File resolveExistingCoverFile(File downloadsDir, String videoId, String recordedCoverPath) {
        if (!recordedCoverPath.isEmpty()) {
            File f = new File(recordedCoverPath);
            if (isValidFile(f, 512L)) return f;
        }
        if (!videoId.isEmpty()) {
            File fallback = new File(downloadsDir, sanitizeId(videoId) + ".jpg");
            if (isValidFile(fallback, 512L)) return fallback;
        }
        return null;
    }

    private static boolean hasValidAudioHeader(File file) {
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
        } catch (Exception ignored) {
            return false;
        }
    }

    private static boolean needsStreamResolution(@Nullable String url) {
        String clean = url != null ? url.trim() : "";
        if (clean.isEmpty()) return true;
        return OnlinePlaybackHelper.isHttpUrl(clean)
                && (!OnlinePlaybackHelper.isPlayableHttpUrl(clean) || OnlineMusicManager.isStreamUrlExpired(clean));
    }

    private static List<File> getUniqueAudioCacheDirs(Context context) {
        File[] candidates = new File[]{
                OnlineMusicManager.getAudioCacheDir(),
                new File(context.getFilesDir(), "audio_cache"),
                new File(context.getCacheDir(), "audio_cache")
        };
        Set<String> seen = new LinkedHashSet<>();
        List<File> result = new ArrayList<>();
        for (File dir : candidates) {
            if (dir == null) continue;
            String key;
            try {
                key = dir.getCanonicalPath();
            } catch (IOException ignored) {
                key = dir.getAbsolutePath();
            }
            if (seen.add(key)) {
                result.add(dir);
            }
        }
        return result;
    }

    private static JSONObject buildIndexEntry(
            String videoId,
            String title,
            String artist,
            String audioPath,
            String coverPath,
            String remoteArtwork,
            long durationMs,
            long fileSize,
            long savedAt
    ) {
        JSONObject entry = new JSONObject();
        try {
            entry.put("videoId", videoId);
            entry.put("title", title);
            entry.put("artist", artist);
            entry.put("path", audioPath);
            entry.put("artwork", coverPath);
            entry.put("remote_artwork", remoteArtwork);
            entry.put("duration", Math.max(0L, durationMs));
            entry.put("file_size", Math.max(0L, fileSize));
            entry.put("saved_at", savedAt);
        } catch (Exception ignored) {}
        return entry;
    }

    private static void upsertIndexEntry(
            Context context,
            String videoId,
            String title,
            String artist,
            String audioPath,
            String coverPath,
            String remoteArtwork,
            long durationMs,
            long fileSize
    ) {
        mergeIndexEntries(context, Collections.singletonList(buildIndexEntry(
                videoId, title, artist, audioPath, coverPath, remoteArtwork,
                durationMs, fileSize, System.currentTimeMillis()
        )));
    }

    private static void mergeIndexEntries(Context context, List<JSONObject> newEntries) {
        if (newEntries.isEmpty()) return;
        synchronized (INDEX_LOCK) {
            JSONArray currentArr = readIndexArray(context);
            HashSet<String> replacedIds = new HashSet<>();
            for (JSONObject newObj : newEntries) {
                String id = newObj.optString("videoId", "").trim();
                if (!id.isEmpty()) replacedIds.add(id);
            }

            JSONArray merged = new JSONArray();
            for (int i = 0; i < currentArr.length(); i++) {
                JSONObject existing = currentArr.optJSONObject(i);
                if (existing == null) continue;
                String existingId = existing.optString("videoId", "").trim();
                if (!existingId.isEmpty() && !replacedIds.contains(existingId)) {
                    merged.put(existing);
                }
            }
            for (JSONObject newObj : newEntries) {
                merged.put(newObj);
            }
            writeIndexArray(context, merged);
        }
    }

    private static boolean updateCoverPathIfPresent(Context context, String videoId, String coverPath) {
        synchronized (INDEX_LOCK) {
            JSONArray arr = readIndexArray(context);
            for (int i = 0; i < arr.length(); i++) {
                JSONObject obj = arr.optJSONObject(i);
                if (obj != null && videoId.equals(obj.optString("videoId", "").trim())) {
                    String currentCover = obj.optString("artwork", "").trim();
                    if (!currentCover.isEmpty() && isValidFile(new File(currentCover), 512L)) {
                        return true;
                    }
                    try {
                        obj.put("artwork", coverPath);
                        writeIndexArray(context, arr);
                        return true;
                    } catch (Exception ignored) {
                        return false;
                    }
                }
            }
        }
        return false;
    }

    private static JSONArray readIndexArray(Context context) {
        if (context == null) return new JSONArray();
        Context appCtx = context.getApplicationContext();
        try {
            MMKV prefs = NoxVault.prefs(appCtx);
            if (prefs == null) return new JSONArray();

            String raw = prefs.decodeString(KEY_DOWNLOADS_INDEX, "");
            if (raw != null && !raw.isEmpty()) {
                return new JSONArray(raw);
            }

            File legacyFile = new File(getDownloadsDir(appCtx), LEGACY_INDEX_FILE_NAME);
            if (legacyFile.exists() && legacyFile.isFile()) {
                try {
                    if (legacyFile.length() > 0L) {
                        String legacyJson = new String(Files.readAllBytes(legacyFile.toPath()), StandardCharsets.UTF_8).trim();
                        if (!legacyJson.isEmpty()) {
                            JSONArray migrated = new JSONArray(legacyJson);
                            if (migrated.length() > 0) {
                                prefs.encode(KEY_DOWNLOADS_INDEX, migrated.toString());
                            }
                            return migrated;
                        }
                    }
                } catch (Exception ignored) {
                } finally {
                    OnlinePlaybackHelper.deleteQuietly(legacyFile);
                }
            }
        } catch (Exception ignored) {}
        return new JSONArray();
    }

    private static void writeIndexArray(Context context, JSONArray array) {
        if (context == null) return;
        try {
            MMKV prefs = NoxVault.prefs(context.getApplicationContext());
            if (prefs == null) return;
            if (array == null || array.length() == 0) {
                prefs.removeValueForKey(KEY_DOWNLOADS_INDEX);
            } else {
                prefs.encode(KEY_DOWNLOADS_INDEX, array.toString());
            }
        } catch (Exception ignored) {}
    }

    private static void sendDownloadsUpdatedBroadcast(Context appCtx) {
        try {
            Intent updateIntent = new Intent(ACTION_DOWNLOADS_UPDATED);
            updateIntent.setPackage(appCtx.getPackageName());
            appCtx.sendBroadcast(updateIntent);
        } catch (Exception ignored) {}
    }

    private static void runOnMain(Runnable action) {
        if (Looper.myLooper() == Looper.getMainLooper()) {
            action.run();
        } else {
            MAIN_HANDLER.post(action);
        }
    }

    private static void notifyComplete(@Nullable SaveCallback callback, boolean fromCache, String path) {
        if (callback == null) return;
        runOnMain(() -> callback.onComplete(fromCache, path));
    }

    private static void notifyError(@Nullable SaveCallback callback, String message) {
        if (callback == null) return;
        String safeMsg = message != null ? message : "Save failed";
        runOnMain(() -> callback.onError(safeMsg));
    }

    private static void notifyVaultProgress(@Nullable VaultProgressCallback cb, int cur, int total, String title) {
        if (cb == null) return;
        MAIN_HANDLER.post(() -> cb.onProgress(cur, total, title));
    }

    private static void notifyVaultComplete(@Nullable VaultProgressCallback cb, int processed, int skipped) {
        if (cb == null) return;
        MAIN_HANDLER.post(() -> cb.onComplete(processed, skipped));
    }

    private static void notifyVaultError(@Nullable VaultProgressCallback cb, String msg) {
        if (cb == null) return;
        MAIN_HANDLER.post(() -> cb.onError(msg));
    }

    private static String extractErrorMessage(Throwable t, String fallback) {
        String msg = t != null ? t.getMessage() : null;
        return (msg != null && !msg.trim().isEmpty()) ? msg : fallback;
    }

    private static String sanitizeId(String videoId) {
        return videoId.replaceAll("[^a-zA-Z0-9_-]", "_");
    }

    private static String extractFileExtension(File file, String fallback) {
        String name = file.getName();
        int dot = name.lastIndexOf('.');
        if (dot != -1 && dot < name.length() - 1) {
            return name.substring(dot + 1).toLowerCase(Locale.US);
        }
        return fallback;
    }

    private static boolean isValidFile(@Nullable File file, long minBytes) {
        return file != null && file.exists() && file.isFile() && file.length() >= minBytes;
    }

    @Nullable
    private static Bitmap cloneBitmapSafely(@Nullable Bitmap src) {
        if (src == null || src.isRecycled() || src.getWidth() <= 0 || src.getHeight() <= 0) {
            return null;
        }
        try {
            Bitmap.Config cfg = src.getConfig() != null ? src.getConfig() : Bitmap.Config.ARGB_8888;
            return src.copy(cfg, false);
        } catch (Throwable ignored) {
            return null;
        }
    }

    private static void recycleQuietly(@Nullable Bitmap bmp) {
        if (bmp != null && !bmp.isRecycled()) {
            try {
                bmp.recycle();
            } catch (Exception ignored) {}
        }
    }

    private static void copyFile(File src, File dst) throws IOException {
        Files.copy(src.toPath(), dst.toPath(), StandardCopyOption.REPLACE_EXISTING);
    }

    private static void moveFileSafely(File src, File dst) throws IOException {
        try {
            Files.move(src.toPath(), dst.toPath(), StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
            return;
        } catch (AtomicMoveNotSupportedException ignored) {
            try {
                Files.move(src.toPath(), dst.toPath(), StandardCopyOption.REPLACE_EXISTING);
                return;
            } catch (IOException ignoredAgain) {}
        } catch (IOException ignored) {}

        File siblingTemp = new File(dst.getParentFile(), dst.getName() + "." + System.nanoTime() + ".part");
        try {
            copyFile(src, siblingTemp);
            if (siblingTemp.length() != src.length()) {
                throw new IOException("File copy size mismatch");
            }
            try {
                Files.move(siblingTemp.toPath(), dst.toPath(), StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
            } catch (AtomicMoveNotSupportedException ignored) {
                Files.move(siblingTemp.toPath(), dst.toPath(), StandardCopyOption.REPLACE_EXISTING);
            }
            siblingTemp = null;
            OnlinePlaybackHelper.deleteQuietly(src);
        } finally {
            OnlinePlaybackHelper.deleteQuietly(siblingTemp);
        }
    }

    private static void closeQuietly(@Nullable Closeable closeable) {
        if (closeable == null) return;
        try {
            closeable.close();
        } catch (Exception ignored) {}
    }

    private static String extractVideoId(HashMap<String, Object> map) {
        String id = getStr(map, "videoId", "");
        if (!id.isEmpty()) return id;
        id = getStr(map, "offline_id", "");
        if (!id.isEmpty()) return id;
        for (String key : new String[]{"stream_url", "path", "audio"}) {
            String val = getStr(map, key, "");
            if (!val.isEmpty()) {
                String extracted = OnlineMusicManager.extractVideoIdFromUrl(val);
                if (extracted != null && !extracted.isEmpty()) return extracted;
            }
        }
        return "";
    }

    private static String getDirectHttpStream(HashMap<String, Object> map) {
        for (String key : new String[]{"stream_url", "path"}) {
            String val = getStr(map, key, "");
            if (OnlinePlaybackHelper.isPlayableHttpUrl(val)) return val;
        }
        return "";
    }

    private static ArrayList<String> collectArtworkUrls(HashMap<String, Object> map, String videoId) {
        ArrayList<String> list = new ArrayList<>();
        for (String key : new String[]{"artwork_url", "artwork", "thumbnail", "remote_artwork"}) {
            String val = getStr(map, key, "");
            if (OnlinePlaybackHelper.isHttpUrl(val) && !list.contains(val)) {
                list.add(val);
            }
        }
        if (!videoId.isEmpty()) {
            for (String quality : new String[]{"hqdefault.jpg", "sddefault.jpg"}) {
                String u = "https://i.ytimg.com/vi/" + videoId + "/" + quality;
                if (!list.contains(u)) list.add(u);
            }
        }
        return list;
    }

    private static String getStr(HashMap<String, Object> map, String key, String fallback) {
        String s = OnlinePlaybackHelper.optTrimmed(map.get(key));
        return s.isEmpty() ? fallback : s;
    }
}
