package br.dev.gfmachado.nexopublico.application.service;

import br.dev.gfmachado.nexopublico.application.usecases.cases.analises.CalcularGargalosUsecase;
import br.dev.gfmachado.nexopublico.application.usecases.cases.analises.CalcularSobreposicaoFrentesUsecase;
import br.dev.gfmachado.nexopublico.application.usecases.cases.analises.GerarMapaProximidadeUsecase;
import br.dev.gfmachado.nexopublico.application.usecases.cases.analises.AnalisarOutliersUsecase;
import br.dev.gfmachado.nexopublico.application.usecases.cases.analises.ListarLancamentosIncomunsUsecase;
import br.dev.gfmachado.nexopublico.core.model.Pagina;
import br.dev.gfmachado.nexopublico.core.model.consulta.AnalisesConsulta;
import br.dev.gfmachado.nexopublico.core.model.consulta.GastosConsulta;
import br.dev.gfmachado.nexopublico.core.rule.DeteccaoOutliers;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.stereotype.Service;

import java.util.List;

/**
 * Análises numéricas: caras de calcular e estáveis entre cargas, por isso em cache. Cada cálculo novo passa por
 * {@link ConsultasPesadas}, que limita quantos rodam ao mesmo tempo e abre a transação (30 s). Uma resposta em
 * cache não abre transação. sync = true: pedidos iguais simultâneos esperam um único cálculo.
 */
@Service
public class AnalisesService {

    private final GerarMapaProximidadeUsecase mapa;
    private final CalcularSobreposicaoFrentesUsecase sobreposicao;
    private final CalcularGargalosUsecase gargalos;
    private final AnalisarOutliersUsecase outliers;
    private final ListarLancamentosIncomunsUsecase incomuns;
    private final ConsultasPesadas pesadas;

    public AnalisesService(GerarMapaProximidadeUsecase mapa, CalcularSobreposicaoFrentesUsecase sobreposicao,
                           CalcularGargalosUsecase gargalos, AnalisarOutliersUsecase outliers,
                           ListarLancamentosIncomunsUsecase incomuns, ConsultasPesadas pesadas) {
        this.pesadas = pesadas;
        this.mapa = mapa;
        this.sobreposicao = sobreposicao;
        this.gargalos = gargalos;
        this.outliers = outliers;
        this.incomuns = incomuns;
    }

    /** Em cache no próprio caso de uso; a leitura do banco passa por {@link ValoresPorCategoria}. */
    public AnalisesConsulta.LaboratorioOutliers outliers(int ano, Integer categoria, DeteccaoOutliers.Criterio criterio) {
        return outliers.executar(new AnalisarOutliersUsecase.Pedido(ano, categoria, criterio));
    }

    @Cacheable(value = "lancamentos-incomuns", sync = true)
    public Pagina<GastosConsulta.LancamentoIncomum> lancamentosIncomuns(ListarLancamentosIncomunsUsecase.Pedido pedido) {
        return pesadas.executar(() -> incomuns.executar(pedido));
    }

    @Cacheable(value = "mapa-proximidade", sync = true)
    public AnalisesConsulta.MapaProximidade mapaProximidade(int legislatura) {
        // B2: só a leitura da matriz roda na transação (libera a conexão); o cálculo pesado (MDS, k-medoides) vem fora.
        return pesadas.executar(() -> mapa.carregar(legislatura), dados -> mapa.calcular(legislatura, dados));
    }

    @Cacheable(value = "sobreposicao-frentes", sync = true)
    public List<AnalisesConsulta.Sobreposicao> sobreposicaoFrentes(int legislatura, int minimoMembros, int limite) {
        // B2: lê as frentes na transação; os ~51 mil pares (Jaccard) são calculados fora dela.
        var pedido = new CalcularSobreposicaoFrentesUsecase.Pedido(legislatura, minimoMembros, limite);
        return pesadas.executar(() -> sobreposicao.ler(legislatura), frentes -> sobreposicao.calcular(pedido, frentes));
    }

    @Cacheable(value = "gargalos", sync = true)
    public List<AnalisesConsulta.Gargalo> gargalos(int ano, List<String> tipos, int minimoPassagens) {
        return pesadas.executar(() -> gargalos.executar(new CalcularGargalosUsecase.Pedido(ano, tipos, minimoPassagens)));
    }
}
