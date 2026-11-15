package br.dev.gfmachado.nexopublico.application.usecases.cases.accounts;

import br.dev.gfmachado.nexopublico.application.usecases.contracts.Usecase;
import br.dev.gfmachado.nexopublico.core.model.AccountFeatureUsage;
import br.dev.gfmachado.nexopublico.core.port.account.UserPort;
import br.dev.gfmachado.nexopublico.core.rule.PublishedGroups;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.util.Arrays;
import java.util.List;
import java.util.Map;

/**
 * Público cadastrado, por UF, faixa etária e perfil de uso, só em grupos de pelo menos {@value #MINIMO} contas
 * (PublishedGroups). Conta só contas com perfil completo.
 *
 * Métricas de uso: o mesmo recorte entre as contas que usam cada funcionalidade (AccountFeatureUsage), com o mesmo limiar.
 * Uma funcionalidade com menos de {@value #MINIMO} contas não publica nem o total.
 */
@Component
public class QueryPublicUsageUsecase implements Usecase<LocalDate, QueryPublicUsageUsecase.PublicStats> {

    public static final int MINIMO = 5;

    /** @param total Null quando há menos de {@value #MINIMO} contas: nada é publicado. */
    public record PublicStats(Long total, List<PublishedGroups.Group> porUf, List<PublishedGroups.Group> porFaixa,
                          List<PublishedGroups.Group> porPerfil, List<Usage> uso) {}

    /** @param contas Null com menos de {@value #MINIMO} contas usando a funcionalidade. */
    public record Usage(AccountFeatureUsage acao, Long contas, List<PublishedGroups.Group> porUf, List<PublishedGroups.Group> porFaixa,
                      List<PublishedGroups.Group> porPerfil) {}

    private final UserPort usuarios;

    public QueryPublicUsageUsecase(UserPort usuarios) {
        this.usuarios = usuarios;
    }

    @Override
    public PublicStats executar(LocalDate hoje) {
        Map<String, Long> uf = usuarios.contarPor("uf", hoje);
        long total = uf.values().stream().mapToLong(Long::longValue).sum();
        if (total < MINIMO) return new PublicStats(null, List.of(), List.of(), List.of(), List.of());
        List<Usage> uso = Arrays.stream(AccountFeatureUsage.values()).map(a -> uso(a, hoje)).toList();
        return new PublicStats(total, PublishedGroups.publicar(uf, MINIMO),
                PublishedGroups.publicar(usuarios.contarPor("faixa", hoje), MINIMO),
                PublishedGroups.publicar(usuarios.contarPor("perfil", hoje), MINIMO), uso);
    }

    private Usage uso(AccountFeatureUsage acao, LocalDate hoje) {
        Map<String, Long> uf = usuarios.contarPor("uf", hoje, acao);
        long contas = uf.values().stream().mapToLong(Long::longValue).sum();
        if (contas < MINIMO) return new Usage(acao, null, List.of(), List.of(), List.of());
        return new Usage(acao, contas, PublishedGroups.publicar(uf, MINIMO),
                PublishedGroups.publicar(usuarios.contarPor("faixa", hoje, acao), MINIMO),
                PublishedGroups.publicar(usuarios.contarPor("perfil", hoje, acao), MINIMO));
    }
}
