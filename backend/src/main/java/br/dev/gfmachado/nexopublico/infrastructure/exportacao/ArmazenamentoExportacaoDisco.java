package br.dev.gfmachado.nexopublico.infrastructure.exportacao;

import br.dev.gfmachado.nexopublico.core.model.ConjuntoExportacao;
import br.dev.gfmachado.nexopublico.core.port.ArmazenamentoExportacaoPorta;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.io.OutputStream;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.regex.Pattern;
import java.util.stream.Stream;

/**
 * Arquivos da base para download em disco. Cada arquivo é escrito num temporário e publicado com rename atômico,
 * com nome {conjunto}-{ano}-{12 primeiros caracteres do SHA-256}.csv.gz: um download em andamento continua lendo
 * a versão anterior até o fim, e a anterior só é apagada depois que a nova foi registrada.
 */
@Component
@EnableConfigurationProperties(ExportacaoProperties.class)
public class ArmazenamentoExportacaoDisco implements ArmazenamentoExportacaoPorta {

    private static final Pattern NOME = Pattern.compile("[a-z-]+-\\d{4}-[0-9a-f]{12}\\.csv\\.gz");

    private final Path diretorio;

    public ArmazenamentoExportacaoDisco(ExportacaoProperties propriedades) {
        this.diretorio = propriedades.diretorio().toAbsolutePath().normalize();
    }

    private record EscritaArquivo(ConjuntoExportacao conjunto, int ano, Path temporario, OutputStream saida)
            implements Escrita {}

    @Override
    public Escrita nova(ConjuntoExportacao conjunto, int ano) {
        try {
            Files.createDirectories(diretorio);
            Path temporario = Files.createTempFile(diretorio, conjunto.codigo() + "-" + ano + "-", ".tmp");
            return new EscritaArquivo(conjunto, ano, temporario, Files.newOutputStream(temporario));
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    @Override
    public String publicar(Escrita escrita, String sha256) {
        EscritaArquivo e = (EscritaArquivo) escrita;
        String nome = e.conjunto().codigo() + "-" + e.ano() + "-" + sha256.substring(0, 12) + ".csv.gz";
        try {
            e.saida().close();
            Files.move(e.temporario(), diretorio.resolve(nome), StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
            return nome;
        } catch (IOException ex) {
            throw new UncheckedIOException(ex);
        }
    }

    @Override
    public void descartar(Escrita escrita) {
        EscritaArquivo e = (EscritaArquivo) escrita;
        try {
            e.saida().close();
        } catch (IOException ignorada) {
            // o arquivo é apagado a seguir
        }
        try {
            Files.deleteIfExists(e.temporario());
        } catch (IOException ex) {
            throw new UncheckedIOException(ex);
        }
    }

    @Override
    public Path caminho(String arquivo) {
        if (!NOME.matcher(arquivo).matches()) throw new IllegalArgumentException("Nome de arquivo inválido: " + arquivo);
        return diretorio.resolve(arquivo);
    }

    @Override
    public boolean existe(String arquivo) {
        return NOME.matcher(arquivo).matches() && Files.isRegularFile(diretorio.resolve(arquivo));
    }

    @Override
    public void apagarAnteriores(ConjuntoExportacao conjunto, int ano, String atual) {
        String prefixo = conjunto.codigo() + "-" + ano + "-";
        try (Stream<Path> arquivos = Files.list(diretorio)) {
            for (Path p : arquivos.toList()) {
                String nome = p.getFileName().toString();
                if (nome.startsWith(prefixo) && NOME.matcher(nome).matches() && !nome.equals(atual)) Files.deleteIfExists(p);
            }
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
