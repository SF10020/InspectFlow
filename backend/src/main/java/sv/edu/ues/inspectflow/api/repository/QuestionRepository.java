package sv.edu.ues.inspectflow.api.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import sv.edu.ues.inspectflow.api.domain.Question;

import java.util.UUID;

public interface QuestionRepository extends JpaRepository<Question, UUID> {
}
