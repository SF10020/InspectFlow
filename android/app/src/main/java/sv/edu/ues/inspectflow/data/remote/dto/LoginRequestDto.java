package sv.edu.ues.inspectflow.data.remote.dto;

public class LoginRequestDto {
    public String email;
    public String password;

    public LoginRequestDto(String email, String password) {
        this.email = email;
        this.password = password;
    }
}
