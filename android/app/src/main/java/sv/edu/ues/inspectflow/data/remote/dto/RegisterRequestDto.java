package sv.edu.ues.inspectflow.data.remote.dto;

public class RegisterRequestDto {
    public String fullName;
    public String email;
    public String password;

    public RegisterRequestDto(String fullName, String email, String password) {
        this.fullName = fullName;
        this.email = email;
        this.password = password;
    }
}
