package br.dev.gfmachado.nexopublico.core.port.account;

import br.dev.gfmachado.nexopublico.core.model.AlertFrequency;
import br.dev.gfmachado.nexopublico.core.model.Follow;
import br.dev.gfmachado.nexopublico.core.model.FollowTargetType;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;

/** Itens seguidos pelas contas e a frequência dos alertas (conta.seguimento, conta.usuario). */
public interface FollowPort {

    /** Conta que recebe alertas: id, e-mail e a última verificação. */
    record Recipient(long usuarioId, String email, AlertFrequency frequencia, OffsetDateTime verificadoEm) {}

    /** Se o alvo existe na base (deputado, proposição ou tema pelo id da Câmara; Plenário sempre). */
    boolean alvoExiste(FollowTargetType tipo, String alvo);

    /**
     * Passa a seguir, com as marcas no máximo atual (só o que aparecer depois vira alerta). Seguir de novo o mesmo
     * item não muda nada.
     */
    void seguir(long usuarioId, FollowTargetType tipo, String alvo);

    void deixarDeSeguir(long usuarioId, FollowTargetType tipo, String alvo);

    int contar(long usuarioId);

    /** Itens seguidos, com o nome para exibir, do mais recente para o mais antigo. */
    List<Follow> listar(long usuarioId);

    Optional<Follow> buscar(long usuarioId, FollowTargetType tipo, String alvo);

    AlertFrequency frequencia(long usuarioId);

    void definirFrequencia(long usuarioId, AlertFrequency frequencia);

    /** Contas com frequência diferente de NENHUMA e pelo menos um item seguido. */
    List<Recipient> destinatarios();

    /** Avança as marcas do item até o que foi enviado. */
    void avancar(long usuarioId, FollowTargetType tipo, String alvo, int marcaVotacao, int marcaProposicao, int marcaTramitacao);

    void marcarVerificacao(long usuarioId);
}
