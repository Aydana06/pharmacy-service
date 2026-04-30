package mn.hospital.gateway.filter;

import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import reactor.core.publisher.Mono;

import java.time.LocalDateTime;
import java.util.Map;

/**
 * Circuit Breaker нээгдэх үед (downstream сервис унтрах үед)
 * энэ controller-ийн endpoint дуудагдаж, мэдээлэлтэй алдаа буцаана.
 */
@RestController
@Slf4j
public class FallbackController {

    @RequestMapping("/fallback/auth")
    public Mono<ResponseEntity<Map<String, Object>>> authFallback() {
        return fallback("auth-service", "Нэвтрэх үйлчилгээ түр боломжгүй байна");
    }

    @RequestMapping("/fallback/medicine")
    public Mono<ResponseEntity<Map<String, Object>>> medicineFallback() {
        return fallback("medicine-service", "Эмийн мэдээллийн үйлчилгээ түр боломжгүй байна");
    }

    @RequestMapping("/fallback/stock")
    public Mono<ResponseEntity<Map<String, Object>>> stockFallback() {
        return fallback("stock-service", "Нөөцийн удирдлагын үйлчилгээ түр боломжгүй байна");
    }

    @RequestMapping("/fallback/consumption")
    public Mono<ResponseEntity<Map<String, Object>>> consumptionFallback() {
        return fallback("consumption-service", "Тайлангийн үйлчилгээ түр боломжгүй байна");
    }

    private Mono<ResponseEntity<Map<String, Object>>> fallback(String service, String message) {
        log.warn("[Gateway] Circuit breaker fallback: {}", service);
        return Mono.just(ResponseEntity
                .status(HttpStatus.SERVICE_UNAVAILABLE)
                .body(Map.of(
                        "timestamp", LocalDateTime.now().toString(),
                        "status", 503,
                        "error", "Service Unavailable",
                        "message", message,
                        "service", service,
                        "hint", "Түр хүлээгээд дахин оролдоно уу"
                )));
    }
}
