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
    record Recipient(long userId, String email, AlertFrequency frequency, OffsetDateTime checkedAt) {}

    /** Se o alvo existe na base (deputado, proposição ou tema pelo id da Câmara; Plenário sempre). */
    boolean targetExists(FollowTargetType kind, String target);

    /**
     * Passa a seguir, com as marcas no máximo atual (só o que aparecer depois vira alerta). Seguir de novo o mesmo
     * item não muda nada.
     */
    void follow(long userId, FollowTargetType kind, String target);

    void unfollow(long userId, FollowTargetType kind, String target);

    int count(long userId);

    /** Itens seguidos, com o nome para exibir, do mais recente para o mais antigo. */
    List<Follow> list(long userId);

    Optional<Follow> find(long userId, FollowTargetType kind, String target);

    AlertFrequency frequency(long userId);

    void setFrequency(long userId, AlertFrequency frequency);

    /** Contas com frequência diferente de NENHUMA e pelo menos um item seguido. */
    List<Recipient> recipients();

    /** Avança as marcas do item até o que foi enviado. */
    void advance(long userId, FollowTargetType kind, String target, int votingMark, int proposalMark, int proceedingMark);

    void markVerification(long userId);
}
