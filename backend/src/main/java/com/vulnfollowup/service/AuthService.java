package com.vulnfollowup.service;

import java.util.Arrays;
import java.util.Optional;

import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.vulnfollowup.dto.AuthResponse;
import com.vulnfollowup.exception.BusinessRuleViolationException;
import com.vulnfollowup.exception.DuplicateResourceException;
import com.vulnfollowup.exception.ForbiddenOperationException;
import com.vulnfollowup.exception.InvalidCredentialsException;
import com.vulnfollowup.model.User;
import com.vulnfollowup.model.enums.UserRole;
import com.vulnfollowup.repository.UserRepository;

/**
 * Servicio de autenticación y control de acceso basado en roles (RBAC: ADMIN, ANALYST, VIEWER).
 * Gestiona el registro con hash BCrypt (coste 12 + sal aleatoria) y la verificación en tiempo
 * constante mitigando ataques de enumeración de usuarios por timing.
 */
@Service
@Transactional
public class AuthService {

    /** Mensaje genérico de login fallido: no revela si falla el usuario, la contraseña o el estado activo. */
    public static final String INVALID_CREDENTIALS = "Credenciales inválidas";

    /**
     * Hash BCrypt de coste 12 de relleno empleado cuando el usuario no existe para igualar el coste
     * computacional y mitigar ataques de enumeración de usuarios por timing side-channel.
     */
    private static final String DUMMY_BCRYPT_HASH =
            "$2a$12$R9h/cIPz0gi.URNNX3kh2OPST9/PgBkqquzi.Ss7KIUgO2t0jWMUW";

    static final int MAX_USERNAME_LENGTH = 50;
    static final int MAX_EMAIL_LENGTH = 120;
    static final int MAX_FULL_NAME_LENGTH = 100;
    static final int MIN_PASSWORD_LENGTH = 8;

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;

    public AuthService(UserRepository userRepository, PasswordEncoder passwordEncoder) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
    }

    public User registerUser(String username, String email, String fullName, String rawPassword, String role) {
        String cleanUsername = requireText("username", username, MAX_USERNAME_LENGTH);
        String cleanEmail = requireText("email", email, MAX_EMAIL_LENGTH);
        String cleanFullName = requireText("fullName", fullName, MAX_FULL_NAME_LENGTH);

        if (rawPassword == null || rawPassword.isBlank()) {
            throw new BusinessRuleViolationException("El campo password es obligatorio");
        }
        if (rawPassword.length() < MIN_PASSWORD_LENGTH) {
            throw new BusinessRuleViolationException(
                    "El campo password debe tener al menos " + MIN_PASSWORD_LENGTH + " caracteres");
        }

        UserRole parsedRole = parseRole(role);

        if (userRepository.existsByUsername(cleanUsername)) {
            throw new DuplicateResourceException("El nombre de usuario ya está registrado: " + cleanUsername);
        }
        if (userRepository.existsByEmail(cleanEmail)) {
            throw new DuplicateResourceException("El email ya está registrado: " + cleanEmail);
        }

        String hashedPassword = passwordEncoder.encode(rawPassword);
        User newUser = new User(cleanUsername, cleanEmail, cleanFullName, hashedPassword, parsedRole);
        newUser.setActive(true);
        return userRepository.save(newUser);
    }

    public User registerUser(String username, String email, String fullName, String rawPassword, UserRole role) {
        return registerUser(username, email, fullName, rawPassword, role == null ? null : role.getDbValue());
    }

    @Transactional(readOnly = true)
    public AuthResponse login(String username, String rawPassword) {
        if (username == null || username.isBlank() || rawPassword == null) {
            throw new InvalidCredentialsException(INVALID_CREDENTIALS);
        }

        Optional<User> userOpt = userRepository.findByUsername(username.trim());
        if (userOpt.isEmpty()) {
            // Igualar tiempo de respuesta (BCrypt coste 12) para evitar enumeración de usuarios
            passwordEncoder.matches(rawPassword, DUMMY_BCRYPT_HASH);
            throw new InvalidCredentialsException(INVALID_CREDENTIALS);
        }

        User user = userOpt.get();
        boolean passwordMatches = passwordEncoder.matches(rawPassword, user.getPasswordHash());
        if (!passwordMatches || !user.isActive()) {
            throw new InvalidCredentialsException(INVALID_CREDENTIALS);
        }

        return new AuthResponse(user.getId(), user.getUsername(), user.getRole(), true);
    }

    public void validateRole(User user, UserRole... allowedRoles) {
        if (user == null || user.getRole() == null) {
            throw new ForbiddenOperationException("Acceso denegado: se requiere un usuario autenticado");
        }
        boolean authorized = Arrays.asList(allowedRoles).contains(user.getRole());
        if (!authorized) {
            throw new ForbiddenOperationException(
                    "Acceso denegado: el rol " + user.getRole() + " no tiene permisos. Se requiere: "
                            + Arrays.toString(allowedRoles)
            );
        }
    }

    private static String requireText(String field, String value, int maxLength) {
        if (value == null || value.isBlank()) {
            throw new BusinessRuleViolationException("El campo " + field + " es obligatorio");
        }
        String trimmed = value.trim();
        if (trimmed.length() > maxLength) {
            throw new BusinessRuleViolationException("El campo " + field + " supera " + maxLength + " caracteres");
        }
        return trimmed;
    }

    private static UserRole parseRole(String role) {
        if (role == null || role.isBlank()) {
            throw new BusinessRuleViolationException("El campo role es obligatorio");
        }
        try {
            return UserRole.fromDbValue(role.trim());
        } catch (IllegalArgumentException e) {
            throw new BusinessRuleViolationException("Rol no válido: " + role.trim());
        }
    }
}
