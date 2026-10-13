package br.dev.gfmachado.nexopublico.infrastructure.documentacao;

import io.swagger.v3.oas.annotations.OpenAPIDefinition;
import io.swagger.v3.oas.annotations.enums.SecuritySchemeType;
import io.swagger.v3.oas.annotations.info.Info;
import io.swagger.v3.oas.annotations.security.SecurityScheme;
import org.springframework.context.annotation.Configuration;

/**
 * Cabeçalho da documentação OpenAPI (springdoc), gerada das interfaces de presentation/api.
 * Swagger UI em /swagger-ui.html; o JSON em /v3/api-docs.
 */
@Configuration
@OpenAPIDefinition(info = @Info(
        title = "NexoPúblico API",
        version = "v1",
        description = "Pesquisas e métricas sobre os dados abertos da Câmara dos Deputados: gastos, votos, "
                + "proposições, partidos e análises. Só leitura e sem cadastro; limite de requisições por IP. "
                + "Os dados vêm do banco do NexoPúblico, carregado a partir da Câmara; nenhuma consulta chama a "
                + "Câmara diretamente."))
@SecurityScheme(name = "admin", type = SecuritySchemeType.HTTP, scheme = "basic")
public class OpenApiConfig {}
