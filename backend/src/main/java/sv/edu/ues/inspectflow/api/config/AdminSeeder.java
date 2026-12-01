package sv.edu.ues.inspectflow.api.config;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import sv.edu.ues.inspectflow.api.common.Texts;
import sv.edu.ues.inspectflow.api.domain.Role;
import sv.edu.ues.inspectflow.api.domain.User;
import sv.edu.ues.inspectflow.api.repository.UserRepository;

/**
 * Crea el primer administrador a partir de ADMIN_EMAIL / ADMIN_PASSWORD.
 * Las credenciales nunca se escriben en el código fuente.
 */
@Component
public class AdminSeeder implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(AdminSeeder.class);

    private final UserRepository users;
    private final PasswordEncoder encoder;
    private final String email;
    private final String password;
    private final String fullName;

    public AdminSeeder(UserRepository users, PasswordEncoder encoder,
                       @Value("${app.admin.email:}") String email,
                       @Value("${app.admin.password:}") String password,
                       @Value("${app.admin.full-name:Administrador InspectFlow}") String fullName) {
        this.users = users;
        this.encoder = encoder;
        this.email = email;
        this.password = password;
        this.fullName = fullName;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        if (users.existsByRole(Role.ADMIN)) {
            return;
        }
        if (email == null || email.isBlank() || password == null || password.length() < 8) {
            log.warn("No existe un usuario ADMIN. Defina ADMIN_EMAIL y ADMIN_PASSWORD (mín. 8 caracteres) para crearlo.");
            return;
        }
        String normalized = Texts.normalizeEmail(email);
        User existing = users.findByEmailIgnoreCase(normalized).orElse(null);
        if (existing != null) {
            existing.setRole(Role.ADMIN);
            existing.touch();
            log.info("El usuario {} fue promovido a ADMIN", normalized);
            return;
        }
        users.save(User.create(fullName, normalized, encoder.encode(password), Role.ADMIN));
        log.info("Usuario ADMIN inicial creado: {}", normalized);
    }
}
