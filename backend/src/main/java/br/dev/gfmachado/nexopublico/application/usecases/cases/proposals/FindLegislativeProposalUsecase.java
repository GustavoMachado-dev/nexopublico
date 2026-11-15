package br.dev.gfmachado.nexopublico.application.usecases.cases.proposals;

import br.dev.gfmachado.nexopublico.application.usecases.contracts.Usecase;
import br.dev.gfmachado.nexopublico.core.exception.DataBeingLoadedException;
import br.dev.gfmachado.nexopublico.core.exception.LimitExceededException;
import br.dev.gfmachado.nexopublico.core.exception.ResourceNotFoundException;
import br.dev.gfmachado.nexopublico.core.exception.ServiceBusyException;
import br.dev.gfmachado.nexopublico.core.model.query.LegislativeProposalQueries;
import br.dev.gfmachado.nexopublico.core.port.OnDemandQueuePort;
import br.dev.gfmachado.nexopublico.core.port.query.LegislativeProposalQueryPort;
import org.springframework.stereotype.Component;

/**
 * Detail da proposição: autores, temas, tramitação completa e votações.
 *
 * Proposições sem movimentação nos anos carregados não estão no banco. Nesse caso o pedido entra na fila
 * sob demanda e a resposta é "em carga" (202); se a busca já falhou nas últimas 24 h, "não encontrado".
 *
 * Tetos da fila: {@value #MAXIMO_PENDENTES} pedidos esperando no total (acima, 503) e
 * {@link RequestsPerClient#MAX_PER_HOUR} pedidos novos por cliente por hora (acima, 429). A cota só é conferida
 * quando o pedido seria inserido: um id que já está na fila responde "em carga", e um que falhou há pouco,
 * "não encontrado", mesmo para quem esgotou a cota. Com 5 pedidos a cada
 * 15 s, a fila cheia se esvazia em cerca de 10 minutos.
 *
 * @param client Chave do IP de quem pediu (ver IpAddress); null quando desconhecido, e então só vale o teto total.
 */
@Component
public class FindLegislativeProposalUsecase implements Usecase<FindLegislativeProposalUsecase.Input, LegislativeProposalQueries.Detail> {

    public record Input(int id, String client) {}

    static final String RESOURCE = "proposicao";
    static final int MAX_PENDING = 200;

    private final LegislativeProposalQueryPort port;
    private final OnDemandQueuePort queue;
    private final RequestsPerClient byClient;

    public FindLegislativeProposalUsecase(LegislativeProposalQueryPort port, OnDemandQueuePort queue, RequestsPerClient byClient) {
        this.port = port;
        this.queue = queue;
        this.byClient = byClient;
    }

    @Override
    public LegislativeProposalQueries.Detail execute(Input pedido) {
        return port.detalhe(pedido.id()).orElseThrow(() -> requestFromChamber(pedido));
    }

    private RuntimeException requestFromChamber(Input pedido) {
        boolean canRequest = byClient.canRequest(pedido.client());
        return switch (queue.ask(RESOURCE, String.valueOf(pedido.id()), MAX_PENDING, canRequest)) {
            case FALHOU_RECENTEMENTE -> new ResourceNotFoundException("proposição", pedido.id());
            case FILA_CHEIA -> new ServiceBusyException(
                    "Há muitas proposições sendo pedidas à Câmara agora. Tente de novo em alguns minutos.", 120);
            case ENFILEIRADO -> {
                byClient.register(pedido.client());
                yield new DataBeingLoadedException("proposição", pedido.id());
            }
            case JA_NA_FILA -> new DataBeingLoadedException("proposição", pedido.id());
            case SEM_COTA -> new LimitExceededException("Este endereço IP atingiu o máximo de "
                    + RequestsPerClient.MAX_PER_HOUR + " proposições pedidas à Câmara por hora. Tente de novo mais tarde.", 600);
        };
    }
}
