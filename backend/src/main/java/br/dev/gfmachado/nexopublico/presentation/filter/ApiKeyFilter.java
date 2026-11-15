package br.dev.gfmachado.nexopublico.presentation.filter;

import br.dev.gfmachado.nexopublico.application.service.ApiKeysService;
import br.dev.gfmachado.nexopublico.application.service.ApiKeyUsageCounter;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;

/**
 * Confere a chave de API pessoal enviada em {@value #CABECALHO} (spec C3) e deixa o resultado na requisição, para o
 * limite de requisições (infrastructure/seguranca/RateLimitFilter, que roda logo depois) escolher o balde.
 * Fica na apresentação porque precisa da aplicação; os dois filtros combinam só pelos nomes dos atributos.
 * Sem o cabeçalho, nada muda. Só existe com as contas ligadas.
 */
@Component
@Order(Ordered.HIGHEST_PRECEDENCE)
@ConditionalOnProperty(name = "nexopublico.contas.habilitado", havingValue = "true")
public class ApiKeyFilter extends OncePerRequestFilter {

    public static final String HEADER = "X-Nexo-Chave";
    static final String KEY_ATTRIBUTE = "nexopublico.chaveApi";
    static final String REJECTED_KEY_ATTRIBUTE = "nexopublico.chaveApiRecusada";

    private final ApiKeysService keys;
    private final ApiKeyUsageCounter usage;

    public ApiKeyFilter(ApiKeysService keys, ApiKeyUsageCounter usage) {
        this.keys = keys;
        this.usage = usage;
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        return request.getHeader(HEADER) == null;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        keys.validate(request.getHeader(HEADER).strip()).ifPresentOrElse(
                id -> {
                    request.setAttribute(KEY_ATTRIBUTE, id);
                    usage.register(id);
                },
                () -> request.setAttribute(REJECTED_KEY_ATTRIBUTE, Boolean.TRUE));
        chain.doFilter(request, response);
    }
}
