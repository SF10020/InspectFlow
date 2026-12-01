package sv.edu.ues.inspectflow.api.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Id;
import jakarta.persistence.MappedSuperclass;
import jakarta.persistence.PostLoad;
import jakarta.persistence.PostPersist;
import jakarta.persistence.Transient;
import org.springframework.data.domain.Persistable;

import java.time.Instant;
import java.util.UUID;

/**
 * Columnas comunes de toda entidad sincronizable.
 * <ul>
 *   <li>id: UUID generado en el dispositivo (permite crear registros sin conexión y
 *       que los reintentos sean idempotentes: el mismo id nunca genera un duplicado).</li>
 *   <li>version: se incrementa en cada cambio aceptado; el cliente la envía para
 *       detectar conflictos (control de concurrencia optimista).</li>
 *   <li>deleted: borrado lógico, para que la eliminación también se sincronice.</li>
 *   <li>updatedAt: reloj del servidor; se usa como cursor de sincronización incremental.</li>
 *   <li>clientUpdatedAt: reloj del dispositivo; se usa para "gana el último cambio".</li>
 * </ul>
 */
@MappedSuperclass
public abstract class SyncableEntity implements Persistable<UUID> {

    @Id
    @Column(nullable = false, updatable = false)
    private UUID id;

    @Column(nullable = false)
    private long version;

    @Column(nullable = false)
    private boolean deleted;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @Column(name = "client_updated_at")
    private Instant clientUpdatedAt;

    @Transient
    private boolean newEntity;

    protected SyncableEntity() {
    }

    protected SyncableEntity(UUID id) {
        this.id = id;
        this.newEntity = true;
    }

    /** Registra un cambio aceptado por el servidor. */
    public void touch(Instant now, Long clientUpdatedAtMillis) {
        if (createdAt == null) {
            createdAt = now;
        }
        updatedAt = now;
        version = version + 1;
        clientUpdatedAt = clientUpdatedAtMillis != null ? Instant.ofEpochMilli(clientUpdatedAtMillis) : now;
    }

    @PostLoad
    @PostPersist
    void markNotNew() {
        this.newEntity = false;
    }

    @Override
    public UUID getId() {
        return id;
    }

    @Override
    public boolean isNew() {
        return newEntity;
    }

    public long getVersion() {
        return version;
    }

    public boolean isDeleted() {
        return deleted;
    }

    public void setDeleted(boolean deleted) {
        this.deleted = deleted;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }

    public Instant getClientUpdatedAt() {
        return clientUpdatedAt;
    }
}
