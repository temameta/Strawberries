package org.strawberries.gatewayservice.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.cloud.gateway.filter.GlobalFilter;
import org.springframework.core.Ordered;
import org.springframework.http.HttpStatus;
import org.springframework.security.oauth2.client.ReactiveOAuth2AuthorizedClientManager;
import org.springframework.security.oauth2.client.OAuth2AuthorizeRequest;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

@Component
public class ServiceTokenFilter implements GlobalFilter, Ordered {

    private final ReactiveOAuth2AuthorizedClientManager authorizedClientManager;

    @Value("${gateway.security.service-token.enabled:true}")
    private boolean enabled;

    @Value("${gateway.security.service-token.registration:gateway-service-client}")
    private String registrationId;

    public ServiceTokenFilter(ReactiveOAuth2AuthorizedClientManager authorizedClientManager) {
        this.authorizedClientManager = authorizedClientManager;
    }

    @Override
    public Mono<Void> filter(ServerWebExchange exchange, GatewayFilterChain chain) {
        if (!enabled || !isProtectedRoute(exchange.getRequest().getPath().value())) {
            return chain.filter(exchange);
        }

        OAuth2AuthorizeRequest request = OAuth2AuthorizeRequest
                .withClientRegistrationId(registrationId)
                .principal("gateway-service")
                .build();

        return authorizedClientManager.authorize(request)
                .switchIfEmpty(Mono.error(new ResponseStatusException(
                        HttpStatus.SERVICE_UNAVAILABLE, "Cannot obtain service access token")))
                .flatMap(client -> {
                    String token = client.getAccessToken().getTokenValue();
                    var authenticatedRequest = exchange.getRequest().mutate()
                            .headers(headers -> headers.setBearerAuth(token))
                            .build();
                    return chain.filter(exchange.mutate().request(authenticatedRequest).build());
                });
    }

    private boolean isProtectedRoute(String path) {
        return path.startsWith("/api/products/")
                || path.startsWith("/api/orders/")
                || path.startsWith("/api/cart");
    }

    @Override
    public int getOrder() {
        return Ordered.HIGHEST_PRECEDENCE + 100;
    }
}
