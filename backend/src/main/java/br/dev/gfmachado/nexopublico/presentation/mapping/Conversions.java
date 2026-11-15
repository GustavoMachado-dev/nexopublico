package br.dev.gfmachado.nexopublico.presentation.mapping;

import br.dev.gfmachado.nexopublico.core.model.Page;
import br.dev.gfmachado.nexopublico.core.model.VotingOutcome;
import br.dev.gfmachado.nexopublico.core.model.consulta.Refs;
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
    static final String URL_FOTO = "https://www.camara.leg.br/internet/deputado/bandep/%d.jpg";

    private Conversions() {}

    /** Centavos → reais com 2 casas, sem erro de ponto flutuante. */
    public static BigDecimal reais(long centavos) {
        return BigDecimal.valueOf(centavos, 2);
    }

    public static BigDecimal reais(Long centavos) {
        return centavos == null ? null : reais(centavos.longValue());
    }

    public static Common.Indicator indicador(long parte, long total) {
        return new Common.Indicator(Percentage.de(parte, total), parte, total);
    }

    public static String urlFoto(int deputadoId) {
        return URL_FOTO.formatted(deputadoId);
    }

    /** Result da votação ({@link VotingOutcome}) pelo nome, ou null. */
    public static String resultado(Boolean aprovada, String descricao) {
        VotingOutcome r = VotingOutcome.de(aprovada, descricao);
        return r == null ? null : r.name();
    }

    public static Long diasDesde(LocalDateTime momento) {
        return momento == null ? null : Duration.between(momento, LocalDateTime.now()).toDays();
    }

    public static <T, R> PageResponse<R> pagina(Page<T> p, Function<T, R> conversao) {
        return new PageResponse<>(p.itens().stream().map(conversao).toList(), p.pagina(), p.tamanho(), p.total(),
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
