package sv.edu.ues.inspectflow.data.remote;

/**
 * Resultado de un PUT idempotente.
 * Si hubo conflicto (409), {@code body} contiene la versión del servidor que prevalece.
 */
public class RemoteWriteResult<T> {

    public final T body;
    public final boolean conflict;
    public final String message;

    private RemoteWriteResult(T body, boolean conflict, String message) {
        this.body = body;
        this.conflict = conflict;
        this.message = message;
    }

    public static <T> RemoteWriteResult<T> applied(T body) {
        return new RemoteWriteResult<>(body, false, null);
    }

    public static <T> RemoteWriteResult<T> conflict(T serverCopy, String message) {
        return new RemoteWriteResult<>(serverCopy, true, message);
    }
}
