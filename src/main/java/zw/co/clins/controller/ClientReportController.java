package zw.co.clins.controller;

import zw.co.clins.dto.ClientReport;
import zw.co.clins.service.ClientReportService;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/client-reports")
public class ClientReportController {

    private final ClientReportService clientReportService;

    public ClientReportController(ClientReportService clientReportService) {
        this.clientReportService = clientReportService;
    }

    /** The calling customer's own report. */
    @GetMapping("/me")
    public ClientReport me() {
        return clientReportService.forCurrentCustomer();
    }

    /** A specific customer's report (staff, or the customer themselves). */
    @GetMapping("/{customerId}")
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER') or #customerId == principal.id")
    public ClientReport forCustomer(@PathVariable Long customerId) {
        return clientReportService.forCustomer(customerId);
    }
}
