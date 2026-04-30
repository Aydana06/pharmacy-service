package mn.hospital.stock.domain;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;
import java.util.UUID;

/**
 * Нөөцийн бүртгэл.
 * medicine_id нь medicine-service-ийн UUID — cross-service foreign key биш.
 * medicine_name денормализацилсан учраас medicine-service руу хүсэлт илгээхгүй.
 */
@Entity
@Table(name = "stocks",
       uniqueConstraints = @UniqueConstraint(columnNames = {"medicine_id", "location"}))
@Data @Builder @NoArgsConstructor @AllArgsConstructor
public class Stock {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "medicine_id", nullable = false)
    private UUID medicineId;

    @Column(name = "medicine_name", nullable = false)
    private String medicineName;

    @Column(nullable = false)
    private int quantity;

    /** pharmacy | warehouse */
    @Column(nullable = false, length = 50)
    private String location;

    private LocalDateTime updatedAt;

    @PreUpdate
    @PrePersist
    public void touch() {
        this.updatedAt = LocalDateTime.now();
    }

    public void add(int qty) {
        if (qty <= 0) throw new IllegalArgumentException("Нэмэх тоо 0-ээс их байна");
        this.quantity += qty;
    }

    public void subtract(int qty) {
        if (qty <= 0) throw new IllegalArgumentException("Хасах тоо 0-ээс их байна");
        if (this.quantity < qty) {
            throw new IllegalStateException(
                    "Нөөц хүрэлцэхгүй. Байгаа: " + this.quantity + ", хүссэн: " + qty);
        }
        this.quantity -= qty;
    }
}
