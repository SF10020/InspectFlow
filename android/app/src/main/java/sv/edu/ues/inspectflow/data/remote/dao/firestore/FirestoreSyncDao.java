package sv.edu.ues.inspectflow.data.remote.dao.firestore;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.google.firebase.Timestamp;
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

import java.util.ArrayList;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import sv.edu.ues.inspectflow.data.remote.RemoteException;
import sv.edu.ues.inspectflow.data.remote.RemoteWriteResult;
import sv.edu.ues.inspectflow.data.remote.dao.RemoteSyncDao;

import static sv.edu.ues.inspectflow.data.remote.dao.firestore.FirestoreValues.CLIENT_UPDATED_AT;
import static sv.edu.ues.inspectflow.data.remote.dao.firestore.FirestoreValues.CREATED_AT;
import static sv.edu.ues.inspectflow.data.remote.dao.firestore.FirestoreValues.DELETED;
import static sv.edu.ues.inspectflow.data.remote.dao.firestore.FirestoreValues.UPDATED_AT;
import static sv.edu.ues.inspectflow.data.remote.dao.firestore.FirestoreValues.VERSION;

/**
 * Implementación base (Cloud Firestore) de los DAO remotos sincronizables.
 *
 * <ul>
 *   <li><b>Lectura incremental</b>: documentos con {@code updatedAt >= since}, ordenados por
 *       {@code updatedAt}. {@code updatedAt} lo asigna el servidor ({@code serverTimestamp}), por
 *       lo que el cursor no depende del reloj del teléfono.</li>
 *   <li><b>Escritura idempotente</b>: el id del documento es el UUID generado en el dispositivo;
 *       reintentar un envío nunca duplica datos.</li>
 *   <li><b>Conflictos</b>: cada escritura se hace en una transacción que lee la versión actual,
 *       aplica {@link ConflictPolicy} y las reglas de negocio, e incrementa {@code version}.
 *       Si prevalece el servidor devuelve su copia (equivale al HTTP 409 de la API REST).</li>
 *   <li><b>Eliminación lógica</b>: {@code deleted = true} para que los demás dispositivos se enteren.</li>
 * </ul>
 */
public abstract class FirestoreSyncDao<T> implements RemoteSyncDao<T> {

    /** Usuario que realiza la operación (se obtiene antes de iniciar la transacción). */
    protected static final class Actor {
        public final String uid;
        public final boolean admin;

        Actor(String uid, boolean admin) {
            this.uid = uid;
            this.admin = admin;
        }
    }

    /** Escritura adicional dentro de la misma transacción (p. ej. el cupo diario de un inspector). */
    protected interface TxWrite {
        void apply(Transaction tx);
    }

    /** Resultado de la función de transacción (no lanza excepciones de negocio dentro de ella). */
    private static final class Outcome {
        final boolean conflict;
        final Map<String, Object> serverData;
        final Rejection rejection;

        private Outcome(boolean conflict, Map<String, Object> serverData, Rejection rejection) {
            this.conflict = conflict;
            this.serverData = serverData;
            this.rejection = rejection;
        }

        static Outcome applied() {
            return new Outcome(false, null, null);
        }

        static Outcome conflict(Map<String, Object> serverData) {
            return new Outcome(true, serverData, null);
        }

        static Outcome rejected(Rejection rejection) {
            return new Outcome(false, null, rejection);
        }
    }

    protected final FirebaseFirestore db;
    protected final FirebaseSession session;
    private final String collection;

    protected FirestoreSyncDao(FirebaseFirestore db, FirebaseSession session, String collection) {
        this.db = db;
        this.session = session;
        this.collection = collection;
    }

    protected final CollectionReference col() {
        return db.collection(collection);
    }

    // ------------------------------------------------------------------ puntos de extensión

    /** Documento de Firestore → DTO. */
    protected abstract T fromMap(String id, Map<String, Object> data);

    protected abstract Long baseVersion(T item);

    protected abstract Long clientUpdatedAt(T item);

    /**
     * Campos de negocio del documento a guardar (reemplaza el documento completo). Puede leer
     * otros documentos con {@code tx.get(...)}; no debe escribir (Firestore exige leer antes de escribir).
     */
    protected abstract Map<String, Object> buildFields(String id, T item, @Nullable DocumentSnapshot current,
                                                       Transaction tx, Actor actor, List<TxWrite> extraWrites)
            throws FirebaseFirestoreException, Rejection;

    /**
     * Lecturas y escrituras adicionales al eliminar (se ejecutan en la misma transacción). Debe
     * leer con {@code tx.get(...)} y registrar las escrituras en {@code extraWrites}.
     */
    protected void prepareDelete(Transaction tx, DocumentSnapshot current, Actor actor, List<TxWrite> extraWrites)
            throws FirebaseFirestoreException {
    }

    /** Mensaje que se registra cuando prevalece la versión del servidor. */
    protected abstract String conflictMessage();

    protected abstract String notFoundMessage();

    /** Permiso para crear/modificar. {@code current} es null al crear. */
    @Nullable
    protected Rejection checkWriteAccess(@Nullable DocumentSnapshot current, Actor actor) {
        return null;
    }

    @Nullable
    protected Rejection checkDeleteAccess(DocumentSnapshot current, Actor actor) {
        return null;
    }

    /** Regla adicional por la que el servidor siempre prevalece (p. ej. inspección completada). */
    protected boolean serverAlwaysWins(DocumentSnapshot current) {
        return false;
    }

    /** Documentos visibles para el usuario (las consultas deben ser compatibles con las reglas). */
    protected Query visibleQuery(CollectionReference col, Actor actor) {
        return col;
    }

    /** Validación previa a eliminar que requiere consultas (no se permiten dentro de la transacción). */
    protected void beforeDelete(String id, Actor actor) throws RemoteException {
    }

    /** Acciones posteriores a la eliminación (p. ej. eliminación en cascada). */
    protected void afterDelete(String id, Actor actor) {
    }

    // ------------------------------------------------------------------ RemoteReadDao

    @Override
    public List<T> fetchChangedSince(long since) throws RemoteException {
        Actor actor = actor();
        Query query = visibleQuery(col(), actor)
                .whereGreaterThanOrEqualTo(UPDATED_AT, new Timestamp(new Date(since)))
                .orderBy(UPDATED_AT, Query.Direction.ASCENDING);
        // Source.SERVER: la fuente de verdad local es Room; aquí siempre se consulta el servidor.
        QuerySnapshot snapshot = FirestoreCaller.await(query.get(Source.SERVER));
        List<T> result = new ArrayList<>();
        for (DocumentSnapshot doc : snapshot.getDocuments()) {
            result.add(fromSnapshot(doc));
        }
        return result;
    }

    // ------------------------------------------------------------------ RemoteSyncDao

    @Override
    public RemoteWriteResult<T> save(String id, T item) throws RemoteException {
        Actor actor = actor();
        DocumentReference ref = col().document(id);
        Long base = baseVersion(item);
        Long clientTs = clientUpdatedAt(item);

        Outcome outcome = FirestoreCaller.await(db.runTransaction((Transaction.Function<Outcome>) tx -> {
            DocumentSnapshot current = tx.get(ref);
            boolean exists = current.exists();
            Rejection denied = checkWriteAccess(exists ? current : null, actor);
            if (denied != null) {
                return Outcome.rejected(denied);
            }
            ConflictPolicy.Decision decision;
            if (exists && serverAlwaysWins(current)) {
                decision = ConflictPolicy.Decision.SERVER_WINS;
            } else {
                Long serverClientTs = exists ? FirestoreValues.millis(current.get(CLIENT_UPDATED_AT)) : null;
                if (exists && serverClientTs == null) {
                    serverClientTs = FirestoreValues.millis(current.get(UPDATED_AT));
                }
                decision = ConflictPolicy.decide(exists,
                        exists && FirestoreValues.isTrue(current.get(DELETED)),
                        exists ? FirestoreValues.longOrZero(current.get(VERSION)) : 0L,
                        serverClientTs, base, clientTs);
            }
            if (decision == ConflictPolicy.Decision.SERVER_WINS) {
                return Outcome.conflict(current.getData());
            }

            Map<String, Object> data;
            List<TxWrite> extraWrites = new ArrayList<>();
            try {
                data = buildFields(id, item, exists ? current : null, tx, actor, extraWrites);
            } catch (Rejection r) {
                return Outcome.rejected(r);
            }
            long version = exists ? FirestoreValues.longOrZero(current.get(VERSION)) : 0L;
            data.put(VERSION, version + 1);
            data.put(DELETED, false);
            data.put(UPDATED_AT, FieldValue.serverTimestamp());
            data.put(CLIENT_UPDATED_AT, FirestoreValues.timestamp(
                    clientTs != null && clientTs > 0 ? clientTs : System.currentTimeMillis()));
            if (!data.containsKey(CREATED_AT)) {
                Object created = exists ? current.get(CREATED_AT) : null;
                data.put(CREATED_AT, created != null ? created : FieldValue.serverTimestamp());
            }
            tx.set(ref, data);
            for (TxWrite w : extraWrites) {
                w.apply(tx);
            }
            return Outcome.applied();
        }));

        if (outcome.rejection != null) {
            throw outcome.rejection.toRemoteException();
        }
        if (outcome.conflict) {
            return RemoteWriteResult.conflict(fromMap(id, outcome.serverData), conflictMessage());
        }
        // Se vuelve a leer para obtener updatedAt resuelto por el servidor.
        return RemoteWriteResult.applied(fromSnapshot(FirestoreCaller.await(ref.get(Source.SERVER))));
    }

    @Override
    public T delete(String id) throws RemoteException {
        Actor actor = actor();
        DocumentReference ref = col().document(id);
        beforeDelete(id, actor);

        Outcome outcome = FirestoreCaller.await(db.runTransaction((Transaction.Function<Outcome>) tx -> {
            DocumentSnapshot current = tx.get(ref);
            if (!current.exists()) {
                return Outcome.rejected(Rejection.notFound(notFoundMessage()));
            }
            Rejection denied = checkDeleteAccess(current, actor);
            if (denied != null) {
                return Outcome.rejected(denied);
            }
            if (!FirestoreValues.isTrue(current.get(DELETED))) {
                List<TxWrite> extraWrites = new ArrayList<>();
                prepareDelete(tx, current, actor, extraWrites);
                Map<String, Object> changes = new HashMap<>();
                changes.put(DELETED, true);
                changes.put(VERSION, FirestoreValues.longOrZero(current.get(VERSION)) + 1);
                changes.put(UPDATED_AT, FieldValue.serverTimestamp());
                tx.update(ref, changes);
                for (TxWrite w : extraWrites) {
                    w.apply(tx);
                }
            }
            return Outcome.applied();
        }));

        if (outcome.rejection != null) {
            throw outcome.rejection.toRemoteException();
        }
        afterDelete(id, actor);
        return fromSnapshot(FirestoreCaller.await(ref.get(Source.SERVER)));
    }

    // ------------------------------------------------------------------ utilidades

    protected final Actor actor() throws RemoteException {
        return new Actor(session.requireUid(), session.isAdmin());
    }

    protected final T fromSnapshot(@NonNull DocumentSnapshot doc) {
        Map<String, Object> data = doc.getData();
        return fromMap(doc.getId(), data != null ? data : new HashMap<>());
    }

    /** Sincronización: campos comunes del documento. */
    protected static Long version(Map<String, Object> data) {
        return FirestoreValues.longValue(data.get(VERSION));
    }

    protected static Boolean deleted(Map<String, Object> data) {
        return FirestoreValues.isTrue(data.get(DELETED));
    }

    protected static Long updatedAt(Map<String, Object> data) {
        return FirestoreValues.millis(data.get(UPDATED_AT));
    }

    protected static Long clientUpdatedAtOf(Map<String, Object> data) {
        return FirestoreValues.millis(data.get(CLIENT_UPDATED_AT));
    }

    protected static Long createdAt(Map<String, Object> data) {
        return FirestoreValues.millis(data.get(CREATED_AT));
    }
}
