package br.dev.gfmachado.nexopublico.presentation.validation;

import br.dev.gfmachado.nexopublico.application.service.SincronizacaoService.CargaEmAndamentoException;
import br.dev.gfmachado.nexopublico.core.exception.CodigoInvalidoException;
import br.dev.gfmachado.nexopublico.core.exception.CredenciaisInvalidasException;
import br.dev.gfmachado.nexopublico.core.exception.DadoEmCargaException;
import br.dev.gfmachado.nexopublico.core.exception.DadoInvalidoException;
import br.dev.gfmachado.nexopublico.core.exception.LimiteExcedidoException;
import br.dev.gfmachado.nexopublico.core.exception.RecursoNaoEncontradoException;
import br.dev.gfmachado.nexopublico.core.exception.ServicoOcupadoException;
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
 * Traduz exceções em respostas Problem Details (RFC 9457). Os erros padrão do Spring MVC (validação,
 * parâmetro com tipo errado, rota inexistente...) são tratados pela classe base.
 */
@RestControllerAdvice
public class TratamentoErros extends ResponseEntityExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(TratamentoErros.class);

    /** Parâmetros inválidos: diz qual campo falhou e por quê (inclui tipo errado, ex.: ano=abc). */
    @Override
    protected ResponseEntity<Object> handleMethodArgumentNotValid(MethodArgumentNotValidException e, HttpHeaders headers,
                                                                  HttpStatusCode status, WebRequest request) {
        ProblemDetail p = ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST, "Parâmetros inválidos");
        p.setTitle("Requisição inválida");
        p.setProperty("erros", e.getFieldErrors().stream()
                .map(f -> Map.of(
                        "campo", f.getField(),
                        "valor", String.valueOf(f.getRejectedValue()),
                        "mensagem", f.isBindingFailure() ? "tipo inválido" : String.valueOf(f.getDefaultMessage())))
                .toList());
        return ResponseEntity.badRequest().body(p);
    }

    /** Validação de parâmetros avulsos (@RequestParam, @PathVariable) e de records, pelo método do controller. */
    @Override
    protected ResponseEntity<Object> handleHandlerMethodValidationException(HandlerMethodValidationException e,
                                                                            HttpHeaders headers, HttpStatusCode status,
                                                                            WebRequest request) {
        List<Map<String, String>> erros = new ArrayList<>();
        for (ParameterValidationResult r : e.getParameterValidationResults()) {
            if (r instanceof ParameterErrors pe) {
                pe.getFieldErrors().forEach(f -> erros.add(Map.of("campo", f.getField(),
                        "valor", String.valueOf(f.getRejectedValue()),
                        "mensagem", f.isBindingFailure() ? "tipo inválido" : String.valueOf(f.getDefaultMessage()))));
            } else {
                String nome = r.getMethodParameter().getParameterName();
                r.getResolvableErrors().forEach(erro -> erros.add(Map.of("campo", String.valueOf(nome),
                        "valor", String.valueOf(r.getArgument()), "mensagem", String.valueOf(erro.getDefaultMessage()))));
            }
        }
        ProblemDetail p = ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST, "Parâmetros inválidos");
        p.setTitle("Requisição inválida");
        p.setProperty("erros", erros);
        return ResponseEntity.badRequest().body(p);
    }

    @ExceptionHandler(ParametroInvalidoException.class)
    ProblemDetail parametroInvalido(ParametroInvalidoException e) {
        ProblemDetail p = ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST, "Parâmetros inválidos");
        p.setTitle("Requisição inválida");
        p.setProperty("erros", List.of(Map.of("campo", e.campo(), "mensagem", e.getMessage())));
        return p;
    }

    /** Regra do domínio violada (ex.: senha curta): o detalhe é a mensagem, que o site mostra junto ao campo. */
    @ExceptionHandler(DadoInvalidoException.class)
    ProblemDetail dadoInvalido(DadoInvalidoException e) {
        ProblemDetail p = ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST, e.getMessage());
        p.setTitle("Dado inválido");
        p.setProperty("erros", List.of(Map.of("campo", e.campo(), "mensagem", e.getMessage())));
        return p;
    }

    @ExceptionHandler(CodigoInvalidoException.class)
    ProblemDetail codigoInvalido(CodigoInvalidoException e) {
        ProblemDetail p = ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST, e.getMessage());
        p.setTitle("Código inválido");
        p.setProperty("erros", List.of(Map.of("campo", "codigo", "mensagem", e.getMessage())));
        return p;
    }

    /** E-mail ou senha incorretos, ou sessão inválida: mesma mensagem para conta inexistente e senha errada. */
    @ExceptionHandler(CredenciaisInvalidasException.class)
    ProblemDetail credenciaisInvalidas(CredenciaisInvalidasException e) {
        ProblemDetail p = ProblemDetail.forStatusAndDetail(HttpStatus.UNAUTHORIZED, e.getMessage());
        p.setTitle("Não autorizado");
        return p;
    }

    @ExceptionHandler(RecursoNaoEncontradoException.class)
    ProblemDetail naoEncontrado(RecursoNaoEncontradoException e) {
        ProblemDetail p = ProblemDetail.forStatusAndDetail(HttpStatus.NOT_FOUND, e.getMessage());
        p.setTitle("Recurso não encontrado");
        p.setProperty("recurso", e.recurso());
        p.setProperty("id", e.id());
        return p;
    }

    /** 202: o dado foi pedido à Câmara; o cliente tenta de novo depois do Retry-After. */
    @ExceptionHandler(DadoEmCargaException.class)
    ResponseEntity<ProblemDetail> emCarga(DadoEmCargaException e) {
        ProblemDetail p = ProblemDetail.forStatusAndDetail(HttpStatus.ACCEPTED, e.getMessage());
        p.setTitle("Carregando da Câmara");
        p.setProperty("recurso", e.recurso());
        p.setProperty("id", e.id());
        return ResponseEntity.accepted().header("Retry-After", "20").body(p);
    }

    @ExceptionHandler(CargaEmAndamentoException.class)
    ProblemDetail cargaEmAndamento(CargaEmAndamentoException e) {
        return ProblemDetail.forStatusAndDetail(HttpStatus.CONFLICT, e.getMessage());
    }

    /**
     * 503: a consulta passou do timeout da transação de leitura (ver os services). O driver cancela o comando
     * no banco e o Spring traduz o cancelamento (SQLSTATE 57014) em QueryTimeoutException.
     */
    @ExceptionHandler({QueryTimeoutException.class, TransactionTimedOutException.class})
    ResponseEntity<ProblemDetail> consultaLenta(RuntimeException e) {
        log.warn("Consulta excedeu o tempo: {}", e.getMessage());
        ProblemDetail p = ProblemDetail.forStatusAndDetail(HttpStatus.SERVICE_UNAVAILABLE,
                "A consulta demorou demais. Tente de novo ou use filtros mais específicos.");
        p.setTitle("Consulta excedeu o tempo");
        return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE).header("Retry-After", "10").body(p);
    }

    /** 503: vagas para consultas pesadas ou fila de pedidos à Câmara cheias. */
    @ExceptionHandler(ServicoOcupadoException.class)
    ResponseEntity<ProblemDetail> ocupado(ServicoOcupadoException e) {
        // Observabilidade (B3): torna visível quando o limite de consultas pesadas é tocado em uso real,
        // para saber se vale pré-aquecer caches (B1) ou ajustar as vagas (nexopublico.pesadas.simultaneas).
        log.info("Serviço ocupado (503): {}", e.getMessage());
        ProblemDetail p = ProblemDetail.forStatusAndDetail(HttpStatus.SERVICE_UNAVAILABLE, e.getMessage());
        p.setTitle("Servidor ocupado");
        return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE)
                .header("Retry-After", String.valueOf(e.segundos())).body(p);
    }

    /**
     * 429: limite próprio do cliente num caso de uso (ex.: pedidos à Câmara por hora). A propriedade "limite"
     * distingue este caso ("cota") do limite geral de requisições ("requisicoes", em LimiteRequisicoesFilter).
     */
    @ExceptionHandler(LimiteExcedidoException.class)
    ResponseEntity<ProblemDetail> limiteExcedido(LimiteExcedidoException e) {
        ProblemDetail p = ProblemDetail.forStatusAndDetail(HttpStatus.TOO_MANY_REQUESTS, e.getMessage());
        p.setTitle("Limite atingido");
        p.setProperty("limite", "cota");
        return ResponseEntity.status(HttpStatus.TOO_MANY_REQUESTS)
                .header("Retry-After", String.valueOf(e.segundos())).body(p);
    }

    @ExceptionHandler(RuntimeException.class)
    ProblemDetail inesperado(RuntimeException e) {
        log.error("Erro inesperado", e);
        return ProblemDetail.forStatusAndDetail(HttpStatus.INTERNAL_SERVER_ERROR, "Erro interno");
    }
}
