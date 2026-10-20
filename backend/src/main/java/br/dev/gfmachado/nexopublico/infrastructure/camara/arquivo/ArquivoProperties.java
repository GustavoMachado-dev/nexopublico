package br.dev.gfmachado.nexopublico.infrastructure.camara.arquivo;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;
import org.springframework.util.unit.DataSize;

import java.nio.file.Path;
import java.time.Duration;

/**
 * Configuração dos arquivos anuais em massa (prefixo "nexopublico.arquivos").
 *
 * @param diretorioBruto Onde guardar os arquivos baixados, fora do banco, para reprocessamento.
 * @param urlBase        Raiz dos arquivos em massa da Câmara.
 * @param urlCota        Modelo da URL do arquivo anual da cota; "{ano}" é substituído.
 * @param timeout        Tempo máximo de cada download.
 * @param tamanhoMaximo  Tamanho máximo de um arquivo; acima disso o download é interrompido. Os maiores
 *                       arquivos da Câmara medidos (2018 a 2026) ficam abaixo de 500 MB.
 */
@ConfigurationProperties("nexopublico.arquivos")
public record ArquivoProperties(
        Path diretorioBruto,
        @DefaultValue("https://dadosabertos.camara.leg.br/arquivos") String urlBase,
        @DefaultValue("https://www.camara.leg.br/cotas/Ano-{ano}.csv.zip") String urlCota,
        @DefaultValue("10m") Duration timeout,
        @DefaultValue("1GB") DataSize tamanhoMaximo
) {}
