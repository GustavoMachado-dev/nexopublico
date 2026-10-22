package br.dev.gfmachado.nexopublico.presentation.controller;

import br.dev.gfmachado.nexopublico.application.service.ContasService;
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

    private final ContasService contas;

    public ContaInternaController(ContasService contas) {
        this.contas = contas;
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
    public ContaResponse.Dados exportar(Sessao s) {
        return ContaMapper.dados(contas.exportar(contas.exigirSessao(s.sessao()).id()));
    }

    /** Chave de IP como nos demais limites (IPv6 por /64); vazio vira null (sem limite por IP). */
    private static String chaveIp(String ip) {
        return ip == null || ip.isBlank() ? null : EnderecoIp.chave(ip.strip());
    }
}
