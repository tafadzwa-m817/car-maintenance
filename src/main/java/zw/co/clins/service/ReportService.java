package zw.co.clins.service;

import zw.co.clins.entity.Invoice;
import zw.co.clins.entity.MaintenanceJob;
import zw.co.clins.entity.SparePart;
import zw.co.clins.repository.InvoiceRepository;
import zw.co.clins.repository.MaintenanceJobRepository;
import zw.co.clins.repository.SparePartRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Service
public class ReportService {

    private final MaintenanceJobRepository jobRepository;
    private final SparePartRepository sparePartRepository;
    private final InvoiceRepository invoiceRepository;

    public ReportService(MaintenanceJobRepository jobRepository,
                         SparePartRepository sparePartRepository,
                         InvoiceRepository invoiceRepository) {
        this.jobRepository = jobRepository;
        this.sparePartRepository = sparePartRepository;
        this.invoiceRepository = invoiceRepository;
    }

    @Transactional(readOnly = true)
    public Map<String, Object> workOrderSummary() {
        List<MaintenanceJob> jobs = jobRepository.findAll();
        Map<String, Object> report = new LinkedHashMap<>();
        report.put("total", jobs.size());
        report.put("byStatus", jobs.stream().collect(Collectors.groupingBy(
                j -> j.getStatus().name(), LinkedHashMap::new, Collectors.counting())));
        report.put("byType", jobs.stream().collect(Collectors.groupingBy(
                j -> j.getType().name(), LinkedHashMap::new, Collectors.counting())));
        report.put("byPriority", jobs.stream().collect(Collectors.groupingBy(
                j -> j.getPriority().name(), LinkedHashMap::new, Collectors.counting())));
        double avgLabor = jobs.stream()
                .filter(j -> j.getLaborHours() != null)
                .mapToDouble(MaintenanceJob::getLaborHours)
                .average().orElse(0.0);
        report.put("averageLaborHours", avgLabor);
        return report;
    }

    @Transactional(readOnly = true)
    public Map<String, Object> inventoryValuation() {
        List<SparePart> parts = sparePartRepository.findAll();
        BigDecimal totalValue = parts.stream()
                .map(p -> p.getUnitPrice().multiply(BigDecimal.valueOf(p.getQuantityInStock())))
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        long belowReorder = parts.stream().filter(SparePart::isBelowReorder).count();

        List<Map<String, Object>> items = parts.stream().map(p -> {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("partNumber", p.getPartNumber());
            m.put("name", p.getName());
            m.put("quantityInStock", p.getQuantityInStock());
            m.put("unitPrice", p.getUnitPrice());
            m.put("value", p.getUnitPrice().multiply(BigDecimal.valueOf(p.getQuantityInStock())));
            m.put("belowReorder", p.isBelowReorder());
            return m;
        }).toList();

        Map<String, Object> report = new LinkedHashMap<>();
        report.put("distinctParts", parts.size());
        report.put("totalStockValue", totalValue);
        report.put("partsBelowReorder", belowReorder);
        report.put("items", items);
        return report;
    }

    /**
     * Revenue from the payment ledger rather than the invoice status flag, so
     * partially paid invoices contribute what was actually collected.
     */
    @Transactional(readOnly = true)
    public Map<String, Object> revenueSummary() {
        List<Invoice> invoices = invoiceRepository.findAll();
        List<Invoice> live = invoices.stream()
                .filter(i -> i.getStatus() != Invoice.Status.CANCELLED)
                .toList();

        // Documents may be written in different currencies, so everything is
        // restated at the rate captured when each was raised.
        BigDecimal billed = live.stream().map(Invoice::getBaseTotal)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        BigDecimal collected = live.stream().map(Invoice::getBaseAmountPaid)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        BigDecimal outstanding = live.stream().map(Invoice::getBaseBalance)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        BigDecimal cancelled = sumByStatus(invoices, Invoice.Status.CANCELLED);

        Map<String, Object> report = new LinkedHashMap<>();
        report.put("invoiceCount", invoices.size());
        report.put("revenuePaid", collected);
        report.put("revenueOutstanding", outstanding);
        report.put("revenueCancelled", cancelled);
        report.put("revenueBilledTotal", billed);
        report.put("invoicesFullyPaid", live.stream()
                .filter(i -> i.getStatus() == Invoice.Status.PAID).count());
        report.put("invoicesPartiallyPaid", live.stream()
                .filter(i -> i.getStatus() == Invoice.Status.PARTIALLY_PAID).count());
        report.put("invoicesUnpaid", live.stream()
                .filter(i -> i.getStatus() == Invoice.Status.UNPAID).count());
        return report;
    }

    private BigDecimal sumByStatus(List<Invoice> invoices, Invoice.Status status) {
        return invoices.stream()
                .filter(i -> i.getStatus() == status)
                .map(Invoice::getBaseTotal)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
    }
}
