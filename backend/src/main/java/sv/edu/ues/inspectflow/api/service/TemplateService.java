package sv.edu.ues.inspectflow.api.service;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import sv.edu.ues.inspectflow.api.common.BusinessException;
import sv.edu.ues.inspectflow.api.common.ConflictException;
import sv.edu.ues.inspectflow.api.common.NotFoundException;
import sv.edu.ues.inspectflow.api.common.SyncPolicy;
import sv.edu.ues.inspectflow.api.common.Texts;
import sv.edu.ues.inspectflow.api.common.Times;
import sv.edu.ues.inspectflow.api.domain.Category;
import sv.edu.ues.inspectflow.api.domain.InspectionTemplate;
import sv.edu.ues.inspectflow.api.domain.Question;
import sv.edu.ues.inspectflow.api.dto.Mappers;
import sv.edu.ues.inspectflow.api.dto.QuestionDto;
import sv.edu.ues.inspectflow.api.dto.TemplateDto;
import sv.edu.ues.inspectflow.api.dto.UpsertResult;
import sv.edu.ues.inspectflow.api.repository.CategoryRepository;
import sv.edu.ues.inspectflow.api.repository.InspectionTemplateRepository;
import sv.edu.ues.inspectflow.api.repository.QuestionRepository;

import java.time.Instant;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

@Service
public class TemplateService {

    private final InspectionTemplateRepository repo;
    private final CategoryRepository categories;
    private final QuestionRepository questions;

    public TemplateService(InspectionTemplateRepository repo, CategoryRepository categories,
                           QuestionRepository questions) {
        this.repo = repo;
        this.categories = categories;
        this.questions = questions;
    }

    @Transactional(readOnly = true)
    public List<TemplateDto> list(Long since) {
        return repo.findByUpdatedAtGreaterThanEqualOrderByUpdatedAtAsc(Times.since(since)).stream()
                .map(Mappers::toDto).toList();
    }

    @Transactional(readOnly = true)
    public TemplateDto get(UUID id) {
        return Mappers.toDto(find(id));
    }

    /**
     * Crea o actualiza una plantilla junto con sus preguntas (agregado).
     * Las preguntas que ya no vienen en la solicitud se marcan como eliminadas,
     * nunca se borran, para no romper respuestas históricas.
     */
    @Transactional
    public UpsertResult<TemplateDto> upsert(UUID id, TemplateDto in) {
        InspectionTemplate current = repo.findById(id).orElse(null);
        SyncPolicy.Decision decision = SyncPolicy.decide(current, in.version(), in.clientUpdatedAt());
        if (decision == SyncPolicy.Decision.SERVER_WINS) {
            throw new ConflictException("La plantilla fue modificada en el servidor", Mappers.toDto(current));
        }
        Category category = categories.findById(in.categoryId())
                .filter(c -> !c.isDeleted())
                .orElseThrow(() -> new BusinessException("La categoría indicada no existe o fue eliminada"));

        List<QuestionDto> incoming = in.questions() == null ? List.of() : in.questions();
        long active = incoming.stream().filter(q -> !Boolean.TRUE.equals(q.deleted())).count();
        if (active == 0) {
            throw new BusinessException("La plantilla debe tener al menos un punto de control");
        }

        InspectionTemplate e = current != null ? current : new InspectionTemplate(id);
        e.setName(in.name().trim());
        e.setDescription(Texts.trimToNull(in.description()));
        e.setCategory(category);
        e.setEstimatedMinutes(in.estimatedMinutes() == null ? 10 : in.estimatedMinutes());

        Map<UUID, Question> existing = new HashMap<>();
        for (Question q : e.getQuestions()) {
            existing.put(q.getId(), q);
        }
        Set<UUID> seen = new HashSet<>();
        int position = 1;
        for (QuestionDto qd : incoming) {
            if (!seen.add(qd.id())) {
                throw new BusinessException("La plantilla contiene preguntas repetidas");
            }
            Question q = existing.get(qd.id());
            if (q == null) {
                if (questions.existsById(qd.id())) {
                    throw new BusinessException("El id de pregunta " + qd.id() + " pertenece a otra plantilla");
                }
                q = new Question(qd.id(), e);
                e.getQuestions().add(q);
            }
            q.setText(qd.text().trim());
            q.setPosition(qd.position() != null ? qd.position() : position);
            q.setRequired(qd.required() == null || qd.required());
            q.setDeleted(Boolean.TRUE.equals(qd.deleted()));
            position++;
        }
        for (Question q : e.getQuestions()) {
            if (!seen.contains(q.getId())) {
                q.setDeleted(true);
            }
        }
        e.touch(Instant.now(), in.clientUpdatedAt());
        repo.save(e);
        return new UpsertResult<>(Mappers.toDto(e), current == null);
    }

    @Transactional
    public TemplateDto delete(UUID id) {
        InspectionTemplate e = find(id);
        if (!e.isDeleted()) {
            e.setDeleted(true);
            e.touch(Instant.now(), null);
        }
        return Mappers.toDto(e);
    }

    private InspectionTemplate find(UUID id) {
        return repo.findById(id).orElseThrow(() -> new NotFoundException("Plantilla no encontrada"));
    }
}
