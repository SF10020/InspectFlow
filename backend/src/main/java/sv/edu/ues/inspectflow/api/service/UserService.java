package sv.edu.ues.inspectflow.api.service;

import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import sv.edu.ues.inspectflow.api.common.BusinessException;
import sv.edu.ues.inspectflow.api.common.NotFoundException;
import sv.edu.ues.inspectflow.api.common.Texts;
import sv.edu.ues.inspectflow.api.common.Times;
import sv.edu.ues.inspectflow.api.domain.Role;
import sv.edu.ues.inspectflow.api.domain.User;
import sv.edu.ues.inspectflow.api.dto.AdminUserUpdateRequest;
import sv.edu.ues.inspectflow.api.dto.AuthResponse;
import sv.edu.ues.inspectflow.api.dto.Mappers;
import sv.edu.ues.inspectflow.api.dto.UpdateProfileRequest;
import sv.edu.ues.inspectflow.api.dto.UserDto;
import sv.edu.ues.inspectflow.api.repository.UserRepository;
import sv.edu.ues.inspectflow.api.security.AuthUser;

import java.util.List;
import java.util.UUID;

@Service
public class UserService {

    private final UserRepository users;
    private final PasswordEncoder encoder;
    private final AuthService authService;

    public UserService(UserRepository users, PasswordEncoder encoder, AuthService authService) {
        this.users = users;
        this.encoder = encoder;
        this.authService = authService;
    }

    @Transactional(readOnly = true)
    public List<UserDto> list(Long since) {
        return users.findByUpdatedAtGreaterThanEqualOrderByUpdatedAtAsc(Times.since(since)).stream()
                .map(Mappers::toDto)
                .toList();
    }

    @Transactional(readOnly = true)
    public UserDto me(AuthUser auth) {
        return Mappers.toDto(find(auth.id()));
    }

    /** Edición del perfil propio (nombre, correo y opcionalmente contraseña). */
    @Transactional
    public AuthResponse updateMe(AuthUser auth, UpdateProfileRequest req) {
        User user = find(auth.id());
        String email = Texts.normalizeEmail(req.email());
        if (!email.equalsIgnoreCase(user.getEmail()) && users.existsByEmailIgnoreCase(email)) {
            throw new BusinessException("Ya existe una cuenta registrada con ese correo");
        }
        String newPassword = Texts.trimToNull(req.newPassword());
        if (newPassword != null) {
            if (req.currentPassword() == null || !encoder.matches(req.currentPassword(), user.getPasswordHash())) {
                throw new BusinessException("La contraseña actual no es correcta");
            }
            user.setPasswordHash(encoder.encode(newPassword));
        }
        user.setFullName(req.fullName().trim());
        user.setEmail(email);
        user.touch();
        return authService.toResponse(user);
    }

    /** Operaciones administrativas: rol, estado y restablecimiento de contraseña. */
    @Transactional
    public UserDto adminUpdate(UUID id, AdminUserUpdateRequest req) {
        User user = find(id);
        if (req.role() != null) {
            user.setRole(Texts.parseEnum(Role.class, req.role(), "role"));
        }
        if (req.active() != null) {
            user.setActive(req.active());
        }
        String newPassword = Texts.trimToNull(req.newPassword());
        if (newPassword != null) {
            user.setPasswordHash(encoder.encode(newPassword));
        }
        user.touch();
        return Mappers.toDto(user);
    }

    private User find(UUID id) {
        return users.findById(id).orElseThrow(() -> new NotFoundException("Usuario no encontrado"));
    }
}
