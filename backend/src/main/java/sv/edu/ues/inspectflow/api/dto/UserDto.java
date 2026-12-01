package sv.edu.ues.inspectflow.api.dto;

import java.util.UUID;

public record UserDto(UUID id, String fullName, String email, String role, boolean active, Long updatedAt) {
}
