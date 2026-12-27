package nox.sound.pdv;

import android.content.Context;
import android.content.SharedPreferences;

import androidx.annotation.Nullable;

import com.tencent.mmkv.MMKV;

public class PlaybackStateManager {

    private static final String LEGACY_PREF_NAME = "MFlowPrefs";
    private static final String KEY_MIGRATED_STATE = "migrated_playback_state_v1";

    private static final String KEY_LAST_INDEX = "playback_last_index";
    private static final String KEY_LAST_POSITION = "playback_last_position";
    private static final String KEY_LAST_POSITION_LONG = "playback_last_position_long";
    private static final String KEY_LAST_TRACK_KEY = "playback_last_track_key";
    private static final String KEY_LAST_DURATION = "playback_last_duration";
    private static final String KEY_LAST_UPDATED_AT = "playback_last_updated_at";
    private static final String KEY_REPEAT_MODE = "playback_repeat_mode";

    @Nullable
    private final MMKV prefs;

    public PlaybackStateManager(Context context) {
        Context appCtx = context != null ? context.getApplicationContext() : null;
        MMKV resolved = null;
        if (appCtx != null) {
            try {
                resolved = NoxVault.prefs(appCtx);
            } catch (Exception ignored) {}
        }
        this.prefs = resolved;
        if (appCtx != null && this.prefs != null) {
            migrateLegacyStateIfNeeded(appCtx);
        }
    }

    private void migrateLegacyStateIfNeeded(Context appCtx) {
        if (prefs == null) return;
        try {
            if (!prefs.decodeBool(KEY_MIGRATED_STATE, false)) {
                try {
                    SharedPreferences old = appCtx.getSharedPreferences(LEGACY_PREF_NAME, Context.MODE_PRIVATE);
                    if (old != null && !old.getAll().isEmpty()) {
                        if (old.contains("last_index")) {
                            prefs.encode(KEY_LAST_INDEX, old.getInt("last_index", -1));
                        }
                        if (old.contains("last_position")) {
                            long pos = Math.max(0L, old.getInt("last_position", 0));
                            prefs.encode(KEY_LAST_POSITION_LONG, pos);
                        }
                        if (old.contains("repeat_mode")) {
                            prefs.encode(KEY_REPEAT_MODE, old.getInt("repeat_mode", 0) == 1 ? 1 : 0);
                        }
                        old.edit().clear().apply();
                    }
                } catch (Exception ignored) {}
                prefs.encode(KEY_MIGRATED_STATE, true);
            }
            if (!prefs.containsKey(KEY_LAST_POSITION_LONG) && prefs.containsKey(KEY_LAST_POSITION)) {
                long legacyPos = Math.max(0L, prefs.decodeInt(KEY_LAST_POSITION, 0));
                prefs.encode(KEY_LAST_POSITION_LONG, legacyPos);
                prefs.removeValueForKey(KEY_LAST_POSITION);
            }
        } catch (Exception ignored) {}
    }

    public void savePlaybackState(int index, int position) {
        savePlaybackState(index, (long) position, null, 0L);
    }

    public void savePlaybackState(int index, long position) {
        savePlaybackState(index, position, null, 0L);
    }

    public void savePlaybackState(int index, long position, @Nullable String trackKey, long duration) {
        if (prefs == null || index < 0) return;
        try {
            prefs.encode(KEY_LAST_INDEX, index);
            prefs.encode(KEY_LAST_POSITION_LONG, Math.max(0L, position));
            if (trackKey != null && !trackKey.isEmpty()) {
                prefs.encode(KEY_LAST_TRACK_KEY, trackKey);
            }
            if (duration > 0L) {
                prefs.encode(KEY_LAST_DURATION, duration);
            }
            prefs.encode(KEY_LAST_UPDATED_AT, System.currentTimeMillis());
        } catch (Exception ignored) {}
    }

    public int getLastIndex() {
        if (prefs == null) return -1;
        try {
            return prefs.decodeInt(KEY_LAST_INDEX, -1);
        } catch (Exception ignored) {
            return -1;
        }
    }

    public int getLastPosition() {
        return (int) Math.min(getLastPositionLong(), Integer.MAX_VALUE);
    }

    public long getLastPositionLong() {
        if (prefs == null) return 0L;
        try {
            if (prefs.containsKey(KEY_LAST_POSITION_LONG)) {
                return Math.max(0L, prefs.decodeLong(KEY_LAST_POSITION_LONG, 0L));
            }
            return Math.max(0L, prefs.decodeInt(KEY_LAST_POSITION, 0));
        } catch (Exception ignored) {
            return 0L;
        }
    }

    public String getLastTrackKey() {
        if (prefs == null) return "";
        try {
            String key = prefs.decodeString(KEY_LAST_TRACK_KEY, "");
            return key != null ? key : "";
        } catch (Exception ignored) {
            return "";
        }
    }

    public long getLastDuration() {
        if (prefs == null) return 0L;
        try {
            return Math.max(0L, prefs.decodeLong(KEY_LAST_DURATION, 0L));
        } catch (Exception ignored) {
            return 0L;
        }
    }

    public void clearSavedPosition() {
        if (prefs == null) return;
        try {
            prefs.removeValuesForKeys(new String[]{KEY_LAST_POSITION, KEY_LAST_POSITION_LONG});
        } catch (Exception ignored) {}
    }

    public void saveRepeatMode(int mode) {
        if (prefs == null) return;
        try {
            prefs.encode(KEY_REPEAT_MODE, mode == 1 ? 1 : 0);
        } catch (Exception ignored) {}
    }

    public int getRepeatMode() {
        if (prefs == null) return 0;
        try {
            return prefs.decodeInt(KEY_REPEAT_MODE, 0) == 1 ? 1 : 0;
        } catch (Exception ignored) {
            return 0;
        }
    }

    public boolean isRepeatEnabled() {
        return getRepeatMode() == 1;
    }

    public void flush() {
        if (prefs == null) return;
        try {
            prefs.sync();
        } catch (Throwable ignored) {}
    }

    public void clearPlaybackState() {
        if (prefs == null) return;
        try {
            prefs.removeValuesForKeys(new String[]{
                    KEY_LAST_INDEX,
                    KEY_LAST_POSITION,
                    KEY_LAST_POSITION_LONG,
                    KEY_LAST_TRACK_KEY,
                    KEY_LAST_DURATION,
                    KEY_LAST_UPDATED_AT
            });
            flush();
        } catch (Exception ignored) {}
    }

    public void clearAll() {
        if (prefs == null) return;
        try {
            prefs.removeValuesForKeys(new String[]{
                    KEY_LAST_INDEX,
                    KEY_LAST_POSITION,
                    KEY_LAST_POSITION_LONG,
                    KEY_LAST_TRACK_KEY,
                    KEY_LAST_DURATION,
                    KEY_LAST_UPDATED_AT,
                    KEY_REPEAT_MODE
            });
            flush();
        } catch (Exception ignored) {}
    }
}
