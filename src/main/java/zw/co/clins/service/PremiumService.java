package zw.co.clins.service;

import zw.co.clins.dto.PremiumPlanRequest;
import zw.co.clins.entity.PremiumPlan;
import zw.co.clins.entity.PremiumSubscription;
import zw.co.clins.exception.BadRequestException;
import zw.co.clins.exception.ResourceNotFoundException;
import zw.co.clins.repository.PremiumPlanRepository;
import zw.co.clins.repository.PremiumSubscriptionRepository;
import zw.co.clins.security.SecurityUtils;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;

@Service
public class PremiumService {

    private final PremiumPlanRepository planRepository;
    private final PremiumSubscriptionRepository subscriptionRepository;

    public PremiumService(PremiumPlanRepository planRepository,
                          PremiumSubscriptionRepository subscriptionRepository) {
        this.planRepository = planRepository;
        this.subscriptionRepository = subscriptionRepository;
    }

    // --- plans ---

    @Transactional(readOnly = true)
    public List<PremiumPlan> listPlans() {
        return planRepository.findAll();
    }

    @Transactional
    public PremiumPlan createPlan(PremiumPlanRequest request) {
        if (planRepository.existsByName(request.name())) {
            throw new BadRequestException("Plan already exists: " + request.name());
        }
        PremiumPlan p = new PremiumPlan();
        apply(request, p);
        return planRepository.save(p);
    }

    @Transactional
    public PremiumPlan updatePlan(Long id, PremiumPlanRequest request) {
        PremiumPlan p = planRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Plan not found: " + id));
        apply(request, p);
        return planRepository.save(p);
    }

    @Transactional
    public void deletePlan(Long id) {
        planRepository.deleteById(id);
    }

    // --- subscriptions ---

    /** The calling customer subscribes to a plan. */
    @Transactional
    public PremiumSubscription subscribe(Long planId) {
        if (!planRepository.existsById(planId)) {
            throw new ResourceNotFoundException("Plan not found: " + planId);
        }
        PremiumSubscription sub = new PremiumSubscription();
        sub.setCustomerUserId(SecurityUtils.currentUserId());
        sub.setPlanId(planId);
        return subscriptionRepository.save(sub);
    }

    @Transactional(readOnly = true)
    public List<PremiumSubscription> mySubscriptions() {
        return subscriptionRepository.findByCustomerUserId(SecurityUtils.currentUserId());
    }

    @Transactional(readOnly = true)
    public List<PremiumSubscription> allSubscriptions() {
        return subscriptionRepository.findAll();
    }

    @Transactional
    public PremiumSubscription cancel(Long subscriptionId) {
        PremiumSubscription sub = subscriptionRepository.findById(subscriptionId)
                .orElseThrow(() -> new ResourceNotFoundException("Subscription not found: " + subscriptionId));
        sub.setActive(false);
        return subscriptionRepository.save(sub);
    }

    private void apply(PremiumPlanRequest r, PremiumPlan p) {
        p.setName(r.name());
        p.setTier(r.tier());
        p.setMonthlyPrice(r.monthlyPrice() != null ? r.monthlyPrice() : BigDecimal.ZERO);
        p.setBenefits(r.benefits());
        p.setActive(r.active() == null || r.active());
    }
}
