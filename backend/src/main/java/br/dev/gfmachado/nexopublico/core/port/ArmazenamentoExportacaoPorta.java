package br.dev.gfmachado.nexopublico.core.port;

import br.dev.gfmachado.nexopublico.core.model.ConjuntoExportacao;

import java.io.OutputStream;
import java.nio.file.Path;

/** Arquivos da base para download, fora do banco. A publicação é atômica: um arquivo pela metade nunca é servido. */
public interface ArmazenamentoExportacaoPorta {

    /** Arquivo temporário para escrever; só fica visível depois de {@link #publicar}. */
    Escrita nova(ConjuntoExportacao conjunto, int ano);

    /** Torna o arquivo escrito visível com um nome que inclui o início do hash; devolve o nome. */
    String publicar(Escrita escrita, String sha256);

    /** Descarta o temporário (falha na escrita). */
    void descartar(Escrita escrita);

    /** Caminho de um arquivo publicado. */
    Path caminho(String arquivo);

    /** Se o arquivo publicado está no disco (o registro pode sobreviver a um volume perdido ou limpo). */
    boolean existe(String arquivo);

    /** Apaga as versões anteriores do conjunto e ano, mantendo {@code atual}. */
    void apagarAnteriores(ConjuntoExportacao conjunto, int ano, String atual);

    interface Escrita {
        OutputStream saida();
    }
}
