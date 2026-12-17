package org.strawberries.gatewayservice.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.cloud.gateway.filter.ratelimit.KeyResolver;
import org.springframework.cloud.gateway.filter.ratelimit.RedisRateLimiter;
import org.springframework.cloud.gateway.route.RouteLocator;
import org.springframework.cloud.gateway.route.builder.RouteLocatorBuilder;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.reactive.CorsWebFilter;
import org.springframework.web.cors.reactive.UrlBasedCorsConfigurationSource;
import reactor.core.publisher.Mono;

import java.net.InetSocketAddress;
import java.util.Objects;

@Configuration
public class GatewayConfig {

    @Value("${services.product.uri:http://localhost:8081}")
    private String productServiceUri;

    @Value("${services.order.uri:http://localhost:8083}")
    private String orderServiceUri;

    @Value("${services.cart.uri:http://localhost:8085}")
    private String cartServiceUri;

    @Value("${services.user.uri:http://localhost:8084}")
    private String userServiceUri;

    @Value("${services.notification.uri:http://localhost:8090}")
    private String notificationServiceUri;

    @Bean
    public RouteLocator customRouteLocator(RouteLocatorBuilder builder,
                                           RedisRateLimiter rateLimiter,
                                           KeyResolver apiKeyResolver) {
        return builder.routes()
                .route("product-service", r -> r
                        .path("/api/products/**")
                        .filters(f -> f.stripPrefix(2))
                        .uri(productServiceUri))
                .route("order-service", r -> r
                        .path("/api/orders/**")
                        .filters(f -> f
                                .stripPrefix(2)
                                .requestRateLimiter(c -> c
                                        .setRateLimiter(rateLimiter)
                                        .setKeyResolver(apiKeyResolver)))
                        .uri(orderServiceUri))
                .route("cart-service", r -> r
                        .path("/api/cart/**")
                        .filters(f -> f.requestRateLimiter(c -> c
                                .setRateLimiter(rateLimiter)
                                .setKeyResolver(apiKeyResolver)))
                        .uri(cartServiceUri))
                .route("user-service", r -> r
                        .path("/api/users/**", "/api/admin/**", "/login", "/logout",
                                "/oauth2/**", "/login/oauth2/**")
                        .filters(f -> f.preserveHostHeader())
                        .uri(userServiceUri))
                .route("notification-service", r -> r
                        .path("/api/notification/**")
                        .uri(notificationServiceUri))
                .build();
    }

    @Bean
    public RedisRateLimiter redisRateLimiter() {
        // replenishRate=20 req/s, burstCapacity=40, requestedTokens=1
        return new RedisRateLimiter(20, 40, 1);
    }

    @Bean
    public KeyResolver apiKeyResolver() {
        return exchange -> {
            String userId = exchange.getRequest().getHeaders().getFirst("X-User-Id");
            if (userId != null && !userId.isBlank()) {
                return Mono.just(userId);
            }
            InetSocketAddress remote = exchange.getRequest().getRemoteAddress();
            return Mono.just(remote == null
                    ? "anonymous"
                    : Objects.requireNonNullElse(remote.getAddress(), remote.getHostString()).toString());
        };
    }

    @Bean
    public CorsWebFilter corsWebFilter() {
        CorsConfiguration config = new CorsConfiguration();
        config.addAllowedOriginPattern("*");
        config.addAllowedHeader("*");
        config.addAllowedMethod("*");
        config.setAllowCredentials(true);

        UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/**", config);
        return new CorsWebFilter(source);
    }
}
