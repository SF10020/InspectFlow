package sv.edu.ues.inspectflow.api.security;

import sv.edu.ues.inspectflow.api.domain.Role;

import java.util.UUID;

/** Usuario autenticado en la petición actual (principal de Spring Security). */
public record AuthUser(UUID id, String email, Role role) {

    public boolean isAdmin() {
        return role == Role.ADMIN;
    }
}
