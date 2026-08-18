package zw.co.clins.service;

import zw.co.clins.entity.Invoice;
import zw.co.clins.entity.MaintenanceJob;
import zw.co.clins.repository.InvoiceRepository;
import zw.co.clins.repository.MaintenanceJobRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

/**
 * Flat, denormalized feeds for Power BI (or any BI tool). Each endpoint returns
 * a simple row shape that BI clients can connect to as a Web/JSON data source.
 */
@Service
public class PowerBiService {

    public record WorkOrderRow(Long id, String assetType, String assetLabel, String status,
                               String priority, String type, String mechanicName,
                               Double laborHours, BigDecimal cost,
                               Instant createdAt, LocalDate dueDate) {
    }

    public record InvoiceRow(Long id, Long customerUserId, Long workOrderId, String status,
                             BigDecimal subtotal, BigDecimal taxAmount, BigDecimal total,
                             Instant issuedAt, LocalDate dueDate, Instant paidAt) {
    }

    private final MaintenanceJobRepository jobRepository;
    private final InvoiceRepository invoiceRepository;

    public PowerBiService(MaintenanceJobRepository jobRepository,
                          InvoiceRepository invoiceRepository) {
        this.jobRepository = jobRepository;
        this.invoiceRepository = invoiceRepository;
    }

    @Transactional(readOnly = true)
    public List<WorkOrderRow> workOrders() {
        return jobRepository.findAll().stream().map(this::toRow).toList();
    }

    @Transactional(readOnly = true)
    public List<InvoiceRow> invoices() {
        return invoiceRepository.findAll().stream()
                .map(i -> new InvoiceRow(i.getId(), i.getCustomerUserId(), i.getWorkOrderId(),
                        i.getStatus().name(), i.getSubtotal(), i.getTaxAmount(), i.getTotal(),
                        i.getIssuedAt(), i.getDueDate(), i.getPaidAt()))
                .toList();
    }

    private WorkOrderRow toRow(MaintenanceJob j) {
        String assetType;
        String label;
        if (j.getVehicle() != null) {
            var v = j.getVehicle();
            assetType = "VEHICLE";
            label = v.getYear() + " " + v.getMake() + " " + v.getModel();
        } else if (j.getEquipment() != null) {
            assetType = "EQUIPMENT";
            label = j.getEquipment().getName();
        } else {
            assetType = "UNASSIGNED";
            label = "";
        }
        return new WorkOrderRow(j.getId(), assetType, label, j.getStatus().name(),
                j.getPriority().name(), j.getType().name(),
                j.getMechanic() != null ? j.getMechanic().getFullName() : null,
                j.getLaborHours(), j.getCost(), j.getCreatedAt(), j.getDueDate());
    }
}
