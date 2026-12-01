package sv.edu.ues.inspectflow.data.sync;

/** Resultado de una ejecución de sincronización. */
public final class SyncOutcome {

    public enum Status { SUCCESS, SKIPPED, FAILED }

    public final Status status;
    public final boolean retryable;
    public final String message;

    private SyncOutcome(Status status, boolean retryable, String message) {
        this.status = status;
        this.retryable = retryable;
        this.message = message;
    }

    public static SyncOutcome success(String message) {
        return new SyncOutcome(Status.SUCCESS, false, message);
    }

    public static SyncOutcome skipped(String message) {
        return new SyncOutcome(Status.SKIPPED, false, message);
    }

    public static SyncOutcome failed(String message, boolean retryable) {
        return new SyncOutcome(Status.FAILED, retryable, message);
    }

    public boolean isSuccess() {
        return status == Status.SUCCESS;
    }
}
