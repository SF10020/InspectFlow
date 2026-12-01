package sv.edu.ues.inspectflow.data.sync;

import sv.edu.ues.inspectflow.data.local.AppDatabase;
import sv.edu.ues.inspectflow.data.remote.dto.IncidentDto;
import sv.edu.ues.inspectflow.data.remote.dto.InspectionDto;
import sv.edu.ues.inspectflow.data.remote.dto.TemplateDto;

/** Escrituras locales compuestas (agregados) aplicadas en una sola transacción. */
final class LocalStore {

    private final AppDatabase db;

    LocalStore(AppDatabase db) {
        this.db = db;
    }

    /** Plantilla + preguntas. Una plantilla eliminada se conserva (marcada) para el historial. */
    void saveTemplate(TemplateDto d) {
        db.runInTransaction(() -> {
            db.templateDao().upsert(EntityMapper.toEntity(d));
            db.questionDao().upsertAll(EntityMapper.toQuestionEntities(d));
        });
    }

    void purgeTemplate(String id) {
        db.runInTransaction(() -> {
            db.questionDao().deleteByTemplate(id);
            db.templateDao().deleteById(id);
        });
    }

    /** Inspección + respuestas. Si el servidor la eliminó, se borra localmente. */
    void saveInspection(InspectionDto d) {
        if (EntityMapper.nz(d.deleted)) {
            purgeInspection(d.id);
            return;
        }
        db.runInTransaction(() -> {
            db.inspectionDao().upsert(EntityMapper.toEntity(d));
            db.answerDao().deleteByInspection(d.id);
            db.answerDao().upsertAll(EntityMapper.toAnswerEntities(d));
        });
    }

    void purgeInspection(String id) {
        db.runInTransaction(() -> {
            db.answerDao().deleteByInspection(id);
            db.incidentDao().deleteByInspection(id);
            db.inspectionDao().deleteById(id);
        });
    }

    void saveIncident(IncidentDto d) {
        if (EntityMapper.nz(d.deleted)) {
            db.incidentDao().deleteById(d.id);
        } else {
            db.incidentDao().upsert(EntityMapper.toEntity(d));
        }
    }
}
