package sv.edu.ues.inspectflow.data.remote.dao.firestore;

import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;

import sv.edu.ues.inspectflow.data.remote.RemoteException;
import sv.edu.ues.inspectflow.data.session.SessionManager;

/**
 * Usuario autenticado en Firebase Authentication y su rol (guardado en la sesión de la app a
 * partir del documento {@code users/{uid}}). Las reglas de seguridad de Firestore aplican los
 * mismos permisos en el servidor; aquí solo se validan para mostrar mensajes claros.
 */
public final class FirebaseSession {

    private final FirebaseAuth auth;
    private final SessionManager session;

    public FirebaseSession(FirebaseAuth auth, SessionManager session) {
        this.auth = auth;
        this.session = session;
    }

    /**
     * Devuelve el uid del usuario autenticado. Si Firebase ya no tiene sesión (o es otro usuario)
     * se informa como sesión expirada: la app conserva los datos locales y pide iniciar sesión.
     */
    public String requireUid() throws RemoteException {
        FirebaseUser user = auth.getCurrentUser();
        if (user == null) {
            throw new RemoteException(RemoteException.Kind.UNAUTHORIZED, 401,
                    "Tu sesión expiró. Inicia sesión nuevamente.");
        }
        String expected = session.getUserId();
        if (expected != null && !expected.equals(user.getUid())) {
            throw new RemoteException(RemoteException.Kind.UNAUTHORIZED, 401,
                    "La sesión de Firebase no coincide con el usuario de la app. Inicia sesión nuevamente.");
        }
        return user.getUid();
    }

    public boolean isAdmin() {
        return session.isAdmin();
    }
}
