package com.pm.apigateway.filter;

import java.time.Duration;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.cloud.gateway.filter.GatewayFilter;
import org.springframework.cloud.gateway.filter.factory.AbstractGatewayFilterFactory;
import org.springframework.http.*;
import org.springframework.stereotype.Component;
import org.springframework.web.reactive.function.client.WebClient;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

@Component
public class JwtValidationGatewayFilterFactory extends AbstractGatewayFilterFactory<Object> {
    private final WebClient client;
    public JwtValidationGatewayFilterFactory(WebClient.Builder builder, @Value("${auth.service.url}") String url) {
        super(Object.class);
        client = builder.baseUrl(url).build();
    }
    private Mono<Void> stop(ServerWebExchange exchange,int code) {
        exchange.getResponse().setStatusCode(HttpStatusCode.valueOf(code));
        return exchange.getResponse().setComplete();
    }
    @Override public GatewayFilter apply(Object config) {
        return (exchange,chain) -> {
            var header = exchange.getRequest().getHeaders().getFirst(HttpHeaders.AUTHORIZATION);
            if (header == null || !header.startsWith("Bearer ") || header.substring(7).isBlank())
                return stop(exchange,401);
            return client.get().uri("/validate").header(HttpHeaders.AUTHORIZATION, header)
                .exchangeToMono(r -> r.releaseBody().thenReturn(r.statusCode().value()))
                .timeout(Duration.ofSeconds(5)).onErrorReturn(503)
                .flatMap(s -> s == 200 ? chain.filter(exchange) : stop(exchange,s == 401 ? 401 : 503));
        };
    }
}
