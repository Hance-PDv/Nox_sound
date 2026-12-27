package nox.sound.pdv;

import android.content.Context;
import android.net.Uri;
import android.os.Handler;
import android.os.Looper;
import android.view.View;
import android.widget.ProgressBar;

import com.tencent.mmkv.MMKV;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Locale;
import java.util.concurrent.TimeUnit;
import java.util.regex.Pattern;

import okhttp3.Call;
import okhttp3.Callback;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.Response;

public class LyricsFetcher {

    private static final String LRCLIB_BASE_URL = "https://lrclib.net/api";
    private static final String USER_AGENT = "NoxSound-Android/1.0";
    private static final String LYRICS_CACHE_PREFIX = "lyrics_lrc_";

    private static final Pattern TITLE_BRACKET_NOISE_PATTERN = Pattern.compile(
            "(?i)\\s*[\\(\\[][^\\)\\]]*(?:official|lyric|audio|video|remaster)[^\\)\\]]*[\\)\\]]"
    );
    private static final Pattern TITLE_FEAT_SUFFIX_PATTERN = Pattern.compile("(?i)\\s+(?:ft|feat)\\..*$");
    private static final Pattern AUDIO_EXT_SUFFIX_PATTERN = Pattern.compile("(?i)\\.(?:mp3|m4a|flac|opus|ogg|wav)$");
    private static final Pattern NON_ASCII_ALNUM_PATTERN = Pattern.compile("[^a-zA-Z0-9]");

    private static final Handler mainHandler = new Handler(Looper.getMainLooper());
    private static volatile OkHttpClient lyricsClient;
    private static volatile String activeRequestTag = "";

    public interface OnLyricsLoadedListener {
        void onLyricsLoaded(File lrcFile, String lrcContent);
    }

    private interface OnRawLyricsFetchedListener {
        void onFetched(String syncedLyrics);
    }

    private static OkHttpClient getClient() {
        OkHttpClient client = lyricsClient;
        if (client != null) return client;
        synchronized (LyricsFetcher.class) {
            if (lyricsClient == null) {
                lyricsClient = OnlineMusicManager.getSharedHttpClient().newBuilder()
                        .connectTimeout(10, TimeUnit.SECONDS)
                        .readTimeout(10, TimeUnit.SECONDS)
                        .writeTimeout(10, TimeUnit.SECONDS)
                        .build();
            }
            return lyricsClient;
        }
    }

    public static void fetchCurrentLyrics(final Context context, final AppleLyricsView lyricsView, final ProgressBar loadingView) {
        if (lyricsView != null) {
            lyricsView.setLyricsFromLrc("");
        }
        fetchCurrentLyricsInternal(context, false, (lrcFile, lrcContent) -> {
            if (lyricsView != null) {
                lyricsView.setLyricsFromLrc(lrcContent != null ? lrcContent : "");
            }
        }, loadingView);
    }

    public static void fetchCurrentLyrics(final Context context, final OnLyricsLoadedListener listener, final ProgressBar loadingView) {
        fetchCurrentLyricsInternal(context, true, listener, loadingView);
    }

    private static void fetchCurrentLyricsInternal(
            final Context context,
            final boolean materializeFileIfRequested,
            final OnLyricsLoadedListener listener,
            final ProgressBar loadingView
    ) {
        showLoadingState(loadingView);

        int index = MusicService.currentIndex;
        ArrayList<HashMap<String, Object>> list = MusicService.songList;

        if (list == null || list.isEmpty()) {
            list = MusicCache.getSongs(context);
        }

        if (list == null || index < 0 || index >= list.size()) {
            resetPendingState();
            showNoLyrics("", listener, loadingView);
            return;
        }

        HashMap<String, Object> song = list.get(index);
        String title = song.get("title") != null ? song.get("title").toString() : "";
        String artist = song.get("artist") != null ? song.get("artist").toString() : "";

        long duration = 0L;
        try {
            if (MusicService.mediaPlayer != null) {
                long playerDur = MusicService.mediaPlayer.getDuration();
                if (playerDur > 0L) {
                    duration = playerDur;
                }
            }
            if (duration <= 0L && song.get("duration") != null) {
                long metaDur = Long.parseLong(song.get("duration").toString());
                if (metaDur > 0L) {
                    duration = metaDur;
                }
            }
        } catch (Exception ignored) {}

        fetchLyricsInternal(context, title, artist, duration, materializeFileIfRequested, listener, loadingView);
    }

    public static void fetchLyrics(final Context context, String title, String artist, final long durationMs, final AppleLyricsView lyricsView, final ProgressBar loadingView) {
        if (lyricsView != null) {
            lyricsView.setLyricsFromLrc("");
        }
        fetchLyricsInternal(context, title, artist, durationMs, false, (lrcFile, lrcContent) -> {
            if (lyricsView != null) {
                lyricsView.setLyricsFromLrc(lrcContent != null ? lrcContent : "");
            }
        }, loadingView);
    }

    public static void fetchLyrics(final Context context, String title, String artist, final long durationMs, final OnLyricsLoadedListener listener, final ProgressBar loadingView) {
        fetchLyricsInternal(context, title, artist, durationMs, true, listener, loadingView);
    }

    private static void fetchLyricsInternal(
            final Context context,
            String title,
            String artist,
            final long durationMs,
            final boolean materializeFileIfRequested,
            final OnLyricsLoadedListener listener,
            final ProgressBar loadingView
    ) {
        showLoadingState(loadingView);

        if (context == null || title == null || title.trim().isEmpty()) {
            resetPendingState();
            showNoLyrics("", listener, loadingView);
            return;
        }

        cancelAllPendingCalls();

        final Context appCtx = context.getApplicationContext();
        final String cleanedTitle = cleanTitle(title);
        boolean isUnknownArtist = (artist == null || artist.trim().isEmpty()
                || artist.equalsIgnoreCase("<unknown>") || artist.equalsIgnoreCase("unknown"));
        final String cleanedArtist = isUnknownArtist ? "" : cleanArtist(artist);
        final long safeDurationMs = Math.max(0L, durationMs);

        String normalizedKey = cleanedTitle.toLowerCase(Locale.ROOT) + "|" + cleanedArtist.toLowerCase(Locale.ROOT);
        String safeAsciiPrefix = NON_ASCII_ALNUM_PATTERN.matcher(cleanedTitle + "_" + cleanedArtist).replaceAll("_");
        if (safeAsciiPrefix.length() > 32) {
            safeAsciiPrefix = safeAsciiPrefix.substring(0, 32);
        }
        final String requestTag = safeAsciiPrefix + "_" + Integer.toHexString(normalizedKey.hashCode()) + "_" + (safeDurationMs / 1000L);
        activeRequestTag = requestTag;

        final String vaultKey = LYRICS_CACHE_PREFIX + requestTag;
        final MMKV cacheVault = NoxVault.cache(appCtx);

        String cachedLrc = cacheVault.decodeString(vaultKey, "");
        if (cachedLrc != null && !cachedLrc.trim().isEmpty()) {
            final String readyLrc = cachedLrc;
            if (materializeFileIfRequested) {
                getClient().dispatcher().executorService().execute(() -> {
                    if (!requestTag.equals(activeRequestTag)) return;
                    final File lrcFile = writeTempLrcFile(appCtx, requestTag, readyLrc);
                    runOnMain(() -> {
                        if (!requestTag.equals(activeRequestTag)) return;
                        hideLoading(loadingView);
                        if (listener != null) {
                            listener.onLyricsLoaded(lrcFile, readyLrc);
                        }
                    });
                });
            } else {
                runOnMain(() -> {
                    if (!requestTag.equals(activeRequestTag)) return;
                    hideLoading(loadingView);
                    if (listener != null) {
                        listener.onLyricsLoaded(null, readyLrc);
                    }
                });
            }
            return;
        }

        fetchFromLrcLib(cleanedTitle, cleanedArtist, safeDurationMs, false, requestTag, syncedLyrics -> {
            if (!requestTag.equals(activeRequestTag)) return;

            if (syncedLyrics != null && !syncedLyrics.trim().isEmpty()) {
                cacheVault.encode(vaultKey, syncedLyrics);
                final File lrcFile = materializeFileIfRequested ? writeTempLrcFile(appCtx, requestTag, syncedLyrics) : null;
                runOnMain(() -> {
                    if (!requestTag.equals(activeRequestTag)) return;
                    hideLoading(loadingView);
                    if (listener != null) {
                        listener.onLyricsLoaded(lrcFile, syncedLyrics);
                    }
                });
            } else {
                runOnMain(() -> showNoLyrics(requestTag, listener, loadingView));
            }
        });
    }

    private static void fetchFromLrcLib(final String title, final String artist, final long durationMs, final boolean isRetry, final String requestTag, final OnRawLyricsFetchedListener rawListener) {
        if (!requestTag.equals(activeRequestTag)) return;

        final int targetSeconds = durationMs > 0L ? (int) (durationMs / 1000L) : 0;

        if (!artist.isEmpty() && targetSeconds > 0) {
            String getUrl = LRCLIB_BASE_URL + "/get?track_name=" + Uri.encode(title)
                    + "&artist_name=" + Uri.encode(artist)
                    + "&duration=" + targetSeconds;

            Request getRequest = new Request.Builder()
                    .url(getUrl)
                    .tag(requestTag)
                    .header("User-Agent", USER_AGENT)
                    .header("X-User-Agent", USER_AGENT)
                    .build();

            getClient().newCall(getRequest).enqueue(new Callback() {
                @Override
                public void onFailure(Call call, IOException e) {
                    if (!requestTag.equals(activeRequestTag)) return;
                    if (!isRetry) {
                        fetchFromLrcLib(title, artist, durationMs, true, requestTag, rawListener);
                    } else {
                        searchLrcLibFallback(title, artist, targetSeconds, false, requestTag, rawListener);
                    }
                }

                @Override
                public void onResponse(Call call, Response response) throws IOException {
                    try (Response res = response) {
                        if (!requestTag.equals(activeRequestTag)) return;

                        if (res.isSuccessful() && res.body() != null) {
                            try {
                                String responseData = res.body().string();
                                JSONObject item = new JSONObject(responseData);
                                if (item.has("syncedLyrics") && !item.isNull("syncedLyrics")) {
                                    String synced = item.getString("syncedLyrics");
                                    if (synced != null && !synced.trim().isEmpty()) {
                                        rawListener.onFetched(synced);
                                        return;
                                    }
                                }
                            } catch (Exception ignored) {}
                        }
                        searchLrcLibFallback(title, artist, targetSeconds, false, requestTag, rawListener);
                    }
                }
            });
        } else {
            searchLrcLibFallback(title, artist, targetSeconds, false, requestTag, rawListener);
        }
    }

    private static void searchLrcLibFallback(final String title, final String artist, final int targetSeconds, final boolean isRetry, final String requestTag, final OnRawLyricsFetchedListener rawListener) {
        if (!requestTag.equals(activeRequestTag)) return;

        String query = artist.isEmpty() ? title : (title + " " + artist);
        String searchUrl = LRCLIB_BASE_URL + "/search?q=" + Uri.encode(query);

        Request request = new Request.Builder()
                .url(searchUrl)
                .tag(requestTag)
                .header("User-Agent", USER_AGENT)
                .header("X-User-Agent", USER_AGENT)
                .build();

        getClient().newCall(request).enqueue(new Callback() {
            @Override
            public void onFailure(Call call, IOException e) {
                if (!requestTag.equals(activeRequestTag)) return;
                if (!isRetry) {
                    searchLrcLibFallback(title, artist, targetSeconds, true, requestTag, rawListener);
                } else {
                    rawListener.onFetched(null);
                }
            }

            @Override
            public void onResponse(Call call, Response response) throws IOException {
                try (Response res = response) {
                    if (!requestTag.equals(activeRequestTag)) return;

                    if (res.isSuccessful() && res.body() != null) {
                        try {
                            String responseData = res.body().string();
                            JSONArray results = new JSONArray(responseData);

                            String bestSyncedLyrics = null;
                            int bestDurationDiff = Integer.MAX_VALUE;
                            String fallbackLyrics = null;

                            for (int i = 0; i < results.length(); i++) {
                                JSONObject item = results.getJSONObject(i);
                                if (!item.has("syncedLyrics") || item.isNull("syncedLyrics")) continue;

                                String synced = item.getString("syncedLyrics");
                                if (synced == null || synced.trim().isEmpty()) continue;

                                if (fallbackLyrics == null) {
                                    fallbackLyrics = synced;
                                }

                                if (targetSeconds > 0 && item.has("duration") && !item.isNull("duration")) {
                                    int apiDuration = (int) Math.round(item.getDouble("duration"));
                                    int diff = Math.abs(apiDuration - targetSeconds);
                                    if (diff <= 4 && diff < bestDurationDiff) {
                                        bestDurationDiff = diff;
                                        bestSyncedLyrics = synced;
                                        if (diff == 0) break;
                                    }
                                }
                            }

                            rawListener.onFetched(bestSyncedLyrics != null ? bestSyncedLyrics : fallbackLyrics);
                            return;
                        } catch (Exception ignored) {}
                    }
                    rawListener.onFetched(null);
                }
            }
        });
    }

    private static File writeTempLrcFile(Context context, String requestTag, String syncedLyrics) {
        File file = new File(context.getCacheDir(), requestTag + ".lrc");
        try (FileOutputStream fos = new FileOutputStream(file)) {
            fos.write(syncedLyrics.getBytes(StandardCharsets.UTF_8));
            fos.flush();
            return file;
        } catch (Exception ignored) {
            return null;
        }
    }

    private static String cleanTitle(String input) {
        if (input == null) return "";
        String cleaned = AUDIO_EXT_SUFFIX_PATTERN.matcher(input).replaceAll("");
        cleaned = TITLE_BRACKET_NOISE_PATTERN.matcher(cleaned).replaceAll("");
        cleaned = TITLE_FEAT_SUFFIX_PATTERN.matcher(cleaned).replaceAll("").trim();
        return cleaned.isEmpty() ? input.trim() : cleaned;
    }

    private static String cleanArtist(String input) {
        if (input == null) return "";
        int commaIdx = input.indexOf(',');
        return (commaIdx >= 0 ? input.substring(0, commaIdx) : input).trim();
    }

    private static void resetPendingState() {
        activeRequestTag = "";
        cancelAllPendingCalls();
    }

    private static void cancelAllPendingCalls() {
        try {
            OkHttpClient client = getClient();
            for (Call call : client.dispatcher().queuedCalls()) {
                call.cancel();
            }
            for (Call call : client.dispatcher().runningCalls()) {
                call.cancel();
            }
        } catch (Exception ignored) {}
    }

    private static void runOnMain(Runnable action) {
        if (Looper.myLooper() == Looper.getMainLooper()) {
            action.run();
        } else {
            mainHandler.post(action);
        }
    }

    private static void showLoadingState(final ProgressBar loadingView) {
        runOnMain(() -> {
            if (loadingView != null) {
                loadingView.setVisibility(View.VISIBLE);
            }
        });
    }

    private static void hideLoading(final ProgressBar loadingView) {
        runOnMain(() -> {
            if (loadingView != null) {
                loadingView.setVisibility(View.GONE);
            }
        });
    }

    private static void showNoLyrics(final String requestTag, final OnLyricsLoadedListener listener, final ProgressBar loadingView) {
        runOnMain(() -> {
            if (!requestTag.isEmpty() && !requestTag.equals(activeRequestTag)) return;
            hideLoading(loadingView);
            if (listener != null) {
                listener.onLyricsLoaded(null, null);
            }
        });
    }
}
