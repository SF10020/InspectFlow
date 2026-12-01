package sv.edu.ues.inspectflow.api.web;

import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import sv.edu.ues.inspectflow.api.dto.IncidentDto;
import sv.edu.ues.inspectflow.api.security.AuthUser;
import sv.edu.ues.inspectflow.api.service.IncidentService;

import java.util.List;
import java.util.UUID;

@Tag(name = "Incidencias")
@RestController
@RequestMapping("/api/incidents")
public class IncidentController {

    private final IncidentService service;

    public IncidentController(IncidentService service) {
        this.service = service;
    }

    @GetMapping
    public List<IncidentDto> list(@RequestParam(required = false) Long since,
                                  @RequestParam(required = false) UUID inspectionId,
                                  @AuthenticationPrincipal AuthUser user) {
        return service.list(since, inspectionId, user);
    }

    @GetMapping("/{id}")
    public IncidentDto get(@PathVariable UUID id, @AuthenticationPrincipal AuthUser user) {
        return service.get(id, user);
    }

    @PutMapping("/{id}")
    public ResponseEntity<IncidentDto> upsert(@PathVariable UUID id, @Valid @RequestBody IncidentDto body,
                                              @AuthenticationPrincipal AuthUser user) {
        return ResponseUtil.upsert(service.upsert(id, body, user));
    }

    @DeleteMapping("/{id}")
    public IncidentDto delete(@PathVariable UUID id, @AuthenticationPrincipal AuthUser user) {
        return service.delete(id, user);
    }
}
