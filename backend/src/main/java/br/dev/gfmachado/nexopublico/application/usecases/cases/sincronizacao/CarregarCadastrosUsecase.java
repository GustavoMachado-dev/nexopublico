package br.dev.gfmachado.nexopublico.application.usecases.cases.sincronizacao;

import br.dev.gfmachado.nexopublico.application.dto.ResultadoCargaDTO;
import br.dev.gfmachado.nexopublico.application.usecases.contracts.Usecase;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.function.Consumer;
import java.util.function.Supplier;

/**
 * Cadastros de uma legislatura, em ordem de dependência: legislaturas e partidos (API), deputados e seu
 * histórico, órgãos e composição, frentes e membros (arquivos). Para na primeira falha, porque as etapas
 * seguintes dependem das anteriores.
 */
@Component
public class CarregarCadastrosUsecase implements Usecase<CarregarCadastrosUsecase.Pedido, List<ResultadoCargaDTO>> {

    public record Pedido(int legislatura, boolean forcar) {}

    private final SincronizarLegislaturasUsecase legislaturas;
    private final SincronizarPartidosUsecase partidos;
    private final CarregarArquivoUsecase arquivo;

    public CarregarCadastrosUsecase(SincronizarLegislaturasUsecase legislaturas, SincronizarPartidosUsecase partidos,
                                    CarregarArquivoUsecase arquivo) {
        this.legislaturas = legislaturas;
        this.partidos = partidos;
        this.arquivo = arquivo;
    }

    @Override
    public List<ResultadoCargaDTO> executar(Pedido pedido) {
        return executar(pedido, r -> {});
    }

    /** @param aoConcluirEtapa chamado a cada etapa concluída, para o acompanhamento ao vivo (ver {@link EtapasDeCarga}). */
    public List<ResultadoCargaDTO> executar(Pedido pedido, Consumer<ResultadoCargaDTO> aoConcluirEtapa) {
        int l = pedido.legislatura();
        List<Supplier<ResultadoCargaDTO>> etapas = List.of(
                () -> legislaturas.executar(null),
                () -> partidos.executar(List.of(l - 2, l - 1, l)),
                () -> arquivo(ArquivoCamara.DEPUTADOS, null, pedido.forcar()),
                () -> arquivo(ArquivoCamara.DEPUTADOS_HISTORICO, null, pedido.forcar()),
                () -> arquivo(ArquivoCamara.ORGAOS, null, pedido.forcar()),
                () -> arquivo(ArquivoCamara.ORGAOS_DEPUTADOS, l, pedido.forcar()),
                () -> arquivo(ArquivoCamara.FRENTES, null, pedido.forcar()),
                () -> arquivo(ArquivoCamara.FRENTES_DEPUTADOS, null, pedido.forcar()));
        return EtapasDeCarga.executar(etapas, aoConcluirEtapa);
    }

    private ResultadoCargaDTO arquivo(ArquivoCamara a, Integer referencia, boolean forcar) {
        return arquivo.executar(new CarregarArquivoUsecase.Pedido(a, referencia, forcar));
    }
}
