package sv.edu.ues.inspectflow.data.repository;

import androidx.lifecycle.LiveData;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import sv.edu.ues.inspectflow.core.AppExecutors;
import sv.edu.ues.inspectflow.core.Ids;
import sv.edu.ues.inspectflow.core.OperationResult;
import sv.edu.ues.inspectflow.core.ResultCallback;
import sv.edu.ues.inspectflow.data.local.AppDatabase;
import sv.edu.ues.inspectflow.data.local.entity.AnswerEntity;
import sv.edu.ues.inspectflow.data.local.entity.InspectionEntity;
import sv.edu.ues.inspectflow.data.local.entity.QuestionEntity;
import sv.edu.ues.inspectflow.data.local.entity.UserEntity;
import sv.edu.ues.inspectflow.data.local.model.ActivityItem;
import sv.edu.ues.inspectflow.data.local.model.CheckpointRow;
import sv.edu.ues.inspectflow.data.local.model.IncidentRow;
import sv.edu.ues.inspectflow.data.local.model.InspectionRow;
import sv.edu.ues.inspectflow.data.session.SessionManager;
import sv.edu.ues.inspectflow.domain.AssignmentRules;
import sv.edu.ues.inspectflow.domain.BusinessCalendar;
import sv.edu.ues.inspectflow.domain.InspectionMetrics;
import sv.edu.ues.inspectflow.domain.InspectionStatus;

/**
 * Inspecciones, respuestas y observaciones (datos transaccionales).
 * Toda escritura se guarda primero en Room (funciona sin conexión) y queda PENDING
 * hasta que el motor de sincronización la envía al servidor.
 *
 * <p><b>Roles:</b> el ADMIN crea, asigna, supervisa y elimina; el INSPECTOR solo ve y ejecuta las
 * inspecciones que tiene asignadas. Estas validaciones locales se repiten en el servidor
 * (transacciones y reglas de seguridad de Firestore, o la API REST).</p>
 */
public class InspectionRepository extends BaseRepository {

    private final AppDatabase db;
    private final SessionManager session;
    private final Runnable requestSync;

    public InspectionRepository(AppDatabase db, SessionManager session, AppExecutors executors, Runnable requestSync) {
        super(executors);
        this.db = db;
        this.session = session;
        this.requestSync = requestSync;
    }

    // ------------------------------------------------------------------ consultas

    /** ADMIN: todas las inspecciones. INSPECTOR: solo las asignadas a él. */
    public LiveData<List<InspectionRow>> observeRows() {
        if (session.isAdmin()) {
            return db.inspectionDao().observeRows();
        }
        return db.inspectionDao().observeRowsForAssignee(String.valueOf(session.getUserId()));
    }

    /** Inspecciones que el inspector ya tiene ese día (para avisar antes de guardar). */
    public void countForInspectorOnDay(String inspectorId, long scheduledAt, ResultCallback<Integer> callback) {
        run(callback, () -> OperationResult.success(countSameDay(inspectorId, scheduledAt)));
    }

    public LiveData<InspectionRow> observeRow(String id) {
        return db.inspectionDao().observeRow(id);
    }

    public LiveData<List<CheckpointRow>> observeCheckpoints(String inspectionId, String templateId) {
        return db.answerDao().observeCheckpoints(inspectionId, templateId);
    }

    // ------------------------------------------------------------------ escritura

    /**
     * Crea y asigna una inspección. Reglas: solo ADMIN; el asignado debe ser INSPECTOR activo;
     * fecha dentro de la ventana de 8 días; máximo 5 inspecciones por inspector y día.
     */
    public void create(String name, String templateId, String locationId, String assignedToId, long scheduledAt,
                       ResultCallback<String> callback) {
        run(callback, () -> {
            if (db.templateDao().findById(templateId) == null) {
                return OperationResult.failure("La plantilla seleccionada no existe");
            }
            UserEntity assignee = assignedToId == null ? null : db.userDao().findById(assignedToId);
            String error = AssignmentRules.validateNewAssignment(session.getUserRole(),
                    assignee == null ? null : assignee.role, assignee != null && assignee.active,
                    assignee == null ? null : assignee.fullName, scheduledAt, System.currentTimeMillis(),
                    countSameDay(assignedToId, scheduledAt));
            if (error != null) {
                return OperationResult.failure(error);
            }
            InspectionEntity e = new InspectionEntity();
            e.id = Ids.newId();
            e.name = name.trim();
            e.templateId = templateId;
            e.locationId = locationId;
            e.assignedToId = assignedToId;
            e.createdById = session.getUserId();
            e.scheduledAt = scheduledAt;
            e.status = InspectionStatus.PENDING;
            e.createdAt = System.currentTimeMillis();
            e.markDirty();
            db.inspectionDao().upsert(e);
            requestSync.run();
            return OperationResult.success(e.id);
        });
    }

    /** Registra (o actualiza) la respuesta y observación de un punto de control. */
    public void saveAnswer(String inspectionId, String questionId, String result, String observation,
                           ResultCallback<Void> callback) {
        run(callback, () -> {
            String[] error = new String[1];
            db.runInTransaction(() -> {
                InspectionEntity e = db.inspectionDao().findById(inspectionId);
                if (e == null) {
                    error[0] = "La inspección no existe";
                    return;
                }
                if (InspectionStatus.COMPLETED.equals(e.status)) {
                    error[0] = "La inspección ya fue completada y no puede modificarse";
                    return;
                }
                if (!isAssignee(e)) {
                    error[0] = NOT_ASSIGNEE;
                    return;
                }
                AnswerEntity a = db.answerDao().find(inspectionId, questionId);
                if (a == null) {
                    a = new AnswerEntity();
                    a.id = Ids.newId();
                    a.inspectionId = inspectionId;
                    a.questionId = questionId;
                }
                a.result = result;
                a.observation = trimToNull(observation);
                a.answeredAt = System.currentTimeMillis();
                db.answerDao().upsert(a);
                recompute(e);
            });
            if (error[0] != null) {
                return OperationResult.failure(error[0]);
            }
            requestSync.run();
            return OperationResult.success(null);
        });
    }

    public void clearAnswer(String inspectionId, String questionId, ResultCallback<Void> callback) {
        run(callback, () -> {
            String[] error = new String[1];
            db.runInTransaction(() -> {
                InspectionEntity e = db.inspectionDao().findById(inspectionId);
                if (e == null || InspectionStatus.COMPLETED.equals(e.status)) {
                    error[0] = "La inspección no puede modificarse";
                    return;
                }
                if (!isAssignee(e)) {
                    error[0] = NOT_ASSIGNEE;
                    return;
                }
                db.answerDao().delete(inspectionId, questionId);
                recompute(e);
            });
            if (error[0] != null) {
                return OperationResult.failure(error[0]);
            }
            requestSync.run();
            return OperationResult.success(null);
        });
    }

    public void updateNotes(String inspectionId, String notes, ResultCallback<Void> callback) {
        run(callback, () -> {
            InspectionEntity e = db.inspectionDao().findById(inspectionId);
            if (e == null || InspectionStatus.COMPLETED.equals(e.status)) {
                return OperationResult.failure("La inspección no puede modificarse");
            }
            if (!isAssignee(e)) {
                return OperationResult.failure(NOT_ASSIGNEE);
            }
            e.generalNotes = trimToNull(notes);
            e.markDirty();
            db.inspectionDao().upsert(e);
            requestSync.run();
            return OperationResult.success(null);
        });
    }

    /** Finaliza la inspección si todos los puntos obligatorios tienen respuesta. */
    public void complete(String inspectionId, ResultCallback<Void> callback) {
        run(callback, () -> {
            InspectionEntity e = db.inspectionDao().findById(inspectionId);
            if (e == null) {
                return OperationResult.failure("La inspección no existe");
            }
            if (InspectionStatus.COMPLETED.equals(e.status)) {
                return OperationResult.success(null);
            }
            if (!isAssignee(e)) {
                return OperationResult.failure(NOT_ASSIGNEE);
            }
            // Una inspección vencida también puede completarse: completedAt conserva el atraso.
            InspectionMetrics metrics = metrics(e);
            if (metrics.total == 0) {
                return OperationResult.failure("La plantilla no tiene puntos de control");
            }
            if (metrics.missingRequired > 0) {
                return OperationResult.failure(metrics.missingRequired == 1
                        ? "Falta 1 punto de control obligatorio por responder"
                        : "Faltan " + metrics.missingRequired + " puntos de control obligatorios por responder");
            }
            long now = System.currentTimeMillis();
            e.progress = metrics.progress;
            e.compliance = metrics.compliance;
            e.status = InspectionStatus.COMPLETED;
            e.completedAt = now;
            if (e.startedAt == null) {
                e.startedAt = now;
            }
            e.markDirty();
            db.inspectionDao().upsert(e);
            requestSync.run();
            return OperationResult.success(null);
        });
    }

    /** Solo un ADMIN puede eliminar (de forma lógica) una inspección; libera su cupo del día. */
    public void delete(String inspectionId, ResultCallback<Void> callback) {
        run(callback, () -> {
            InspectionEntity e = db.inspectionDao().findById(inspectionId);
            if (e == null) {
                return OperationResult.success(null);
            }
            if (!session.isAdmin()) {
                return OperationResult.failure("Solo un administrador puede eliminar inspecciones");
            }
            db.runInTransaction(() -> {
                db.answerDao().deleteByInspection(inspectionId);
                db.incidentDao().deleteByInspection(inspectionId);
                if (e.version == 0) {
                    db.inspectionDao().deleteById(inspectionId);
                } else {
                    e.deleted = true;
                    e.markDirty();
                    db.inspectionDao().upsert(e);
                }
            });
            requestSync.run();
            return OperationResult.success(null);
        });
    }

    // ------------------------------------------------------------------ dashboard

    /** Actividad reciente derivada de inspecciones e incidencias locales. */
    public void loadActivity(int limit, ResultCallback<List<ActivityItem>> callback) {
        run(callback, () -> {
            List<ActivityItem> items = new ArrayList<>();
            List<InspectionRow> rows = session.isAdmin() ? db.inspectionDao().getRows()
                    : db.inspectionDao().getRowsForAssignee(String.valueOf(session.getUserId()));
            for (InspectionRow row : rows) {
                InspectionEntity i = row.inspection;
                String who = row.assigneeName != null ? row.assigneeName : "Un inspector";
                String where = row.locationName != null ? row.locationName : "";
                if (i.completedAt != null) {
                    items.add(new ActivityItem(i.name + " completada", i.completedAt));
                }
                if (i.startedAt != null) {
                    items.add(new ActivityItem(who + " inició la inspección en " + where, i.startedAt));
                }
                if (i.createdAt > 0) {
                    items.add(new ActivityItem("Nueva inspección programada: " + i.name, i.createdAt));
                }
            }
            for (IncidentRow row : db.incidentDao().getRecent(limit)) {
                String target = row.inspectionName != null ? row.inspectionName : "una inspección";
                items.add(new ActivityItem("Incidencia registrada en " + target, row.incident.createdAt));
            }
            Collections.sort(items, (a, b) -> Long.compare(b.timestamp, a.timestamp));
            return OperationResult.success(items.size() > limit ? new ArrayList<>(items.subList(0, limit)) : items);
        });
    }

    // ------------------------------------------------------------------ internos

    private static final String NOT_ASSIGNEE = "Solo el inspector asignado puede ejecutar esta inspección";

    private boolean isAssignee(InspectionEntity e) {
        return e.assignedToId != null && e.assignedToId.equals(session.getUserId());
    }

    private int countSameDay(String inspectorId, long scheduledAt) {
        if (inspectorId == null) {
            return 0;
        }
        java.time.LocalDate day = BusinessCalendar.dayOf(scheduledAt);
        return db.inspectionDao().countForAssigneeBetween(inspectorId, BusinessCalendar.startOfDay(day),
                BusinessCalendar.startOfDay(day.plusDays(1)));
    }

    private InspectionMetrics metrics(InspectionEntity e) {
        List<QuestionEntity> questions = db.questionDao().findActiveByTemplate(e.templateId);
        List<InspectionMetrics.Point> points = new ArrayList<>();
        for (QuestionEntity q : questions) {
            points.add(new InspectionMetrics.Point(q.id, q.required));
        }
        Map<String, String> results = new HashMap<>();
        for (AnswerEntity a : db.answerDao().findByInspection(e.id)) {
            results.put(a.questionId, a.result);
        }
        return InspectionMetrics.compute(points, results);
    }

    /** Recalcula progreso, cumplimiento y estado tras un cambio de respuestas. */
    private void recompute(InspectionEntity e) {
        InspectionMetrics m = metrics(e);
        e.progress = m.progress;
        e.compliance = m.compliance;
        if (!InspectionStatus.COMPLETED.equals(e.status)) {
            e.status = m.answered > 0 ? InspectionStatus.IN_PROGRESS : InspectionStatus.PENDING;
            if (m.answered > 0 && e.startedAt == null) {
                e.startedAt = System.currentTimeMillis();
            }
        }
        e.markDirty();
        db.inspectionDao().upsert(e);
    }
}
