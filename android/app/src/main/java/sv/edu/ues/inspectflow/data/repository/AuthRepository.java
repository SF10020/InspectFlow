package sv.edu.ues.inspectflow.data.repository;

import android.content.Context;

import java.util.Locale;

import sv.edu.ues.inspectflow.core.AppExecutors;
import sv.edu.ues.inspectflow.core.OperationResult;
import sv.edu.ues.inspectflow.core.ResultCallback;
import sv.edu.ues.inspectflow.data.local.AppDatabase;
import sv.edu.ues.inspectflow.data.remote.RemoteException;
import sv.edu.ues.inspectflow.data.remote.dao.AuthRemoteDao;
import sv.edu.ues.inspectflow.data.remote.dto.AuthResponseDto;
import sv.edu.ues.inspectflow.data.remote.dto.UpdateProfileRequestDto;
import sv.edu.ues.inspectflow.data.remote.dto.UserDto;
import sv.edu.ues.inspectflow.data.session.SessionManager;
import sv.edu.ues.inspectflow.data.sync.EntityMapper;
import sv.edu.ues.inspectflow.data.sync.SyncManager;
import sv.edu.ues.inspectflow.data.sync.SyncOutcome;
import sv.edu.ues.inspectflow.data.sync.SyncScheduler;

/**
 * Autenticación, registro, perfil y cierre de sesión.
 *
 * <p>Los cambios locales sin sincronizar nunca se borran: al cerrar sesión con pendientes se
 * intenta sincronizar o se sale conservándolos, y ninguna otra cuenta puede iniciar sesión en el
 * dispositivo mientras existan cambios pendientes de la cuenta dueña de los datos.</p>
 */
public class AuthRepository extends BaseRepository {

    /** Resultado de "Sincronizar y salir". */
    public static final class LogoutResult {
        /** true si se sincronizó todo y se cerró la sesión. */
        public final boolean loggedOut;
        /** Cambios que siguen sin enviarse (si no se cerró la sesión). */
        public final int remaining;
        /** Mensaje de la sincronización (motivo del fallo, si lo hubo). */
        public final String syncMessage;

        public LogoutResult(boolean loggedOut, int remaining, String syncMessage) {
            this.loggedOut = loggedOut;
            this.remaining = remaining;
            this.syncMessage = syncMessage;
        }
    }

    private final Context context;
    private final AppDatabase db;
    private final SessionManager session;
    private final AuthRemoteDao remote;
    private final SyncManager syncManager;

    public AuthRepository(Context context, AppDatabase db, SessionManager session, AuthRemoteDao remote,
                          SyncManager syncManager, AppExecutors executors) {
        super(executors);
        this.context = context;
        this.db = db;
        this.session = session;
        this.remote = remote;
        this.syncManager = syncManager;
    }

    public void login(String email, String password, ResultCallback<UserDto> callback) {
        run(callback, () -> {
            try {
                AuthResponseDto response = remote.login(normalize(email), password);
                String error = onAuthenticated(response);
                return error == null ? OperationResult.success(response.user) : OperationResult.failure(error);
            } catch (RemoteException e) {
                return OperationResult.failure(message(e));
            }
        });
    }

    public void register(String fullName, String email, String password, ResultCallback<UserDto> callback) {
        run(callback, () -> {
            // Una cuenta nueva nunca es la dueña de los cambios pendientes del dispositivo.
            int pending = pendingOfOwner();
            if (pending > 0) {
                return OperationResult.failure(pendingMessage(pending));
            }
            try {
                AuthResponseDto response = remote.register(fullName.trim(), normalize(email), password);
                String error = onAuthenticated(response);
                return error == null ? OperationResult.success(response.user) : OperationResult.failure(error);
            } catch (RemoteException e) {
                return OperationResult.failure(message(e));
            }
        });
    }

    /**
     * Requiere conexión: el perfil es un dato maestro administrado por el servidor.
     * El resultado contiene un aviso opcional para el usuario (null si no hay aviso).
     */
    public void updateProfile(String fullName, String email, String currentPassword, String newPassword,
                              ResultCallback<String> callback) {
        run(callback, () -> {
            UpdateProfileRequestDto request = new UpdateProfileRequestDto();
            request.fullName = fullName.trim();
            request.email = normalize(email);
            request.newPassword = trimToNull(newPassword);
            request.currentPassword = currentPassword == null || currentPassword.isEmpty() ? null : currentPassword;
            try {
                AuthResponseDto response = remote.updateProfile(request);
                session.startSession(response.token, response.expiresAt == null ? 0 : response.expiresAt, response.user);
                db.userDao().upsert(EntityMapper.toEntity(response.user));
                return OperationResult.success(response.notice);
            } catch (RemoteException e) {
                if (e.kind == RemoteException.Kind.NETWORK) {
                    return OperationResult.failure("Necesitas conexión a Internet para actualizar tu perfil");
                }
                return OperationResult.failure(e.getMessage());
            }
        });
    }

    /** Envía el correo de restablecimiento de contraseña (requiere conexión). */
    public void sendPasswordReset(String email, ResultCallback<Void> callback) {
        run(callback, () -> {
            try {
                remote.sendPasswordReset(normalize(email));
                return OperationResult.success(null);
            } catch (RemoteException e) {
                return OperationResult.failure(message(e));
            }
        });
    }

    /** Cantidad de cambios locales que aún no llegan al servidor (se advierte antes de cerrar sesión). */
    public void countUnsynced(ResultCallback<Integer> callback) {
        run(callback, () -> OperationResult.success(db.syncDao().countUnsynced()));
    }

    /**
     * Cierra sesión. Sin cambios pendientes borra los datos locales (como antes); si quedan
     * pendientes nunca los borra: sale conservándolos.
     */
    public void logout(ResultCallback<Void> callback) {
        run(callback, () -> {
            SyncScheduler.cancelAll(context);
            if (db.syncDao().countUnsynced() > 0) {
                signOutKeepingData();
            } else {
                wipeAndSignOut();
            }
            return OperationResult.success(null);
        });
    }

    /** Sale sin borrar nada: los pendientes se envían cuando esta cuenta vuelva a iniciar sesión. */
    public void logoutKeepingData(ResultCallback<Void> callback) {
        run(callback, () -> {
            SyncScheduler.cancelAll(context);
            signOutKeepingData();
            return OperationResult.success(null);
        });
    }

    /**
     * Intenta enviar todos los pendientes y, solo si no queda ninguno, cierra la sesión y borra
     * los datos locales. Si algo no se pudo enviar, la sesión sigue abierta.
     */
    public void syncAndLogout(ResultCallback<LogoutResult> callback) {
        run(callback, () -> {
            SyncOutcome outcome = syncManager.sync();
            int remaining = db.syncDao().countUnsynced();
            if (remaining == 0) {
                SyncScheduler.cancelAll(context);
                wipeAndSignOut();
                return OperationResult.success(new LogoutResult(true, 0, outcome.message));
            }
            SyncScheduler.requestSync(context);
            return OperationResult.success(new LogoutResult(false, remaining, outcome.message));
        });
    }

    private void wipeAndSignOut() {
        syncManager.runLocked(() -> {
            db.clearAllTables();
            session.clear();
        });
        remote.logout();
    }

    private void signOutKeepingData() {
        syncManager.runLocked(session::signOutKeepingData);
        remote.logout();
    }

    /** @return mensaje de error si la cuenta no puede entrar (null si puede). */
    private String onAuthenticated(AuthResponseDto response) {
        String owner = session.getDataOwnerId();
        if (owner != null && !owner.equals(response.user.id)) {
            // Otra cuenta en el mismo dispositivo: no se mezclan datos y no se pierden pendientes.
            int pending = db.syncDao().countUnsynced();
            if (pending > 0) {
                remote.logout();
                return pendingMessage(pending);
            }
            syncManager.runLocked(() -> {
                db.clearAllTables();
                session.clear();
            });
        }
        session.startSession(response.token, response.expiresAt == null ? 0 : response.expiresAt, response.user);
        db.userDao().upsert(EntityMapper.toEntity(response.user));
        SyncScheduler.schedulePeriodic(context);
        SyncScheduler.requestSync(context);
        return null;
    }

    private int pendingOfOwner() {
        return session.getDataOwnerId() == null ? 0 : db.syncDao().countUnsynced();
    }

    private String pendingMessage(int pending) {
        String owner = session.getDataOwnerEmail();
        return String.format(Locale.getDefault(),
                "Este dispositivo tiene %d cambio(s) sin sincronizar de %s. Inicia sesión con esa cuenta "
                        + "y sincroniza antes de usar otra.",
                pending, owner == null ? "otra cuenta" : owner);
    }

    private static String normalize(String email) {
        return email == null ? "" : email.trim().toLowerCase(Locale.ROOT);
    }

    private static String message(RemoteException e) {
        if (e.kind == RemoteException.Kind.NETWORK) {
            return "No se pudo conectar con el servidor. Verifica tu conexión a Internet.";
        }
        return e.getMessage();
    }
}
