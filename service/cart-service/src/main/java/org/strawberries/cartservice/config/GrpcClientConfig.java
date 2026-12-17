package org.strawberries.cartservice.config;

import io.grpc.ManagedChannel;
import io.grpc.ManagedChannelBuilder;
import jakarta.annotation.PreDestroy;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.strawberries.grpc.GetPriceServiceGrpc;

import java.util.concurrent.TimeUnit;

@Configuration
@Slf4j
public class GrpcClientConfig {

    @Value("${grpc.client.product-server.host:localhost}")
    private String grpcHost;

    @Value("${grpc.client.product-server.port:9091}")
    private int grpcPort;

    @Value("${grpc.client.product-server.deadline-ms:10000}")
    private long deadlineMs;

    @Value("${grpc.client.product-server.keep-alive-time-ms:30000}")
    private long keepAliveTimeMs;

    @Value("${grpc.client.product-server.keep-alive-timeout-ms:5000}")
    private long keepAliveTimeoutMs;

    @Value("${grpc.client.product-server.idle-timeout-ms:300000}")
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
    public GetPriceServiceGrpc.GetPriceServiceBlockingStub getPriceServiceBlockingStub(ManagedChannel channel) {
        // Deadline выставляется на каждый вызов в CartService, иначе он истекает с момента создания бина.
        return GetPriceServiceGrpc.newBlockingStub(channel);
    }

    @PreDestroy
    public void shutdown() {
        if (channel != null && !channel.isShutdown()) {
            log.info("Закрытие gRPC канала...");
            channel.shutdown();
        }
    }
}
