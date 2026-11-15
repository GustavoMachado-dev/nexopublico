package br.dev.gfmachado.nexopublico.infrastructure.export;

import br.dev.gfmachado.nexopublico.core.model.ExportDataset;
import br.dev.gfmachado.nexopublico.core.port.ExportStoragePort;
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
@EnableConfigurationProperties(DatasetExportProperties.class)
public class DiskExportStorage implements ExportStoragePort {

    private static final Pattern NAME = Pattern.compile("[a-z-]+-\\d{4}-[0-9a-f]{12}\\.csv\\.gz");

    private final Path diretorio;

    public DiskExportStorage(DatasetExportProperties props) {
        this.diretorio = props.diretorio().toAbsolutePath().normalize();
    }

    private record FileWriting(ExportDataset conjunto, int ano, Path temporary, OutputStream output)
            implements Writing {}

    @Override
    public Writing created(ExportDataset conjunto, int ano) {
        try {
            Files.createDirectories(diretorio);
            Path temporary = Files.createTempFile(diretorio, conjunto.codigo() + "-" + ano + "-", ".tmp");
            return new FileWriting(conjunto, ano, temporary, Files.newOutputStream(temporary));
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    @Override
    public String publish(Writing writing, String sha256) {
        FileWriting e = (FileWriting) writing;
        String nome = e.conjunto().codigo() + "-" + e.ano() + "-" + sha256.substring(0, 12) + ".csv.gz";
        try {
            e.output().close();
            Files.move(e.temporary(), diretorio.resolve(nome), StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
            return nome;
        } catch (IOException ex) {
            throw new UncheckedIOException(ex);
        }
    }

    @Override
    public void discard(Writing writing) {
        FileWriting e = (FileWriting) writing;
        try {
            e.output().close();
        } catch (IOException ignored) {
            // o arquivo é apagado a seguir
        }
        try {
            Files.deleteIfExists(e.temporary());
        } catch (IOException ex) {
            throw new UncheckedIOException(ex);
        }
    }

    @Override
    public Path caminho(String arquivo) {
        if (!NAME.matcher(arquivo).matches()) throw new IllegalArgumentException("Nome de arquivo inválido: " + arquivo);
        return diretorio.resolve(arquivo);
    }

    @Override
    public boolean exists(String arquivo) {
        return NAME.matcher(arquivo).matches() && Files.isRegularFile(diretorio.resolve(arquivo));
    }

    @Override
    public void deletePrevious(ExportDataset conjunto, int ano, String atual) {
        String prefixo = conjunto.codigo() + "-" + ano + "-";
        try (Stream<Path> arquivos = Files.list(diretorio)) {
            for (Path p : arquivos.toList()) {
                String nome = p.getFileName().toString();
                if (nome.startsWith(prefixo) && NAME.matcher(nome).matches() && !nome.equals(atual)) Files.deleteIfExists(p);
            }
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
