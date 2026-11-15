package br.dev.gfmachado.nexopublico.presentation.mapping;

import br.dev.gfmachado.nexopublico.application.usecases.cases.alerts.ListFollowsUsecase;
import br.dev.gfmachado.nexopublico.application.usecases.cases.accounts.ExportAccountDataUsecase;
import br.dev.gfmachado.nexopublico.application.usecases.cases.accounts.ListSessionsUsecase;
import br.dev.gfmachado.nexopublico.application.usecases.cases.accounts.AccountSessions;
import br.dev.gfmachado.nexopublico.core.model.ApiKey;
import br.dev.gfmachado.nexopublico.core.model.Report;
import br.dev.gfmachado.nexopublico.core.model.User;
import br.dev.gfmachado.nexopublico.core.port.account.ApiKeyUsagePort;
import br.dev.gfmachado.nexopublico.core.rule.PrivacyPolicy;
import br.dev.gfmachado.nexopublico.presentation.response.AccountResponse;

import java.time.OffsetDateTime;
import java.time.ZoneOffset;

public final class AccountMapper {

    private AccountMapper() {}

    public static AccountResponse.User usuario(User u) {
        var p = u.perfil();
        return new AccountResponse.User(u.id(), u.email(), u.criadoEm(),
                p == null ? null : new AccountResponse.Profile(p.nome(), p.nascimento(), p.uf(), p.perfil().name()),
                !PrivacyPolicy.aceiteVigente(u.aceiteVersao()), u.aceiteVersao(), u.aceiteEm());
    }

    public static AccountResponse.OpenSession sessao(AccountSessions.OpenSession s) {
        return new AccountResponse.OpenSession(s.token(), s.expiraEm(), usuario(s.usuario()));
    }

    public static AccountResponse.ListedSession sessao(ListSessionsUsecase.Session s) {
        return new AccountResponse.ListedSession(s.id(), s.descricao(), s.criadaEm(), s.expiraEm(), s.atual());
    }

    public static AccountResponse.Following seguindo(ListFollowsUsecase.Following s) {
        return new AccountResponse.Following(s.frequencia().name(),
                s.itens().stream().map(i -> new AccountResponse.FollowedItem(i.tipo().name(), i.alvo(), i.nome(), i.criadoEm())).toList(),
                s.maximo());
    }

    public static AccountResponse.ReportSummary relatorio(Report.Summary r) {
        return new AccountResponse.ReportSummary(r.id(), r.titulo(), r.modelo(), r.criadoEm());
    }

    public static AccountResponse.SavedReport relatorio(Report r) {
        return new AccountResponse.SavedReport(r.id(), r.titulo(), r.pedido(),
                r.recortes().stream().map(x -> new AccountResponse.DataSlice(x.fonte(), x.carga())).toList(), r.modelo(), r.esforco(),
                r.versaoSistema(), r.texto(), r.uso(), r.criadoEm());
    }

    public static AccountResponse.ApiKey chave(ApiKey c) {
        return new AccountResponse.ApiKey(c.id(), c.nome(), c.prefixo(), c.criadaEm(), c.ultimoUso());
    }

    /** Painel de uso: cada chave ativa com seu total e a série por dia (da janela); o total da conta é a soma delas. */
    public static AccountResponse.AccountUsage uso(java.util.List<ApiKey> chaves,
                                             java.util.List<ApiKeyUsagePort.KeyDay> dias, int janela) {
        java.util.Map<Long, java.util.List<AccountResponse.DailyUsage>> porChave = new java.util.HashMap<>();
        for (ApiKeyUsagePort.KeyDay d : dias) {
            porChave.computeIfAbsent(d.chaveId(), k -> new java.util.ArrayList<>())
                    .add(new AccountResponse.DailyUsage(d.dia().toString(), d.requisicoes()));
        }
        long[] total = {0};
        java.util.List<AccountResponse.KeyUsage> lista = chaves.stream().map(c -> {
            java.util.List<AccountResponse.DailyUsage> serie = porChave.getOrDefault(c.id(), java.util.List.of());
            long t = serie.stream().mapToLong(AccountResponse.DailyUsage::requisicoes).sum();
            total[0] += t;
            return new AccountResponse.KeyUsage(c.id(), c.nome(), c.prefixo(), t, serie);
        }).toList();
        return new AccountResponse.AccountUsage(janela, total[0], lista);
    }

    public static AccountResponse.Data dados(ExportAccountDataUsecase.Data d, ListFollowsUsecase.Following alertas,
                                            java.util.List<Report> relatorios, java.util.List<ApiKey> chaves) {
        return new AccountResponse.Data(OffsetDateTime.now(ZoneOffset.UTC), usuario(d.usuario()), d.usuario().ultimaEntrada(),
                d.sessoes().stream().map(AccountMapper::sessao).toList(), seguindo(alertas),
                relatorios.stream().map(AccountMapper::relatorio).toList(), chaves.stream().map(AccountMapper::chave).toList(),
                "Dados pessoais guardados pelo NexoPúblico para esta conta. A senha é guardada só como hash (Argon2id) e não "
                        + "pode ser exportada; os tokens de sessão, só como SHA-256.");
    }
}
