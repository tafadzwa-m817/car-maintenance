package zw.co.clins.service;

import zw.co.clins.dto.PurchaseOrderRequest;
import zw.co.clins.dto.PurchaseOrderResponse;
import zw.co.clins.dto.ReceiveGoodsRequest;
import zw.co.clins.dto.StockMovementRequest;
import zw.co.clins.entity.InventoryTransaction;
import zw.co.clins.entity.PurchaseOrder;
import zw.co.clins.entity.PurchaseOrderLine;
import zw.co.clins.entity.PurchaseOrderStatus;
import zw.co.clins.entity.SparePart;
import zw.co.clins.entity.Supplier;
import zw.co.clins.exception.BadRequestException;
import zw.co.clins.exception.ResourceNotFoundException;
import zw.co.clins.repository.PurchaseOrderRepository;
import zw.co.clins.repository.SparePartRepository;
import zw.co.clins.security.SecurityUtils;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

/**
 * Purchase-order lifecycle. Receiving goods is the only place stock arrives from
 * outside the workshop, and it does so through {@link SparePartService}, so every
 * receipt lands in the inventory transaction ledger like any other movement.
 */
@Service
public class PurchaseOrderService {

    private final PurchaseOrderRepository purchaseOrderRepository;
    private final SparePartRepository sparePartRepository;
    private final SupplierService supplierService;
    private final SparePartService sparePartService;
    private final AuditService auditService;
    private final MailService mailService;

    public PurchaseOrderService(PurchaseOrderRepository purchaseOrderRepository,
                                SparePartRepository sparePartRepository,
                                SupplierService supplierService,
                                SparePartService sparePartService,
                                AuditService auditService,
                                MailService mailService) {
        this.purchaseOrderRepository = purchaseOrderRepository;
        this.sparePartRepository = sparePartRepository;
        this.supplierService = supplierService;
        this.sparePartService = sparePartService;
        this.auditService = auditService;
        this.mailService = mailService;
    }

    @Transactional(readOnly = true)
    public List<PurchaseOrderResponse> list(PurchaseOrderStatus status, Long supplierId) {
        List<PurchaseOrder> orders;
        if (status != null) {
            orders = purchaseOrderRepository.findByStatusOrderByCreatedAtDesc(status);
        } else if (supplierId != null) {
            orders = purchaseOrderRepository.findBySupplierIdOrderByCreatedAtDesc(supplierId);
        } else {
            orders = purchaseOrderRepository.findAllByOrderByCreatedAtDesc();
        }
        return orders.stream().map(PurchaseOrderResponse::from).toList();
    }

    @Transactional(readOnly = true)
    public PurchaseOrderResponse get(Long id) {
        return PurchaseOrderResponse.from(find(id));
    }

    @Transactional
    public PurchaseOrderResponse create(PurchaseOrderRequest request) {
        Supplier supplier = supplierService.find(request.supplierId());

        PurchaseOrder po = new PurchaseOrder();
        po.setSupplier(supplier);
        po.setExpectedDate(request.expectedDate());
        po.setNotes(request.notes());
        po.setCreatedByUserId(SecurityUtils.currentUserId());

        for (PurchaseOrderRequest.Line line : request.lines()) {
            po.addLine(buildLine(line.sparePartId(), line.quantity(), line.unitCost()));
        }

        PurchaseOrder saved = purchaseOrderRepository.save(po);
        saved.setReference(String.format("PO-%06d", saved.getId()));
        saved = purchaseOrderRepository.save(saved);

        auditService.record("PURCHASE_ORDER_CREATED", "PurchaseOrder", saved.getId(),
                saved.getReference() + " to " + supplier.getName() + ", total " + saved.getTotal());
        return PurchaseOrderResponse.from(saved);
    }

    /**
     * Drafts a purchase order covering every part at or below its reorder level
     * that names this supplier as preferred. Order quantity tops each part back up
     * to twice its reorder level, with a floor of one unit.
     */
    @Transactional
    public PurchaseOrderResponse draftFromReorderList(Long supplierId, LocalDate expectedDate) {
        Supplier supplier = supplierService.find(supplierId);

        List<SparePart> candidates = sparePartRepository.findBelowReorderLevel().stream()
                .filter(p -> supplierId.equals(p.getPreferredSupplierId()))
                .toList();

        if (candidates.isEmpty()) {
            throw new BadRequestException(
                    "No parts below their reorder level list " + supplier.getName() + " as preferred supplier");
        }

        PurchaseOrder po = new PurchaseOrder();
        po.setSupplier(supplier);
        po.setExpectedDate(expectedDate);
        po.setNotes("Auto-drafted from the reorder list");
        po.setCreatedByUserId(SecurityUtils.currentUserId());

        for (SparePart part : candidates) {
            int target = Math.max(part.getReorderLevel() * 2, part.getReorderLevel() + 1);
            int quantity = Math.max(target - part.getQuantityInStock(), 1);
            po.addLine(buildLine(part.getId(), quantity, part.getUnitPrice()));
        }

        PurchaseOrder saved = purchaseOrderRepository.save(po);
        saved.setReference(String.format("PO-%06d", saved.getId()));
        saved = purchaseOrderRepository.save(saved);

        auditService.record("PURCHASE_ORDER_DRAFTED_FROM_REORDER", "PurchaseOrder", saved.getId(),
                saved.getReference() + " with " + saved.getLines().size() + " line(s)");
        return PurchaseOrderResponse.from(saved);
    }

    @Transactional
    public PurchaseOrderResponse update(Long id, PurchaseOrderRequest request) {
        PurchaseOrder po = find(id);
        if (po.getStatus() != PurchaseOrderStatus.DRAFT) {
            throw new BadRequestException("Only a DRAFT purchase order can be edited");
        }

        po.setSupplier(supplierService.find(request.supplierId()));
        po.setExpectedDate(request.expectedDate());
        po.setNotes(request.notes());

        // orphanRemoval on the collection deletes the replaced lines.
        po.getLines().clear();
        for (PurchaseOrderRequest.Line line : request.lines()) {
            po.addLine(buildLine(line.sparePartId(), line.quantity(), line.unitCost()));
        }

        PurchaseOrder saved = purchaseOrderRepository.save(po);
        auditService.record("PURCHASE_ORDER_UPDATED", "PurchaseOrder", saved.getId(), saved.getReference());
        return PurchaseOrderResponse.from(saved);
    }

    /** Marks the order as sent and emails it to the supplier when a contact address exists. */
    @Transactional
    public PurchaseOrderResponse send(Long id) {
        PurchaseOrder po = find(id);
        if (po.getStatus() != PurchaseOrderStatus.DRAFT) {
            throw new BadRequestException("Only a DRAFT purchase order can be sent");
        }
        po.setStatus(PurchaseOrderStatus.SENT);
        po.setSentAt(Instant.now());
        PurchaseOrder saved = purchaseOrderRepository.save(po);

        mailService.send(saved.getSupplier().getEmail(),
                "Purchase order " + saved.getReference(),
                buildOrderEmail(saved));

        auditService.record("PURCHASE_ORDER_SENT", "PurchaseOrder", saved.getId(),
                saved.getReference() + " to " + saved.getSupplier().getName());
        return PurchaseOrderResponse.from(saved);
    }

    /**
     * Receives goods against the order. Each received quantity posts a RECEIVE
     * stock movement, so inventory and the ledger stay in step. Partial receipts
     * move the order to PARTIALLY_RECEIVED; the last one completes it.
     */
    @Transactional
    public PurchaseOrderResponse receive(Long id, ReceiveGoodsRequest request) {
        PurchaseOrder po = find(id);
        if (po.getStatus() == PurchaseOrderStatus.DRAFT) {
            throw new BadRequestException("Send the purchase order before receiving against it");
        }
        if (po.getStatus() == PurchaseOrderStatus.CANCELLED) {
            throw new BadRequestException("This purchase order was cancelled");
        }
        if (po.getStatus() == PurchaseOrderStatus.RECEIVED) {
            throw new BadRequestException("This purchase order is already fully received");
        }

        for (ReceiveGoodsRequest.Line received : request.lines()) {
            PurchaseOrderLine line = po.getLines().stream()
                    .filter(l -> l.getId().equals(received.lineId()))
                    .findFirst()
                    .orElseThrow(() -> new ResourceNotFoundException(
                            "Line " + received.lineId() + " is not on purchase order " + po.getReference()));

            if (received.quantity() > line.getQuantityOutstanding()) {
                throw new BadRequestException("Cannot receive " + received.quantity() + " of "
                        + line.getSparePart().getName() + ": only " + line.getQuantityOutstanding()
                        + " outstanding");
            }

            String reason = "Received on " + po.getReference()
                    + (request.reference() != null ? " (GRN " + request.reference() + ")" : "");
            sparePartService.recordMovement(line.getSparePart().getId(),
                    new StockMovementRequest(InventoryTransaction.Type.RECEIVE,
                            received.quantity(), reason, null));

            line.setQuantityReceived(line.getQuantityReceived() + received.quantity());
        }

        if (po.isFullyReceived()) {
            po.setStatus(PurchaseOrderStatus.RECEIVED);
            po.setReceivedAt(Instant.now());
        } else if (po.isPartiallyReceived()) {
            po.setStatus(PurchaseOrderStatus.PARTIALLY_RECEIVED);
        }

        PurchaseOrder saved = purchaseOrderRepository.save(po);
        auditService.record("PURCHASE_ORDER_RECEIVED", "PurchaseOrder", saved.getId(),
                saved.getReference() + " -> " + saved.getStatus());
        return PurchaseOrderResponse.from(saved);
    }

    @Transactional
    public PurchaseOrderResponse cancel(Long id) {
        PurchaseOrder po = find(id);
        if (po.getStatus() == PurchaseOrderStatus.RECEIVED
                || po.getStatus() == PurchaseOrderStatus.PARTIALLY_RECEIVED) {
            throw new BadRequestException("Goods have already been received against this order");
        }
        po.setStatus(PurchaseOrderStatus.CANCELLED);
        PurchaseOrder saved = purchaseOrderRepository.save(po);
        auditService.record("PURCHASE_ORDER_CANCELLED", "PurchaseOrder", saved.getId(), saved.getReference());
        return PurchaseOrderResponse.from(saved);
    }

    @Transactional
    public void delete(Long id) {
        PurchaseOrder po = find(id);
        if (po.getStatus() != PurchaseOrderStatus.DRAFT) {
            throw new BadRequestException("Only a DRAFT purchase order can be deleted; cancel it instead");
        }
        purchaseOrderRepository.delete(po);
        auditService.record("PURCHASE_ORDER_DELETED", "PurchaseOrder", id, po.getReference());
    }

    private PurchaseOrderLine buildLine(Long sparePartId, int quantity, BigDecimal unitCost) {
        SparePart part = sparePartRepository.findById(sparePartId)
                .orElseThrow(() -> new ResourceNotFoundException("Spare part not found: " + sparePartId));

        PurchaseOrderLine line = new PurchaseOrderLine();
        line.setSparePart(part);
        line.setQuantityOrdered(quantity);
        line.setUnitCost(unitCost != null ? unitCost : part.getUnitPrice());
        return line;
    }

    private String buildOrderEmail(PurchaseOrder po) {
        StringBuilder sb = new StringBuilder();
        sb.append("Purchase order ").append(po.getReference()).append("\n\n");
        for (PurchaseOrderLine line : po.getLines()) {
            sb.append("  ").append(line.getQuantityOrdered()).append(" x ")
                    .append(line.getSparePart().getPartNumber()).append(" ")
                    .append(line.getSparePart().getName())
                    .append(" @ ").append(line.getUnitCost()).append("\n");
        }
        sb.append("\nTotal: ").append(po.getTotal()).append("\n");
        if (po.getExpectedDate() != null) {
            sb.append("Requested delivery: ").append(po.getExpectedDate()).append("\n");
        }
        if (po.getNotes() != null && !po.getNotes().isBlank()) {
            sb.append("\nNotes: ").append(po.getNotes()).append("\n");
        }
        return sb.toString();
    }

    private PurchaseOrder find(Long id) {
        return purchaseOrderRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Purchase order not found: " + id));
    }
}
