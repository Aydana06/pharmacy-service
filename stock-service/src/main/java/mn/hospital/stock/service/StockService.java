package mn.hospital.stock.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import mn.hospital.stock.client.MedicineClient;
import mn.hospital.stock.domain.Stock;
import mn.hospital.stock.dto.request.ConsumeRequest;
import mn.hospital.stock.dto.request.ReceiveStockRequest;
import mn.hospital.stock.event.LowStockAlertMessage;
import mn.hospital.stock.event.MaterialConsumedMessage;
import mn.hospital.stock.event.StockReceivedMessage;
import mn.hospital.stock.exception.InsufficientStockException;
import mn.hospital.stock.exception.ResourceNotFoundException;
import mn.hospital.stock.messaging.StockEventPublisher;
import mn.hospital.stock.repository.StockRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
@Slf4j
public class StockService {

        private final StockRepository stockRepository;
        private final StockEventPublisher eventPublisher;
        private final MedicineClient medicineClient;

        @Value("${app.low-stock-threshold:5}")
        private int lowStockThreshold;

        /**
         * Шинэ бараа хүлээн авах.
         * 1. medicine-service-с эмийг баталгаажуулна (REST GET)
         * 2. stock.received event-г RabbitMQ-д publish хийнэ
         * 3. consumption-service тэр event-г сонсоод receipt болон stock-г шинэчилнэ
         *
         * Яагаад stock-г энд шинэчлэхгүй байна вэ?
         * → Event-driven consistency: нэг transaction дотор DB бичих + RabbitMQ publish
         * хийх нь Outbox pattern шаардана. Энэ MVP-д stock-service event publish хийж,
         * consumption-service receipt бүртгэнэ, stock-service дотоод stock-г аль нэг
         * listener-аар шинэчилнэ гэж ойлгоно (доорх StockSelfConsumer харна уу).
         */
        @Transactional
        public void receiveStock(ReceiveStockRequest req, UUID nurseId) {
                log.info("Бараа хүлээн авах: medicineId={}, qty={}, nurse={}",
                                req.getMedicineId(), req.getQuantity(), nurseId);

                // 1. Эм байгаа эсэхийг medicine-service-с шалгана
                MedicineClient.MedicineInfo medicine = medicineClient.getMedicine(req.getMedicineId());

                // 2. Идемпотент key үүсгэнэ
                String messageId = UUID.randomUUID().toString();

                // 3. RabbitMQ-д publish хийнэ
                eventPublisher.publishStockReceived(StockReceivedMessage.builder()
                                .messageId(messageId)
                                .medicineId(medicine.id())
                                .medicineName(medicine.name())
                                .quantity(req.getQuantity())
                                .receivedBy(nurseId)
                                .note(req.getNote())
                                .build());

                log.info("StockReceived event published: msgId={}", messageId);
        }

        /**
         * Эмчилгээний явцад материал зарцуулах.
         * 1. Нөөц хүрэлцэх эсэхийг УРЬДЧИЛАН шалгана (оптимистик)
         * 2. material.consumed event-г publish хийнэ
         * 3. DB-д нөөцийг хасна (transactionally consistent)
         */
        @Transactional
        public void consumeMaterial(ConsumeRequest req, UUID nurseId) {
                log.info("Зарцуулалт: medicineId={}, qty={}, treatment={}, nurse={}",
                                req.getMedicineId(), req.getQuantity(), req.getTreatmentId(), nurseId);

                // 1. Нөөцийг шалгана, байхгүй бол алдаа
                Stock stock = stockRepository
                                .findByMedicineIdAndLocation(req.getMedicineId(), "pharmacy")
                                .orElseThrow(() -> new ResourceNotFoundException(
                                                "Нөөцийн бүртгэл олдсонгүй: medicineId=" + req.getMedicineId()));

                // 2. Хангалттай нөөц байгаа эсэхийг шалгана
                if (stock.getQuantity() < req.getQuantity()) {
                        throw new InsufficientStockException(
                                        "Нөөц хүрэлцэхгүй. Байгаа: " + stock.getQuantity()
                                                        + ", хүссэн: " + req.getQuantity());
                }

                // 3. DB-д нөөцийг хасна
                stock.subtract(req.getQuantity());
                stockRepository.save(stock);

                // 4. Event publish (consumption-service record-г хадгалах)
                String messageId = UUID.randomUUID().toString();
                eventPublisher.publishMaterialConsumed(MaterialConsumedMessage.builder()
                                .messageId(messageId)
                                .medicineId(stock.getMedicineId())
                                .medicineName(stock.getMedicineName())
                                .quantity(req.getQuantity())
                                .treatmentId(req.getTreatmentId())
                                .nurseId(nurseId)
                                .note(req.getNote())
                                .build());

                // 5. Нөөц багассан бол alert publish
                if (stock.getQuantity() <= lowStockThreshold) {
                        eventPublisher.publishLowStockAlert(LowStockAlertMessage.builder()
                                        .stockId(stock.getId())
                                        .medicineId(stock.getMedicineId())
                                        .medicineName(stock.getMedicineName())
                                        .currentQuantity(stock.getQuantity())
                                        .threshold(lowStockThreshold)
                                        .location(stock.getLocation())
                                        .build());
                }

                log.info("Зарцуулалт бүртгэгдлээ: msgId={}, medicine={}, qty={}→{}",
                                messageId, stock.getMedicineName(),
                                stock.getQuantity() + req.getQuantity(), stock.getQuantity());
        }

        @Transactional(readOnly = true)
        public List<Stock> findAll() {
                return stockRepository.findAll();
        }

        @Transactional(readOnly = true)
        public List<Stock> findByLocation(String location) {
                return stockRepository.findByLocation(location);
        }

        @Transactional(readOnly = true)
        public List<Stock> findLowStock(int threshold) {
                return stockRepository.findLowStockItems(threshold);
        }
}
