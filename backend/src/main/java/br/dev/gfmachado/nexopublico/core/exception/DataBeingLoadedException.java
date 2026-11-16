package br.dev.gfmachado.nexopublico.core.exception;

/** The resource is not in the database, but fetching it from the Chamber was requested; retry shortly. */
public class DataBeingLoadedException extends RuntimeException {

    private final String resource;
    private final Object id;

    public DataBeingLoadedException(String resource, Object id) {
        super("Os dados de " + resource + " " + id + " estão sendo carregados da Câmara");
        this.resource = resource;
        this.id = id;
    }

    public String resource() { return resource; }
    public Object id()      { return id; }
}
