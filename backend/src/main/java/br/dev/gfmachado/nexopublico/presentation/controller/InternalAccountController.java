package br.dev.gfmachado.nexopublico.presentation.controller;

import br.dev.gfmachado.nexopublico.application.service.AlertsService;
import br.dev.gfmachado.nexopublico.application.service.ApiKeysService;
import br.dev.gfmachado.nexopublico.application.service.AccountsService;
import br.dev.gfmachado.nexopublico.application.usecases.cases.apikeys.CreateApiKeyUsecase;
import br.dev.gfmachado.nexopublico.application.usecases.cases.apikeys.RevokeApiKeyUsecase;
import br.dev.gfmachado.nexopublico.application.service.ReportsService;
import br.dev.gfmachado.nexopublico.application.usecases.cases.reports.OpenReportUsecase;
import br.dev.gfmachado.nexopublico.application.usecases.cases.reports.DeleteReportUsecase;
import br.dev.gfmachado.nexopublico.application.usecases.cases.reports.SaveReportUsecase;
import br.dev.gfmachado.nexopublico.core.model.Report;
import br.dev.gfmachado.nexopublico.application.usecases.cases.alerts.SetAlertFrequencyUsecase;
import br.dev.gfmachado.nexopublico.application.usecases.cases.alerts.UnfollowUsecase;
import br.dev.gfmachado.nexopublico.application.usecases.cases.alerts.UnsubscribeUsecase;
import br.dev.gfmachado.nexopublico.application.usecases.cases.alerts.FollowUsecase;
import br.dev.gfmachado.nexopublico.application.usecases.cases.accounts.UpdateProfileUsecase;
import br.dev.gfmachado.nexopublico.application.usecases.cases.accounts.ConfirmRegistrationUsecase;
import br.dev.gfmachado.nexopublico.application.usecases.cases.accounts.ConfirmAccountDeletionUsecase;
import br.dev.gfmachado.nexopublico.application.usecases.cases.accounts.ConfirmPasswordRecoveryUsecase;
import br.dev.gfmachado.nexopublico.application.usecases.cases.accounts.ConfirmEmailChangeUsecase;
import br.dev.gfmachado.nexopublico.application.usecases.cases.accounts.EndSessionUsecase;
import br.dev.gfmachado.nexopublico.application.usecases.cases.accounts.SignInUsecase;
import br.dev.gfmachado.nexopublico.application.usecases.cases.accounts.StartRegistrationUsecase;
import br.dev.gfmachado.nexopublico.application.usecases.cases.accounts.StartAccountDeletionUsecase;
import br.dev.gfmachado.nexopublico.application.usecases.cases.accounts.StartPasswordRecoveryUsecase;
import br.dev.gfmachado.nexopublico.application.usecases.cases.accounts.StartEmailChangeUsecase;
import br.dev.gfmachado.nexopublico.application.usecases.cases.accounts.ListSessionsUsecase;
import br.dev.gfmachado.nexopublico.application.usecases.cases.accounts.SignOutUsecase;
import br.dev.gfmachado.nexopublico.core.rule.IpAddress;
import br.dev.gfmachado.nexopublico.presentation.api.InternalAccountApi;
import br.dev.gfmachado.nexopublico.presentation.mapping.AccountMapper;
import br.dev.gfmachado.nexopublico.presentation.mapping.Dates;
import br.dev.gfmachado.nexopublico.presentation.response.AccountResponse;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@ConditionalOnProperty(name = "nexopublico.contas.habilitado", havingValue = "true")
public class InternalAccountController implements InternalAccountApi {

    static final int USAGE_WINDOW_DAYS = 30;

    private final AccountsService contas;
    private final AlertsService alertas;
    private final ReportsService relatorios;
    private final ApiKeysService chaves;

    public InternalAccountController(AccountsService contas, AlertsService alertas, ReportsService relatorios, ApiKeysService chaves) {
        this.contas = contas;
        this.alertas = alertas;
        this.relatorios = relatorios;
        this.chaves = chaves;
    }

    @Override
    public ResponseEntity<Void> registration(Registration c) {
        contas.startRegistration(new StartRegistrationUsecase.Input(c.email(), c.senha(), c.nome(), c.nascimento(), c.uf(), c.perfil(),
                Boolean.TRUE.equals(c.aceite()), ipKey(c.ip()), Dates.hoje()));
        return ResponseEntity.accepted().build();
    }

    @Override
    public AccountResponse.OpenSession confirmRegistration(ConfirmRegistration c) {
        return AccountMapper.sessao(contas.confirmRegistration(new ConfirmRegistrationUsecase.Input(c.email(), c.codigo(), c.userAgent())));
    }

    @Override
    public AccountResponse.OpenSession entry(SignIn e) {
        return AccountMapper.sessao(contas.signIn(new SignInUsecase.Input(e.email(), e.senha(), ipKey(e.ip()), e.userAgent())));
    }

    @Override
    public AccountResponse.User sessao(Session s) {
        return AccountMapper.usuario(contas.requireSession(s.sessao()));
    }

    @Override
    public ResponseEntity<Void> perfil(Profile p) {
        long id = contas.requireSession(p.sessao()).id();
        contas.updateProfile(new UpdateProfileUsecase.Input(id, p.nome(), p.nascimento(), p.uf(), p.perfil(), Boolean.TRUE.equals(p.aceite()), Dates.hoje()));
        return ResponseEntity.noContent().build();
    }

    @Override
    public ResponseEntity<Void> signOut(SignOut s) {
        contas.signOut(new SignOutUsecase.Input(s.sessao(), s.todas()));
        return ResponseEntity.noContent().build();
    }

    @Override
    public List<AccountResponse.ListedSession> sessoes(Session s) {
        long id = contas.requireSession(s.sessao()).id();
        return contas.sessoes(new ListSessionsUsecase.Input(id, s.sessao())).stream().map(AccountMapper::sessao).toList();
    }

    @Override
    public ResponseEntity<Void> endSession(EndSession e) {
        long id = contas.requireSession(e.sessao()).id();
        contas.endSession(new EndSessionUsecase.Input(id, e.id()));
        return ResponseEntity.noContent().build();
    }

    @Override
    public ResponseEntity<Void> recoverPassword(Recovery r) {
        contas.startRecovery(new StartPasswordRecoveryUsecase.Input(r.email(), ipKey(r.ip())));
        return ResponseEntity.accepted().build();
    }

    @Override
    public ResponseEntity<Void> confirmRecovery(ConfirmRecovery c) {
        contas.confirmRecovery(new ConfirmPasswordRecoveryUsecase.Input(c.email(), c.codigo(), c.novaSenha()));
        return ResponseEntity.noContent().build();
    }

    @Override
    public ResponseEntity<Void> changeEmail(EmailChange t) {
        long id = contas.requireSession(t.sessao()).id();
        contas.startEmailChange(new StartEmailChangeUsecase.Input(id, t.senha(), t.novoEmail(), ipKey(t.ip())));
        return ResponseEntity.accepted().build();
    }

    @Override
    public ResponseEntity<Void> confirmEmailChange(Code c) {
        long id = contas.requireSession(c.sessao()).id();
        contas.confirmEmailChange(new ConfirmEmailChangeUsecase.Input(id, c.codigo()));
        return ResponseEntity.noContent().build();
    }

    @Override
    public ResponseEntity<Void> remove(AccountDeletion e) {
        long id = contas.requireSession(e.sessao()).id();
        contas.startDeletion(new StartAccountDeletionUsecase.Input(id, e.senha(), ipKey(e.ip())));
        return ResponseEntity.accepted().build();
    }

    @Override
    public ResponseEntity<Void> confirmDeletion(Code c) {
        long id = contas.requireSession(c.sessao()).id();
        contas.confirmDeletion(new ConfirmAccountDeletionUsecase.Input(id, c.codigo()));
        return ResponseEntity.noContent().build();
    }

    @Override
    public AccountResponse.Following follows(Session s) {
        return AccountMapper.following(alertas.follows(contas.requireSession(s.sessao()).id()));
    }

    @Override
    public ResponseEntity<Void> follow(Item i) {
        long id = contas.requireSession(i.sessao()).id();
        alertas.follow(new FollowUsecase.Input(id, i.tipo(), i.alvo()));
        return ResponseEntity.noContent().build();
    }

    @Override
    public ResponseEntity<Void> unfollow(Item i) {
        long id = contas.requireSession(i.sessao()).id();
        alertas.unfollow(new UnfollowUsecase.Input(id, i.tipo(), i.alvo()));
        return ResponseEntity.noContent().build();
    }

    @Override
    public ResponseEntity<Void> frequencia(Frequency f) {
        long id = contas.requireSession(f.sessao()).id();
        alertas.setFrequency(new SetAlertFrequencyUsecase.Input(id, f.frequencia()));
        return ResponseEntity.noContent().build();
    }

    @Override
    public ResponseEntity<Void> unsubscription(Unsubscribe d) {
        alertas.unsubscribe(new UnsubscribeUsecase.Input(d.usuario(), d.token()));
        return ResponseEntity.noContent().build();
    }

    @Override
    public List<AccountResponse.ReportSummary> relatorios(Session s) {
        return relatorios.list(contas.requireSession(s.sessao()).id()).stream().map(AccountMapper::report).toList();
    }

    @Override
    public AccountResponse.ReportSummary saveReport(NewReport r) {
        long usuario = contas.requireSession(r.sessao()).id();
        List<Report.DataSlice> recortes = r.recortes() == null ? List.of()
                : r.recortes().stream().map(x -> new Report.DataSlice(x.fonte(), x.carga())).toList();
        long id = relatorios.save(new SaveReportUsecase.Input(usuario, r.titulo(), r.pedido(), recortes, r.modelo(), r.esforco(),
                r.versaoSistema(), r.texto(), r.uso()));
        return AccountMapper.report(new Report.Summary(id, null, r.modelo(), null));
    }

    @Override
    public AccountResponse.SavedReport openReport(ReportId r) {
        long usuario = contas.requireSession(r.sessao()).id();
        return AccountMapper.report(relatorios.open(new OpenReportUsecase.Input(usuario, r.id())));
    }

    @Override
    public ResponseEntity<Void> deleteReport(ReportId r) {
        long usuario = contas.requireSession(r.sessao()).id();
        relatorios.remove(new DeleteReportUsecase.Input(usuario, r.id()));
        return ResponseEntity.noContent().build();
    }

    @Override
    public List<AccountResponse.ApiKey> chaves(Session s) {
        return chaves.list(contas.requireSession(s.sessao()).id()).stream().map(AccountMapper::chave).toList();
    }

    @Override
    public AccountResponse.CreatedKey createKey(NewApiKey c) {
        var created = chaves.create(new CreateApiKeyUsecase.Input(contas.requireSession(c.sessao()).id(), c.nome()));
        return new AccountResponse.CreatedKey(created.id(), created.chave(), created.prefixo());
    }

    @Override
    public ResponseEntity<Void> revokeKey(KeyId c) {
        chaves.revoke(new RevokeApiKeyUsecase.Input(contas.requireSession(c.sessao()).id(), c.id()));
        return ResponseEntity.noContent().build();
    }

    /** Usage das chaves de API na janela de {@value #JANELA_USO_DIAS} dias (página de uso da conta). */
    @Override
    public AccountResponse.AccountUsage uso(Session s) {
        long id = contas.requireSession(s.sessao()).id();
        java.time.LocalDate desde = java.time.LocalDate.now(java.time.ZoneOffset.UTC).minusDays(USAGE_WINDOW_DAYS - 1L);
        return AccountMapper.uso(chaves.list(id), chaves.uso(id, desde), USAGE_WINDOW_DAYS);
    }

    @Override
    public AccountResponse.Data export(Session s) {
        long id = contas.requireSession(s.sessao()).id();
        List<Report> saved = relatorios.list(id).stream()
                .map(r -> relatorios.open(new OpenReportUsecase.Input(id, r.id()))).toList();
        return AccountMapper.dados(contas.export(id), alertas.follows(id), saved, chaves.list(id));
    }

    /** Chave de IP como nos demais limites (IPv6 por /64); vazio vira null (sem limite por IP). */
    private static String ipKey(String ip) {
        return ip == null || ip.isBlank() ? null : IpAddress.chave(ip.strip());
    }
}
