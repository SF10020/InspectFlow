package sv.edu.ues.inspectflow.api.service;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import sv.edu.ues.inspectflow.api.common.BusinessException;
import sv.edu.ues.inspectflow.api.common.ForbiddenException;
import sv.edu.ues.inspectflow.api.common.Texts;
import sv.edu.ues.inspectflow.api.domain.Role;
import sv.edu.ues.inspectflow.api.domain.User;
import sv.edu.ues.inspectflow.api.dto.AuthResponse;
import sv.edu.ues.inspectflow.api.dto.LoginRequest;
import sv.edu.ues.inspectflow.api.dto.Mappers;
import sv.edu.ues.inspectflow.api.dto.RegisterRequest;
import sv.edu.ues.inspectflow.api.repository.UserRepository;
import sv.edu.ues.inspectflow.api.security.JwtService;

@Service
public class AuthService {

    private final UserRepository users;
    private final PasswordEncoder encoder;
    private final JwtService jwt;
    private final boolean registrationEnabled;

    public AuthService(UserRepository users, PasswordEncoder encoder, JwtService jwt,
                       @Value("${app.registration.enabled:true}") boolean registrationEnabled) {
        this.users = users;
        this.encoder = encoder;
        this.jwt = jwt;
        this.registrationEnabled = registrationEnabled;
    }

    @Transactional
    public AuthResponse register(RegisterRequest req) {
        if (!registrationEnabled) {
            throw new ForbiddenException("El registro de cuentas está deshabilitado. Solicite acceso al administrador.");
        }
        String email = Texts.normalizeEmail(req.email());
        if (users.existsByEmailIgnoreCase(email)) {
            throw new BusinessException("Ya existe una cuenta registrada con ese correo");
        }
        User user = User.create(req.fullName().trim(), email, encoder.encode(req.password()), Role.INSPECTOR);
        users.save(user);
        return toResponse(user);
    }

    @Transactional(readOnly = true)
    public AuthResponse login(LoginRequest req) {
        String email = Texts.normalizeEmail(req.email());
        User user = users.findByEmailIgnoreCase(email)
                .filter(u -> encoder.matches(req.password(), u.getPasswordHash()))
                .orElseThrow(() -> new BadCredentialsException("Correo o contraseña incorrectos. Inténtalo de nuevo."));
        if (!user.isActive()) {
            throw new ForbiddenException("La cuenta está desactivada. Contacte al administrador.");
        }
        return toResponse(user);
    }

    AuthResponse toResponse(User user) {
        JwtService.IssuedToken token = jwt.issue(user);
        return new AuthResponse(token.token(), token.expiresAt().toEpochMilli(), Mappers.toDto(user));
    }
}
