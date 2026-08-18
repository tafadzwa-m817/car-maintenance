package zw.co.clins.service;

import zw.co.clins.entity.Invoice;
import zw.co.clins.entity.LineItem;
import zw.co.clins.entity.Notification;
import zw.co.clins.entity.PremiumPlan;
import zw.co.clins.entity.PremiumSubscription;
import zw.co.clins.repository.InvoiceRepository;
import zw.co.clins.repository.PremiumPlanRepository;
import zw.co.clins.repository.PremiumSubscriptionRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;

/**
 * Turns premium plans into money. Subscriptions previously existed as records
 * nothing ever charged for; this raises one invoice per active subscription per
 * month.
 *
 * <p>Re-running for the same month is a no-op: each subscription records the last
 * period it was billed for, so a retry after a partial failure picks up only what
 * was missed rather than double-charging.
 */
@Service
public class SubscriptionBillingService {

    private static final Logger log = LoggerFactory.getLogger(SubscriptionBillingService.class);
    private static final DateTimeFormatter MONTH = DateTimeFormatter.ofPattern("MMMM yyyy");

    private final PremiumSubscriptionRepository subscriptionRepository;
    private final PremiumPlanRepository planRepository;
    private final InvoiceRepository invoiceRepository;
    private final NotificationService notificationService;
    private final AuditService auditService;
    private final CurrencyService currencyService;
    private final int paymentTermDays;

    public SubscriptionBillingService(PremiumSubscriptionRepository subscriptionRepository,
                                      PremiumPlanRepository planRepository,
                                      InvoiceRepository invoiceRepository,
                                      NotificationService notificationService,
                                      AuditService auditService,
                                      CurrencyService currencyService,
                                      @Value("${app.billing.subscription-term-days:14}") int paymentTermDays) {
        this.subscriptionRepository = subscriptionRepository;
        this.planRepository = planRepository;
        this.invoiceRepository = invoiceRepository;
        this.notificationService = notificationService;
        this.auditService = auditService;
        this.currencyService = currencyService;
        this.paymentTermDays = paymentTermDays;
    }

    /** Bills the current month. Called on a timer and available on demand. */
    @Transactional
    public int runForCurrentMonth() {
        return runFor(YearMonth.now());
    }

    @Transactional
    public int runFor(YearMonth month) {
        LocalDate period = month.atDay(1);
        List<PremiumSubscription> due = subscriptionRepository.findByActiveTrue().stream()
                .filter(subscription -> subscription.isDueFor(period))
                .toList();

        int billed = 0;
        List<PremiumSubscription> updated = new ArrayList<>();

        for (PremiumSubscription subscription : due) {
            PremiumPlan plan = planRepository.findById(subscription.getPlanId()).orElse(null);
            if (plan == null || !plan.isActive()) {
                continue;
            }
            if (plan.getMonthlyPrice() == null || plan.getMonthlyPrice().signum() <= 0) {
                // A free plan is a legitimate configuration; just nothing to invoice.
                subscription.setLastBilledPeriod(period);
                updated.add(subscription);
                continue;
            }

            Invoice invoice = new Invoice();
            invoice.setCustomerUserId(subscription.getCustomerUserId());
            invoice.setLines(List.of(new LineItem(
                    plan.getName() + " — " + period.format(MONTH),
                    BigDecimal.ONE,
                    plan.getMonthlyPrice())));
            invoice.setTaxRate(BigDecimal.ZERO);
            invoice.setDueDate(LocalDate.now().plusDays(paymentTermDays));
            invoice.setCurrency(currencyService.baseCurrency());
            Invoice saved = invoiceRepository.save(invoice);

            subscription.setLastBilledPeriod(period);
            updated.add(subscription);
            billed++;

            notificationService.notify(subscription.getCustomerUserId(), Notification.Type.SYSTEM,
                    "Subscription invoice",
                    "Invoice #" + saved.getId() + " for your " + plan.getName()
                            + " plan (" + period.format(MONTH) + ") is " + saved.getTotal() + ".",
                    saved.getId());

            auditService.record("SUBSCRIPTION_BILLED", "PremiumSubscription", subscription.getId(),
                    "invoice #" + saved.getId() + " for " + period.format(MONTH));
        }

        subscriptionRepository.saveAll(updated);

        if (billed > 0) {
            log.info("Raised {} subscription invoice(s) for {}", billed, period.format(MONTH));
        }
        return billed;
    }
}
