package com.vulnfollowup;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.autoconfigure.security.servlet.UserDetailsServiceAutoConfiguration;

/**
 * Clase principal de arranque del backend de VulnFollowUp.
 * Excluye {@link UserDetailsServiceAutoConfiguration} porque la autenticación es 100 % stateless
 * basada en JWT Bearer y tabla {@code users} (elimina el aviso de contraseña autogenerada).
 */
@SpringBootApplication(exclude = UserDetailsServiceAutoConfiguration.class)
public class VulnFollowUpApplication {

    public static void main(String[] args) {
        SpringApplication.run(VulnFollowUpApplication.class, args);
    }
}
