package sv.edu.ues.inspectflow.api.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import sv.edu.ues.inspectflow.api.domain.Inspection;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public interface InspectionRepository extends JpaRepository<Inspection, UUID> {

    /**
     * Inspecciones modificadas desde {@code since} visibles para el usuario:
     * un ADMIN ve todas; un INSPECTOR, solo las que tiene asignadas.
     */
    @Query("select i from Inspection i "
            + "where i.updatedAt >= :since "
            + "and (:all = true or i.assignedTo.id = :userId) "
            + "order by i.updatedAt asc")
    List<Inspection> findVisibleSince(@Param("since") Instant since,
                                      @Param("userId") UUID userId,
                                      @Param("all") boolean all);

    boolean existsByLocation_IdAndDeletedFalse(UUID locationId);

    /** Inspecciones (no eliminadas) del inspector programadas en [from, to): regla de máximo 5 por día. */
    long countByAssignedTo_IdAndDeletedFalseAndScheduledAtGreaterThanEqualAndScheduledAtLessThan(
            UUID assigneeId, Instant from, Instant to);
}
