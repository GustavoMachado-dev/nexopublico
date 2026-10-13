package br.dev.gfmachado.nexopublico;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.io.UncheckedIOException;
import java.net.InetSocketAddress;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

/**
 * Imita os servidores de arquivos da Câmara (dadosabertos.camara.leg.br/arquivos e camara.leg.br/cotas)
 * servindo src/test/resources/arquivos-camara. Assim a ingestão roda de ponta a ponta nos testes: download,
 * hash, COPY e scripts de carga. Um ".zip" ausente é gerado do CSV de mesmo nome (a cota é um zip com um
 * CSV), sempre com os mesmos bytes, para que baixar de novo dê o mesmo hash. O que não existe responde 404.
 */
public final class ServidorArquivosCamara {

    private static final String RAIZ = "arquivos-camara/";
    private static HttpServer servidor;

    private ServidorArquivosCamara() {}

    /** Endereço base, ex.: http://127.0.0.1:51234. Sobe o servidor na primeira chamada. */
    public static synchronized String url() {
        if (servidor == null) {
            try {
                servidor = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
            } catch (IOException e) {
                throw new UncheckedIOException(e);
            }
            servidor.createContext("/", ServidorArquivosCamara::responder);
            servidor.start();
        }
        return "http://127.0.0.1:" + servidor.getAddress().getPort();
    }

    private static void responder(HttpExchange troca) throws IOException {
        try (troca) {
            byte[] corpo = conteudo(troca.getRequestURI().getPath().substring(1));
            if (corpo == null) {
                troca.sendResponseHeaders(404, -1);
                return;
            }
            troca.sendResponseHeaders(200, corpo.length);
            try (OutputStream out = troca.getResponseBody()) {
                out.write(corpo);
            }
        }
    }

    private static byte[] conteudo(String caminho) throws IOException {
        byte[] arquivo = recurso(RAIZ + caminho);
        if (arquivo != null || !caminho.endsWith(".zip")) return arquivo;

        String csv = caminho.substring(0, caminho.length() - ".zip".length());
        byte[] conteudoCsv = recurso(RAIZ + csv);
        if (conteudoCsv == null) return null;
        ByteArrayOutputStream zip = new ByteArrayOutputStream();
        try (ZipOutputStream out = new ZipOutputStream(zip)) {
            ZipEntry entrada = new ZipEntry(csv.substring(csv.lastIndexOf('/') + 1));
            entrada.setTime(0);
            out.putNextEntry(entrada);
            out.write(conteudoCsv);
            out.closeEntry();
        }
        return zip.toByteArray();
    }

    private static byte[] recurso(String nome) throws IOException {
        try (InputStream in = ServidorArquivosCamara.class.getClassLoader().getResourceAsStream(nome)) {
            return in == null ? null : in.readAllBytes();
        }
    }
}
