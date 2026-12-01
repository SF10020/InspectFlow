package sv.edu.ues.inspectflow.api.common;

import java.util.Map;

/** Formato uniforme de error de la API. */
public record ApiError(
        long timestamp,
        int status,
        String error,
        String message,
        String path,
        Map<String, String> fieldErrors,
        Object current) {

    public static ApiError of(int status, String error, String message, String path) {
        return new ApiError(System.currentTimeMillis(), status, error, message, path, null, null);
    }
}
