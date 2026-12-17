package br.dev.gfmachado.nexopublico.infrastructure.security;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.provisioning.InMemoryUserDetailsManager;
import org.springframework.security.web.SecurityFilterChain;

/**
 * /api/** is public and read-only (GET), as is the OpenAPI documentation. /admin/** requires HTTP Basic with the
 * AdminProperties user; /interno/** (calls from the site's server: visit and access logging, sitemap index),
 * the InternalProperties one.
 * No session or cookies, hence no CSRF.
 */
@Configuration
@EnableConfigurationProperties({AdminProperties.class, InternalProperties.class})
public class SecurityConfig {

    @Bean
    SecurityFilterChain security(HttpSecurity http) throws Exception {
        return http
                .authorizeHttpRequests(a -> a
                        .requestMatchers(HttpMethod.GET, "/api/**").permitAll()
                        .requestMatchers(HttpMethod.HEAD, "/api/**").permitAll()
                        .requestMatchers(HttpMethod.GET, "/v3/api-docs/**", "/swagger-ui/**", "/swagger-ui.html").permitAll()
                        .requestMatchers(HttpMethod.HEAD, "/v3/api-docs/**", "/swagger-ui/**", "/swagger-ui.html").permitAll()
                        .requestMatchers("/actuator/health", "/error").permitAll()
                        .requestMatchers("/admin/**").hasRole("ADMIN")
                        .requestMatchers(HttpMethod.GET, "/interno/**").hasRole("INTERNO")
                        .requestMatchers(HttpMethod.POST, "/interno/**").hasRole("INTERNO")
                        .anyRequest().denyAll())
                // Cache-Control is decided by CacheHttpFilter, per route and per status.
                .headers(h -> h.cacheControl(c -> c.disable()))
                .httpBasic(Customizer.withDefaults())
                .csrf(c -> c.disable())
                .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .build();
    }

    /** SHA-256 instead of bcrypt: see Sha256PasswordEncoder. */
    @Bean
    PasswordEncoder passwordEncoder() {
        return new Sha256PasswordEncoder();
    }

    @Bean
    UserDetailsService users(AdminProperties admin, InternalProperties internal, PasswordEncoder encoder) {
        InMemoryUserDetailsManager users = new InMemoryUserDetailsManager();
        if (admin.password() != null && !admin.password().isBlank()) {
            users.createUser(User.withUsername(admin.user())
                    .password(encoder.encode(admin.password()))
                    .roles("ADMIN")
                    .build());
        }
        if (internal.password() != null && !internal.password().isBlank()) {
            users.createUser(User.withUsername(internal.user())
                    .password(encoder.encode(internal.password()))
                    .roles("INTERNO")
                    .build());
        }
        return users;
    }
}
