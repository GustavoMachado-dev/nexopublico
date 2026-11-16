package br.dev.gfmachado.nexopublico.presentation.validation;

import br.dev.gfmachado.nexopublico.application.service.SynchronizationService.DataLoadInProgressException;
import br.dev.gfmachado.nexopublico.core.exception.InvalidCodeException;
import br.dev.gfmachado.nexopublico.core.exception.InvalidCredentialsException;
import br.dev.gfmachado.nexopublico.core.exception.DataBeingLoadedException;
import br.dev.gfmachado.nexopublico.core.exception.InvalidDataException;
import br.dev.gfmachado.nexopublico.core.exception.LimitExceededException;
import br.dev.gfmachado.nexopublico.core.exception.ResourceNotFoundException;
import br.dev.gfmachado.nexopublico.core.exception.ServiceBusyException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.QueryTimeoutException;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.transaction.TransactionTimedOutException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.method.annotation.HandlerMethodValidationException;
import org.springframework.validation.method.ParameterErrors;
import org.springframework.validation.method.ParameterValidationResult;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Translates exceptions into Problem Details responses (RFC 9457). The standard Spring MVC errors (validation,
 * parameter of the wrong type, nonexistent route...) are handled by the base class.
 */
@RestControllerAdvice
public class ErrorHandling extends ResponseEntityExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(ErrorHandling.class);

    /** Invalid parameters: says which field failed and why (includes wrong type, e.g. {@code ano=abc}). */
    @Override
    protected ResponseEntity<Object> handleMethodArgumentNotValid(MethodArgumentNotValidException e, HttpHeaders headers,
                                                                  HttpStatusCode status, WebRequest request) {
        ProblemDetail p = ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST, "Parâmetros inválidos");
        p.setTitle("Requisição inválida");
        Class<?> target = e.getParameter().getParameterType();
        p.setProperty("erros", e.getFieldErrors().stream()
                .map(f -> Map.of(
                        "campo", PublishedNames.field(target, f.getField()),
                        "valor", String.valueOf(f.getRejectedValue()),
                        "mensagem", f.isBindingFailure() ? "tipo inválido" : String.valueOf(f.getDefaultMessage())))
                .toList());
        return ResponseEntity.badRequest().body(p);
    }

    /** Validation of loose parameters (@RequestParam, @PathVariable) and of records, through the controller method. */
    @Override
    protected ResponseEntity<Object> handleHandlerMethodValidationException(HandlerMethodValidationException e,
                                                                            HttpHeaders headers, HttpStatusCode status,
                                                                            WebRequest request) {
        List<Map<String, String>> errors = new ArrayList<>();
        for (ParameterValidationResult r : e.getParameterValidationResults()) {
            if (r instanceof ParameterErrors pe) {
                Class<?> target = pe.getArgument() != null ? pe.getArgument().getClass() : r.getMethodParameter().getParameterType();
                pe.getFieldErrors().forEach(f -> errors.add(Map.of("campo", PublishedNames.field(target, f.getField()),
                        "valor", String.valueOf(f.getRejectedValue()),
                        "mensagem", f.isBindingFailure() ? "tipo inválido" : String.valueOf(f.getDefaultMessage()))));
            } else {
                String name = PublishedNames.parameter(r.getMethodParameter());
                r.getResolvableErrors().forEach(error -> errors.add(Map.of("campo", String.valueOf(name),
                        "valor", String.valueOf(r.getArgument()), "mensagem", String.valueOf(error.getDefaultMessage()))));
            }
        }
        ProblemDetail p = ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST, "Parâmetros inválidos");
        p.setTitle("Requisição inválida");
        p.setProperty("erros", errors);
        return ResponseEntity.badRequest().body(p);
    }

    @ExceptionHandler(InvalidParameterException.class)
    ProblemDetail invalidParameter(InvalidParameterException e) {
        ProblemDetail p = ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST, "Parâmetros inválidos");
        p.setTitle("Requisição inválida");
        p.setProperty("erros", List.of(Map.of("campo", e.field(), "mensagem", e.getMessage())));
        return p;
    }

    /** Domain rule violated (e.g. short password): the detail is the message, which the site shows next to the field. */
    @ExceptionHandler(InvalidDataException.class)
    ProblemDetail invalidData(InvalidDataException e) {
        ProblemDetail p = ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST, e.getMessage());
        p.setTitle("Dado inválido");
        p.setProperty("erros", List.of(Map.of("campo", e.field(), "mensagem", e.getMessage())));
        return p;
    }

    @ExceptionHandler(InvalidCodeException.class)
    ProblemDetail invalidCode(InvalidCodeException e) {
        ProblemDetail p = ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST, e.getMessage());
        p.setTitle("Código inválido");
        p.setProperty("erros", List.of(Map.of("campo", "codigo", "mensagem", e.getMessage())));
        return p;
    }

    /** Wrong e-mail or password, or invalid session: same message for a nonexistent account and a wrong password. */
    @ExceptionHandler(InvalidCredentialsException.class)
    ProblemDetail invalidCredentials(InvalidCredentialsException e) {
        ProblemDetail p = ProblemDetail.forStatusAndDetail(HttpStatus.UNAUTHORIZED, e.getMessage());
        p.setTitle("Não autorizado");
        return p;
    }

    @ExceptionHandler(ResourceNotFoundException.class)
    ProblemDetail notFound(ResourceNotFoundException e) {
        ProblemDetail p = ProblemDetail.forStatusAndDetail(HttpStatus.NOT_FOUND, e.getMessage());
        p.setTitle("Recurso não encontrado");
        p.setProperty("recurso", e.resource());
        p.setProperty("id", e.id());
        return p;
    }

    /** 202: the data was requested from the Chamber; the client retries after the Retry-After. */
    @ExceptionHandler(DataBeingLoadedException.class)
    ResponseEntity<ProblemDetail> loading(DataBeingLoadedException e) {
        ProblemDetail p = ProblemDetail.forStatusAndDetail(HttpStatus.ACCEPTED, e.getMessage());
        p.setTitle("Carregando da Câmara");
        p.setProperty("recurso", e.resource());
        p.setProperty("id", e.id());
        return ResponseEntity.accepted().header("Retry-After", "20").body(p);
    }

    @ExceptionHandler(DataLoadInProgressException.class)
    ProblemDetail loadInProgress(DataLoadInProgressException e) {
        return ProblemDetail.forStatusAndDetail(HttpStatus.CONFLICT, e.getMessage());
    }

    /**
     * 503: the query exceeded the read transaction timeout (see the services). The driver cancels the statement
     * in the database and Spring translates the cancellation (SQLSTATE 57014) into QueryTimeoutException.
     */
    @ExceptionHandler({QueryTimeoutException.class, TransactionTimedOutException.class})
    ResponseEntity<ProblemDetail> slowQuery(RuntimeException e) {
        log.warn("Query timed out: {}", e.getMessage());
        ProblemDetail p = ProblemDetail.forStatusAndDetail(HttpStatus.SERVICE_UNAVAILABLE,
                "A consulta demorou demais. Tente de novo ou use filtros mais específicos.");
        p.setTitle("Consulta excedeu o tempo");
        return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE).header("Retry-After", "10").body(p);
    }

    /** 503: heavy-query slots or the queue of requests to the Chamber are full. */
    @ExceptionHandler(ServiceBusyException.class)
    ResponseEntity<ProblemDetail> busy(ServiceBusyException e) {
        // Observability (B3): makes it visible when the heavy-query limit is hit in real use, to know whether
        // it is worth pre-warming caches (B1) or adjusting the slots (nexopublico.pesadas.simultaneas).
        log.info("Service busy (503): {}", e.getMessage());
        ProblemDetail p = ProblemDetail.forStatusAndDetail(HttpStatus.SERVICE_UNAVAILABLE, e.getMessage());
        p.setTitle("Servidor ocupado");
        return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE)
                .header("Retry-After", String.valueOf(e.seconds())).body(p);
    }

    /**
     * 429: the client's own limit in a use case (e.g. requests to the Chamber per hour). The "limite" property
     * distinguishes this case ("cota") from the general request limit ("requisicoes", in RateLimitFilter).
     */
    @ExceptionHandler(LimitExceededException.class)
    ResponseEntity<ProblemDetail> limitExceeded(LimitExceededException e) {
        ProblemDetail p = ProblemDetail.forStatusAndDetail(HttpStatus.TOO_MANY_REQUESTS, e.getMessage());
        p.setTitle("Limite atingido");
        p.setProperty("limite", "cota");
        return ResponseEntity.status(HttpStatus.TOO_MANY_REQUESTS)
                .header("Retry-After", String.valueOf(e.seconds())).body(p);
    }

    @ExceptionHandler(RuntimeException.class)
    ProblemDetail unexpected(RuntimeException e) {
        log.error("Unexpected error", e);
        return ProblemDetail.forStatusAndDetail(HttpStatus.INTERNAL_SERVER_ERROR, "Erro interno");
    }
}
