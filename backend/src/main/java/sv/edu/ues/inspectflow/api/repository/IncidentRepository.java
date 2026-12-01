package sv.edu.ues.inspectflow.api.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import sv.edu.ues.inspectflow.api.domain.Incident;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public interface IncidentRepository extends JpaRepository<Incident, UUID> {

    @Query("select x from Incident x "
            + "where x.updatedAt >= :since "
            + "and (:all = true or x.inspection.assignedTo.id = :userId) "
            + "order by x.updatedAt asc")
    List<Incident> findVisibleSince(@Param("since") Instant since,
                                    @Param("userId") UUID userId,
                                    @Param("all") boolean all);

    List<Incident> findByInspection_IdOrderByCreatedAtAsc(UUID inspectionId);
}
