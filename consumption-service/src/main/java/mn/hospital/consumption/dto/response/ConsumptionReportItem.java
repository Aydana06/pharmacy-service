package mn.hospital.consumption.dto.response;

public record ConsumptionReportItem(
        String medicineName,
        Long totalQuantity,
        Long transactionCount
) {}
