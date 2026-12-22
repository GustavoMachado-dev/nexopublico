package br.dev.gfmachado.nexopublico.infrastructure.chamber.files;

/**
 * Row of the annual parliamentary expense allowance (CEAP) file
 * (https://www.camara.leg.br/cotas/Ano-{ano}.csv.zip), with only the columns in use. Names and values exactly
 * as in the file (all text).
 *
 * Observed in the 2024 file:
 *   - ideCadastro is the deputy's id in the API; it is empty on leadership rows (e.g. "LID.GOV-CD").
 *   - nuDeputadoId is an internal allowance id, NOT the API id.
 *   - Amounts use a decimal point ("1148.7"); negative ones are reversals.
 *   - datEmissao in the format "2024-02-07T00:00:00", sometimes empty; urlDocumento sometimes empty.
 *   - txtCNPJCPF comes formatted ("085.324.290/0013-1"); sgUF is "NA" on leadership rows.
 *   - There is no unique natural key: (ideDocumento, numParcela) repeats.
 *
 * Observed in the 2026 file: most entries come with vlrLiquido negated (vlrDocumento "176.01", vlrGlosa "0",
 * vlrLiquido "-176.01"), also in the API; airline tickets do not (see AllowanceRawMapper.netAmount).
 */
public record CotaArquivoRaw(
        String ideCadastro,
        String txNomeParlamentar,
        String sgUF,
        String sgPartido,
        String txtDescricao,
        String numSubCota,
        String txtFornecedor,
        String txtCNPJCPF,
        String datEmissao,
        String txtNumero,
        String vlrDocumento,
        String vlrGlosa,
        String vlrLiquido,
        String numMes,
        String numAno,
        String numParcela,
        String urlDocumento
) {}
