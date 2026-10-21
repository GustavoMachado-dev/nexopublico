package br.dev.gfmachado.nexopublico.application.usecases.cases.exportacao;

import br.dev.gfmachado.nexopublico.application.usecases.contracts.Usecase;
import br.dev.gfmachado.nexopublico.core.model.ConjuntoExportacao;
import br.dev.gfmachado.nexopublico.core.model.Exportacao;
import br.dev.gfmachado.nexopublico.core.port.ArmazenamentoExportacaoPorta;
import br.dev.gfmachado.nexopublico.core.port.ExportacaoPorta;
import br.dev.gfmachado.nexopublico.core.port.ExportacaoRegistroPorta;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.io.BufferedOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.security.DigestOutputStream;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HexFormat;
import java.util.List;
import java.util.Set;
import java.util.zip.GZIPOutputStream;

/**
 * Gera os arquivos da base para download de um ano: para cada conjunto pedido que tem dados no ano, escreve o
 * CSV comprimido com gzip num temporário, calcula o SHA-256 do arquivo comprimido (o que é baixado), publica,
 * registra e apaga a versão anterior. Um conjunto que falha é registrado no log e não impede os demais; a versão
 * anterior dele continua publicada.
 *
 * O gzip do JDK grava o horário zero no cabeçalho, então o mesmo conteúdo gera o mesmo hash.
 */
@Component
public class GerarExportacoesUsecase implements Usecase<GerarExportacoesUsecase.Pedido, List<Exportacao>> {

    private static final Logger log = LoggerFactory.getLogger(GerarExportacoesUsecase.class);
    private static final int BUFFER = 1 << 16;

    public record Pedido(int ano, Set<ConjuntoExportacao> conjuntos) {}

    private final ExportacaoPorta exportacao;
    private final ArmazenamentoExportacaoPorta armazenamento;
    private final ExportacaoRegistroPorta registro;

    public GerarExportacoesUsecase(ExportacaoPorta exportacao, ArmazenamentoExportacaoPorta armazenamento,
                                   ExportacaoRegistroPorta registro) {
        this.exportacao = exportacao;
        this.armazenamento = armazenamento;
        this.registro = registro;
    }

    @Override
    public List<Exportacao> executar(Pedido pedido) {
        List<Exportacao> geradas = new ArrayList<>();
        for (ConjuntoExportacao conjunto : Arrays.stream(ConjuntoExportacao.values()).filter(pedido.conjuntos()::contains).toList()) {
            if (!exportacao.anos(conjunto).contains(pedido.ano())) continue;
            try {
                geradas.add(gerar(conjunto, pedido.ano()));
            } catch (RuntimeException e) {
                log.error("Exportação de {} {} falhou; a versão anterior continua publicada", conjunto.codigo(), pedido.ano(), e);
            }
        }
        return geradas;
    }

    private Exportacao gerar(ConjuntoExportacao conjunto, int ano) {
        long inicio = System.nanoTime();
        ArmazenamentoExportacaoPorta.Escrita escrita = armazenamento.nova(conjunto, ano);
        MessageDigest sha = sha256();
        long linhas;
        try (OutputStream saida = new GZIPOutputStream(
                new DigestOutputStream(new BufferedOutputStream(escrita.saida(), BUFFER), sha), BUFFER)) {
            linhas = exportacao.escrever(conjunto, ano, saida);
        } catch (IOException | RuntimeException e) {
            armazenamento.descartar(escrita);
            if (e instanceof RuntimeException r) throw r;
            throw new UncheckedIOException((IOException) e);
        }
        String hash = HexFormat.of().formatHex(sha.digest());
        String arquivo = armazenamento.publicar(escrita, hash);
        long bytes;
        try {
            bytes = Files.size(armazenamento.caminho(arquivo));
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        Exportacao gerada = new Exportacao(conjunto, ano, arquivo, linhas, bytes, hash, exportacao.cargas(conjunto, ano),
                OffsetDateTime.now());
        registro.registrar(gerada);
        armazenamento.apagarAnteriores(conjunto, ano, arquivo);
        log.info("Exportação {} {}: {} linhas, {} bytes em {} ms", conjunto.codigo(), ano, linhas, bytes,
                (System.nanoTime() - inicio) / 1_000_000);
        return gerada;
    }

    private static MessageDigest sha256() {
        try {
            return MessageDigest.getInstance("SHA-256");
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }
}
