package br.dev.gfmachado.nexopublico.application.usecases.cases.contas;

import br.dev.gfmachado.nexopublico.application.usecases.contracts.Usecase;
import br.dev.gfmachado.nexopublico.core.model.AcaoConta;
import br.dev.gfmachado.nexopublico.core.port.conta.UsuarioPorta;
import br.dev.gfmachado.nexopublico.core.rule.GruposPublicados;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.util.Arrays;
import java.util.List;
import java.util.Map;

/**
 * Público cadastrado, por UF, faixa etária e perfil de uso, só em grupos de pelo menos {@value #MINIMO} contas
 * (GruposPublicados). Conta só contas com perfil completo.
 *
 * Métricas de uso: o mesmo recorte entre as contas que usam cada funcionalidade (AcaoConta), com o mesmo limiar.
 * Uma funcionalidade com menos de {@value #MINIMO} contas não publica nem o total.
 */
@Component
public class ConsultarPublicoUsecase implements Usecase<LocalDate, ConsultarPublicoUsecase.Publico> {

    public static final int MINIMO = 5;

    /** @param total Null quando há menos de {@value #MINIMO} contas: nada é publicado. */
    public record Publico(Long total, List<GruposPublicados.Grupo> porUf, List<GruposPublicados.Grupo> porFaixa,
                          List<GruposPublicados.Grupo> porPerfil, List<Uso> uso) {}

    /** @param contas Null com menos de {@value #MINIMO} contas usando a funcionalidade. */
    public record Uso(AcaoConta acao, Long contas, List<GruposPublicados.Grupo> porUf, List<GruposPublicados.Grupo> porFaixa,
                      List<GruposPublicados.Grupo> porPerfil) {}

    private final UsuarioPorta usuarios;

    public ConsultarPublicoUsecase(UsuarioPorta usuarios) {
        this.usuarios = usuarios;
    }

    @Override
    public Publico executar(LocalDate hoje) {
        Map<String, Long> uf = usuarios.contarPor("uf", hoje);
        long total = uf.values().stream().mapToLong(Long::longValue).sum();
        if (total < MINIMO) return new Publico(null, List.of(), List.of(), List.of(), List.of());
        List<Uso> uso = Arrays.stream(AcaoConta.values()).map(a -> uso(a, hoje)).toList();
        return new Publico(total, GruposPublicados.publicar(uf, MINIMO),
                GruposPublicados.publicar(usuarios.contarPor("faixa", hoje), MINIMO),
                GruposPublicados.publicar(usuarios.contarPor("perfil", hoje), MINIMO), uso);
    }

    private Uso uso(AcaoConta acao, LocalDate hoje) {
        Map<String, Long> uf = usuarios.contarPor("uf", hoje, acao);
        long contas = uf.values().stream().mapToLong(Long::longValue).sum();
        if (contas < MINIMO) return new Uso(acao, null, List.of(), List.of(), List.of());
        return new Uso(acao, contas, GruposPublicados.publicar(uf, MINIMO),
                GruposPublicados.publicar(usuarios.contarPor("faixa", hoje, acao), MINIMO),
                GruposPublicados.publicar(usuarios.contarPor("perfil", hoje, acao), MINIMO));
    }
}
