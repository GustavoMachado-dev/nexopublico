package br.dev.gfmachado.nexopublico.core.port.conta;

import br.dev.gfmachado.nexopublico.core.model.Relatorio;

import java.util.List;
import java.util.Optional;

/** Relatórios com IA salvos nas contas (conta.relatorio). */
public interface RelatorioPorta {

    /** Grava e devolve o id; o id e a data de {@code r} são ignorados. */
    long salvar(long usuarioId, Relatorio r);

    int contar(long usuarioId);

    List<Relatorio.Resumo> listar(long usuarioId);

    /** Só da própria conta. */
    Optional<Relatorio> buscar(long usuarioId, long id);

    boolean excluir(long usuarioId, long id);
}
