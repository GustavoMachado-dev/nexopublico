package br.dev.gfmachado.nexopublico.compatibility;

import br.dev.gfmachado.nexopublico.IntegracaoTest;
import br.dev.gfmachado.nexopublico.core.model.FinalidadeCodigo;
import br.dev.gfmachado.nexopublico.core.model.FrequenciaAlertas;
import br.dev.gfmachado.nexopublico.core.model.PerfilUso;
import br.dev.gfmachado.nexopublico.core.model.PerfilUsuario;
import br.dev.gfmachado.nexopublico.core.model.Seguimento;
import br.dev.gfmachado.nexopublico.core.model.TipoSeguimento;
import br.dev.gfmachado.nexopublico.core.port.conta.CodigoPorta;
import br.dev.gfmachado.nexopublico.core.port.conta.SeguimentoPorta;
import br.dev.gfmachado.nexopublico.core.port.conta.UsuarioPorta;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Literal legacy rows exercise real adapters against the Flyway-created schema.
 * SQL fixtures deliberately do not derive their stored codes from Java enums.
 * Each test rolls back its private account and related rows; shared seeds remain unchanged.
 */
@Transactional
class PersistedCodeCompatibilityTest extends IntegracaoTest {

    private static final OffsetDateTime REFERENCE_TIME = OffsetDateTime.parse("2026-11-15T00:00:00Z");

    @Autowired private UsuarioPorta users;
    @Autowired private SeguimentoPorta subscriptions;
    @Autowired private CodigoPorta verificationCodes;

    @Test
    void readsLegacyProfileAndWritesTheExistingPortugueseCode() {
        long userId = insertLegacyUser();

        var legacyUser = users.porId(userId).orElseThrow().usuario();
        assertThat(legacyUser.perfil().perfil()).isEqualTo(PerfilUso.PESQUISADOR);
        assertThat(legacyUser.perfil().uf()).isEqualTo("SP");

        users.atualizarPerfil(userId, new PerfilUsuario("Compatibility fixture", LocalDate.of(1990, 1, 1),
                "SP", PerfilUso.JORNALISTA));

        assertThat(jdbc.sql("SELECT perfil FROM conta.usuario WHERE id = :id").param("id", userId)
                .query(String.class).single()).isEqualTo("JORNALISTA");
        assertThat(users.porId(userId).orElseThrow().usuario().perfil().perfil()).isEqualTo(PerfilUso.JORNALISTA);
    }

    @Test
    void readsLegacySubscriptionTypesAndPreservesFrequencyAndTypeCodesOnWrite() {
        long userId = insertLegacyUser();
        jdbc.sql("""
                        INSERT INTO conta.seguimento (usuario_id, tipo, alvo) VALUES
                            (:user, 'DEPUTADO', '900001'),
                            (:user, 'PROPOSICAO', '900001'),
                            (:user, 'TEMA', '900001'),
                            (:user, 'PLENARIO', '')
                        """)
                .param("user", userId).update();

        assertThat(subscriptions.listar(userId)).extracting(Seguimento::tipo)
                .containsExactlyInAnyOrder(TipoSeguimento.DEPUTADO, TipoSeguimento.PROPOSICAO,
                        TipoSeguimento.TEMA, TipoSeguimento.PLENARIO);
        assertThat(subscriptions.frequencia(userId)).isEqualTo(FrequenciaAlertas.DIARIA);

        subscriptions.definirFrequencia(userId, FrequenciaAlertas.SEMANAL);
        assertThat(jdbc.sql("SELECT frequencia_alertas FROM conta.usuario WHERE id = :id").param("id", userId)
                .query(String.class).single()).isEqualTo("SEMANAL");
        assertThat(subscriptions.frequencia(userId)).isEqualTo(FrequenciaAlertas.SEMANAL);

        subscriptions.deixarDeSeguir(userId, TipoSeguimento.TEMA, "900001");
        subscriptions.seguir(userId, TipoSeguimento.TEMA, "900001");
        assertThat(jdbc.sql("SELECT tipo FROM conta.seguimento WHERE usuario_id = :id AND alvo = '900001' AND tipo = 'TEMA'")
                .param("id", userId).query(String.class).single()).isEqualTo("TEMA");
        assertThat(subscriptions.buscar(userId, TipoSeguimento.TEMA, "900001").orElseThrow().tipo())
                .isEqualTo(TipoSeguimento.TEMA);
        assertThat(subscriptions.contar(userId)).isEqualTo(4);
    }

    @Test
    void readsLegacyVerificationPurposesAndReplacesOnlyTheRequestedPurpose() {
        long userId = insertLegacyUser();
        jdbc.sql("""
                        INSERT INTO conta.codigo (usuario_id, finalidade, codigo_hash, expira_em) VALUES
                            (:user, 'RECUPERACAO', decode('01020304', 'hex'), '2026-11-16T00:00:00Z'),
                            (:user, 'TROCA_EMAIL', decode('01020304', 'hex'), '2026-11-16T00:00:00Z'),
                            (:user, 'EXCLUSAO', decode('01020304', 'hex'), '2026-11-16T00:00:00Z')
                        """)
                .param("user", userId).update();

        for (FinalidadeCodigo purpose : new FinalidadeCodigo[] {
                FinalidadeCodigo.RECUPERACAO, FinalidadeCodigo.TROCA_EMAIL, FinalidadeCodigo.EXCLUSAO}) {
            var legacyCode = verificationCodes.vigente(userId, purpose, REFERENCE_TIME).orElseThrow();
            assertThat(legacyCode.finalidade()).isEqualTo(purpose);
            assertThat(legacyCode.codigoHash()).isEqualTo(new byte[] {1, 2, 3, 4});
        }

        byte[] replacementHash = {5, 6, 7, 8};
        verificationCodes.criar(userId, FinalidadeCodigo.TROCA_EMAIL, replacementHash,
                "replacement@compatibility.invalid", REFERENCE_TIME.plusDays(1));

        assertThat(jdbc.sql("SELECT finalidade FROM conta.codigo WHERE usuario_id = :id AND dado = :email")
                .param("id", userId).param("email", "replacement@compatibility.invalid")
                .query(String.class).single()).isEqualTo("TROCA_EMAIL");
        assertThat(verificationCodes.vigente(userId, FinalidadeCodigo.TROCA_EMAIL, REFERENCE_TIME)
                .orElseThrow().codigoHash()).isEqualTo(replacementHash);
        assertThat(verificationCodes.vigente(userId, FinalidadeCodigo.RECUPERACAO, REFERENCE_TIME))
                .isPresent();
        assertThat(verificationCodes.vigente(userId, FinalidadeCodigo.EXCLUSAO, REFERENCE_TIME))
                .isPresent();
        assertThat(jdbc.sql("SELECT count(*) FROM conta.codigo WHERE usuario_id = :id").param("id", userId)
                .query(Integer.class).single()).isEqualTo(3);
    }

    private long insertLegacyUser() {
        return jdbc.sql("""
                        INSERT INTO conta.usuario
                            (email, senha_hash, nome, nascimento, uf, perfil, frequencia_alertas)
                        VALUES (:email, 'non-authenticating-fixture', 'Compatibility fixture', '1990-01-01',
                                'SP', 'PESQUISADOR', 'DIARIA')
                        RETURNING id
                        """)
                .param("email", "persisted-codes-" + UUID.randomUUID() + "@compatibility.invalid")
                .query(Long.class).single();
    }
}
