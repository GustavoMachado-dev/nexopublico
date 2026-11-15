package br.dev.gfmachado.nexopublico.core.port.conta;

import java.time.LocalDate;
import java.util.List;

/** Uso diário das chaves de API (conta.uso_chave_api): quantas requisições cada chave fez em cada dia. */
public interface UsoChaveApiPorta {

    /** Soma, em lote, os incrementos acumulados em memória ao total de cada (chave, dia). */
    void acumular(List<Incremento> incrementos);

    /** Uso por chave e dia das chaves de uma conta, de {@code desde} (inclusive) em diante. */
    List<DiaDeChave> uso(long usuarioId, LocalDate desde);

    record Incremento(long chaveId, LocalDate dia, long requisicoes) {}

    record DiaDeChave(long chaveId, LocalDate dia, long requisicoes) {}
}
