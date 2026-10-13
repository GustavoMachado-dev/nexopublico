package br.dev.gfmachado.nexopublico.infrastructure.camara.arquivo;

/**
 * Linha do arquivo anual da cota parlamentar (https://www.camara.leg.br/cotas/Ano-{ano}.csv.zip),
 * só com as colunas usadas. Nomes e valores exatamente como no arquivo (tudo texto).
 *
 * Observado no arquivo de 2024:
 *   - ideCadastro é o id do deputado na API; vem vazio nas linhas de lideranças (ex.: "LID.GOV-CD").
 *   - nuDeputadoId é um id interno da cota, NÃO o id da API.
 *   - Valores usam ponto decimal ("1148.7"); negativos são estornos.
 *   - datEmissao no formato "2024-02-07T00:00:00", às vezes vazia; urlDocumento às vezes vazia.
 *   - txtCNPJCPF vem formatado ("085.324.290/0013-1"); sgUF "NA" nas lideranças.
 *   - Não há chave natural única: (ideDocumento, numParcela) se repete.
 */
public record CotaArquivoRaw(
        String ideCadastro,
        String txNomeParlamentar,
        String sgUF,
        String sgPartido,
        String txtDescricao,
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
