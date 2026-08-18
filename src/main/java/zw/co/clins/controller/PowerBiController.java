package zw.co.clins.controller;

import zw.co.clins.service.PowerBiService;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/** Denormalized data feeds for Power BI / BI tools. */
@RestController
@RequestMapping("/api/powerbi")
@PreAuthorize("hasAnyRole('ADMIN', 'MANAGER')")
public class PowerBiController {

    private final PowerBiService powerBiService;

    public PowerBiController(PowerBiService powerBiService) {
        this.powerBiService = powerBiService;
    }

    @GetMapping("/work-orders")
    public List<PowerBiService.WorkOrderRow> workOrders() {
        return powerBiService.workOrders();
    }

    @GetMapping("/invoices")
    public List<PowerBiService.InvoiceRow> invoices() {
        return powerBiService.invoices();
    }
}
