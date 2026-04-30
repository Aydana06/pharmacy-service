package mn.hospital.gateway.filter;

import lombok.extern.slf4j.Slf4j;
import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.cloud.gateway.filter.GlobalFilter;
import org.springframework.core.Ordered;
import org.springframework.http.server.reactive.ServerHttpRequest;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

import java.util.UUID;

/**
 * Бүх хүсэлтийг бүртгэдэг logging filter.
 * X-Request-ID header нэмж trace хийх боломж олгоно.
 */
@Component
@Slf4j
public class LoggingFilter implements GlobalFilter, Ordered {

    @Override
    public int getOrder() {
        return -200; // JwtAuthFilter-с өмнө ажиллана
    }

    @Override
    public Mono<Void> filter(ServerWebExchange exchange, GatewayFilterChain chain) {
        ServerHttpRequest request = exchange.getRequest();
        String requestId = UUID.randomUUID().toString().substring(0, 8);
        long startTime   = System.currentTimeMillis();

        // Хүсэлтэд trace ID нэмэх
        ServerHttpRequest mutated = request.mutate()
                .header("X-Request-ID", requestId)
                .build();

        log.info("[Gateway] → [{} {}] id={} ip={}",
                request.getMethod(),
                request.getPath().value(),
                requestId,
                getClientIp(request));

        return chain.filter(exchange.mutate().request(mutated).build())
                .doFinally(signal -> {
                    long duration = System.currentTimeMillis() - startTime;
                    int status = exchange.getResponse().getStatusCode() != null
                            ? exchange.getResponse().getStatusCode().value() : 0;
                    log.info("[Gateway] ← [{} {}] id={} status={} {}ms",
                            request.getMethod(),
                            request.getPath().value(),
                            requestId, status, duration);
                });
    }

    private String getClientIp(ServerHttpRequest request) {
        String forwarded = request.getHeaders().getFirst("X-Forwarded-For");
        if (forwarded != null && !forwarded.isBlank()) {
            return forwarded.split(",")[0].trim();
        }
        if (request.getRemoteAddress() != null) {
            return request.getRemoteAddress().getAddress().getHostAddress();
        }
        return "unknown";
    }
}
