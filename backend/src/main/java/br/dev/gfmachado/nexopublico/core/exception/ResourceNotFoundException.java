package br.dev.gfmachado.nexopublico.core.exception;

/** The requested resource does not exist in our database. */
public class ResourceNotFoundException extends RuntimeException {

    private final String resource;
    private final Object id;

    public ResourceNotFoundException(String resource, Object id) {
        super("Não há " + resource + " com id " + id);
        this.resource = resource;
        this.id = id;
    }

    public String resource() { return resource; }
    public Object id()      { return id; }
}
