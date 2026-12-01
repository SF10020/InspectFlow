package sv.edu.ues.inspectflow.data.remote.dto;

public class UpdateProfileRequestDto {
    public String fullName;
    public String email;
    /** Solo se envía si se cambia la contraseña (Gson omite los null). */
    public String currentPassword;
    public String newPassword;
}
