package sv.edu.ues.inspectflow.data.remote.dao.firestore;

import com.google.android.gms.tasks.Task;
import com.google.android.gms.tasks.Tasks;
import com.google.firebase.FirebaseNetworkException;
import com.google.firebase.FirebaseTooManyRequestsException;
import com.google.firebase.auth.FirebaseAuthInvalidCredentialsException;
import com.google.firebase.auth.FirebaseAuthInvalidUserException;
import com.google.firebase.auth.FirebaseAuthRecentLoginRequiredException;
import com.google.firebase.auth.FirebaseAuthUserCollisionException;
import com.google.firebase.auth.FirebaseAuthWeakPasswordException;
import com.google.firebase.firestore.FirebaseFirestoreException;

import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

import sv.edu.ues.inspectflow.data.remote.RemoteException;

/**
 * Espera de forma síncrona una {@link Task} de Firebase (siempre en un hilo de fondo: los
 * repositorios y el SyncWorker ya se ejecutan fuera del hilo principal) y traduce los errores de
 * Firebase a {@link RemoteException}, igual que {@code ApiCaller} lo hace con los códigos HTTP.
 * Así el motor de sincronización no depende de la implementación remota.
 */
public final class FirestoreCaller {

    /** Tiempo máximo de espera de una operación remota. */
    static final long TIMEOUT_SECONDS = 30;

    private FirestoreCaller() {
    }

    public static <T> T await(Task<T> task) throws RemoteException {
        try {
            return Tasks.await(task, TIMEOUT_SECONDS, TimeUnit.SECONDS);
        } catch (ExecutionException e) {
            throw toRemote(e.getCause() != null ? e.getCause() : e);
        } catch (TimeoutException e) {
            throw new RemoteException(RemoteException.Kind.NETWORK,
                    "Firebase no respondió a tiempo. Verifica tu conexión a Internet.", e);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new RemoteException(RemoteException.Kind.NETWORK, "Operación interrumpida", e);
        }
    }

    public static RemoteException toRemote(Throwable error) {
        if (error instanceof RemoteException) {
            return (RemoteException) error;
        }
        if (error instanceof FirebaseFirestoreException) {
            return fromFirestore((FirebaseFirestoreException) error);
        }
        if (error instanceof FirebaseNetworkException) {
            return new RemoteException(RemoteException.Kind.NETWORK,
                    "No se pudo conectar con Firebase. Verifica tu conexión a Internet.", error);
        }
        if (error instanceof FirebaseTooManyRequestsException) {
            return new RemoteException(RemoteException.Kind.VALIDATION, 429,
                    "Demasiados intentos. Espera unos minutos y vuelve a intentarlo.");
        }
        if (error instanceof FirebaseAuthWeakPasswordException) {
            return new RemoteException(RemoteException.Kind.VALIDATION, 400,
                    "La contraseña es demasiado débil. Usa al menos 8 caracteres.");
        }
        if (error instanceof FirebaseAuthUserCollisionException) {
            return new RemoteException(RemoteException.Kind.VALIDATION, 409,
                    "Ya existe una cuenta registrada con ese correo.");
        }
        if (error instanceof FirebaseAuthInvalidUserException) {
            // Cuenta inexistente o deshabilitada en Firebase Authentication.
            return new RemoteException(RemoteException.Kind.VALIDATION, 401,
                    "Correo o contraseña incorrectos, o la cuenta está deshabilitada.");
        }
        if (error instanceof FirebaseAuthRecentLoginRequiredException) {
            return new RemoteException(RemoteException.Kind.VALIDATION, 401,
                    "Por seguridad, cierra sesión y vuelve a iniciarla antes de este cambio.");
        }
        if (error instanceof FirebaseAuthInvalidCredentialsException) {
            return new RemoteException(RemoteException.Kind.VALIDATION, 401,
                    "Correo o contraseña incorrectos.");
        }
        String detail = error.getMessage() != null ? error.getMessage() : error.getClass().getSimpleName();
        return new RemoteException(RemoteException.Kind.SERVER, 0, "Error de Firebase: " + detail);
    }

    private static RemoteException fromFirestore(FirebaseFirestoreException e) {
        switch (e.getCode()) {
            case UNAVAILABLE:
            case DEADLINE_EXCEEDED:
                return new RemoteException(RemoteException.Kind.NETWORK,
                        "No se pudo conectar con Cloud Firestore. Verifica tu conexión a Internet.", e);
            case UNAUTHENTICATED:
                return new RemoteException(RemoteException.Kind.UNAUTHORIZED, 401,
                        "Tu sesión expiró. Inicia sesión nuevamente.");
            case PERMISSION_DENIED:
                return new RemoteException(RemoteException.Kind.FORBIDDEN, 403,
                        "No tienes permisos para esta operación (reglas de seguridad de Firestore).");
            case NOT_FOUND:
                return new RemoteException(RemoteException.Kind.NOT_FOUND, 404, "El registro no existe en Firestore");
            case INVALID_ARGUMENT:
            case ALREADY_EXISTS:
            case OUT_OF_RANGE:
                return new RemoteException(RemoteException.Kind.VALIDATION, 400,
                        "Firestore rechazó los datos: " + e.getMessage());
            case FAILED_PRECONDITION:
                // Normalmente falta un índice compuesto: el mensaje incluye el enlace para crearlo.
                return new RemoteException(RemoteException.Kind.SERVER, 412,
                        "Firestore requiere configuración adicional (índice compuesto). " + e.getMessage());
            case RESOURCE_EXHAUSTED:
                return new RemoteException(RemoteException.Kind.SERVER, 429,
                        "Se alcanzó la cuota de uso de Firestore. Intenta más tarde.");
            default:
                return new RemoteException(RemoteException.Kind.SERVER, 500,
                        "Error de Cloud Firestore (" + e.getCode() + "): " + e.getMessage());
        }
    }
}
