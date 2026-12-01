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
import sv.edu.ues.inspectflow.api.dto.InspectionDto;
import sv.edu.ues.inspectflow.api.security.AuthUser;
import sv.edu.ues.inspectflow.api.service.InspectionService;

import java.util.List;
import java.util.UUID;

@Tag(name = "Inspecciones")
@RestController
@RequestMapping("/api/inspections")
public class InspectionController {

    private final InspectionService service;

    public InspectionController(InspectionService service) {
        this.service = service;
    }

    @GetMapping
    public List<InspectionDto> list(@RequestParam(required = false) Long since,
                                    @AuthenticationPrincipal AuthUser user) {
        return service.list(since, user);
    }

    @GetMapping("/{id}")
    public InspectionDto get(@PathVariable UUID id, @AuthenticationPrincipal AuthUser user) {
        return service.get(id, user);
    }

    /**
     * Crea o actualiza (idempotente) una inspección con sus respuestas.
     * 201 = creada, 200 = actualizada, 409 = conflicto (el cuerpo incluye la versión del servidor).
     */
    @PutMapping("/{id}")
    public ResponseEntity<InspectionDto> upsert(@PathVariable UUID id, @Valid @RequestBody InspectionDto body,
                                                @AuthenticationPrincipal AuthUser user) {
        return ResponseUtil.upsert(service.upsert(id, body, user));
    }

    @DeleteMapping("/{id}")
    public InspectionDto delete(@PathVariable UUID id, @AuthenticationPrincipal AuthUser user) {
        return service.delete(id, user);
    }
}
