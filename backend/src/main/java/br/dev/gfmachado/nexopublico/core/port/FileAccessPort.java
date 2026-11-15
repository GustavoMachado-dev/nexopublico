package br.dev.gfmachado.nexopublico.core.port;

import br.dev.gfmachado.nexopublico.core.model.OriginsAndAccesses;

import java.time.LocalDate;
import java.util.List;

/** Requisições de arquivos que não são páginas, por dia, tipo e detalhe (leitura.acessos_arquivo_dia). */
public interface FileAccessPort {

    void register(LocalDate dia, String tipo, String detalhe);

    List<OriginsAndAccesses.Access> accesses(LocalDate inicio, LocalDate fim);
}
