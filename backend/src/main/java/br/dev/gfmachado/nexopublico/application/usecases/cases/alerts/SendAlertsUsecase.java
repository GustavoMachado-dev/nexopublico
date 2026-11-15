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
    static final int PER_ITEM = 20;
    /** Fatos anteriores a esta folga antes de seguir não são novidade (cargas de anos antigos criam linhas novas). */
    static final int SLACK_DAYS = 7;
    private static final ZoneId BRASILIA = ZoneId.of("America/Sao_Paulo");

    public record Summary(int verificadas, int enviados, int naoEnviados) {}

    private final FollowPort follows;
    private final NewsPort news;
    private final AccountMail mail;
    private final AccountParameters parameters;

    public SendAlertsUsecase(FollowPort follows, NewsPort news, AccountMail mail, AccountParameters parameters) {
        this.follows = follows;
        this.news = news;
        this.mail = mail;
        this.parameters = parameters;
    }

    @Override
    public Summary execute(LocalDate hoje) {
        int verificadas = 0, enviados = 0, naoEnviados = 0;
        for (FollowPort.Recipient d : follows.recipients()) {
            if (!due(d, hoje)) continue;
            verificadas++;
            List<AlertMessages.Section> sections = new ArrayList<>();
            List<Runnable> advances = new ArrayList<>();
            int total = 0;
            for (Follow s : follows.list(d.userId())) {
                LocalDate desde = s.criadoEm().atZoneSameInstant(BRASILIA).toLocalDate().minusDays(SLACK_DAYS);
                NewsPort.Result r = news.find(s, desde, PER_ITEM);
                if (r.news().isEmpty()) continue;
                sections.add(new AlertMessages.Section(s, r.news()));
                total += r.news().size();
                advances.add(() -> follows.advance(d.userId(), s.tipo(), s.alvo(), r.votingMark(), r.proposalMark(), r.proceedingMark()));
            }
            if (sections.isEmpty()) {
                follows.markVerification(d.userId());
                continue;
            }
            String unsubscription = parameters.siteUrl() + "/descadastro?u=" + d.userId() + "&t="
                    + UnsubscribeToken.generate(parameters.segredoCodigos(), d.userId());
            var email = mail.email(d.email(), AlertMessages.mensagem(total, hoje, sections, parameters.siteUrl(), unsubscription), unsubscription);
            if (mail.aviso("ALERTA", d.userId(), email)) {
                advances.forEach(Runnable::run);
                follows.markVerification(d.userId());
                enviados++;
            } else {
                // Teto do dia ou falha do serviço de e-mail: as próximas contas teriam o mesmo destino.
                naoEnviados++;
                break;
            }
        }
        return new Summary(verificadas, enviados, naoEnviados);
    }

    private static boolean due(FollowPort.Recipient d, LocalDate hoje) {
        LocalDate last = d.verificadoEm() == null ? null : d.verificadoEm().atZoneSameInstant(BRASILIA).toLocalDate();
        if (last != null && !last.isBefore(hoje)) return false;
        return switch (d.frequencia()) {
            case DIARIA -> true;
            case SEMANAL -> hoje.getDayOfWeek() == DayOfWeek.MONDAY || (last != null && last.isBefore(hoje.minusDays(7)));
            case NENHUMA -> false;
        };
    }
}
