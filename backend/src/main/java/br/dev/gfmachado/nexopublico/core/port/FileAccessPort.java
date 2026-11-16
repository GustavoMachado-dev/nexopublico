package br.dev.gfmachado.nexopublico.core.port;

import br.dev.gfmachado.nexopublico.core.model.OriginsAndAccesses;

import java.time.LocalDate;
import java.util.List;

/** Requests for files that are not pages, per day, kind and detail ({@code leitura.acessos_arquivo_dia}). */
public interface FileAccessPort {

    void register(LocalDate day, String kind, String detail);

    List<OriginsAndAccesses.Access> accesses(LocalDate start, LocalDate end);
}
