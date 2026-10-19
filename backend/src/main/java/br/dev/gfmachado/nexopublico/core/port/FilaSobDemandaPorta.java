package br.dev.gfmachado.nexopublico.core.port;

import java.util.List;

/** Fila de itens a buscar na API da Câmara porque alguém pediu (controle.fila_sob_demanda). */
public interface FilaSobDemandaPorta {

    enum Solicitacao {
        ENFILEIRADO,
        JA_NA_FILA,
        /** Falhou nas últimas 24 h (ex.: não existe na Câmara); não é enfileirado de novo. */
        FALHOU_RECENTEMENTE,
        /** Já há {@code maximoPendentes} pedidos esperando; não é enfileirado. */
        FILA_CHEIA
    }

    record Pedido(long id, String recurso, String idExterno, int tentativas) {}

    /** Enfileira o pedido, se não estiver na fila e houver menos de {@code maximoPendentes} esperando. */
    Solicitacao solicitar(String recurso, String idExterno, int maximoPendentes);

    /** Reserva até {@code limite} pedidos pendentes (marcando-os como PROCESSANDO), sem disputar com outra instância. */
    List<Pedido> reservar(int limite);

    void concluir(long pedidoId, int cargaId);

    void falhar(long pedidoId, String erro);

    /** Apaga os pedidos concluídos ou que falharam há mais de {@code dias}; devolve quantos. */
    int apagarResolvidos(int dias);
}
