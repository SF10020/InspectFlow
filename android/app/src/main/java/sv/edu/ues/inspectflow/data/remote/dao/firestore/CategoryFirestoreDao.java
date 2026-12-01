package sv.edu.ues.inspectflow.data.remote.dao.firestore;

import androidx.annotation.Nullable;

import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.QuerySnapshot;
import com.google.firebase.firestore.Source;
import com.google.firebase.firestore.Transaction;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import sv.edu.ues.inspectflow.data.remote.RemoteException;
import sv.edu.ues.inspectflow.data.remote.dao.CategoryRemoteDao;
import sv.edu.ues.inspectflow.data.remote.dto.CategoryDto;

/** Implementación Cloud Firestore del DAO remoto de categorías (colección {@code categories}). */
public class CategoryFirestoreDao extends FirestoreSyncDao<CategoryDto> implements CategoryRemoteDao {

    public CategoryFirestoreDao(FirebaseFirestore db, FirebaseSession session) {
        super(db, session, FirestoreValues.CATEGORIES);
    }

    @Override
    protected CategoryDto fromMap(String id, Map<String, Object> data) {
        CategoryDto d = new CategoryDto();
        d.id = id;
        d.name = FirestoreValues.string(data.get("name"));
        d.description = FirestoreValues.string(data.get("description"));
        d.color = FirestoreValues.string(data.get("color"));
        d.deleted = deleted(data);
        d.version = version(data);
        d.updatedAt = updatedAt(data);
        d.clientUpdatedAt = clientUpdatedAtOf(data);
        return d;
    }

    /** Campos de negocio del documento (también los usa el cargador del catálogo inicial). */
    static Map<String, Object> toFields(CategoryDto d) {
        Map<String, Object> m = new HashMap<>();
        m.put("name", d.name.trim());
        m.put("description", FirestoreValues.trimToNull(d.description));
        m.put("color", FirestoreValues.trimToNull(d.color));
        return m;
    }

    @Override
    protected Long baseVersion(CategoryDto item) {
        return item.version;
    }

    @Override
    protected Long clientUpdatedAt(CategoryDto item) {
        return item.clientUpdatedAt;
    }

    @Override
    protected Map<String, Object> buildFields(String id, CategoryDto item, @Nullable DocumentSnapshot current,
                                              Transaction tx, Actor actor, List<TxWrite> extraWrites) throws Rejection {
        if (FirestoreValues.isBlank(item.name)) {
            throw Rejection.validation("El nombre de la categoría es obligatorio");
        }
        return toFields(item);
    }

    @Nullable
    @Override
    protected Rejection checkWriteAccess(@Nullable DocumentSnapshot current, Actor actor) {
        return actor.admin ? null : Rejection.forbidden("Solo un administrador puede modificar las categorías");
    }

    @Nullable
    @Override
    protected Rejection checkDeleteAccess(DocumentSnapshot current, Actor actor) {
        return checkWriteAccess(current, actor);
    }

    @Override
    protected void beforeDelete(String id, Actor actor) throws RemoteException {
        QuerySnapshot active = FirestoreCaller.await(db.collection(FirestoreValues.TEMPLATES)
                .whereEqualTo("categoryId", id)
                .whereEqualTo(FirestoreValues.DELETED, false)
                .limit(1)
                .get(Source.SERVER));
        if (!active.isEmpty()) {
            throw Rejection.validation("No se puede eliminar: la categoría tiene plantillas activas")
                    .toRemoteException();
        }
    }

    @Override
    protected String conflictMessage() {
        return "La categoría fue modificada en el servidor";
    }

    @Override
    protected String notFoundMessage() {
        return "Categoría no encontrada";
    }
}
