package br.dev.gfmachado.nexopublico.presentation.mapping;

import br.dev.gfmachado.nexopublico.core.model.Page;
import br.dev.gfmachado.nexopublico.core.model.VotingOutcome;
import br.dev.gfmachado.nexopublico.core.model.query.Refs;
import br.dev.gfmachado.nexopublico.core.rule.Percentage;
import br.dev.gfmachado.nexopublico.presentation.response.Common;
import br.dev.gfmachado.nexopublico.presentation.response.PageResponse;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.function.Function;

/** Conversões comuns aos mappers HTTP. */
public final class Conversions {

    /** Padrão das fotos oficiais da Câmara. */
    static final String PHOTO_URL = "https://www.camara.leg.br/internet/deputado/bandep/%d.jpg";

    private Conversions() {}

    /** Centavos → reais com 2 casas, sem erro de ponto flutuante. */
    public static BigDecimal brl(long centavos) {
        return BigDecimal.valueOf(centavos, 2);
    }

    public static BigDecimal brl(Long centavos) {
        return centavos == null ? null : brl(centavos.longValue());
    }

    public static Common.Indicator indicator(long parte, long total) {
        return new Common.Indicator(Percentage.from(parte, total), parte, total);
    }

    public static String urlFoto(int deputadoId) {
        return PHOTO_URL.formatted(deputadoId);
    }

    /** Result da votação ({@link VotingOutcome}) pelo nome, ou null. */
    public static String resultado(Boolean aprovada, String descricao) {
        VotingOutcome r = VotingOutcome.from(aprovada, descricao);
        return r == null ? null : r.name();
    }

    public static Long daysSince(LocalDateTime moment) {
        return moment == null ? null : Duration.between(moment, LocalDateTime.now()).toDays();
    }

    public static <T, R> PageResponse<R> pagina(Page<T> p, Function<T, R> conversion) {
        return new PageResponse<>(p.itens().stream().map(conversion).toList(), p.pagina(), p.size(), p.total(),
                p.totalPaginas());
    }

    static Common.LegislativeProposalRef proposicao(Refs.LegislativeProposalRef r) {
        return r == null ? null : new Common.LegislativeProposalRef(r.id(), r.titulo(), r.ementa());
    }

    static Common.LegislativeBodyRef orgao(Refs.LegislativeBodyRef r) {
        return r == null ? null : new Common.LegislativeBodyRef(r.id(), r.sigla(), r.nome());
    }

    static Common.DeputyRef deputado(Refs.DeputyRef r) {
        return r == null ? null : new Common.DeputyRef(r.id(), r.nome(), r.partido(), r.uf());
    }

    static Common.Item item(Refs.Item i) {
        return new Common.Item(i.id(), i.sigla(), i.nome());
    }
}
