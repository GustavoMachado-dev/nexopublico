package br.dev.gfmachado.nexopublico.core.port.conta;

import br.dev.gfmachado.nexopublico.core.model.PerfilUsuario;
import br.dev.gfmachado.nexopublico.core.model.Usuario;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;

/** Contas de usuário (conta.usuario). */
public interface UsuarioPorta {

    /** Usuário e o hash da senha, para conferir a entrada. */
    record ComSenha(Usuario usuario, String senhaHash) {}

    Optional<ComSenha> porEmail(String chaveEmail);

    Optional<ComSenha> porId(long id);

    /** Cria a conta; vazio se o e-mail já tem conta (corrida entre dois cadastros). */
    Optional<Long> criar(String email, String senhaHash, PerfilUsuario perfil);

    void atualizarPerfil(long id, PerfilUsuario perfil);

    void registrarEntrada(long id);

    void trocarSenha(long id, String senhaHash);

    /** Troca o e-mail; false se o novo já tem conta. */
    boolean trocarEmail(long id, String email);

    /** Apaga a conta e, em cascata, sessões, códigos e tentativas. */
    void excluir(long id);

    /** Contas sem entrada desde {@code limite} e ainda sem aviso de inatividade. */
    List<Usuario> semAvisoEInativasDesde(OffsetDateTime limite);

    void marcarAvisoInatividade(long id);

    /** Apaga as contas avisadas antes de {@code avisoAntesDe} que não entraram depois do aviso; devolve quantas. */
    int excluirInativasAvisadasAntesDe(OffsetDateTime avisoAntesDe);
}
