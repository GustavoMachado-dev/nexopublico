package br.dev.gfmachado.nexopublico.repository.adapter;

import br.dev.gfmachado.nexopublico.core.model.ResultadoImportacao;
import br.dev.gfmachado.nexopublico.core.port.ImportacaoArquivoPorta;
import br.dev.gfmachado.nexopublico.core.rule.ValidacaoCarga;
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
 * Antes do COPY, o cabeçalho é validado contra as colunas que o script usa (as referências {@code s."coluna"}
 * e {@code s.coluna} à área temporária, cujo alias é sempre "s"): a lista sai do próprio script, então não
 * fica desatualizada. Depois do script e antes do commit, os limites de sanidade de {@link ValidacaoCarga}.
 *
 * Formato do script: comandos separados por linhas "-- @@". O comando precedido por "-- @@ gravadas"
 * fornece a contagem de linhas gravadas. Parâmetros nomeados: :carga e os informados pelo caso de uso.
 */
@Component
public class ImportacaoArquivoAdapter implements ImportacaoArquivoPorta {

    private static final String MARCADOR = "-- @@";
    private static final String MARCADOR_GRAVADAS = "-- @@ gravadas";

    private record Comando(String sql, boolean contaGravadas) {}

    private final JdbcClient jdbc;
    private final DataSource dataSource;
    private final Map<String, List<Comando>> scripts = new ConcurrentHashMap<>();

    /** Referência a uma coluna da área temporária no script: s."nome" ou s.nome. */
    private static final Pattern COLUNA_STG = Pattern.compile("\\bs\\.(?:\"([^\"]+)\"|([A-Za-z_][A-Za-z0-9_]*))");

    public ImportacaoArquivoAdapter(JdbcClient jdbc, DataSource dataSource) {
        this.jdbc = jdbc;
        this.dataSource = dataSource;
    }

    @Override
    @Transactional(timeout = 1800)
    public ResultadoImportacao importar(String recurso, InputStream csv, Map<String, Object> parametros, int cargaId,
                                        Optional<ValidacaoCarga.Anterior> anterior) {
        List<Comando> comandos = scripts.computeIfAbsent(recurso, ImportacaoArquivoAdapter::carregarScript);
        BufferedReader reader = new BufferedReader(new InputStreamReader(csv, StandardCharsets.UTF_8), 1 << 16);

        List<String> colunas = lerCabecalho(reader);
        String aviso = ValidacaoCarga.verificarFormato(colunasUsadas(comandos), colunas, anterior).orElse(null);
        jdbc.sql("CREATE TEMP TABLE stg (" + String.join(", ", colunas.stream().map(c -> identificador(c) + " text").toList())
                + ") ON COMMIT DROP").update();
        copiar(reader);
        int lidas = jdbc.sql("SELECT count(*) FROM stg").query(Integer.class).single();

        Map<String, Object> p = new HashMap<>(parametros);
        p.put("carga", cargaId);
        int gravadas = 0;
        for (Comando c : comandos) {
            int n = jdbc.sql(c.sql()).params(p).update();
            if (c.contaGravadas()) gravadas += n;
        }
        // Dentro da transação: se recusar, nada do arquivo vale.
        ValidacaoCarga.verificarSanidade(lidas, gravadas, anterior);
        return new ResultadoImportacao(lidas, gravadas, colunas, aviso);
    }

    /** Colunas que o script do recurso exige no arquivo. */
    static Set<String> colunasExigidas(String recurso) {
        return colunasUsadas(carregarScript(recurso));
    }

    /** Colunas da área temporária que o script usa; sem aspas, o Postgres lê o nome em minúsculas. */
    private static Set<String> colunasUsadas(List<Comando> comandos) {
        Set<String> colunas = new TreeSet<>();
        for (Comando c : comandos) {
            Matcher m = COLUNA_STG.matcher(c.sql());
            while (m.find()) colunas.add(m.group(1) != null ? m.group(1) : m.group(2).toLowerCase(Locale.ROOT));
        }
        return colunas;
    }

    private void copiar(BufferedReader reader) {
        try {
            DataSourceUtils.getConnection(dataSource).unwrap(PGConnection.class).getCopyAPI()
                    .copyIn("COPY stg FROM STDIN (FORMAT csv, DELIMITER ';')", reader);
        } catch (SQLException | IOException e) {
            throw new IllegalStateException("Falha no COPY do arquivo", e);
        }
    }

    /** Primeira linha, sem BOM; os nomes de coluna dos arquivos da Câmara não contêm ';' nem quebras de linha. */
    static List<String> lerCabecalho(BufferedReader reader) {
        try {
            String linha = reader.readLine();
            if (linha == null || linha.isBlank()) throw new IllegalStateException("Arquivo vazio");
            if (linha.charAt(0) == '﻿') linha = linha.substring(1);
            List<String> colunas = new ArrayList<>();
            for (String c : linha.split(";", -1)) {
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

    static String identificador(String nome) {
        return '"' + nome.replace("\"", "\"\"") + '"';
    }

    static List<Comando> carregarScript(String recurso) {
        String texto;
        try (InputStream in = new ClassPathResource("carga/" + recurso + ".sql").getInputStream()) {
            texto = new String(in.readAllBytes(), StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new IllegalStateException("Script de carga não encontrado: carga/" + recurso + ".sql", e);
        }
        List<Comando> comandos = new ArrayList<>();
        StringBuilder atual = new StringBuilder();
        boolean conta = false;
        for (String linha : texto.split("\\R")) {
            if (linha.startsWith(MARCADOR)) {
                adicionar(comandos, atual, conta);
                atual.setLength(0);
                conta = linha.startsWith(MARCADOR_GRAVADAS);
            } else {
                atual.append(linha).append('\n');
            }
        }
        adicionar(comandos, atual, conta);
        return List.copyOf(comandos);
    }

    private static void adicionar(List<Comando> comandos, StringBuilder sql, boolean conta) {
        String s = sql.toString().replaceAll("(?m)^\\s*--.*$", "").trim();
        if (s.endsWith(";")) s = s.substring(0, s.length() - 1);
        if (!s.isBlank()) comandos.add(new Comando(s, conta));
    }
}
