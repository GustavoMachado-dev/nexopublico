package br.dev.gfmachado.nexopublico.core.port.account;

import br.dev.gfmachado.nexopublico.core.model.Report;

import java.util.List;
import java.util.Optional;

/** AI reports saved in accounts ({@code conta.relatorio}). */
public interface ReportPort {

    /** Persists and returns the id; the id and date of {@code r} are ignored. */
    long save(long userId, Report r);

    int count(long userId);

    List<Report.Summary> list(long userId);

    /** Only from the account itself. */
    Optional<Report> find(long userId, long id);

    boolean remove(long userId, long id);
}
