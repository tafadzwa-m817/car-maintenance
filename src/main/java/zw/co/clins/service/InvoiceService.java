package zw.co.clins.service;

import zw.co.clins.dto.GenerateInvoiceRequest;
import zw.co.clins.dto.InvoiceResponse;
import zw.co.clins.dto.PageResponse;
import zw.co.clins.dto.PaymentRequest;
import zw.co.clins.dto.PaymentResponse;
import zw.co.clins.entity.Invoice;
import zw.co.clins.entity.LineItem;
import zw.co.clins.entity.MaintenanceJob;
import zw.co.clins.entity.Notification;
import zw.co.clins.entity.Payment;
import zw.co.clins.entity.PaymentMethod;
import zw.co.clins.entity.Quotation;
import zw.co.clins.entity.User;
import zw.co.clins.entity.WorkOrderPart;
import zw.co.clins.exception.BadRequestException;
import zw.co.clins.exception.ResourceNotFoundException;
import zw.co.clins.repository.InvoiceRepository;
import zw.co.clins.repository.MaintenanceJobRepository;
import zw.co.clins.repository.PaymentRepository;
import zw.co.clins.repository.QuotationRepository;
import zw.co.clins.repository.UserRepository;
import zw.co.clins.repository.WorkOrderPartRepository;
import zw.co.clins.security.SecurityUtils;
import zw.co.clins.security.UserPrincipal;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

@Service
public class InvoiceService {

    private static final Logger log = LoggerFactory.getLogger(InvoiceService.class);

    private static final List<Invoice.Status> UNSETTLED =
            List.of(Invoice.Status.UNPAID, Invoice.Status.PARTIALLY_PAID);

    private final InvoiceRepository invoiceRepository;
    private final MaintenanceJobRepository jobRepository;
    private final WorkOrderPartRepository partRepository;
    private final QuotationRepository quotationRepository;
    private final PaymentRepository paymentRepository;
    private final UserRepository userRepository;
    private final PdfService pdfService;
    private final MailService mailService;
    private final NotificationService notificationService;
    private final AuditService auditService;
    private final CurrencyService currencyService;
    private final BigDecimal laborRate;

    public InvoiceService(InvoiceRepository invoiceRepository,
                          MaintenanceJobRepository jobRepository,
                          WorkOrderPartRepository partRepository,
                          QuotationRepository quotationRepository,
                          PaymentRepository paymentRepository,
                          UserRepository userRepository,
                          PdfService pdfService,
                          MailService mailService,
                          NotificationService notificationService,
                          AuditService auditService,
                          CurrencyService currencyService,
                          @Value("${app.billing.labor-rate}") BigDecimal laborRate) {
        this.invoiceRepository = invoiceRepository;
        this.jobRepository = jobRepository;
        this.partRepository = partRepository;
        this.quotationRepository = quotationRepository;
        this.paymentRepository = paymentRepository;
        this.userRepository = userRepository;
        this.pdfService = pdfService;
        this.mailService = mailService;
        this.notificationService = notificationService;
        this.auditService = auditService;
        this.currencyService = currencyService;
        this.laborRate = laborRate;
    }

    @Transactional(readOnly = true)
    public List<InvoiceResponse> list() {
        List<Invoice> invoices = SecurityUtils.isStaffOverseer()
                ? invoiceRepository.findAll()
                : invoiceRepository.findByCustomerUserId(SecurityUtils.currentUserId());
        return invoices.stream().map(InvoiceResponse::from).toList();
    }

    /**
     * Paged, filtered listing. A customer's own id is forced onto the filter so the
     * page parameters can never widen what they see.
     */
    @Transactional(readOnly = true)
    public PageResponse<InvoiceResponse> search(Long customerUserId, Invoice.Status status,
                                                Long workOrderId, int page, int size) {
        Long scopedCustomerId = SecurityUtils.isStaffOverseer()
                ? customerUserId
                : SecurityUtils.currentUserId();

        Page<Invoice> result = invoiceRepository.search(scopedCustomerId, status, workOrderId,
                PageRequest.of(Math.max(page, 0), Math.min(Math.max(size, 1), 200)));
        return PageResponse.of(result, InvoiceResponse::from);
    }

    @Transactional(readOnly = true)
    public InvoiceResponse get(Long id) {
        return InvoiceResponse.from(findAccessible(id));
    }

    /** Build an invoice from a work order's labour hours and consumed parts. */
    @Transactional
    public InvoiceResponse generateFromWorkOrder(GenerateInvoiceRequest request) {
        MaintenanceJob job = jobRepository.findById(request.workOrderId())
                .orElseThrow(() -> new ResourceNotFoundException("Work order not found: " + request.workOrderId()));

        if (job.getVehicle() == null || job.getVehicle().getOwner() == null) {
            throw new BadRequestException("Only customer-vehicle work orders can be invoiced");
        }

        List<LineItem> lines = new ArrayList<>();

        if (job.getLaborHours() != null && job.getLaborHours() > 0) {
            lines.add(new LineItem(
                    "Labour (" + job.getLaborHours() + "h @ " + laborRate + ")",
                    BigDecimal.valueOf(job.getLaborHours()),
                    laborRate));
        }

        for (WorkOrderPart p : partRepository.findByWorkOrderId(job.getId())) {
            lines.add(new LineItem(p.getPartName(),
                    BigDecimal.valueOf(p.getQuantity()), p.getUnitPrice()));
        }

        if (lines.isEmpty()) {
            throw new BadRequestException("Work order has no labour or parts to invoice");
        }

        Invoice inv = new Invoice();
        inv.setCustomerUserId(job.getVehicle().getOwner().getId());
        inv.setWorkOrderId(job.getId());
        inv.setLines(lines);
        inv.setTaxRate(request.taxRate() != null ? request.taxRate() : BigDecimal.ZERO);
        inv.setDueDate(request.dueDate());
        applyCurrency(inv, request.currency());
        Invoice saved = invoiceRepository.save(inv);

        auditService.record("INVOICE_CREATED", "Invoice", saved.getId(),
                "from work order #" + job.getId() + ", total " + saved.getTotal()
                        + " " + saved.getCurrency());
        notifyCustomer(saved, "Invoice issued",
                "Invoice #" + saved.getId() + " for " + saved.getTotal() + " has been issued.");
        return InvoiceResponse.from(saved);
    }

    /** Convert an accepted quotation into an invoice, copying its lines. */
    @Transactional
    public InvoiceResponse generateFromQuotation(Long quotationId, LocalDate dueDate) {
        Quotation q = quotationRepository.findById(quotationId)
                .orElseThrow(() -> new ResourceNotFoundException("Quotation not found: " + quotationId));

        Invoice inv = new Invoice();
        inv.setCustomerUserId(q.getCustomerUserId());
        inv.setQuotationId(q.getId());
        inv.setLines(new ArrayList<>(q.getLines()));
        inv.setTaxRate(q.getTaxRate());
        inv.setDueDate(dueDate);
        // Inherit the quote's currency and rate: accepting a quotation must not
        // reprice it because the rate moved in between.
        inv.setCurrency(q.getCurrency());
        inv.setExchangeRateToBase(q.getExchangeRateToBase());
        Invoice saved = invoiceRepository.save(inv);

        q.setStatus(Quotation.Status.CONVERTED);
        quotationRepository.save(q);

        auditService.record("INVOICE_CREATED", "Invoice", saved.getId(),
                "from quotation #" + q.getId() + ", total " + saved.getTotal());
        notifyCustomer(saved, "Invoice issued",
                "Invoice #" + saved.getId() + " for " + saved.getTotal() + " has been issued.");
        return InvoiceResponse.from(saved);
    }

    // --- payments -----------------------------------------------------------

    @Transactional(readOnly = true)
    public List<PaymentResponse> listPayments(Long invoiceId) {
        findAccessible(invoiceId);
        return paymentRepository.findByInvoiceIdOrderByReceivedAtDesc(invoiceId)
                .stream().map(PaymentResponse::from).toList();
    }

    /**
     * Records money received. Omitting the amount settles the full outstanding
     * balance; an amount larger than the balance is rejected rather than silently
     * creating a credit, so the ledger always reconciles against the invoice.
     */
    @Transactional
    public PaymentResponse recordPayment(Long invoiceId, PaymentRequest request) {
        Invoice inv = find(invoiceId);

        if (inv.getStatus() == Invoice.Status.CANCELLED) {
            throw new BadRequestException("A cancelled invoice cannot be paid");
        }

        BigDecimal balance = inv.getBalance();
        if (balance.signum() <= 0) {
            throw new BadRequestException("Invoice #" + invoiceId + " is already settled");
        }

        BigDecimal amount = request.amount() != null ? request.amount() : balance;
        if (amount.signum() <= 0) {
            throw new BadRequestException("Payment amount must be positive");
        }
        if (amount.compareTo(balance) > 0) {
            throw new BadRequestException("Payment of " + amount + " exceeds the outstanding balance of " + balance);
        }

        UserPrincipal principal = SecurityUtils.currentPrincipal();
        Payment payment = new Payment();
        payment.setInvoiceId(invoiceId);
        payment.setAmount(amount);
        payment.setMethod(request.method());
        payment.setReference(request.reference());
        payment.setNote(request.note());
        payment.setReceivedAt(request.receivedAt() != null ? request.receivedAt() : Instant.now());
        payment.setReceivedByUserId(principal.getId());
        payment.setReceivedByUsername(principal.getUsername());
        Payment saved = paymentRepository.save(payment);

        applyLedger(inv);

        auditService.record("PAYMENT_RECORDED", "Invoice", invoiceId,
                amount + " via " + request.method()
                        + (request.reference() != null ? " ref " + request.reference() : "")
                        + "; invoice now " + inv.getStatus());
        notifyCustomer(inv, "Payment received",
                "We received " + amount + " against invoice #" + invoiceId
                        + ". Outstanding balance: " + inv.getBalance() + ".");
        return PaymentResponse.from(saved);
    }

    /** Reverses a payment recorded in error and re-derives the invoice status. */
    @Transactional
    public void voidPayment(Long invoiceId, Long paymentId) {
        Invoice inv = find(invoiceId);
        Payment payment = paymentRepository.findById(paymentId)
                .orElseThrow(() -> new ResourceNotFoundException("Payment not found: " + paymentId));
        if (!payment.getInvoiceId().equals(invoiceId)) {
            throw new BadRequestException("Payment " + paymentId + " does not belong to invoice " + invoiceId);
        }

        paymentRepository.delete(payment);
        applyLedger(inv);

        auditService.record("PAYMENT_VOIDED", "Invoice", invoiceId,
                "voided payment #" + paymentId + " of " + payment.getAmount()
                        + "; invoice now " + inv.getStatus());
    }

    /** Shortcut used by the UI's "Pay" action: settles the whole outstanding balance. */
    @Transactional
    public InvoiceResponse markPaid(Long id) {
        Invoice inv = find(id);
        if (inv.getStatus() == Invoice.Status.CANCELLED) {
            throw new BadRequestException("A cancelled invoice cannot be paid");
        }
        if (inv.getBalance().signum() > 0) {
            recordPayment(id, new PaymentRequest(inv.getBalance(), PaymentMethod.OTHER,
                    null, "Settled in full", null));
        }
        return InvoiceResponse.from(find(id));
    }

    @Transactional
    public InvoiceResponse cancel(Long id) {
        Invoice inv = find(id);
        if (inv.getAmountPaid().signum() > 0) {
            throw new BadRequestException(
                    "Payments totalling " + inv.getAmountPaid() + " exist; void them before cancelling");
        }
        inv.setStatus(Invoice.Status.CANCELLED);
        Invoice saved = invoiceRepository.save(inv);
        auditService.record("INVOICE_CANCELLED", "Invoice", id, "total " + saved.getTotal());
        return InvoiceResponse.from(saved);
    }

    /** Recomputes the paid rollup and status from the payment ledger. */
    private void applyLedger(Invoice inv) {
        BigDecimal paid = paymentRepository.sumForInvoice(inv.getId());
        inv.setAmountPaid(paid != null ? paid : BigDecimal.ZERO);

        if (inv.getAmountPaid().compareTo(inv.getTotal()) >= 0 && inv.getTotal().signum() > 0) {
            inv.setStatus(Invoice.Status.PAID);
            inv.setPaidAt(Instant.now());
        } else if (inv.getAmountPaid().signum() > 0) {
            inv.setStatus(Invoice.Status.PARTIALLY_PAID);
            inv.setPaidAt(null);
        } else {
            inv.setStatus(Invoice.Status.UNPAID);
            inv.setPaidAt(null);
        }
        invoiceRepository.save(inv);
    }

    // --- documents ----------------------------------------------------------

    @Transactional(readOnly = true)
    public byte[] renderPdf(Long id) {
        Invoice inv = findAccessible(id);
        return pdfService.renderInvoice(inv, customerName(inv.getCustomerUserId()));
    }

    /** Emails the invoice to the customer with the PDF attached. */
    @Transactional
    public String email(Long id) {
        Invoice inv = find(id);
        User customer = userRepository.findById(inv.getCustomerUserId()).orElse(null);
        if (customer == null || customer.getEmail() == null || customer.getEmail().isBlank()) {
            throw new BadRequestException("The customer on this invoice has no email address");
        }

        byte[] pdf = pdfService.renderInvoice(inv, customer.getFullName());
        mailService.send(customer.getEmail(),
                "Invoice #" + inv.getId(),
                "Dear " + customer.getFullName() + ",\n\n"
                        + "Please find attached invoice #" + inv.getId() + " for " + inv.getTotal() + ".\n"
                        + (inv.getDueDate() != null ? "Payment is due by " + inv.getDueDate() + ".\n" : "")
                        + "\nThank you for your business.",
                pdf, "invoice-" + inv.getId() + ".pdf", "application/pdf");

        auditService.record("INVOICE_EMAILED", "Invoice", id, "to " + customer.getEmail());
        return customer.getEmail();
    }

    /**
     * Emails a reminder for every unsettled invoice past its due date. Called on a
     * daily timer; runs without a security context.
     */
    @Transactional
    public int remindOverdue() {
        List<Invoice> overdue = invoiceRepository
                .findByStatusInAndDueDateBefore(UNSETTLED, LocalDate.now());

        int sent = 0;
        for (Invoice inv : overdue) {
            Optional<User> customer = userRepository.findById(inv.getCustomerUserId());
            if (customer.isEmpty() || customer.get().getEmail() == null) {
                continue;
            }
            mailService.send(customer.get().getEmail(),
                    "Overdue invoice #" + inv.getId(),
                    "Dear " + customer.get().getFullName() + ",\n\n"
                            + "Invoice #" + inv.getId() + " was due on " + inv.getDueDate()
                            + " and has an outstanding balance of " + inv.getBalance() + ".\n\n"
                            + "Please disregard this notice if payment is already on its way.");
            notificationService.notify(inv.getCustomerUserId(), Notification.Type.SYSTEM,
                    "Invoice overdue",
                    "Invoice #" + inv.getId() + " is overdue with a balance of " + inv.getBalance() + ".",
                    inv.getId());
            sent++;
        }
        if (sent > 0) {
            log.info("Sent {} overdue invoice reminder(s)", sent);
        }
        return sent;
    }

    private void notifyCustomer(Invoice inv, String title, String message) {
        notificationService.notify(inv.getCustomerUserId(), Notification.Type.SYSTEM,
                title, message, inv.getId());
    }

    /** Pins the invoice to a currency and the rate in force today. */
    private void applyCurrency(Invoice inv, String requested) {
        String currency = currencyService.normalise(requested);
        inv.setCurrency(currency);
        inv.setExchangeRateToBase(currencyService.rateOn(currency, LocalDate.now()));
    }

    private String customerName(Long userId) {
        return userRepository.findById(userId).map(User::getFullName).orElse(null);
    }

    private Invoice find(Long id) {
        return invoiceRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Invoice not found: " + id));
    }

    private Invoice findAccessible(Long id) {
        Invoice inv = find(id);
        if (!SecurityUtils.isStaffOverseer()
                && !inv.getCustomerUserId().equals(SecurityUtils.currentUserId())) {
            throw new AccessDeniedException("This invoice is not associated with your account");
        }
        return inv;
    }
}
