package sv.edu.ues.inspectflow.api.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import sv.edu.ues.inspectflow.api.domain.Category;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public interface CategoryRepository extends JpaRepository<Category, UUID> {

    List<Category> findByUpdatedAtGreaterThanEqualOrderByUpdatedAtAsc(Instant since);
}
