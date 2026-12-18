package br.dev.gfmachado.nexopublico.infrastructure.security;

import org.junit.jupiter.api.Test;
import org.springframework.security.core.userdetails.UserDetailsService;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** Users of /admin and /interno: one name cannot hold both roles. */
class SecurityConfigTest {

    private final SecurityConfig config = new SecurityConfig();

    @Test
    void sameNameForAdminAndInternalFailsAtBoot() {
        assertThatThrownBy(() -> config.users(
                new AdminProperties("operador", "senha-admin"),
                new InternalProperties("Operador", "senha-interna"),
                new Sha256PasswordEncoder()))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("NEXO_ADMIN_USER e NEXO_INTERNO_USUARIO precisam ser diferentes");
    }

    @Test
    void sameNameIsAllowedWhenOneOfThemHasNoPassword() {
        UserDetailsService users = config.users(
                new AdminProperties("operador", "senha-admin"),
                new InternalProperties("operador", ""),
                new Sha256PasswordEncoder());

        assertThat(users.loadUserByUsername("operador").getAuthorities())
                .extracting(Object::toString)
                .containsExactly("ROLE_ADMIN");
    }

    @Test
    void distinctNamesCreateBothUsers() {
        UserDetailsService users = config.users(
                new AdminProperties("admin", "senha-admin"),
                new InternalProperties("frontend", "senha-interna"),
                new Sha256PasswordEncoder());

        assertThat(users.loadUserByUsername("admin").getAuthorities())
                .extracting(Object::toString)
                .containsExactly("ROLE_ADMIN");
        assertThat(users.loadUserByUsername("frontend").getAuthorities())
                .extracting(Object::toString)
                .containsExactly("ROLE_INTERNO");
    }
}
