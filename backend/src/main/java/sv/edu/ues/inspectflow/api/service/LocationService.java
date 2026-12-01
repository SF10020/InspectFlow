package sv.edu.ues.inspectflow.api.service;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import sv.edu.ues.inspectflow.api.common.ConflictException;
import sv.edu.ues.inspectflow.api.common.NotFoundException;
import sv.edu.ues.inspectflow.api.common.SyncPolicy;
import sv.edu.ues.inspectflow.api.common.Texts;
import sv.edu.ues.inspectflow.api.common.Times;
import sv.edu.ues.inspectflow.api.domain.Location;
import sv.edu.ues.inspectflow.api.dto.LocationDto;
import sv.edu.ues.inspectflow.api.dto.Mappers;
import sv.edu.ues.inspectflow.api.dto.UpsertResult;
import sv.edu.ues.inspectflow.api.repository.LocationRepository;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

@Service
public class LocationService {

    private final LocationRepository repo;

    public LocationService(LocationRepository repo) {
        this.repo = repo;
    }

    @Transactional(readOnly = true)
    public List<LocationDto> list(Long since) {
        return repo.findByUpdatedAtGreaterThanEqualOrderByUpdatedAtAsc(Times.since(since)).stream()
                .map(Mappers::toDto).toList();
    }

    @Transactional(readOnly = true)
    public LocationDto get(UUID id) {
        return Mappers.toDto(find(id));
    }

    @Transactional
    public UpsertResult<LocationDto> upsert(UUID id, LocationDto in) {
        Location current = repo.findById(id).orElse(null);
        SyncPolicy.Decision decision = SyncPolicy.decide(current, in.version(), in.clientUpdatedAt());
        if (decision == SyncPolicy.Decision.SERVER_WINS) {
            throw new ConflictException("La ubicación fue modificada en el servidor", Mappers.toDto(current));
        }
        Location e = current != null ? current : new Location(id);
        e.setName(in.name().trim());
        e.setAddress(Texts.trimToNull(in.address()));
        e.setDescription(Texts.trimToNull(in.description()));
        e.touch(Instant.now(), in.clientUpdatedAt());
        repo.save(e);
        return new UpsertResult<>(Mappers.toDto(e), current == null);
    }

    /** Borrado lógico: las inspecciones históricas conservan la referencia. */
    @Transactional
    public LocationDto delete(UUID id) {
        Location e = find(id);
        if (!e.isDeleted()) {
            e.setDeleted(true);
            e.touch(Instant.now(), null);
        }
        return Mappers.toDto(e);
    }

    private Location find(UUID id) {
        return repo.findById(id).orElseThrow(() -> new NotFoundException("Ubicación no encontrada"));
    }
}
