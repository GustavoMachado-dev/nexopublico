package br.dev.gfmachado.nexopublico.core.port.conta;

import br.dev.gfmachado.nexopublico.core.model.FrequenciaAlertas;
import br.dev.gfmachado.nexopublico.core.model.Seguimento;
import br.dev.gfmachado.nexopublico.core.model.TipoSeguimento;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;

/** Itens seguidos pelas contas e a frequência dos alertas (conta.seguimento, conta.usuario). */
public interface SeguimentoPorta {

    /** Conta que recebe alertas: id, e-mail e a última verificação. */
    record Destinatario(long usuarioId, String email, FrequenciaAlertas frequencia, OffsetDateTime verificadoEm) {}

    /** Se o alvo existe na base (deputado, proposição ou tema pelo id da Câmara; Plenário sempre). */
    boolean alvoExiste(TipoSeguimento tipo, String alvo);

    /**
     * Passa a seguir, com as marcas no máximo atual (só o que aparecer depois vira alerta). Seguir de novo o mesmo
     * item não muda nada.
     */
    void seguir(long usuarioId, TipoSeguimento tipo, String alvo);

    void deixarDeSeguir(long usuarioId, TipoSeguimento tipo, String alvo);

    int contar(long usuarioId);

    /** Itens seguidos, com o nome para exibir, do mais recente para o mais antigo. */
    List<Seguimento> listar(long usuarioId);

    Optional<Seguimento> buscar(long usuarioId, TipoSeguimento tipo, String alvo);

    FrequenciaAlertas frequencia(long usuarioId);

    void definirFrequencia(long usuarioId, FrequenciaAlertas frequencia);

    /** Contas com frequência diferente de NENHUMA e pelo menos um item seguido. */
    List<Destinatario> destinatarios();

    /** Avança as marcas do item até o que foi enviado. */
    void avancar(long usuarioId, TipoSeguimento tipo, String alvo, int marcaVotacao, int marcaProposicao, int marcaTramitacao);

    void marcarVerificacao(long usuarioId);
}
