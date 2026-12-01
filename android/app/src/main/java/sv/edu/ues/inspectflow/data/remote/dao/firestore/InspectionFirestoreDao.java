package sv.edu.ues.inspectflow.data.remote.dao.firestore;

import android.util.Log;

import androidx.annotation.Nullable;

import com.google.firebase.firestore.CollectionReference;
import com.google.firebase.firestore.DocumentReference;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FieldValue;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.FirebaseFirestoreException;
import com.google.firebase.firestore.Query;
import com.google.firebase.firestore.QuerySnapshot;
import com.google.firebase.firestore.Source;
import com.google.firebase.firestore.Transaction;
import com.google.firebase.firestore.WriteBatch;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import sv.edu.ues.inspectflow.data.remote.RemoteException;
import sv.edu.ues.inspectflow.data.remote.dao.InspectionRemoteDao;
import sv.edu.ues.inspectflow.data.remote.dto.AnswerDto;
import sv.edu.ues.inspectflow.data.remote.dto.InspectionDto;
import sv.edu.ues.inspectflow.domain.AnswerResult;
import sv.edu.ues.inspectflow.domain.AssignmentRules;
import sv.edu.ues.inspectflow.domain.BusinessCalendar;
import sv.edu.ues.inspectflow.domain.InspectionMetrics;
import sv.edu.ues.inspectflow.domain.InspectionStatus;
import sv.edu.ues.inspectflow.domain.Roles;

/**
 * Implementación Cloud Firestore del DAO remoto de inspecciones (colección {@code inspections}).
 * Las respuestas se guardan dentro del documento de la inspección (agregado).
 *
 * <p>Reglas de negocio aplicadas en la transacción (las mismas que tenía la API REST):</p>
 * <ul>
 *   <li>Solo un ADMIN crea inspecciones, y solo las asigna a usuarios con rol INSPECTOR.</li>
 *   <li>Fecha programada dentro de la ventana de 8 días; máximo 5 inspecciones por inspector y día.</li>
 *   <li>Asignado, fecha, plantilla y ubicación no cambian después de crearla.</li>
 *   <li>Solo el inspector asignado la ejecuta; una inspección COMPLETADA ya no se modifica.</li>
 *   <li>No se puede completar si faltan puntos obligatorios; progreso y cumplimiento se recalculan.</li>
 *   <li>El inspector solo accede a sus inspecciones; el ADMIN a todas.</li>
 * </ul>
 */
public class InspectionFirestoreDao extends FirestoreSyncDao<InspectionDto> implements InspectionRemoteDao {

    private static final String TAG = "InspectionFirestoreDao";
    static final String ANSWERS = "answers";
    /** Día programado (yyyy-MM-dd, zona de la operación): clave del cupo diario del inspector. */
    static final String SCHEDULED_DAY = "scheduledDay";
    /** Datos de ejecución que solo modifica el inspector asignado. */
    private static final String[] EXECUTION_FIELDS = {"status", "progress", "compliance", "generalNotes",
            "startedAt", "completedAt", ANSWERS};

    public InspectionFirestoreDao(FirebaseFirestore db, FirebaseSession session) {
        super(db, session, FirestoreValues.INSPECTIONS);
    }

    @Override
    protected InspectionDto fromMap(String id, Map<String, Object> data) {
        InspectionDto d = new InspectionDto();
        d.id = id;
        d.name = FirestoreValues.string(data.get("name"));
        d.templateId = FirestoreValues.string(data.get("templateId"));
        d.locationId = FirestoreValues.string(data.get("locationId"));
        d.assignedToId = FirestoreValues.string(data.get("assignedToId"));
        d.createdById = FirestoreValues.string(data.get("createdById"));
        d.scheduledAt = FirestoreValues.millis(data.get("scheduledAt"));
        d.status = FirestoreValues.string(data.get("status"));
        d.progress = FirestoreValues.intValue(data.get("progress"));
        d.compliance = FirestoreValues.intValue(data.get("compliance"));
        d.generalNotes = FirestoreValues.string(data.get("generalNotes"));
        d.startedAt = FirestoreValues.millis(data.get("startedAt"));
        d.completedAt = FirestoreValues.millis(data.get("completedAt"));
        d.deleted = deleted(data);
        d.version = version(data);
        d.createdAt = createdAt(data);
        d.updatedAt = updatedAt(data);
        d.clientUpdatedAt = clientUpdatedAtOf(data);
        d.answers = new ArrayList<>();
        for (Map<String, Object> a : FirestoreValues.mapList(data.get(ANSWERS))) {
            AnswerDto ad = new AnswerDto();
            ad.id = FirestoreValues.string(a.get("id"));
            ad.questionId = FirestoreValues.string(a.get("questionId"));
            ad.result = FirestoreValues.string(a.get("result"));
            ad.observation = FirestoreValues.string(a.get("observation"));
            ad.answeredAt = FirestoreValues.millis(a.get("answeredAt"));
            d.answers.add(ad);
        }
        return d;
    }

    @Override
    protected Long baseVersion(InspectionDto item) {
        return item.version;
    }

    @Override
    protected Long clientUpdatedAt(InspectionDto item) {
        return item.clientUpdatedAt;
    }

    @Override
    protected Query visibleQuery(CollectionReference col, Actor actor) {
        // ADMIN: todas. INSPECTOR: solo las asignadas a él (participants = [assignedToId]).
        // Las reglas de Firestore rechazan cualquier otra consulta de un inspector.
        return actor.admin ? col : col.whereArrayContains(FirestoreValues.PARTICIPANTS, actor.uid);
    }

    @Nullable
    @Override
    protected Rejection checkWriteAccess(@Nullable DocumentSnapshot current, Actor actor) {
        if (current == null) {
            return actor.admin ? null : Rejection.forbidden(AssignmentRules.checkCreator(Roles.INSPECTOR));
        }
        if (actor.admin || actor.uid.equals(current.getString("assignedToId"))) {
            return null;
        }
        return Rejection.forbidden("No tienes acceso a esta inspección");
    }

    @Nullable
    @Override
    protected Rejection checkDeleteAccess(DocumentSnapshot current, Actor actor) {
        return actor.admin ? null : Rejection.forbidden("Solo un administrador puede eliminar inspecciones");
    }

    @Override
    protected boolean serverAlwaysWins(DocumentSnapshot current) {
        return InspectionStatus.COMPLETED.equals(current.getString("status"));
    }

    /**
     * Creación (solo ADMIN): valida que el asignado sea INSPECTOR activo, la ventana de 8 días y el
     * cupo de 5 inspecciones por día. El cupo se controla con el documento
     * {@code schedules/{inspectorId}_{yyyy-MM-dd}}, que se lee y se escribe en la misma
     * transacción: si dos administradores asignan a la vez, Firestore reintenta la transacción
     * que llegó segunda y esta ve el cupo actualizado, por lo que nunca se supera el máximo.
     *
     * <p>Actualización: el asignado, la fecha, la plantilla, la ubicación y el creador no cambian
     * (se toman del servidor). Solo el inspector asignado modifica la ejecución (respuestas,
     * observaciones, estado); para un ADMIN se conservan los datos de ejecución del servidor.</p>
     */
    @Override
    protected Map<String, Object> buildFields(String id, InspectionDto in, @Nullable DocumentSnapshot current,
                                              Transaction tx, Actor actor, List<TxWrite> extraWrites)
            throws FirebaseFirestoreException, Rejection {
        boolean creating = current == null;
        String name;
        String templateId;
        String locationId;
        String assignedToId;
        String createdById;
        Long scheduledAt;
        if (creating) {
            if (FirestoreValues.isBlank(in.name)) {
                throw Rejection.validation("El nombre de la inspección es obligatorio");
            }
            if (in.templateId == null || in.locationId == null || in.assignedToId == null || in.scheduledAt == null) {
                throw Rejection.validation("La plantilla, la ubicación, la fecha y el inspector son obligatorios");
            }
            name = in.name.trim();
            templateId = in.templateId;
            locationId = in.locationId;
            assignedToId = in.assignedToId;
            createdById = actor.uid;
            scheduledAt = in.scheduledAt;
        } else {
            name = current.getString("name");
            templateId = current.getString("templateId");
            locationId = current.getString("locationId");
            assignedToId = current.getString("assignedToId");
            createdById = current.getString("createdById");
            scheduledAt = FirestoreValues.millis(current.get("scheduledAt"));
            if (templateId == null || assignedToId == null || scheduledAt == null) {
                throw Rejection.validation("La inspección del servidor está incompleta");
            }
        }

        // ---- Lecturas (todas antes de escribir, como exige Firestore)
        DocumentSnapshot template = tx.get(db.collection(FirestoreValues.TEMPLATES).document(templateId));
        if (!template.exists()) {
            throw Rejection.validation("La plantilla indicada no existe");
        }
        if (creating) {
            DocumentSnapshot location = tx.get(db.collection(FirestoreValues.LOCATIONS).document(locationId));
            DocumentSnapshot assignee = tx.get(db.collection(FirestoreValues.USERS).document(assignedToId));
            DocumentReference slotRef = scheduleRef(assignedToId, BusinessCalendar.dayKey(scheduledAt));
            DocumentSnapshot slot = tx.get(slotRef);

            if (FirestoreValues.isTrue(template.get(FirestoreValues.DELETED))) {
                throw Rejection.validation("La plantilla seleccionada ya no está disponible");
            }
            if (!location.exists()) {
                throw Rejection.validation("La ubicación indicada no existe");
            }
            String error = AssignmentRules.checkAssignee(
                    assignee.exists() ? assignee.getString("role") : null,
                    !Boolean.FALSE.equals(assignee.getBoolean("active")));
            if (error == null) {
                error = AssignmentRules.checkPlanningWindow(scheduledAt, planningReference(in));
            }
            List<String> slotIds = new ArrayList<>(FirestoreValues.stringList(slot.get("inspections")));
            if (error == null && !slotIds.contains(id)) {
                error = AssignmentRules.checkDailyCapacity(slotIds.size(), assignee.getString("fullName"), scheduledAt);
            }
            if (error != null) {
                throw Rejection.validation(error);
            }
            if (!slotIds.contains(id)) {
                slotIds.add(id);
            }
            Map<String, Object> slotData = new HashMap<>();
            slotData.put("inspectorId", assignedToId);
            slotData.put("day", BusinessCalendar.dayKey(scheduledAt));
            slotData.put("inspections", slotIds);
            slotData.put(FirestoreValues.UPDATED_AT, FieldValue.serverTimestamp());
            extraWrites.add(t -> t.set(slotRef, slotData));
        }

        Map<String, Object> m = new HashMap<>();
        m.put("name", name);
        m.put("templateId", templateId);
        m.put("locationId", locationId);
        m.put("assignedToId", assignedToId);
        m.put("createdById", createdById);
        // Solo el inspector asignado (y el ADMIN para supervisar) pueden leer la inspección.
        m.put(FirestoreValues.PARTICIPANTS, Collections.singletonList(assignedToId));
        m.put("scheduledAt", FirestoreValues.timestamp(scheduledAt));
        m.put(SCHEDULED_DAY, BusinessCalendar.dayKey(scheduledAt));

        if (!creating && actor.admin) {
            // El ADMIN supervisa: la ejecución (respuestas, estado, fechas) se conserva tal cual.
            for (String field : EXECUTION_FIELDS) {
                m.put(field, current.get(field));
            }
            return m;
        }
        if (!creating && !actor.uid.equals(assignedToId)) {
            throw Rejection.forbidden("Solo el inspector asignado puede ejecutar esta inspección");
        }
        putExecution(m, in, current, template);
        return m;
    }

    /** Respuestas, métricas, estado y fechas de ejecución (validados contra la plantilla). */
    private void putExecution(Map<String, Object> m, InspectionDto in, @Nullable DocumentSnapshot current,
                              DocumentSnapshot template) throws Rejection {
        // Puntos de control de la plantilla
        Map<String, Boolean> requiredById = new HashMap<>();
        List<InspectionMetrics.Point> activePoints = new ArrayList<>();
        for (Map<String, Object> q : FirestoreValues.mapList(template.get(TemplateFirestoreDao.QUESTIONS))) {
            String qid = FirestoreValues.string(q.get("id"));
            if (qid == null) {
                continue;
            }
            Boolean req = FirestoreValues.bool(q.get("required"));
            boolean required = req == null || req;
            requiredById.put(qid, required);
            if (!FirestoreValues.isTrue(q.get("deleted"))) {
                activePoints.add(new InspectionMetrics.Point(qid, required));
            }
        }

        // Respuestas: se validan contra la plantilla; se conserva el id de una respuesta existente.
        Map<String, String> existingAnswerIds = new HashMap<>();
        if (current != null) {
            for (Map<String, Object> a : FirestoreValues.mapList(current.get(ANSWERS))) {
                String qid = FirestoreValues.string(a.get("questionId"));
                String aid = FirestoreValues.string(a.get("id"));
                if (qid != null && aid != null) {
                    existingAnswerIds.put(qid, aid);
                }
            }
        }
        long now = System.currentTimeMillis();
        List<Map<String, Object>> answers = new ArrayList<>();
        Map<String, String> results = new HashMap<>();
        Set<String> seen = new HashSet<>();
        if (in.answers != null) {
            for (AnswerDto a : in.answers) {
                if (a.questionId == null || !requiredById.containsKey(a.questionId)) {
                    throw Rejection.validation(
                            "Una respuesta hace referencia a un punto de control que no pertenece a la plantilla");
                }
                if (!seen.add(a.questionId)) {
                    throw Rejection.validation("Hay respuestas duplicadas para un mismo punto de control");
                }
                if (!AnswerResult.COMPLIES.equals(a.result) && !AnswerResult.NOT_COMPLIES.equals(a.result)
                        && !AnswerResult.NOT_APPLICABLE.equals(a.result)) {
                    throw Rejection.validation("Resultado de respuesta no válido: " + a.result);
                }
                String answerId = existingAnswerIds.containsKey(a.questionId)
                        ? existingAnswerIds.get(a.questionId) : a.id;
                Map<String, Object> am = new HashMap<>();
                am.put("id", answerId);
                am.put("questionId", a.questionId);
                am.put("result", a.result);
                am.put("observation", FirestoreValues.trimToNull(a.observation));
                am.put("answeredAt", FirestoreValues.timestamp(a.answeredAt != null ? a.answeredAt : now));
                answers.add(am);
                results.put(a.questionId, a.result);
            }
        }
        InspectionMetrics metrics = InspectionMetrics.compute(activePoints, results);

        // Estado (VENCIDA no se guarda: se calcula al mostrar)
        String status = in.status == null ? InspectionStatus.PENDING : in.status;
        if (!InspectionStatus.PENDING.equals(status) && !InspectionStatus.IN_PROGRESS.equals(status)
                && !InspectionStatus.COMPLETED.equals(status)) {
            throw Rejection.validation("Estado de inspección no válido: " + status);
        }
        Long startedAt = current != null ? FirestoreValues.millis(current.get("startedAt")) : null;
        Long completedAt;
        if (InspectionStatus.COMPLETED.equals(status)) {
            if (metrics.missingRequired > 0) {
                throw Rejection.validation("Faltan " + metrics.missingRequired
                        + " puntos de control obligatorios por responder");
            }
            // Fecha real de finalización: permite saber si se completó después del día programado.
            completedAt = in.completedAt != null ? in.completedAt : now;
            if (startedAt == null) {
                startedAt = in.startedAt != null ? in.startedAt : completedAt;
            }
        } else {
            if (!answers.isEmpty()) {
                status = InspectionStatus.IN_PROGRESS;
            }
            if (InspectionStatus.IN_PROGRESS.equals(status) && startedAt == null) {
                startedAt = in.startedAt != null ? in.startedAt : now;
            }
            completedAt = null;
        }
        m.put("status", status);
        m.put("progress", metrics.progress);
        m.put("compliance", metrics.compliance);
        m.put("generalNotes", FirestoreValues.trimToNull(in.generalNotes));
        m.put("startedAt", FirestoreValues.timestamp(startedAt));
        m.put("completedAt", FirestoreValues.timestamp(completedAt));
        m.put(ANSWERS, answers);
    }

    /** Al eliminar (solo ADMIN) se libera el cupo del inspector para ese día. */
    @Override
    protected void prepareDelete(Transaction tx, DocumentSnapshot current, Actor actor, List<TxWrite> extraWrites)
            throws FirebaseFirestoreException {
        String assignedToId = current.getString("assignedToId");
        String day = current.getString(SCHEDULED_DAY);
        if (day == null) {
            Long scheduledAt = FirestoreValues.millis(current.get("scheduledAt"));
            day = scheduledAt == null ? null : BusinessCalendar.dayKey(scheduledAt);
        }
        if (assignedToId == null || day == null) {
            return;
        }
        DocumentReference slotRef = scheduleRef(assignedToId, day);
        DocumentSnapshot slot = tx.get(slotRef);
        if (!slot.exists()) {
            return;
        }
        List<String> ids = new ArrayList<>(FirestoreValues.stringList(slot.get("inspections")));
        if (ids.remove(current.getId())) {
            Map<String, Object> changes = new HashMap<>();
            changes.put("inspections", ids);
            changes.put(FirestoreValues.UPDATED_AT, FieldValue.serverTimestamp());
            extraWrites.add(t -> t.update(slotRef, changes));
        }
    }

    private DocumentReference scheduleRef(String inspectorId, String day) {
        return db.collection(FirestoreValues.SCHEDULES).document(inspectorId + "_" + day);
    }

    /**
     * Momento de referencia para la ventana de 8 días: cuándo el ADMIN programó la inspección
     * (puede haberse creado sin conexión y sincronizarse después). Nunca posterior a "ahora".
     */
    private static long planningReference(InspectionDto in) {
        long now = System.currentTimeMillis();
        return in.createdAt != null && in.createdAt > 0 && in.createdAt <= now ? in.createdAt : now;
    }

    /** Las incidencias de una inspección eliminada también se marcan como eliminadas. */
    @Override
    protected void afterDelete(String id, Actor actor) {
        try {
            Query query = db.collection(FirestoreValues.INCIDENTS).whereEqualTo("inspectionId", id);
            if (!actor.admin) {
                query = query.whereArrayContains(FirestoreValues.PARTICIPANTS, actor.uid);
            }
            QuerySnapshot incidents = FirestoreCaller.await(query.get(Source.SERVER));
            WriteBatch batch = db.batch();
            int changes = 0;
            for (DocumentSnapshot doc : incidents.getDocuments()) {
                if (FirestoreValues.isTrue(doc.get(FirestoreValues.DELETED))) {
                    continue;
                }
                Map<String, Object> update = new HashMap<>();
                update.put(FirestoreValues.DELETED, true);
                update.put(FirestoreValues.VERSION, FirestoreValues.longOrZero(doc.get(FirestoreValues.VERSION)) + 1);
                update.put(FirestoreValues.UPDATED_AT, FieldValue.serverTimestamp());
                batch.update(doc.getReference(), update);
                changes++;
            }
            if (changes > 0) {
                FirestoreCaller.await(batch.commit());
            }
        } catch (RemoteException e) {
            // No es crítico: los demás dispositivos eliminan las incidencias al recibir la inspección eliminada.
            Log.w(TAG, "No se pudieron marcar como eliminadas las incidencias de " + id + ": " + e.getMessage());
        }
    }

    static boolean isParticipant(DocumentSnapshot doc, String uid) {
        return FirestoreValues.stringList(doc.get(FirestoreValues.PARTICIPANTS)).contains(uid);
    }

    @Override
    protected String conflictMessage() {
        return "La inspección tiene una versión más reciente en el servidor";
    }

    @Override
    protected String notFoundMessage() {
        return "Inspección no encontrada";
    }
}
