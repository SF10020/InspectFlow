package sv.edu.ues.inspectflow.data.repository;

import androidx.annotation.Nullable;
import androidx.lifecycle.LiveData;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import sv.edu.ues.inspectflow.core.AppExecutors;
import sv.edu.ues.inspectflow.core.Ids;
import sv.edu.ues.inspectflow.core.OperationResult;
import sv.edu.ues.inspectflow.core.ResultCallback;
import sv.edu.ues.inspectflow.data.local.AppDatabase;
import sv.edu.ues.inspectflow.data.local.entity.CategoryEntity;
import sv.edu.ues.inspectflow.data.local.entity.LocationEntity;
import sv.edu.ues.inspectflow.data.local.entity.QuestionEntity;
import sv.edu.ues.inspectflow.data.local.entity.TemplateEntity;
import sv.edu.ues.inspectflow.data.local.entity.UserEntity;
import sv.edu.ues.inspectflow.data.local.model.TemplateRow;
import sv.edu.ues.inspectflow.data.session.SessionManager;
import sv.edu.ues.inspectflow.domain.GeoLocation;

/**
 * Datos maestros: ubicaciones, categorías, plantillas (con preguntas) y usuarios.
 * Las modificaciones (solo ADMIN) se guardan primero en local y luego se sincronizan.
 */
public class CatalogRepository extends BaseRepository {

    /** Pregunta en edición dentro del formulario de plantilla. */
    public static class QuestionDraft {
        @Nullable
        public String id;
        public String text;
        public boolean required = true;

        public QuestionDraft(@Nullable String id, String text, boolean required) {
            this.id = id;
            this.text = text;
            this.required = required;
        }
    }

    /** Plantilla con sus preguntas activas para edición. */
    public static class TemplateDetail {
        public TemplateEntity template;
        public List<QuestionEntity> questions;
    }

    private static final String ADMIN_ONLY = "Solo un administrador puede modificar los catálogos";

    private final AppDatabase db;
    private final SessionManager session;
    private final Runnable requestSync;

    public CatalogRepository(AppDatabase db, SessionManager session, AppExecutors executors, Runnable requestSync) {
        super(executors);
        this.db = db;
        this.session = session;
        this.requestSync = requestSync;
    }

    // ------------------------------------------------------------------ consultas

    public LiveData<List<LocationEntity>> observeLocations() {
        return db.locationDao().observeAll();
    }

    public LiveData<List<CategoryEntity>> observeCategories() {
        return db.categoryDao().observeAll();
    }

    public LiveData<List<TemplateRow>> observeTemplates() {
        return db.templateDao().observeRows();
    }

    public LiveData<List<UserEntity>> observeUsers() {
        return db.userDao().observeActive();
    }

    /** Candidatos para recibir inspecciones: usuarios activos con rol INSPECTOR (nunca ADMIN). */
    public LiveData<List<UserEntity>> observeInspectors() {
        return db.userDao().observeInspectors();
    }

    public void getTemplateRow(String templateId, ResultCallback<TemplateRow> callback) {
        run(callback, () -> OperationResult.success(db.templateDao().getRow(templateId)));
    }

    public void getTemplateDetail(String templateId, ResultCallback<TemplateDetail> callback) {
        run(callback, () -> {
            TemplateDetail detail = new TemplateDetail();
            detail.template = db.templateDao().findById(templateId);
            detail.questions = db.questionDao().findActiveByTemplate(templateId);
            return detail.template == null
                    ? OperationResult.failure("La plantilla no existe")
                    : OperationResult.success(detail);
        });
    }

    // ------------------------------------------------------------------ ubicaciones

    /** Ubicación por id (null si no existe). */
    public void getLocation(String id, ResultCallback<LocationEntity> callback) {
        run(callback, () -> OperationResult.success(db.locationDao().findById(id)));
    }

    /**
     * Guarda una ubicación. {@code latitude}/{@code longitude} son el punto marcado en el mapa
     * (ambos null si no se marcó).
     */
    public void saveLocation(@Nullable String id, String name, String address, String reference,
                             String description, @Nullable Double latitude, @Nullable Double longitude,
                             ResultCallback<Void> callback) {
        run(callback, () -> {
            if (!session.isAdmin()) {
                return OperationResult.failure(ADMIN_ONLY);
            }
            if (!GeoLocation.isValid(latitude, longitude)) {
                return OperationResult.failure("Las coordenadas de la ubicación no son válidas");
            }
            LocationEntity e = id == null ? null : db.locationDao().findById(id);
            if (e == null) {
                e = new LocationEntity();
                e.id = Ids.newId();
            }
            e.name = name.trim();
            e.address = trimToNull(address);
            e.reference = trimToNull(reference);
            e.description = trimToNull(description);
            e.latitude = latitude;
            e.longitude = longitude;
            e.markDirty();
            db.locationDao().upsert(e);
            requestSync.run();
            return OperationResult.success(null);
        });
    }

    public void deleteLocation(String id, ResultCallback<Void> callback) {
        run(callback, () -> {
            if (!session.isAdmin()) {
                return OperationResult.failure(ADMIN_ONLY);
            }
            LocationEntity e = db.locationDao().findById(id);
            if (e == null) {
                return OperationResult.success(null);
            }
            if (e.version == 0) {
                db.locationDao().deleteById(id);
            } else {
                e.deleted = true;
                e.markDirty();
                db.locationDao().upsert(e);
                requestSync.run();
            }
            return OperationResult.success(null);
        });
    }

    // ------------------------------------------------------------------ categorías

    public void saveCategory(@Nullable String id, String name, String description, String color,
                             ResultCallback<Void> callback) {
        run(callback, () -> {
            if (!session.isAdmin()) {
                return OperationResult.failure(ADMIN_ONLY);
            }
            CategoryEntity e = id == null ? null : db.categoryDao().findById(id);
            if (e == null) {
                e = new CategoryEntity();
                e.id = Ids.newId();
            }
            e.name = name.trim();
            e.description = trimToNull(description);
            e.color = trimToNull(color);
            e.markDirty();
            db.categoryDao().upsert(e);
            requestSync.run();
            return OperationResult.success(null);
        });
    }

    public void deleteCategory(String id, ResultCallback<Void> callback) {
        run(callback, () -> {
            if (!session.isAdmin()) {
                return OperationResult.failure(ADMIN_ONLY);
            }
            if (db.templateDao().countActiveByCategory(id) > 0) {
                return OperationResult.failure("No se puede eliminar: la categoría tiene plantillas activas");
            }
            CategoryEntity e = db.categoryDao().findById(id);
            if (e == null) {
                return OperationResult.success(null);
            }
            if (e.version == 0) {
                db.categoryDao().deleteById(id);
            } else {
                e.deleted = true;
                e.markDirty();
                db.categoryDao().upsert(e);
                requestSync.run();
            }
            return OperationResult.success(null);
        });
    }

    // ------------------------------------------------------------------ plantillas

    public void saveTemplate(@Nullable String id, String name, String description, String categoryId,
                             int estimatedMinutes, List<QuestionDraft> drafts, ResultCallback<Void> callback) {
        run(callback, () -> {
            if (!session.isAdmin()) {
                return OperationResult.failure(ADMIN_ONLY);
            }
            List<QuestionDraft> valid = new ArrayList<>();
            for (QuestionDraft d : drafts) {
                if (d.text != null && !d.text.trim().isEmpty()) {
                    valid.add(d);
                }
            }
            if (valid.isEmpty()) {
                return OperationResult.failure("Agrega al menos un punto de control");
            }
            db.runInTransaction(() -> {
                TemplateEntity t = id == null ? null : db.templateDao().findById(id);
                if (t == null) {
                    t = new TemplateEntity();
                    t.id = Ids.newId();
                }
                t.name = name.trim();
                t.description = trimToNull(description);
                t.categoryId = categoryId;
                t.estimatedMinutes = estimatedMinutes;

                List<QuestionEntity> existing = db.questionDao().findAllByTemplate(t.id);
                Set<String> kept = new HashSet<>();
                List<QuestionEntity> toSave = new ArrayList<>();
                int position = 1;
                for (QuestionDraft d : valid) {
                    QuestionEntity q = null;
                    if (d.id != null) {
                        for (QuestionEntity candidate : existing) {
                            if (candidate.id.equals(d.id)) {
                                q = candidate;
                                break;
                            }
                        }
                    }
                    if (q == null) {
                        q = new QuestionEntity();
                        q.id = Ids.newId();
                        q.templateId = t.id;
                    }
                    q.text = d.text.trim();
                    q.required = d.required;
                    q.position = position++;
                    q.deleted = false;
                    kept.add(q.id);
                    toSave.add(q);
                }
                for (QuestionEntity q : existing) {
                    if (!kept.contains(q.id)) {
                        q.deleted = true;
                        toSave.add(q);
                    }
                }
                db.questionDao().upsertAll(toSave);
                t.markDirty();
                db.templateDao().upsert(t);
            });
            requestSync.run();
            return OperationResult.success(null);
        });
    }

    public void deleteTemplate(String id, ResultCallback<Void> callback) {
        run(callback, () -> {
            if (!session.isAdmin()) {
                return OperationResult.failure(ADMIN_ONLY);
            }
            TemplateEntity t = db.templateDao().findById(id);
            if (t == null) {
                return OperationResult.success(null);
            }
            if (t.version == 0) {
                db.runInTransaction(() -> {
                    db.questionDao().deleteByTemplate(id);
                    db.templateDao().deleteById(id);
                });
            } else {
                t.deleted = true;
                t.markDirty();
                db.templateDao().upsert(t);
                requestSync.run();
            }
            return OperationResult.success(null);
        });
    }
}
