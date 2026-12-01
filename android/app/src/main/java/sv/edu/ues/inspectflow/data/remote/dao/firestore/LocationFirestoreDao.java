package sv.edu.ues.inspectflow.data.remote.dao.firestore;

import androidx.annotation.Nullable;

import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.Transaction;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import sv.edu.ues.inspectflow.data.remote.dao.LocationRemoteDao;
import sv.edu.ues.inspectflow.data.remote.dto.LocationDto;
import sv.edu.ues.inspectflow.domain.GeoLocation;

/** Implementación Cloud Firestore del DAO remoto de ubicaciones (colección {@code locations}). */
public class LocationFirestoreDao extends FirestoreSyncDao<LocationDto> implements LocationRemoteDao {

    public LocationFirestoreDao(FirebaseFirestore db, FirebaseSession session) {
        super(db, session, FirestoreValues.LOCATIONS);
    }

    @Override
    protected LocationDto fromMap(String id, Map<String, Object> data) {
        LocationDto d = new LocationDto();
        d.id = id;
        d.name = FirestoreValues.string(data.get("name"));
        d.address = FirestoreValues.string(data.get("address"));
        d.description = FirestoreValues.string(data.get("description"));
        d.reference = FirestoreValues.string(data.get("reference"));
        d.latitude = doubleValue(data.get("latitude"));
        d.longitude = doubleValue(data.get("longitude"));
        d.deleted = deleted(data);
        d.version = version(data);
        d.updatedAt = updatedAt(data);
        d.clientUpdatedAt = clientUpdatedAtOf(data);
        return d;
    }

    static Map<String, Object> toFields(LocationDto d) {
        Map<String, Object> m = new HashMap<>();
        m.put("name", d.name.trim());
        m.put("address", FirestoreValues.trimToNull(d.address));
        m.put("description", FirestoreValues.trimToNull(d.description));
        m.put("reference", FirestoreValues.trimToNull(d.reference));
        // Punto en el mapa: ambas coordenadas o ninguna.
        boolean point = GeoLocation.hasPoint(d.latitude, d.longitude);
        m.put("latitude", point ? d.latitude : null);
        m.put("longitude", point ? d.longitude : null);
        return m;
    }

    private static Double doubleValue(Object value) {
        return value instanceof Number ? ((Number) value).doubleValue() : null;
    }

    @Override
    protected Long baseVersion(LocationDto item) {
        return item.version;
    }

    @Override
    protected Long clientUpdatedAt(LocationDto item) {
        return item.clientUpdatedAt;
    }

    @Override
    protected Map<String, Object> buildFields(String id, LocationDto item, @Nullable DocumentSnapshot current,
                                              Transaction tx, Actor actor, List<TxWrite> extraWrites) throws Rejection {
        if (FirestoreValues.isBlank(item.name)) {
            throw Rejection.validation("El nombre de la ubicación es obligatorio");
        }
        if (!GeoLocation.isValid(item.latitude, item.longitude)) {
            throw Rejection.validation("Las coordenadas de la ubicación no son válidas");
        }
        return toFields(item);
    }

    @Nullable
    @Override
    protected Rejection checkWriteAccess(@Nullable DocumentSnapshot current, Actor actor) {
        return actor.admin ? null : Rejection.forbidden("Solo un administrador puede modificar las ubicaciones");
    }

    @Nullable
    @Override
    protected Rejection checkDeleteAccess(DocumentSnapshot current, Actor actor) {
        return checkWriteAccess(current, actor);
    }

    @Override
    protected String conflictMessage() {
        return "La ubicación fue modificada en el servidor";
    }

    @Override
    protected String notFoundMessage() {
        return "Ubicación no encontrada";
    }
}
