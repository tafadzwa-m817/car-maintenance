package zw.co.clins.service;

import zw.co.clins.dto.AttachmentResponse;
import zw.co.clins.entity.Attachment;
import zw.co.clins.entity.AttachmentOwnerType;
import zw.co.clins.entity.Invoice;
import zw.co.clins.entity.MaintenanceJob;
import zw.co.clins.entity.Quotation;
import zw.co.clins.entity.Role;
import zw.co.clins.entity.Vehicle;
import zw.co.clins.exception.BadRequestException;
import zw.co.clins.exception.ResourceNotFoundException;
import zw.co.clins.repository.AttachmentRepository;
import zw.co.clins.repository.EquipmentRepository;
import zw.co.clins.repository.InvoiceRepository;
import zw.co.clins.repository.MaintenanceJobRepository;
import zw.co.clins.repository.QuotationRepository;
import zw.co.clins.repository.VehicleRepository;
import zw.co.clins.security.SecurityUtils;
import zw.co.clins.security.UserPrincipal;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

/**
 * File attachments for work orders, vehicles, equipment, invoices and quotations.
 *
 * <p>Visibility mirrors the owning record's own rules: staff overseers see
 * everything, a mechanic sees what they are assigned to, and a customer sees
 * their own vehicles, jobs and billing documents. Upload rights are narrower
 * than read rights — billing documents are staff-only to attach to.
 */
@Service
public class AttachmentService {

    private final AttachmentRepository attachmentRepository;
    private final FileStorageService storageService;
    private final MaintenanceJobRepository jobRepository;
    private final VehicleRepository vehicleRepository;
    private final EquipmentRepository equipmentRepository;
    private final InvoiceRepository invoiceRepository;
    private final QuotationRepository quotationRepository;
    private final AuditService auditService;

    public AttachmentService(AttachmentRepository attachmentRepository,
                             FileStorageService storageService,
                             MaintenanceJobRepository jobRepository,
                             VehicleRepository vehicleRepository,
                             EquipmentRepository equipmentRepository,
                             InvoiceRepository invoiceRepository,
                             QuotationRepository quotationRepository,
                             AuditService auditService) {
        this.attachmentRepository = attachmentRepository;
        this.storageService = storageService;
        this.jobRepository = jobRepository;
        this.vehicleRepository = vehicleRepository;
        this.equipmentRepository = equipmentRepository;
        this.invoiceRepository = invoiceRepository;
        this.quotationRepository = quotationRepository;
        this.auditService = auditService;
    }

    @Transactional(readOnly = true)
    public List<AttachmentResponse> list(AttachmentOwnerType ownerType, Long ownerId) {
        requireReadAccess(ownerType, ownerId);
        return attachmentRepository.findByOwnerTypeAndOwnerIdOrderByUploadedAtDesc(ownerType, ownerId)
                .stream().map(AttachmentResponse::from).toList();
    }

    @Transactional
    public AttachmentResponse upload(AttachmentOwnerType ownerType, Long ownerId,
                                     MultipartFile file, String caption) {
        requireWriteAccess(ownerType, ownerId);

        String original = file.getOriginalFilename();
        if (original == null || original.isBlank()) {
            throw new BadRequestException("The uploaded file has no name");
        }

        String key = storageService.store(file, ownerType.name());

        UserPrincipal principal = SecurityUtils.currentPrincipal();
        Attachment a = new Attachment();
        a.setOwnerType(ownerType);
        a.setOwnerId(ownerId);
        // Strip any path the browser sent; only the leaf name is kept for display.
        a.setFileName(original.replaceAll(".*[/\\\\]", ""));
        a.setContentType(file.getContentType());
        a.setSizeBytes(file.getSize());
        a.setStorageKey(key);
        a.setCaption(caption);
        a.setUploadedByUserId(principal.getId());
        a.setUploadedByUsername(principal.getUsername());

        Attachment saved = attachmentRepository.save(a);
        auditService.record("ATTACHMENT_UPLOADED", ownerType.name(), ownerId,
                saved.getFileName() + " (" + saved.getSizeBytes() + " bytes)");
        return AttachmentResponse.from(saved);
    }

    @Transactional(readOnly = true)
    public Attachment getForDownload(Long id) {
        Attachment a = find(id);
        requireReadAccess(a.getOwnerType(), a.getOwnerId());
        return a;
    }

    @Transactional(readOnly = true)
    public byte[] readBytes(Attachment attachment) {
        return storageService.read(attachment.getStorageKey());
    }

    /** The uploader may remove their own file; staff overseers may remove any. */
    @Transactional
    public void delete(Long id) {
        Attachment a = find(id);
        boolean isUploader = a.getUploadedByUserId() != null
                && a.getUploadedByUserId().equals(SecurityUtils.currentUserId());
        if (!SecurityUtils.isStaffOverseer() && !isUploader) {
            throw new AccessDeniedException("You may only delete attachments you uploaded");
        }

        attachmentRepository.delete(a);
        storageService.delete(a.getStorageKey());
        auditService.record("ATTACHMENT_DELETED", a.getOwnerType().name(), a.getOwnerId(), a.getFileName());
    }

    // --- access rules -------------------------------------------------------

    private void requireReadAccess(AttachmentOwnerType ownerType, Long ownerId) {
        if (SecurityUtils.isStaffOverseer()) {
            requireExists(ownerType, ownerId);
            return;
        }
        Long me = SecurityUtils.currentUserId();

        switch (ownerType) {
            case WORK_ORDER -> {
                MaintenanceJob job = job(ownerId);
                boolean assigned = job.getMechanic() != null && job.getMechanic().getId().equals(me);
                boolean owns = job.getVehicle() != null && job.getVehicle().getOwner() != null
                        && job.getVehicle().getOwner().getId().equals(me);
                if (!assigned && !owns) {
                    throw new AccessDeniedException("This work order is not associated with your account");
                }
            }
            case VEHICLE -> {
                Vehicle vehicle = vehicle(ownerId);
                boolean owns = vehicle.getOwner() != null && vehicle.getOwner().getId().equals(me);
                if (!owns && !isMechanicOnVehicle(ownerId, me)) {
                    throw new AccessDeniedException("This vehicle is not associated with your account");
                }
            }
            case EQUIPMENT -> {
                requireExists(ownerType, ownerId);
                if (!SecurityUtils.hasRole(Role.MECHANIC)) {
                    throw new AccessDeniedException("Equipment records are staff-only");
                }
            }
            case INVOICE -> {
                Invoice inv = invoice(ownerId);
                if (!inv.getCustomerUserId().equals(me)) {
                    throw new AccessDeniedException("This invoice is not associated with your account");
                }
            }
            case QUOTATION -> {
                Quotation q = quotation(ownerId);
                if (!q.getCustomerUserId().equals(me)) {
                    throw new AccessDeniedException("This quotation is not associated with your account");
                }
            }
        }
    }

    private void requireWriteAccess(AttachmentOwnerType ownerType, Long ownerId) {
        // Billing documents are evidence: only staff may attach to them.
        if ((ownerType == AttachmentOwnerType.INVOICE || ownerType == AttachmentOwnerType.QUOTATION)
                && !SecurityUtils.isStaffOverseer()) {
            throw new AccessDeniedException("Only staff may attach files to billing documents");
        }
        requireReadAccess(ownerType, ownerId);
    }

    private boolean isMechanicOnVehicle(Long vehicleId, Long mechanicUserId) {
        return jobRepository.findByVehicleIdOrderByCreatedAtDesc(vehicleId).stream()
                .anyMatch(j -> j.getMechanic() != null && j.getMechanic().getId().equals(mechanicUserId));
    }

    private void requireExists(AttachmentOwnerType ownerType, Long ownerId) {
        switch (ownerType) {
            case WORK_ORDER -> job(ownerId);
            case VEHICLE -> vehicle(ownerId);
            case EQUIPMENT -> equipmentRepository.findById(ownerId)
                    .orElseThrow(() -> new ResourceNotFoundException("Equipment not found: " + ownerId));
            case INVOICE -> invoice(ownerId);
            case QUOTATION -> quotation(ownerId);
        }
    }

    private MaintenanceJob job(Long id) {
        return jobRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Work order not found: " + id));
    }

    private Vehicle vehicle(Long id) {
        return vehicleRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Vehicle not found: " + id));
    }

    private Invoice invoice(Long id) {
        return invoiceRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Invoice not found: " + id));
    }

    private Quotation quotation(Long id) {
        return quotationRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Quotation not found: " + id));
    }

    private Attachment find(Long id) {
        return attachmentRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Attachment not found: " + id));
    }
}
