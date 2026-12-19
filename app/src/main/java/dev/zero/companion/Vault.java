package dev.zero.companion;

import android.content.Context;
import android.content.SharedPreferences;
import android.security.keystore.KeyGenParameterSpec;
import android.security.keystore.KeyProperties;
import android.util.Base64;
import java.nio.charset.StandardCharsets;
import java.security.KeyStore;
import java.util.Arrays;
import javax.crypto.Cipher;
import javax.crypto.KeyGenerator;
import javax.crypto.SecretKey;
import javax.crypto.spec.GCMParameterSpec;

/** Private encrypted storage. No key or conversation is bundled in the APK. */
final class Vault {
    private final SharedPreferences prefs;
    private static final String ALIAS = "zero-local-v1";
    Vault(Context context) { prefs = context.getSharedPreferences("zero-vault", Context.MODE_PRIVATE); }
    private SecretKey key() throws Exception {
        KeyStore ks = KeyStore.getInstance("AndroidKeyStore");
        ks.load(null);
        if (!ks.containsAlias(ALIAS)) {
            KeyGenerator generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore");
            generator.init(new KeyGenParameterSpec.Builder(ALIAS, KeyProperties.PURPOSE_ENCRYPT | KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM).setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256).build());
            generator.generateKey();
        }
        return (SecretKey) ks.getKey(ALIAS, null);
    }
    String get(String name, String fallback) throws Exception {
        synchronized (Vault.class) {
            String saved = prefs.getString(name, null);
            if (saved == null) return fallback;
            byte[] bytes = Base64.decode(saved, Base64.NO_WRAP);
            if (bytes.length < 29) throw new IllegalStateException("Stored data could not be read.");
            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(Cipher.DECRYPT_MODE, key(), new GCMParameterSpec(128, Arrays.copyOfRange(bytes, 0, 12)));
            return new String(cipher.doFinal(Arrays.copyOfRange(bytes, 12, bytes.length)), StandardCharsets.UTF_8);
        }
    }
    void put(String name, String value) throws Exception {
        synchronized (Vault.class) {
            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(Cipher.ENCRYPT_MODE, key());
            byte[] encrypted = cipher.doFinal(value.getBytes(StandardCharsets.UTF_8));
            byte[] output = new byte[12 + encrypted.length];
            System.arraycopy(cipher.getIV(), 0, output, 0, 12);
            System.arraycopy(encrypted, 0, output, 12, encrypted.length);
            if (!prefs.edit().putString(name, Base64.encodeToString(output, Base64.NO_WRAP)).commit())
                throw new IllegalStateException("Your phone could not save this change.");
        }
    }
    void clear() throws Exception { synchronized (Vault.class) { if(!prefs.edit().clear().commit())throw new IllegalStateException("Your phone could not erase local data. Please try again."); } }
}
