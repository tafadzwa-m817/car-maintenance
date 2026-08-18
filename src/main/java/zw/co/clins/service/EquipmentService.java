package zw.co.clins.service;

import zw.co.clins.dto.EquipmentRequest;
import zw.co.clins.dto.EquipmentResponse;
import zw.co.clins.entity.Equipment;
import zw.co.clins.entity.EquipmentStatus;
import zw.co.clins.exception.ResourceNotFoundException;
import zw.co.clins.repository.EquipmentRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class EquipmentService {

    private final EquipmentRepository equipmentRepository;

    public EquipmentService(EquipmentRepository equipmentRepository) {
        this.equipmentRepository = equipmentRepository;
    }

    @Transactional(readOnly = true)
    public List<EquipmentResponse> list() {
        return equipmentRepository.findAll().stream().map(EquipmentResponse::from).toList();
    }

    @Transactional(readOnly = true)
    public EquipmentResponse get(Long id) {
        return EquipmentResponse.from(find(id));
    }

    @Transactional
    public EquipmentResponse create(EquipmentRequest request) {
        Equipment e = new Equipment();
        apply(request, e);
        return EquipmentResponse.from(equipmentRepository.save(e));
    }

    @Transactional
    public EquipmentResponse update(Long id, EquipmentRequest request) {
        Equipment e = find(id);
        apply(request, e);
        return EquipmentResponse.from(equipmentRepository.save(e));
    }

    @Transactional
    public void delete(Long id) {
        equipmentRepository.delete(find(id));
    }

    private Equipment find(Long id) {
        return equipmentRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Equipment not found: " + id));
    }

    private void apply(EquipmentRequest r, Equipment e) {
        e.setName(r.name());
        e.setCategory(r.category());
        e.setSerialNumber(r.serialNumber());
        e.setManufacturer(r.manufacturer());
        e.setModel(r.model());
        e.setStatus(r.status() != null ? r.status() : EquipmentStatus.OPERATIONAL);
        e.setLocation(r.location());
        e.setPurchaseDate(r.purchaseDate());
        if (r.runHours() != null) {
            e.setRunHours(r.runHours());
        }
        e.setNotes(r.notes());
        e.setBranchId(r.branchId());
    }
}
