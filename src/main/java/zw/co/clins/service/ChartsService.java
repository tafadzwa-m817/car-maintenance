package zw.co.clins.service;

import zw.co.clins.dto.ChartSeries;
import zw.co.clins.entity.Invoice;
import zw.co.clins.entity.MaintenanceJob;
import zw.co.clins.repository.InvoiceRepository;
import zw.co.clins.repository.MaintenanceJobRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Service
public class ChartsService {

    private final MaintenanceJobRepository jobRepository;
    private final InvoiceRepository invoiceRepository;

    public ChartsService(MaintenanceJobRepository jobRepository,
                         InvoiceRepository invoiceRepository) {
        this.jobRepository = jobRepository;
        this.invoiceRepository = invoiceRepository;
    }

    @Transactional(readOnly = true)
    public ChartSeries workOrdersByStatus() {
        Map<String, Long> counts = jobRepository.findAll().stream()
                .collect(Collectors.groupingBy(j -> j.getStatus().name(),
                        LinkedHashMap::new, Collectors.counting()));
        return toSeries("Work orders by status", counts);
    }

    @Transactional(readOnly = true)
    public ChartSeries workOrdersByPriority() {
        Map<String, Long> counts = jobRepository.findAll().stream()
                .collect(Collectors.groupingBy(MaintenanceJob::getPriority, Collectors.counting()))
                .entrySet().stream()
                .collect(Collectors.toMap(e -> e.getKey().name(), Map.Entry::getValue,
                        (a, b) -> a, LinkedHashMap::new));
        return toSeries("Work orders by priority", counts);
    }

    @Transactional(readOnly = true)
    public ChartSeries revenueByInvoiceStatus() {
        Map<String, BigDecimal> totals = new LinkedHashMap<>();
        for (Invoice i : invoiceRepository.findAll()) {
            totals.merge(i.getStatus().name(), i.getTotal(), BigDecimal::add);
        }
        List<ChartSeries.Point> points = totals.entrySet().stream()
                .map(e -> new ChartSeries.Point(e.getKey(), e.getValue()))
                .toList();
        return new ChartSeries("Revenue by invoice status", points);
    }

    private ChartSeries toSeries(String name, Map<String, Long> counts) {
        List<ChartSeries.Point> points = counts.entrySet().stream()
                .map(e -> new ChartSeries.Point(e.getKey(), e.getValue()))
                .toList();
        return new ChartSeries(name, points);
    }
}
