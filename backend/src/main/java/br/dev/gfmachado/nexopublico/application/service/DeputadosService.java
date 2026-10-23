package br.dev.gfmachado.nexopublico.application.service;

import br.dev.gfmachado.nexopublico.application.dto.GastosDeputadoFiltroDTO;
import br.dev.gfmachado.nexopublico.application.dto.GastosDeputadoResultadoDTO;
import br.dev.gfmachado.nexopublico.application.dto.consulta.ComparacaoDeputadosDTO;
import br.dev.gfmachado.nexopublico.application.usecases.cases.deputados.BuscarAtuacaoDeputadoUsecase;
import br.dev.gfmachado.nexopublico.application.usecases.cases.deputados.BuscarDistribuicaoUsecase;
import br.dev.gfmachado.nexopublico.application.usecases.cases.deputados.BuscarGastosDeputadoUsecase;
import br.dev.gfmachado.nexopublico.application.usecases.cases.deputados.BuscarPerfilDeputadoUsecase;
import br.dev.gfmachado.nexopublico.application.usecases.cases.deputados.BuscarSemelhantesUsecase;
import br.dev.gfmachado.nexopublico.application.usecases.cases.deputados.BuscarTrajetoriaDeputadoUsecase;
import br.dev.gfmachado.nexopublico.application.usecases.cases.deputados.CompararDeputadosUsecase;
import br.dev.gfmachado.nexopublico.application.usecases.cases.deputados.ListarDeputadosUsecase;
import br.dev.gfmachado.nexopublico.application.usecases.cases.deputados.ListarProposicoesDeputadoUsecase;
import br.dev.gfmachado.nexopublico.application.usecases.cases.deputados.ListarVotosDeputadoUsecase;
import br.dev.gfmachado.nexopublico.core.exception.RecursoNaoEncontradoException;
import br.dev.gfmachado.nexopublico.core.model.Pagina;
import br.dev.gfmachado.nexopublico.core.model.consulta.AnalisesConsulta;
import br.dev.gfmachado.nexopublico.core.model.consulta.DeputadosConsulta;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@Transactional(readOnly = true, timeout = 10)
public class DeputadosService {

    private final ListarDeputadosUsecase listar;
    private final BuscarPerfilDeputadoUsecase perfil;
    private final BuscarGastosDeputadoUsecase gastos;
    private final ListarVotosDeputadoUsecase votos;
    private final ListarProposicoesDeputadoUsecase proposicoes;
    private final BuscarAtuacaoDeputadoUsecase atuacao;
    private final BuscarTrajetoriaDeputadoUsecase trajetoria;
    private final BuscarDistribuicaoUsecase distribuicao;
    private final BuscarSemelhantesUsecase semelhantes;
    private final CompararDeputadosUsecase comparar;

    public DeputadosService(ListarDeputadosUsecase listar, BuscarPerfilDeputadoUsecase perfil,
                            BuscarGastosDeputadoUsecase gastos, ListarVotosDeputadoUsecase votos,
                            ListarProposicoesDeputadoUsecase proposicoes, BuscarAtuacaoDeputadoUsecase atuacao,
                            BuscarTrajetoriaDeputadoUsecase trajetoria, BuscarDistribuicaoUsecase distribuicao,
                            BuscarSemelhantesUsecase semelhantes,
                            CompararDeputadosUsecase comparar) {
        this.listar = listar;
        this.perfil = perfil;
        this.gastos = gastos;
        this.votos = votos;
        this.proposicoes = proposicoes;
        this.atuacao = atuacao;
        this.trajetoria = trajetoria;
        this.distribuicao = distribuicao;
        this.semelhantes = semelhantes;
        this.comparar = comparar;
    }

    public Pagina<DeputadosConsulta.Listagem> listar(DeputadosConsulta.Filtro filtro) {
        return listar.executar(filtro);
    }

    public DeputadosConsulta.PerfilComparado perfil(int id, Integer legislatura) {
        return perfil.executar(new BuscarPerfilDeputadoUsecase.Pedido(id, legislatura));
    }

    public GastosDeputadoResultadoDTO buscarGastos(GastosDeputadoFiltroDTO filtro) {
        return gastos.executar(filtro);
    }

    public Pagina<DeputadosConsulta.Voto> votos(DeputadosConsulta.FiltroVotos filtro) {
        return votos.executar(filtro);
    }

    public Pagina<DeputadosConsulta.Autoria> proposicoes(DeputadosConsulta.FiltroAutorias filtro) {
        return proposicoes.executar(filtro);
    }

    public DeputadosConsulta.Atuacao atuacao(int id, int legislatura) {
        return atuacao.executar(new BuscarAtuacaoDeputadoUsecase.Pedido(id, legislatura));
    }

    /** Muda só nas cargas (SincronizacaoService limpa os caches ao final de cada uma). */
    @Cacheable(value = "distribuicao-deputados", sync = true)
    public DeputadosConsulta.Distribuicao distribuicao(int legislatura) {
        return distribuicao.executar(legislatura);
    }

    public List<DeputadosConsulta.Mandato> trajetoria(int id) {
        List<DeputadosConsulta.Mandato> mandatos = trajetoria.executar(id);
        if (mandatos.isEmpty()) throw new RecursoNaoEncontradoException("deputado", id);
        return mandatos;
    }

    public List<AnalisesConsulta.Semelhanca> semelhantes(int id, int legislatura, int limite, boolean maisDiferentes) {
        return semelhantes.executar(new BuscarSemelhantesUsecase.Pedido(id, legislatura, limite, maisDiferentes));
    }

    public ComparacaoDeputadosDTO comparar(List<Integer> ids, int legislatura, Integer ano) {
        return comparar.executar(new CompararDeputadosUsecase.Pedido(ids, legislatura, ano));
    }
}
