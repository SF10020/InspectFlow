package sv.edu.ues.inspectflow.data.remote.dao.firestore;

import sv.edu.ues.inspectflow.data.remote.RemoteException;

/**
 * Rechazo por reglas de negocio o permisos detectado dentro de una transacción.
 * Se convierte en {@link RemoteException} fuera de la transacción (equivale a los 4xx de la API REST).
 */
public final class Rejection extends Exception {

    public final RemoteException.Kind kind;

    public Rejection(RemoteException.Kind kind, String message) {
        super(message);
        this.kind = kind;
    }

    public static Rejection validation(String message) {
        return new Rejection(RemoteException.Kind.VALIDATION, message);
    }

    public static Rejection forbidden(String message) {
        return new Rejection(RemoteException.Kind.FORBIDDEN, message);
    }

    public static Rejection notFound(String message) {
        return new Rejection(RemoteException.Kind.NOT_FOUND, message);
    }

    public RemoteException toRemoteException() {
        int code;
        switch (kind) {
            case FORBIDDEN:
                code = 403;
                break;
            case NOT_FOUND:
                code = 404;
                break;
            case VALIDATION:
                code = 422;
                break;
            default:
                code = 0;
                break;
        }
        return new RemoteException(kind, code, getMessage());
    }
}
