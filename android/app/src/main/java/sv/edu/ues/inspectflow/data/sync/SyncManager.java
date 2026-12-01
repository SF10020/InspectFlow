package sv.edu.ues.inspectflow.data.sync;

import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;

import java.util.List;

import sv.edu.ues.inspectflow.data.local.AppDatabase;
import sv.edu.ues.inspectflow.data.local.entity.CategoryEntity;
import sv.edu.ues.inspectflow.data.local.entity.IncidentEntity;
import sv.edu.ues.inspectflow.data.local.entity.InspectionEntity;
import sv.edu.ues.inspectflow.data.local.entity.LocationEntity;
import sv.edu.ues.inspectflow.data.local.entity.SyncLogEntity;
import sv.edu.ues.inspectflow.data.local.entity.SyncableEntity;
import sv.edu.ues.inspectflow.data.local.entity.TemplateEntity;
import sv.edu.ues.inspectflow.data.remote.RemoteException;
import sv.edu.ues.inspectflow.data.remote.RemoteWriteResult;
import sv.edu.ues.inspectflow.data.remote.dao.CategoryRemoteDao;
import sv.edu.ues.inspectflow.data.remote.dao.IncidentRemoteDao;
import sv.edu.ues.inspectflow.data.remote.dao.InspectionRemoteDao;
import sv.edu.ues.inspectflow.data.remote.dao.LocationRemoteDao;
import sv.edu.ues.inspectflow.data.remote.dao.RemoteReadDao;
import sv.edu.ues.inspectflow.data.remote.dao.RemoteSyncDao;
import sv.edu.ues.inspectflow.data.remote.dao.TemplateRemoteDao;
import sv.edu.ues.inspectflow.data.remote.dao.UserRemoteDao;
import sv.edu.ues.inspectflow.data.remote.dto.CategoryDto;
import sv.edu.ues.inspectflow.data.remote.dto.IncidentDto;
import sv.edu.ues.inspectflow.data.remote.dto.InspectionDto;
import sv.edu.ues.inspectflow.data.remote.dto.LocationDto;
import sv.edu.ues.inspectflow.data.remote.dto.TemplateDto;
import sv.edu.ues.inspectflow.data.remote.dto.UserDto;
import sv.edu.ues.inspectflow.data.session.SessionManager;
import sv.edu.ues.inspectflow.domain.InspectionStatus;
import sv.edu.ues.inspectflow.domain.SyncState;

/**
 * Motor de sincronización bidireccional (offline-first).
 *
 * <p><b>1. PUSH</b> (local → servidor): se envían los registros con syncState PENDING o ERROR,
 * respetando dependencias (catálogos → inspecciones → incidencias). Cada envío es un PUT
 * idempotente con el UUID del registro, de modo que un reintento nunca duplica datos.
 * El destino depende de la implementación de los DAO remotos: documentos de Cloud Firestore
 * (predeterminado) o recursos de la API REST.</p>
 *
 * <p><b>2. PULL</b> (servidor → local): se descargan solo los cambios posteriores al último
 * cursor (updatedAt del servidor). Si un registro local tiene cambios pendientes, no se
 * sobrescribe: primero debe enviarse.</p>
 *
 * <p><b>Conflictos</b>: el servidor compara la versión base; si difiere, gana el cambio más
 * reciente (clientUpdatedAt) y una inspección completada nunca se modifica. Cuando el servidor
 * prevalece (conflicto) la app guarda la copia del servidor y lo registra en la bitácora.</p>
 */
public final class SyncManager {

    private static final String CURSOR_USERS = "users";
    private static final String CURSOR_CATEGORIES = "categories";
    private static final String CURSOR_LOCATIONS = "locations";
    private static final String CURSOR_TEMPLATES = "templates";
    private static final String CURSOR_INSPECTIONS = "inspections";
    private static final String CURSOR_INCIDENTS = "incidents";

    private final AppDatabase db;
    private final SessionManager session;
    private final UserRemoteDao userRemote;
    private final CategoryRemoteDao categoryRemote;
    private final LocationRemoteDao locationRemote;
    private final TemplateRemoteDao templateRemote;
    private final InspectionRemoteDao inspectionRemote;
    private final IncidentRemoteDao incidentRemote;
    private final LocalStore store;

    private final Object lock = new Object();
    private final MutableLiveData<Boolean> running = new MutableLiveData<>(false);

    public SyncManager(AppDatabase db, SessionManager session, UserRemoteDao userRemote,
                       CategoryRemoteDao categoryRemote, LocationRemoteDao locationRemote,
                       TemplateRemoteDao templateRemote, InspectionRemoteDao inspectionRemote,
                       IncidentRemoteDao incidentRemote) {
        this.db = db;
        this.session = session;
        this.userRemote = userRemote;
        this.categoryRemote = categoryRemote;
        this.locationRemote = locationRemote;
        this.templateRemote = templateRemote;
        this.inspectionRemote = inspectionRemote;
        this.incidentRemote = incidentRemote;
        this.store = new LocalStore(db);
    }

    public LiveData<Boolean> running() {
        return running;
    }

    /** Ejecuta una sincronización completa. Debe llamarse fuera del hilo principal. */
    public SyncOutcome sync() {
        synchronized (lock) {
            if (!session.isLoggedIn()) {
                return SyncOutcome.skipped("No hay una sesión activa");
            }
            if (session.isOfflineMode()) {
                return SyncOutcome.skipped("El modo offline está activo");
            }
            if (session.isSessionExpired()) {
                return SyncOutcome.failed("Tu sesión expiró. Inicia sesión nuevamente para sincronizar.", false);
            }
            running.postValue(true);
            Stats stats = new Stats();
            long startedAt = System.currentTimeMillis();
            try {
                pushAll(stats);
                pullAll(stats);
                // Cambios realizados por el usuario mientras se sincronizaba (cualquier tipo de
                // registro): segunda pasada de envío para que no esperen a la siguiente ronda.
                if (db.syncDao().countChangedSince(startedAt) > 0) {
                    pushAll(stats);
                }
                String summary = stats.summary();
                log(stats.rejected > 0 ? SyncLogEntity.WARN : SyncLogEntity.INFO, summary);
                session.recordSync(true, summary);
                db.syncDao().purgeLog(System.currentTimeMillis() - 7L * 24 * 60 * 60 * 1000);
                return SyncOutcome.success(summary);
            } catch (RemoteException e) {
                if (e.kind == RemoteException.Kind.UNAUTHORIZED) {
                    session.markSessionExpired();
                }
                String message = e.kind == RemoteException.Kind.NETWORK
                        ? "Falló la sincronización. Comprueba tu conexión y vuelve a intentarlo."
                        : e.getMessage();
                log(SyncLogEntity.ERROR, message);
                session.recordSync(false, message);
                return SyncOutcome.failed(message, e.kind != RemoteException.Kind.UNAUTHORIZED);
            } catch (RuntimeException e) {
                String message = "Error inesperado al sincronizar: " + e.getMessage();
                log(SyncLogEntity.ERROR, message);
                session.recordSync(false, message);
                return SyncOutcome.failed(message, true);
            } finally {
                running.postValue(false);
            }
        }
    }

    /**
     * Ejecuta {@code action} sin que pueda correr una sincronización al mismo tiempo
     * (p. ej. al borrar los datos locales al cerrar sesión).
     */
    public void runLocked(Runnable action) {
        synchronized (lock) {
            action.run();
        }
    }

    // ================================================================== PUSH

    private void pushAll(Stats stats) throws RemoteException {
        push(new Adapter<CategoryEntity, CategoryDto>("Categoría", categoryRemote) {
            List<CategoryEntity> unsynced() { return db.categoryDao().findUnsynced(); }
            CategoryEntity find(String id) { return db.categoryDao().findById(id); }
            CategoryDto toDto(CategoryEntity e) { return EntityMapper.toDto(e); }
            void storeServerCopy(CategoryDto d) { db.categoryDao().upsert(EntityMapper.toEntity(d)); }
            void save(CategoryEntity e) { db.categoryDao().upsert(e); }
            void purge(String id) { db.categoryDao().deleteById(id); }
            String title(CategoryEntity e) { return e.name; }
            Long versionOf(CategoryDto d) { return d.version; }
        }, stats);

        push(new Adapter<LocationEntity, LocationDto>("Ubicación", locationRemote) {
            List<LocationEntity> unsynced() { return db.locationDao().findUnsynced(); }
            LocationEntity find(String id) { return db.locationDao().findById(id); }
            LocationDto toDto(LocationEntity e) { return EntityMapper.toDto(e); }
            void storeServerCopy(LocationDto d) { db.locationDao().upsert(EntityMapper.toEntity(d)); }
            void save(LocationEntity e) { db.locationDao().upsert(e); }
            void purge(String id) { db.locationDao().deleteById(id); }
            String title(LocationEntity e) { return e.name; }
            Long versionOf(LocationDto d) { return d.version; }
        }, stats);

        push(new Adapter<TemplateEntity, TemplateDto>("Plantilla", templateRemote) {
            List<TemplateEntity> unsynced() { return db.templateDao().findUnsynced(); }
            TemplateEntity find(String id) { return db.templateDao().findById(id); }
            TemplateDto toDto(TemplateEntity e) {
                return EntityMapper.toDto(e, db.questionDao().findAllByTemplate(e.id));
            }
            void storeServerCopy(TemplateDto d) { store.saveTemplate(d); }
            void save(TemplateEntity e) { db.templateDao().upsert(e); }
            void purge(String id) { store.purgeTemplate(id); }
            String title(TemplateEntity e) { return e.name; }
            Long versionOf(TemplateDto d) { return d.version; }
        }, stats);

        push(new Adapter<InspectionEntity, InspectionDto>("Inspección", inspectionRemote) {
            List<InspectionEntity> unsynced() { return db.inspectionDao().findUnsynced(); }
            InspectionEntity find(String id) { return db.inspectionDao().findById(id); }
            InspectionDto toDto(InspectionEntity e) {
                return EntityMapper.toDto(e, db.answerDao().findByInspection(e.id));
            }
            void storeServerCopy(InspectionDto d) { store.saveInspection(d); }
            void save(InspectionEntity e) { db.inspectionDao().upsert(e); }
            void purge(String id) { store.purgeInspection(id); }
            String title(InspectionEntity e) { return e.name; }
            Long versionOf(InspectionDto d) { return d.version; }
            // Si el servidor no acepta la finalización (p. ej. la plantilla cambió y hay nuevos
            // puntos obligatorios), la inspección vuelve a "en progreso" para poder completarla.
            @Override
            void onRejected(InspectionEntity e) {
                if (InspectionStatus.COMPLETED.equals(e.status)) {
                    e.status = InspectionStatus.IN_PROGRESS;
                    e.completedAt = null;
                }
            }
        }, stats);

        push(new Adapter<IncidentEntity, IncidentDto>("Incidencia", incidentRemote) {
            List<IncidentEntity> unsynced() { return db.incidentDao().findUnsynced(); }
            IncidentEntity find(String id) { return db.incidentDao().findById(id); }
            IncidentDto toDto(IncidentEntity e) { return EntityMapper.toDto(e); }
            void storeServerCopy(IncidentDto d) { store.saveIncident(d); }
            void save(IncidentEntity e) { db.incidentDao().upsert(e); }
            void purge(String id) { db.incidentDao().deleteById(id); }
            String title(IncidentEntity e) { return e.description; }
            Long versionOf(IncidentDto d) { return d.version; }
        }, stats);
    }

    private <E extends SyncableEntity, D> void push(Adapter<E, D> a, Stats stats) throws RemoteException {
        for (E e : a.unsynced()) {
            try {
                if (e.deleted) {
                    if (e.version > 0) {
                        try {
                            a.remote.delete(e.id);
                        } catch (RemoteException notFound) {
                            if (notFound.kind != RemoteException.Kind.NOT_FOUND) {
                                throw notFound;
                            }
                        }
                    }
                    a.purge(e.id);
                    stats.sent++;
                    continue;
                }
                RemoteWriteResult<D> result = a.remote.save(e.id, a.toDto(e));
                E current = a.find(e.id);
                if (current != null && current.clientUpdatedAt != e.clientUpdatedAt) {
                    // El usuario modificó el registro durante el envío: se conserva el cambio local
                    // y se actualiza la versión base para el próximo envío.
                    current.version = EntityMapper.nz(a.versionOf(result.body));
                    a.save(current);
                } else {
                    a.storeServerCopy(result.body);
                }
                if (result.conflict) {
                    stats.conflicts++;
                    log(SyncLogEntity.WARN, a.label + " \"" + a.title(e)
                            + "\": conflicto resuelto, se conservó la versión del servidor");
                } else {
                    stats.sent++;
                }
            } catch (RemoteException ex) {
                if (ex.kind != RemoteException.Kind.UNAUTHORIZED) {
                    E current = a.find(e.id);
                    if (current != null) {
                        current.syncState = SyncState.ERROR;
                        current.syncError = ex.kind == RemoteException.Kind.NETWORK
                                ? "No se pudo conectar con el servidor" : ex.getMessage();
                        if (ex.kind == RemoteException.Kind.VALIDATION) {
                            a.onRejected(current);
                        }
                        a.save(current);
                    }
                }
                if (ex.isFatalForSync()) {
                    throw ex;
                }
                stats.rejected++;
                log(SyncLogEntity.ERROR, a.label + " \"" + a.title(e) + "\" rechazada: " + ex.getMessage());
            }
        }
    }

    /** Operaciones específicas de cada tipo de registro para el algoritmo genérico de envío. */
    private abstract static class Adapter<E extends SyncableEntity, D> {
        final String label;
        final RemoteSyncDao<D> remote;

        Adapter(String label, RemoteSyncDao<D> remote) {
            this.label = label;
            this.remote = remote;
        }

        abstract List<E> unsynced();

        abstract E find(String id);

        abstract D toDto(E e);

        abstract void storeServerCopy(D d);

        abstract void save(E e);

        abstract void purge(String id);

        abstract String title(E e);

        abstract Long versionOf(D d);

        /** Ajuste local cuando el servidor rechaza el registro por reglas de negocio. */
        void onRejected(E current) {
        }
    }

    // ================================================================== PULL

    private void pullAll(Stats stats) throws RemoteException {
        pull(CURSOR_USERS, userRemote, (UserDto d) -> {
            db.userDao().upsert(EntityMapper.toEntity(d));
            // Cambios del propio perfil hechos en otro dispositivo o por un ADMIN (p. ej. el rol).
            if (d.id != null && d.id.equals(session.getUserId())) {
                session.updateUser(d);
            }
            return false;
        }, d -> d.updatedAt, stats);

        pull(CURSOR_CATEGORIES, categoryRemote, (CategoryDto d) -> {
            CategoryEntity local = db.categoryDao().findById(d.id);
            if (!canOverwrite(local, d.version)) {
                return false;
            }
            db.categoryDao().upsert(EntityMapper.toEntity(d));
            return true;
        }, d -> d.updatedAt, stats);

        pull(CURSOR_LOCATIONS, locationRemote, (LocationDto d) -> {
            LocationEntity local = db.locationDao().findById(d.id);
            if (!canOverwrite(local, d.version)) {
                return false;
            }
            db.locationDao().upsert(EntityMapper.toEntity(d));
            return true;
        }, d -> d.updatedAt, stats);

        pull(CURSOR_TEMPLATES, templateRemote, (TemplateDto d) -> {
            TemplateEntity local = db.templateDao().findById(d.id);
            if (!canOverwrite(local, d.version)) {
                return false;
            }
            store.saveTemplate(d);
            return true;
        }, d -> d.updatedAt, stats);

        pull(CURSOR_INSPECTIONS, inspectionRemote, (InspectionDto d) -> {
            InspectionEntity local = db.inspectionDao().findById(d.id);
            if (!canOverwrite(local, d.version)) {
                return false;
            }
            store.saveInspection(d);
            return true;
        }, d -> d.updatedAt, stats);

        pull(CURSOR_INCIDENTS, incidentRemote, (IncidentDto d) -> {
            IncidentEntity local = db.incidentDao().findById(d.id);
            if (!canOverwrite(local, d.version)) {
                return false;
            }
            store.saveIncident(d);
            return true;
        }, d -> d.updatedAt, stats);
    }

    /** No se pisa un registro con cambios locales pendientes ni uno que ya está al día. */
    private static boolean canOverwrite(SyncableEntity local, Long serverVersion) {
        if (local == null) {
            return true;
        }
        if (!SyncState.SYNCED.equals(local.syncState)) {
            return false;
        }
        return local.version != EntityMapper.nz(serverVersion);
    }

    private interface PullHandler<D> {
        /** @return true si el registro local cambió. */
        boolean apply(D dto);
    }

    private interface Timestamp<D> {
        Long of(D dto);
    }

    private <D> void pull(String resource, RemoteReadDao<D> remote, PullHandler<D> handler, Timestamp<D> ts,
                          Stats stats) throws RemoteException {
        long cursor = session.getCursor(resource);
        List<D> items = remote.fetchChangedSince(cursor);
        long max = cursor;
        for (D d : items) {
            boolean[] changed = new boolean[1];
            db.runInTransaction(() -> changed[0] = handler.apply(d));
            if (changed[0]) {
                stats.received++;
            }
            max = Math.max(max, EntityMapper.nz(ts.of(d)));
        }
        if (max != cursor) {
            session.setCursor(resource, max);
        }
    }

    // ================================================================== utilidades

    private void log(String level, String message) {
        SyncLogEntity log = new SyncLogEntity();
        log.timestamp = System.currentTimeMillis();
        log.level = level;
        log.message = message;
        db.syncDao().insertLog(log);
    }

    private static final class Stats {
        int sent;
        int received;
        int conflicts;
        int rejected;

        String summary() {
            StringBuilder sb = new StringBuilder("Sincronización completada: ");
            sb.append(sent).append(sent == 1 ? " enviado, " : " enviados, ");
            sb.append(received).append(received == 1 ? " recibido" : " recibidos");
            if (conflicts > 0) {
                sb.append(", ").append(conflicts).append(conflicts == 1 ? " conflicto resuelto" : " conflictos resueltos");
            }
            if (rejected > 0) {
                sb.append(", ").append(rejected).append(rejected == 1 ? " con error" : " con errores");
            }
            return sb.toString();
        }
    }
}
