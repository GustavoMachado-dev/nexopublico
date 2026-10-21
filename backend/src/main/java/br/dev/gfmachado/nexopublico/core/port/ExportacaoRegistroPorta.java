package br.dev.gfmachado.nexopublico.core.port;

import br.dev.gfmachado.nexopublico.core.model.ConjuntoExportacao;
import br.dev.gfmachado.nexopublico.core.model.Exportacao;

import java.util.List;
import java.util.Optional;

/** Registro dos arquivos publicados (controle.exportacao): o atual de cada conjunto e ano. */
public interface ExportacaoRegistroPorta {

    /** Registra o arquivo como o atual do conjunto e ano (o anterior deixa de ser o atual). */
    void registrar(Exportacao exportacao);

    List<Exportacao> atuais();

    Optional<Exportacao> atual(ConjuntoExportacao conjunto, int ano);
}
