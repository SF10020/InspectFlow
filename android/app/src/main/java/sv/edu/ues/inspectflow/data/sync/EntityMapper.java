package sv.edu.ues.inspectflow.data.sync;

import java.util.ArrayList;
import java.util.List;

import sv.edu.ues.inspectflow.data.local.entity.AnswerEntity;
import sv.edu.ues.inspectflow.data.local.entity.CategoryEntity;
import sv.edu.ues.inspectflow.data.local.entity.IncidentEntity;
import sv.edu.ues.inspectflow.data.local.entity.InspectionEntity;
import sv.edu.ues.inspectflow.data.local.entity.LocationEntity;
import sv.edu.ues.inspectflow.data.local.entity.QuestionEntity;
import sv.edu.ues.inspectflow.data.local.entity.TemplateEntity;
import sv.edu.ues.inspectflow.data.local.entity.UserEntity;
import sv.edu.ues.inspectflow.data.remote.dto.AnswerDto;
import sv.edu.ues.inspectflow.data.remote.dto.CategoryDto;
import sv.edu.ues.inspectflow.data.remote.dto.IncidentDto;
import sv.edu.ues.inspectflow.data.remote.dto.InspectionDto;
import sv.edu.ues.inspectflow.data.remote.dto.LocationDto;
import sv.edu.ues.inspectflow.data.remote.dto.QuestionDto;
import sv.edu.ues.inspectflow.data.remote.dto.TemplateDto;
import sv.edu.ues.inspectflow.data.remote.dto.UserDto;
import sv.edu.ues.inspectflow.domain.SyncState;

/** Conversión entre entidades Room (local) y DTO de la API (remoto). */
public final class EntityMapper {

    private EntityMapper() {
    }

    static long nz(Long v) {
        return v == null ? 0L : v;
    }

    static int nz(Integer v) {
        return v == null ? 0 : v;
    }

    static boolean nz(Boolean v) {
        return v != null && v;
    }

    // ------------------------------------------------------------------ usuarios

    public static UserEntity toEntity(UserDto d) {
        UserEntity e = new UserEntity();
        e.id = d.id;
        e.fullName = d.fullName;
        e.email = d.email;
        e.role = d.role;
        e.active = d.active == null || d.active;
        e.updatedAt = nz(d.updatedAt);
        return e;
    }

    // ------------------------------------------------------------------ categorías

    public static CategoryDto toDto(CategoryEntity e) {
        CategoryDto d = new CategoryDto();
        d.id = e.id;
        d.name = e.name;
        d.description = e.description;
        d.color = e.color;
        d.version = e.version;
        d.clientUpdatedAt = e.clientUpdatedAt;
        return d;
    }

    public static CategoryEntity toEntity(CategoryDto d) {
        CategoryEntity e = new CategoryEntity();
        e.id = d.id;
        e.name = d.name;
        e.description = d.description;
        e.color = d.color;
        fillSync(e, d.version, d.deleted, d.updatedAt, d.clientUpdatedAt);
        return e;
    }

    // ------------------------------------------------------------------ ubicaciones

    public static LocationDto toDto(LocationEntity e) {
        LocationDto d = new LocationDto();
        d.id = e.id;
        d.name = e.name;
        d.address = e.address;
        d.description = e.description;
        d.reference = e.reference;
        d.latitude = e.latitude;
        d.longitude = e.longitude;
        d.version = e.version;
        d.clientUpdatedAt = e.clientUpdatedAt;
        return d;
    }

    public static LocationEntity toEntity(LocationDto d) {
        LocationEntity e = new LocationEntity();
        e.id = d.id;
        e.name = d.name;
        e.address = d.address;
        e.description = d.description;
        e.reference = d.reference;
        e.latitude = d.latitude;
        e.longitude = d.longitude;
        fillSync(e, d.version, d.deleted, d.updatedAt, d.clientUpdatedAt);
        return e;
    }

    // ------------------------------------------------------------------ plantillas

    public static TemplateDto toDto(TemplateEntity e, List<QuestionEntity> questions) {
        TemplateDto d = new TemplateDto();
        d.id = e.id;
        d.name = e.name;
        d.description = e.description;
        d.categoryId = e.categoryId;
        d.estimatedMinutes = e.estimatedMinutes;
        d.version = e.version;
        d.clientUpdatedAt = e.clientUpdatedAt;
        d.questions = new ArrayList<>();
        for (QuestionEntity q : questions) {
            QuestionDto qd = new QuestionDto();
            qd.id = q.id;
            qd.text = q.text;
            qd.position = q.position;
            qd.required = q.required;
            qd.deleted = q.deleted;
            d.questions.add(qd);
        }
        return d;
    }

    public static TemplateEntity toEntity(TemplateDto d) {
        TemplateEntity e = new TemplateEntity();
        e.id = d.id;
        e.name = d.name;
        e.description = d.description;
        e.categoryId = d.categoryId;
        e.estimatedMinutes = nz(d.estimatedMinutes);
        fillSync(e, d.version, d.deleted, d.updatedAt, d.clientUpdatedAt);
        return e;
    }

    public static List<QuestionEntity> toQuestionEntities(TemplateDto d) {
        List<QuestionEntity> list = new ArrayList<>();
        if (d.questions == null) {
            return list;
        }
        for (QuestionDto qd : d.questions) {
            QuestionEntity q = new QuestionEntity();
            q.id = qd.id;
            q.templateId = d.id;
            q.text = qd.text;
            q.position = nz(qd.position);
            q.required = qd.required == null || qd.required;
            q.deleted = nz(qd.deleted);
            list.add(q);
        }
        return list;
    }

    // ------------------------------------------------------------------ inspecciones

    public static InspectionDto toDto(InspectionEntity e, List<AnswerEntity> answers) {
        InspectionDto d = new InspectionDto();
        d.id = e.id;
        d.name = e.name;
        d.templateId = e.templateId;
        d.locationId = e.locationId;
        d.assignedToId = e.assignedToId;
        d.createdById = e.createdById;
        d.scheduledAt = e.scheduledAt;
        d.status = e.status;
        d.progress = e.progress;
        d.compliance = e.compliance;
        d.generalNotes = e.generalNotes;
        d.startedAt = e.startedAt;
        d.completedAt = e.completedAt;
        d.createdAt = e.createdAt;
        d.version = e.version;
        d.clientUpdatedAt = e.clientUpdatedAt;
        d.answers = new ArrayList<>();
        for (AnswerEntity a : answers) {
            AnswerDto ad = new AnswerDto();
            ad.id = a.id;
            ad.questionId = a.questionId;
            ad.result = a.result;
            ad.observation = a.observation;
            ad.answeredAt = a.answeredAt;
            d.answers.add(ad);
        }
        return d;
    }

    public static InspectionEntity toEntity(InspectionDto d) {
        InspectionEntity e = new InspectionEntity();
        e.id = d.id;
        e.name = d.name;
        e.templateId = d.templateId;
        e.locationId = d.locationId;
        e.assignedToId = d.assignedToId;
        e.createdById = d.createdById;
        e.scheduledAt = nz(d.scheduledAt);
        e.status = d.status;
        e.progress = nz(d.progress);
        e.compliance = nz(d.compliance);
        e.generalNotes = d.generalNotes;
        e.startedAt = d.startedAt;
        e.completedAt = d.completedAt;
        e.createdAt = nz(d.createdAt);
        fillSync(e, d.version, d.deleted, d.updatedAt, d.clientUpdatedAt);
        return e;
    }

    public static List<AnswerEntity> toAnswerEntities(InspectionDto d) {
        List<AnswerEntity> list = new ArrayList<>();
        if (d.answers == null) {
            return list;
        }
        for (AnswerDto ad : d.answers) {
            AnswerEntity a = new AnswerEntity();
            a.id = ad.id;
            a.inspectionId = d.id;
            a.questionId = ad.questionId;
            a.result = ad.result;
            a.observation = ad.observation;
            a.answeredAt = nz(ad.answeredAt);
            list.add(a);
        }
        return list;
    }

    // ------------------------------------------------------------------ incidencias

    public static IncidentDto toDto(IncidentEntity e) {
        IncidentDto d = new IncidentDto();
        d.id = e.id;
        d.inspectionId = e.inspectionId;
        d.questionId = e.questionId;
        d.description = e.description;
        d.priority = e.priority;
        d.status = e.status;
        d.createdById = e.createdById;
        d.version = e.version;
        d.createdAt = e.createdAt;
        d.clientUpdatedAt = e.clientUpdatedAt;
        return d;
    }

    public static IncidentEntity toEntity(IncidentDto d) {
        IncidentEntity e = new IncidentEntity();
        e.id = d.id;
        e.inspectionId = d.inspectionId;
        e.questionId = d.questionId;
        e.description = d.description;
        e.priority = d.priority;
        e.status = d.status;
        e.createdById = d.createdById;
        e.createdAt = nz(d.createdAt);
        fillSync(e, d.version, d.deleted, d.updatedAt, d.clientUpdatedAt);
        return e;
    }

    private static void fillSync(sv.edu.ues.inspectflow.data.local.entity.SyncableEntity e,
                                 Long version, Boolean deleted, Long updatedAt, Long clientUpdatedAt) {
        e.version = nz(version);
        e.deleted = nz(deleted);
        e.serverUpdatedAt = nz(updatedAt);
        e.clientUpdatedAt = nz(clientUpdatedAt);
        e.syncState = SyncState.SYNCED;
        e.syncError = null;
    }
}
