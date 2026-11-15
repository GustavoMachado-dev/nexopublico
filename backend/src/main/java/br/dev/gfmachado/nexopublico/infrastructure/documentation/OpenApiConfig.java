package br.dev.gfmachado.nexopublico.infrastructure.documentation;

import io.swagger.v3.oas.annotations.OpenAPIDefinition;
import io.swagger.v3.oas.annotations.enums.SecuritySchemeIn;
import io.swagger.v3.oas.annotations.enums.SecuritySchemeType;
import io.swagger.v3.oas.annotations.info.Info;
import io.swagger.v3.oas.annotations.security.SecurityScheme;
import org.springframework.context.annotation.Configuration;

/**
 * Cabeçalho da documentação OpenAPI (springdoc), gerada das interfaces de presentation/api.
 * Swagger UI em /swagger-ui.html; o JSON em /v3/api-docs.
 *
 * A chave de API pessoal é só declarada (botão Authorize da Swagger UI), sem requisito de segurança: a API responde
 * sem ela.
 */
@Configuration
@OpenAPIDefinition(info = @Info(
        title = "NexoPúblico API",
        version = "v1",
        description = "Pesquisas e métricas sobre os dados abertos da Câmara dos Deputados: gastos, votos, "
                + "proposições, partidos e análises. Só leitura e sem cadastro; limite de requisições por IP, ou por "
                + "chave quando uma chave de API pessoal é enviada no cabeçalho X-Nexo-Chave (criada em Minha conta, no "
                + "site). Os dados vêm do banco do NexoPúblico, carregado a partir da Câmara; nenhuma consulta chama a "
                + "Câmara diretamente."))
@SecurityScheme(name = "chaveApi", type = SecuritySchemeType.APIKEY, in = SecuritySchemeIn.HEADER, paramName = "X-Nexo-Chave",
        description = "Opcional. Chave pessoal com limite de requisições próprio, em vez do limite por IP.")
public class OpenApiConfig {}
