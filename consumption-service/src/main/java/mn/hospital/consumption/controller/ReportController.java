package mn.hospital.consumption.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import mn.hospital.consumption.dto.response.ConsumptionReportItem;
import mn.hospital.consumption.dto.response.DailyConsumptionDto;
import mn.hospital.consumption.service.ReportService;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.List;

@RestController
@RequestMapping("/reports")
@RequiredArgsConstructor
@Tag(name = "Report", description = "Зарцуулалтын тайлан API")
public class ReportController {

    private final ReportService reportService;

    @GetMapping("/summary")
    @PreAuthorize("hasAnyRole('NURSE','ADMIN')")
    @Operation(summary = "Нийт зарцуулалтын тайлан (JSON)")
    public ResponseEntity<List<ConsumptionReportItem>> getSummary(
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
        return ResponseEntity.ok(
                reportService.getSummaryReport(from.atStartOfDay(), to.atTime(23, 59, 59)));
    }

    @GetMapping("/daily")
    @PreAuthorize("hasAnyRole('NURSE','ADMIN')")
    @Operation(summary = "Өдөр тутмын зарцуулалт (JSON)")
    public ResponseEntity<List<DailyConsumptionDto>> getDaily(
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
        return ResponseEntity.ok(
                reportService.getDailyReport(from.atStartOfDay(), to.atTime(23, 59, 59)));
    }

    @GetMapping("/export/excel")
    @PreAuthorize("hasAnyRole('NURSE','ADMIN')")
    @Operation(summary = "Excel тайлан татаж авах (.xlsx)")
    public ResponseEntity<byte[]> exportExcel(
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to)
            throws Exception {
        byte[] data = reportService.exportToExcel(from.atStartOfDay(), to.atTime(23, 59, 59));
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        "attachment; filename=consumption_" + from + "_" + to + ".xlsx")
                .contentType(MediaType.parseMediaType(
                        "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"))
                .body(data);
    }

    @GetMapping("/export/pdf")
    @PreAuthorize("hasAnyRole('NURSE','ADMIN')")
    @Operation(summary = "PDF тайлан татаж авах")
    public ResponseEntity<byte[]> exportPdf(
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to)
            throws Exception {
        byte[] data = reportService.exportToPdf(from.atStartOfDay(), to.atTime(23, 59, 59));
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        "attachment; filename=consumption_" + from + "_" + to + ".pdf")
                .contentType(MediaType.APPLICATION_PDF)
                .body(data);
    }
}
