package sv.edu.ues.inspectflow.api.web;

import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import sv.edu.ues.inspectflow.api.dto.LocationDto;
import sv.edu.ues.inspectflow.api.service.LocationService;

import java.util.List;
import java.util.UUID;

@Tag(name = "Ubicaciones")
@RestController
@RequestMapping("/api/locations")
public class LocationController {

    private final LocationService service;

    public LocationController(LocationService service) {
        this.service = service;
    }

    @GetMapping
    public List<LocationDto> list(@RequestParam(required = false) Long since) {
        return service.list(since);
    }

    @GetMapping("/{id}")
    public LocationDto get(@PathVariable UUID id) {
        return service.get(id);
    }

    @PreAuthorize("hasRole('ADMIN')")
    @PutMapping("/{id}")
    public ResponseEntity<LocationDto> upsert(@PathVariable UUID id, @Valid @RequestBody LocationDto body) {
        return ResponseUtil.upsert(service.upsert(id, body));
    }

    @PreAuthorize("hasRole('ADMIN')")
    @DeleteMapping("/{id}")
    public LocationDto delete(@PathVariable UUID id) {
        return service.delete(id);
    }
}
