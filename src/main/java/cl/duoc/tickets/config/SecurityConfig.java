package cl.duoc.tickets.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationConverter;
import org.springframework.security.oauth2.server.resource.authentication.JwtGrantedAuthoritiesConverter;
import org.springframework.security.web.SecurityFilterChain;

/**
 * Todas las peticiones deben traer un token JWT válido emitido por Azure AD
 * (firma, expiración, issuer y audiencia). Sin token -> 401.
 *
 * Además se revisan los 2 roles (App roles de Azure, claim "roles" del token):
 *   - Tickets.Descarga : solo puede usar GET /api/tickets/descargar
 *   - Tickets.Admin    : puede usar todos los demás endpoints
 * Token válido pero sin el rol correcto -> 403.
 */
@Configuration
@EnableWebSecurity
public class SecurityConfig {

    public static final String ROL_ADMIN = "Tickets.Admin";
    public static final String ROL_DESCARGA = "Tickets.Descarga";

    @Bean
    public SecurityFilterChain filterChain(HttpSecurity http) throws Exception {
        http
            .csrf(csrf -> csrf.disable())
            .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
            .authorizeHttpRequests(auth -> auth
                    .requestMatchers(HttpMethod.GET, "/api/tickets/descargar").hasRole(ROL_DESCARGA)
                    .anyRequest().hasRole(ROL_ADMIN))
            .oauth2ResourceServer(oauth2 -> oauth2
                    .jwt(jwt -> jwt.jwtAuthenticationConverter(rolesDeAzure())));
        return http.build();
    }

    /** Convierte el claim "roles" del token en ROLE_Tickets.Admin / ROLE_Tickets.Descarga. */
    private JwtAuthenticationConverter rolesDeAzure() {
        JwtGrantedAuthoritiesConverter roles = new JwtGrantedAuthoritiesConverter();
        roles.setAuthoritiesClaimName("roles");
        roles.setAuthorityPrefix("ROLE_");
        JwtAuthenticationConverter converter = new JwtAuthenticationConverter();
        converter.setJwtGrantedAuthoritiesConverter(roles);
        return converter;
    }
}
