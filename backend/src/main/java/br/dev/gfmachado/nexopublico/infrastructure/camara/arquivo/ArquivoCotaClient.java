package br.dev.gfmachado.nexopublico.infrastructure.camara.arquivo;

import br.dev.gfmachado.nexopublico.core.rule.ValidacaoCarga;

import org.springframework.stereotype.Component;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.NoSuchElementException;
import java.util.Spliterator;
import java.util.Spliterators;
import java.util.stream.Stream;
import java.util.stream.StreamSupport;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

/**
 * Baixa (via ArquivosCamaraClient) e lê o arquivo anual da cota parlamentar, que é um zip com um CSV.
 */
@Component
public class ArquivoCotaClient {

    private final ArquivoProperties properties;
    private final ArquivosCamaraClient arquivos;

    public ArquivoCotaClient(ArquivoProperties properties, ArquivosCamaraClient arquivos) {
        this.properties = properties;
        this.arquivos = arquivos;
    }

    public ArquivoBaixado baixar(int ano) {
        return arquivos.baixar(properties.urlCota().replace("{ano}", String.valueOf(ano)), "cota");
    }

    /**
     * Lê as linhas do CSV dentro do zip, uma por vez. O stream precisa ser fechado (try-with-resources).
     */
    public Stream<CotaArquivoRaw> ler(Path zip) {
        try {
            ZipInputStream zis = new ZipInputStream(Files.newInputStream(zip));
            ZipEntry entrada;
            do {
                entrada = zis.getNextEntry();
            } while (entrada != null && !entrada.getName().toLowerCase().endsWith(".csv"));
            if (entrada == null) {
                zis.close();
                throw new IllegalStateException("Nenhum CSV dentro de " + zip);
            }

            BufferedReader reader = new BufferedReader(new InputStreamReader(zis, StandardCharsets.UTF_8));
            reader.mark(1);
            if (reader.read() != '﻿') reader.reset(); // descarta o BOM

            CsvLeitor csv = new CsvLeitor(reader, ';');
            List<String> cabecalho = csv.proximoRegistro();
            if (cabecalho == null) throw new IllegalStateException("CSV vazio em " + zip);
            Map<String, Integer> coluna = new HashMap<>();
            for (int i = 0; i < cabecalho.size(); i++) coluna.put(cabecalho.get(i), i);
            // Antes da primeira linha: com coluna faltando, a carga é recusada sem tocar no banco.
            ValidacaoCarga.verificarFormato(COLUNAS, cabecalho, Optional.empty());

            Iterator<CotaArquivoRaw> linhas = new Iterator<>() {
                List<String> atual = csv.proximoRegistro();

                @Override public boolean hasNext() {
                    while (atual != null && atual.size() == 1 && atual.getFirst().isEmpty()) {
                        atual = csv.proximoRegistro(); // pula linhas em branco
                    }
                    return atual != null;
                }

                @Override public CotaArquivoRaw next() {
                    if (!hasNext()) throw new NoSuchElementException();
                    List<String> r = atual;
                    atual = csv.proximoRegistro();
                    return paraRaw(r, coluna);
                }
            };

            return StreamSupport.stream(Spliterators.spliteratorUnknownSize(linhas, Spliterator.ORDERED), false)
                    .onClose(() -> {
                        try {
                            reader.close();
                        } catch (IOException e) {
                            throw new UncheckedIOException(e);
                        }
                    });
        } catch (IOException e) {
            throw new UncheckedIOException("Falha ao ler " + zip, e);
        }
    }

    private static CotaArquivoRaw paraRaw(List<String> r, Map<String, Integer> coluna) {
        return new CotaArquivoRaw(
                campo(r, coluna, "ideCadastro"),
                campo(r, coluna, "txNomeParlamentar"),
                campo(r, coluna, "sgUF"),
                campo(r, coluna, "sgPartido"),
                campo(r, coluna, "txtDescricao"),
                campo(r, coluna, "txtFornecedor"),
                campo(r, coluna, "txtCNPJCPF"),
                campo(r, coluna, "datEmissao"),
                campo(r, coluna, "txtNumero"),
                campo(r, coluna, "vlrDocumento"),
                campo(r, coluna, "vlrGlosa"),
                campo(r, coluna, "vlrLiquido"),
                campo(r, coluna, "numMes"),
                campo(r, coluna, "numAno"),
                campo(r, coluna, "numParcela"),
                campo(r, coluna, "urlDocumento"));
    }

    /** Colunas do arquivo da cota que a carga usa (as de {@link #paraRaw}). */
    static final List<String> COLUNAS = List.of("ideCadastro", "txNomeParlamentar", "sgUF", "sgPartido", "txtDescricao",
            "txtFornecedor", "txtCNPJCPF", "datEmissao", "txtNumero", "vlrDocumento", "vlrGlosa", "vlrLiquido", "numMes",
            "numAno", "numParcela", "urlDocumento");

    private static String campo(List<String> registro, Map<String, Integer> coluna, String nome) {
        Integer i = coluna.get(nome);
        if (i == null) throw new IllegalStateException("Coluna ausente no arquivo da cota: " + nome);
        return i < registro.size() ? registro.get(i) : "";
    }
}
