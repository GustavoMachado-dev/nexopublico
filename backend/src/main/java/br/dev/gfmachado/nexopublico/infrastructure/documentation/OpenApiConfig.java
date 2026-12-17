package br.dev.gfmachado.nexopublico.infrastructure.documentation;

import io.swagger.v3.oas.annotations.OpenAPIDefinition;
import io.swagger.v3.oas.annotations.enums.SecuritySchemeIn;
import io.swagger.v3.oas.annotations.enums.SecuritySchemeType;
import io.swagger.v3.oas.annotations.info.Info;
import io.swagger.v3.oas.annotations.security.SecurityScheme;
import io.swagger.v3.oas.annotations.servers.Server;
import org.springframework.context.annotation.Configuration;

/**
 * Header of the OpenAPI documentation (springdoc), generated from the presentation/api interfaces.
 * Swagger UI at /swagger-ui.html; the JSON at /v3/api-docs.
 *
 * The personal API key is only declared (Swagger UI's Authorize button), with no security requirement: the API
 * responds without it. The server is the page's own address ("/"): behind the proxy, the generated one would be
 * http://, which the browser blocks as mixed content in Swagger UI's "Try it out".
 */
@Configuration
@OpenAPIDefinition(info = @Info(
        title = "NexoPúblico API",
        version = "v1",
        description = "Pesquisas e métricas sobre os dados abertos da Câmara dos Deputados: gastos, votos, "
                + "proposições, partidos e análises. Só leitura e sem cadastro; limite de requisições por IP, ou por "
                + "chave quando uma chave de API pessoal é enviada no cabeçalho X-Nexo-Chave (criada em Minha conta, no "
                + "site). Os dados vêm do banco do NexoPúblico, carregado a partir da Câmara; nenhuma consulta chama a "
                + "Câmara diretamente."),
        servers = @Server(url = "/"))
@SecurityScheme(name = "chaveApi", type = SecuritySchemeType.APIKEY, in = SecuritySchemeIn.HEADER, paramName = "X-Nexo-Chave",
        description = "Opcional. Chave pessoal com limite de requisições próprio, em vez do limite por IP.")
/** OpenAPI header of the public API (springdoc) and the API key security scheme shown in the Swagger UI. */
public class OpenApiConfig {}
