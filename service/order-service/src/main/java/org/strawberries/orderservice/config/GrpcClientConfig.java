package org.strawberries.orderservice.config;

import io.grpc.ManagedChannel;
import io.grpc.ManagedChannelBuilder;
import jakarta.annotation.PreDestroy;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.strawberries.grpc.CartServiceGrpc;

import java.util.concurrent.TimeUnit;

@Configuration
@Slf4j
public class GrpcClientConfig {

    @Value("${grpc.client.cart-server.host:localhost}")
    private String grpcHost;

    @Value("${grpc.client.cart-server.port:9090}")
    private int grpcPort;

    @Value("${grpc.client.cart-server.deadline-ms:10000}")
    private long deadlineMs;

    @Value("${grpc.client.cart-server.keep-alive-time-ms:30000}")
    private long keepAliveTimeMs;

    @Value("${grpc.client.cart-server.keep-alive-timeout-ms:5000}")
    private long keepAliveTimeoutMs;

    @Value("${grpc.client.cart-server.idle-timeout-ms:300000}")
    private long idleTimeoutMs;

    private ManagedChannel channel;

    @Bean
    public ManagedChannel managedChannel() {
        channel = ManagedChannelBuilder
                .forAddress(grpcHost, grpcPort)
                .usePlaintext()
                .keepAliveTime(keepAliveTimeMs, TimeUnit.MILLISECONDS)
                .keepAliveTimeout(keepAliveTimeoutMs, TimeUnit.MILLISECONDS)
                .idleTimeout(idleTimeoutMs, TimeUnit.MILLISECONDS)
                .build();

        log.info("gRPC канал создан: {}:{} (deadline={}ms на вызов)", grpcHost, grpcPort, deadlineMs);
        return channel;
    }

    @Bean
    public CartServiceGrpc.CartServiceBlockingStub getCartServiceBlockingStub(ManagedChannel channel) {
        // Deadline выставляется на конкретный вызов, а не при создании бина.
        return CartServiceGrpc.newBlockingStub(channel);
    }

    @PreDestroy
    public void shutdown() {
        if (channel != null && !channel.isShutdown()) {
            log.info("Закрытие gRPC канала...");
            channel.shutdown();
        }
    }
}
