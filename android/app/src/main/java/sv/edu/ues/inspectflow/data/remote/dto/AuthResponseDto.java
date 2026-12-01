package sv.edu.ues.inspectflow.data.remote.dto;

public class AuthResponseDto {
    public String token;
    public Long expiresAt;
    public UserDto user;
    /** Aviso opcional para el usuario (p. ej. verificación pendiente del nuevo correo). */
    public String notice;
}
