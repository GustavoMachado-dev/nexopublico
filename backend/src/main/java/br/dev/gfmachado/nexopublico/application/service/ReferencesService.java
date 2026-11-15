package br.dev.gfmachado.nexopublico.application.service;

import br.dev.gfmachado.nexopublico.application.usecases.cases.references.GlobalSearchUsecase;
import br.dev.gfmachado.nexopublico.application.usecases.cases.references.FindReferencesUsecase;
import br.dev.gfmachado.nexopublico.application.usecases.cases.references.FindDataStatusUsecase;
import br.dev.gfmachado.nexopublico.application.usecases.cases.references.ListDataLoadsUsecase;
import br.dev.gfmachado.nexopublico.application.usecases.cases.references.ListIndexUsecase;
import br.dev.gfmachado.nexopublico.application.usecases.cases.references.SummarizeIndexUsecase;
import br.dev.gfmachado.nexopublico.core.model.IndexKind;
import br.dev.gfmachado.nexopublico.core.model.query.IndexQueries;
import br.dev.gfmachado.nexopublico.core.model.query.ReferenceQueries;
import br.dev.gfmachado.nexopublico.core.port.query.ReferencesQueryPort;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@Transactional(readOnly = true, timeout = 10)
public class ReferencesService {

    private final FindReferencesUsecase references;
    private final GlobalSearchUsecase busca;
    private final FindDataStatusUsecase situacao;
    private final ListDataLoadsUsecase cargas;
    private final SummarizeIndexUsecase indexSummary;
    private final ListIndexUsecase indice;
    private final ReferencesQueryPort port;

    public ReferencesService(FindReferencesUsecase references, GlobalSearchUsecase busca,
                              FindDataStatusUsecase situacao, ListDataLoadsUsecase cargas,
                              SummarizeIndexUsecase indexSummary, ListIndexUsecase indice,
                              ReferencesQueryPort port) {
        this.references = references;
        this.busca = busca;
        this.situacao = situacao;
        this.cargas = cargas;
        this.indexSummary = indexSummary;
        this.indice = indice;
        this.port = port;
    }

    /** LegislativeTerm usada quando a requisição não informa uma. */
    @Cacheable("legislatura-atual")
    public int legislaturaAtual() {
        return port.legislaturaAtual();
    }

    @Cacheable("referencias")
    public ReferenceQueries.References references(int legislatura) {
        return references.execute(legislatura);
    }

    public ReferenceQueries.GlobalSearch search(String texto, int limite) {
        return busca.execute(new GlobalSearchUsecase.Input(texto, limite));
    }

    @Cacheable("situacao-dados")
    public ReferenceQueries.DataStatus dataStatus() {
        return situacao.execute(null);
    }

    /** Total e atualização de cada tipo do índice do sitemap. */
    @Cacheable("indice")
    public List<IndexQueries.Kind> indice() {
        return indexSummary.execute(null);
    }

    /** Uma página do índice do sitemap ({@link ListIndexUsecase#ITEMS} itens). */
    @Cacheable("indice-pagina")
    public List<IndexQueries.Item> indice(IndexKind tipo, int pagina) {
        return indice.execute(new ListIndexUsecase.Input(tipo, pagina));
    }

    public List<ReferenceQueries.DataLoad> recentLoads(int limite) {
        return cargas.execute(limite);
    }
}
