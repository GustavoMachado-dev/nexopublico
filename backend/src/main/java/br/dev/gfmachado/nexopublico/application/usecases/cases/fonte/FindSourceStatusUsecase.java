package br.dev.gfmachado.nexopublico.application.usecases.cases.fonte;

import br.dev.gfmachado.nexopublico.application.usecases.contracts.Usecase;
import br.dev.gfmachado.nexopublico.core.model.SourceCheck;
import br.dev.gfmachado.nexopublico.core.model.consulta.ReferenceQueries;
import br.dev.gfmachado.nexopublico.core.port.SourceCheckPort;
import br.dev.gfmachado.nexopublico.core.port.consulta.ReferencesQueryPort;
import br.dev.gfmachado.nexopublico.core.rule.SourceStatus;
import org.springframework.stereotype.Component;

import java.time.OffsetDateTime;
import java.util.List;

/**
 * Situação da fonte para o aviso do site: se a Câmara responde, até quando vão os dados exibidos e quais
 * arquivos tiveram a carga recusada ou mudaram de cabeçalho.
 */
@Component
public class FindSourceStatusUsecase implements Usecase<Void, ReferenceQueries.SourceStatus> {

    /** Janela da avaliação: uma hora de verificações a cada 5 minutos. */
    static final int JANELA = 12;

    private final SourceCheckPort verificacoes;
    private final ReferencesQueryPort referencias;

    public FindSourceStatusUsecase(SourceCheckPort verificacoes, ReferencesQueryPort referencias) {
        this.verificacoes = verificacoes;
        this.referencias = referencias;
    }

    @Override
    public ReferenceQueries.SourceStatus executar(Void entrada) {
        OffsetDateTime agora = OffsetDateTime.now();
        ReferenceQueries.DataLoadsStatus cargas = referencias.situacaoCargas();
        return new ReferenceQueries.SourceStatus(estado(SourceCheck.Target.API, agora),
                estado(SourceCheck.Target.ARQUIVOS, agora), cargas.dadosAtualizadosEm(), cargas.recusas(),
                cargas.avisos());
    }

    private ReferenceQueries.TargetState estado(SourceCheck.Target alvo, OffsetDateTime agora) {
        List<SourceCheck> recentes = verificacoes.recentes(alvo, JANELA);
        SourceStatus.Result r = SourceStatus.avaliar(recentes, agora);
        // A última resposta boa pode ser mais antiga que a janela (ex.: fora do ar há horas).
        SourceCheck ok = r.ultimaOk() != null ? r.ultimaOk() : verificacoes.ultimaOk(alvo).orElse(null);
        SourceCheck ultima = r.ultima();
        return new ReferenceQueries.TargetState(r.estado().name(), r.desde(),
                ultima == null ? null : ultima.verificadaEm(), ultima == null ? null : ultima.latenciaMs(),
                ultima == null ? null : ultima.detalhe(), ok == null ? null : ok.verificadaEm(),
                ok == null ? null : ok.publicadoEm());
    }
}
