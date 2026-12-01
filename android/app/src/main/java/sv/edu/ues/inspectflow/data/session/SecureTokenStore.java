package sv.edu.ues.inspectflow.data.session;

import android.content.SharedPreferences;
import android.security.keystore.KeyGenParameterSpec;
import android.security.keystore.KeyProperties;
import android.util.Base64;
import android.util.Log;

import java.nio.charset.StandardCharsets;
import java.security.KeyStore;

import javax.crypto.Cipher;
import javax.crypto.KeyGenerator;
import javax.crypto.SecretKey;
import javax.crypto.spec.GCMParameterSpec;

/**
 * Guarda el token JWT cifrado con AES-256/GCM. La llave vive en el Android Keystore
 * (no se puede extraer del dispositivo), por lo que el token nunca se almacena en texto plano.
 */
public final class SecureTokenStore {

    private static final String TAG = "SecureTokenStore";
    private static final String KEYSTORE = "AndroidKeyStore";
    private static final String KEY_ALIAS = "inspectflow_session_key";
    private static final String TRANSFORMATION = "AES/GCM/NoPadding";
    private static final String PREF_IV = "token_iv";
    private static final String PREF_DATA = "token_data";

    private final SharedPreferences prefs;

    public SecureTokenStore(SharedPreferences prefs) {
        this.prefs = prefs;
    }

    public void save(String token) {
        if (token == null) {
            clear();
            return;
        }
        try {
            Cipher cipher = Cipher.getInstance(TRANSFORMATION);
            cipher.init(Cipher.ENCRYPT_MODE, getOrCreateKey());
            byte[] encrypted = cipher.doFinal(token.getBytes(StandardCharsets.UTF_8));
            prefs.edit()
                    .putString(PREF_IV, Base64.encodeToString(cipher.getIV(), Base64.NO_WRAP))
                    .putString(PREF_DATA, Base64.encodeToString(encrypted, Base64.NO_WRAP))
                    .apply();
        } catch (Exception e) {
            Log.e(TAG, "No se pudo cifrar el token", e);
            clear();
        }
    }

    public String load() {
        String iv = prefs.getString(PREF_IV, null);
        String data = prefs.getString(PREF_DATA, null);
        if (iv == null || data == null) {
            return null;
        }
        try {
            Cipher cipher = Cipher.getInstance(TRANSFORMATION);
            cipher.init(Cipher.DECRYPT_MODE, getOrCreateKey(),
                    new GCMParameterSpec(128, Base64.decode(iv, Base64.NO_WRAP)));
            byte[] plain = cipher.doFinal(Base64.decode(data, Base64.NO_WRAP));
            return new String(plain, StandardCharsets.UTF_8);
        } catch (Exception e) {
            Log.w(TAG, "No se pudo descifrar el token; se descarta la sesión", e);
            clear();
            return null;
        }
    }

    public void clear() {
        prefs.edit().remove(PREF_IV).remove(PREF_DATA).apply();
    }

    private SecretKey getOrCreateKey() throws Exception {
        KeyStore keyStore = KeyStore.getInstance(KEYSTORE);
        keyStore.load(null);
        if (keyStore.containsAlias(KEY_ALIAS)) {
            KeyStore.SecretKeyEntry entry = (KeyStore.SecretKeyEntry) keyStore.getEntry(KEY_ALIAS, null);
            return entry.getSecretKey();
        }
        KeyGenerator generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, KEYSTORE);
        generator.init(new KeyGenParameterSpec.Builder(KEY_ALIAS,
                KeyProperties.PURPOSE_ENCRYPT | KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256)
                .build());
        return generator.generateKey();
    }
}
