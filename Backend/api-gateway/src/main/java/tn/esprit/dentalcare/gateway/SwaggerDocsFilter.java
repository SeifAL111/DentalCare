package tn.esprit.dentalcare.gateway;

import java.util.regex.Pattern;
import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.cloud.gateway.filter.GlobalFilter;
import org.springframework.cloud.gateway.filter.NettyWriteResponseFilter;
import org.springframework.cloud.gateway.filter.factory.rewrite.ModifyResponseBodyGatewayFilterFactory;
import org.springframework.core.Ordered;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.node.ObjectNode;

/**
 * Rend « Try it out » utilisable dans le Swagger de la Gateway. Chaque microservice publie sa propre
 * adresse (interne à Docker) dans sa documentation : on la remplace par la Gateway, et on déclare le
 * token Keycloak pour afficher le bouton « Authorize ». Les routes ne changent pas.
 */
@Component
public class SwaggerDocsFilter implements GlobalFilter, Ordered {

    private static final Pattern DOCS = Pattern.compile("/docs/[^/]+/api-docs");

    private final ModifyResponseBodyGatewayFilterFactory modifier;
    private final JsonMapper json = JsonMapper.builder().build();

    public SwaggerDocsFilter(ModifyResponseBodyGatewayFilterFactory modifier) {
        this.modifier = modifier;
    }

    @Override
    public Mono<Void> filter(ServerWebExchange exchange, GatewayFilterChain chain) {
        if (!DOCS.matcher(exchange.getRequest().getURI().getPath()).matches()) {
            return chain.filter(exchange);
        }
        return modifier.apply(new ModifyResponseBodyGatewayFilterFactory.Config()
                        .setRewriteFunction(String.class, String.class, (ex, body) -> Mono.justOrEmpty(adapter(ex, body))))
                .filter(exchange, chain);
    }

    private String adapter(ServerWebExchange exchange, String body) {
        if (body == null || exchange.getResponse().getStatusCode() == null
                || !exchange.getResponse().getStatusCode().is2xxSuccessful()) {
            return body;
        }
        ObjectNode doc = (ObjectNode) json.readTree(body);
        // URL relative : la même adresse que la page Swagger, donc la Gateway
        doc.putArray("servers").addObject().put("url", "/").put("description", "API Gateway");
        doc.withObject("/components/securitySchemes/keycloak")
                .put("type", "http").put("scheme", "bearer").put("bearerFormat", "JWT");
        doc.putArray("security").addObject().putArray("keycloak");
        return json.writeValueAsString(doc);
    }

    /** Doit entourer l'écriture de la réponse. */
    @Override
    public int getOrder() {
        return NettyWriteResponseFilter.WRITE_RESPONSE_FILTER_ORDER - 1;
    }
}
