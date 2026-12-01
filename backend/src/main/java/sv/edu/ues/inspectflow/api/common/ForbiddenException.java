package sv.edu.ues.inspectflow.api.common;

/** El usuario autenticado no tiene permiso sobre el recurso (HTTP 403). */
public class ForbiddenException extends RuntimeException {
    public ForbiddenException(String message) {
        super(message);
    }
}
