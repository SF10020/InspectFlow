package sv.edu.ues.inspectflow.api.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import sv.edu.ues.inspectflow.api.domain.InspectionTemplate;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public interface InspectionTemplateRepository extends JpaRepository<InspectionTemplate, UUID> {

    List<InspectionTemplate> findByUpdatedAtGreaterThanEqualOrderByUpdatedAtAsc(Instant since);

    boolean existsByCategory_IdAndDeletedFalse(UUID categoryId);
}
