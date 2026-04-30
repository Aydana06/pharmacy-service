package mn.hospital.consumption.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import mn.hospital.consumption.dto.response.ConsumptionReportItem;
import mn.hospital.consumption.dto.response.DailyConsumptionDto;
import mn.hospital.consumption.repository.ConsumptionRepository;

import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.PrintSetup;
import org.apache.poi.ss.usermodel.IndexedColors;
import org.apache.poi.ss.usermodel.FillPatternType;
import org.apache.poi.ss.usermodel.BorderStyle;
import org.apache.poi.ss.usermodel.HorizontalAlignment;
import org.apache.poi.ss.usermodel.VerticalAlignment;
import java.util.List;

import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.ss.usermodel.CellStyle;

import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Cell;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.*;
import com.itextpdf.text.*;
import com.itextpdf.text.pdf.*;

@Service
@RequiredArgsConstructor
@Slf4j
public class ReportService {

    private final ConsumptionRepository consumptionRepository;

    @Transactional(readOnly = true)
    public List<ConsumptionReportItem> getSummaryReport(LocalDateTime from, LocalDateTime to) {
        validateDateRange(from, to);
        return consumptionRepository.findSummaryByPeriod(from, to);
    }

    @Transactional(readOnly = true)
    public List<DailyConsumptionDto> getDailyReport(LocalDateTime from, LocalDateTime to) {
        validateDateRange(from, to);
        log.info("Өдөр тутмын тайлан хүсэлт: {} — {}", from, to);
        return consumptionRepository.findDailyConsumption(from, to);
    }

    // ── Excel export ──────────────────────────────────────────────────────────
    @Transactional(readOnly = true)
    public byte[] exportToExcel(LocalDateTime from, LocalDateTime to) throws IOException {
        validateDateRange(from, to);
        List<DailyConsumptionDto> data = consumptionRepository.findDailyConsumption(from, to);

        try (XSSFWorkbook wb = new XSSFWorkbook();
                ByteArrayOutputStream out = new ByteArrayOutputStream()) {

            Sheet sheet = wb.createSheet("Өдөр тутмын тайлан");

            CellStyle headerStyle = createHeaderStyle(wb);
            CellStyle numStyle = createNumberStyle(wb);
            // Эмийн нэр баганын style: wrap + зүүн тэгш
            CellStyle nameStyle = createNameStyle(wb);

            List<LocalDate> workDays = buildWorkDays(from.toLocalDate(), to.toLocalDate());
            Map<String, Map<LocalDate, Long>> pivot = buildPivot(data);
            List<String> medicines = new ArrayList<>(pivot.keySet());
            Collections.sort(medicines);

            // Header row
            Row header = sheet.createRow(0);
            sheet.getRow(0).setHeightInPoints(30);
            createCell(header, 0, "№", headerStyle);
            createCell(header, 1, "Эм, материалын нэр", headerStyle);
            int col = 2;
            for (LocalDate d : workDays) {
                createCell(header, col++, String.valueOf(d.getDayOfMonth()), headerStyle);
            }

            // Data rows
            int rowIdx = 1;
            for (int i = 0; i < medicines.size(); i++) {
                String name = medicines.get(i);
                Row row = sheet.createRow(rowIdx++);
                row.setHeightInPoints(20);
                createCell(row, 0, String.valueOf(i + 1), numStyle);
                createCell(row, 1, name, nameStyle); // ← nameStyle: wrap=true
                Map<LocalDate, Long> dayMap = pivot.getOrDefault(name, Map.of());
                col = 2;
                for (LocalDate d : workDays) {
                    Cell cell = row.createCell(col++);
                    cell.setCellValue(dayMap.getOrDefault(d, 0L));
                    cell.setCellStyle(numStyle);
                }
            }

            // Total row
            Row total = sheet.createRow(rowIdx);
            createCell(total, 0, "", headerStyle);
            createCell(total, 1, "Нийт", headerStyle);
            col = 2;
            for (LocalDate d : workDays) {
                long sum = medicines.stream()
                        .mapToLong(n -> pivot.getOrDefault(n, Map.of()).getOrDefault(d, 0L))
                        .sum();
                Cell cell = total.createCell(col++);
                cell.setCellValue(sum);
                cell.setCellStyle(numStyle);
            }

            // Column widths
            sheet.createFreezePane(0, 1);
            sheet.setColumnWidth(0, 2000); // №
            sheet.setColumnWidth(1, 10000); // Эмийн нэр — өргөн
            for (int i = 2; i < 2 + workDays.size(); i++) {
                sheet.setColumnWidth(i, 1800);
            }

            PrintSetup ps = sheet.getPrintSetup();
            ps.setPaperSize(PrintSetup.A4_PAPERSIZE);
            sheet.setFitToPage(true);

            wb.write(out);
            return out.toByteArray();
        }
    }

    // ── PDF export ────────────────────────────────────────────────────────────
    @Transactional(readOnly = true)
    public byte[] exportToPdf(LocalDateTime from, LocalDateTime to) throws Exception {
        validateDateRange(from, to);
        List<DailyConsumptionDto> data = consumptionRepository.findDailyConsumption(from, to);

        ByteArrayOutputStream out = new ByteArrayOutputStream();
        Document doc = new Document(PageSize.A4.rotate(), 20, 20, 20, 40);
        PdfWriter.getInstance(doc, out);
        doc.open();

        // Font
        BaseFont bf;
        try {
            bf = BaseFont.createFont("fonts/ARIAL.TTF", BaseFont.IDENTITY_H, BaseFont.EMBEDDED);
        } catch (Exception e) {
            log.warn("Arial font олдсонгүй, Helvetica ашиглана: {}", e.getMessage());
            bf = BaseFont.createFont(BaseFont.HELVETICA, BaseFont.CP1252, BaseFont.NOT_EMBEDDED);
        }

        com.itextpdf.text.Font titleFont = new com.itextpdf.text.Font(bf, 13, com.itextpdf.text.Font.BOLD);
        com.itextpdf.text.Font headerFont = new com.itextpdf.text.Font(bf, 9, com.itextpdf.text.Font.BOLD);
        com.itextpdf.text.Font bodyFont = new com.itextpdf.text.Font(bf, 8);

        // Title
        Paragraph title = new Paragraph(
                "Материал зарцуулалтын тайлан\n" + from.toLocalDate() + " — " + to.toLocalDate(),
                titleFont);
        title.setAlignment(Element.ALIGN_CENTER);
        doc.add(title);
        doc.add(new Paragraph(" "));

        List<LocalDate> workDays = buildWorkDays(from.toLocalDate(), to.toLocalDate());
        Map<String, Map<LocalDate, Long>> pivot = buildPivot(data);
        List<String> medicines = new ArrayList<>(pivot.keySet());
        Collections.sort(medicines);

        int cols = 2 + workDays.size();
        PdfPTable table = new PdfPTable(cols);
        table.setWidthPercentage(100);

        // ── Баганын харьцааны өргөн тохируулалт
        float[] colWidths = new float[cols];
        colWidths[0] = 1.5f;
        colWidths[1] = 8f;
        for (int i = 2; i < cols; i++) {
            colWidths[i] = 1.2f;
        }
        table.setWidths(colWidths);

        // Header row
        table.addCell(pdfHeaderCell("№", headerFont));
        table.addCell(pdfHeaderCell("Эм, материалын нэр", headerFont));
        for (LocalDate d : workDays) {
            table.addCell(pdfHeaderCell(String.valueOf(d.getDayOfMonth()), headerFont));
        }

        // Data rows
        for (int i = 0; i < medicines.size(); i++) {
            String name = medicines.get(i);
            table.addCell(pdfNumCell(String.valueOf(i + 1), bodyFont));
            table.addCell(pdfNameCell(name, bodyFont)); // ← зүүн тэгшлэлтэй
            Map<LocalDate, Long> dayMap = pivot.getOrDefault(name, Map.of());
            for (LocalDate d : workDays) {
                table.addCell(pdfNumCell(String.valueOf(dayMap.getOrDefault(d, 0L)), bodyFont));
            }
        }

        // Total row
        table.addCell(pdfHeaderCell("", headerFont));
        table.addCell(pdfHeaderCell("Нийт үйлчилгээ", headerFont));
        for (LocalDate d : workDays) {
            long sum = medicines.stream()
                    .mapToLong(n -> pivot.getOrDefault(n, Map.of()).getOrDefault(d, 0L))
                    .sum();
            table.addCell(pdfHeaderCell(String.valueOf(sum), headerFont));
        }

        doc.add(table);

        Paragraph footer = new Paragraph(
                from.getYear() + " он " + from.getMonthValue() + " сар", bodyFont);
        footer.setAlignment(Element.ALIGN_RIGHT);
        doc.add(new Paragraph("\n"));
        doc.add(footer);

        doc.close();
        return out.toByteArray();
    }

    // ── Helper methods

    private void validateDateRange(LocalDateTime from, LocalDateTime to) {
        if (from.isAfter(to)) {
            throw new IllegalArgumentException("'from' огноо 'to'-оос хойш байж болохгүй");
        }
        if (from.plusYears(1).isBefore(to)) {
            throw new IllegalArgumentException("Тайлангийн хугацаа 1 жилээс хэтрэхгүй байна");
        }
    }

    private List<LocalDate> buildWorkDays(LocalDate from, LocalDate to) {
        List<LocalDate> days = new ArrayList<>();
        LocalDate d = from;
        while (!d.isAfter(to)) {
            if (d.getDayOfWeek() != DayOfWeek.SATURDAY && d.getDayOfWeek() != DayOfWeek.SUNDAY) {
                days.add(d);
            }
            d = d.plusDays(1);
        }
        return days;
    }

    private Map<String, Map<LocalDate, Long>> buildPivot(List<DailyConsumptionDto> data) {
        Map<String, Map<LocalDate, Long>> pivot = new HashMap<>();
        for (DailyConsumptionDto item : data) {
            pivot.computeIfAbsent(item.medicineName(), k -> new HashMap<>())
                    .merge(item.day(), item.count(), Long::sum);
        }
        return pivot;
    }

    // Excel styles

    private CellStyle createHeaderStyle(Workbook wb) {
        CellStyle s = wb.createCellStyle();
        org.apache.poi.ss.usermodel.Font font = wb.createFont();
        font.setBold(true);
        s.setFont(font);
        s.setFillForegroundColor(IndexedColors.LIGHT_CORNFLOWER_BLUE.getIndex());
        s.setFillPattern(FillPatternType.SOLID_FOREGROUND);
        s.setBorderBottom(BorderStyle.THIN);
        s.setBorderTop(BorderStyle.THIN);
        s.setBorderLeft(BorderStyle.THIN);
        s.setBorderRight(BorderStyle.THIN);
        s.setAlignment(HorizontalAlignment.CENTER);
        s.setVerticalAlignment(VerticalAlignment.CENTER);
        s.setWrapText(true);
        return s;
    }

    private CellStyle createNumberStyle(Workbook wb) {
        CellStyle s = wb.createCellStyle();
        s.setBorderBottom(BorderStyle.HAIR);
        s.setBorderLeft(BorderStyle.THIN);
        s.setBorderRight(BorderStyle.THIN);
        s.setAlignment(HorizontalAlignment.CENTER);
        s.setVerticalAlignment(VerticalAlignment.CENTER);
        return s;
    }

    /** Эмийн нэр баганад зориулсан style: wrap=true, зүүн тэгш */
    private CellStyle createNameStyle(Workbook wb) {
        CellStyle s = wb.createCellStyle();
        s.setBorderBottom(BorderStyle.HAIR);
        s.setBorderTop(BorderStyle.HAIR);
        s.setBorderLeft(BorderStyle.THIN);
        s.setBorderRight(BorderStyle.THIN);
        s.setAlignment(HorizontalAlignment.LEFT);
        s.setVerticalAlignment(VerticalAlignment.CENTER);
        s.setWrapText(true);
        return s;
    }

    private void createCell(Row row, int col, String value, CellStyle style) {
        Cell cell = row.createCell(col);
        cell.setCellValue(value);
        if (style != null)
            cell.setCellStyle(style);
    }

    // PDF cell helpers

    /** Толгой мөрийн нүд: цэнхэр дэвсгэр, тод */
    private PdfPCell pdfHeaderCell(String text, com.itextpdf.text.Font font) {
        PdfPCell cell = new PdfPCell(new Phrase(text, font));
        cell.setHorizontalAlignment(Element.ALIGN_CENTER);
        cell.setVerticalAlignment(Element.ALIGN_MIDDLE);
        cell.setBackgroundColor(new BaseColor(173, 216, 230)); // light blue
        cell.setPadding(4);
        cell.setNoWrap(false);
        return cell;
    }

    /** Тоон утгын нүд: голлуулсан */
    private PdfPCell pdfNumCell(String text, com.itextpdf.text.Font font) {
        PdfPCell cell = new PdfPCell(new Phrase(text, font));
        cell.setHorizontalAlignment(Element.ALIGN_CENTER);
        cell.setVerticalAlignment(Element.ALIGN_MIDDLE);
        cell.setPadding(3);
        return cell;
    }

    /** Эмийн нэрийн нүд: зүүн тэгш, wrap=true */
    private PdfPCell pdfNameCell(String text, com.itextpdf.text.Font font) {
        PdfPCell cell = new PdfPCell(new Phrase(text, font));
        cell.setHorizontalAlignment(Element.ALIGN_LEFT);
        cell.setVerticalAlignment(Element.ALIGN_MIDDLE);
        cell.setPadding(4);
        cell.setNoWrap(false);
        return cell;
    }
}