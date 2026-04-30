package mn.hospital.stock.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import mn.hospital.stock.domain.Stock;
import mn.hospital.stock.dto.request.ConsumeRequest;
import mn.hospital.stock.dto.request.ReceiveStockRequest;
import mn.hospital.stock.service.StockService;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;
import java.util.UUID;

@RestController
@RequestMapping("/stocks")
@RequiredArgsConstructor
@Tag(name = "Stock", description = "Нөөцийн удирдлага API")
public class StockController {

    private final StockService stockService;

    @GetMapping
    @Operation(summary = "Нийт нөөцийн жагсаалт")
    public ResponseEntity<List<Stock>> findAll(
            @RequestParam(required = false) String location) {
        List<Stock> result = (location != null)
                ? stockService.findByLocation(location)
                : stockService.findAll();
        return ResponseEntity.ok(result);
    }

    @GetMapping("/low-stock")
    @Operation(summary = "Нөөц дутагдалтай эмүүд")
    public ResponseEntity<List<Stock>> lowStock(
            @RequestParam(defaultValue = "5") int threshold) {
        return ResponseEntity.ok(stockService.findLowStock(threshold));
    }

    /**
     * POST /stocks/receive
     * Шинэ бараа хүлээн авах.
     * → medicine-service-с эм баталгаажуулж, stock.received event publish хийнэ.
     */
    @PostMapping("/receive")
    // @PreAuthorize("hasAnyRole('NURSE','ADMIN')")
    @Operation(summary = "Шинэ бараа хүлээн авах", description = "stock.received event → RabbitMQ → stock.received.queue")
    public ResponseEntity<Map<String, String>> receiveStock(
            @Valid @RequestBody ReceiveStockRequest req,
            @AuthenticationPrincipal UserDetails userDetails) {
        UUID nurseId = UUID.fromString(userDetails.getUsername());
        stockService.receiveStock(req, nurseId);
        return ResponseEntity.ok(Map.of("message", "Бараа хүлээн авах хүсэлт бүртгэгдлээ"));
    }

    /**
     * POST /stocks/consume
     * Эмчилгээнд зарцуулах.
     * → Нөөц шалгаад DB хасч, material.consumed event publish хийнэ.
     */
    @PostMapping("/consume")
    // @PreAuthorize("hasRole('NURSE')")
    @Operation(summary = "Эмчилгээнд материал зарцуулах", description = "material.consumed event → RabbitMQ → consumption-service")
    public ResponseEntity<Map<String, String>> consume(
            @Valid @RequestBody ConsumeRequest req,
            @AuthenticationPrincipal UserDetails userDetails) {
        UUID nurseId = UUID.fromString(userDetails.getUsername());
        stockService.consumeMaterial(req, nurseId);
        return ResponseEntity.ok(Map.of("message", "Зарцуулалт амжилттай бүртгэгдлээ"));
    }
}
