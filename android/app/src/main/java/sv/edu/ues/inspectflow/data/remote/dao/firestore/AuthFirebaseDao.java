package sv.edu.ues.inspectflow.data.remote.dao.firestore;

import android.util.Log;

import com.google.firebase.auth.AuthResult;
import com.google.firebase.auth.EmailAuthProvider;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseAuthInvalidCredentialsException;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.auth.GetTokenResult;
import com.google.firebase.auth.UserProfileChangeRequest;
import com.google.firebase.firestore.DocumentReference;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FieldValue;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.Source;

import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

import sv.edu.ues.inspectflow.data.remote.RemoteException;
import sv.edu.ues.inspectflow.data.remote.dao.AuthRemoteDao;
import sv.edu.ues.inspectflow.data.remote.dto.AuthResponseDto;
import sv.edu.ues.inspectflow.data.remote.dto.HealthDto;
import sv.edu.ues.inspectflow.data.remote.dto.UpdateProfileRequestDto;
import sv.edu.ues.inspectflow.data.remote.dto.UserDto;
import sv.edu.ues.inspectflow.domain.Roles;

/**
 * Implementación del DAO de autenticación con <b>Firebase Authentication</b> (correo y contraseña)
 * y el perfil del usuario en Firestore ({@code users/{uid}}: nombre, correo, rol y estado).
 *
 * <p>Las contraseñas las administra Firebase Authentication: nunca se guardan en Firestore ni en
 * la app. Todo usuario nuevo es INSPECTOR; el rol ADMIN se asigna desde la consola de Firebase
 * (las reglas de seguridad impiden que un usuario cambie su propio rol).</p>
 */
public class AuthFirebaseDao implements AuthRemoteDao {

    private static final String TAG = "AuthFirebaseDao";

    private final FirebaseAuth auth;
    private final FirebaseFirestore db;
    private final CatalogSeeder seeder;

    public AuthFirebaseDao(FirebaseAuth auth, FirebaseFirestore db, CatalogSeeder seeder) {
        this.auth = auth;
        this.db = db;
        this.seeder = seeder;
    }

    @Override
    public AuthResponseDto login(String email, String password) throws RemoteException {
        AuthResult result = FirestoreCaller.await(auth.signInWithEmailAndPassword(email, password));
        FirebaseUser user = result.getUser();
        if (user == null) {
            throw new RemoteException(RemoteException.Kind.SERVER, 0, "Firebase no devolvió el usuario autenticado");
        }
        UserDto profile;
        try {
            profile = loadOrCreateProfile(user, null);
        } catch (RemoteException e) {
            auth.signOut();
            throw e;
        }
        if (Boolean.FALSE.equals(profile.active)) {
            auth.signOut();
            throw new RemoteException(RemoteException.Kind.FORBIDDEN, 403,
                    "Tu cuenta está desactivada. Contacta al administrador.");
        }
        if (Roles.ADMIN.equals(profile.role)) {
            seedCatalog(user.getUid());
        }
        return response(user, profile, null);
    }

    @Override
    public AuthResponseDto register(String fullName, String email, String password) throws RemoteException {
        AuthResult result = FirestoreCaller.await(auth.createUserWithEmailAndPassword(email, password));
        FirebaseUser user = result.getUser();
        if (user == null) {
            throw new RemoteException(RemoteException.Kind.SERVER, 0, "Firebase no devolvió el usuario registrado");
        }
        try {
            FirestoreCaller.await(user.updateProfile(
                    new UserProfileChangeRequest.Builder().setDisplayName(fullName).build()));
        } catch (RemoteException e) {
            Log.w(TAG, "No se pudo guardar el nombre en Firebase Authentication: " + e.getMessage());
        }
        UserDto profile = loadOrCreateProfile(user, fullName);
        return response(user, profile, null);
    }

    @Override
    public UserDto me() throws RemoteException {
        return loadOrCreateProfile(requireUser(), null);
    }

    @Override
    public AuthResponseDto updateProfile(UpdateProfileRequestDto request) throws RemoteException {
        FirebaseUser user = requireUser();
        String currentEmail = user.getEmail() == null ? "" : user.getEmail();
        String newEmail = request.email == null ? currentEmail : request.email.trim().toLowerCase(Locale.ROOT);
        boolean emailChange = !newEmail.equalsIgnoreCase(currentEmail);
        boolean passwordChange = request.newPassword != null && !request.newPassword.isEmpty();

        // Cambiar correo o contraseña requiere confirmar la contraseña actual (reautenticación).
        if (emailChange || passwordChange) {
            if (request.currentPassword == null || request.currentPassword.isEmpty()) {
                throw new RemoteException(RemoteException.Kind.VALIDATION, 400,
                        "Ingresa tu contraseña actual para cambiar el correo o la contraseña");
            }
            try {
                FirestoreCaller.await(user.reauthenticate(
                        EmailAuthProvider.getCredential(currentEmail, request.currentPassword)));
            } catch (RemoteException e) {
                if (e.getCause() instanceof FirebaseAuthInvalidCredentialsException || e.httpCode == 401) {
                    throw new RemoteException(RemoteException.Kind.VALIDATION, 400, "La contraseña actual es incorrecta");
                }
                throw e;
            }
        }
        if (passwordChange) {
            FirestoreCaller.await(user.updatePassword(request.newPassword));
        }

        Map<String, Object> changes = new HashMap<>();
        if (request.fullName != null && !request.fullName.trim().isEmpty()) {
            changes.put("fullName", request.fullName.trim());
        }
        changes.put(FirestoreValues.UPDATED_AT, FieldValue.serverTimestamp());
        FirestoreCaller.await(userDoc(user.getUid()).update(changes));
        if (changes.containsKey("fullName")) {
            try {
                FirestoreCaller.await(user.updateProfile(new UserProfileChangeRequest.Builder()
                        .setDisplayName((String) changes.get("fullName")).build()));
            } catch (RemoteException e) {
                Log.w(TAG, "No se pudo actualizar el nombre en Firebase Authentication: " + e.getMessage());
            }
        }

        String notice = null;
        if (emailChange) {
            // Firebase cambia el correo solo después de que el usuario confirma el enlace enviado.
            FirestoreCaller.await(user.verifyBeforeUpdateEmail(newEmail));
            notice = "Te enviamos un enlace de confirmación a " + newEmail
                    + ". El correo cambiará cuando lo confirmes y vuelvas a iniciar sesión.";
        }
        UserDto profile = UserFirestoreDao.fromSnapshot(
                FirestoreCaller.await(userDoc(user.getUid()).get(Source.SERVER)));
        return response(user, profile, notice);
    }

    @Override
    public HealthDto health() throws RemoteException {
        HealthDto health = new HealthDto();
        health.status = "UP";
        health.database = "Cloud Firestore (" + db.getApp().getOptions().getProjectId() + ")";
        health.serverTime = System.currentTimeMillis();
        health.version = "firebase";
        return health;
    }

    @Override
    public void sendPasswordReset(String email) throws RemoteException {
        FirestoreCaller.await(auth.sendPasswordResetEmail(email));
    }

    @Override
    public void logout() {
        auth.signOut();
    }

    // ------------------------------------------------------------------ utilidades

    private DocumentReference userDoc(String uid) {
        return db.collection(FirestoreValues.USERS).document(uid);
    }

    private FirebaseUser requireUser() throws RemoteException {
        FirebaseUser user = auth.getCurrentUser();
        if (user == null) {
            throw new RemoteException(RemoteException.Kind.UNAUTHORIZED, 401, "Tu sesión expiró. Inicia sesión nuevamente.");
        }
        return user;
    }

    /**
     * Lee el perfil {@code users/{uid}}; si no existe (p. ej. el usuario se creó desde la consola de
     * Firebase) lo crea con rol INSPECTOR. Si el correo cambió en Authentication, lo actualiza.
     */
    private UserDto loadOrCreateProfile(FirebaseUser user, String fullName) throws RemoteException {
        DocumentReference ref = userDoc(user.getUid());
        String email = user.getEmail() == null ? "" : user.getEmail().toLowerCase(Locale.ROOT);
        DocumentSnapshot doc = FirestoreCaller.await(ref.get(Source.SERVER));
        if (!doc.exists()) {
            String name = fullName;
            if (name == null || name.trim().isEmpty()) {
                name = user.getDisplayName();
            }
            if (name == null || name.trim().isEmpty()) {
                int at = email.indexOf('@');
                name = at > 0 ? email.substring(0, at) : "Usuario";
            }
            Map<String, Object> data = new HashMap<>();
            data.put("fullName", name.trim());
            data.put("email", email);
            data.put("role", Roles.INSPECTOR);
            data.put("active", true);
            data.put(FirestoreValues.CREATED_AT, FieldValue.serverTimestamp());
            data.put(FirestoreValues.UPDATED_AT, FieldValue.serverTimestamp());
            FirestoreCaller.await(ref.set(data));
            doc = FirestoreCaller.await(ref.get(Source.SERVER));
        } else if (!email.isEmpty() && !email.equals(doc.getString("email"))) {
            Map<String, Object> changes = new HashMap<>();
            changes.put("email", email);
            changes.put(FirestoreValues.UPDATED_AT, FieldValue.serverTimestamp());
            FirestoreCaller.await(ref.update(changes));
            doc = FirestoreCaller.await(ref.get(Source.SERVER));
        }
        return UserFirestoreDao.fromSnapshot(doc);
    }

    private AuthResponseDto response(FirebaseUser user, UserDto profile, String notice) throws RemoteException {
        GetTokenResult token = FirestoreCaller.await(user.getIdToken(false));
        AuthResponseDto response = new AuthResponseDto();
        // El token de Firebase se renueva automáticamente; se guarda (cifrado) solo como indicador de sesión.
        response.token = token.getToken() != null ? token.getToken() : user.getUid();
        response.expiresAt = token.getExpirationTimestamp() * 1000L;
        response.user = profile;
        response.notice = notice;
        return response;
    }

    private void seedCatalog(String uid) {
        try {
            if (seeder.seedIfNeeded(uid)) {
                Log.i(TAG, "Catálogo inicial cargado en Firestore");
            }
        } catch (RemoteException e) {
            // No impide iniciar sesión: el administrador puede crear el catálogo desde la app.
            Log.w(TAG, "No se pudo cargar el catálogo inicial: " + e.getMessage());
        }
    }
}
