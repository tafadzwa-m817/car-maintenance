package zw.co.clins.service;

import zw.co.clins.dto.PageResponse;
import zw.co.clins.dto.VehicleHistory;
import zw.co.clins.dto.VehicleRequest;
import zw.co.clins.dto.VehicleResponse;
import zw.co.clins.entity.Invoice;
import zw.co.clins.entity.JobStatus;
import zw.co.clins.entity.MaintenanceJob;
import zw.co.clins.entity.Quotation;
import zw.co.clins.entity.Role;
import zw.co.clins.entity.User;
import zw.co.clins.entity.Vehicle;
import zw.co.clins.entity.WorkOrderPart;
import zw.co.clins.exception.ResourceNotFoundException;
import zw.co.clins.repository.InvoiceRepository;
import zw.co.clins.repository.MaintenanceJobRepository;
import zw.co.clins.repository.PaymentRepository;
import zw.co.clins.repository.QuotationRepository;
import zw.co.clins.repository.UserRepository;
import zw.co.clins.repository.VehicleRepository;
import zw.co.clins.repository.WorkOrderPartRepository;
import zw.co.clins.security.SecurityUtils;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

@Service
public class VehicleService {

    private final VehicleRepository vehicleRepository;
    private final UserRepository userRepository;
    private final MaintenanceJobRepository jobRepository;
    private final WorkOrderPartRepository workOrderPartRepository;
    private final InvoiceRepository invoiceRepository;
    private final QuotationRepository quotationRepository;
    private final PaymentRepository paymentRepository;
    private final AuditService auditService;

    public VehicleService(VehicleRepository vehicleRepository,
                          UserRepository userRepository,
                          MaintenanceJobRepository jobRepository,
                          WorkOrderPartRepository workOrderPartRepository,
                          InvoiceRepository invoiceRepository,
                          QuotationRepository quotationRepository,
                          PaymentRepository paymentRepository,
                          AuditService auditService) {
        this.vehicleRepository = vehicleRepository;
        this.userRepository = userRepository;
        this.jobRepository = jobRepository;
        this.workOrderPartRepository = workOrderPartRepository;
        this.invoiceRepository = invoiceRepository;
        this.quotationRepository = quotationRepository;
        this.paymentRepository = paymentRepository;
        this.auditService = auditService;
    }

    /** ADMIN/MANAGER see all vehicles; a CUSTOMER sees only their own. */
    @Transactional(readOnly = true)
    public List<VehicleResponse> listVisibleVehicles() {
        List<Vehicle> vehicles = SecurityUtils.isStaffOverseer()
                ? vehicleRepository.findAll()
                : vehicleRepository.findByOwnerId(SecurityUtils.currentUserId());
        return vehicles.stream().map(VehicleResponse::from).toList();
    }

    /**
     * Paged search across plate, VIN, make and model. A customer is always scoped
     * to their own vehicles regardless of the parameters supplied.
     */
    @Transactional(readOnly = true)
    public PageResponse<VehicleResponse> search(Long ownerId, String q, int page, int size) {
        Long scopedOwnerId = SecurityUtils.isStaffOverseer() ? ownerId : SecurityUtils.currentUserId();

        Page<Vehicle> result = vehicleRepository.search(
                scopedOwnerId,
                (q == null || q.isBlank()) ? null : q.trim(),
                PageRequest.of(Math.max(page, 0), Math.min(Math.max(size, 1), 200)));
        return PageResponse.of(result, VehicleResponse::from);
    }

    @Transactional(readOnly = true)
    public VehicleResponse getVehicle(Long id) {
        return VehicleResponse.from(findAccessible(id));
    }

    @Transactional
    public VehicleResponse createForCurrentCustomer(VehicleRequest request) {
        User owner = userRepository.findById(SecurityUtils.currentUserId())
                .orElseThrow(() -> new ResourceNotFoundException("Current user not found"));

        Vehicle vehicle = new Vehicle();
        apply(request, vehicle);
        vehicle.setOwner(owner);
        Vehicle saved = vehicleRepository.save(vehicle);
        auditService.record("VEHICLE_REGISTERED", "Vehicle", saved.getId(),
                saved.getLicensePlate() + " for " + owner.getUsername());
        return VehicleResponse.from(saved);
    }

    @Transactional
    public VehicleResponse update(Long id, VehicleRequest request) {
        Vehicle vehicle = findAccessible(id);
        Integer previousMileage = vehicle.getMileage();
        apply(request, vehicle);
        Vehicle saved = vehicleRepository.save(vehicle);

        if (request.mileage() != null && !request.mileage().equals(previousMileage)) {
            auditService.record("VEHICLE_MILEAGE_UPDATED", "Vehicle", id,
                    previousMileage + " -> " + request.mileage());
        }
        return VehicleResponse.from(saved);
    }

    @Transactional
    public void delete(Long id) {
        Vehicle vehicle = findAccessible(id);
        vehicleRepository.delete(vehicle);
        auditService.record("VEHICLE_DELETED", "Vehicle", id, vehicle.getLicensePlate());
    }

    /**
     * The vehicle's full service logbook. Work orders, the parts fitted on each,
     * the invoices raised against them and the payments received are merged into
     * one reverse-chronological timeline with running totals.
     */
    @Transactional(readOnly = true)
    public VehicleHistory history(Long vehicleId) {
        Vehicle vehicle = findVisibleForHistory(vehicleId);

        List<MaintenanceJob> jobs = jobRepository.findByVehicleIdOrderByCreatedAtDesc(vehicleId);
        Set<Long> jobIds = jobs.stream().map(MaintenanceJob::getId).collect(Collectors.toSet());
        Set<Long> quotationIds = quotationRepository.findAll().stream()
                .filter(q -> vehicleId.equals(q.getVehicleId()))
                .map(Quotation::getId)
                .collect(Collectors.toSet());

        List<Invoice> invoices = vehicle.getOwner() == null ? List.of()
                : invoiceRepository.findByCustomerUserId(vehicle.getOwner().getId()).stream()
                .filter(i -> (i.getWorkOrderId() != null && jobIds.contains(i.getWorkOrderId()))
                        || (i.getQuotationId() != null && quotationIds.contains(i.getQuotationId())))
                .toList();

        List<VehicleHistory.Entry> entries = new ArrayList<>();

        for (MaintenanceJob job : jobs) {
            List<WorkOrderPart> parts = workOrderPartRepository.findByWorkOrderId(job.getId());
            String detail = parts.isEmpty()
                    ? "No parts fitted"
                    : parts.stream()
                    .map(p -> p.getQuantity() + " x " + p.getPartName())
                    .collect(Collectors.joining(", "));
            if (job.getLaborHours() != null) {
                detail = job.getLaborHours() + "h labour; " + detail;
            }
            if (job.getMechanic() != null) {
                detail += " — " + job.getMechanic().getFullName();
            }

            entries.add(new VehicleHistory.Entry(
                    job.getCompletedAt() != null ? job.getCompletedAt() : job.getCreatedAt(),
                    "WORK_ORDER", job.getId(), job.getDescription(), detail,
                    job.getStatus().name(), job.getCost()));
        }

        for (Invoice invoice : invoices) {
            entries.add(new VehicleHistory.Entry(
                    invoice.getIssuedAt(), "INVOICE", invoice.getId(),
                    "Invoice #" + invoice.getId(),
                    "Balance " + invoice.getBalance(),
                    invoice.getStatus().name(), invoice.getTotal()));

            paymentRepository.findByInvoiceIdOrderByReceivedAtDesc(invoice.getId())
                    .forEach(payment -> entries.add(new VehicleHistory.Entry(
                            payment.getReceivedAt(), "PAYMENT", payment.getId(),
                            "Payment on invoice #" + invoice.getId(),
                            payment.getMethod().name()
                                    + (payment.getReference() != null ? " ref " + payment.getReference() : ""),
                            "RECEIVED", payment.getAmount())));
        }

        entries.sort(Comparator.comparing(VehicleHistory.Entry::at,
                Comparator.nullsLast(Comparator.reverseOrder())));

        BigDecimal billed = invoices.stream()
                .filter(i -> i.getStatus() != Invoice.Status.CANCELLED)
                .map(Invoice::getTotal).reduce(BigDecimal.ZERO, BigDecimal::add);
        BigDecimal paid = invoices.stream()
                .map(Invoice::getAmountPaid).reduce(BigDecimal.ZERO, BigDecimal::add);

        LocalDate lastService = jobs.stream()
                .filter(j -> j.getCompletedAt() != null)
                .map(j -> j.getCompletedAt().atZone(ZoneId.systemDefault()).toLocalDate())
                .max(Comparator.naturalOrder())
                .orElse(null);

        String label = vehicle.getYear() + " " + vehicle.getMake() + " " + vehicle.getModel()
                + " (" + vehicle.getLicensePlate() + ")";

        return new VehicleHistory(
                vehicle.getId(),
                label,
                vehicle.getOwner() != null ? vehicle.getOwner().getFullName() : null,
                vehicle.getMileage(),
                jobs.size(),
                (int) jobs.stream().filter(j -> j.getStatus() == JobStatus.COMPLETED).count(),
                (int) jobs.stream().filter(j -> j.getStatus() != JobStatus.COMPLETED
                        && j.getStatus() != JobStatus.CANCELLED).count(),
                billed,
                paid,
                billed.subtract(paid).max(BigDecimal.ZERO),
                lastService,
                entries);
    }

    /**
     * Loads a vehicle and enforces that the caller may act on it: staff overseers
     * always may; a customer may only touch their own vehicle.
     */
    private Vehicle findAccessible(Long id) {
        Vehicle vehicle = vehicleRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Vehicle not found: " + id));

        if (!SecurityUtils.isStaffOverseer()
                && !vehicle.getOwner().getId().equals(SecurityUtils.currentUserId())) {
            throw new AccessDeniedException("This vehicle does not belong to you");
        }
        return vehicle;
    }

    /** Read access for the logbook also extends to a mechanic who worked on the vehicle. */
    private Vehicle findVisibleForHistory(Long id) {
        Vehicle vehicle = vehicleRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Vehicle not found: " + id));

        if (SecurityUtils.isStaffOverseer()) {
            return vehicle;
        }
        Long me = SecurityUtils.currentUserId();
        if (vehicle.getOwner() != null && vehicle.getOwner().getId().equals(me)) {
            return vehicle;
        }
        if (SecurityUtils.hasRole(Role.MECHANIC)
                && jobRepository.findByVehicleIdOrderByCreatedAtDesc(id).stream()
                .anyMatch(j -> j.getMechanic() != null && j.getMechanic().getId().equals(me))) {
            return vehicle;
        }
        throw new AccessDeniedException("This vehicle does not belong to you");
    }

    private void apply(VehicleRequest request, Vehicle vehicle) {
        vehicle.setMake(request.make());
        vehicle.setModel(request.model());
        vehicle.setYear(request.year());
        vehicle.setLicensePlate(request.licensePlate());
        vehicle.setVin(request.vin());
        vehicle.setMileage(request.mileage());
    }
}
