package com.vulnfollowup.security;

import java.io.IOException;
import java.util.List;

import org.springframework.http.HttpHeaders;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.authentication.WebAuthenticationDetailsSource;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import com.vulnfollowup.model.User;
import com.vulnfollowup.repository.UserRepository;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

/**
 * Filtro stateless de Spring Security que extrae el token Bearer JWT de la cabecera
 * {@code Authorization}, verifica su firma, expiración y existencia/estado activo del
 * usuario en la base de datos antes de poblar el {@link SecurityContextHolder}.
 *
 * <p>Si el usuario asociado al token no existe o está desactivado, limpia el contexto
 * de seguridad y delega la respuesta {@code 401 Unauthorized} al punto de entrada configurado.</p>
 */
@Component
public class JwtAuthenticationFilter extends OncePerRequestFilter {

    private static final String BEARER_PREFIX = "Bearer ";

    private final JwtTokenService jwtTokenService;
    private final UserRepository userRepository;

    public JwtAuthenticationFilter(JwtTokenService jwtTokenService, UserRepository userRepository) {
        this.jwtTokenService = jwtTokenService;
        this.userRepository = userRepository;
    }

    @Override
    protected void doFilterInternal(
            HttpServletRequest request,
            HttpServletResponse response,
            FilterChain filterChain
    ) throws ServletException, IOException {
        String authHeader = request.getHeader(HttpHeaders.AUTHORIZATION);
        if (authHeader != null && authHeader.startsWith(BEARER_PREFIX)) {
            String token = authHeader.substring(BEARER_PREFIX.length()).trim();
            try {
                JwtTokenService.JwtClaims claims = jwtTokenService.validateAndParseClaims(token);
                User principal = userRepository.findByUsername(claims.username())
                        .orElseThrow(() -> new IllegalArgumentException(
                                "Usuario asociado al token JWT no encontrado o revocado"));

                if (!principal.isActive()) {
                    throw new IllegalArgumentException("La cuenta de usuario está desactivada");
                }

                List<SimpleGrantedAuthority> authorities = List.of(
                        new SimpleGrantedAuthority("ROLE_" + principal.getRole().name())
                );
                UsernamePasswordAuthenticationToken authentication =
                        new UsernamePasswordAuthenticationToken(principal, null, authorities);
                authentication.setDetails(new WebAuthenticationDetailsSource().buildDetails(request));
                SecurityContextHolder.getContext().setAuthentication(authentication);
            } catch (RuntimeException ex) {
                SecurityContextHolder.clearContext();
                request.setAttribute("jwt_error", ex.getMessage());
            }
        }

        filterChain.doFilter(request, response);
    }
}
