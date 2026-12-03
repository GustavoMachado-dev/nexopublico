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

/**
 * Facade of the references feature: filter values, global search, data load status and the
 * sitemap index. Read-only transactions with a 10 s timeout.
 */
@Service
@Transactional(readOnly = true, timeout = 10)
public class ReferencesService {

    private final FindReferencesUsecase references;
    private final GlobalSearchUsecase search;
    private final FindDataStatusUsecase situation;
    private final ListDataLoadsUsecase loads;
    private final SummarizeIndexUsecase indexSummary;
    private final ListIndexUsecase index;
    private final ReferencesQueryPort port;

    /** Receives the references use cases and the reference queries. */
    public ReferencesService(
        FindReferencesUsecase references,
        GlobalSearchUsecase search,
        FindDataStatusUsecase situation,
        ListDataLoadsUsecase loads,
        SummarizeIndexUsecase indexSummary,
        ListIndexUsecase index,
        ReferencesQueryPort port
    ) {
        this.references = references;
        this.search = search;
        this.situation = situation;
        this.loads = loads;
        this.indexSummary = indexSummary;
        this.index = index;
        this.port = port;
    }

    /** Legislative term used when the request does not specify one. */
    @Cacheable("legislatura-atual")
    public int currentTerm() {
        return port.currentTerm();
    }

    /** Filter values of the legislative term, cached. */
    @Cacheable("referencias")
    public ReferenceQueries.References references(int term) {
        return references.execute(term);
    }

    /** Header search across every kind, up to {@code limit} results of each. */
    public ReferenceQueries.GlobalSearch search(String text, int limit) {
        return search.execute(new GlobalSearchUsecase.Input(text, limit));
    }

    /** How recent the data is, cached until the next data load. */
    @Cacheable("situacao-dados")
    public ReferenceQueries.DataStatus dataStatus() {
        return situation.execute(null);
    }

    /** Total and last update of each kind in the sitemap index. */
    @Cacheable("indice")
    public List<IndexQueries.Kind> index() {
        return indexSummary.execute(null);
    }

    /** One page of the sitemap index ({@link ListIndexUsecase#ITEMS} items). */
    @Cacheable("indice-pagina")
    public List<IndexQueries.Item> index(IndexKind kind, int page) {
        return index.execute(new ListIndexUsecase.Input(kind, page));
    }

    /** The most recent data loads, up to {@code limit}. */
    public List<ReferenceQueries.DataLoad> recentLoads(int limit) {
        return loads.execute(limit);
    }
}
