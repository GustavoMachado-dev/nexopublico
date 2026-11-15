package br.dev.gfmachado.nexopublico.presentation.mapping;

import br.dev.gfmachado.nexopublico.application.usecases.cases.alertas.ListarSeguimentosUsecase;
import br.dev.gfmachado.nexopublico.application.usecases.cases.contas.ExportarDadosContaUsecase;
import br.dev.gfmachado.nexopublico.application.usecases.cases.contas.ListarSessoesUsecase;
import br.dev.gfmachado.nexopublico.application.usecases.cases.contas.SessoesConta;
import br.dev.gfmachado.nexopublico.core.model.ChaveApi;
import br.dev.gfmachado.nexopublico.core.model.Relatorio;
import br.dev.gfmachado.nexopublico.core.model.Usuario;
import br.dev.gfmachado.nexopublico.core.port.conta.UsoChaveApiPorta;
import br.dev.gfmachado.nexopublico.core.rule.PoliticaPrivacidade;
import br.dev.gfmachado.nexopublico.presentation.response.ContaResponse;

import java.time.OffsetDateTime;
import java.time.ZoneOffset;

public final class ContaMapper {

    private ContaMapper() {}

    public static ContaResponse.Usuario usuario(Usuario u) {
        var p = u.perfil();
        return new ContaResponse.Usuario(u.id(), u.email(), u.criadoEm(),
                p == null ? null : new ContaResponse.Perfil(p.nome(), p.nascimento(), p.uf(), p.perfil().name()),
                !PoliticaPrivacidade.aceiteVigente(u.aceiteVersao()), u.aceiteVersao(), u.aceiteEm());
    }

    public static ContaResponse.SessaoAberta sessao(SessoesConta.SessaoAberta s) {
        return new ContaResponse.SessaoAberta(s.token(), s.expiraEm(), usuario(s.usuario()));
    }

    public static ContaResponse.SessaoListada sessao(ListarSessoesUsecase.Sessao s) {
        return new ContaResponse.SessaoListada(s.id(), s.descricao(), s.criadaEm(), s.expiraEm(), s.atual());
    }

    public static ContaResponse.Seguindo seguindo(ListarSeguimentosUsecase.Seguindo s) {
        return new ContaResponse.Seguindo(s.frequencia().name(),
                s.itens().stream().map(i -> new ContaResponse.ItemSeguido(i.tipo().name(), i.alvo(), i.nome(), i.criadoEm())).toList(),
                s.maximo());
    }

    public static ContaResponse.RelatorioResumo relatorio(Relatorio.Resumo r) {
        return new ContaResponse.RelatorioResumo(r.id(), r.titulo(), r.modelo(), r.criadoEm());
    }

    public static ContaResponse.RelatorioSalvo relatorio(Relatorio r) {
        return new ContaResponse.RelatorioSalvo(r.id(), r.titulo(), r.pedido(),
                r.recortes().stream().map(x -> new ContaResponse.Recorte(x.fonte(), x.carga())).toList(), r.modelo(), r.esforco(),
                r.versaoSistema(), r.texto(), r.uso(), r.criadoEm());
    }

    public static ContaResponse.ChaveApi chave(ChaveApi c) {
        return new ContaResponse.ChaveApi(c.id(), c.nome(), c.prefixo(), c.criadaEm(), c.ultimoUso());
    }

    /** Painel de uso: cada chave ativa com seu total e a série por dia (da janela); o total da conta é a soma delas. */
    public static ContaResponse.UsoConta uso(java.util.List<ChaveApi> chaves,
                                             java.util.List<UsoChaveApiPorta.DiaDeChave> dias, int janela) {
        java.util.Map<Long, java.util.List<ContaResponse.UsoDia>> porChave = new java.util.HashMap<>();
        for (UsoChaveApiPorta.DiaDeChave d : dias) {
            porChave.computeIfAbsent(d.chaveId(), k -> new java.util.ArrayList<>())
                    .add(new ContaResponse.UsoDia(d.dia().toString(), d.requisicoes()));
        }
        long[] total = {0};
        java.util.List<ContaResponse.UsoChave> lista = chaves.stream().map(c -> {
            java.util.List<ContaResponse.UsoDia> serie = porChave.getOrDefault(c.id(), java.util.List.of());
            long t = serie.stream().mapToLong(ContaResponse.UsoDia::requisicoes).sum();
            total[0] += t;
            return new ContaResponse.UsoChave(c.id(), c.nome(), c.prefixo(), t, serie);
        }).toList();
        return new ContaResponse.UsoConta(janela, total[0], lista);
    }

    public static ContaResponse.Dados dados(ExportarDadosContaUsecase.Dados d, ListarSeguimentosUsecase.Seguindo alertas,
                                            java.util.List<Relatorio> relatorios, java.util.List<ChaveApi> chaves) {
        return new ContaResponse.Dados(OffsetDateTime.now(ZoneOffset.UTC), usuario(d.usuario()), d.usuario().ultimaEntrada(),
                d.sessoes().stream().map(ContaMapper::sessao).toList(), seguindo(alertas),
                relatorios.stream().map(ContaMapper::relatorio).toList(), chaves.stream().map(ContaMapper::chave).toList(),
                "Dados pessoais guardados pelo NexoPúblico para esta conta. A senha é guardada só como hash (Argon2id) e não "
                        + "pode ser exportada; os tokens de sessão, só como SHA-256.");
    }
}
