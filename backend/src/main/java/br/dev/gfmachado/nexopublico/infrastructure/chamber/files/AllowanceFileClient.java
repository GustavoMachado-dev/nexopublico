package br.dev.gfmachado.nexopublico.infrastructure.chamber.files;

import br.dev.gfmachado.nexopublico.core.rule.DataLoadValidation;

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
 * Downloads (via ChamberFilesClient) and reads the annual parliamentary expense allowance (CEAP) file, which is a
 * zip with one CSV.
 */
@Component
public class AllowanceFileClient {

    private final FileProperties properties;
    private final ChamberFilesClient files;

    public AllowanceFileClient(FileProperties properties, ChamberFilesClient files) {
        this.properties = properties;
        this.files = files;
    }

    public DownloadedFile download(int year) {
        return files.download(properties.urlCota().replace("{ano}", String.valueOf(year)), "cota");
    }

    /**
     * Reads the rows of the CSV inside the zip, one at a time. The stream must be closed (try-with-resources).
     */
    public Stream<CotaArquivoRaw> read(Path zip) {
        try {
            ZipInputStream zis = new ZipInputStream(Files.newInputStream(zip));
            ZipEntry entry;
            do {
                entry = zis.getNextEntry();
            } while (entry != null && !entry.getName().toLowerCase().endsWith(".csv"));
            if (entry == null) {
                zis.close();
                throw new IllegalStateException("Nenhum CSV dentro de " + zip);
            }

            BufferedReader reader = new BufferedReader(new InputStreamReader(zis, StandardCharsets.UTF_8));
            reader.mark(1);
            // discards the BOM
            if (reader.read() != '﻿') reader.reset();

            CsvReader csv = new CsvReader(reader, ';');
            List<String> header = csv.nextRecord();
            if (header == null) throw new IllegalStateException("CSV vazio em " + zip);
            Map<String, Integer> column = new HashMap<>();
            for (int i = 0; i < header.size(); i++) column.put(header.get(i), i);
            // Before the first row: if a column is missing, the data load is rejected without touching the database.
            DataLoadValidation.verifyFormat(COLUMNS, header, Optional.empty());

            Iterator<CotaArquivoRaw> rows = new Iterator<>() {
                List<String> current = csv.nextRecord();

                @Override public boolean hasNext() {
                    while (current != null && current.size() == 1 && current.getFirst().isEmpty()) {
                        // skips blank lines
                        current = csv.nextRecord();
                    }
                    return current != null;
                }

                @Override public CotaArquivoRaw next() {
                    if (!hasNext()) throw new NoSuchElementException();
                    List<String> r = current;
                    current = csv.nextRecord();
                    return toRaw(r, column);
                }
            };

            return StreamSupport.stream(Spliterators.spliteratorUnknownSize(rows, Spliterator.ORDERED), false)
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

    private static CotaArquivoRaw toRaw(List<String> r, Map<String, Integer> column) {
        return new CotaArquivoRaw(
                field(r, column, "ideCadastro"),
                field(r, column, "txNomeParlamentar"),
                field(r, column, "sgUF"),
                field(r, column, "sgPartido"),
                field(r, column, "txtDescricao"),
                field(r, column, "numSubCota"),
                field(r, column, "txtFornecedor"),
                field(r, column, "txtCNPJCPF"),
                field(r, column, "datEmissao"),
                field(r, column, "txtNumero"),
                field(r, column, "vlrDocumento"),
                field(r, column, "vlrGlosa"),
                field(r, column, "vlrLiquido"),
                field(r, column, "numMes"),
                field(r, column, "numAno"),
                field(r, column, "numParcela"),
                field(r, column, "urlDocumento"));
    }

    /** Columns of the allowance file that the data load uses (those of {@link #toRaw}). */
    static final List<String> COLUMNS = List.of("ideCadastro", "txNomeParlamentar", "sgUF", "sgPartido", "txtDescricao",
            "numSubCota", "txtFornecedor", "txtCNPJCPF", "datEmissao", "txtNumero", "vlrDocumento", "vlrGlosa", "vlrLiquido", "numMes",
            "numAno", "numParcela", "urlDocumento");

    private static String field(List<String> registryEntry, Map<String, Integer> column, String name) {
        Integer i = column.get(name);
        if (i == null) throw new IllegalStateException("Coluna ausente no arquivo da cota: " + name);
        return i < registryEntry.size() ? registryEntry.get(i) : "";
    }
}
