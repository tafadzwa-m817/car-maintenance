package zw.co.clins.config;

import zw.co.clins.security.RateLimitFilter;
import zw.co.clins.service.AuthService;
import zw.co.clins.service.FiscalisationService;
import zw.co.clins.service.InvoiceService;
import zw.co.clins.service.MaintenanceScheduleService;
import zw.co.clins.service.SubscriptionBillingService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * Timed background work. These run without a security context (system actions),
 * which the services allow, and each is wrapped so one failing task can never
 * stop the others from running on the next tick.
 */
@Component
public class ScheduledTasks {

    private static final Logger log = LoggerFactory.getLogger(ScheduledTasks.class);

    private final MaintenanceScheduleService scheduleService;
    private final InvoiceService invoiceService;
    private final AuthService authService;
    private final SubscriptionBillingService subscriptionBillingService;
    private final FiscalisationService fiscalisationService;
    private final RateLimitFilter rateLimitFilter;

    public ScheduledTasks(MaintenanceScheduleService scheduleService,
                          InvoiceService invoiceService,
                          AuthService authService,
                          SubscriptionBillingService subscriptionBillingService,
                          FiscalisationService fiscalisationService,
                          RateLimitFilter rateLimitFilter) {
        this.scheduleService = scheduleService;
        this.invoiceService = invoiceService;
        this.authService = authService;
        this.subscriptionBillingService = subscriptionBillingService;
        this.fiscalisationService = fiscalisationService;
        this.rateLimitFilter = rateLimitFilter;
    }

    /** Every day at 02:00 server time, generate any due preventive work orders. */
    @Scheduled(cron = "0 0 2 * * *")
    public void generateDuePreventiveWorkOrders() {
        run("preventive work order generation", scheduleService::generateDueWorkOrders);
    }

    /** Every weekday at 08:00, chase invoices that are past their due date. */
    @Scheduled(cron = "0 0 8 * * MON-FRI")
    public void chaseOverdueInvoices() {
        run("overdue invoice reminders", invoiceService::remindOverdue);
    }

    /** Nightly cleanup of expired refresh and password-reset tokens. */
    @Scheduled(cron = "0 30 3 * * *")
    public void purgeExpiredTokens() {
        run("expired token purge", authService::purgeExpiredTokens);
    }

    /** First of the month at 01:00, raise subscription invoices. */
    @Scheduled(cron = "0 0 1 1 * *")
    public void billSubscriptions() {
        run("subscription billing", subscriptionBillingService::runForCurrentMonth);
    }

    /** Every 15 minutes, retry fiscal submissions that failed while a device was down. */
    @Scheduled(cron = "0 */15 * * * *")
    public void retryFiscalSubmissions() {
        run("fiscal retry", fiscalisationService::retryFailed);
    }

    /** Every 10 minutes, drop rate-limit windows that have gone quiet. */
    @Scheduled(cron = "0 */10 * * * *")
    public void evictIdleRateLimitWindows() {
        run("rate-limit eviction", rateLimitFilter::evictIdle);
    }

    private void run(String description, Runnable task) {
        try {
            task.run();
        } catch (RuntimeException ex) {
            log.error("Scheduled task '{}' failed", description, ex);
        }
    }
}
