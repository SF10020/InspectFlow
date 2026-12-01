package sv.edu.ues.inspectflow.api.web;

import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;
import sv.edu.ues.inspectflow.api.dto.HealthDto;
import sv.edu.ues.inspectflow.api.repository.CategoryRepository;

/** Verificación de disponibilidad (la app la usa para detectar conectividad con el servidor). */
@Tag(name = "Salud")
@RestController
public class HealthController {

    private final CategoryRepository categories;

    public HealthController(CategoryRepository categories) {
        this.categories = categories;
    }

    @GetMapping("/api/health")
    public HealthDto health() {
        String db;
        try {
            categories.count();
            db = "UP";
        } catch (RuntimeException ex) {
            db = "DOWN";
        }
        return new HealthDto("UP", db, System.currentTimeMillis(), "1.0.0");
    }
}
