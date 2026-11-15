package br.dev.gfmachado.nexopublico.application.service;

import br.dev.gfmachado.nexopublico.application.usecases.cases.referencias.GlobalSearchUsecase;
import br.dev.gfmachado.nexopublico.application.usecases.cases.referencias.FindReferencesUsecase;
import br.dev.gfmachado.nexopublico.application.usecases.cases.referencias.FindDataStatusUsecase;
import br.dev.gfmachado.nexopublico.application.usecases.cases.referencias.ListDataLoadsUsecase;
import br.dev.gfmachado.nexopublico.application.usecases.cases.referencias.ListIndexUsecase;
import br.dev.gfmachado.nexopublico.application.usecases.cases.referencias.SummarizeIndexUsecase;
import br.dev.gfmachado.nexopublico.core.model.IndexKind;
import br.dev.gfmachado.nexopublico.core.model.consulta.IndexQueries;
import br.dev.gfmachado.nexopublico.core.model.consulta.ReferenceQueries;
import br.dev.gfmachado.nexopublico.core.port.consulta.ReferencesQueryPort;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@Transactional(readOnly = true, timeout = 10)
public class ReferencesService {

    private final FindReferencesUsecase referencias;
    private final GlobalSearchUsecase busca;
    private final FindDataStatusUsecase situacao;
    private final ListDataLoadsUsecase cargas;
    private final SummarizeIndexUsecase resumoIndice;
    private final ListIndexUsecase indice;
    private final ReferencesQueryPort porta;

    public ReferencesService(FindReferencesUsecase referencias, GlobalSearchUsecase busca,
                              FindDataStatusUsecase situacao, ListDataLoadsUsecase cargas,
                              SummarizeIndexUsecase resumoIndice, ListIndexUsecase indice,
                              ReferencesQueryPort porta) {
        this.referencias = referencias;
        this.busca = busca;
        this.situacao = situacao;
        this.cargas = cargas;
        this.resumoIndice = resumoIndice;
        this.indice = indice;
        this.porta = porta;
    }

    /** LegislativeTerm usada quando a requisição não informa uma. */
    @Cacheable("legislatura-atual")
    public int legislaturaAtual() {
        return porta.legislaturaAtual();
    }

    @Cacheable("referencias")
    public ReferenceQueries.References referencias(int legislatura) {
        return referencias.executar(legislatura);
    }

    public ReferenceQueries.GlobalSearch pesquisar(String texto, int limite) {
        return busca.executar(new GlobalSearchUsecase.Input(texto, limite));
    }

    @Cacheable("situacao-dados")
    public ReferenceQueries.DataStatus situacaoDados() {
        return situacao.executar(null);
    }

    /** Total e atualização de cada tipo do índice do sitemap. */
    @Cacheable("indice")
    public List<IndexQueries.Kind> indice() {
        return resumoIndice.executar(null);
    }

    /** Uma página do índice do sitemap ({@link ListIndexUsecase#ITENS} itens). */
    @Cacheable("indice-pagina")
    public List<IndexQueries.Item> indice(IndexKind tipo, int pagina) {
        return indice.executar(new ListIndexUsecase.Input(tipo, pagina));
    }

    public List<ReferenceQueries.DataLoad> cargasRecentes(int limite) {
        return cargas.executar(limite);
    }
}
