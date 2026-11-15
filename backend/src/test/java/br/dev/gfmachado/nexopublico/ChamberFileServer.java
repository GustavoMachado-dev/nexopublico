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
public final class ChamberFileServer {

    private static final String ROOT = "arquivos-camara/";
    private static HttpServer server;

    private ChamberFileServer() {}

    /** Endereço base, ex.: http://127.0.0.1:51234. Sobe o servidor na primeira chamada. */
    public static synchronized String url() {
        if (server == null) {
            try {
                server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
            } catch (IOException e) {
                throw new UncheckedIOException(e);
            }
            server.createContext("/", ChamberFileServer::respond);
            server.start();
        }
        return "http://127.0.0.1:" + server.getAddress().getPort();
    }

    private static void respond(HttpExchange change) throws IOException {
        try (change) {
            byte[] body = content(change.getRequestURI().getPath().substring(1));
            if (body == null) {
                change.sendResponseHeaders(404, -1);
                return;
            }
            change.sendResponseHeaders(200, body.length);
            try (OutputStream out = change.getResponseBody()) {
                out.write(body);
            }
        }
    }

    private static byte[] content(String caminho) throws IOException {
        byte[] arquivo = recurso(ROOT + caminho);
        if (arquivo != null || !caminho.endsWith(".zip")) return arquivo;

        String csv = caminho.substring(0, caminho.length() - ".zip".length());
        byte[] csvContent = recurso(ROOT + csv);
        if (csvContent == null) return null;
        ByteArrayOutputStream zip = new ByteArrayOutputStream();
        try (ZipOutputStream out = new ZipOutputStream(zip)) {
            ZipEntry entry = new ZipEntry(csv.substring(csv.lastIndexOf('/') + 1));
            entry.setTime(0);
            out.putNextEntry(entry);
            out.write(csvContent);
            out.closeEntry();
        }
        return zip.toByteArray();
    }

    private static byte[] recurso(String nome) throws IOException {
        try (InputStream in = ChamberFileServer.class.getClassLoader().getResourceAsStream(nome)) {
            return in == null ? null : in.readAllBytes();
        }
    }
}
