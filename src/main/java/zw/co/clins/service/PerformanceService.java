package zw.co.clins.service;

import zw.co.clins.dto.PerformanceReport;
import zw.co.clins.entity.Invoice;
import zw.co.clins.entity.JobStatus;
import zw.co.clins.entity.MaintenanceJob;
import zw.co.clins.entity.Role;
import zw.co.clins.entity.User;
import zw.co.clins.repository.InvoiceRepository;
import zw.co.clins.repository.MaintenanceJobRepository;
import zw.co.clins.repository.UserRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.OptionalDouble;
import java.util.stream.Collectors;

@Service
public class PerformanceService {

    private final MaintenanceJobRepository jobRepository;
    private final InvoiceRepository invoiceRepository;
    private final UserRepository userRepository;

    public PerformanceService(MaintenanceJobRepository jobRepository,
                              InvoiceRepository invoiceRepository,
                              UserRepository userRepository) {
        this.jobRepository = jobRepository;
        this.invoiceRepository = invoiceRepository;
        this.userRepository = userRepository;
    }

    @Transactional(readOnly = true)
    public PerformanceReport build() {
        List<MaintenanceJob> jobs = jobRepository.findAll();

        Map<String, Long> byStatus = jobs.stream()
                .collect(Collectors.groupingBy(j -> j.getStatus().name(),
                        LinkedHashMap::new, Collectors.counting()));

        Map<String, Long> byPriority = jobs.stream()
                .collect(Collectors.groupingBy(j -> j.getPriority().name(),
                        LinkedHashMap::new, Collectors.counting()));

        // Money actually collected, from the payment rollup rather than the status flag.
        List<Invoice> invoices = invoiceRepository.findAll();
        BigDecimal paid = invoices.stream()
                .filter(i -> i.getStatus() != Invoice.Status.CANCELLED)
                .map(Invoice::getBaseAmountPaid)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        BigDecimal outstanding = invoices.stream()
                .filter(i -> i.getStatus() != Invoice.Status.CANCELLED)
                .map(Invoice::getBaseBalance)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        List<PerformanceReport.TechnicianStat> techStats = userRepository
                .findByRolesContaining(Role.MECHANIC).stream()
                .map(tech -> technicianStat(tech, jobs))
                .toList();

        return new PerformanceReport(Instant.now(), jobs.size(),
                byStatus, byPriority, paid, outstanding, slaFor(jobs), techStats);
    }

    /** Delivery performance over a set of jobs. */
    private PerformanceReport.Sla slaFor(List<MaintenanceJob> jobs) {
        List<MaintenanceJob> completed = jobs.stream()
                .filter(j -> j.getCompletedAt() != null)
                .toList();

        List<MaintenanceJob> measurable = completed.stream()
                .filter(j -> j.getOnTime() != null)
                .toList();

        long onTime = measurable.stream().filter(j -> Boolean.TRUE.equals(j.getOnTime())).count();
        long late = measurable.size() - onTime;

        OptionalDouble avgTurnaround = completed.stream()
                .map(MaintenanceJob::getTurnaroundHours)
                .filter(Objects::nonNull)
                .mapToDouble(Double::doubleValue)
                .average();

        long claims = jobs.stream().filter(MaintenanceJob::isWarrantyClaim).count();

        return new PerformanceReport.Sla(
                completed.size(),
                measurable.size(),
                onTime,
                late,
                measurable.isEmpty() ? null : round(onTime * 100.0 / measurable.size()),
                avgTurnaround.isPresent() ? round(avgTurnaround.getAsDouble()) : null,
                claims);
    }

    private PerformanceReport.TechnicianStat technicianStat(User tech, List<MaintenanceJob> jobs) {
        List<MaintenanceJob> mine = jobs.stream()
                .filter(j -> j.getMechanic() != null && j.getMechanic().getId().equals(tech.getId()))
                .toList();

        long completed = mine.stream().filter(j -> j.getStatus() == JobStatus.COMPLETED).count();
        long inProgress = mine.stream().filter(j -> j.getStatus() == JobStatus.IN_PROGRESS).count();

        PerformanceReport.Sla sla = slaFor(mine);

        return new PerformanceReport.TechnicianStat(
                tech.getId(), tech.getFullName(), mine.size(), completed, inProgress,
                sla.onTime(), sla.late(), sla.onTimeRate(), sla.averageTurnaroundHours());
    }

    private double round(double value) {
        return Math.round(value * 10.0) / 10.0;
    }
}
