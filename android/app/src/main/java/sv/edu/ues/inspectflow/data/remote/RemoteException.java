package sv.edu.ues.inspectflow.data.remote;

/** Error al comunicarse con la API, clasificado para decidir si se reintenta. */
public class RemoteException extends Exception {

    public enum Kind {
        /** Sin conexión, tiempo de espera agotado, DNS, etc. Reintentable. */
        NETWORK,
        /** Token inválido o expirado. */
        UNAUTHORIZED,
        /** Sin permisos para la operación. */
        FORBIDDEN,
        /** Datos rechazados por reglas de validación o negocio (400/409/422). */
        VALIDATION,
        NOT_FOUND,
        /** Error 5xx. Reintentable. */
        SERVER
    }

    public final Kind kind;
    public final int httpCode;

    public RemoteException(Kind kind, int httpCode, String message) {
        super(message);
        this.kind = kind;
        this.httpCode = httpCode;
    }

    public RemoteException(Kind kind, String message, Throwable cause) {
        super(message, cause);
        this.kind = kind;
        this.httpCode = 0;
    }

    /** Errores que impiden continuar con toda la sincronización (se reintentará más tarde). */
    public boolean isFatalForSync() {
        return kind == Kind.NETWORK || kind == Kind.SERVER || kind == Kind.UNAUTHORIZED;
    }
}
