package br.dev.gfmachado.nexopublico.infrastructure.seguranca;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.crypto.factory.PasswordEncoderFactories;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.provisioning.InMemoryUserDetailsManager;
import org.springframework.security.web.SecurityFilterChain;

/**
 * /api/** é público e só leitura (GET), assim como a documentação OpenAPI. /admin/** exige HTTP Basic com o
 * usuário de AdminProperties; /interno/** (chamadas do servidor do site: registro de visitas e acessos, índice
 * do sitemap), o de InternalProperties.
 * Sem sessão nem cookies, por isso sem CSRF.
 */
@Configuration
@EnableConfigurationProperties({AdminProperties.class, InternalProperties.class})
public class SecurityConfig {

    @Bean
    SecurityFilterChain seguranca(HttpSecurity http) throws Exception {
        return http
                .authorizeHttpRequests(a -> a
                        .requestMatchers(HttpMethod.GET, "/api/**").permitAll()
                        .requestMatchers(HttpMethod.GET, "/v3/api-docs/**", "/swagger-ui/**", "/swagger-ui.html").permitAll()
                        .requestMatchers("/actuator/health", "/error").permitAll()
                        .requestMatchers("/admin/**").hasRole("ADMIN")
                        .requestMatchers(HttpMethod.GET, "/interno/**").hasRole("INTERNO")
                        .requestMatchers(HttpMethod.POST, "/interno/**").hasRole("INTERNO")
                        .anyRequest().denyAll())
                // Cache-Control é decidido por CacheHttpFilter, por rota e por status.
                .headers(h -> h.cacheControl(c -> c.disable()))
                .httpBasic(Customizer.withDefaults())
                .csrf(c -> c.disable())
                .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .build();
    }

    @Bean
    PasswordEncoder passwordEncoder() {
        return PasswordEncoderFactories.createDelegatingPasswordEncoder();
    }

    @Bean
    UserDetailsService usuarios(AdminProperties admin, InternalProperties interno, PasswordEncoder encoder) {
        InMemoryUserDetailsManager usuarios = new InMemoryUserDetailsManager();
        if (admin.senha() != null && !admin.senha().isBlank()) {
            usuarios.createUser(User.withUsername(admin.usuario())
                    .password(encoder.encode(admin.senha()))
                    .roles("ADMIN")
                    .build());
        }
        if (interno.senha() != null && !interno.senha().isBlank()) {
            usuarios.createUser(User.withUsername(interno.usuario())
                    .password(encoder.encode(interno.senha()))
                    .roles("INTERNO")
                    .build());
        }
        return usuarios;
    }
}
