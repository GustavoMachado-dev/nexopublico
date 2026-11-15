package br.dev.gfmachado.nexopublico.presentation.validation;

import com.fasterxml.jackson.annotation.JsonProperty;
import org.springframework.core.MethodParameter;
import org.springframework.core.ResolvableType;
import org.springframework.web.bind.annotation.BindParam;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestParam;

import java.lang.reflect.Parameter;
import java.lang.reflect.RecordComponent;
import java.util.Arrays;
import java.util.Collection;

/**
 * Maps Java names back to the names the API publishes, so validation errors keep pointing at the field the client
 * sent ({@code pagina}, {@code legislatura}...) even though the Java code uses English names.
 */
final class PublishedNames {

    private PublishedNames() {}

    /** Published name of a loose parameter: the name given in the annotation, or the Java name. */
    static String parameter(MethodParameter p) {
        RequestParam rp = p.getParameterAnnotation(RequestParam.class);
        if (rp != null && !rp.name().isEmpty()) return rp.name();
        if (rp != null && !rp.value().isEmpty()) return rp.value();
        PathVariable pv = p.getParameterAnnotation(PathVariable.class);
        if (pv != null && !pv.name().isEmpty()) return pv.name();
        if (pv != null && !pv.value().isEmpty()) return pv.value();
        RequestHeader rh = p.getParameterAnnotation(RequestHeader.class);
        if (rh != null && !rh.name().isEmpty()) return rh.name();
        if (rh != null && !rh.value().isEmpty()) return rh.value();
        return String.valueOf(p.getParameterName());
    }

    /** Published path of a field inside a record (e.g. {@code slices[0].source} -> {@code recortes[0].fonte}). */
    static String field(Class<?> type, String path) {
        StringBuilder out = new StringBuilder();
        ResolvableType current = ResolvableType.forClass(type);
        for (String segment : path.split("\\.")) {
            int bracket = segment.indexOf('[');
            String name = bracket < 0 ? segment : segment.substring(0, bracket);
            String suffix = bracket < 0 ? "" : segment.substring(bracket);
            Class<?> raw = current.resolve();
            RecordComponent[] components = raw != null && raw.isRecord() ? raw.getRecordComponents() : null;
            int index = components == null ? -1 : indexOf(components, name);
            if (out.length() > 0) out.append('.');
            if (index < 0) {
                out.append(segment);
                current = ResolvableType.NONE;
                continue;
            }
            out.append(published(raw, components, index)).append(suffix);
            current = ResolvableType.forMethodReturnType(components[index].getAccessor(), raw);
            if (!suffix.isEmpty()) current = element(current);
        }
        return out.toString();
    }

    private static int indexOf(RecordComponent[] components, String name) {
        for (int i = 0; i < components.length; i++) if (components[i].getName().equals(name)) return i;
        return -1;
    }

    /** The annotations sit on the canonical constructor parameter, where the record component propagates them. */
    private static String published(Class<?> record, RecordComponent[] components, int index) {
        try {
            Class<?>[] types = Arrays.stream(components).map(RecordComponent::getType).toArray(Class<?>[]::new);
            Parameter p = record.getDeclaredConstructor(types).getParameters()[index];
            BindParam bind = p.getAnnotation(BindParam.class);
            if (bind != null) return bind.value();
            JsonProperty json = p.getAnnotation(JsonProperty.class);
            if (json != null && !json.value().isEmpty()) return json.value();
        } catch (NoSuchMethodException e) {
            // no canonical constructor visible: keep the Java name
        }
        return components[index].getName();
    }

    private static ResolvableType element(ResolvableType type) {
        if (type.isArray()) return type.getComponentType();
        if (type.asCollection() != ResolvableType.NONE && Collection.class.isAssignableFrom(type.toClass())) return type.asCollection().getGeneric(0);
        if (type.asMap() != ResolvableType.NONE) return type.asMap().getGeneric(1);
        return ResolvableType.NONE;
    }
}
