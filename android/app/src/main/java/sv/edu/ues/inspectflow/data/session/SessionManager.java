package sv.edu.ues.inspectflow.data.session;

import android.content.Context;
import android.content.SharedPreferences;

import androidx.appcompat.app.AppCompatDelegate;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;

import sv.edu.ues.inspectflow.data.remote.dto.UserDto;
import sv.edu.ues.inspectflow.domain.Roles;

/**
 * Sesión del usuario y preferencias de la app.
 * El token se guarda cifrado ({@link SecureTokenStore}); el resto son datos no sensibles.
 */
public final class SessionManager {

    private static final String PREFS = "inspectflow_session";
    private static final String KEY_USER_ID = "user_id";
    private static final String KEY_NAME = "user_name";
    private static final String KEY_EMAIL = "user_email";
    private static final String KEY_ROLE = "user_role";
    private static final String KEY_EXPIRES = "token_expires";
    private static final String KEY_EXPIRED = "session_expired";
    private static final String KEY_LAST_SYNC = "last_sync";
    private static final String KEY_LAST_SYNC_OK = "last_sync_ok";
    private static final String KEY_LAST_SYNC_MSG = "last_sync_msg";
    private static final String KEY_OFFLINE = "offline_mode";
    private static final String KEY_THEME = "theme_mode";
    private static final String KEY_CURSOR_PREFIX = "cursor_";
    /** Cuenta dueña de los datos guardados en Room (se conserva al salir con cambios pendientes). */
    private static final String KEY_DATA_OWNER_ID = "data_owner_id";
    private static final String KEY_DATA_OWNER_EMAIL = "data_owner_email";

    private final SharedPreferences prefs;
    private final SecureTokenStore tokenStore;
    private volatile String cachedToken;
    private final MutableLiveData<Boolean> sessionExpired = new MutableLiveData<>(false);
    private final MutableLiveData<Boolean> offlineMode = new MutableLiveData<>(false);
    private final MutableLiveData<Long> lastSync = new MutableLiveData<>(0L);

    public SessionManager(Context context) {
        prefs = context.getApplicationContext().getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        tokenStore = new SecureTokenStore(prefs);
        cachedToken = tokenStore.load();
        sessionExpired.setValue(prefs.getBoolean(KEY_EXPIRED, false));
        offlineMode.setValue(prefs.getBoolean(KEY_OFFLINE, false));
        lastSync.setValue(prefs.getLong(KEY_LAST_SYNC, 0L));
    }

    // ------------------------------------------------------------------ sesión

    public void startSession(String token, long expiresAt, UserDto user) {
        cachedToken = token;
        tokenStore.save(token);
        prefs.edit()
                .putLong(KEY_EXPIRES, expiresAt)
                .putBoolean(KEY_EXPIRED, false)
                .putString(KEY_DATA_OWNER_ID, user.id)
                .putString(KEY_DATA_OWNER_EMAIL, user.email)
                .apply();
        updateUser(user);
        sessionExpired.postValue(false);
    }

    public void updateUser(UserDto user) {
        prefs.edit()
                .putString(KEY_USER_ID, user.id)
                .putString(KEY_NAME, user.fullName)
                .putString(KEY_EMAIL, user.email)
                .putString(KEY_ROLE, user.role)
                .apply();
        if (user.id != null && user.id.equals(prefs.getString(KEY_DATA_OWNER_ID, null))) {
            prefs.edit().putString(KEY_DATA_OWNER_EMAIL, user.email).apply();
        }
    }

    /** Cierra sesión y borra toda la información local del usuario. */
    public void clear() {
        cachedToken = null;
        tokenStore.clear();
        String theme = prefs.getString(KEY_THEME, null);
        prefs.edit().clear().apply();
        if (theme != null) {
            prefs.edit().putString(KEY_THEME, theme).apply();
        }
        sessionExpired.postValue(false);
        offlineMode.postValue(false);
        lastSync.postValue(0L);
    }

    /**
     * Cierra la sesión pero conserva los datos locales, su dueño y los cursores de sincronización.
     * Se usa cuando hay cambios sin enviar: quedan en el teléfono hasta que esa cuenta vuelva a
     * iniciar sesión y sincronice.
     */
    public void signOutKeepingData() {
        cachedToken = null;
        tokenStore.clear();
        prefs.edit()
                .remove(KEY_USER_ID)
                .remove(KEY_NAME)
                .remove(KEY_EMAIL)
                .remove(KEY_ROLE)
                .remove(KEY_EXPIRES)
                .remove(KEY_EXPIRED)
                .remove(KEY_OFFLINE)
                .apply();
        sessionExpired.postValue(false);
        offlineMode.postValue(false);
    }

    /** Cuenta a la que pertenecen los datos de Room (null si no hay datos de nadie). */
    public String getDataOwnerId() {
        String owner = prefs.getString(KEY_DATA_OWNER_ID, null);
        // Instalaciones anteriores a este campo: el dueño es el usuario con sesión.
        return owner != null ? owner : getUserId();
    }

    public String getDataOwnerEmail() {
        String email = prefs.getString(KEY_DATA_OWNER_EMAIL, null);
        return email != null ? email : prefs.getString(KEY_EMAIL, null);
    }

    public boolean isLoggedIn() {
        return cachedToken != null && getUserId() != null;
    }

    public String getToken() {
        return cachedToken;
    }

    public String getUserId() {
        return prefs.getString(KEY_USER_ID, null);
    }

    public String getUserName() {
        return prefs.getString(KEY_NAME, "");
    }

    public String getUserEmail() {
        return prefs.getString(KEY_EMAIL, "");
    }

    public String getUserRole() {
        return prefs.getString(KEY_ROLE, Roles.INSPECTOR);
    }

    public boolean isAdmin() {
        return Roles.ADMIN.equals(getUserRole());
    }

    /** Se marca cuando el servidor responde 401: los datos locales se conservan. */
    public void markSessionExpired() {
        prefs.edit().putBoolean(KEY_EXPIRED, true).apply();
        sessionExpired.postValue(true);
    }

    public boolean isSessionExpired() {
        return prefs.getBoolean(KEY_EXPIRED, false);
    }

    public LiveData<Boolean> sessionExpired() {
        return sessionExpired;
    }

    // ------------------------------------------------------------------ sincronización

    public void recordSync(boolean ok, String message) {
        long now = System.currentTimeMillis();
        SharedPreferences.Editor editor = prefs.edit()
                .putBoolean(KEY_LAST_SYNC_OK, ok)
                .putString(KEY_LAST_SYNC_MSG, message);
        if (ok) {
            editor.putLong(KEY_LAST_SYNC, now);
            lastSync.postValue(now);
        }
        editor.apply();
    }

    public long getLastSync() {
        return prefs.getLong(KEY_LAST_SYNC, 0L);
    }

    public LiveData<Long> lastSync() {
        return lastSync;
    }

    public boolean wasLastSyncOk() {
        return prefs.getBoolean(KEY_LAST_SYNC_OK, true);
    }

    public String getLastSyncMessage() {
        return prefs.getString(KEY_LAST_SYNC_MSG, null);
    }

    public long getCursor(String resource) {
        return prefs.getLong(KEY_CURSOR_PREFIX + resource, 0L);
    }

    public void setCursor(String resource, long value) {
        prefs.edit().putLong(KEY_CURSOR_PREFIX + resource, value).apply();
    }

    // ------------------------------------------------------------------ preferencias

    public boolean isOfflineMode() {
        return prefs.getBoolean(KEY_OFFLINE, false);
    }

    public void setOfflineMode(boolean enabled) {
        prefs.edit().putBoolean(KEY_OFFLINE, enabled).apply();
        offlineMode.postValue(enabled);
    }

    public LiveData<Boolean> offlineMode() {
        return offlineMode;
    }

    /** AppCompatDelegate.MODE_NIGHT_* ; por defecto sigue la configuración del sistema. */
    public int getNightMode() {
        String value = prefs.getString(KEY_THEME, "system");
        if ("dark".equals(value)) {
            return AppCompatDelegate.MODE_NIGHT_YES;
        }
        if ("light".equals(value)) {
            return AppCompatDelegate.MODE_NIGHT_NO;
        }
        return AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM;
    }

    public void setDarkMode(boolean dark) {
        prefs.edit().putString(KEY_THEME, dark ? "dark" : "light").apply();
    }
}
