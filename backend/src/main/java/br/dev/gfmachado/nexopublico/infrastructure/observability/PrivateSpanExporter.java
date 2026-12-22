package br.dev.gfmachado.nexopublico.infrastructure.observability;

import io.opentelemetry.api.common.Attributes;
import io.opentelemetry.sdk.common.CompletableResultCode;
import io.opentelemetry.sdk.trace.data.DelegatingSpanData;
import io.opentelemetry.sdk.trace.data.EventData;
import io.opentelemetry.sdk.trace.data.SpanData;
import io.opentelemetry.sdk.trace.data.StatusData;
import io.opentelemetry.sdk.trace.export.SpanExporter;

import java.util.Collection;
import java.util.List;

/**
 * Span exporter that hands each span to the real one (OTLP in production, in memory in the tests) only after
 * removing what must not leave the server (TelemetryPrivacy).
 *
 * Besides the attributes, it clears the two places where an exception message lands: the status description and the
 * "exception" event, which keeps only the exception type. A message can carry data the request was handling (a
 * unique key violation on the users table quotes the e-mail); the stack trace stays in the server's logs.
 */
final class PrivateSpanExporter implements SpanExporter {

    /** Exception attribute kept in the "exception" event: the class name, never the message or the stack trace. */
    private static final String EXCEPTION_TYPE = "exception.type";

    private final SpanExporter delegate;

    /** Wraps the real exporter. */
    PrivateSpanExporter(SpanExporter delegate) {
        this.delegate = delegate;
    }

    /** Exports the redacted copies of the spans. */
    @Override
    public CompletableResultCode export(Collection<SpanData> spans) {
        List<SpanData> redacted = (spans.stream()
            .map(PrivateSpanExporter::redacted)
            .toList()
        );
        return delegate.export(redacted);
    }

    /** Exports what the real exporter still holds. */
    @Override
    public CompletableResultCode flush() {
        return delegate.flush();
    }

    /** Stops the real exporter. */
    @Override
    public CompletableResultCode shutdown() {
        return delegate.shutdown();
    }

    /** Copy of the span with the attributes, the status and the events redacted. */
    static SpanData redacted(SpanData span) {
        Attributes attributes = TelemetryPrivacy.redacted(span.getAttributes());
        StatusData status = StatusData.create(span.getStatus().getStatusCode(), "");
        List<EventData> events = (span.getEvents()
            .stream()
            .map(PrivateSpanExporter::redacted)
            .toList()
        );

        return new DelegatingSpanData(span) {

            /** Attributes without the forbidden keys. */
            @Override
            public Attributes getAttributes() {
                return attributes;
            }

            /** Status code without the description (the exception message). */
            @Override
            public StatusData getStatus() {
                return status;
            }

            /** Events without their message attributes. */
            @Override
            public List<EventData> getEvents() {
                return events;
            }

            /** Count of the attributes left. */
            @Override
            public int getTotalAttributeCount() {
                return attributes.size();
            }
        };
    }

    /** Copy of the event with only the exception type among its attributes. */
    private static EventData redacted(EventData event) {
        Attributes kept = (event.getAttributes()
            .toBuilder()
            .removeIf(key -> !key.getKey().equals(EXCEPTION_TYPE))
            .build()
        );

        return EventData.create(
            event.getEpochNanos(),
            event.getName(),
            kept
        );
    }
}
