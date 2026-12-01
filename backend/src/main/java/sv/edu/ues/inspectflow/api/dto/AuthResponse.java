package sv.edu.ues.inspectflow.api.dto;

public record AuthResponse(String token, long expiresAt, UserDto user) {
}
