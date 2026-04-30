package mn.hospital.medicine.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import mn.hospital.medicine.domain.Medicine;
import mn.hospital.medicine.dto.request.CreateMedicineRequest;
import mn.hospital.medicine.service.MedicineService;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/medicines")
@RequiredArgsConstructor
@Tag(name = "Medicine", description = "Эмийн жагсаалт удирдах API")
public class MedicineController {

    private final MedicineService medicineService;

    @GetMapping
    @Operation(summary = "Бүх эмийн жагсаалт / хайлт")
    public ResponseEntity<List<Medicine>> findAll(
            @RequestParam(required = false) String search) {
        List<Medicine> result = (search != null && !search.isBlank())
                ? medicineService.search(search)
                : medicineService.findAll();
        return ResponseEntity.ok(result);
    }

    @GetMapping("/{id}")
    @Operation(summary = "ID-гаар эм хайх")
    public ResponseEntity<Medicine> findById(@PathVariable UUID id) {
        return ResponseEntity.ok(medicineService.findById(id));
    }

    @PostMapping
    @PreAuthorize("hasAnyRole('NURSE','ADMIN')")
    @Operation(summary = "Шинэ эм бүртгэх")
    public ResponseEntity<Medicine> create(@Valid @RequestBody CreateMedicineRequest req) {
        return ResponseEntity.status(HttpStatus.CREATED).body(medicineService.create(req));
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasAnyRole('NURSE','ADMIN')")
    @Operation(summary = "Эмийн мэдээлэл шинэчлэх")
    public ResponseEntity<Medicine> update(
            @PathVariable UUID id,
            @Valid @RequestBody CreateMedicineRequest req) {
        return ResponseEntity.ok(medicineService.update(id, req));
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    @Operation(summary = "Эм устгах")
    public ResponseEntity<Void> delete(@PathVariable UUID id) {
        medicineService.delete(id);
        return ResponseEntity.noContent().build();
    }
}
