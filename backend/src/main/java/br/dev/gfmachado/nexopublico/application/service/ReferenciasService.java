package br.dev.gfmachado.nexopublico.application.service;

import br.dev.gfmachado.nexopublico.application.usecases.cases.referencias.BuscaGlobalUsecase;
import br.dev.gfmachado.nexopublico.application.usecases.cases.referencias.BuscarReferenciasUsecase;
import br.dev.gfmachado.nexopublico.application.usecases.cases.referencias.BuscarSituacaoDadosUsecase;
import br.dev.gfmachado.nexopublico.application.usecases.cases.referencias.ListarCargasUsecase;
import br.dev.gfmachado.nexopublico.application.usecases.cases.referencias.ListarIndiceUsecase;
import br.dev.gfmachado.nexopublico.application.usecases.cases.referencias.ResumirIndiceUsecase;
import br.dev.gfmachado.nexopublico.core.model.TipoIndice;
import br.dev.gfmachado.nexopublico.core.model.consulta.IndiceConsulta;
import br.dev.gfmachado.nexopublico.core.model.consulta.ReferenciasConsulta;
import br.dev.gfmachado.nexopublico.core.port.consulta.ConsultaReferenciasPorta;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@Transactional(readOnly = true, timeout = 10)
public class ReferenciasService {

    private final BuscarReferenciasUsecase referencias;
    private final BuscaGlobalUsecase busca;
    private final BuscarSituacaoDadosUsecase situacao;
    private final ListarCargasUsecase cargas;
    private final ResumirIndiceUsecase resumoIndice;
    private final ListarIndiceUsecase indice;
    private final ConsultaReferenciasPorta porta;

    public ReferenciasService(BuscarReferenciasUsecase referencias, BuscaGlobalUsecase busca,
                              BuscarSituacaoDadosUsecase situacao, ListarCargasUsecase cargas,
                              ResumirIndiceUsecase resumoIndice, ListarIndiceUsecase indice,
                              ConsultaReferenciasPorta porta) {
        this.referencias = referencias;
        this.busca = busca;
        this.situacao = situacao;
        this.cargas = cargas;
        this.resumoIndice = resumoIndice;
        this.indice = indice;
        this.porta = porta;
    }

    /** Legislatura usada quando a requisição não informa uma. */
    @Cacheable("legislatura-atual")
    public int legislaturaAtual() {
        return porta.legislaturaAtual();
    }

    @Cacheable("referencias")
    public ReferenciasConsulta.Referencias referencias(int legislatura) {
        return referencias.executar(legislatura);
    }

    public ReferenciasConsulta.BuscaGlobal pesquisar(String texto, int limite) {
        return busca.executar(new BuscaGlobalUsecase.Pedido(texto, limite));
    }

    @Cacheable("situacao-dados")
    public ReferenciasConsulta.SituacaoDados situacaoDados() {
        return situacao.executar(null);
    }

    /** Total e atualização de cada tipo do índice do sitemap. */
    @Cacheable("indice")
    public List<IndiceConsulta.Tipo> indice() {
        return resumoIndice.executar(null);
    }

    /** Uma página do índice do sitemap ({@link ListarIndiceUsecase#ITENS} itens). */
    @Cacheable("indice-pagina")
    public List<IndiceConsulta.Item> indice(TipoIndice tipo, int pagina) {
        return indice.executar(new ListarIndiceUsecase.Pedido(tipo, pagina));
    }

    public List<ReferenciasConsulta.Carga> cargasRecentes(int limite) {
        return cargas.executar(limite);
    }
}
