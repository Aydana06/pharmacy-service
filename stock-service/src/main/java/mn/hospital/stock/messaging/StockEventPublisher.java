package mn.hospital.stock.messaging;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import mn.hospital.stock.event.LowStockAlertMessage;
import mn.hospital.stock.event.MaterialConsumedMessage;
import mn.hospital.stock.event.StockReceivedMessage;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;

/**
 * RabbitMQ-д event publish хийх компонент.
 * stock-service нь PUBLISHER - зөвхөн message илгээнэ, хүлээж авахгүй.
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class StockEventPublisher {

    private final RabbitTemplate rabbitTemplate;

    @Value("${app.rabbitmq.exchange}")
    private String exchange;

    @Value("${app.rabbitmq.routing-key.stock-received}")
    private String stockReceivedKey;

    @Value("${app.rabbitmq.routing-key.material-consumed}")
    private String materialConsumedKey;

    @Value("${app.rabbitmq.routing-key.low-stock-alert}")
    private String lowStockAlertKey;

    public void publishStockReceived(StockReceivedMessage message) {
        try {
            message.setTimestamp(LocalDateTime.now().toString());
            rabbitTemplate.convertAndSend(exchange, stockReceivedKey, message);
            log.info("[RabbitMQ] StockReceived publish: medicineId={}, qty={}, msgId={}",
                    message.getMedicineId(), message.getQuantity(), message.getMessageId());
        } catch (Exception e) {
            log.error("[RabbitMQ] StockReceived publish амжилтгүй: {}", e.getMessage(), e);
            throw new RuntimeException("RabbitMQ publish алдаа: " + e.getMessage(), e);
        }
    }

    public void publishMaterialConsumed(MaterialConsumedMessage message) {
        try {
            message.setTimestamp(LocalDateTime.now().toString());
            rabbitTemplate.convertAndSend(exchange, materialConsumedKey, message);
            log.info("[RabbitMQ] MaterialConsumed publish: medicineId={}, qty={}, msgId={}",
                    message.getMedicineId(), message.getQuantity(), message.getMessageId());
        } catch (Exception e) {
            log.error("[RabbitMQ] MaterialConsumed publish амжилтгүй: {}", e.getMessage(), e);
            throw new RuntimeException("RabbitMQ publish алдаа: " + e.getMessage(), e);
        }
    }

    public void publishLowStockAlert(LowStockAlertMessage message) {
        try {
            message.setTimestamp(LocalDateTime.now().toString());
            rabbitTemplate.convertAndSend(exchange, lowStockAlertKey, message);
            log.warn("[RabbitMQ] LowStockAlert publish: medicine={}, qty={}/{}",
                    message.getMedicineName(), message.getCurrentQuantity(), message.getThreshold());
        } catch (Exception e) {
            // Alert publish алдаа нь бизнес логикийг зогсоохгүй - зөвхөн log
            log.error("[RabbitMQ] LowStockAlert publish амжилтгүй: {}", e.getMessage());
        }
    }
}
