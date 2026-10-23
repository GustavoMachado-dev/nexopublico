package br.dev.gfmachado.nexopublico.presentation.mapping;

import br.dev.gfmachado.nexopublico.core.model.Pagina;
import br.dev.gfmachado.nexopublico.core.model.ResultadoVotacao;
import br.dev.gfmachado.nexopublico.core.model.consulta.Refs;
import br.dev.gfmachado.nexopublico.core.rule.Percentual;
import br.dev.gfmachado.nexopublico.presentation.response.Comum;
import br.dev.gfmachado.nexopublico.presentation.response.PaginaResponse;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.function.Function;

/** Conversões comuns aos mappers HTTP. */
public final class Conversoes {

    /** Padrão das fotos oficiais da Câmara. */
    static final String URL_FOTO = "https://www.camara.leg.br/internet/deputado/bandep/%d.jpg";

    private Conversoes() {}

    /** Centavos → reais com 2 casas, sem erro de ponto flutuante. */
    public static BigDecimal reais(long centavos) {
        return BigDecimal.valueOf(centavos, 2);
    }

    public static BigDecimal reais(Long centavos) {
        return centavos == null ? null : reais(centavos.longValue());
    }

    public static Comum.Indicador indicador(long parte, long total) {
        return new Comum.Indicador(Percentual.de(parte, total), parte, total);
    }

    public static String urlFoto(int deputadoId) {
        return URL_FOTO.formatted(deputadoId);
    }

    /** Resultado da votação ({@link ResultadoVotacao}) pelo nome, ou null. */
    public static String resultado(Boolean aprovada, String descricao) {
        ResultadoVotacao r = ResultadoVotacao.de(aprovada, descricao);
        return r == null ? null : r.name();
    }

    public static Long diasDesde(LocalDateTime momento) {
        return momento == null ? null : Duration.between(momento, LocalDateTime.now()).toDays();
    }

    public static <T, R> PaginaResponse<R> pagina(Pagina<T> p, Function<T, R> conversao) {
        return new PaginaResponse<>(p.itens().stream().map(conversao).toList(), p.pagina(), p.tamanho(), p.total(),
                p.totalPaginas());
    }

    static Comum.ProposicaoRef proposicao(Refs.ProposicaoRef r) {
        return r == null ? null : new Comum.ProposicaoRef(r.id(), r.titulo(), r.ementa());
    }

    static Comum.OrgaoRef orgao(Refs.OrgaoRef r) {
        return r == null ? null : new Comum.OrgaoRef(r.id(), r.sigla(), r.nome());
    }

    static Comum.DeputadoRef deputado(Refs.DeputadoRef r) {
        return r == null ? null : new Comum.DeputadoRef(r.id(), r.nome(), r.partido(), r.uf());
    }

    static Comum.Item item(Refs.Item i) {
        return new Comum.Item(i.id(), i.sigla(), i.nome());
    }
}
