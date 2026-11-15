package br.dev.gfmachado.nexopublico.application.usecases.cases.synchronization;

import br.dev.gfmachado.nexopublico.application.dto.DataLoadResultDTO;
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
public class LoadReferenceDataUsecase implements Usecase<LoadReferenceDataUsecase.Input, List<DataLoadResultDTO>> {

    public record Input(int legislatura, boolean forcar) {}

    private final SyncLegislativeTermsUsecase legislaturas;
    private final SyncPartiesUsecase partidos;
    private final LoadFileUsecase arquivo;

    public LoadReferenceDataUsecase(SyncLegislativeTermsUsecase legislaturas, SyncPartiesUsecase partidos,
                                    LoadFileUsecase arquivo) {
        this.legislaturas = legislaturas;
        this.partidos = partidos;
        this.arquivo = arquivo;
    }

    @Override
    public List<DataLoadResultDTO> executar(Input pedido) {
        return executar(pedido, r -> {});
    }

    /** @param aoConcluirEtapa chamado a cada etapa concluída, para o acompanhamento ao vivo (ver {@link DataLoadSteps}). */
    public List<DataLoadResultDTO> executar(Input pedido, Consumer<DataLoadResultDTO> aoConcluirEtapa) {
        int l = pedido.legislatura();
        List<Supplier<DataLoadResultDTO>> etapas = List.of(
                () -> legislaturas.executar(null),
                () -> partidos.executar(List.of(l - 2, l - 1, l)),
                () -> arquivo(ChamberFile.DEPUTADOS, null, pedido.forcar()),
                () -> arquivo(ChamberFile.DEPUTADOS_HISTORICO, null, pedido.forcar()),
                () -> arquivo(ChamberFile.ORGAOS, null, pedido.forcar()),
                () -> arquivo(ChamberFile.ORGAOS_DEPUTADOS, l, pedido.forcar()),
                () -> arquivo(ChamberFile.FRENTES, null, pedido.forcar()),
                () -> arquivo(ChamberFile.FRENTES_DEPUTADOS, null, pedido.forcar()));
        return DataLoadSteps.executar(etapas, aoConcluirEtapa);
    }

    private DataLoadResultDTO arquivo(ChamberFile a, Integer referencia, boolean forcar) {
        return arquivo.executar(new LoadFileUsecase.Input(a, referencia, forcar));
    }
}
