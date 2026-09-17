package mn.hospital.consumption.dto.response;

import java.time.LocalDate;

public record ConsumptionReportItem(
                String medicineName,
                Long totalQuantity,
                Long transactionCount) {

}
