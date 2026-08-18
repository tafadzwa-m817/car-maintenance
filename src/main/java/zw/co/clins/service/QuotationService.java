package zw.co.clins.service;

import zw.co.clins.dto.LineItemDto;
import zw.co.clins.dto.QuotationRequest;
import zw.co.clins.dto.QuotationResponse;
import zw.co.clins.entity.JobStatus;
import zw.co.clins.entity.MaintenanceJob;
import zw.co.clins.entity.Notification;
import zw.co.clins.entity.Quotation;
import zw.co.clins.entity.Role;
import zw.co.clins.entity.User;
import zw.co.clins.entity.Vehicle;
import zw.co.clins.entity.WorkOrderType;
import zw.co.clins.exception.BadRequestException;
import zw.co.clins.exception.ResourceNotFoundException;
import zw.co.clins.repository.MaintenanceJobRepository;
import zw.co.clins.repository.QuotationRepository;
import zw.co.clins.repository.UserRepository;
import zw.co.clins.repository.VehicleRepository;
import zw.co.clins.security.SecurityUtils;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

@Service
public class QuotationService {

    private final QuotationRepository quotationRepository;
    private final VehicleRepository vehicleRepository;
    private final MaintenanceJobRepository jobRepository;
    private final UserRepository userRepository;
    private final PdfService pdfService;
    private final MailService mailService;
    private final NotificationService notificationService;
    private final AuditService auditService;
    private final CurrencyService currencyService;

    public QuotationService(QuotationRepository quotationRepository,
                            VehicleRepository vehicleRepository,
                            MaintenanceJobRepository jobRepository,
                            UserRepository userRepository,
                            PdfService pdfService,
                            MailService mailService,
                            NotificationService notificationService,
                            AuditService auditService,
                            CurrencyService currencyService) {
        this.quotationRepository = quotationRepository;
        this.vehicleRepository = vehicleRepository;
        this.jobRepository = jobRepository;
        this.userRepository = userRepository;
        this.pdfService = pdfService;
        this.mailService = mailService;
        this.notificationService = notificationService;
        this.auditService = auditService;
        this.currencyService = currencyService;
    }

    /** Staff see all quotations; a customer sees only their own. */
    @Transactional(readOnly = true)
    public List<QuotationResponse> list() {
        List<Quotation> quotations = SecurityUtils.isStaffOverseer()
                ? quotationRepository.findAll()
                : quotationRepository.findByCustomerUserId(SecurityUtils.currentUserId());
        return quotations.stream().map(QuotationResponse::from).toList();
    }

    @Transactional(readOnly = true)
    public QuotationResponse get(Long id) {
        return QuotationResponse.from(findAccessible(id));
    }

    @Transactional
    public QuotationResponse create(QuotationRequest request) {
        Quotation q = new Quotation();
        q.setCustomerUserId(request.customerUserId());
        q.setVehicleId(request.vehicleId());
        q.setTitle(request.title());
        q.setTaxRate(request.taxRate() != null ? request.taxRate() : BigDecimal.ZERO);
        q.setValidUntil(request.validUntil());
        applyCurrency(q, request.currency());
        if (request.lines() != null) {
            q.setLines(request.lines().stream().map(LineItemDto::toEntity).toList());
        }
        Quotation saved = quotationRepository.save(q);
        auditService.record("QUOTATION_CREATED", "Quotation", saved.getId(),
                "customer " + saved.getCustomerUserId() + ", total " + saved.getTotal());
        return QuotationResponse.from(saved);
    }

    @Transactional
    public QuotationResponse update(Long id, QuotationRequest request) {
        Quotation q = find(id);
        if (q.getStatus() == Quotation.Status.CONVERTED) {
            throw new BadRequestException("A converted quotation cannot be edited");
        }
        if (q.getStatus() == Quotation.Status.ACCEPTED) {
            throw new BadRequestException("An accepted quotation cannot be edited");
        }
        q.setVehicleId(request.vehicleId());
        q.setTitle(request.title());
        q.setTaxRate(request.taxRate() != null ? request.taxRate() : BigDecimal.ZERO);
        q.setValidUntil(request.validUntil());
        applyCurrency(q, request.currency());
        if (request.lines() != null) {
            q.setLines(request.lines().stream().map(LineItemDto::toEntity).toList());
        }
        Quotation saved = quotationRepository.save(q);
        auditService.record("QUOTATION_UPDATED", "Quotation", saved.getId(), "total " + saved.getTotal());
        return QuotationResponse.from(saved);
    }

    @Transactional
    public QuotationResponse setStatus(Long id, Quotation.Status status) {
        Quotation q = find(id);
        Quotation.Status previous = q.getStatus();
        q.setStatus(status);
        Quotation saved = quotationRepository.save(q);
        auditService.record("QUOTATION_STATUS_CHANGED", "Quotation", id, previous + " -> " + status);
        return QuotationResponse.from(saved);
    }

    /**
     * Marks the quotation as sent and emails the PDF to the customer, who can then
     * accept or reject it themselves.
     */
    @Transactional
    public QuotationResponse send(Long id) {
        Quotation q = find(id);
        if (q.getStatus() != Quotation.Status.DRAFT && q.getStatus() != Quotation.Status.SENT) {
            throw new BadRequestException("Only a DRAFT quotation can be sent");
        }
        q.setStatus(Quotation.Status.SENT);
        Quotation saved = quotationRepository.save(q);

        User customer = userRepository.findById(saved.getCustomerUserId()).orElse(null);
        if (customer != null && customer.getEmail() != null && !customer.getEmail().isBlank()) {
            mailService.send(customer.getEmail(),
                    "Quotation #" + saved.getId()
                            + (saved.getTitle() != null ? " — " + saved.getTitle() : ""),
                    "Dear " + customer.getFullName() + ",\n\n"
                            + "Please find attached our quotation for "
                            + (saved.getTitle() != null ? saved.getTitle() : "the requested work")
                            + ", totalling " + saved.getTotal() + ".\n"
                            + (saved.getValidUntil() != null
                            ? "This quotation is valid until " + saved.getValidUntil() + ".\n" : "")
                            + "\nYou can accept or decline it from your account.",
                    pdfService.renderQuotation(saved, customer.getFullName()),
                    "quotation-" + saved.getId() + ".pdf", "application/pdf");
        }

        notificationService.notify(saved.getCustomerUserId(), Notification.Type.SYSTEM,
                "Quotation ready",
                "Quotation #" + saved.getId() + " for " + saved.getTotal() + " is awaiting your decision.",
                saved.getId());

        auditService.record("QUOTATION_SENT", "Quotation", saved.getId(),
                "to customer " + saved.getCustomerUserId());
        return QuotationResponse.from(saved);
    }

    /**
     * The customer accepts their own quotation. When it names a vehicle, a work
     * order is raised straight away so accepted work does not need a second step.
     */
    @Transactional
    public QuotationResponse accept(Long id) {
        Quotation q = requireDecidable(id);

        q.setStatus(Quotation.Status.ACCEPTED);
        q.setDecidedAt(Instant.now());
        q.setRejectionReason(null);

        if (q.getVehicleId() != null) {
            Vehicle vehicle = vehicleRepository.findById(q.getVehicleId())
                    .orElseThrow(() -> new ResourceNotFoundException("Vehicle not found: " + q.getVehicleId()));

            MaintenanceJob job = new MaintenanceJob();
            job.setVehicle(vehicle);
            job.setDescription(q.getTitle() != null && !q.getTitle().isBlank()
                    ? q.getTitle() + " (accepted quotation #" + q.getId() + ")"
                    : "Work accepted on quotation #" + q.getId());
            job.setStatus(JobStatus.REQUESTED);
            job.setType(WorkOrderType.CORRECTIVE);
            MaintenanceJob savedJob = jobRepository.save(job);
            q.setWorkOrderId(savedJob.getId());
        }

        Quotation saved = quotationRepository.save(q);

        notifyStaff("Quotation accepted",
                "Quotation #" + saved.getId() + " was accepted by the customer"
                        + (saved.getWorkOrderId() != null
                        ? "; work order #" + saved.getWorkOrderId() + " was raised." : "."),
                saved.getId());

        auditService.record("QUOTATION_ACCEPTED", "Quotation", saved.getId(),
                saved.getWorkOrderId() != null
                        ? "raised work order #" + saved.getWorkOrderId()
                        : "no vehicle on the quotation, no work order raised");
        return QuotationResponse.from(saved);
    }

    /** The customer declines their own quotation, optionally saying why. */
    @Transactional
    public QuotationResponse reject(Long id, String reason) {
        Quotation q = requireDecidable(id);

        q.setStatus(Quotation.Status.REJECTED);
        q.setDecidedAt(Instant.now());
        q.setRejectionReason(reason);
        Quotation saved = quotationRepository.save(q);

        notifyStaff("Quotation declined",
                "Quotation #" + saved.getId() + " was declined by the customer"
                        + (reason != null && !reason.isBlank() ? ": " + reason : "."),
                saved.getId());

        auditService.record("QUOTATION_REJECTED", "Quotation", saved.getId(),
                reason != null ? "reason: " + reason : "no reason given");
        return QuotationResponse.from(saved);
    }

    @Transactional(readOnly = true)
    public byte[] renderPdf(Long id) {
        Quotation q = findAccessible(id);
        String name = userRepository.findById(q.getCustomerUserId()).map(User::getFullName).orElse(null);
        return pdfService.renderQuotation(q, name);
    }

    @Transactional
    public void delete(Long id) {
        Quotation q = find(id);
        quotationRepository.delete(q);
        auditService.record("QUOTATION_DELETED", "Quotation", id, "total " + q.getTotal());
    }

    /**
     * A quotation is decidable by the customer it belongs to (staff may also decide
     * on their behalf, e.g. relaying a phone call) while it is still open.
     */
    private Quotation requireDecidable(Long id) {
        Quotation q = findAccessible(id);

        if (q.getStatus() == Quotation.Status.CONVERTED) {
            throw new BadRequestException("This quotation has already been invoiced");
        }
        if (q.getStatus() == Quotation.Status.ACCEPTED || q.getStatus() == Quotation.Status.REJECTED) {
            throw new BadRequestException("This quotation has already been " + q.getStatus());
        }
        if (q.getStatus() == Quotation.Status.DRAFT) {
            throw new BadRequestException("This quotation has not been sent to the customer yet");
        }
        if (q.getValidUntil() != null && q.getValidUntil().isBefore(LocalDate.now())) {
            throw new BadRequestException("This quotation expired on " + q.getValidUntil());
        }
        return q;
    }

    /** Notifies every overseer once, even if they hold both MANAGER and ADMIN. */
    private void notifyStaff(String title, String message, Long quotationId) {
        Set<Long> recipients = new LinkedHashSet<>();
        for (Role role : List.of(Role.MANAGER, Role.ADMIN)) {
            userRepository.findByRolesContaining(role).forEach(u -> recipients.add(u.getId()));
        }
        recipients.forEach(userId -> notificationService.notify(userId, Notification.Type.SYSTEM,
                title, message, quotationId));
    }

    /** Pins the document to a currency and the rate in force today. */
    private void applyCurrency(Quotation q, String requested) {
        String currency = currencyService.normalise(requested);
        q.setCurrency(currency);
        q.setExchangeRateToBase(currencyService.rateOn(currency, LocalDate.now()));
    }

    private Quotation find(Long id) {
        return quotationRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Quotation not found: " + id));
    }

    private Quotation findAccessible(Long id) {
        Quotation q = find(id);
        if (!SecurityUtils.isStaffOverseer()
                && !q.getCustomerUserId().equals(SecurityUtils.currentUserId())) {
            throw new AccessDeniedException("This quotation is not associated with your account");
        }
        return q;
    }
}
