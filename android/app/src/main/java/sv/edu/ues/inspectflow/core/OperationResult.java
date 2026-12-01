package sv.edu.ues.inspectflow.core;

import androidx.annotation.Nullable;

/** Resultado de una operación asíncrona: éxito con datos o error con mensaje legible. */
public final class OperationResult<T> {

    @Nullable
    public final T data;
    @Nullable
    public final String error;

    private OperationResult(@Nullable T data, @Nullable String error) {
        this.data = data;
        this.error = error;
    }

    public static <T> OperationResult<T> success(@Nullable T data) {
        return new OperationResult<>(data, null);
    }

    public static <T> OperationResult<T> failure(String error) {
        return new OperationResult<>(null, error);
    }

    public boolean isSuccess() {
        return error == null;
    }
}
