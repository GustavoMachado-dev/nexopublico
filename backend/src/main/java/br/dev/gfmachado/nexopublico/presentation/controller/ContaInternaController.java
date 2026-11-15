package br.dev.gfmachado.nexopublico.presentation.controller;

import br.dev.gfmachado.nexopublico.application.service.AlertasService;
import br.dev.gfmachado.nexopublico.application.service.ChavesApiService;
import br.dev.gfmachado.nexopublico.application.service.ContasService;
import br.dev.gfmachado.nexopublico.application.usecases.cases.chaves.CriarChaveApiUsecase;
import br.dev.gfmachado.nexopublico.application.usecases.cases.chaves.RevogarChaveApiUsecase;
import br.dev.gfmachado.nexopublico.application.service.RelatoriosService;
import br.dev.gfmachado.nexopublico.application.usecases.cases.relatorios.AbrirRelatorioUsecase;
import br.dev.gfmachado.nexopublico.application.usecases.cases.relatorios.ExcluirRelatorioUsecase;
import br.dev.gfmachado.nexopublico.application.usecases.cases.relatorios.SalvarRelatorioUsecase;
import br.dev.gfmachado.nexopublico.core.model.Relatorio;
import br.dev.gfmachado.nexopublico.application.usecases.cases.alertas.DefinirFrequenciaUsecase;
import br.dev.gfmachado.nexopublico.application.usecases.cases.alertas.DeixarDeSeguirUsecase;
import br.dev.gfmachado.nexopublico.application.usecases.cases.alertas.DescadastrarUsecase;
import br.dev.gfmachado.nexopublico.application.usecases.cases.alertas.SeguirUsecase;
import br.dev.gfmachado.nexopublico.application.usecases.cases.contas.AtualizarPerfilUsecase;
import br.dev.gfmachado.nexopublico.application.usecases.cases.contas.ConfirmarCadastroUsecase;
import br.dev.gfmachado.nexopublico.application.usecases.cases.contas.ConfirmarExclusaoUsecase;
import br.dev.gfmachado.nexopublico.application.usecases.cases.contas.ConfirmarRecuperacaoUsecase;
import br.dev.gfmachado.nexopublico.application.usecases.cases.contas.ConfirmarTrocaEmailUsecase;
import br.dev.gfmachado.nexopublico.application.usecases.cases.contas.EncerrarSessaoUsecase;
import br.dev.gfmachado.nexopublico.application.usecases.cases.contas.EntrarUsecase;
import br.dev.gfmachado.nexopublico.application.usecases.cases.contas.IniciarCadastroUsecase;
import br.dev.gfmachado.nexopublico.application.usecases.cases.contas.IniciarExclusaoUsecase;
import br.dev.gfmachado.nexopublico.application.usecases.cases.contas.IniciarRecuperacaoUsecase;
import br.dev.gfmachado.nexopublico.application.usecases.cases.contas.IniciarTrocaEmailUsecase;
import br.dev.gfmachado.nexopublico.application.usecases.cases.contas.ListarSessoesUsecase;
import br.dev.gfmachado.nexopublico.application.usecases.cases.contas.SairUsecase;
import br.dev.gfmachado.nexopublico.core.rule.EnderecoIp;
import br.dev.gfmachado.nexopublico.presentation.api.ContaInternaApi;
import br.dev.gfmachado.nexopublico.presentation.mapping.ContaMapper;
import br.dev.gfmachado.nexopublico.presentation.mapping.Datas;
import br.dev.gfmachado.nexopublico.presentation.response.ContaResponse;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@ConditionalOnProperty(name = "nexopublico.contas.habilitado", havingValue = "true")
public class ContaInternaController implements ContaInternaApi {

    static final int JANELA_USO_DIAS = 30;

    private final ContasService contas;
    private final AlertasService alertas;
    private final RelatoriosService relatorios;
    private final ChavesApiService chaves;

    public ContaInternaController(ContasService contas, AlertasService alertas, RelatoriosService relatorios, ChavesApiService chaves) {
        this.contas = contas;
        this.alertas = alertas;
        this.relatorios = relatorios;
        this.chaves = chaves;
    }

    @Override
    public ResponseEntity<Void> cadastro(Cadastro c) {
        contas.iniciarCadastro(new IniciarCadastroUsecase.Pedido(c.email(), c.senha(), c.nome(), c.nascimento(), c.uf(), c.perfil(),
                Boolean.TRUE.equals(c.aceite()), chaveIp(c.ip()), Datas.hoje()));
        return ResponseEntity.accepted().build();
    }

    @Override
    public ContaResponse.SessaoAberta confirmarCadastro(ConfirmarCadastro c) {
        return ContaMapper.sessao(contas.confirmarCadastro(new ConfirmarCadastroUsecase.Pedido(c.email(), c.codigo(), c.userAgent())));
    }

    @Override
    public ContaResponse.SessaoAberta entrada(Entrada e) {
        return ContaMapper.sessao(contas.entrar(new EntrarUsecase.Pedido(e.email(), e.senha(), chaveIp(e.ip()), e.userAgent())));
    }

    @Override
    public ContaResponse.Usuario sessao(Sessao s) {
        return ContaMapper.usuario(contas.exigirSessao(s.sessao()));
    }

    @Override
    public ResponseEntity<Void> perfil(Perfil p) {
        long id = contas.exigirSessao(p.sessao()).id();
        contas.atualizarPerfil(new AtualizarPerfilUsecase.Pedido(id, p.nome(), p.nascimento(), p.uf(), p.perfil(), Boolean.TRUE.equals(p.aceite()), Datas.hoje()));
        return ResponseEntity.noContent().build();
    }

    @Override
    public ResponseEntity<Void> sair(Sair s) {
        contas.sair(new SairUsecase.Pedido(s.sessao(), s.todas()));
        return ResponseEntity.noContent().build();
    }

    @Override
    public List<ContaResponse.SessaoListada> sessoes(Sessao s) {
        long id = contas.exigirSessao(s.sessao()).id();
        return contas.sessoes(new ListarSessoesUsecase.Pedido(id, s.sessao())).stream().map(ContaMapper::sessao).toList();
    }

    @Override
    public ResponseEntity<Void> encerrarSessao(EncerrarSessao e) {
        long id = contas.exigirSessao(e.sessao()).id();
        contas.encerrarSessao(new EncerrarSessaoUsecase.Pedido(id, e.id()));
        return ResponseEntity.noContent().build();
    }

    @Override
    public ResponseEntity<Void> recuperarSenha(Recuperacao r) {
        contas.iniciarRecuperacao(new IniciarRecuperacaoUsecase.Pedido(r.email(), chaveIp(r.ip())));
        return ResponseEntity.accepted().build();
    }

    @Override
    public ResponseEntity<Void> confirmarRecuperacao(ConfirmarRecuperacao c) {
        contas.confirmarRecuperacao(new ConfirmarRecuperacaoUsecase.Pedido(c.email(), c.codigo(), c.novaSenha()));
        return ResponseEntity.noContent().build();
    }

    @Override
    public ResponseEntity<Void> trocarEmail(TrocaEmail t) {
        long id = contas.exigirSessao(t.sessao()).id();
        contas.iniciarTrocaEmail(new IniciarTrocaEmailUsecase.Pedido(id, t.senha(), t.novoEmail(), chaveIp(t.ip())));
        return ResponseEntity.accepted().build();
    }

    @Override
    public ResponseEntity<Void> confirmarTrocaEmail(Codigo c) {
        long id = contas.exigirSessao(c.sessao()).id();
        contas.confirmarTrocaEmail(new ConfirmarTrocaEmailUsecase.Pedido(id, c.codigo()));
        return ResponseEntity.noContent().build();
    }

    @Override
    public ResponseEntity<Void> excluir(Exclusao e) {
        long id = contas.exigirSessao(e.sessao()).id();
        contas.iniciarExclusao(new IniciarExclusaoUsecase.Pedido(id, e.senha(), chaveIp(e.ip())));
        return ResponseEntity.accepted().build();
    }

    @Override
    public ResponseEntity<Void> confirmarExclusao(Codigo c) {
        long id = contas.exigirSessao(c.sessao()).id();
        contas.confirmarExclusao(new ConfirmarExclusaoUsecase.Pedido(id, c.codigo()));
        return ResponseEntity.noContent().build();
    }

    @Override
    public ContaResponse.Seguindo seguimentos(Sessao s) {
        return ContaMapper.seguindo(alertas.seguimentos(contas.exigirSessao(s.sessao()).id()));
    }

    @Override
    public ResponseEntity<Void> seguir(Item i) {
        long id = contas.exigirSessao(i.sessao()).id();
        alertas.seguir(new SeguirUsecase.Pedido(id, i.tipo(), i.alvo()));
        return ResponseEntity.noContent().build();
    }

    @Override
    public ResponseEntity<Void> deixarDeSeguir(Item i) {
        long id = contas.exigirSessao(i.sessao()).id();
        alertas.deixarDeSeguir(new DeixarDeSeguirUsecase.Pedido(id, i.tipo(), i.alvo()));
        return ResponseEntity.noContent().build();
    }

    @Override
    public ResponseEntity<Void> frequencia(Frequencia f) {
        long id = contas.exigirSessao(f.sessao()).id();
        alertas.definirFrequencia(new DefinirFrequenciaUsecase.Pedido(id, f.frequencia()));
        return ResponseEntity.noContent().build();
    }

    @Override
    public ResponseEntity<Void> descadastro(Descadastro d) {
        alertas.descadastrar(new DescadastrarUsecase.Pedido(d.usuario(), d.token()));
        return ResponseEntity.noContent().build();
    }

    @Override
    public List<ContaResponse.RelatorioResumo> relatorios(Sessao s) {
        return relatorios.listar(contas.exigirSessao(s.sessao()).id()).stream().map(ContaMapper::relatorio).toList();
    }

    @Override
    public ContaResponse.RelatorioResumo salvarRelatorio(NovoRelatorio r) {
        long usuario = contas.exigirSessao(r.sessao()).id();
        List<Relatorio.Recorte> recortes = r.recortes() == null ? List.of()
                : r.recortes().stream().map(x -> new Relatorio.Recorte(x.fonte(), x.carga())).toList();
        long id = relatorios.salvar(new SalvarRelatorioUsecase.Pedido(usuario, r.titulo(), r.pedido(), recortes, r.modelo(), r.esforco(),
                r.versaoSistema(), r.texto(), r.uso()));
        return ContaMapper.relatorio(new Relatorio.Resumo(id, null, r.modelo(), null));
    }

    @Override
    public ContaResponse.RelatorioSalvo abrirRelatorio(RelatorioId r) {
        long usuario = contas.exigirSessao(r.sessao()).id();
        return ContaMapper.relatorio(relatorios.abrir(new AbrirRelatorioUsecase.Pedido(usuario, r.id())));
    }

    @Override
    public ResponseEntity<Void> excluirRelatorio(RelatorioId r) {
        long usuario = contas.exigirSessao(r.sessao()).id();
        relatorios.excluir(new ExcluirRelatorioUsecase.Pedido(usuario, r.id()));
        return ResponseEntity.noContent().build();
    }

    @Override
    public List<ContaResponse.ChaveApi> chaves(Sessao s) {
        return chaves.listar(contas.exigirSessao(s.sessao()).id()).stream().map(ContaMapper::chave).toList();
    }

    @Override
    public ContaResponse.ChaveCriada criarChave(NovaChave c) {
        var criada = chaves.criar(new CriarChaveApiUsecase.Pedido(contas.exigirSessao(c.sessao()).id(), c.nome()));
        return new ContaResponse.ChaveCriada(criada.id(), criada.chave(), criada.prefixo());
    }

    @Override
    public ResponseEntity<Void> revogarChave(ChaveId c) {
        chaves.revogar(new RevogarChaveApiUsecase.Pedido(contas.exigirSessao(c.sessao()).id(), c.id()));
        return ResponseEntity.noContent().build();
    }

    /** Uso das chaves de API na janela de {@value #JANELA_USO_DIAS} dias (página de uso da conta). */
    @Override
    public ContaResponse.UsoConta uso(Sessao s) {
        long id = contas.exigirSessao(s.sessao()).id();
        java.time.LocalDate desde = java.time.LocalDate.now(java.time.ZoneOffset.UTC).minusDays(JANELA_USO_DIAS - 1L);
        return ContaMapper.uso(chaves.listar(id), chaves.uso(id, desde), JANELA_USO_DIAS);
    }

    @Override
    public ContaResponse.Dados exportar(Sessao s) {
        long id = contas.exigirSessao(s.sessao()).id();
        List<Relatorio> salvos = relatorios.listar(id).stream()
                .map(r -> relatorios.abrir(new AbrirRelatorioUsecase.Pedido(id, r.id()))).toList();
        return ContaMapper.dados(contas.exportar(id), alertas.seguimentos(id), salvos, chaves.listar(id));
    }

    /** Chave de IP como nos demais limites (IPv6 por /64); vazio vira null (sem limite por IP). */
    private static String chaveIp(String ip) {
        return ip == null || ip.isBlank() ? null : EnderecoIp.chave(ip.strip());
    }
}
