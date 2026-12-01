package sv.edu.ues.inspectflow.data.remote.dao.firestore;

import android.content.Context;
import android.util.Log;

import com.google.firebase.firestore.DocumentReference;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FieldValue;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.Transaction;
import com.google.gson.Gson;

import java.io.IOException;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import sv.edu.ues.inspectflow.data.remote.RemoteException;
import sv.edu.ues.inspectflow.data.remote.dto.CategoryDto;
import sv.edu.ues.inspectflow.data.remote.dto.LocationDto;
import sv.edu.ues.inspectflow.data.remote.dto.QuestionDto;
import sv.edu.ues.inspectflow.data.remote.dto.TemplateDto;

/**
 * Carga el catálogo inicial (5 categorías, 6 ubicaciones y 6 plantillas con 50 puntos de control,
 * entre ellas Inspección Eléctrica, Inspección de Equipos e Inspección de Aseo; los mismos datos que
 * las migraciones Flyway V2 y V3 de la API REST) en Cloud Firestore.
 *
 * <p>Se ejecuta una sola vez, cuando un usuario ADMIN inicia sesión y no existe el documento
 * {@code meta/catalog}. Los ids son fijos, por lo que repetir la carga nunca duplica registros.</p>
 */
public final class CatalogSeeder {

    private static final String TAG = "CatalogSeeder";
    private static final String ASSET = "catalogo_inicial.json";
    private static final String META_DOC = "catalog";

    /** Estructura del archivo assets/catalogo_inicial.json. */
    static final class Seed {
        int version;
        List<CategoryDto> categories;
        List<LocationDto> locations;
        List<TemplateDto> templates;
    }

    private final Context context;
    private final FirebaseFirestore db;

    public CatalogSeeder(Context context, FirebaseFirestore db) {
        this.context = context.getApplicationContext();
        this.db = db;
    }

    /** @return true si se cargó el catálogo; false si ya existía. */
    public boolean seedIfNeeded(String adminUid) throws RemoteException {
        Seed seed = readSeed();
        if (seed == null) {
            return false;
        }
        DocumentReference meta = db.collection(FirestoreValues.META).document(META_DOC);
        Boolean seeded = FirestoreCaller.await(db.runTransaction((Transaction.Function<Boolean>) tx -> {
            DocumentSnapshot current = tx.get(meta);
            if (current.exists()) {
                return false;
            }
            for (CategoryDto c : safe(seed.categories)) {
                tx.set(db.collection(FirestoreValues.CATEGORIES).document(c.id),
                        withSyncFields(CategoryFirestoreDao.toFields(c)));
            }
            for (LocationDto l : safe(seed.locations)) {
                tx.set(db.collection(FirestoreValues.LOCATIONS).document(l.id),
                        withSyncFields(LocationFirestoreDao.toFields(l)));
            }
            for (TemplateDto t : safe(seed.templates)) {
                List<Map<String, Object>> questions = new ArrayList<>();
                int position = 1;
                for (QuestionDto q : safe(t.questions)) {
                    questions.add(TemplateFirestoreDao.questionToMap(q, position++));
                }
                tx.set(db.collection(FirestoreValues.TEMPLATES).document(t.id),
                        withSyncFields(TemplateFirestoreDao.toFields(t, questions)));
            }
            Map<String, Object> info = new HashMap<>();
            info.put("version", seed.version);
            info.put("seededBy", adminUid);
            info.put("seededAt", FieldValue.serverTimestamp());
            tx.set(meta, info);
            return true;
        }));
        return Boolean.TRUE.equals(seeded);
    }

    private static Map<String, Object> withSyncFields(Map<String, Object> fields) {
        fields.put(FirestoreValues.VERSION, 1L);
        fields.put(FirestoreValues.DELETED, false);
        fields.put(FirestoreValues.CREATED_AT, FieldValue.serverTimestamp());
        fields.put(FirestoreValues.UPDATED_AT, FieldValue.serverTimestamp());
        fields.put(FirestoreValues.CLIENT_UPDATED_AT, FirestoreValues.timestamp(System.currentTimeMillis()));
        return fields;
    }

    private static <T> List<T> safe(List<T> list) {
        return list == null ? new ArrayList<>() : list;
    }

    private Seed readSeed() {
        try (Reader reader = new InputStreamReader(context.getAssets().open(ASSET), StandardCharsets.UTF_8)) {
            return new Gson().fromJson(reader, Seed.class);
        } catch (IOException | RuntimeException e) {
            Log.w(TAG, "No se pudo leer " + ASSET, e);
            return null;
        }
    }
}
