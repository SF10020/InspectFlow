package sv.edu.ues.inspectflow.data.sync;

import android.content.Context;

import androidx.annotation.NonNull;
import androidx.work.Worker;
import androidx.work.WorkerParameters;

import sv.edu.ues.inspectflow.di.ServiceLocator;

/**
 * Tarea de WorkManager que ejecuta la sincronización en segundo plano.
 * Se programa con la restricción "red disponible", por lo que se ejecuta automáticamente
 * cuando el dispositivo recupera la conexión.
 */
public class SyncWorker extends Worker {

    private static final int MAX_ATTEMPTS = 5;

    public SyncWorker(@NonNull Context context, @NonNull WorkerParameters params) {
        super(context, params);
    }

    @NonNull
    @Override
    public Result doWork() {
        SyncOutcome outcome = ServiceLocator.get(getApplicationContext()).syncManager().sync();
        if (outcome.status != SyncOutcome.Status.FAILED) {
            return Result.success();
        }
        if (outcome.retryable && getRunAttemptCount() < MAX_ATTEMPTS) {
            return Result.retry();
        }
        return Result.failure();
    }
}
