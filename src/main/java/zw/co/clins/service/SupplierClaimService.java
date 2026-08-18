package zw.co.clins.service;

import zw.co.clins.dto.SupplierClaimRequest;
import zw.co.clins.dto.SupplierClaimResponse;
import zw.co.clins.entity.SparePart;
import zw.co.clins.entity.Supplier;
import zw.co.clins.entity.SupplierClaim;
import zw.co.clins.exception.BadRequestException;
import zw.co.clins.exception.ResourceNotFoundException;
import zw.co.clins.repository.SparePartRepository;
import zw.co.clins.repository.SupplierClaimRepository;
import zw.co.clins.security.SecurityUtils;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

/**
 * Recovering the cost of a part that failed under warranty from the supplier that
 * sold it. Mirrors the purchase-order lifecycle so the two read alike.
 */
@Service
public class SupplierClaimService {

    private final SupplierClaimRepository claimRepository;
    private final SupplierService supplierService;
    private final SparePartRepository sparePartRepository;
    private final MailService mailService;
    private final AuditService auditService;

    public SupplierClaimService(SupplierClaimRepository claimRepository,
                                SupplierService supplierService,
                                SparePartRepository sparePartRepository,
                                MailService mailService,
                                AuditService auditService) {
        this.claimRepository = claimRepository;
        this.supplierService = supplierService;
        this.sparePartRepository = sparePartRepository;
        this.mailService = mailService;
        this.auditService = auditService;
    }

    @Transactional(readOnly = true)
    public List<SupplierClaimResponse> list(SupplierClaim.Status status, Long supplierId) {
        List<SupplierClaim> claims;
        if (status != null) {
            claims = claimRepository.findByStatusOrderByCreatedAtDesc(status);
        } else if (supplierId != null) {
            claims = claimRepository.findBySupplierIdOrderByCreatedAtDesc(supplierId);
        } else {
            claims = claimRepository.findAllByOrderByCreatedAtDesc();
        }
        return claims.stream().map(SupplierClaimResponse::from).toList();
    }

    @Transactional(readOnly = true)
    public SupplierClaimResponse get(Long id) {
        return SupplierClaimResponse.from(find(id));
    }

    @Transactional
    public SupplierClaimResponse create(SupplierClaimRequest request) {
        Supplier supplier = supplierService.find(request.supplierId());
        SparePart part = sparePartRepository.findById(request.sparePartId())
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Spare part not found: " + request.sparePartId()));

        SupplierClaim claim = new SupplierClaim();
        claim.setSupplier(supplier);
        claim.setSparePart(part);
        claim.setOriginalWorkOrderId(request.originalWorkOrderId());
        claim.setReworkWorkOrderId(request.reworkWorkOrderId());
        claim.setPurchaseOrderId(request.purchaseOrderId());
        claim.setQuantity(request.quantity() != null ? request.quantity() : 1);
        // Default the claim to what the parts actually cost us.
        claim.setClaimedAmount(request.claimedAmount() != null
                ? request.claimedAmount()
                : part.getUnitPrice().multiply(BigDecimal.valueOf(claim.getQuantity())));
        claim.setFaultDescription(request.faultDescription());
        claim.setPartFittedOn(request.partFittedOn());
        claim.setNotes(request.notes());
        claim.setRaisedByUserId(SecurityUtils.currentUserId());

        SupplierClaim saved = claimRepository.save(claim);
        saved.setReference(String.format("WC-%06d", saved.getId()));
        saved = claimRepository.save(saved);

        auditService.record("SUPPLIER_CLAIM_CREATED", "SupplierClaim", saved.getId(),
                saved.getReference() + " against " + supplier.getName()
                        + " for " + saved.getClaimedAmount());
        return SupplierClaimResponse.from(saved);
    }

    @Transactional
    public SupplierClaimResponse update(Long id, SupplierClaimRequest request) {
        SupplierClaim claim = find(id);
        if (claim.getStatus() != SupplierClaim.Status.DRAFT) {
            throw new BadRequestException("Only a DRAFT claim can be edited");
        }

        claim.setSupplier(supplierService.find(request.supplierId()));
        claim.setSparePart(sparePartRepository.findById(request.sparePartId())
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Spare part not found: " + request.sparePartId())));
        claim.setOriginalWorkOrderId(request.originalWorkOrderId());
        claim.setReworkWorkOrderId(request.reworkWorkOrderId());
        claim.setPurchaseOrderId(request.purchaseOrderId());
        claim.setQuantity(request.quantity() != null ? request.quantity() : 1);
        if (request.claimedAmount() != null) {
            claim.setClaimedAmount(request.claimedAmount());
        }
        claim.setFaultDescription(request.faultDescription());
        claim.setPartFittedOn(request.partFittedOn());
        claim.setNotes(request.notes());

        SupplierClaim saved = claimRepository.save(claim);
        auditService.record("SUPPLIER_CLAIM_UPDATED", "SupplierClaim", id, saved.getReference());
        return SupplierClaimResponse.from(saved);
    }

    /** Sends the claim to the supplier and moves it out of draft. */
    @Transactional
    public SupplierClaimResponse submit(Long id) {
        SupplierClaim claim = find(id);
        if (claim.getStatus() != SupplierClaim.Status.DRAFT) {
            throw new BadRequestException("Only a DRAFT claim can be submitted");
        }

        claim.setStatus(SupplierClaim.Status.SUBMITTED);
        claim.setSubmittedAt(Instant.now());
        SupplierClaim saved = claimRepository.save(claim);

        mailService.send(saved.getSupplier().getEmail(),
                "Warranty claim " + saved.getReference(),
                "Warranty claim " + saved.getReference() + "\n\n"
                        + "Part: " + saved.getSparePart().getPartNumber() + " "
                        + saved.getSparePart().getName() + " x" + saved.getQuantity() + "\n"
                        + (saved.getPartFittedOn() != null
                        ? "Fitted on: " + saved.getPartFittedOn() + "\n" : "")
                        + "Amount claimed: " + saved.getClaimedAmount() + "\n\n"
                        + "Fault reported:\n" + saved.getFaultDescription() + "\n");

        auditService.record("SUPPLIER_CLAIM_SUBMITTED", "SupplierClaim", id,
                saved.getReference() + " to " + saved.getSupplier().getName());
        return SupplierClaimResponse.from(saved);
    }

    /**
     * Records the supplier's answer. A credit closes the claim with the amount
     * actually recovered, which is what makes the numbers worth reporting on.
     */
    @Transactional
    public SupplierClaimResponse settle(Long id, SupplierClaim.Status outcome,
                                        BigDecimal creditedAmount, String supplierReference) {
        SupplierClaim claim = find(id);

        if (claim.getStatus() == SupplierClaim.Status.DRAFT) {
            throw new BadRequestException("Submit the claim before recording an outcome");
        }
        if (outcome != SupplierClaim.Status.APPROVED
                && outcome != SupplierClaim.Status.REJECTED
                && outcome != SupplierClaim.Status.CREDITED) {
            throw new BadRequestException("An outcome must be APPROVED, REJECTED or CREDITED");
        }

        claim.setStatus(outcome);
        claim.setSupplierReference(supplierReference);
        if (outcome == SupplierClaim.Status.CREDITED) {
            claim.setCreditedAmount(creditedAmount != null ? creditedAmount : claim.getClaimedAmount());
            claim.setSettledAt(Instant.now());
        } else if (outcome == SupplierClaim.Status.REJECTED) {
            claim.setCreditedAmount(BigDecimal.ZERO);
            claim.setSettledAt(Instant.now());
        }

        SupplierClaim saved = claimRepository.save(claim);
        auditService.record("SUPPLIER_CLAIM_" + outcome, "SupplierClaim", id,
                saved.getReference()
                        + (saved.getCreditedAmount() != null
                        ? ", credited " + saved.getCreditedAmount() : ""));
        return SupplierClaimResponse.from(saved);
    }

    @Transactional
    public void delete(Long id) {
        SupplierClaim claim = find(id);
        if (claim.getStatus() != SupplierClaim.Status.DRAFT) {
            throw new BadRequestException("Only a DRAFT claim can be deleted");
        }
        claimRepository.delete(claim);
        auditService.record("SUPPLIER_CLAIM_DELETED", "SupplierClaim", id, claim.getReference());
    }

    private SupplierClaim find(Long id) {
        return claimRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Warranty claim not found: " + id));
    }
}
