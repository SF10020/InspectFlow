package sv.edu.ues.inspectflow.data.repository;

import androidx.annotation.Nullable;
import androidx.lifecycle.LiveData;

import java.util.List;

import sv.edu.ues.inspectflow.core.AppExecutors;
import sv.edu.ues.inspectflow.core.Ids;
import sv.edu.ues.inspectflow.core.OperationResult;
import sv.edu.ues.inspectflow.core.ResultCallback;
import sv.edu.ues.inspectflow.data.local.AppDatabase;
import sv.edu.ues.inspectflow.data.local.entity.IncidentEntity;
import sv.edu.ues.inspectflow.data.local.model.IncidentRow;
import sv.edu.ues.inspectflow.data.session.SessionManager;
import sv.edu.ues.inspectflow.domain.IncidentStatus;

/** Incidencias detectadas durante una inspección (dato transaccional). */
public class IncidentRepository extends BaseRepository {

    private final AppDatabase db;
    private final SessionManager session;
    private final Runnable requestSync;

    public IncidentRepository(AppDatabase db, SessionManager session, AppExecutors executors, Runnable requestSync) {
        super(executors);
        this.db = db;
        this.session = session;
        this.requestSync = requestSync;
    }

    public LiveData<List<IncidentRow>> observeByInspection(String inspectionId) {
        return db.incidentDao().observeByInspection(inspectionId);
    }

    public void create(String inspectionId, @Nullable String questionId, String description, String priority,
                       ResultCallback<Void> callback) {
        run(callback, () -> {
            sv.edu.ues.inspectflow.data.local.entity.InspectionEntity inspection =
                    db.inspectionDao().findById(inspectionId);
            if (inspection == null) {
                return OperationResult.failure("La inspección no existe");
            }
            // Las incidencias las registra el inspector asignado durante la ejecución.
            if (inspection.assignedToId == null || !inspection.assignedToId.equals(session.getUserId())) {
                return OperationResult.failure("Solo el inspector asignado puede registrar incidencias");
            }
            IncidentEntity e = new IncidentEntity();
            e.id = Ids.newId();
            e.inspectionId = inspectionId;
            e.questionId = questionId;
            e.description = description.trim();
            e.priority = priority;
            e.status = IncidentStatus.OPEN;
            e.createdById = session.getUserId();
            e.createdAt = System.currentTimeMillis();
            e.markDirty();
            db.incidentDao().upsert(e);
            requestSync.run();
            return OperationResult.success(null);
        });
    }

    /** Alterna entre ABIERTA y RESUELTA. */
    public void toggleStatus(String incidentId, ResultCallback<Void> callback) {
        run(callback, () -> {
            IncidentEntity e = db.incidentDao().findById(incidentId);
            if (e == null) {
                return OperationResult.failure("La incidencia no existe");
            }
            sv.edu.ues.inspectflow.data.local.entity.InspectionEntity inspection =
                    db.inspectionDao().findById(e.inspectionId);
            boolean assignee = inspection != null && inspection.assignedToId != null
                    && inspection.assignedToId.equals(session.getUserId());
            if (!assignee && !session.isAdmin()) {
                return OperationResult.failure("No tienes permisos para modificar esta incidencia");
            }
            e.status = IncidentStatus.OPEN.equals(e.status) ? IncidentStatus.RESOLVED : IncidentStatus.OPEN;
            e.markDirty();
            db.incidentDao().upsert(e);
            requestSync.run();
            return OperationResult.success(null);
        });
    }

    public void delete(String incidentId, ResultCallback<Void> callback) {
        run(callback, () -> {
            IncidentEntity e = db.incidentDao().findById(incidentId);
            if (e == null) {
                return OperationResult.success(null);
            }
            boolean owner = e.createdById != null && e.createdById.equals(session.getUserId());
            if (!owner && !session.isAdmin()) {
                return OperationResult.failure("Solo quien registró la incidencia puede eliminarla");
            }
            if (e.version == 0) {
                db.incidentDao().deleteById(incidentId);
            } else {
                e.deleted = true;
                e.markDirty();
                db.incidentDao().upsert(e);
                requestSync.run();
            }
            return OperationResult.success(null);
        });
    }
}
