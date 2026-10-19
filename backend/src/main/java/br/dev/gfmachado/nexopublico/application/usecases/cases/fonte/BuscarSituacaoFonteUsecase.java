package br.dev.gfmachado.nexopublico.application.usecases.cases.fonte;

import br.dev.gfmachado.nexopublico.application.usecases.contracts.Usecase;
import br.dev.gfmachado.nexopublico.core.model.VerificacaoFonte;
import br.dev.gfmachado.nexopublico.core.model.consulta.ReferenciasConsulta;
import br.dev.gfmachado.nexopublico.core.port.VerificacaoFontePorta;
import br.dev.gfmachado.nexopublico.core.port.consulta.ConsultaReferenciasPorta;
import br.dev.gfmachado.nexopublico.core.rule.SituacaoFonte;
import org.springframework.stereotype.Component;

import java.time.OffsetDateTime;
import java.util.List;

/**
 * Situação da fonte para o aviso do site: se a Câmara responde, até quando vão os dados exibidos e quais
 * arquivos tiveram a carga recusada ou mudaram de cabeçalho.
 */
@Component
public class BuscarSituacaoFonteUsecase implements Usecase<Void, ReferenciasConsulta.SituacaoFonte> {

    /** Janela da avaliação: uma hora de verificações a cada 5 minutos. */
    static final int JANELA = 12;

    private final VerificacaoFontePorta verificacoes;
    private final ConsultaReferenciasPorta referencias;

    public BuscarSituacaoFonteUsecase(VerificacaoFontePorta verificacoes, ConsultaReferenciasPorta referencias) {
        this.verificacoes = verificacoes;
        this.referencias = referencias;
    }

    @Override
    public ReferenciasConsulta.SituacaoFonte executar(Void entrada) {
        OffsetDateTime agora = OffsetDateTime.now();
        ReferenciasConsulta.SituacaoCargas cargas = referencias.situacaoCargas();
        return new ReferenciasConsulta.SituacaoFonte(estado(VerificacaoFonte.Alvo.API, agora),
                estado(VerificacaoFonte.Alvo.ARQUIVOS, agora), cargas.dadosAtualizadosEm(), cargas.recusas(),
                cargas.avisos());
    }

    private ReferenciasConsulta.EstadoAlvo estado(VerificacaoFonte.Alvo alvo, OffsetDateTime agora) {
        List<VerificacaoFonte> recentes = verificacoes.recentes(alvo, JANELA);
        SituacaoFonte.Resultado r = SituacaoFonte.avaliar(recentes, agora);
        // A última resposta boa pode ser mais antiga que a janela (ex.: fora do ar há horas).
        VerificacaoFonte ok = r.ultimaOk() != null ? r.ultimaOk() : verificacoes.ultimaOk(alvo).orElse(null);
        VerificacaoFonte ultima = r.ultima();
        return new ReferenciasConsulta.EstadoAlvo(r.estado().name(), r.desde(),
                ultima == null ? null : ultima.verificadaEm(), ultima == null ? null : ultima.latenciaMs(),
                ultima == null ? null : ultima.detalhe(), ok == null ? null : ok.verificadaEm(),
                ok == null ? null : ok.publicadoEm());
    }
}
