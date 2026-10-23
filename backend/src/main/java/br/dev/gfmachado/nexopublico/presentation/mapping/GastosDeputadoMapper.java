package br.dev.gfmachado.nexopublico.presentation.mapping;

import br.dev.gfmachado.nexopublico.application.dto.GastosDeputadoFiltroDTO;
import br.dev.gfmachado.nexopublico.application.dto.GastosDeputadoResultadoDTO;
import br.dev.gfmachado.nexopublico.core.model.Despesa;
import br.dev.gfmachado.nexopublico.core.model.DespesaAvaliada;
import br.dev.gfmachado.nexopublico.core.model.Pagina;
import br.dev.gfmachado.nexopublico.presentation.request.GastosDeputadoRequest;
import br.dev.gfmachado.nexopublico.presentation.response.GastosDeputadoResponse;
import br.dev.gfmachado.nexopublico.presentation.response.PaginaResponse;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.stream.IntStream;

/** GastosDeputadoRequest → GastosDeputadoFiltroDTO e GastosDeputadoResultadoDTO → GastosDeputadoResponse. */
@Component
public class GastosDeputadoMapper {

    static final int PAGINA_PADRAO = 1;
    static final int ITENS_PADRAO = 20;

    private final PeriodosPadrao padrao;

    public GastosDeputadoMapper(PeriodosPadrao padrao) {
        this.padrao = padrao;
    }

    public GastosDeputadoFiltroDTO toDto(int idCamara, GastosDeputadoRequest r) {
        return new GastosDeputadoFiltroDTO(
                idCamara,
                r.ano() != null ? r.ano() : padrao.anoDespesas(),
                r.mes(),
                r.categoria(),
                r.pagina() != null ? r.pagina() : PAGINA_PADRAO,
                r.itens() != null ? r.itens() : ITENS_PADRAO);
    }

    public GastosDeputadoResponse toResponse(GastosDeputadoResultadoDTO r) {
        Pagina<DespesaAvaliada> p = r.lancamentosPagina();
        return new GastosDeputadoResponse(
                new GastosDeputadoResponse.Deputado(r.deputado().idCamara(), r.deputado().nomeParlamentar()),
                new GastosDeputadoResponse.Periodo(r.ano(), r.mes()),
                new GastosDeputadoResponse.Resumo(
                        reais(r.totalLiquido()), r.lancamentos(),
                        r.medianaCamaraAnual() == null ? null : reais(r.medianaCamaraAnual())),
                r.porCategoria().stream()
                        .map(c -> new GastosDeputadoResponse.Categoria(
                                c.tipoDespesaId(), c.categoria(), reais(c.totalLiquido()), c.lancamentos()))
                        .toList(),
                IntStream.range(0, r.porMes().size())
                        .mapToObj(i -> new GastosDeputadoResponse.ValorMes(i + 1, reais(r.porMes().get(i))))
                        .toList(),
                new PaginaResponse<>(
                        p.itens().stream().map(GastosDeputadoMapper::lancamento).toList(),
                        p.pagina(), p.tamanho(), p.total(), p.totalPaginas()));
    }

    private static GastosDeputadoResponse.Lancamento lancamento(DespesaAvaliada a) {
        Despesa d = a.despesa();
        return new GastosDeputadoResponse.Lancamento(
                d.dataDocumento(), d.mes(), d.tipoDespesaId(), d.categoria(), d.fornecedor(), d.cnpjCpf(),
                d.numDocumento(), reais(d.valorDocumento()), reais(d.valorGlosa()), reais(d.valorLiquido()),
                d.urlDocumento(), a.acimaDoPadrao());
    }

    /** Centavos → reais com 2 casas, sem erro de ponto flutuante. */
    static BigDecimal reais(long centavos) {
        return BigDecimal.valueOf(centavos, 2);
    }
}
