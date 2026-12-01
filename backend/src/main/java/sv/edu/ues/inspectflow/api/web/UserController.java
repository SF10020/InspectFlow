package sv.edu.ues.inspectflow.api.web;

import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import sv.edu.ues.inspectflow.api.dto.AdminUserUpdateRequest;
import sv.edu.ues.inspectflow.api.dto.AuthResponse;
import sv.edu.ues.inspectflow.api.dto.UpdateProfileRequest;
import sv.edu.ues.inspectflow.api.dto.UserDto;
import sv.edu.ues.inspectflow.api.security.AuthUser;
import sv.edu.ues.inspectflow.api.service.UserService;

import java.util.List;
import java.util.UUID;

@Tag(name = "Usuarios")
@RestController
@RequestMapping("/api/users")
public class UserController {

    private final UserService service;

    public UserController(UserService service) {
        this.service = service;
    }

    /** Catálogo de usuarios (para asignar inspectores). Soporta sincronización incremental. */
    @GetMapping
    public List<UserDto> list(@RequestParam(required = false) Long since) {
        return service.list(since);
    }

    @PutMapping("/me")
    public AuthResponse updateMe(@AuthenticationPrincipal AuthUser user, @Valid @RequestBody UpdateProfileRequest req) {
        return service.updateMe(user, req);
    }

    @PreAuthorize("hasRole('ADMIN')")
    @PutMapping("/{id}")
    public UserDto adminUpdate(@PathVariable UUID id, @Valid @RequestBody AdminUserUpdateRequest req) {
        return service.adminUpdate(id, req);
    }
}
