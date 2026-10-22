package br.dev.gfmachado.nexopublico.application.usecases.cases.alertas;

import br.dev.gfmachado.nexopublico.application.usecases.cases.contas.CorreioConta;
import br.dev.gfmachado.nexopublico.application.usecases.contracts.Usecase;
import br.dev.gfmachado.nexopublico.core.model.ParametrosConta;
import br.dev.gfmachado.nexopublico.core.model.Seguimento;
import br.dev.gfmachado.nexopublico.core.port.conta.EnvioEmailPorta;
import br.dev.gfmachado.nexopublico.core.port.conta.NovidadesPorta;
import br.dev.gfmachado.nexopublico.core.port.conta.SeguimentoPorta;
import br.dev.gfmachado.nexopublico.core.rule.TokenDescadastro;
import org.springframework.stereotype.Component;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;

/**
 * Monta e envia os alertas depois da carga diária (docs/spec-contas-ia-infra.md, 4.2 e 4.3).
 *
 * No máximo um e-mail por conta por dia: diária, se ainda não verificada hoje; semanal, às segundas-feiras ou
 * quando a última verificação tem mais de 7 dias. Sem novidade, nada é enviado e a verificação é registrada.
 * As marcas só avançam depois do envio confirmado: uma falha não perde novidades. Quando o teto diário de
 * e-mails se esgota, o restante fica para o dia seguinte.
 *
 * Sem transação própria: cada conta é independente, e o que foi enviado não pode ser desfeito.
 */
@Component
public class EnviarAlertasUsecase implements Usecase<LocalDate, EnviarAlertasUsecase.Resumo> {

    /** Novidades por item seguido num e-mail; o restante vai no próximo. */
    static final int POR_ITEM = 20;
    /** Fatos anteriores a esta folga antes de seguir não são novidade (cargas de anos antigos criam linhas novas). */
    static final int FOLGA_DIAS = 7;
    private static final ZoneId BRASILIA = ZoneId.of("America/Sao_Paulo");

    public record Resumo(int verificadas, int enviados, int naoEnviados) {}

    private final SeguimentoPorta seguimentos;
    private final NovidadesPorta novidades;
    private final CorreioConta correio;
    private final ParametrosConta parametros;

    public EnviarAlertasUsecase(SeguimentoPorta seguimentos, NovidadesPorta novidades, CorreioConta correio, ParametrosConta parametros) {
        this.seguimentos = seguimentos;
        this.novidades = novidades;
        this.correio = correio;
        this.parametros = parametros;
    }

    @Override
    public Resumo executar(LocalDate hoje) {
        int verificadas = 0, enviados = 0, naoEnviados = 0;
        for (SeguimentoPorta.Destinatario d : seguimentos.destinatarios()) {
            if (!devido(d, hoje)) continue;
            verificadas++;
            List<MensagensAlertas.Secao> secoes = new ArrayList<>();
            List<Runnable> avancos = new ArrayList<>();
            int total = 0;
            for (Seguimento s : seguimentos.listar(d.usuarioId())) {
                LocalDate desde = s.criadoEm().atZoneSameInstant(BRASILIA).toLocalDate().minusDays(FOLGA_DIAS);
                NovidadesPorta.Resultado r = novidades.buscar(s, desde, POR_ITEM);
                if (r.novidades().isEmpty()) continue;
                secoes.add(new MensagensAlertas.Secao(s, r.novidades()));
                total += r.novidades().size();
                avancos.add(() -> seguimentos.avancar(d.usuarioId(), s.tipo(), s.alvo(), r.marcaVotacao(), r.marcaProposicao(), r.marcaTramitacao()));
            }
            if (secoes.isEmpty()) {
                seguimentos.marcarVerificacao(d.usuarioId());
                continue;
            }
            String descadastro = parametros.siteUrl() + "/descadastro?u=" + d.usuarioId() + "&t="
                    + TokenDescadastro.gerar(parametros.segredoCodigos(), d.usuarioId());
            var email = new EnvioEmailPorta.Email(d.email(), MensagensAlertas.assunto(total, hoje),
                    MensagensAlertas.texto(secoes, parametros.siteUrl(), descadastro), descadastro);
            if (correio.aviso("ALERTA", d.usuarioId(), email)) {
                avancos.forEach(Runnable::run);
                seguimentos.marcarVerificacao(d.usuarioId());
                enviados++;
            } else {
                // Teto do dia ou falha do serviço de e-mail: as próximas contas teriam o mesmo destino.
                naoEnviados++;
                break;
            }
        }
        return new Resumo(verificadas, enviados, naoEnviados);
    }

    private static boolean devido(SeguimentoPorta.Destinatario d, LocalDate hoje) {
        LocalDate ultima = d.verificadoEm() == null ? null : d.verificadoEm().atZoneSameInstant(BRASILIA).toLocalDate();
        if (ultima != null && !ultima.isBefore(hoje)) return false;
        return switch (d.frequencia()) {
            case DIARIA -> true;
            case SEMANAL -> hoje.getDayOfWeek() == DayOfWeek.MONDAY || (ultima != null && ultima.isBefore(hoje.minusDays(7)));
            case NENHUMA -> false;
        };
    }
}
