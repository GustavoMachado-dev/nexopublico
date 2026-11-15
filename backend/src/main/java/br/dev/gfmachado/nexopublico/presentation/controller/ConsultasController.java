package br.dev.gfmachado.nexopublico.presentation.controller;

import br.dev.gfmachado.nexopublico.application.service.AnalisesService;
import br.dev.gfmachado.nexopublico.application.service.FonteService;
import br.dev.gfmachado.nexopublico.application.service.FrentesService;
import br.dev.gfmachado.nexopublico.application.service.GastosService;
import br.dev.gfmachado.nexopublico.application.service.OrgaosService;
import br.dev.gfmachado.nexopublico.application.service.PartidosService;
import br.dev.gfmachado.nexopublico.application.service.ProposicoesService;
import br.dev.gfmachado.nexopublico.application.service.ReferenciasService;
import br.dev.gfmachado.nexopublico.application.service.ContasService;
import br.dev.gfmachado.nexopublico.application.service.VisitasService;
import br.dev.gfmachado.nexopublico.application.service.VotacoesService;
import br.dev.gfmachado.nexopublico.application.usecases.cases.analises.ListarLancamentosIncomunsUsecase;
import br.dev.gfmachado.nexopublico.core.model.consulta.GastosConsulta;
import br.dev.gfmachado.nexopublico.presentation.api.ConsultasApi;
import br.dev.gfmachado.nexopublico.presentation.mapping.ConsultasMapper;
import br.dev.gfmachado.nexopublico.presentation.mapping.Conversoes;
import br.dev.gfmachado.nexopublico.presentation.mapping.Datas;
import br.dev.gfmachado.nexopublico.presentation.mapping.PeriodosPadrao;
import br.dev.gfmachado.nexopublico.presentation.mapping.Paginacao;
import br.dev.gfmachado.nexopublico.presentation.request.ConsultasRequest;
import br.dev.gfmachado.nexopublico.presentation.response.ConsultasResponse;
import br.dev.gfmachado.nexopublico.presentation.response.PaginaResponse;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/** Controllers das consultas públicas, um por interface de ConsultasApi. */
public final class ConsultasController {

    private ConsultasController() {}

    @RestController
    public static class Gastos implements ConsultasApi.Gastos {
        private final GastosService service;
        private final PeriodosPadrao padrao;

        public Gastos(GastosService service, PeriodosPadrao padrao) {
            this.service = service;
            this.padrao = padrao;
        }

        @Override
        public ConsultasResponse.PanoramaGastos panorama(ConsultasRequest.Gastos request) {
            GastosConsulta.Filtro filtro = ConsultasMapper.filtro(request, padrao.anoDespesas());
            return ConsultasMapper.panorama(filtro, service.panorama(filtro));
        }

        @Override
        public PaginaResponse<ConsultasResponse.Fornecedor> fornecedores(ConsultasRequest.Fornecedores request) {
            return Conversoes.pagina(service.fornecedores(ConsultasMapper.filtro(request, padrao.anoDespesas())),
                    ConsultasMapper::fornecedor);
        }

        @Override
        public ConsultasResponse.FornecedorDetalhe fornecedor(int id, Integer ano) {
            return ConsultasMapper.fornecedor(service.fornecedor(id, ano != null ? ano : padrao.anoDespesas()));
        }
    }

    @RestController
    public static class Votacoes implements ConsultasApi.Votacoes {
        private final VotacoesService service;
        private final PeriodosPadrao padrao;

        public Votacoes(VotacoesService service, PeriodosPadrao padrao) {
            this.service = service;
            this.padrao = padrao;
        }

        @Override
        public PaginaResponse<ConsultasResponse.Votacao> listar(ConsultasRequest.Votacoes request) {
            return Conversoes.pagina(service.listar(ConsultasMapper.filtro(request, padrao.fimVotacoes())),
                    ConsultasMapper::votacao);
        }

        @Override
        public ConsultasResponse.VotacaoDetalhe detalhe(String id) {
            return ConsultasMapper.votacao(service.detalhe(id));
        }
    }

    @RestController
    public static class Proposicoes implements ConsultasApi.Proposicoes {
        private final ProposicoesService service;

        public Proposicoes(ProposicoesService service) {
            this.service = service;
        }

        @Override
        public PaginaResponse<ConsultasResponse.Proposicao> listar(ConsultasRequest.Proposicoes request) {
            return Conversoes.pagina(service.listar(ConsultasMapper.filtro(request)), ConsultasMapper::proposicao);
        }

        @Override
        public ConsultasResponse.ProposicaoDetalhe detalhe(int id, String cliente) {
            return ConsultasMapper.proposicao(service.detalhe(id, cliente));
        }
    }

    @RestController
    public static class Partidos implements ConsultasApi.Partidos {
        private final PartidosService service;
        private final ReferenciasService referencias;

        public Partidos(PartidosService service, ReferenciasService referencias) {
            this.service = service;
            this.referencias = referencias;
        }

        @Override
        public List<ConsultasResponse.Partido> listar(Integer legislatura) {
            return service.listar(legislatura != null ? legislatura : referencias.legislaturaAtual()).stream()
                    .map(ConsultasMapper::partido).toList();
        }

        @Override
        public ConsultasResponse.PartidoDetalhe detalhe(int id, Integer legislatura) {
            return ConsultasMapper.partido(service.detalhe(id,
                    legislatura != null ? legislatura : referencias.legislaturaAtual()));
        }
    }

    @RestController
    public static class Orgaos implements ConsultasApi.Orgaos {
        private final OrgaosService service;
        private final PeriodosPadrao padrao;

        public Orgaos(OrgaosService service, PeriodosPadrao padrao) {
            this.service = service;
            this.padrao = padrao;
        }

        @Override
        public PaginaResponse<ConsultasResponse.Orgao> listar(ConsultasRequest.Orgaos request) {
            return Conversoes.pagina(service.listar(ConsultasMapper.filtro(request)), ConsultasMapper::orgao);
        }

        @Override
        public ConsultasResponse.OrgaoDetalhe detalhe(int id, Integer ano) {
            return ConsultasMapper.orgao(service.detalhe(id, ano != null ? ano : padrao.anoEventos()));
        }

        @Override
        public PaginaResponse<ConsultasResponse.Evento> eventos(ConsultasRequest.Eventos request) {
            return Conversoes.pagina(service.eventos(ConsultasMapper.filtro(request, padrao.inicioAgenda())),
                    ConsultasMapper::evento);
        }
    }

    @RestController
    public static class Frentes implements ConsultasApi.Frentes {
        private final FrentesService service;
        private final ReferenciasService referencias;

        public Frentes(FrentesService service, ReferenciasService referencias) {
            this.service = service;
            this.referencias = referencias;
        }

        @Override
        public PaginaResponse<ConsultasResponse.Frente> listar(ConsultasRequest.Frentes request) {
            return Conversoes.pagina(service.listar(ConsultasMapper.filtro(request, referencias.legislaturaAtual())),
                    ConsultasMapper::frente);
        }

        @Override
        public ConsultasResponse.FrenteDetalhe detalhe(int id) {
            return ConsultasMapper.frente(service.detalhe(id));
        }
    }

    @RestController
    public static class Analises implements ConsultasApi.Analises {
        private final AnalisesService service;
        private final ReferenciasService referencias;
        private final PeriodosPadrao padrao;

        public Analises(AnalisesService service, ReferenciasService referencias, PeriodosPadrao padrao) {
            this.service = service;
            this.referencias = referencias;
            this.padrao = padrao;
        }

        @Override
        public ConsultasResponse.MapaProximidade proximidade(Integer legislatura) {
            return ConsultasMapper.mapa(service.mapaProximidade(
                    legislatura != null ? legislatura : referencias.legislaturaAtual()));
        }

        @Override
        public List<ConsultasResponse.Sobreposicao> frentes(Integer legislatura, int minimoMembros, int limite) {
            return service.sobreposicaoFrentes(legislatura != null ? legislatura : referencias.legislaturaAtual(),
                    minimoMembros, limite).stream().map(ConsultasMapper::sobreposicao).toList();
        }

        @Override
        public ConsultasResponse.LaboratorioOutliers outliers(Integer ano, Integer categoria, String metodo, Double parametro,
                                                              String escala) {
            return ConsultasMapper.outliers(service.outliers(ano != null ? ano : padrao.anoDespesas(), categoriaConhecida(categoria),
                    ConsultasMapper.criterio(metodo, parametro, escala)));
        }

        /**
         * Categoria fora da lista de referência vira null (sem histograma), como um parâmetro desconhecido em
         * /outliers: assim cada id inventado não vira uma entrada nova no cache do laboratório.
         */
        private Integer categoriaConhecida(Integer categoria) {
            if (categoria == null) return null;
            String id = String.valueOf(categoria);
            boolean conhecida = referencias.referencias(referencias.legislaturaAtual()).categoriasDespesa().stream()
                    .anyMatch(c -> id.equals(c.id()));
            return conhecida ? categoria : null;
        }

        @Override
        public PaginaResponse<ConsultasResponse.LancamentoIncomum> lancamentosIncomuns(
                Integer ano, Integer categoria, String metodo, Double parametro, String escala, String ordem,
                Integer pagina, Integer itens) {
            return Conversoes.pagina(service.lancamentosIncomuns(new ListarLancamentosIncomunsUsecase.Pedido(
                            ano != null ? ano : padrao.anoDespesas(), categoriaConhecida(categoria),
                            ConsultasMapper.criterio(metodo, parametro, escala), ordem, Paginacao.pagina(pagina), Paginacao.itens(itens))),
                    ConsultasMapper::lancamentoIncomum);
        }

        @Override
        public List<ConsultasResponse.Gargalo> gargalos(Integer ano, List<String> tipo, int minimoPassagens) {
            return service.gargalos(ano != null ? ano : padrao.anoTramitacoes(), tipo == null ? List.of() : tipo,
                    minimoPassagens).stream().map(ConsultasMapper::gargalo).toList();
        }
    }

    @RestController
    public static class Referencias implements ConsultasApi.Referencias {
        private final ReferenciasService service;
        private final FonteService fonte;
        private final VisitasService visitas;
        private final ContasService contas;

        public Referencias(ReferenciasService service, FonteService fonte, VisitasService visitas, ContasService contas) {
            this.service = service;
            this.fonte = fonte;
            this.visitas = visitas;
            this.contas = contas;
        }

        @Override
        public ConsultasResponse.Referencias referencias(Integer legislatura) {
            int atual = service.legislaturaAtual();
            return ConsultasMapper.referencias(service.referencias(legislatura != null ? legislatura : atual), atual);
        }

        @Override
        public ConsultasResponse.Busca buscar(String q, int limite) {
            return ConsultasMapper.busca(q, service.pesquisar(q, limite));
        }

        @Override
        public ConsultasResponse.SituacaoDados situacaoDados() {
            return ConsultasMapper.situacao(service.situacaoDados());
        }

        @Override
        public ConsultasResponse.SituacaoFonte situacaoFonte() {
            return ConsultasMapper.fonte(fonte.situacao());
        }

        @Override
        public ConsultasResponse.Visitas visitas() {
            return ConsultasMapper.visitas(visitas.consultar(Datas.hoje()));
        }

        @Override
        public ConsultasResponse.Publico publico() {
            return ConsultasMapper.publico(contas.publico(Datas.hoje()));
        }
    }
}
