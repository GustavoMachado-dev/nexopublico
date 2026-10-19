package br.dev.gfmachado.nexopublico.application.usecases.cases.fonte;

import br.dev.gfmachado.nexopublico.application.usecases.contracts.Usecase;
import br.dev.gfmachado.nexopublico.core.model.VerificacaoFonte;
import br.dev.gfmachado.nexopublico.core.port.SondaFontePorta;
import br.dev.gfmachado.nexopublico.core.port.VerificacaoFontePorta;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.time.OffsetDateTime;
import java.util.Arrays;
import java.util.List;

/** Verifica a API e o portal de arquivos da Câmara, registra o resultado e apaga verificações com mais de 30 dias. */
@Component
public class VerificarFonteUsecase implements Usecase<Void, List<VerificacaoFonte>> {

    static final int DIAS_DE_HISTORICO = 30;
    private static final Logger log = LoggerFactory.getLogger(VerificarFonteUsecase.class);

    private final SondaFontePorta sonda;
    private final VerificacaoFontePorta verificacoes;

    public VerificarFonteUsecase(SondaFontePorta sonda, VerificacaoFontePorta verificacoes) {
        this.sonda = sonda;
        this.verificacoes = verificacoes;
    }

    @Override
    public List<VerificacaoFonte> executar(Void entrada) {
        List<VerificacaoFonte> resultados = Arrays.stream(VerificacaoFonte.Alvo.values()).map(sonda::sondar).toList();
        resultados.forEach(v -> {
            verificacoes.registrar(v);
            if (!v.ok()) log.warn("Câmara ({}) não respondeu como esperado: {}", v.alvo(), v.detalhe());
        });
        verificacoes.apagarAntesDe(OffsetDateTime.now().minusDays(DIAS_DE_HISTORICO));
        return resultados;
    }
}
