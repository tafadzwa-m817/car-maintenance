package zw.co.clins.service;

import zw.co.clins.dto.SupplierRequest;
import zw.co.clins.dto.SupplierResponse;
import zw.co.clins.entity.Supplier;
import zw.co.clins.exception.BadRequestException;
import zw.co.clins.exception.ResourceNotFoundException;
import zw.co.clins.repository.SupplierRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class SupplierService {

    private final SupplierRepository supplierRepository;
    private final AuditService auditService;

    public SupplierService(SupplierRepository supplierRepository, AuditService auditService) {
        this.supplierRepository = supplierRepository;
        this.auditService = auditService;
    }

    @Transactional(readOnly = true)
    public List<SupplierResponse> list(boolean activeOnly) {
        List<Supplier> suppliers = activeOnly
                ? supplierRepository.findByActiveTrueOrderByNameAsc()
                : supplierRepository.findAll();
        return suppliers.stream().map(SupplierResponse::from).toList();
    }

    @Transactional(readOnly = true)
    public SupplierResponse get(Long id) {
        return SupplierResponse.from(find(id));
    }

    @Transactional
    public SupplierResponse create(SupplierRequest request) {
        if (supplierRepository.existsByName(request.name())) {
            throw new BadRequestException("A supplier named '" + request.name() + "' already exists");
        }
        Supplier s = new Supplier();
        apply(request, s);
        Supplier saved = supplierRepository.save(s);
        auditService.record("SUPPLIER_CREATED", "Supplier", saved.getId(), "name=" + saved.getName());
        return SupplierResponse.from(saved);
    }

    @Transactional
    public SupplierResponse update(Long id, SupplierRequest request) {
        Supplier s = find(id);
        if (!s.getName().equals(request.name()) && supplierRepository.existsByName(request.name())) {
            throw new BadRequestException("A supplier named '" + request.name() + "' already exists");
        }
        apply(request, s);
        Supplier saved = supplierRepository.save(s);
        auditService.record("SUPPLIER_UPDATED", "Supplier", saved.getId(), "name=" + saved.getName());
        return SupplierResponse.from(saved);
    }

    @Transactional
    public void delete(Long id) {
        Supplier s = find(id);
        supplierRepository.delete(s);
        auditService.record("SUPPLIER_DELETED", "Supplier", id, "name=" + s.getName());
    }

    Supplier find(Long id) {
        return supplierRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Supplier not found: " + id));
    }

    private void apply(SupplierRequest r, Supplier s) {
        s.setName(r.name());
        s.setContactName(r.contactName());
        s.setEmail(r.email());
        s.setPhone(r.phone());
        s.setAddress(r.address());
        s.setPaymentTerms(r.paymentTerms());
        s.setLeadTimeDays(r.leadTimeDays());
        s.setNotes(r.notes());
        if (r.active() != null) {
            s.setActive(r.active());
        }
    }
}
