package sv.edu.ues.inspectflow.data.remote.dao.firestore;

import androidx.annotation.Nullable;

import com.google.firebase.firestore.CollectionReference;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.FirebaseFirestoreException;
import com.google.firebase.firestore.Query;
import com.google.firebase.firestore.Transaction;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import sv.edu.ues.inspectflow.data.remote.dao.IncidentRemoteDao;
import sv.edu.ues.inspectflow.data.remote.dto.IncidentDto;
import sv.edu.ues.inspectflow.domain.IncidentPriority;
import sv.edu.ues.inspectflow.domain.IncidentStatus;

/**
 * Implementación Cloud Firestore del DAO remoto de incidencias (colección {@code incidents}).
 * Cada incidencia copia los participantes de su inspección para que las consultas y las reglas
 * de seguridad no necesiten leer la inspección.
 */
public class IncidentFirestoreDao extends FirestoreSyncDao<IncidentDto> implements IncidentRemoteDao {

    public IncidentFirestoreDao(FirebaseFirestore db, FirebaseSession session) {
        super(db, session, FirestoreValues.INCIDENTS);
    }

    @Override
    protected IncidentDto fromMap(String id, Map<String, Object> data) {
        IncidentDto d = new IncidentDto();
        d.id = id;
        d.inspectionId = FirestoreValues.string(data.get("inspectionId"));
        d.questionId = FirestoreValues.string(data.get("questionId"));
        d.description = FirestoreValues.string(data.get("description"));
        d.priority = FirestoreValues.string(data.get("priority"));
        d.status = FirestoreValues.string(data.get("status"));
        d.createdById = FirestoreValues.string(data.get("createdById"));
        d.deleted = deleted(data);
        d.version = version(data);
        d.createdAt = createdAt(data);
        d.updatedAt = updatedAt(data);
        d.clientUpdatedAt = clientUpdatedAtOf(data);
        return d;
    }

    @Override
    protected Long baseVersion(IncidentDto item) {
        return item.version;
    }

    @Override
    protected Long clientUpdatedAt(IncidentDto item) {
        return item.clientUpdatedAt;
    }

    @Override
    protected Query visibleQuery(CollectionReference col, Actor actor) {
        return actor.admin ? col : col.whereArrayContains(FirestoreValues.PARTICIPANTS, actor.uid);
    }

    @Nullable
    @Override
    protected Rejection checkWriteAccess(@Nullable DocumentSnapshot current, Actor actor) {
        if (current == null || actor.admin) {
            return null;
        }
        return InspectionFirestoreDao.isParticipant(current, actor.uid)
                ? null : Rejection.forbidden("No tienes acceso a esta incidencia");
    }

    @Nullable
    @Override
    protected Rejection checkDeleteAccess(DocumentSnapshot current, Actor actor) {
        if (actor.admin || actor.uid.equals(current.getString("createdById"))) {
            return null;
        }
        return Rejection.forbidden("Solo quien registró la incidencia puede eliminarla");
    }

    @Override
    protected Map<String, Object> buildFields(String id, IncidentDto in, @Nullable DocumentSnapshot current,
                                              Transaction tx, Actor actor, List<TxWrite> extraWrites)
            throws FirebaseFirestoreException, Rejection {
        if (FirestoreValues.isBlank(in.description)) {
            throw Rejection.validation("La descripción de la incidencia es obligatoria");
        }
        if (in.inspectionId == null) {
            throw Rejection.validation("La incidencia debe pertenecer a una inspección");
        }
        DocumentSnapshot inspection = tx.get(db.collection(FirestoreValues.INSPECTIONS).document(in.inspectionId));
        if (!inspection.exists()) {
            throw Rejection.validation("La inspección asociada aún no existe en el servidor");
        }
        if (!actor.admin && !InspectionFirestoreDao.isParticipant(inspection, actor.uid)) {
            throw Rejection.forbidden("No tienes acceso a esta inspección");
        }
        if (current != null && !in.inspectionId.equals(current.getString("inspectionId"))) {
            throw Rejection.validation("Una incidencia no puede moverse a otra inspección");
        }
        if (in.questionId != null) {
            String templateId = inspection.getString("templateId");
            DocumentSnapshot template = templateId == null ? null
                    : tx.get(db.collection(FirestoreValues.TEMPLATES).document(templateId));
            boolean belongs = false;
            if (template != null && template.exists()) {
                for (Map<String, Object> q : FirestoreValues.mapList(template.get(TemplateFirestoreDao.QUESTIONS))) {
                    if (in.questionId.equals(q.get("id"))) {
                        belongs = true;
                        break;
                    }
                }
            }
            if (!belongs) {
                throw Rejection.validation("El punto de control no pertenece a la inspección");
            }
        }
        String priority = in.priority;
        if (!IncidentPriority.HIGH.equals(priority) && !IncidentPriority.MEDIUM.equals(priority)
                && !IncidentPriority.LOW.equals(priority)) {
            throw Rejection.validation("Prioridad no válida: " + priority);
        }
        String status = in.status == null ? IncidentStatus.OPEN : in.status;
        if (!IncidentStatus.OPEN.equals(status) && !IncidentStatus.RESOLVED.equals(status)) {
            throw Rejection.validation("Estado de incidencia no válido: " + status);
        }

        Map<String, Object> m = new HashMap<>();
        m.put("inspectionId", in.inspectionId);
        m.put("questionId", in.questionId);
        m.put("description", in.description.trim());
        m.put("priority", priority);
        m.put("status", status);
        m.put("createdById", current != null ? current.getString("createdById") : actor.uid);
        m.put(FirestoreValues.PARTICIPANTS, FirestoreValues.stringList(inspection.get(FirestoreValues.PARTICIPANTS)));
        if (current == null && in.createdAt != null && in.createdAt > 0) {
            m.put(FirestoreValues.CREATED_AT, FirestoreValues.timestamp(in.createdAt));
        }
        return m;
    }

    @Override
    protected String conflictMessage() {
        return "La incidencia fue modificada en el servidor";
    }

    @Override
    protected String notFoundMessage() {
        return "Incidencia no encontrada";
    }
}
