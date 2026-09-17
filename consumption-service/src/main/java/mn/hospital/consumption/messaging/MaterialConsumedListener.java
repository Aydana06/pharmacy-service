package mn.hospital.consumption.messaging;

import com.rabbitmq.client.Channel;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import mn.hospital.consumption.domain.Consumption;
import mn.hospital.consumption.event.MaterialConsumedMessage;
import mn.hospital.consumption.repository.ConsumptionRepository;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.amqp.support.AmqpHeaders;
import org.springframework.messaging.handler.annotation.Header;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Timer;

import java.io.IOException;
import java.time.LocalDateTime;

/**
 * stock.consumed.queue-с material.consumed message хүлээж авдаг listener.
 *
 * Idempotency: messageId-гаар давхардсан message-г шүүнэ.
 * Manual ACK: Боловсруулалт амжилттай бол ACK, алдаа гарвал NACK (retry).
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class MaterialConsumedListener {

    private final ConsumptionRepository consumptionRepository;
    private final MeterRegistry meterRegistry;

    @RabbitListener(queues = "stock.consumed.queue", ackMode = "MANUAL")
    @Transactional
    public void onMaterialConsumed(
            MaterialConsumedMessage message,
            Channel channel,
            @Header(AmqpHeaders.DELIVERY_TAG) long deliveryTag) throws IOException {

        Timer.Sample sample = Timer.start(meterRegistry);

        try {
            log.info("[QUEUE] material.consumed: medicineId={}, qty={}, msgId={}",
                    message.getMedicineId(), message.getQuantity(), message.getMessageId());

            // Idempotency шалгалт
            if (message.getMessageId() != null &&
                    consumptionRepository.findByMessageId(message.getMessageId()).isPresent()) {
                log.warn("[QUEUE] Давхардсан message үл тоох: msgId={}", message.getMessageId());
                channel.basicAck(deliveryTag, false);
                return;
            }

            // Зарцуулалт хадгалах
            Consumption consumption = Consumption.builder()
                    .medicineId(message.getMedicineId())
                    .medicineName(message.getMedicineName())
                    .quantity(message.getQuantity())
                    .treatmentId(message.getTreatmentId())
                    .nurseId(message.getNurseId())
                    .consumedAt(LocalDateTime.now())
                    .note(message.getNote())
                    .messageId(message.getMessageId())
                    .build();

            consumptionRepository.save(consumption);

            log.info("[QUEUE] Зарцуулалт хадгалагдлаа: id={}, medicine={}, qty={}",
                    consumption.getId(), consumption.getMedicineName(), consumption.getQuantity());

            // ACK - амжилттай боловсруулсан
            channel.basicAck(deliveryTag, false);

        } catch (Exception ex) {
            log.error("[QUEUE] Боловсруулалт амжилтгүй: msgId={}, алдаа: {}",
                    message.getMessageId(), ex.getMessage(), ex);
            // NACK + requeue=false → DLQ руу явна (retry policy хийгдсэн)
            channel.basicNack(deliveryTag, false, false);
        } finally {
            sample.stop(meterRegistry.timer(
                    "event.processing.time",
                    "service", "consumption-service",
                    "queue", "stock.consumed.queue"));
        }
    }
}
