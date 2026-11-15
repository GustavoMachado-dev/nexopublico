package br.dev.gfmachado.nexopublico.application.usecases.cases.alerts;

import br.dev.gfmachado.nexopublico.application.usecases.cases.accounts.AccountMail;
import br.dev.gfmachado.nexopublico.application.usecases.contracts.Usecase;
import br.dev.gfmachado.nexopublico.core.model.AccountParameters;
import br.dev.gfmachado.nexopublico.core.model.Follow;
import br.dev.gfmachado.nexopublico.core.port.account.NewsPort;
import br.dev.gfmachado.nexopublico.core.port.account.FollowPort;
import br.dev.gfmachado.nexopublico.core.rule.UnsubscribeToken;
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
public class SendAlertsUsecase implements Usecase<LocalDate, SendAlertsUsecase.Summary> {

    /** Novidades por item seguido num e-mail; o restante vai no próximo. */
    static final int POR_ITEM = 20;
    /** Fatos anteriores a esta folga antes de seguir não são novidade (cargas de anos antigos criam linhas novas). */
    static final int FOLGA_DIAS = 7;
    private static final ZoneId BRASILIA = ZoneId.of("America/Sao_Paulo");

    public record Summary(int verificadas, int enviados, int naoEnviados) {}

    private final FollowPort seguimentos;
    private final NewsPort novidades;
    private final AccountMail correio;
    private final AccountParameters parametros;

    public SendAlertsUsecase(FollowPort seguimentos, NewsPort novidades, AccountMail correio, AccountParameters parametros) {
        this.seguimentos = seguimentos;
        this.novidades = novidades;
        this.correio = correio;
        this.parametros = parametros;
    }

    @Override
    public Summary executar(LocalDate hoje) {
        int verificadas = 0, enviados = 0, naoEnviados = 0;
        for (FollowPort.Recipient d : seguimentos.destinatarios()) {
            if (!devido(d, hoje)) continue;
            verificadas++;
            List<AlertMessages.Section> secoes = new ArrayList<>();
            List<Runnable> avancos = new ArrayList<>();
            int total = 0;
            for (Follow s : seguimentos.listar(d.usuarioId())) {
                LocalDate desde = s.criadoEm().atZoneSameInstant(BRASILIA).toLocalDate().minusDays(FOLGA_DIAS);
                NewsPort.Result r = novidades.buscar(s, desde, POR_ITEM);
                if (r.novidades().isEmpty()) continue;
                secoes.add(new AlertMessages.Section(s, r.novidades()));
                total += r.novidades().size();
                avancos.add(() -> seguimentos.avancar(d.usuarioId(), s.tipo(), s.alvo(), r.marcaVotacao(), r.marcaProposicao(), r.marcaTramitacao()));
            }
            if (secoes.isEmpty()) {
                seguimentos.marcarVerificacao(d.usuarioId());
                continue;
            }
            String descadastro = parametros.siteUrl() + "/descadastro?u=" + d.usuarioId() + "&t="
                    + UnsubscribeToken.gerar(parametros.segredoCodigos(), d.usuarioId());
            var email = correio.email(d.email(), AlertMessages.mensagem(total, hoje, secoes, parametros.siteUrl(), descadastro), descadastro);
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
        return new Summary(verificadas, enviados, naoEnviados);
    }

    private static boolean devido(FollowPort.Recipient d, LocalDate hoje) {
        LocalDate ultima = d.verificadoEm() == null ? null : d.verificadoEm().atZoneSameInstant(BRASILIA).toLocalDate();
        if (ultima != null && !ultima.isBefore(hoje)) return false;
        return switch (d.frequencia()) {
            case DIARIA -> true;
            case SEMANAL -> hoje.getDayOfWeek() == DayOfWeek.MONDAY || (ultima != null && ultima.isBefore(hoje.minusDays(7)));
            case NENHUMA -> false;
        };
    }
}
