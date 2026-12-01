package sv.edu.ues.inspectflow.api.service;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import sv.edu.ues.inspectflow.api.common.BusinessCalendar;
import sv.edu.ues.inspectflow.api.common.BusinessException;
import sv.edu.ues.inspectflow.api.common.ConflictException;
import sv.edu.ues.inspectflow.api.common.ForbiddenException;
import sv.edu.ues.inspectflow.api.common.NotFoundException;
import sv.edu.ues.inspectflow.api.common.SyncPolicy;
import sv.edu.ues.inspectflow.api.common.Texts;
import sv.edu.ues.inspectflow.api.common.Times;
import sv.edu.ues.inspectflow.api.domain.Answer;
import sv.edu.ues.inspectflow.api.domain.AnswerResult;
import sv.edu.ues.inspectflow.api.domain.Incident;
import sv.edu.ues.inspectflow.api.domain.Inspection;
import sv.edu.ues.inspectflow.api.domain.InspectionStatus;
import sv.edu.ues.inspectflow.api.domain.InspectionTemplate;
import sv.edu.ues.inspectflow.api.domain.Location;
import sv.edu.ues.inspectflow.api.domain.Question;
import sv.edu.ues.inspectflow.api.domain.Role;
import sv.edu.ues.inspectflow.api.domain.User;
import sv.edu.ues.inspectflow.api.dto.AnswerDto;
import sv.edu.ues.inspectflow.api.dto.InspectionDto;
import sv.edu.ues.inspectflow.api.dto.Mappers;
import sv.edu.ues.inspectflow.api.dto.UpsertResult;
import sv.edu.ues.inspectflow.api.repository.IncidentRepository;
import sv.edu.ues.inspectflow.api.repository.InspectionRepository;
import sv.edu.ues.inspectflow.api.repository.InspectionTemplateRepository;
import sv.edu.ues.inspectflow.api.repository.LocationRepository;
import sv.edu.ues.inspectflow.api.repository.UserRepository;
import sv.edu.ues.inspectflow.api.security.AuthUser;

import java.time.Instant;
import java.time.LocalDate;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

@Service
public class InspectionService {

    private final InspectionRepository repo;
    private final InspectionTemplateRepository templates;
    private final LocationRepository locations;
    private final UserRepository users;
    private final IncidentRepository incidents;

    public InspectionService(InspectionRepository repo, InspectionTemplateRepository templates,
                             LocationRepository locations, UserRepository users, IncidentRepository incidents) {
        this.repo = repo;
        this.templates = templates;
        this.locations = locations;
        this.users = users;
        this.incidents = incidents;
    }

    @Transactional(readOnly = true)
    public List<InspectionDto> list(Long since, AuthUser user) {
        return repo.findVisibleSince(Times.since(since), user.id(), user.isAdmin()).stream()
                .map(Mappers::toDto).toList();
    }

    @Transactional(readOnly = true)
    public InspectionDto get(UUID id, AuthUser user) {
        Inspection e = find(id);
        assertCanAccess(e, user);
        return Mappers.toDto(e);
    }

    /**
     * Crear (solo ADMIN): asignado INSPECTOR activo, ventana de 8 días según el reloj del servidor y
     * máximo 5 inspecciones por inspector y día. La fila del inspector se bloquea (SELECT ... FOR
     * UPDATE) antes de contar, de modo que dos asignaciones simultáneas no pueden superar el cupo.
     *
     * <p>Actualizar: asignado, fecha, plantilla, ubicación y nombre no cambian. Solo el inspector
     * asignado modifica la ejecución; para un ADMIN la ejecución se conserva (supervisión).</p>
     */
    @Transactional
    public UpsertResult<InspectionDto> upsert(UUID id, InspectionDto in, AuthUser user) {
        Inspection current = repo.findById(id).orElse(null);
        if (current == null && !user.isAdmin()) {
            throw new ForbiddenException("Solo un administrador puede crear y asignar inspecciones");
        }
        if (current != null) {
            assertCanAccess(current, user);
        }
        SyncPolicy.Decision decision = SyncPolicy.decide(current, in.version(), in.clientUpdatedAt());
        // Regla de negocio: una inspección completada en el servidor ya no se modifica.
        if (current != null && current.getStatus() == InspectionStatus.COMPLETADA) {
            decision = SyncPolicy.Decision.SERVER_WINS;
        }
        if (decision == SyncPolicy.Decision.SERVER_WINS) {
            throw new ConflictException("La inspección tiene una versión más reciente en el servidor",
                    Mappers.toDto(current));
        }
        if (current != null && user.isAdmin() && !current.getAssignedTo().getId().equals(user.id())) {
            // Supervisión: el ADMIN no modifica la ejecución ni la planificación.
            return new UpsertResult<>(Mappers.toDto(current), false);
        }

        Instant now = Instant.now();
        Inspection e;
        InspectionTemplate template;
        if (current == null) {
            template = templates.findById(in.templateId())
                    .orElseThrow(() -> new BusinessException("La plantilla indicada no existe"));
            if (template.isDeleted()) {
                throw new BusinessException("La plantilla seleccionada ya no está disponible");
            }
            Location location = locations.findById(in.locationId())
                    .orElseThrow(() -> new BusinessException("La ubicación indicada no existe"));
            User assignee = users.findByIdForUpdate(in.assignedToId())
                    .orElseThrow(() -> new BusinessException("El inspector asignado no existe"));
            if (assignee.getRole() != Role.INSPECTOR) {
                throw new BusinessException("Solo se pueden asignar inspecciones a usuarios con rol Inspector");
            }
            if (!assignee.isActive()) {
                throw new BusinessException("El inspector seleccionado está inactivo");
            }
            Instant scheduledAt = Times.toInstant(in.scheduledAt());
            if (scheduledAt == null) {
                throw new BusinessException("La fecha programada es obligatoria");
            }
            String windowError = BusinessCalendar.checkPlanningWindow(scheduledAt, now);
            if (windowError != null) {
                throw new BusinessException(windowError);
            }
            LocalDate day = BusinessCalendar.dayOf(scheduledAt);
            long sameDay = repo.countByAssignedTo_IdAndDeletedFalseAndScheduledAtGreaterThanEqualAndScheduledAtLessThan(
                    assignee.getId(), BusinessCalendar.startOfDay(day), BusinessCalendar.startOfDay(day.plusDays(1)));
            if (sameDay >= BusinessCalendar.MAX_PER_INSPECTOR_PER_DAY) {
                throw new BusinessException(assignee.getFullName() + " ya tiene "
                        + BusinessCalendar.MAX_PER_INSPECTOR_PER_DAY
                        + " inspecciones programadas para ese día (capacidad máxima)");
            }
            e = new Inspection(id);
            e.setCreatedBy(users.getReferenceById(user.id()));
            e.setTemplate(template);
            e.setName(in.name().trim());
            e.setLocation(location);
            e.setAssignedTo(assignee);
            e.setScheduledAt(scheduledAt);
        } else {
            if (!current.getAssignedTo().getId().equals(user.id())) {
                throw new ForbiddenException("Solo el inspector asignado puede ejecutar esta inspección");
            }
            e = current;
            template = current.getTemplate();
        }
        e.setGeneralNotes(Texts.trimToNull(in.generalNotes()));

        mergeAnswers(e, template, in.answers() == null ? List.of() : in.answers(), now);

        List<Question> active = template.getQuestions().stream().filter(q -> !q.isDeleted()).toList();
        InspectionMetrics metrics = InspectionMetrics.compute(active, e.getAnswers());

        InspectionStatus status = in.status() == null || current == null
                ? InspectionStatus.PENDIENTE
                : Texts.parseEnum(InspectionStatus.class, in.status(), "status");
        if (status == InspectionStatus.COMPLETADA) {
            if (metrics.missingRequired() > 0) {
                throw new BusinessException("Faltan " + metrics.missingRequired()
                        + " puntos de control obligatorios por responder");
            }
            // Fecha real de finalización: permite medir el atraso respecto de la fecha programada.
            e.setCompletedAt(in.completedAt() != null ? Times.toInstant(in.completedAt()) : now);
            if (e.getStartedAt() == null) {
                e.setStartedAt(in.startedAt() != null ? Times.toInstant(in.startedAt()) : e.getCompletedAt());
            }
        } else {
            if (!e.getAnswers().isEmpty()) {
                status = InspectionStatus.EN_PROGRESO;
            }
            if (status == InspectionStatus.EN_PROGRESO && e.getStartedAt() == null) {
                e.setStartedAt(in.startedAt() != null ? Times.toInstant(in.startedAt()) : now);
            }
            e.setCompletedAt(null);
        }
        e.setStatus(status);
        e.setProgress(metrics.progress());
        e.setCompliance(metrics.compliance());
        e.touch(now, in.clientUpdatedAt());
        repo.save(e);
        return new UpsertResult<>(Mappers.toDto(e), current == null);
    }

    private void mergeAnswers(Inspection e, InspectionTemplate template, List<AnswerDto> incoming, Instant now) {
        Map<UUID, Question> questions = new HashMap<>();
        for (Question q : template.getQuestions()) {
            questions.put(q.getId(), q);
        }
        Map<UUID, Answer> byQuestion = new HashMap<>();
        for (Answer a : e.getAnswers()) {
            byQuestion.put(a.getQuestion().getId(), a);
        }
        Set<UUID> seen = new HashSet<>();
        for (AnswerDto dto : incoming) {
            Question q = questions.get(dto.questionId());
            if (q == null) {
                throw new BusinessException("Una respuesta hace referencia a un punto de control que no pertenece a la plantilla");
            }
            if (!seen.add(q.getId())) {
                throw new BusinessException("Hay respuestas duplicadas para un mismo punto de control");
            }
            Answer answer = byQuestion.get(q.getId());
            if (answer == null) {
                answer = new Answer(dto.id(), e, q);
                e.getAnswers().add(answer);
            }
            answer.setResult(Texts.parseEnum(AnswerResult.class, dto.result(), "result"));
            answer.setObservation(Texts.trimToNull(dto.observation()));
            answer.setAnsweredAt(dto.answeredAt() != null ? Times.toInstant(dto.answeredAt()) : now);
        }
        e.getAnswers().removeIf(a -> !seen.contains(a.getQuestion().getId()));
    }

    /** Solo un ADMIN puede eliminar (de forma lógica) una inspección; sus incidencias también. */
    @Transactional
    public InspectionDto delete(UUID id, AuthUser user) {
        Inspection e = find(id);
        if (!user.isAdmin()) {
            throw new ForbiddenException("Solo un administrador puede eliminar inspecciones");
        }
        if (!e.isDeleted()) {
            Instant now = Instant.now();
            e.setDeleted(true);
            e.touch(now, null);
            for (Incident incident : incidents.findByInspection_IdOrderByCreatedAtAsc(id)) {
                if (!incident.isDeleted()) {
                    incident.setDeleted(true);
                    incident.touch(now, null);
                }
            }
        }
        return Mappers.toDto(e);
    }

    /** ADMIN: todas. INSPECTOR: solo las que tiene asignadas (aunque las consulte por id). */
        public void assertCanAccess(Inspection e, AuthUser user) {
        if (user.isAdmin()) {
            return;
        }
        UUID uid = user.id();
        if (!e.getAssignedTo().getId().equals(uid)) {
            throw new ForbiddenException("No tiene acceso a esta inspección");
        }
    }

    Inspection find(UUID id) {
        return repo.findById(id).orElseThrow(() -> new NotFoundException("Inspección no encontrada"));
    }
}
