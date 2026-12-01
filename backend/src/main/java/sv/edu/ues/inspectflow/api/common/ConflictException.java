package sv.edu.ues.inspectflow.api.common;

/**
 * Conflicto de sincronización (HTTP 409). Incluye la versión vigente en el servidor
 * para que el cliente la almacene y descarte su copia desactualizada.
 */
public class ConflictException extends RuntimeException {

    private final transient Object current;

    public ConflictException(String message, Object current) {
        super(message);
        this.current = current;
    }

    public Object getCurrent() {
        return current;
    }
}
