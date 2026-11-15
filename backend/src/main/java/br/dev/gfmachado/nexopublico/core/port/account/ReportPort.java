package br.dev.gfmachado.nexopublico.core.port.account;

import br.dev.gfmachado.nexopublico.core.model.Report;

import java.util.List;
import java.util.Optional;

/** Relatórios com IA salvos nas contas (conta.relatorio). */
public interface ReportPort {

    /** Grava e devolve o id; o id e a data de {@code r} são ignorados. */
    long salvar(long usuarioId, Report r);

    int contar(long usuarioId);

    List<Report.Summary> listar(long usuarioId);

    /** Só da própria conta. */
    Optional<Report> buscar(long usuarioId, long id);

    boolean excluir(long usuarioId, long id);
}
