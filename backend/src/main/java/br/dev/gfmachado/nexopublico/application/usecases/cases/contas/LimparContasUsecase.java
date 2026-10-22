package br.dev.gfmachado.nexopublico.application.usecases.cases.contas;

import br.dev.gfmachado.nexopublico.application.usecases.contracts.Usecase;
import br.dev.gfmachado.nexopublico.core.model.ParametrosConta;
import br.dev.gfmachado.nexopublico.core.model.Usuario;
import br.dev.gfmachado.nexopublico.core.port.conta.CadastroPendentePorta;
import br.dev.gfmachado.nexopublico.core.port.conta.CodigoPorta;
import br.dev.gfmachado.nexopublico.core.port.conta.RegistroEmailPorta;
import br.dev.gfmachado.nexopublico.core.port.conta.SessaoPorta;
import br.dev.gfmachado.nexopublico.core.port.conta.TentativaSenhaPorta;
import br.dev.gfmachado.nexopublico.core.port.conta.UsuarioPorta;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.time.OffsetDateTime;
import java.time.Period;
import java.time.ZoneOffset;

/**
 * Retenção (docs/spec-contas-ia-infra.md, 2.6, decisão D-7): cadastros e códigos expirados há mais de 24 h,
 * sessões expiradas há mais de 7 dias, tentativas de senha com mais de 1 dia, registros de envio de e-mail com
 * mais de 90 dias; aviso às contas sem entrada há
 * {@link #INATIVIDADE} e exclusão das avisadas há {@link #PRAZO_APOS_AVISO} que não entraram depois do aviso.
 */
@Component
public class LimparContasUsecase implements Usecase<Void, LimparContasUsecase.Resumo> {

    static final Period INATIVIDADE = Period.ofMonths(12);
    static final Duration PRAZO_APOS_AVISO = Duration.ofDays(30);

    public record Resumo(int cadastros, int codigos, int sessoes, int tentativas, int envios, int avisadas, int excluidas) {}

    private final CadastroPendentePorta pendentes;
    private final CodigoPorta codigos;
    private final SessaoPorta sessoes;
    private final TentativaSenhaPorta tentativas;
    private final UsuarioPorta usuarios;
    private final RegistroEmailPorta envios;
    private final CorreioConta correio;
    private final ParametrosConta parametros;

    public LimparContasUsecase(CadastroPendentePorta pendentes, CodigoPorta codigos, SessaoPorta sessoes,
                               TentativaSenhaPorta tentativas, UsuarioPorta usuarios, RegistroEmailPorta envios,
                               CorreioConta correio, ParametrosConta parametros) {
        this.envios = envios;
        this.pendentes = pendentes;
        this.codigos = codigos;
        this.sessoes = sessoes;
        this.tentativas = tentativas;
        this.usuarios = usuarios;
        this.correio = correio;
        this.parametros = parametros;
    }

    @Override
    public Resumo executar(Void entrada) {
        OffsetDateTime agora = OffsetDateTime.now(ZoneOffset.UTC);
        int cadastros = pendentes.apagarExpirados(agora.minusHours(24));
        int cods = codigos.apagarExpirados(agora.minusHours(24));
        int sess = sessoes.apagarExpiradas(agora.minusDays(7));
        int tent = tentativas.apagarAntesDe(agora.minusDays(1));
        int env = envios.apagarAntesDe(agora.minusDays(90));
        int avisadas = 0;
        for (Usuario u : usuarios.semAvisoEInativasDesde(agora.minus(INATIVIDADE))) {
            var m = MensagensConta.avisoInatividade(parametros.siteUrl());
            // Só marca o aviso se o e-mail saiu: sem aviso, a conta não é excluída.
            if (correio.aviso("AVISO_INATIVIDADE", u.id(), u.email(), m.assunto(), m.texto())) {
                usuarios.marcarAvisoInatividade(u.id());
                avisadas++;
            }
        }
        int excluidas = usuarios.excluirInativasAvisadasAntesDe(agora.minus(PRAZO_APOS_AVISO));
        return new Resumo(cadastros, cods, sess, tent, env, avisadas, excluidas);
    }
}
