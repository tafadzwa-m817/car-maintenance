package zw.co.clins.service;

import zw.co.clins.dto.SparePartRequest;
import zw.co.clins.dto.SparePartResponse;
import zw.co.clins.dto.StockMovementRequest;
import zw.co.clins.entity.InventoryTransaction;
import zw.co.clins.entity.SparePart;
import zw.co.clins.exception.BadRequestException;
import zw.co.clins.exception.ResourceNotFoundException;
import zw.co.clins.repository.InventoryTransactionRepository;
import zw.co.clins.repository.SparePartRepository;
import zw.co.clins.security.SecurityUtils;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;

@Service
public class SparePartService {

    private final SparePartRepository partRepository;
    private final InventoryTransactionRepository txRepository;

    public SparePartService(SparePartRepository partRepository,
                            InventoryTransactionRepository txRepository) {
        this.partRepository = partRepository;
        this.txRepository = txRepository;
    }

    @Transactional(readOnly = true)
    public List<SparePartResponse> list() {
        return partRepository.findAll().stream().map(SparePartResponse::from).toList();
    }

    @Transactional(readOnly = true)
    public List<SparePartResponse> listBelowReorder() {
        return partRepository.findBelowReorderLevel().stream().map(SparePartResponse::from).toList();
    }

    @Transactional(readOnly = true)
    public SparePartResponse get(Long id) {
        return SparePartResponse.from(find(id));
    }

    @Transactional
    public SparePartResponse create(SparePartRequest request) {
        if (partRepository.existsByPartNumber(request.partNumber())) {
            throw new BadRequestException("Part number already exists: " + request.partNumber());
        }
        SparePart p = new SparePart();
        p.setPartNumber(request.partNumber());
        apply(request, p);
        return SparePartResponse.from(partRepository.save(p));
    }

    @Transactional
    public SparePartResponse update(Long id, SparePartRequest request) {
        SparePart p = find(id);
        // Part number is immutable once created; other fields update freely.
        apply(request, p);
        return SparePartResponse.from(partRepository.save(p));
    }

    /**
     * Applies a stock movement and records an audit transaction. Stock is never
     * mutated directly elsewhere. Throws if an ISSUE would drive stock negative.
     */
    @Transactional
    public SparePartResponse recordMovement(Long id, StockMovementRequest request) {
        SparePart p = find(id);

        int delta = switch (request.type()) {
            case RECEIVE -> Math.abs(request.quantity());
            case ISSUE -> -Math.abs(request.quantity());
            case ADJUST -> request.quantity();
        };

        int newQty = p.getQuantityInStock() + delta;
        if (newQty < 0) {
            throw new BadRequestException("Insufficient stock: have " + p.getQuantityInStock()
                    + ", tried to remove " + Math.abs(delta));
        }
        p.setQuantityInStock(newQty);
        partRepository.save(p);

        InventoryTransaction tx = new InventoryTransaction();
        tx.setSparePart(p);
        tx.setType(request.type());
        tx.setQuantityChange(delta);
        tx.setReason(request.reason());
        tx.setWorkOrderId(request.workOrderId());
        tx.setPerformedByUserId(SecurityUtils.currentUserId());
        txRepository.save(tx);

        return SparePartResponse.from(p);
    }

    @Transactional(readOnly = true)
    public List<InventoryTransaction> history(Long id) {
        find(id);
        return txRepository.findBySparePartIdOrderByCreatedAtDesc(id);
    }

    @Transactional
    public void delete(Long id) {
        partRepository.delete(find(id));
    }

    private SparePart find(Long id) {
        return partRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Spare part not found: " + id));
    }

    private void apply(SparePartRequest r, SparePart p) {
        p.setName(r.name());
        p.setCategory(r.category());
        p.setDescription(r.description());
        p.setUnitPrice(r.unitPrice() != null ? r.unitPrice() : BigDecimal.ZERO);
        p.setReorderLevel(r.reorderLevel() != null ? r.reorderLevel() : 0);
        p.setLocation(r.location());
        p.setPreferredSupplierId(r.preferredSupplierId());
        p.setWarrantyMonths(r.warrantyMonths());
    }
}
