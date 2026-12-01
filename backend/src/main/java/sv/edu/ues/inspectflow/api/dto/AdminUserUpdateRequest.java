package sv.edu.ues.inspectflow.api.dto;

import jakarta.validation.constraints.Size;

/** Cambios que solo un ADMIN puede realizar sobre otra cuenta. */
public record AdminUserUpdateRequest(
        String role,
        Boolean active,
        @Size(min = 8, max = 72, message = "La contraseña debe tener entre 8 y 72 caracteres")
        String newPassword) {
}
