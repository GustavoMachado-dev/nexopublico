package br.dev.gfmachado.nexopublico.core.port.account;

/**
 * Whether the password appears in known breaches. The implementation queries via k-anonymity (only the start of the
 * SHA-1 leaves the server) and, if the service does not respond, returns false: unavailability does not block
 * registration.
 */
public interface LeakedPasswordPort {

    boolean leaked(String password);
}
