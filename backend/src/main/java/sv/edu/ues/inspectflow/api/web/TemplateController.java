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
import sv.edu.ues.inspectflow.api.dto.QuestionDto;
import sv.edu.ues.inspectflow.api.dto.TemplateDto;
import sv.edu.ues.inspectflow.api.service.TemplateService;

import java.util.List;
import java.util.UUID;

@Tag(name = "Plantillas de inspección")
@RestController
@RequestMapping("/api/templates")
public class TemplateController {

    private final TemplateService service;

    public TemplateController(TemplateService service) {
        this.service = service;
    }

    @GetMapping
    public List<TemplateDto> list(@RequestParam(required = false) Long since) {
        return service.list(since);
    }

    @GetMapping("/{id}")
    public TemplateDto get(@PathVariable UUID id) {
        return service.get(id);
    }

    /** Preguntas (puntos de control) de la plantilla. */
    @GetMapping("/{id}/questions")
    public List<QuestionDto> questions(@PathVariable UUID id) {
        return service.get(id).questions();
    }

    @PreAuthorize("hasRole('ADMIN')")
    @PutMapping("/{id}")
    public ResponseEntity<TemplateDto> upsert(@PathVariable UUID id, @Valid @RequestBody TemplateDto body) {
        return ResponseUtil.upsert(service.upsert(id, body));
    }

    @PreAuthorize("hasRole('ADMIN')")
    @DeleteMapping("/{id}")
    public TemplateDto delete(@PathVariable UUID id) {
        return service.delete(id);
    }
}
