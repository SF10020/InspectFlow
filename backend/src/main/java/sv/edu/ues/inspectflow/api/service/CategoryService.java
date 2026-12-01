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
import sv.edu.ues.inspectflow.api.dto.CategoryDto;
import sv.edu.ues.inspectflow.api.dto.Mappers;
import sv.edu.ues.inspectflow.api.dto.UpsertResult;
import sv.edu.ues.inspectflow.api.repository.CategoryRepository;
import sv.edu.ues.inspectflow.api.repository.InspectionTemplateRepository;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

@Service
public class CategoryService {

    private final CategoryRepository repo;
    private final InspectionTemplateRepository templates;

    public CategoryService(CategoryRepository repo, InspectionTemplateRepository templates) {
        this.repo = repo;
        this.templates = templates;
    }

    @Transactional(readOnly = true)
    public List<CategoryDto> list(Long since) {
        return repo.findByUpdatedAtGreaterThanEqualOrderByUpdatedAtAsc(Times.since(since)).stream()
                .map(Mappers::toDto).toList();
    }

    @Transactional(readOnly = true)
    public CategoryDto get(UUID id) {
        return Mappers.toDto(find(id));
    }

    @Transactional
    public UpsertResult<CategoryDto> upsert(UUID id, CategoryDto in) {
        Category current = repo.findById(id).orElse(null);
        SyncPolicy.Decision decision = SyncPolicy.decide(current, in.version(), in.clientUpdatedAt());
        if (decision == SyncPolicy.Decision.SERVER_WINS) {
            throw new ConflictException("La categoría fue modificada en el servidor", Mappers.toDto(current));
        }
        Category e = current != null ? current : new Category(id);
        e.setName(in.name().trim());
        e.setDescription(Texts.trimToNull(in.description()));
        e.setColor(Texts.trimToNull(in.color()));
        e.touch(Instant.now(), in.clientUpdatedAt());
        repo.save(e);
        return new UpsertResult<>(Mappers.toDto(e), current == null);
    }

    @Transactional
    public CategoryDto delete(UUID id) {
        Category e = find(id);
        if (!e.isDeleted()) {
            if (templates.existsByCategory_IdAndDeletedFalse(id)) {
                throw new BusinessException("No se puede eliminar: la categoría tiene plantillas activas");
            }
            e.setDeleted(true);
            e.touch(Instant.now(), null);
        }
        return Mappers.toDto(e);
    }

    private Category find(UUID id) {
        return repo.findById(id).orElseThrow(() -> new NotFoundException("Categoría no encontrada"));
    }
}
