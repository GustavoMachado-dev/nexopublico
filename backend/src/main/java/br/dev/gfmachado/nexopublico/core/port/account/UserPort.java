package br.dev.gfmachado.nexopublico.core.port.account;

import br.dev.gfmachado.nexopublico.core.model.UserProfile;
import br.dev.gfmachado.nexopublico.core.model.User;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;

/** Contas de usuário (conta.usuario). */
public interface UserPort {

    /** Usuário e o hash da senha, para conferir a entrada. */
    record WithPassword(User usuario, String senhaHash) {}

    Optional<WithPassword> porEmail(String chaveEmail);

    Optional<WithPassword> porId(long id);

    /** Cria a conta; vazio se o e-mail já tem conta (corrida entre dois cadastros). */
    Optional<Long> criar(String email, String senhaHash, UserProfile perfil, String aceiteVersao, OffsetDateTime aceiteEm);

    void atualizarPerfil(long id, UserProfile perfil);

    /** Registra o aceite da versão {@code versao} dos termos, agora. */
    void registrarAceite(long id, String versao);

    /**
     * Contas com perfil, por grupo: {@code uf}, {@code faixa} (faixa etária em {@code hoje}: 18-24, 25-34, 35-44,
     * 45-59, 60+) ou {@code perfil}.
     */
    java.util.Map<String, Long> contarPor(String agrupamento, java.time.LocalDate hoje);

    /** Como {@link #contarPor(String, java.time.LocalDate)}, só entre as contas que usam a funcionalidade. */
    java.util.Map<String, Long> contarPor(String agrupamento, java.time.LocalDate hoje, br.dev.gfmachado.nexopublico.core.model.AccountFeatureUsage acao);

    void registrarEntrada(long id);

    void trocarSenha(long id, String senhaHash);

    /** Troca o e-mail; false se o novo já tem conta. */
    boolean trocarEmail(long id, String email);

    /** Apaga a conta e, em cascata, sessões, códigos e tentativas. */
    void excluir(long id);

    /** Contas sem entrada desde {@code limite} e ainda sem aviso de inatividade. */
    List<User> semAvisoEInativasDesde(OffsetDateTime limite);

    void marcarAvisoInatividade(long id);

    /** Apaga as contas avisadas antes de {@code avisoAntesDe} que não entraram depois do aviso; devolve quantas. */
    int excluirInativasAvisadasAntesDe(OffsetDateTime avisoAntesDe);
}
