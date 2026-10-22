package br.dev.gfmachado.nexopublico.application.usecases.cases.alertas;

import br.dev.gfmachado.nexopublico.application.usecases.contracts.Usecase;
import br.dev.gfmachado.nexopublico.core.exception.DadoInvalidoException;
import br.dev.gfmachado.nexopublico.core.model.FrequenciaAlertas;
import br.dev.gfmachado.nexopublico.core.model.ParametrosConta;
import br.dev.gfmachado.nexopublico.core.port.conta.SeguimentoPorta;
import br.dev.gfmachado.nexopublico.core.rule.TokenDescadastro;
import org.springframework.stereotype.Component;

/**
 * Descadastro de um clique, pelo link do e-mail (sem sessão): desliga os alertas da conta. Os itens seguidos
 * continuam na conta, e a pessoa pode religar os alertas em Minha conta.
 */
@Component
public class DescadastrarUsecase implements Usecase<DescadastrarUsecase.Pedido, Void> {

    public record Pedido(long usuarioId, String token) {}

    private final SeguimentoPorta seguimentos;
    private final ParametrosConta parametros;

    public DescadastrarUsecase(SeguimentoPorta seguimentos, ParametrosConta parametros) {
        this.seguimentos = seguimentos;
        this.parametros = parametros;
    }

    @Override
    public Void executar(Pedido p) {
        if (!TokenDescadastro.confere(parametros.segredoCodigos(), p.usuarioId(), p.token())) {
            throw new DadoInvalidoException("token", "Link inválido.");
        }
        seguimentos.definirFrequencia(p.usuarioId(), FrequenciaAlertas.NENHUMA);
        return null;
    }
}
