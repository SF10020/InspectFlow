package sv.edu.ues.inspectflow.di;

import android.content.Context;

import sv.edu.ues.inspectflow.core.AppExecutors;
import sv.edu.ues.inspectflow.core.NetworkMonitor;
import sv.edu.ues.inspectflow.data.local.AppDatabase;
import sv.edu.ues.inspectflow.data.remote.RemoteBackend;
import sv.edu.ues.inspectflow.data.repository.AuthRepository;
import sv.edu.ues.inspectflow.data.repository.CatalogRepository;
import sv.edu.ues.inspectflow.data.repository.IncidentRepository;
import sv.edu.ues.inspectflow.data.repository.InspectionRepository;
import sv.edu.ues.inspectflow.data.repository.SyncRepository;
import sv.edu.ues.inspectflow.data.session.SessionManager;
import sv.edu.ues.inspectflow.data.sync.SyncManager;
import sv.edu.ues.inspectflow.data.sync.SyncScheduler;

/**
 * Contenedor de dependencias (inyección manual). Crea una sola instancia de cada componente.
 */
public final class ServiceLocator {

    private static volatile ServiceLocator instance;

    private final AppExecutors executors;
    private final SessionManager session;
    private final NetworkMonitor network;
    private final RemoteBackend remote;
    private final SyncManager syncManager;
    private final AuthRepository authRepository;
    private final CatalogRepository catalogRepository;
    private final InspectionRepository inspectionRepository;
    private final IncidentRepository incidentRepository;
    private final SyncRepository syncRepository;

    private ServiceLocator(Context context) {
        Context app = context.getApplicationContext();
        executors = new AppExecutors();
        session = new SessionManager(app);
        network = new NetworkMonitor(app);
        AppDatabase db = AppDatabase.get(app);

        // DAO remotos: Firebase (Authentication + Cloud Firestore) o API REST, según inspectflow.backend.
        // Los repositorios y el motor de sincronización solo dependen de las interfaces DAO.
        remote = RemoteBackend.create(app, session);
        syncManager = new SyncManager(db, session,
                remote.users,
                remote.categories,
                remote.locations,
                remote.templates,
                remote.inspections,
                remote.incidents);

        Runnable requestSync = () -> SyncScheduler.requestSync(app);
        authRepository = new AuthRepository(app, db, session, remote.auth, syncManager, executors);
        catalogRepository = new CatalogRepository(db, session, executors, requestSync);
        inspectionRepository = new InspectionRepository(db, session, executors, requestSync);
        incidentRepository = new IncidentRepository(db, session, executors, requestSync);
        syncRepository = new SyncRepository(app, db, session, network, syncManager, executors);

        // Al recuperar la conexión se solicita una sincronización.
        network.setOnBecameOnline(() -> {
            if (session.isLoggedIn()) {
                SyncScheduler.requestSync(app);
            }
        });
    }

    public static ServiceLocator get(Context context) {
        if (instance == null) {
            synchronized (ServiceLocator.class) {
                if (instance == null) {
                    instance = new ServiceLocator(context);
                }
            }
        }
        return instance;
    }

    /** Disponible después de {@code InspectFlowApp.onCreate()}. */
    public static ServiceLocator get() {
        if (instance == null) {
            throw new IllegalStateException("ServiceLocator no inicializado");
        }
        return instance;
    }

    public AppExecutors executors() {
        return executors;
    }

    public SessionManager session() {
        return session;
    }

    public NetworkMonitor network() {
        return network;
    }

    /** Servidor o proyecto de Firebase al que se conecta la app (se muestra en Login y Perfil). */
    public String backendLabel() {
        return remote.label;
    }

    public SyncManager syncManager() {
        return syncManager;
    }

    public AuthRepository authRepository() {
        return authRepository;
    }

    public CatalogRepository catalogRepository() {
        return catalogRepository;
    }

    public InspectionRepository inspectionRepository() {
        return inspectionRepository;
    }

    public IncidentRepository incidentRepository() {
        return incidentRepository;
    }

    public SyncRepository syncRepository() {
        return syncRepository;
    }
}
