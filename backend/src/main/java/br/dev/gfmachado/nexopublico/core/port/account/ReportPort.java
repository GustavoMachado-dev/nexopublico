package br.dev.gfmachado.nexopublico.core.port.account;

import br.dev.gfmachado.nexopublico.core.model.Report;

import java.util.List;
import java.util.Optional;

/** Relatórios com IA salvos nas contas (conta.relatorio). */
public interface ReportPort {

    /** Grava e devolve o id; o id e a data de {@code r} são ignorados. */
    long save(long userId, Report r);

    int count(long userId);

    List<Report.Summary> list(long userId);

    /** Só da própria conta. */
    Optional<Report> find(long userId, long id);

    boolean remove(long userId, long id);
}
