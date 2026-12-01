package sv.edu.ues.inspectflow.data.repository;

import android.content.Context;

import androidx.lifecycle.LiveData;

import java.util.List;

import sv.edu.ues.inspectflow.core.AppExecutors;
import sv.edu.ues.inspectflow.core.NetworkMonitor;
import sv.edu.ues.inspectflow.core.OperationResult;
import sv.edu.ues.inspectflow.core.ResultCallback;
import sv.edu.ues.inspectflow.data.local.AppDatabase;
import sv.edu.ues.inspectflow.data.local.dao.SyncDao;
import sv.edu.ues.inspectflow.data.local.entity.SyncLogEntity;
import sv.edu.ues.inspectflow.data.local.model.SyncCounts;
import sv.edu.ues.inspectflow.data.local.model.SyncItem;
import sv.edu.ues.inspectflow.data.session.SessionManager;
import sv.edu.ues.inspectflow.data.sync.SyncManager;
import sv.edu.ues.inspectflow.data.sync.SyncOutcome;
import sv.edu.ues.inspectflow.data.sync.SyncScheduler;

/** Estado y control manual de la sincronización. */
public class SyncRepository extends BaseRepository {

    private final Context context;
    private final AppDatabase db;
    private final SessionManager session;
    private final NetworkMonitor network;
    private final SyncManager syncManager;

    public SyncRepository(Context context, AppDatabase db, SessionManager session, NetworkMonitor network,
                          SyncManager syncManager, AppExecutors executors) {
        super(executors);
        this.context = context;
        this.db = db;
        this.session = session;
        this.network = network;
        this.syncManager = syncManager;
    }

    public LiveData<SyncCounts> observeCounts() {
        return db.syncDao().observeCounts();
    }

    public LiveData<List<SyncItem>> observeUnsynced() {
        return db.syncDao().observeUnsynced();
    }

    public LiveData<List<SyncLogEntity>> observeLog() {
        return db.syncDao().observeLog(15);
    }

    public LiveData<Boolean> running() {
        return syncManager.running();
    }

    public LiveData<Long> lastSync() {
        return session.lastSync();
    }

    public LiveData<Boolean> online() {
        return network.online();
    }

    public LiveData<Boolean> offlineMode() {
        return session.offlineMode();
    }

    public LiveData<Boolean> sessionExpired() {
        return session.sessionExpired();
    }

    /** Mensaje del último intento fallido (null si fue exitoso). */
    public String lastFailure() {
        return session.wasLastSyncOk() ? null : session.getLastSyncMessage();
    }

    /** Sincronización manual inmediata (botón "Sincronizar con Servidor"). */
    public void syncNow(ResultCallback<String> callback) {
        run(callback, this::doSync);
    }

    /** Vuelve a PENDING todos los registros con error y sincroniza. */
    public void retryAll(ResultCallback<String> callback) {
        run(callback, () -> {
            SyncDao dao = db.syncDao();
            db.runInTransaction(() -> {
                dao.retryCategories();
                dao.retryLocations();
                dao.retryTemplates();
                dao.retryInspections();
                dao.retryIncidents();
            });
            return doSync();
        });
    }

    public void retryItem(SyncItem item, ResultCallback<String> callback) {
        run(callback, () -> {
            SyncDao dao = db.syncDao();
            switch (item.type) {
                case SyncItem.TYPE_INSPECTION:
                    dao.retryInspection(item.id);
                    break;
                case SyncItem.TYPE_INCIDENT:
                    dao.retryIncident(item.id);
                    break;
                case SyncItem.TYPE_LOCATION:
                    dao.retryLocation(item.id);
                    break;
                case SyncItem.TYPE_CATEGORY:
                    dao.retryCategory(item.id);
                    break;
                default:
                    dao.retryTemplate(item.id);
                    break;
            }
            return doSync();
        });
    }

    private OperationResult<String> doSync() {
        if (session.isOfflineMode()) {
            return OperationResult.failure("El modo offline está activo. Desactívalo en Perfil para sincronizar.");
        }
        if (!network.isOnlineNow()) {
            // Se deja programada: WorkManager la ejecutará al recuperar la conexión.
            SyncScheduler.requestSync(context);
            String msg = "Falló la sincronización. Comprueba tu conexión y vuelve a intentarlo.";
            session.recordSync(false, msg);
            return OperationResult.failure(msg);
        }
        SyncOutcome outcome = syncManager.sync();
        if (outcome.status == SyncOutcome.Status.FAILED) {
            if (outcome.retryable) {
                SyncScheduler.requestSync(context);
            }
            return OperationResult.failure(outcome.message);
        }
        return OperationResult.success(outcome.message);
    }
}
