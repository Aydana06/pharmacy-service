package mn.hospital.stock.messaging;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import mn.hospital.stock.domain.Stock;
import mn.hospital.stock.domain.StockReceipt;
import mn.hospital.stock.event.StockReceivedMessage;
import mn.hospital.stock.repository.StockReceiptRepository;
import mn.hospital.stock.repository.StockRepository;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Timer;

import java.time.LocalDateTime;

/**
 * stock.received.queue-с message хүлээж авч stock хүснэгтийг шинэчилнэ.
 *
 * Яагаад stock-service дотоо consumer байна вэ?
 * → StockService.receiveStock() нь receipt бүртгэлийг publish-аар гүйцэтгэдэг.
 * Stock-ийн quantity нэмэх ажлыг энэ listener хийнэ.
 * Ингэснээр stock.received queue-г consumption-service ч сонсох боломжтой
 * болно.
 *
 * Idempotency: messageId-гаар давхардсан message-г шүүнэ.
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class StockSelfListener {

        private final StockRepository stockRepository;
        private final StockReceiptRepository receiptRepository;
        private final MeterRegistry meterRegistry;

        @RabbitListener(queues = "stock.received.queue")
        @Transactional
        public void onStockReceived(StockReceivedMessage message) {
                Timer.Sample sample = Timer.start(meterRegistry);
                try {
                        log.info("[QUEUE] stock.received: medicineId={}, qty={}, msgId={}",
                                        message.getMedicineId(), message.getQuantity(), message.getMessageId());

                        // Idempotency шалгалт - нэг message хоёр удаа боловсруулахаас сэргийлнэ
                        if (message.getMessageId() != null &&
                                        receiptRepository.findByMessageId(message.getMessageId()).isPresent()) {
                                log.warn("[QUEUE] Давхардсан message үл тоох: msgId={}", message.getMessageId());
                                return;
                        }

                        // 1. Stock нэмэх (байхгүй бол автоматаар үүсгэнэ)
                        Stock stock = stockRepository
                                        .findByMedicineIdAndLocation(message.getMedicineId(), "pharmacy")
                                        .orElseGet(() -> Stock.builder()
                                                        .medicineId(message.getMedicineId())
                                                        .medicineName(message.getMedicineName())
                                                        .quantity(0)
                                                        .location("pharmacy")
                                                        .build());

                        int before = stock.getQuantity();
                        stock.add(message.getQuantity());
                        stockRepository.save(stock);

                        // 2. Receipt бүртгэл хадгалах
                        receiptRepository.save(StockReceipt.builder()
                                        .medicineId(message.getMedicineId())
                                        .medicineName(message.getMedicineName())
                                        .quantity(message.getQuantity())
                                        .receivedBy(message.getReceivedBy())
                                        .receivedAt(LocalDateTime.now())
                                        .note(message.getNote())
                                        .messageId(message.getMessageId())
                                        .build());

                        log.info("[QUEUE] Нөөц шинэчлэгдлээ: medicine={}, {} → {}",
                                        message.getMedicineName(), before, stock.getQuantity());
                } finally {
                        sample.stop(meterRegistry.timer("event.processing.time",
                                        "service", "stock-service",
                                        "queue", "stock.received.queue"));
                }
        }
}
