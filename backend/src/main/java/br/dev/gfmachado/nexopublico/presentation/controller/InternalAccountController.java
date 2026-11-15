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

    static final int JANELA_USO_DIAS = 30;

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
    public ResponseEntity<Void> cadastro(Registration c) {
        contas.iniciarCadastro(new StartRegistrationUsecase.Input(c.email(), c.senha(), c.nome(), c.nascimento(), c.uf(), c.perfil(),
                Boolean.TRUE.equals(c.aceite()), chaveIp(c.ip()), Dates.hoje()));
        return ResponseEntity.accepted().build();
    }

    @Override
    public AccountResponse.OpenSession confirmarCadastro(ConfirmRegistration c) {
        return AccountMapper.sessao(contas.confirmarCadastro(new ConfirmRegistrationUsecase.Input(c.email(), c.codigo(), c.userAgent())));
    }

    @Override
    public AccountResponse.OpenSession entrada(SignIn e) {
        return AccountMapper.sessao(contas.entrar(new SignInUsecase.Input(e.email(), e.senha(), chaveIp(e.ip()), e.userAgent())));
    }

    @Override
    public AccountResponse.User sessao(Session s) {
        return AccountMapper.usuario(contas.exigirSessao(s.sessao()));
    }

    @Override
    public ResponseEntity<Void> perfil(Profile p) {
        long id = contas.exigirSessao(p.sessao()).id();
        contas.atualizarPerfil(new UpdateProfileUsecase.Input(id, p.nome(), p.nascimento(), p.uf(), p.perfil(), Boolean.TRUE.equals(p.aceite()), Dates.hoje()));
        return ResponseEntity.noContent().build();
    }

    @Override
    public ResponseEntity<Void> sair(SignOut s) {
        contas.sair(new SignOutUsecase.Input(s.sessao(), s.todas()));
        return ResponseEntity.noContent().build();
    }

    @Override
    public List<AccountResponse.ListedSession> sessoes(Session s) {
        long id = contas.exigirSessao(s.sessao()).id();
        return contas.sessoes(new ListSessionsUsecase.Input(id, s.sessao())).stream().map(AccountMapper::sessao).toList();
    }

    @Override
    public ResponseEntity<Void> encerrarSessao(EndSession e) {
        long id = contas.exigirSessao(e.sessao()).id();
        contas.encerrarSessao(new EndSessionUsecase.Input(id, e.id()));
        return ResponseEntity.noContent().build();
    }

    @Override
    public ResponseEntity<Void> recuperarSenha(Recovery r) {
        contas.iniciarRecuperacao(new StartPasswordRecoveryUsecase.Input(r.email(), chaveIp(r.ip())));
        return ResponseEntity.accepted().build();
    }

    @Override
    public ResponseEntity<Void> confirmarRecuperacao(ConfirmRecovery c) {
        contas.confirmarRecuperacao(new ConfirmPasswordRecoveryUsecase.Input(c.email(), c.codigo(), c.novaSenha()));
        return ResponseEntity.noContent().build();
    }

    @Override
    public ResponseEntity<Void> trocarEmail(EmailChange t) {
        long id = contas.exigirSessao(t.sessao()).id();
        contas.iniciarTrocaEmail(new StartEmailChangeUsecase.Input(id, t.senha(), t.novoEmail(), chaveIp(t.ip())));
        return ResponseEntity.accepted().build();
    }

    @Override
    public ResponseEntity<Void> confirmarTrocaEmail(Code c) {
        long id = contas.exigirSessao(c.sessao()).id();
        contas.confirmarTrocaEmail(new ConfirmEmailChangeUsecase.Input(id, c.codigo()));
        return ResponseEntity.noContent().build();
    }

    @Override
    public ResponseEntity<Void> excluir(AccountDeletion e) {
        long id = contas.exigirSessao(e.sessao()).id();
        contas.iniciarExclusao(new StartAccountDeletionUsecase.Input(id, e.senha(), chaveIp(e.ip())));
        return ResponseEntity.accepted().build();
    }

    @Override
    public ResponseEntity<Void> confirmarExclusao(Code c) {
        long id = contas.exigirSessao(c.sessao()).id();
        contas.confirmarExclusao(new ConfirmAccountDeletionUsecase.Input(id, c.codigo()));
        return ResponseEntity.noContent().build();
    }

    @Override
    public AccountResponse.Following seguimentos(Session s) {
        return AccountMapper.seguindo(alertas.seguimentos(contas.exigirSessao(s.sessao()).id()));
    }

    @Override
    public ResponseEntity<Void> seguir(Item i) {
        long id = contas.exigirSessao(i.sessao()).id();
        alertas.seguir(new FollowUsecase.Input(id, i.tipo(), i.alvo()));
        return ResponseEntity.noContent().build();
    }

    @Override
    public ResponseEntity<Void> deixarDeSeguir(Item i) {
        long id = contas.exigirSessao(i.sessao()).id();
        alertas.deixarDeSeguir(new UnfollowUsecase.Input(id, i.tipo(), i.alvo()));
        return ResponseEntity.noContent().build();
    }

    @Override
    public ResponseEntity<Void> frequencia(Frequency f) {
        long id = contas.exigirSessao(f.sessao()).id();
        alertas.definirFrequencia(new SetAlertFrequencyUsecase.Input(id, f.frequencia()));
        return ResponseEntity.noContent().build();
    }

    @Override
    public ResponseEntity<Void> descadastro(Unsubscribe d) {
        alertas.descadastrar(new UnsubscribeUsecase.Input(d.usuario(), d.token()));
        return ResponseEntity.noContent().build();
    }

    @Override
    public List<AccountResponse.ReportSummary> relatorios(Session s) {
        return relatorios.listar(contas.exigirSessao(s.sessao()).id()).stream().map(AccountMapper::relatorio).toList();
    }

    @Override
    public AccountResponse.ReportSummary salvarRelatorio(NewReport r) {
        long usuario = contas.exigirSessao(r.sessao()).id();
        List<Report.DataSlice> recortes = r.recortes() == null ? List.of()
                : r.recortes().stream().map(x -> new Report.DataSlice(x.fonte(), x.carga())).toList();
        long id = relatorios.salvar(new SaveReportUsecase.Input(usuario, r.titulo(), r.pedido(), recortes, r.modelo(), r.esforco(),
                r.versaoSistema(), r.texto(), r.uso()));
        return AccountMapper.relatorio(new Report.Summary(id, null, r.modelo(), null));
    }

    @Override
    public AccountResponse.SavedReport abrirRelatorio(ReportId r) {
        long usuario = contas.exigirSessao(r.sessao()).id();
        return AccountMapper.relatorio(relatorios.abrir(new OpenReportUsecase.Input(usuario, r.id())));
    }

    @Override
    public ResponseEntity<Void> excluirRelatorio(ReportId r) {
        long usuario = contas.exigirSessao(r.sessao()).id();
        relatorios.excluir(new DeleteReportUsecase.Input(usuario, r.id()));
        return ResponseEntity.noContent().build();
    }

    @Override
    public List<AccountResponse.ApiKey> chaves(Session s) {
        return chaves.listar(contas.exigirSessao(s.sessao()).id()).stream().map(AccountMapper::chave).toList();
    }

    @Override
    public AccountResponse.CreatedKey criarChave(NewApiKey c) {
        var criada = chaves.criar(new CreateApiKeyUsecase.Input(contas.exigirSessao(c.sessao()).id(), c.nome()));
        return new AccountResponse.CreatedKey(criada.id(), criada.chave(), criada.prefixo());
    }

    @Override
    public ResponseEntity<Void> revogarChave(KeyId c) {
        chaves.revogar(new RevokeApiKeyUsecase.Input(contas.exigirSessao(c.sessao()).id(), c.id()));
        return ResponseEntity.noContent().build();
    }

    /** Usage das chaves de API na janela de {@value #JANELA_USO_DIAS} dias (página de uso da conta). */
    @Override
    public AccountResponse.AccountUsage uso(Session s) {
        long id = contas.exigirSessao(s.sessao()).id();
        java.time.LocalDate desde = java.time.LocalDate.now(java.time.ZoneOffset.UTC).minusDays(JANELA_USO_DIAS - 1L);
        return AccountMapper.uso(chaves.listar(id), chaves.uso(id, desde), JANELA_USO_DIAS);
    }

    @Override
    public AccountResponse.Data exportar(Session s) {
        long id = contas.exigirSessao(s.sessao()).id();
        List<Report> salvos = relatorios.listar(id).stream()
                .map(r -> relatorios.abrir(new OpenReportUsecase.Input(id, r.id()))).toList();
        return AccountMapper.dados(contas.exportar(id), alertas.seguimentos(id), salvos, chaves.listar(id));
    }

    /** Chave de IP como nos demais limites (IPv6 por /64); vazio vira null (sem limite por IP). */
    private static String chaveIp(String ip) {
        return ip == null || ip.isBlank() ? null : IpAddress.chave(ip.strip());
    }
}
