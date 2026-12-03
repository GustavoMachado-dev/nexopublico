package br.dev.gfmachado.nexopublico.infrastructure.chamber;

import br.dev.gfmachado.nexopublico.infrastructure.chamber.dto.CamaraRaw.RequestRaw;
import org.springframework.web.util.UriComponentsBuilder;

import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.RecordComponent;
import java.net.URI;
import java.util.Collection;
import java.util.HashMap;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/**
 * Builds the URI of any ClientRequestRaw from the record's components:
 * - components referenced as {name} in path() become path params (required);
 * - the others become query params, skipping null and empty lists;
 * - lists are joined with commas, enums use name() and LocalDate uses YYYY-MM-DD.
 */
public final class ChamberQueryBuilder {

    private static final Pattern PLACEHOLDER = Pattern.compile("\\{(\\w+)}");

    private ChamberQueryBuilder() {}

    public static URI toUri(String baseUrl, RequestRaw request) {
        if (!request.getClass().isRecord()) {
            throw new IllegalArgumentException(request.getClass().getName() + " não é um record");
        }

        String path = request.path();
        Map<String, Object> pathVars = new HashMap<>();
        Matcher m = PLACEHOLDER.matcher(path);
        while (m.find()) pathVars.put(m.group(1), null);

        UriComponentsBuilder builder = UriComponentsBuilder.fromUriString(baseUrl).path(path);

        for (RecordComponent component : request.getClass().getRecordComponents()) {
            String name = component.getName();
            Object value = read(component, request);

            if (pathVars.containsKey(name)) {
                if (value == null) {
                    throw new IllegalArgumentException("Path param obrigatório ausente: " + name);
                }
                pathVars.put(name, format(value));
            } else if (value != null && !(value instanceof Collection<?> c && c.isEmpty())) {
                builder.queryParam(name, format(value));
            }
        }

        pathVars.forEach((name, value) -> {
            if (value == null) {
                throw new IllegalStateException("Placeholder {" + name + "} sem componente no record "
                        + request.getClass().getName());
            }
        });

        return builder.buildAndExpand(pathVars).encode().toUri();
    }

    private static Object read(RecordComponent component, Object record) {
        try {
            return component.getAccessor().invoke(record);
        } catch (IllegalAccessException | InvocationTargetException e) {
            throw new IllegalStateException("Falha ao ler " + component.getName(), e);
        }
    }

    private static String format(Object value) {
        if (value instanceof Collection<?> c) {
            return c.stream().map(ChamberQueryBuilder::format).collect(Collectors.joining(","));
        }
        if (value instanceof Enum<?> e) return e.name();
        // LocalDate.toString() is already YYYY-MM-DD
        return value.toString();
    }
}
