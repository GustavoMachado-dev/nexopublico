package br.dev.gfmachado.nexopublico.infrastructure.observability;

import io.opentelemetry.api.common.AttributeKey;
import io.opentelemetry.api.common.Attributes;
import io.opentelemetry.api.common.AttributesBuilder;

import java.util.List;
import java.util.Set;

/**
 * What never leaves the server in spans and metrics (LGPD): the privacy policy promises that visitor IPs stay in
 * memory only, and the telemetry goes to a third party. Out go the client's address, the user agent, the query
 * string, every request and response header (cookies, Authorization, X-Nexo-*, X-Real-IP, X-Forwarded-For,
 * CF-Connecting-IP) and the values bound to SQL statements (e-mails, password hashes, tokens).
 *
 * The instrumentations in use (Spring MVC's HTTP observation, datasource-micrometer) record none of these today; the
 * list stops a future instrumentation or library update from starting to. Used by PrivateSpanExporter for spans and
 * by ObservabilityConfig for metric tags; TelemetryPrivacyTest proves both.
 */
final class TelemetryPrivacy {

    /** Attribute and tag keys dropped, in the current and the older OpenTelemetry conventions. */
    static final Set<String> FORBIDDEN_KEYS = Set.of(
        "client.address",
        "client.port",
        "network.peer.address",
        "network.peer.port",
        "net.peer.ip",
        "net.sock.peer.addr",
        "http.client_ip",
        "user_agent.original",
        "http.user_agent",
        "url.query",
        "url.full",
        "http.target",
        "enduser.id",
        "session.id"
    );

    /** Key prefixes dropped: captured headers and the bound values of SQL statements. */
    static final List<String> FORBIDDEN_PREFIXES = List.of(
        "http.request.header.",
        "http.response.header.",
        "jdbc.params"
    );

    /** Keys whose value is a path: kept, without anything from a question mark on. */
    static final Set<String> PATH_KEYS = Set.of(
        "http.url",
        "url.path",
        "uri",
        "http.route"
    );

    /** Static helpers only. */
    private TelemetryPrivacy() {
    }

    /** Whether an attribute or tag with this key must never be sent. */
    static boolean forbidden(String key) {
        return FORBIDDEN_KEYS.contains(key) || FORBIDDEN_PREFIXES.stream().anyMatch(key::startsWith);
    }

    /** The attributes without the forbidden ones, and the paths without their query string. */
    @SuppressWarnings("unchecked")
    static Attributes redacted(Attributes attributes) {
        AttributesBuilder kept = Attributes.builder();

        attributes.forEach((key, value) -> {
            String name = key.getKey();

            if (forbidden(name)) {
                return;
            }

            if (PATH_KEYS.contains(name) && value instanceof String path) {
                kept.put(name, withoutQuery(path));
            } else {
                kept.put((AttributeKey<Object>) key, value);
            }
        });

        return kept.build();
    }

    /** The path up to the question mark, if there is one. */
    static String withoutQuery(String path) {
        int question = path.indexOf('?');
        return question < 0 ? path : path.substring(0, question);
    }
}
