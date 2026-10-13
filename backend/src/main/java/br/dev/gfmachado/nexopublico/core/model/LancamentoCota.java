package br.dev.gfmachado.nexopublico.core.model;

import java.time.LocalDate;

/**
 * Lançamento da cota parlamentar já normalizado para gravação: ids da Câmara, siglas a resolver,
 * valores em centavos, CNPJ/CPF só com dígitos.
 *
 * @param uf           Sigla da UF ou null.
 * @param siglaPartido Sigla do partido na data, resolvida para id na gravação; pode ser null.
 */
public record LancamentoCota(
        int       idCamaraDeputado,
        String    nomeParlamentar,
        String    uf,
        String    siglaPartido,
        String    categoria,
        String    fornecedor,
        String    cnpjCpf,
        LocalDate dataDocumento,
        String    numDocumento,
        long      valorDocumento,
        long      valorGlosa,
        long      valorLiquido,
        int       ano,
        int       mes,
        int       parcela,
        String    urlDocumento
) {}
