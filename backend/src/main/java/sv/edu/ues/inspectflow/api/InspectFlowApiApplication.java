package sv.edu.ues.inspectflow.api;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.autoconfigure.security.servlet.UserDetailsServiceAutoConfiguration;

/**
 * Punto de entrada de la API REST de InspectFlow.
 * Se excluye el UserDetailsService por defecto porque la autenticación es 100% JWT.
 */
@SpringBootApplication(exclude = UserDetailsServiceAutoConfiguration.class)
public class InspectFlowApiApplication {

    public static void main(String[] args) {
        SpringApplication.run(InspectFlowApiApplication.class, args);
    }
}
