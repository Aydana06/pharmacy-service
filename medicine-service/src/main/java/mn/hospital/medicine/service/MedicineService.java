package mn.hospital.medicine.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import mn.hospital.medicine.domain.Medicine;
import mn.hospital.medicine.dto.request.CreateMedicineRequest;
import mn.hospital.medicine.exception.DuplicateResourceException;
import mn.hospital.medicine.exception.ResourceNotFoundException;
import mn.hospital.medicine.repository.MedicineRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
@Slf4j
public class MedicineService {

    private final MedicineRepository medicineRepository;

    @Transactional(readOnly = true)
    public List<Medicine> findAll() {
        return medicineRepository.findAll();
    }

    @Transactional(readOnly = true)
    public List<Medicine> search(String name) {
        return medicineRepository.findByNameContainingIgnoreCase(name.trim());
    }

    @Transactional(readOnly = true)
    public Medicine findById(UUID id) {
        return medicineRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Эм олдсонгүй: " + id));
    }

    @Transactional
    public Medicine create(CreateMedicineRequest req) {
        String name = req.getName().trim();
        if (medicineRepository.existsByName(name)) {
            throw new DuplicateResourceException("'" + name + "' нэртэй эм аль хэдийн бүртгэгдсэн");
        }
        Medicine saved = medicineRepository.save(Medicine.builder()
                .name(name)
                .unit(req.getUnit().trim())
                .price(req.getPrice())
                .build());
        log.info("Шинэ эм бүртгэгдлээ: {} [{}]", saved.getName(), saved.getId());
        return saved;
    }

    @Transactional
    public Medicine update(UUID id, CreateMedicineRequest req) {
        Medicine medicine = findById(id);
        String newName = req.getName().trim();
        // Өөрөөсөө бусад эмийн нэртэй давхардаж байгаа эсэхийг шалгана
        if (medicineRepository.existsByNameAndIdNot(newName, id)) {
            throw new DuplicateResourceException("'" + newName + "' нэртэй эм аль хэдийн бүртгэгдсэн");
        }
        medicine.setName(newName);
        medicine.setUnit(req.getUnit().trim());
        medicine.setPrice(req.getPrice());
        Medicine saved = medicineRepository.save(medicine);
        log.info("Эмийн мэдээлэл шинэчлэгдлээ: {} [{}]", saved.getName(), saved.getId());
        return saved;
    }

    @Transactional
    public void delete(UUID id) {
        Medicine medicine = findById(id);
        medicineRepository.delete(medicine);
        log.info("Эм устгагдлаа: {} [{}]", medicine.getName(), id);
    }
}
