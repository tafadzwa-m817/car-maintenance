package zw.co.clins.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.LocalDate;

@Entity
@Table(name = "premium_subscriptions")
public class PremiumSubscription {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private Long customerUserId;

    @Column(nullable = false)
    private Long planId;

    @Column(nullable = false)
    private LocalDate startDate = LocalDate.now();

    private LocalDate endDate;

    private boolean active = true;

    /**
     * The last month billed, as the first day of that month. Recurring billing
     * compares against this rather than counting invoices, so a re-run on the same
     * day can never double-charge.
     */
    private LocalDate lastBilledPeriod;

    /** True when this subscription still owes an invoice for the given month. */
    public boolean isDueFor(LocalDate period) {
        if (!active || startDate.isAfter(period.withDayOfMonth(1).plusMonths(1).minusDays(1))) {
            return false;
        }
        if (endDate != null && endDate.isBefore(period.withDayOfMonth(1))) {
            return false;
        }
        return lastBilledPeriod == null || lastBilledPeriod.isBefore(period.withDayOfMonth(1));
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public Long getCustomerUserId() {
        return customerUserId;
    }

    public void setCustomerUserId(Long customerUserId) {
        this.customerUserId = customerUserId;
    }

    public Long getPlanId() {
        return planId;
    }

    public void setPlanId(Long planId) {
        this.planId = planId;
    }

    public LocalDate getStartDate() {
        return startDate;
    }

    public void setStartDate(LocalDate startDate) {
        this.startDate = startDate;
    }

    public LocalDate getLastBilledPeriod() {
        return lastBilledPeriod;
    }

    public void setLastBilledPeriod(LocalDate lastBilledPeriod) {
        this.lastBilledPeriod = lastBilledPeriod;
    }

    public LocalDate getEndDate() {
        return endDate;
    }

    public void setEndDate(LocalDate endDate) {
        this.endDate = endDate;
    }

    public boolean isActive() {
        return active;
    }

    public void setActive(boolean active) {
        this.active = active;
    }
}
