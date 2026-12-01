package sv.edu.ues.inspectflow.data.remote.dao.firestore;

import com.google.firebase.Timestamp;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.Query;
import com.google.firebase.firestore.QuerySnapshot;
import com.google.firebase.firestore.Source;

import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Map;

import sv.edu.ues.inspectflow.data.remote.RemoteException;
import sv.edu.ues.inspectflow.data.remote.dao.UserRemoteDao;
import sv.edu.ues.inspectflow.data.remote.dto.UserDto;
import sv.edu.ues.inspectflow.domain.Roles;

/**
 * Implementación Cloud Firestore del DAO remoto (solo lectura) de usuarios: perfiles de la
 * colección {@code users}, cuyo id es el uid de Firebase Authentication.
 */
public class UserFirestoreDao implements UserRemoteDao {

    private final FirebaseFirestore db;
    private final FirebaseSession session;

    public UserFirestoreDao(FirebaseFirestore db, FirebaseSession session) {
        this.db = db;
        this.session = session;
    }

    @Override
    public List<UserDto> fetchChangedSince(long since) throws RemoteException {
        session.requireUid();
        QuerySnapshot snapshot = FirestoreCaller.await(db.collection(FirestoreValues.USERS)
                .whereGreaterThanOrEqualTo(FirestoreValues.UPDATED_AT, new Timestamp(new Date(since)))
                .orderBy(FirestoreValues.UPDATED_AT, Query.Direction.ASCENDING)
                .get(Source.SERVER));
        List<UserDto> result = new ArrayList<>();
        for (DocumentSnapshot doc : snapshot.getDocuments()) {
            result.add(fromSnapshot(doc));
        }
        return result;
    }

    static UserDto fromSnapshot(DocumentSnapshot doc) {
        Map<String, Object> data = doc.getData();
        return fromMap(doc.getId(), data != null ? data : new java.util.HashMap<>());
    }

    static UserDto fromMap(String id, Map<String, Object> data) {
        UserDto d = new UserDto();
        d.id = id;
        d.fullName = FirestoreValues.string(data.get("fullName"));
        d.email = FirestoreValues.string(data.get("email"));
        String role = FirestoreValues.string(data.get("role"));
        d.role = Roles.ADMIN.equals(role) ? Roles.ADMIN : Roles.INSPECTOR;
        Boolean active = FirestoreValues.bool(data.get("active"));
        d.active = active == null || active;
        d.updatedAt = FirestoreValues.millis(data.get(FirestoreValues.UPDATED_AT));
        return d;
    }
}
