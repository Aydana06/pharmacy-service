package mn.hospital.consumption.dto.response;

import java.time.LocalDate;

public record DailyConsumptionDto(
        LocalDate day,
        String medicineName,
        Long count
) {}
