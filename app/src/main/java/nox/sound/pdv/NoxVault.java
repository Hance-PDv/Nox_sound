package nox.sound.pdv;

import android.content.Context;
import android.content.SharedPreferences;
import android.os.Build;
import android.security.keystore.KeyGenParameterSpec;
import android.security.keystore.KeyProperties;
import android.util.Base64;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.tencent.mmkv.MMKV;

import java.nio.charset.StandardCharsets;
import java.security.KeyStore;
import java.security.SecureRandom;

import javax.crypto.Cipher;
import javax.crypto.KeyGenerator;
import javax.crypto.SecretKey;
import javax.crypto.spec.GCMParameterSpec;

public final class NoxVault {

    private static final String KEYSTORE_ALIAS = "nox_sound_mmkv_master_key";
    private static final String KEY_PREFS = "nox_vault_bootstrap";
    private static final String KEY_ENCRYPTED_SECRET = "enc_mmkv_key";
    private static final String KEY_IV = "enc_mmkv_iv";

    private static final String SESSION_VAULT_ID = "nox_encrypted_session";
    private static final String CACHE_VAULT_ID = "nox_fast_cache";
    private static final String PREFS_VAULT_ID = "nox_user_prefs";

    private static volatile boolean initialized = false;
    private static MMKV sessionVault;
    private static MMKV cacheVault;
    private static MMKV prefsVault;

    private NoxVault() {}

    public static synchronized void init(@NonNull Context context) {
        if (initialized) return;
        Context appCtx = context.getApplicationContext();

        MMKV.initialize(appCtx);

        int mode = MMKV.MULTI_PROCESS_MODE;
        String cryptKey = getOrCreateCryptKey(appCtx);

        sessionVault = MMKV.mmkvWithID(SESSION_VAULT_ID, mode, cryptKey);
        cacheVault = MMKV.mmkvWithID(CACHE_VAULT_ID, mode);
        prefsVault = MMKV.mmkvWithID(PREFS_VAULT_ID, mode);

        initialized = true;
    }

    @NonNull
    public static MMKV session(@NonNull Context context) {
        if (!initialized) init(context);
        return sessionVault;
    }

    @NonNull
    public static MMKV cache(@NonNull Context context) {
        if (!initialized) init(context);
        return cacheVault;
    }

    @NonNull
    public static MMKV prefs(@NonNull Context context) {
        if (!initialized) init(context);
        return prefsVault;
    }

    public static void migrateSessionFromPrefs(@NonNull Context context, @NonNull String oldPrefsName) {
        MMKV vault = session(context);
        String migrationFlag = "migrated_" + oldPrefsName;
        if (vault.decodeBool(migrationFlag, false)) return;

        SharedPreferences oldPrefs = context.getSharedPreferences(oldPrefsName, Context.MODE_PRIVATE);
        if (oldPrefs != null && !oldPrefs.getAll().isEmpty()) {
            vault.importFromSharedPreferences(oldPrefs);
            oldPrefs.edit().clear().apply();
        }
        vault.encode(migrationFlag, true);
    }

    public static void clearSession(@NonNull Context context) {
        session(context).clearAll();
    }

    public static void clearCache(@NonNull Context context) {
        cache(context).clearAll();
    }

    public static void clearPrefs(@NonNull Context context) {
        prefs(context).clearAll();
    }

    @NonNull
    private static String getOrCreateCryptKey(@NonNull Context context) {
        SharedPreferences prefs = context.getSharedPreferences(KEY_PREFS, Context.MODE_PRIVATE);
        String savedEnc = prefs.getString(KEY_ENCRYPTED_SECRET, null);
        String savedIv = prefs.getString(KEY_IV, null);

        if (savedEnc != null && savedIv != null) {
            String decrypted = decryptWithKeystore(savedEnc, savedIv);
            if (decrypted != null && decrypted.length() == 16) {
                return decrypted;
            }
        }

        String fresh16CharKey = generateRandomAsciiKey(16);
        encryptAndSaveWithKeystore(prefs, fresh16CharKey);
        return fresh16CharKey;
    }

    @NonNull
    private static String generateRandomAsciiKey(int length) {
        String chars = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789@#";
        SecureRandom random = new SecureRandom();
        StringBuilder sb = new StringBuilder(length);
        for (int i = 0; i < length; i++) {
            sb.append(chars.charAt(random.nextInt(chars.length())));
        }
        return sb.toString();
    }

    private static void encryptAndSaveWithKeystore(@NonNull SharedPreferences prefs, @NonNull String plainKey) {
        try {
            SecretKey secretKey = getOrCreateMasterKey();
            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(Cipher.ENCRYPT_MODE, secretKey);

            byte[] iv = cipher.getIV();
            byte[] cipherBytes = cipher.doFinal(plainKey.getBytes(StandardCharsets.UTF_8));

            prefs.edit()
                    .putString(KEY_ENCRYPTED_SECRET, Base64.encodeToString(cipherBytes, Base64.NO_WRAP))
                    .putString(KEY_IV, Base64.encodeToString(iv, Base64.NO_WRAP))
                    .apply();
        } catch (Exception ignored) {
            prefs.edit()
                    .putString(KEY_ENCRYPTED_SECRET, Base64.encodeToString(plainKey.getBytes(StandardCharsets.UTF_8), Base64.NO_WRAP))
                    .putString(KEY_IV, "FALLBACK")
                    .apply();
        }
    }

    @Nullable
    private static String decryptWithKeystore(@NonNull String encBase64, @NonNull String ivBase64) {
        try {
            byte[] data = Base64.decode(encBase64, Base64.NO_WRAP);
            if ("FALLBACK".equals(ivBase64)) {
                return new String(data, StandardCharsets.UTF_8);
            }
            byte[] iv = Base64.decode(ivBase64, Base64.NO_WRAP);
            SecretKey secretKey = getOrCreateMasterKey();

            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(Cipher.DECRYPT_MODE, secretKey, new GCMParameterSpec(128, iv));
            byte[] plainBytes = cipher.doFinal(data);
            return new String(plainBytes, StandardCharsets.UTF_8);
        } catch (Exception e) {
            return null;
        }
    }

    @NonNull
    private static SecretKey getOrCreateMasterKey() throws Exception {
        KeyStore keyStore = KeyStore.getInstance("AndroidKeyStore");
        keyStore.load(null);

        if (keyStore.containsAlias(KEYSTORE_ALIAS)) {
            KeyStore.Entry entry = keyStore.getEntry(KEYSTORE_ALIAS, null);
            if (entry instanceof KeyStore.SecretKeyEntry) {
                return ((KeyStore.SecretKeyEntry) entry).getSecretKey();
            }
        }

        KeyGenerator keyGenerator = KeyGenerator.getInstance(
                KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore");

        KeyGenParameterSpec.Builder builder = new KeyGenParameterSpec.Builder(
                KEYSTORE_ALIAS,
                KeyProperties.PURPOSE_ENCRYPT | KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256);

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            builder.setUnlockedDeviceRequired(false);
        }

        keyGenerator.init(builder.build());
        return keyGenerator.generateKey();
    }
}
