package mn.hospital.gateway.filter;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import mn.hospital.gateway.config.JwtUtil;
import mn.hospital.gateway.config.PublicPathsConfig;
import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.cloud.gateway.filter.GlobalFilter;
import org.springframework.core.Ordered;
import org.springframework.core.io.buffer.DataBuffer;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.server.reactive.ServerHttpRequest;
import org.springframework.http.server.reactive.ServerHttpResponse;
import org.springframework.stereotype.Component;
import org.springframework.util.AntPathMatcher;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

import java.nio.charset.StandardCharsets;
import java.util.List;

/**
 * Gateway-ийн JWT баталгаажуулалтын GlobalFilter.
 *
 * Ажиллах дараалал:
 * 1. Public path бол шууд дамжуулна
 * 2. Authorization header шалгана
 * 3. JWT signature + expiry шалгана
 * 4. X-User-Id, X-User-Role header нэмж downstream сервист дамжуулна
 * 5. OPTIONS (preflight) request-г шууд дамжуулна
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class JwtAuthGatewayFilter implements GlobalFilter, Ordered {

    private final JwtUtil jwtUtil;
    private final PublicPathsConfig publicPathsConfig;

    private final AntPathMatcher pathMatcher = new AntPathMatcher();

    @Override
    public int getOrder() {
        return -100; // Security filter - хамгийн эхэнд ажиллана
    }

    @Override
    public Mono<Void> filter(ServerWebExchange exchange, GatewayFilterChain chain) {
        ServerHttpRequest request = exchange.getRequest();
        String path = request.getPath().value();
        String method = request.getMethod().name();

        // 1. OPTIONS preflight → шууд дамжуулна
        if ("OPTIONS".equalsIgnoreCase(method)) {
            return chain.filter(exchange);
        }

        // 2. Public path → auth хэрэггүй
        if (isPublicPath(path)) {
            log.debug("[Gateway] Public path, auth skip: {}", path);
            return chain.filter(exchange);
        }

        // 3. Authorization header шалгана
        List<String> authHeaders = request.getHeaders().get(HttpHeaders.AUTHORIZATION);
        if (authHeaders == null || authHeaders.isEmpty()) {
            return unauthorized(exchange.getResponse(), "Authorization header байхгүй");
        }

        String authHeader = request.getHeaders().getFirst(HttpHeaders.AUTHORIZATION);
        if (!authHeader.startsWith("Bearer ")) {
            return unauthorized(exchange.getResponse(), "Bearer token шаардлагатай");
        }

        String token = authHeader.substring(7).trim();

        // 4. JWT шалгана
        if (!jwtUtil.isValid(token)) {
            return unauthorized(exchange.getResponse(), "JWT хүчингүй эсвэл хугацаа дууссан");
        }

        // 5. Downstream сервист user мэдээлэл дамжуулна
        String userId = jwtUtil.extractUserId(token);
        String role = jwtUtil.extractRole(token);

        log.debug("[Gateway] Auth OK — userId={}, role={}, path={}", userId, role, path);

        ServerHttpRequest mutatedRequest = request.mutate()
                .header(HttpHeaders.AUTHORIZATION, authHeader)
                .header("X-User-Id", userId)
                .header("X-User-Role", role)
                .build();

        return chain.filter(exchange.mutate().request(mutatedRequest).build());
    }

    // Helper: public path тохируулгатай тохирч байгаа эсэх
    private boolean isPublicPath(String path) {
        List<String> publicPaths = publicPathsConfig.getPublicPaths();
        if (publicPaths == null)
            return false;

        // GET /medicines (нийт жагсаалт) - auth хэрэггүй
        // POST /medicines - auth шаардлагатай
        // Тиймээс /medicines зам нь GET-д public
        return publicPaths.stream()
                .anyMatch(pattern -> pathMatcher.match(pattern, path));
    }

    // 401 response
    private Mono<Void> unauthorized(ServerHttpResponse response, String message) {
        log.warn("[Gateway] 401 Unauthorized: {}", message);
        response.setStatusCode(HttpStatus.UNAUTHORIZED);
        response.getHeaders().setContentType(MediaType.APPLICATION_JSON);
        String body = """
                {"status":401,"error":"Unauthorized","message":"%s"}
                """.formatted(message);
        DataBuffer buffer = response.bufferFactory()
                .wrap(body.getBytes(StandardCharsets.UTF_8));
        return response.writeWith(Mono.just(buffer));
    }
}
