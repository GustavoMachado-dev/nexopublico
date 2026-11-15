package br.dev.gfmachado.nexopublico.core.port;

import br.dev.gfmachado.nexopublico.core.model.ExportDataset;

import java.io.OutputStream;
import java.nio.file.Path;

/** Arquivos da base para download, fora do banco. A publicação é atômica: um arquivo pela metade nunca é servido. */
public interface ExportStoragePort {

    /** DataFile temporário para escrever; só fica visível depois de {@link #publicar}. */
    Writing nova(ExportDataset conjunto, int ano);

    /** Torna o arquivo escrito visível com um nome que inclui o início do hash; devolve o nome. */
    String publicar(Writing escrita, String sha256);

    /** Descarta o temporário (falha na escrita). */
    void descartar(Writing escrita);

    /** Caminho de um arquivo publicado. */
    Path caminho(String arquivo);

    /** Se o arquivo publicado está no disco (o registro pode sobreviver a um volume perdido ou limpo). */
    boolean existe(String arquivo);

    /** Apaga as versões anteriores do conjunto e ano, mantendo {@code atual}. */
    void apagarAnteriores(ExportDataset conjunto, int ano, String atual);

    interface Writing {
        OutputStream saida();
    }
}
