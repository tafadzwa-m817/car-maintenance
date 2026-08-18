package zw.co.clins.controller;

import zw.co.clins.dto.PremiumPlanRequest;
import zw.co.clins.entity.PremiumPlan;
import zw.co.clins.entity.PremiumSubscription;
import zw.co.clins.service.PremiumService;
import zw.co.clins.service.SubscriptionBillingService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.YearMonth;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/premium")
@Tag(name = "Premium Maintenance", description = "Subscription plans and their recurring billing")
public class PremiumController {

    private final PremiumService premiumService;
    private final SubscriptionBillingService billingService;

    public PremiumController(PremiumService premiumService,
                             SubscriptionBillingService billingService) {
        this.premiumService = premiumService;
        this.billingService = billingService;
    }

    // --- plans (catalogue visible to all authenticated users) ---

    @GetMapping("/plans")
    public List<PremiumPlan> plans() {
        return premiumService.listPlans();
    }

    @PostMapping("/plans")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<PremiumPlan> createPlan(@Valid @RequestBody PremiumPlanRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(premiumService.createPlan(request));
    }

    @PutMapping("/plans/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    public PremiumPlan updatePlan(@PathVariable Long id, @Valid @RequestBody PremiumPlanRequest request) {
        return premiumService.updatePlan(id, request);
    }

    @DeleteMapping("/plans/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<Void> deletePlan(@PathVariable Long id) {
        premiumService.deletePlan(id);
        return ResponseEntity.noContent().build();
    }

    // --- subscriptions ---

    /** A customer subscribes themselves to a plan. */
    @PostMapping("/subscriptions/{planId}")
    @PreAuthorize("hasRole('CUSTOMER')")
    public ResponseEntity<PremiumSubscription> subscribe(@PathVariable Long planId) {
        return ResponseEntity.status(HttpStatus.CREATED).body(premiumService.subscribe(planId));
    }

    @GetMapping("/subscriptions/me")
    @PreAuthorize("hasRole('CUSTOMER')")
    public List<PremiumSubscription> mySubscriptions() {
        return premiumService.mySubscriptions();
    }

    @GetMapping("/subscriptions")
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER')")
    public List<PremiumSubscription> allSubscriptions() {
        return premiumService.allSubscriptions();
    }

    @DeleteMapping("/subscriptions/{id}")
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER', 'CUSTOMER')")
    public PremiumSubscription cancel(@PathVariable Long id) {
        return premiumService.cancel(id);
    }

    // --- recurring billing ---

    /**
     * Raises this month's subscription invoices. Runs on a timer too; calling it
     * again for a month already billed is a no-op rather than a double charge.
     */
    @PostMapping("/run-billing")
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER')")
    @Operation(summary = "Raise subscription invoices for a month (defaults to the current one)")
    public Map<String, Object> runBilling(@RequestParam(required = false) String month) {
        int billed = month == null || month.isBlank()
                ? billingService.runForCurrentMonth()
                : billingService.runFor(YearMonth.parse(month));
        return Map.of("invoicesRaised", billed);
    }
}
