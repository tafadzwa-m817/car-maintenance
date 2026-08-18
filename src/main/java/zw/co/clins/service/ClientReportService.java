package zw.co.clins.service;

import zw.co.clins.dto.ClientReport;
import zw.co.clins.dto.JobResponse;
import zw.co.clins.entity.Invoice;
import zw.co.clins.entity.JobStatus;
import zw.co.clins.entity.MaintenanceJob;
import zw.co.clins.entity.User;
import zw.co.clins.exception.ResourceNotFoundException;
import zw.co.clins.repository.InvoiceRepository;
import zw.co.clins.repository.MaintenanceJobRepository;
import zw.co.clins.repository.UserRepository;
import zw.co.clins.repository.VehicleRepository;
import zw.co.clins.security.SecurityUtils;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.Comparator;
import java.util.List;

@Service
public class ClientReportService {

    private final VehicleRepository vehicleRepository;
    private final MaintenanceJobRepository jobRepository;
    private final InvoiceRepository invoiceRepository;
    private final UserRepository userRepository;

    public ClientReportService(VehicleRepository vehicleRepository,
                               MaintenanceJobRepository jobRepository,
                               InvoiceRepository invoiceRepository,
                               UserRepository userRepository) {
        this.vehicleRepository = vehicleRepository;
        this.jobRepository = jobRepository;
        this.invoiceRepository = invoiceRepository;
        this.userRepository = userRepository;
    }

    @Transactional(readOnly = true)
    public ClientReport forCurrentCustomer() {
        return build(SecurityUtils.currentUserId());
    }

    @Transactional(readOnly = true)
    public ClientReport forCustomer(Long customerId) {
        if (!SecurityUtils.isStaffOverseer()
                && !customerId.equals(SecurityUtils.currentUserId())) {
            throw new AccessDeniedException("You may only view your own client report");
        }
        return build(customerId);
    }

    private ClientReport build(Long customerId) {
        User customer = userRepository.findById(customerId)
                .orElseThrow(() -> new ResourceNotFoundException("Customer not found: " + customerId));

        long vehicleCount = vehicleRepository.findByOwnerId(customerId).size();

        List<MaintenanceJob> jobs = jobRepository.findByVehicleOwnerId(customerId);
        long open = jobs.stream()
                .filter(j -> j.getStatus() != JobStatus.COMPLETED && j.getStatus() != JobStatus.CANCELLED)
                .count();
        long completed = jobs.stream().filter(j -> j.getStatus() == JobStatus.COMPLETED).count();

        // Outstanding is the unpaid balance, so a part-paid invoice counts only its remainder.
        BigDecimal outstanding = invoiceRepository.findByCustomerUserId(customerId).stream()
                .filter(i -> i.getStatus() != Invoice.Status.CANCELLED)
                .map(Invoice::getBaseBalance)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        List<JobResponse> recent = jobs.stream()
                .sorted(Comparator.comparing(MaintenanceJob::getCreatedAt).reversed())
                .limit(5)
                .map(JobResponse::from)
                .toList();

        return new ClientReport(customerId, customer.getFullName(), vehicleCount,
                jobs.size(), open, completed, outstanding, recent);
    }
}
