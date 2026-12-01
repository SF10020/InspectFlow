package sv.edu.ues.inspectflow.api.repository;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import sv.edu.ues.inspectflow.api.domain.Role;
import sv.edu.ues.inspectflow.api.domain.User;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface UserRepository extends JpaRepository<User, UUID> {

    Optional<User> findByEmailIgnoreCase(String email);

    boolean existsByEmailIgnoreCase(String email);

    boolean existsByRole(Role role);

    List<User> findByUpdatedAtGreaterThanEqualOrderByUpdatedAtAsc(Instant since);

    /**
     * Bloquea la fila del inspector durante la asignación: dos asignaciones simultáneas al mismo
     * inspector se ejecutan una después de otra, por lo que el conteo de cupos es exacto.
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select u from User u where u.id = :id")
    Optional<User> findByIdForUpdate(@Param("id") UUID id);
}
