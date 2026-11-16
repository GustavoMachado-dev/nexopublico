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
 * Mimics the Chamber's file servers (dadosabertos.camara.leg.br/arquivos and camara.leg.br/cotas) by serving
 * src/test/resources/arquivos-camara. This way ingestion runs end to end in the tests: download, hash, COPY and
 * data-load scripts. A missing ".zip" is generated from the CSV with the same name (the allowance file is a zip
 * with one CSV), always with the same bytes, so that downloading again yields the same hash. Anything that does not
 * exist responds 404.
 */
public final class ChamberFileServer {

    private static final String ROOT = "arquivos-camara/";
    private static HttpServer server;

    private ChamberFileServer() {}

    /** Base address, e.g. http://127.0.0.1:51234. Starts the server on the first call. */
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

    private static byte[] content(String path) throws IOException {
        byte[] file = resource(ROOT + path);
        if (file != null || !path.endsWith(".zip")) return file;

        String csv = path.substring(0, path.length() - ".zip".length());
        byte[] csvContent = resource(ROOT + csv);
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

    private static byte[] resource(String name) throws IOException {
        try (InputStream in = ChamberFileServer.class.getClassLoader().getResourceAsStream(name)) {
            return in == null ? null : in.readAllBytes();
        }
    }
}
