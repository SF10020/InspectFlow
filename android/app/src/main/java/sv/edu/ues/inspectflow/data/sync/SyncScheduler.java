package sv.edu.ues.inspectflow.data.sync;

import android.content.Context;

import androidx.work.BackoffPolicy;
import androidx.work.Constraints;
import androidx.work.ExistingPeriodicWorkPolicy;
import androidx.work.ExistingWorkPolicy;
import androidx.work.NetworkType;
import androidx.work.OneTimeWorkRequest;
import androidx.work.PeriodicWorkRequest;
import androidx.work.WorkManager;

import java.util.concurrent.TimeUnit;

/** Programación de la sincronización automática. */
public final class SyncScheduler {

    private static final String UNIQUE_ONE_TIME = "inspectflow-sync";
    private static final String UNIQUE_PERIODIC = "inspectflow-periodic-sync";

    private SyncScheduler() {
    }

    private static Constraints networkConstraint() {
        return new Constraints.Builder()
                .setRequiredNetworkType(NetworkType.CONNECTED)
                .build();
    }

    /** Sincronización periódica (cada 15 min, el mínimo permitido por Android) cuando hay red. */
    public static void schedulePeriodic(Context context) {
        PeriodicWorkRequest request = new PeriodicWorkRequest.Builder(SyncWorker.class, 15, TimeUnit.MINUTES)
                .setConstraints(networkConstraint())
                .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 30, TimeUnit.SECONDS)
                .build();
        WorkManager.getInstance(context)
                .enqueueUniquePeriodicWork(UNIQUE_PERIODIC, ExistingPeriodicWorkPolicy.KEEP, request);
    }

    /**
     * Solicita una sincronización tras un cambio local. Si no hay red, WorkManager la
     * mantiene en espera y la ejecuta en cuanto se recupera la conectividad.
     */
    public static void requestSync(Context context) {
        OneTimeWorkRequest request = new OneTimeWorkRequest.Builder(SyncWorker.class)
                .setConstraints(networkConstraint())
                .setInitialDelay(3, TimeUnit.SECONDS)
                .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 30, TimeUnit.SECONDS)
                .build();
        WorkManager.getInstance(context).enqueueUniqueWork(UNIQUE_ONE_TIME, ExistingWorkPolicy.KEEP, request);
    }

    public static void cancelAll(Context context) {
        WorkManager wm = WorkManager.getInstance(context);
        wm.cancelUniqueWork(UNIQUE_ONE_TIME);
        wm.cancelUniqueWork(UNIQUE_PERIODIC);
    }
}
