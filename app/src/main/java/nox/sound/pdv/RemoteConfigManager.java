package nox.sound.pdv;

import android.content.Context;
import android.content.pm.PackageInfo;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import org.json.JSONObject;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.TimeUnit;

import okhttp3.Call;
import okhttp3.Callback;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.Response;

public final class RemoteConfigManager {

    private static final String CONFIG_ENDPOINT = "https://nox-config.hance-pdv.workers.dev/";

    public interface ConfigCallback {
        void onConfigLoaded(@NonNull ConfigData config);
        void onFetchFailed();
    }

    public static final class ConfigData {
        public final String versionName;
        public final String minVersionName;
        public final boolean isForceUpdate;
        public final String forceUpdateBelowVersion;
        public final String title;
        public final String message;
        public final String updateUrl;

        private ConfigData(
                String versionName,
                String minVersionName,
                boolean isForceUpdate,
                String forceUpdateBelowVersion,
                String title,
                String message,
                String updateUrl
        ) {
            this.versionName = versionName;
            this.minVersionName = minVersionName;
            this.isForceUpdate = isForceUpdate;
            this.forceUpdateBelowVersion = forceUpdateBelowVersion;
            this.title = title;
            this.message = message;
            this.updateUrl = updateUrl;
        }

        public static ConfigData fromJson(@NonNull JSONObject json) {
            return new ConfigData(
                    json.optString("version_name", "").trim(),
                    json.optString("min_version_name", "").trim(),
                    json.optBoolean("is_force_update", false),
                    json.optString("force_update_below_version", "").trim(),
                    json.optString("title", "New Update Available").trim(),
                    json.optString("message", "A new version of NOX is available.").trim(),
                    json.optString("update_url", "https://hance-pdv.github.io/").trim()
            );
        }

        public boolean isUpdateRequired(@Nullable String currentVersion) {
            if (currentVersion == null || currentVersion.trim().isEmpty()) {
                return false;
            }
            boolean belowLatest = !versionName.isEmpty() && compareVersions(currentVersion, versionName) < 0;
            boolean belowMin = !minVersionName.isEmpty() && compareVersions(currentVersion, minVersionName) < 0;
            return belowLatest || belowMin;
        }

        public boolean isForceUpdateRequired(@Nullable String currentVersion) {
            if (!isUpdateRequired(currentVersion)) {
                return false;
            }
            if (isForceUpdate) {
                return true;
            }
            if (forceUpdateBelowVersion.isEmpty()) {
                return false;
            }
            return compareVersions(currentVersion, forceUpdateBelowVersion) < 0;
        }
    }

    private static final Object LOCK = new Object();
    private static final List<ConfigCallback> PENDING_CALLBACKS = new ArrayList<>();
    private static volatile ConfigData currentConfig = null;
    private static boolean isFetching = false;

    private static final OkHttpClient HTTP_CLIENT = new OkHttpClient.Builder()
            .connectTimeout(4500, TimeUnit.MILLISECONDS)
            .readTimeout(4500, TimeUnit.MILLISECONDS)
            .callTimeout(4900, TimeUnit.MILLISECONDS)
            .retryOnConnectionFailure(true)
            .cache(null)
            .build();

    private RemoteConfigManager() {}

    public static void fetch(@NonNull Context context, @Nullable ConfigCallback callback) {
        fetch(context, true, callback);
    }

    public static void fetch(@NonNull Context context, boolean forceRefresh, @Nullable ConfigCallback callback) {
        ConfigData snapshot = null;
        synchronized (LOCK) {
            if (!forceRefresh) {
                snapshot = currentConfig;
            }
            if (snapshot == null) {
                if (callback != null) PENDING_CALLBACKS.add(callback);
                if (isFetching) return;
                isFetching = true;
            }
        }
        if (snapshot != null) {
            if (callback != null) callback.onConfigLoaded(snapshot);
            return;
        }

        Request request = new Request.Builder()
                .url(CONFIG_ENDPOINT)
                .header("User-Agent", "NoxSound-AndroidApp")
                .header("Cache-Control", "no-cache, no-store, must-revalidate")
                .header("Pragma", "no-cache")
                .build();

        HTTP_CLIENT.newCall(request).enqueue(new Callback() {
            @Override
            public void onFailure(@NonNull Call call, @NonNull IOException e) {
                dispatchResult(null);
            }

            @Override
            public void onResponse(@NonNull Call call, @NonNull Response response) {
                ConfigData parsed = null;
                try (Response res = response) {
                    if (res.isSuccessful() && res.body() != null) {
                        parsed = ConfigData.fromJson(new JSONObject(res.body().string().trim()));
                    }
                } catch (Exception ignored) {}
                dispatchResult(parsed);
            }
        });
    }

    @Nullable
    public static ConfigData getCachedConfig() {
        return currentConfig;
    }

    public static void clearCache() {
        synchronized (LOCK) {
            currentConfig = null;
        }
    }

    @NonNull
    public static String getInstalledVersionName(@NonNull Context context) {
        try {
            PackageInfo pInfo = context.getPackageManager().getPackageInfo(context.getPackageName(), 0);
            if (pInfo != null && pInfo.versionName != null) {
                return pInfo.versionName.trim();
            }
        } catch (Exception ignored) {}
        return "";
    }

    public static int compareVersions(@Nullable String v1, @Nullable String v2) {
        if (v1 == null || v2 == null) return 0;
        String[] parts1 = v1.trim().replaceFirst("^[vV]", "").split("-", 2)[0].split("\\.");
        String[] parts2 = v2.trim().replaceFirst("^[vV]", "").split("-", 2)[0].split("\\.");
        int length = Math.max(parts1.length, parts2.length);
        for (int i = 0; i < length; i++) {
            int p1 = i < parts1.length ? parsePart(parts1[i]) : 0;
            int p2 = i < parts2.length ? parsePart(parts2[i]) : 0;
            if (p1 != p2) return p1 < p2 ? -1 : 1;
        }
        return 0;
    }

    private static int parsePart(@NonNull String part) {
        String digits = part.replaceAll("[^0-9]", "");
        if (digits.isEmpty()) return 0;
        try {
            return Integer.parseInt(digits);
        } catch (NumberFormatException e) {
            return 0;
        }
    }

    private static void dispatchResult(@Nullable ConfigData parsed) {
        List<ConfigCallback> listeners;
        synchronized (LOCK) {
            if (parsed != null) currentConfig = parsed;
            isFetching = false;
            listeners = new ArrayList<>(PENDING_CALLBACKS);
            PENDING_CALLBACKS.clear();
        }

        for (ConfigCallback cb : listeners) {
            if (parsed != null) cb.onConfigLoaded(parsed);
            else cb.onFetchFailed();
        }
    }
}
