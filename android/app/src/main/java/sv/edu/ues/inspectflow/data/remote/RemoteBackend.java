package sv.edu.ues.inspectflow.data.remote;

import android.content.Context;
import android.util.Log;

import com.google.firebase.FirebaseApp;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.FirebaseFirestoreSettings;
import com.google.firebase.firestore.MemoryCacheSettings;

import sv.edu.ues.inspectflow.BuildConfig;
import sv.edu.ues.inspectflow.data.remote.dao.AuthRemoteDao;
import sv.edu.ues.inspectflow.data.remote.dao.CategoryRemoteDao;
import sv.edu.ues.inspectflow.data.remote.dao.IncidentRemoteDao;
import sv.edu.ues.inspectflow.data.remote.dao.InspectionRemoteDao;
import sv.edu.ues.inspectflow.data.remote.dao.LocationRemoteDao;
import sv.edu.ues.inspectflow.data.remote.dao.TemplateRemoteDao;
import sv.edu.ues.inspectflow.data.remote.dao.UserRemoteDao;
import sv.edu.ues.inspectflow.data.remote.dao.firestore.AuthFirebaseDao;
import sv.edu.ues.inspectflow.data.remote.dao.firestore.CatalogSeeder;
import sv.edu.ues.inspectflow.data.remote.dao.firestore.CategoryFirestoreDao;
import sv.edu.ues.inspectflow.data.remote.dao.firestore.FirebaseSession;
import sv.edu.ues.inspectflow.data.remote.dao.firestore.IncidentFirestoreDao;
import sv.edu.ues.inspectflow.data.remote.dao.firestore.InspectionFirestoreDao;
import sv.edu.ues.inspectflow.data.remote.dao.firestore.LocationFirestoreDao;
import sv.edu.ues.inspectflow.data.remote.dao.firestore.TemplateFirestoreDao;
import sv.edu.ues.inspectflow.data.remote.dao.firestore.UserFirestoreDao;
import sv.edu.ues.inspectflow.data.remote.dao.rest.AuthRestDao;
import sv.edu.ues.inspectflow.data.remote.dao.rest.CategoryRestDao;
import sv.edu.ues.inspectflow.data.remote.dao.rest.IncidentRestDao;
import sv.edu.ues.inspectflow.data.remote.dao.rest.InspectionRestDao;
import sv.edu.ues.inspectflow.data.remote.dao.rest.LocationRestDao;
import sv.edu.ues.inspectflow.data.remote.dao.rest.TemplateRestDao;
import sv.edu.ues.inspectflow.data.remote.dao.rest.UserRestDao;
import sv.edu.ues.inspectflow.data.session.SessionManager;

/**
 * Fábrica de los DAO remotos (patrón DAO + Abstract Factory). El resto de la app solo conoce las
 * interfaces; la implementación se elige al compilar con {@code inspectflow.backend}:
 * <ul>
 *   <li><b>firebase</b> (predeterminado): Firebase Authentication + Cloud Firestore (MBaaS).</li>
 *   <li><b>rest</b>: API REST propia (Spring Boot) desplegada en IaaS.</li>
 * </ul>
 */
public final class RemoteBackend {

    public static final String FIREBASE = "firebase";
    public static final String REST = "rest";

    private static final String TAG = "RemoteBackend";

    public final AuthRemoteDao auth;
    public final UserRemoteDao users;
    public final CategoryRemoteDao categories;
    public final LocationRemoteDao locations;
    public final TemplateRemoteDao templates;
    public final InspectionRemoteDao inspections;
    public final IncidentRemoteDao incidents;
    /** Texto para mostrar en Login/Perfil (servidor o proyecto de Firebase). */
    public final String label;

    private RemoteBackend(AuthRemoteDao auth, UserRemoteDao users, CategoryRemoteDao categories,
                          LocationRemoteDao locations, TemplateRemoteDao templates,
                          InspectionRemoteDao inspections, IncidentRemoteDao incidents, String label) {
        this.auth = auth;
        this.users = users;
        this.categories = categories;
        this.locations = locations;
        this.templates = templates;
        this.inspections = inspections;
        this.incidents = incidents;
        this.label = label;
    }

    public static boolean isFirebase() {
        return !REST.equals(BuildConfig.BACKEND);
    }

    public static RemoteBackend create(Context app, SessionManager session) {
        return isFirebase() ? firebase(app, session) : rest(session);
    }

    private static RemoteBackend firebase(Context app, SessionManager session) {
        if (FirebaseApp.getApps(app).isEmpty()) {
            // Sin google-services.json el plugin no genera la configuración (la compilación ya lo avisa).
            FirebaseApp.initializeApp(app);
        }
        FirebaseFirestore firestore = FirebaseFirestore.getInstance();
        try {
            // Room es la base de datos local de la app: la caché de Firestore se mantiene solo en memoria
            // para no duplicar los datos en el dispositivo.
            firestore.setFirestoreSettings(new FirebaseFirestoreSettings.Builder()
                    .setLocalCacheSettings(MemoryCacheSettings.newBuilder().build())
                    .build());
        } catch (IllegalStateException e) {
            Log.w(TAG, "Firestore ya estaba inicializado; se usa la configuración existente");
        }
        FirebaseAuth firebaseAuth = FirebaseAuth.getInstance();
        FirebaseSession firebaseSession = new FirebaseSession(firebaseAuth, session);
        String projectId = firestore.getApp().getOptions().getProjectId();
        return new RemoteBackend(
                new AuthFirebaseDao(firebaseAuth, firestore, new CatalogSeeder(app, firestore)),
                new UserFirestoreDao(firestore, firebaseSession),
                new CategoryFirestoreDao(firestore, firebaseSession),
                new LocationFirestoreDao(firestore, firebaseSession),
                new TemplateFirestoreDao(firestore, firebaseSession),
                new InspectionFirestoreDao(firestore, firebaseSession),
                new IncidentFirestoreDao(firestore, firebaseSession),
                "Firebase · " + (projectId != null ? projectId : "sin proyecto"));
    }

    private static RemoteBackend rest(SessionManager session) {
        ApiClient apiClient = new ApiClient(session);
        ApiService api = apiClient.service();
        ApiCaller caller = new ApiCaller(apiClient.gson());
        return new RemoteBackend(
                new AuthRestDao(api, caller),
                new UserRestDao(api, caller),
                new CategoryRestDao(api, caller),
                new LocationRestDao(api, caller),
                new TemplateRestDao(api, caller),
                new InspectionRestDao(api, caller),
                new IncidentRestDao(api, caller),
                BuildConfig.API_BASE_URL);
    }
}
