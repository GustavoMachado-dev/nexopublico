package br.dev.gfmachado.nexopublico.application.usecases.cases.proposicoes;

import br.dev.gfmachado.nexopublico.application.usecases.contracts.Usecase;
import br.dev.gfmachado.nexopublico.core.exception.DadoEmCargaException;
import br.dev.gfmachado.nexopublico.core.exception.LimiteExcedidoException;
import br.dev.gfmachado.nexopublico.core.exception.RecursoNaoEncontradoException;
import br.dev.gfmachado.nexopublico.core.exception.ServicoOcupadoException;
import br.dev.gfmachado.nexopublico.core.model.consulta.ProposicoesConsulta;
import br.dev.gfmachado.nexopublico.core.port.FilaSobDemandaPorta;
import br.dev.gfmachado.nexopublico.core.port.consulta.ConsultaProposicoesPorta;
import org.springframework.stereotype.Component;

/**
 * Detalhe da proposição: autores, temas, tramitação completa e votações.
 *
 * Proposições sem movimentação nos anos carregados não estão no banco. Nesse caso o pedido entra na fila
 * sob demanda e a resposta é "em carga" (202); se a busca já falhou nas últimas 24 h, "não encontrado".
 *
 * Tetos da fila: {@value #MAXIMO_PENDENTES} pedidos esperando no total (acima, 503) e
 * {@link PedidosPorCliente#MAXIMO_POR_HORA} pedidos novos por cliente por hora (acima, 429). A cota só é conferida
 * quando o pedido seria inserido: um id que já está na fila responde "em carga", e um que falhou há pouco,
 * "não encontrado", mesmo para quem esgotou a cota. Com 5 pedidos a cada
 * 15 s, a fila cheia se esvazia em cerca de 10 minutos.
 *
 * @param cliente Chave do IP de quem pediu (ver EnderecoIp); null quando desconhecido, e então só vale o teto total.
 */
@Component
public class BuscarProposicaoUsecase implements Usecase<BuscarProposicaoUsecase.Pedido, ProposicoesConsulta.Detalhe> {

    public record Pedido(int id, String cliente) {}

    static final String RECURSO = "proposicao";
    static final int MAXIMO_PENDENTES = 200;

    private final ConsultaProposicoesPorta porta;
    private final FilaSobDemandaPorta fila;
    private final PedidosPorCliente porCliente;

    public BuscarProposicaoUsecase(ConsultaProposicoesPorta porta, FilaSobDemandaPorta fila, PedidosPorCliente porCliente) {
        this.porta = porta;
        this.fila = fila;
        this.porCliente = porCliente;
    }

    @Override
    public ProposicoesConsulta.Detalhe executar(Pedido pedido) {
        return porta.detalhe(pedido.id()).orElseThrow(() -> pedirACamara(pedido));
    }

    private RuntimeException pedirACamara(Pedido pedido) {
        boolean podePedir = porCliente.podePedir(pedido.cliente());
        return switch (fila.solicitar(RECURSO, String.valueOf(pedido.id()), MAXIMO_PENDENTES, podePedir)) {
            case FALHOU_RECENTEMENTE -> new RecursoNaoEncontradoException("proposição", pedido.id());
            case FILA_CHEIA -> new ServicoOcupadoException(
                    "Há muitas proposições sendo pedidas à Câmara agora. Tente de novo em alguns minutos.", 120);
            case ENFILEIRADO -> {
                porCliente.registrar(pedido.cliente());
                yield new DadoEmCargaException("proposição", pedido.id());
            }
            case JA_NA_FILA -> new DadoEmCargaException("proposição", pedido.id());
            case SEM_COTA -> new LimiteExcedidoException("Este endereço IP atingiu o máximo de "
                    + PedidosPorCliente.MAXIMO_POR_HORA + " proposições pedidas à Câmara por hora. Tente de novo mais tarde.", 600);
        };
    }
}
