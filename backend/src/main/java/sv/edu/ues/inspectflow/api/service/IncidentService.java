package sv.edu.ues.inspectflow.api.service;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import sv.edu.ues.inspectflow.api.common.BusinessException;
import sv.edu.ues.inspectflow.api.common.ConflictException;
import sv.edu.ues.inspectflow.api.common.ForbiddenException;
import sv.edu.ues.inspectflow.api.common.NotFoundException;
import sv.edu.ues.inspectflow.api.common.SyncPolicy;
import sv.edu.ues.inspectflow.api.common.Texts;
import sv.edu.ues.inspectflow.api.common.Times;
import sv.edu.ues.inspectflow.api.domain.Incident;
import sv.edu.ues.inspectflow.api.domain.IncidentPriority;
import sv.edu.ues.inspectflow.api.domain.IncidentStatus;
import sv.edu.ues.inspectflow.api.domain.Inspection;
import sv.edu.ues.inspectflow.api.domain.Question;
import sv.edu.ues.inspectflow.api.dto.IncidentDto;
import sv.edu.ues.inspectflow.api.dto.Mappers;
import sv.edu.ues.inspectflow.api.dto.UpsertResult;
import sv.edu.ues.inspectflow.api.repository.IncidentRepository;
import sv.edu.ues.inspectflow.api.repository.InspectionRepository;
import sv.edu.ues.inspectflow.api.repository.QuestionRepository;
import sv.edu.ues.inspectflow.api.repository.UserRepository;
import sv.edu.ues.inspectflow.api.security.AuthUser;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

@Service
public class IncidentService {

    private final IncidentRepository repo;
    private final InspectionRepository inspections;
    private final QuestionRepository questions;
    private final UserRepository users;
    private final InspectionService inspectionService;

    public IncidentService(IncidentRepository repo, InspectionRepository inspections, QuestionRepository questions,
                           UserRepository users, InspectionService inspectionService) {
        this.repo = repo;
        this.inspections = inspections;
        this.questions = questions;
        this.users = users;
        this.inspectionService = inspectionService;
    }

    @Transactional(readOnly = true)
    public List<IncidentDto> list(Long since, UUID inspectionId, AuthUser user) {
        if (inspectionId != null) {
            Inspection inspection = inspectionService.find(inspectionId);
            inspectionService.assertCanAccess(inspection, user);
            return repo.findByInspection_IdOrderByCreatedAtAsc(inspectionId).stream().map(Mappers::toDto).toList();
        }
        return repo.findVisibleSince(Times.since(since), user.id(), user.isAdmin()).stream()
                .map(Mappers::toDto).toList();
    }

    @Transactional(readOnly = true)
    public IncidentDto get(UUID id, AuthUser user) {
        Incident e = find(id);
        inspectionService.assertCanAccess(e.getInspection(), user);
        return Mappers.toDto(e);
    }

    @Transactional
    public UpsertResult<IncidentDto> upsert(UUID id, IncidentDto in, AuthUser user) {
        Inspection inspection = inspections.findById(in.inspectionId())
                .orElseThrow(() -> new BusinessException("La inspección asociada aún no existe en el servidor"));
        inspectionService.assertCanAccess(inspection, user);

        Incident current = repo.findById(id).orElse(null);
        if (current != null && !current.getInspection().getId().equals(inspection.getId())) {
            throw new BusinessException("Una incidencia no puede moverse a otra inspección");
        }
        SyncPolicy.Decision decision = SyncPolicy.decide(current, in.version(), in.clientUpdatedAt());
        if (decision == SyncPolicy.Decision.SERVER_WINS) {
            throw new ConflictException("La incidencia fue modificada en el servidor", Mappers.toDto(current));
        }

        Question question = null;
        if (in.questionId() != null) {
            question = questions.findById(in.questionId())
                    .filter(q -> q.getTemplate().getId().equals(inspection.getTemplate().getId()))
                    .orElseThrow(() -> new BusinessException("El punto de control no pertenece a la inspección"));
        }

        Incident e = current != null ? current : new Incident(id);
        if (current == null) {
            e.setInspection(inspection);
            e.setCreatedBy(users.getReferenceById(user.id()));
        }
        e.setQuestion(question);
        e.setDescription(in.description().trim());
        e.setPriority(Texts.parseEnum(IncidentPriority.class, in.priority(), "priority"));
        e.setStatus(in.status() == null ? IncidentStatus.ABIERTA
                : Texts.parseEnum(IncidentStatus.class, in.status(), "status"));
        e.touch(Instant.now(), in.clientUpdatedAt());
        repo.save(e);
        return new UpsertResult<>(Mappers.toDto(e), current == null);
    }

    @Transactional
    public IncidentDto delete(UUID id, AuthUser user) {
        Incident e = find(id);
        if (!user.isAdmin() && !e.getCreatedBy().getId().equals(user.id())) {
            throw new ForbiddenException("Solo quien registró la incidencia puede eliminarla");
        }
        if (!e.isDeleted()) {
            e.setDeleted(true);
            e.touch(Instant.now(), null);
        }
        return Mappers.toDto(e);
    }

    private Incident find(UUID id) {
        return repo.findById(id).orElseThrow(() -> new NotFoundException("Incidencia no encontrada"));
    }
}
