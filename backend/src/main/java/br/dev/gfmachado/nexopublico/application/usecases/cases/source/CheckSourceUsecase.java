package br.dev.gfmachado.nexopublico.application.usecases.cases.source;

import br.dev.gfmachado.nexopublico.application.usecases.contracts.Usecase;
import br.dev.gfmachado.nexopublico.core.model.SourceCheck;
import br.dev.gfmachado.nexopublico.core.port.SourceProbePort;
import br.dev.gfmachado.nexopublico.core.port.SourceCheckPort;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.time.OffsetDateTime;
import java.util.Arrays;
import java.util.List;

/** Verifica a API e o portal de arquivos da Câmara, registra o resultado e apaga verificações com mais de 30 dias. */
@Component
public class CheckSourceUsecase implements Usecase<Void, List<SourceCheck>> {

    static final int DIAS_DE_HISTORICO = 30;
    private static final Logger log = LoggerFactory.getLogger(CheckSourceUsecase.class);

    private final SourceProbePort sonda;
    private final SourceCheckPort verificacoes;

    public CheckSourceUsecase(SourceProbePort sonda, SourceCheckPort verificacoes) {
        this.sonda = sonda;
        this.verificacoes = verificacoes;
    }

    @Override
    public List<SourceCheck> executar(Void entrada) {
        List<SourceCheck> resultados = Arrays.stream(SourceCheck.Target.values()).map(sonda::sondar).toList();
        resultados.forEach(v -> {
            verificacoes.registrar(v);
            if (!v.ok()) log.warn("Câmara ({}) não respondeu como esperado: {}", v.alvo(), v.detalhe());
        });
        verificacoes.apagarAntesDe(OffsetDateTime.now().minusDays(DIAS_DE_HISTORICO));
        return resultados;
    }
}
