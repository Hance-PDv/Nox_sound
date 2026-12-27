package nox.sound.pdv;

import android.app.Activity;
import android.app.PendingIntent;
import android.app.RecoverableSecurityException;
import android.content.ContentResolver;
import android.content.ContentUris;
import android.content.Context;
import android.content.IntentSender;
import android.net.Uri;
import android.os.Build;
import android.provider.MediaStore;
import android.widget.Toast;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.WeakHashMap;

public class MusicCache {

    private static final String FILE_NAME = "cached_songs.json";
    public static final int REQUEST_DELETE_LOCAL_SONG = 9401;

    private static final WeakHashMap<Activity, Runnable> LOCAL_RELOAD_CALLBACKS = new WeakHashMap<>();
    private static final WeakHashMap<Activity, ArrayList<HashMap<String, Object>>> PENDING_LOCAL_DELETES = new WeakHashMap<>();

    public interface DeleteCallback {
        void onDeleted();
        void onConfirmationRequired(IntentSender intentSender);
        void onFailed(String reason);
    }

    public static void registerLocalReloadCallback(Activity activity, Runnable reloadRunnable) {
        if (activity != null && reloadRunnable != null) {
            LOCAL_RELOAD_CALLBACKS.put(activity, reloadRunnable);
        }
    }

    public static void deleteLocalSongsBatch(
            final Activity activity,
            final ArrayList<HashMap<String, Object>> songs,
            final Runnable onDone
    ) {
        if (activity == null || songs == null || songs.isEmpty()) return;

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R && songs.size() > 1) {
            ArrayList<Uri> uris = new ArrayList<>();
            for (HashMap<String, Object> s : songs) {
                Uri u = resolveSongMediaUri(activity, s);
                if (u != null) uris.add(u);
            }
            if (!uris.isEmpty()) {
                try {
                    PendingIntent pi = MediaStore.createDeleteRequest(activity.getContentResolver(), uris);
                    PENDING_LOCAL_DELETES.put(activity, new ArrayList<>(songs));
                    activity.startIntentSenderForResult(
                            pi.getIntentSender(),
                            REQUEST_DELETE_LOCAL_SONG,
                            null, 0, 0, 0
                    );
                    return;
                } catch (Exception ignored) {}
            }
        }

        deleteLocalSongsSequential(activity, new ArrayList<>(songs), 0, onDone);
    }

    private static void deleteLocalSongsSequential(
            final Activity activity,
            final ArrayList<HashMap<String, Object>> queue,
            final int idx,
            final Runnable onDone
    ) {
        if (idx >= queue.size()) {
            reloadLocalSongs(activity);
            if (onDone != null) onDone.run();
            return;
        }

        final HashMap<String, Object> current = queue.get(idx);
        deleteLocalSongWithoutWritePermission(activity, current, new DeleteCallback() {
            @Override
            public void onDeleted() {
                deleteLocalSongsSequential(activity, queue, idx + 1, onDone);
            }

            @Override
            public void onConfirmationRequired(IntentSender intentSender) {
                ArrayList<HashMap<String, Object>> remaining = new ArrayList<>(queue.subList(idx, queue.size()));
                PENDING_LOCAL_DELETES.put(activity, remaining);
                try {
                    activity.startIntentSenderForResult(
                            intentSender,
                            REQUEST_DELETE_LOCAL_SONG,
                            null, 0, 0, 0
                    );
                } catch (Exception e) {
                    Toast.makeText(activity, "Unable to open delete prompt", Toast.LENGTH_SHORT).show();
                }
            }

            @Override
            public void onFailed(String reason) {
                if ("Requires Android 10+ without WRITE_EXTERNAL_STORAGE".equals(reason)) {
                    Toast.makeText(activity, "Deleting shared local files requires Android 10+", Toast.LENGTH_SHORT).show();
                } else {
                    Toast.makeText(activity, "Could not delete local track", Toast.LENGTH_SHORT).show();
                }
                deleteLocalSongsSequential(activity, queue, idx + 1, onDone);
            }
        });
    }

    public static void handleLocalDeleteActivityResult(Activity activity, int requestCode, int resultCode) {
        if (activity == null || requestCode != REQUEST_DELETE_LOCAL_SONG) return;
        ArrayList<HashMap<String, Object>> pending = PENDING_LOCAL_DELETES.remove(activity);
        if (resultCode == Activity.RESULT_OK && pending != null) {
            for (HashMap<String, Object> item : pending) {
                removeSongFromCache(activity, item);
            }
            ArrayList<HashMap<String, Object>> updatedList = reloadLocalSongs(activity);
            Runnable reload = LOCAL_RELOAD_CALLBACKS.get(activity);
            if (reload != null) {
                activity.runOnUiThread(reload);
            } else if (updatedList != null) {
                // في حال عدم تسجيل callback، يتم تحديث الكاش على الأقل
            }
        }
    }

    public static ArrayList<HashMap<String, Object>> reloadLocalSongs(Context context) {
        if (context == null) return new ArrayList<>();
        ArrayList<HashMap<String, Object>> freshList = MusicFetcher.getAudioFiles(context);
        saveSongs(context, freshList);
        return freshList;
    }

    public static Uri resolveSongMediaUri(Context context, HashMap<String, Object> song) {
        if (context == null || song == null) return null;

        Object uriObj = song.get("media_uri");
        if (uriObj != null && !uriObj.toString().trim().isEmpty()) {
            try {
                return Uri.parse(uriObj.toString().trim());
            } catch (Exception ignored) {}
        }

        Object idObj = song.get("media_id");
        if (idObj != null) {
            try {
                long mediaId = Long.parseLong(idObj.toString().trim());
                if (mediaId > 0L) {
                    return ContentUris.withAppendedId(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, mediaId);
                }
            } catch (Exception ignored) {}
        }

        String path = song.get("path") != null ? song.get("path").toString().trim() : "";
        if (!path.isEmpty()) {
            try (CursorLookupResult lookup = queryUriByPath(context, path)) {
                if (lookup != null && lookup.uri != null) {
                    return lookup.uri;
                }
            } catch (Exception ignored) {}
        }
        return null;
    }

    private static CursorLookupResult queryUriByPath(Context context, String path) {
        ContentResolver resolver = context.getContentResolver();
        Uri baseUri = MediaStore.Audio.Media.EXTERNAL_CONTENT_URI;
        try (android.database.Cursor c = resolver.query(
                baseUri,
                new String[]{MediaStore.Audio.Media._ID},
                MediaStore.Audio.Media.DATA + "=?",
                new String[]{path},
                null
        )) {
            if (c != null && c.moveToFirst()) {
                long id = c.getLong(c.getColumnIndexOrThrow(MediaStore.Audio.Media._ID));
                return new CursorLookupResult(ContentUris.withAppendedId(baseUri, id));
            }
        } catch (Exception ignored) {}
        return null;
    }

    private static class CursorLookupResult implements AutoCloseable {
        final Uri uri;
        CursorLookupResult(Uri uri) { this.uri = uri; }
        @Override public void close() {}
    }

    public static void deleteLocalSongWithoutWritePermission(
            Activity activity,
            HashMap<String, Object> song,
            DeleteCallback callback
    ) {
        if (activity == null || song == null) {
            if (callback != null) callback.onFailed("Invalid song");
            return;
        }

        Uri mediaUri = resolveSongMediaUri(activity, song);

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            if (mediaUri == null) {
                if (callback != null) callback.onFailed("MediaStore URI not found");
                return;
            }
            try {
                List<Uri> uris = Collections.singletonList(mediaUri);
                PendingIntent pendingIntent = MediaStore.createDeleteRequest(activity.getContentResolver(), uris);
                if (callback != null) {
                    callback.onConfirmationRequired(pendingIntent.getIntentSender());
                }
            } catch (Exception e) {
                if (callback != null) callback.onFailed(e.getMessage() != null ? e.getMessage() : "Delete request failed");
            }
            return;
        }

        if (Build.VERSION.SDK_INT == Build.VERSION_CODES.Q) {
            if (mediaUri == null) {
                if (callback != null) callback.onFailed("MediaStore URI not found");
                return;
            }
            try {
                int deleted = activity.getContentResolver().delete(mediaUri, null, null);
                if (deleted > 0) {
                    removeSongFromCache(activity, song);
                    if (callback != null) callback.onDeleted();
                } else {
                    if (callback != null) callback.onFailed("Could not delete file");
                }
            } catch (SecurityException se) {
                if (se instanceof RecoverableSecurityException) {
                    RecoverableSecurityException rse = (RecoverableSecurityException) se;
                    if (callback != null) {
                        callback.onConfirmationRequired(rse.getUserAction().getActionIntent().getIntentSender());
                    }
                } else {
                    if (callback != null) callback.onFailed("Permission denied by system");
                }
            } catch (Exception e) {
                if (callback != null) callback.onFailed(e.getMessage() != null ? e.getMessage() : "Delete failed");
            }
            return;
        }

        if (callback != null) {
            callback.onFailed("Requires Android 10+ without WRITE_EXTERNAL_STORAGE");
        }
    }

    public static void removeSongFromCache(Context context, HashMap<String, Object> targetSong) {
        if (context == null || targetSong == null) return;
        ArrayList<HashMap<String, Object>> current = getSavedSongs(context);
        if (current.isEmpty()) return;

        String targetPath = targetSong.get("path") != null ? targetSong.get("path").toString().trim() : "";
        String targetUri = targetSong.get("media_uri") != null ? targetSong.get("media_uri").toString().trim() : "";

        ArrayList<HashMap<String, Object>> updated = new ArrayList<>();
        for (HashMap<String, Object> item : current) {
            String p = item.get("path") != null ? item.get("path").toString().trim() : "";
            String u = item.get("media_uri") != null ? item.get("media_uri").toString().trim() : "";

            boolean matchPath = !targetPath.isEmpty() && targetPath.equals(p);
            boolean matchUri = !targetUri.isEmpty() && targetUri.equals(u);
            if (!matchPath && !matchUri) {
                updated.add(item);
            }
        }
        saveSongs(context, updated);
    }

    public static ArrayList<HashMap<String, Object>> getSongs(Context context) {
        ArrayList<HashMap<String, Object>> cachedList = getSavedSongs(context);
        ArrayList<HashMap<String, Object>> freshList = MusicFetcher.getAudioFiles(context);

        if (cachedList.isEmpty() || freshList.size() != cachedList.size()) {
            saveSongs(context, freshList);
            return freshList;
        }

        for (HashMap<String, Object> song : cachedList) {
            String path = song.get("path") != null ? song.get("path").toString() : "";
            if (!path.isEmpty() && !new File(path).exists()) {
                saveSongs(context, freshList);
                return freshList;
            }
        }

        return cachedList;
    }

    public static void refreshCache(final Context context) {
        if (context == null) return;

        new Thread(new Runnable() {
            @Override
            public void run() {
                ArrayList<HashMap<String, Object>> freshList = MusicFetcher.getAudioFiles(context);
                saveSongs(context, freshList);
            }
        }).start();
    }

    public static void saveSongs(Context context, ArrayList<HashMap<String, Object>> list) {
        if (context == null) return;

        File file = new File(context.getFilesDir(), FILE_NAME);

        if (list == null || list.isEmpty()) {
            if (file.exists()) {
                file.delete();
            }
            return;
        }

        try {
            JSONArray jsonArray = new JSONArray();
            for (HashMap<String, Object> map : list) {
                JSONObject jsonObject = new JSONObject();
                for (String key : map.keySet()) {
                    jsonObject.put(key, map.get(key));
                }
                jsonArray.put(jsonObject);
            }
            try (FileOutputStream fos = new FileOutputStream(file)) {
                fos.write(jsonArray.toString().getBytes(StandardCharsets.UTF_8));
            }
        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    public static ArrayList<HashMap<String, Object>> getSavedSongs(Context context) {
        ArrayList<HashMap<String, Object>> list = new ArrayList<>();
        if (context == null) return list;

        File file = new File(context.getFilesDir(), FILE_NAME);
        if (!file.exists()) return list;

        try (FileInputStream fis = new FileInputStream(file)) {
            byte[] data = new byte[(int) file.length()];
            fis.read(data);
            String jsonString = new String(data, StandardCharsets.UTF_8);

            JSONArray jsonArray = new JSONArray(jsonString);
            for (int i = 0; i < jsonArray.length(); i++) {
                JSONObject jsonObject = jsonArray.getJSONObject(i);
                HashMap<String, Object> map = new HashMap<>();

                Iterator<String> keys = jsonObject.keys();
                while (keys.hasNext()) {
                    String key = keys.next();
                    map.put(key, jsonObject.get(key));
                }

                String path = map.get("path") != null ? map.get("path").toString() : "";
                if (!path.isEmpty() && new File(path).exists()) {
                    list.add(map);
                }
            }
        } catch (Exception e) {
            e.printStackTrace();
        }

        return list;
    }
}
