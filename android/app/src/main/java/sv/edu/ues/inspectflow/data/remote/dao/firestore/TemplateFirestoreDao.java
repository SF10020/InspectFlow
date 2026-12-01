package sv.edu.ues.inspectflow.data.remote.dao.firestore;

import androidx.annotation.Nullable;

import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.FirebaseFirestoreException;
import com.google.firebase.firestore.Transaction;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import sv.edu.ues.inspectflow.data.remote.dao.TemplateRemoteDao;
import sv.edu.ues.inspectflow.data.remote.dto.QuestionDto;
import sv.edu.ues.inspectflow.data.remote.dto.TemplateDto;

/**
 * Implementación Cloud Firestore del DAO remoto de plantillas (colección {@code templates}).
 * Las preguntas (puntos de control) se guardan dentro del documento de la plantilla, como un
 * agregado. Una pregunta quitada se marca {@code deleted} y nunca se borra, para no romper el
 * historial de inspecciones que ya la respondieron.
 */
public class TemplateFirestoreDao extends FirestoreSyncDao<TemplateDto> implements TemplateRemoteDao {

    static final String QUESTIONS = "questions";

    public TemplateFirestoreDao(FirebaseFirestore db, FirebaseSession session) {
        super(db, session, FirestoreValues.TEMPLATES);
    }

    @Override
    protected TemplateDto fromMap(String id, Map<String, Object> data) {
        TemplateDto d = new TemplateDto();
        d.id = id;
        d.name = FirestoreValues.string(data.get("name"));
        d.description = FirestoreValues.string(data.get("description"));
        d.categoryId = FirestoreValues.string(data.get("categoryId"));
        d.estimatedMinutes = FirestoreValues.intValue(data.get("estimatedMinutes"));
        d.deleted = deleted(data);
        d.version = version(data);
        d.updatedAt = updatedAt(data);
        d.clientUpdatedAt = clientUpdatedAtOf(data);
        d.questions = new ArrayList<>();
        for (Map<String, Object> q : FirestoreValues.mapList(data.get(QUESTIONS))) {
            d.questions.add(questionFromMap(q));
        }
        return d;
    }

    static QuestionDto questionFromMap(Map<String, Object> q) {
        QuestionDto qd = new QuestionDto();
        qd.id = FirestoreValues.string(q.get("id"));
        qd.text = FirestoreValues.string(q.get("text"));
        qd.position = FirestoreValues.intValue(q.get("position"));
        Boolean required = FirestoreValues.bool(q.get("required"));
        qd.required = required == null || required;
        qd.deleted = FirestoreValues.isTrue(q.get("deleted"));
        return qd;
    }

    static Map<String, Object> questionToMap(QuestionDto q, int position) {
        Map<String, Object> m = new HashMap<>();
        m.put("id", q.id);
        m.put("text", q.text == null ? "" : q.text.trim());
        m.put("position", q.position != null ? q.position : position);
        m.put("required", q.required == null || q.required);
        m.put("deleted", Boolean.TRUE.equals(q.deleted));
        return m;
    }

    /** Campos de negocio del documento (también los usa el cargador del catálogo inicial). */
    static Map<String, Object> toFields(TemplateDto d, List<Map<String, Object>> questions) {
        Map<String, Object> m = new HashMap<>();
        m.put("name", d.name.trim());
        m.put("description", FirestoreValues.trimToNull(d.description));
        m.put("categoryId", d.categoryId);
        m.put("estimatedMinutes", d.estimatedMinutes == null ? 10 : d.estimatedMinutes);
        m.put(QUESTIONS, questions);
        return m;
    }

    @Override
    protected Long baseVersion(TemplateDto item) {
        return item.version;
    }

    @Override
    protected Long clientUpdatedAt(TemplateDto item) {
        return item.clientUpdatedAt;
    }

    @Override
    protected Map<String, Object> buildFields(String id, TemplateDto item, @Nullable DocumentSnapshot current,
                                              Transaction tx, Actor actor, List<TxWrite> extraWrites)
            throws FirebaseFirestoreException, Rejection {
        if (FirestoreValues.isBlank(item.name)) {
            throw Rejection.validation("El nombre de la plantilla es obligatorio");
        }
        if (item.categoryId == null) {
            throw Rejection.validation("La categoría es obligatoria");
        }
        DocumentSnapshot category = tx.get(db.collection(FirestoreValues.CATEGORIES).document(item.categoryId));
        if (!category.exists() || FirestoreValues.isTrue(category.get(FirestoreValues.DELETED))) {
            throw Rejection.validation("La categoría indicada no existe o fue eliminada");
        }

        List<QuestionDto> incoming = item.questions == null ? new ArrayList<>() : item.questions;
        int active = 0;
        for (QuestionDto q : incoming) {
            if (!Boolean.TRUE.equals(q.deleted)) {
                active++;
            }
        }
        if (active == 0) {
            throw Rejection.validation("La plantilla debe tener al menos un punto de control");
        }

        // Fusión: se conservan (marcadas como eliminadas) las preguntas que ya no vienen.
        Map<String, Map<String, Object>> merged = new LinkedHashMap<>();
        Set<String> seen = new HashSet<>();
        int position = 1;
        for (QuestionDto q : incoming) {
            if (q.id == null || !seen.add(q.id)) {
                throw Rejection.validation("La plantilla contiene preguntas repetidas o sin identificador");
            }
            if (FirestoreValues.isBlank(q.text) && !Boolean.TRUE.equals(q.deleted)) {
                throw Rejection.validation("Todos los puntos de control deben tener texto");
            }
            merged.put(q.id, questionToMap(q, position));
            position++;
        }
        if (current != null) {
            for (Map<String, Object> old : FirestoreValues.mapList(current.get(QUESTIONS))) {
                String qid = FirestoreValues.string(old.get("id"));
                if (qid != null && !seen.contains(qid)) {
                    Map<String, Object> removed = new HashMap<>(old);
                    removed.put("deleted", true);
                    merged.put(qid, removed);
                }
            }
        }
        return toFields(item, new ArrayList<>(merged.values()));
    }

    @Nullable
    @Override
    protected Rejection checkWriteAccess(@Nullable DocumentSnapshot current, Actor actor) {
        return actor.admin ? null : Rejection.forbidden("Solo un administrador puede modificar las plantillas");
    }

    @Nullable
    @Override
    protected Rejection checkDeleteAccess(DocumentSnapshot current, Actor actor) {
        return checkWriteAccess(current, actor);
    }

    @Override
    protected String conflictMessage() {
        return "La plantilla fue modificada en el servidor";
    }

    @Override
    protected String notFoundMessage() {
        return "Plantilla no encontrada";
    }
}
