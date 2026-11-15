package br.dev.gfmachado.nexopublico.repository.adapter;

import br.dev.gfmachado.nexopublico.core.model.ImportResult;
import br.dev.gfmachado.nexopublico.core.port.FileImportPort;
import br.dev.gfmachado.nexopublico.core.rule.DataLoadValidation;
import org.postgresql.PGConnection;
import org.springframework.core.io.ClassPathResource;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.jdbc.datasource.DataSourceUtils;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import javax.sql.DataSource;
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeSet;
import java.util.concurrent.ConcurrentHashMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * ELT dos arquivos em massa:
 *   1. lê o cabeçalho do CSV e cria a tabela temporária "stg" com uma coluna text por coluna do arquivo
 *      (os nomes são os do arquivo, entre aspas: "deputado_.id", "localCamara.nome"...);
 *   2. COPY do restante do arquivo direto para "stg", sem conversão em Java;
 *   3. executa o script resources/carga/{recurso}.sql, que converte e grava em conjunto.
 *
 * Antes do COPY, o cabeçalho é validado contra as colunas que o script usa (as referências {@code s."column"}
 * e {@code s.column} à área temporária, cujo alias é sempre "s"): a lista sai do próprio script, então não
 * fica desatualizada. Depois do script e antes do commit, os limites de sanidade de {@link DataLoadValidation}.
 *
 * Formato do script: comandos separados por linhas "-- @@". O comando precedido por "-- @@ gravadas"
 * fornece a contagem de linhas gravadas. Pairâmetros nomeados: :carga e os informados pelo caso de uso.
 */
@Component
public class FileImportAdapter implements FileImportPort {

    private static final String MARKER = "-- @@";
    private static final String WRITTEN_MARKER = "-- @@ gravadas";

    private record Command(String sql, boolean countWritten) {}

    private final JdbcClient jdbc;
    private final DataSource dataSource;
    private final Map<String, List<Command>> scripts = new ConcurrentHashMap<>();

    /** Referência a uma coluna da área temporária no script: s."nome" ou s.nome. */
    private static final Pattern STG_COLUMN = Pattern.compile("\\bs\\.(?:\"([^\"]+)\"|([A-Za-z_][A-Za-z0-9_]*))");

    public FileImportAdapter(JdbcClient jdbc, DataSource dataSource) {
        this.jdbc = jdbc;
        this.dataSource = dataSource;
    }

    @Override
    @Transactional(timeout = 1800)
    public ImportResult importFile(String recurso, InputStream csv, Map<String, Object> parameters, int cargaId,
                                        Optional<DataLoadValidation.Previous> previous) {
        List<Command> commands = scripts.computeIfAbsent(recurso, FileImportAdapter::loadScript);
        BufferedReader reader = new BufferedReader(new InputStreamReader(csv, StandardCharsets.UTF_8), 1 << 16);

        List<String> colunas = readHeader(reader);
        String aviso = DataLoadValidation.verifyFormat(usedColumns(commands), colunas, previous).orElse(null);
        jdbc.sql("CREATE TEMP TABLE stg (" + String.join(", ", colunas.stream().map(c -> identifier(c) + " text").toList())
                + ") ON COMMIT DROP").update();
        copy(reader);
        int readRows = jdbc.sql("SELECT count(*) FROM stg").query(Integer.class).single();

        Map<String, Object> p = new HashMap<>(parameters);
        p.put("carga", cargaId);
        int writtenRows = 0;
        for (Command c : commands) {
            int n = jdbc.sql(c.sql()).params(p).update();
            if (c.countWritten()) writtenRows += n;
        }
        // Dentro da transação: se recusar, nada do arquivo vale.
        DataLoadValidation.checkSanity(readRows, writtenRows, previous);
        return new ImportResult(readRows, writtenRows, colunas, aviso);
    }

    /** Colunas que o script do recurso exige no arquivo. */
    static Set<String> requiredColumns(String recurso) {
        return usedColumns(loadScript(recurso));
    }

    /** Colunas da área temporária que o script usa; sem aspas, o Postgres lê o nome em minúsculas. */
    private static Set<String> usedColumns(List<Command> commands) {
        Set<String> colunas = new TreeSet<>();
        for (Command c : commands) {
            Matcher m = STG_COLUMN.matcher(c.sql());
            while (m.find()) colunas.add(m.group(1) != null ? m.group(1) : m.group(2).toLowerCase(Locale.ROOT));
        }
        return colunas;
    }

    private void copy(BufferedReader reader) {
        try {
            DataSourceUtils.getConnection(dataSource).unwrap(PGConnection.class).getCopyAPI()
                    .copyIn("COPY stg FROM STDIN (FORMAT csv, DELIMITER ';')", reader);
        } catch (SQLException | IOException e) {
            throw new IllegalStateException("Falha no COPY do arquivo", e);
        }
    }

    /** Primeira linha, sem BOM; os nomes de coluna dos arquivos da Câmara não contêm ';' nem quebras de linha. */
    static List<String> readHeader(BufferedReader reader) {
        try {
            String line = reader.readLine();
            if (line == null || line.isBlank()) throw new IllegalStateException("Arquivo vazio");
            if (line.charAt(0) == '﻿') line = line.substring(1);
            List<String> colunas = new ArrayList<>();
            for (String c : line.split(";", -1)) {
                String nome = c.trim();
                if (nome.length() >= 2 && nome.startsWith("\"") && nome.endsWith("\"")) {
                    nome = nome.substring(1, nome.length() - 1);
                }
                colunas.add(nome);
            }
            return colunas;
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    static String identifier(String nome) {
        return '"' + nome.replace("\"", "\"\"") + '"';
    }

    static List<Command> loadScript(String recurso) {
        String texto;
        try (InputStream in = new ClassPathResource("carga/" + recurso + ".sql").getInputStream()) {
            texto = new String(in.readAllBytes(), StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new IllegalStateException("Script de carga não encontrado: carga/" + recurso + ".sql", e);
        }
        List<Command> commands = new ArrayList<>();
        StringBuilder atual = new StringBuilder();
        boolean account = false;
        for (String line : texto.split("\\R")) {
            if (line.startsWith(MARKER)) {
                add(commands, atual, account);
                atual.setLength(0);
                account = line.startsWith(WRITTEN_MARKER);
            } else {
                atual.append(line).append('\n');
            }
        }
        add(commands, atual, account);
        return List.copyOf(commands);
    }

    private static void add(List<Command> commands, StringBuilder sql, boolean account) {
        String s = sql.toString().replaceAll("(?m)^\\s*--.*$", "").trim();
        if (s.endsWith(";")) s = s.substring(0, s.length() - 1);
        if (!s.isBlank()) commands.add(new Command(s, account));
    }
}
