package sv.edu.ues.inspectflow.data.repository;

import android.util.Log;

import sv.edu.ues.inspectflow.core.AppExecutors;
import sv.edu.ues.inspectflow.core.OperationResult;
import sv.edu.ues.inspectflow.core.ResultCallback;

/** Ejecuta operaciones en segundo plano y entrega el resultado en el hilo principal. */
abstract class BaseRepository {

    private static final String TAG = "Repository";

    protected final AppExecutors executors;

    protected BaseRepository(AppExecutors executors) {
        this.executors = executors;
    }

    protected interface Task<T> {
        OperationResult<T> call() throws Exception;
    }

    protected <T> void run(ResultCallback<T> callback, Task<T> task) {
        executors.io().execute(() -> {
            OperationResult<T> result;
            try {
                result = task.call();
            } catch (Exception e) {
                Log.e(TAG, "Error en operación", e);
                result = OperationResult.failure("Ocurrió un error inesperado: " + e.getMessage());
            }
            OperationResult<T> finalResult = result;
            if (callback != null) {
                executors.main().execute(() -> callback.onResult(finalResult));
            }
        });
    }

    protected static String trimToNull(String value) {
        if (value == null) {
            return null;
        }
        String t = value.trim();
        return t.isEmpty() ? null : t;
    }
}
