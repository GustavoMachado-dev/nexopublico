package br.dev.gfmachado.nexopublico.application.service;

import br.dev.gfmachado.nexopublico.application.usecases.cases.analises.CalcularGargalosUsecase;
import br.dev.gfmachado.nexopublico.application.usecases.cases.analises.CalcularSobreposicaoFrentesUsecase;
import br.dev.gfmachado.nexopublico.application.usecases.cases.analises.GerarMapaProximidadeUsecase;
import br.dev.gfmachado.nexopublico.core.model.consulta.AnalisesConsulta;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/** Análises numéricas: caras de calcular e estáveis entre cargas, por isso em cache. */
@Service
@Transactional(readOnly = true, timeout = 30)
public class AnalisesService {

    private final GerarMapaProximidadeUsecase mapa;
    private final CalcularSobreposicaoFrentesUsecase sobreposicao;
    private final CalcularGargalosUsecase gargalos;

    public AnalisesService(GerarMapaProximidadeUsecase mapa, CalcularSobreposicaoFrentesUsecase sobreposicao,
                           CalcularGargalosUsecase gargalos) {
        this.mapa = mapa;
        this.sobreposicao = sobreposicao;
        this.gargalos = gargalos;
    }

    @Cacheable("mapa-proximidade")
    public AnalisesConsulta.MapaProximidade mapaProximidade(int legislatura) {
        return mapa.executar(legislatura);
    }

    @Cacheable("sobreposicao-frentes")
    public List<AnalisesConsulta.Sobreposicao> sobreposicaoFrentes(int legislatura, int minimoMembros, int limite) {
        return sobreposicao.executar(new CalcularSobreposicaoFrentesUsecase.Pedido(legislatura, minimoMembros, limite));
    }

    @Cacheable("gargalos")
    public List<AnalisesConsulta.Gargalo> gargalos(int ano, List<String> tipos, int minimoPassagens) {
        return gargalos.executar(new CalcularGargalosUsecase.Pedido(ano, tipos, minimoPassagens));
    }
}
