package zw.co.clins.service;

import zw.co.clins.dto.InspectionRequest;
import zw.co.clins.dto.InspectionResponse;
import zw.co.clins.dto.InspectionResultRequest;
import zw.co.clins.dto.InspectionTemplateRequest;
import zw.co.clins.dto.InspectionTemplateResponse;
import zw.co.clins.dto.LineItemDto;
import zw.co.clins.dto.QuotationRequest;
import zw.co.clins.dto.QuotationResponse;
import zw.co.clins.entity.Inspection;
import zw.co.clins.entity.InspectionOutcome;
import zw.co.clins.entity.InspectionResult;
import zw.co.clins.entity.InspectionTemplate;
import zw.co.clins.entity.InspectionTemplateItem;
import zw.co.clins.entity.MaintenanceJob;
import zw.co.clins.entity.SparePart;
import zw.co.clins.exception.BadRequestException;
import zw.co.clins.exception.ResourceNotFoundException;
import zw.co.clins.repository.InspectionRepository;
import zw.co.clins.repository.InspectionTemplateRepository;
import zw.co.clins.repository.MaintenanceJobRepository;
import zw.co.clins.repository.SparePartRepository;
import zw.co.clins.security.SecurityUtils;
import zw.co.clins.security.UserPrincipal;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

/**
 * Checklist templates and the job cards produced from them.
 *
 * <p>A job card is the artefact a workshop hands a customer, and the honest
 * source of an advisory quotation: rather than someone typing lines from memory,
 * every ATTENTION or FAIL becomes a quoted item with the part and labour the
 * template already anticipated.
 */
@Service
public class InspectionService {

    private final InspectionTemplateRepository templateRepository;
    private final InspectionRepository inspectionRepository;
    private final MaintenanceJobRepository jobRepository;
    private final SparePartRepository sparePartRepository;
    private final QuotationService quotationService;
    private final AuditService auditService;
    private final BigDecimal laborRate;

    public InspectionService(InspectionTemplateRepository templateRepository,
                             InspectionRepository inspectionRepository,
                             MaintenanceJobRepository jobRepository,
                             SparePartRepository sparePartRepository,
                             QuotationService quotationService,
                             AuditService auditService,
                             @Value("${app.billing.labor-rate}") BigDecimal laborRate) {
        this.templateRepository = templateRepository;
        this.inspectionRepository = inspectionRepository;
        this.jobRepository = jobRepository;
        this.sparePartRepository = sparePartRepository;
        this.quotationService = quotationService;
        this.auditService = auditService;
        this.laborRate = laborRate;
    }

    // --- templates ----------------------------------------------------------

    @Transactional(readOnly = true)
    public List<InspectionTemplateResponse> listTemplates(boolean activeOnly) {
        List<InspectionTemplate> templates = activeOnly
                ? templateRepository.findByActiveTrueOrderByNameAsc()
                : templateRepository.findAll();
        return templates.stream().map(InspectionTemplateResponse::from).toList();
    }

    @Transactional(readOnly = true)
    public InspectionTemplateResponse getTemplate(Long id) {
        return InspectionTemplateResponse.from(findTemplate(id));
    }

    @Transactional
    public InspectionTemplateResponse createTemplate(InspectionTemplateRequest request) {
        if (templateRepository.existsByName(request.name())) {
            throw new BadRequestException("A template named '" + request.name() + "' already exists");
        }
        InspectionTemplate template = new InspectionTemplate();
        applyTemplate(request, template);
        InspectionTemplate saved = templateRepository.save(template);
        auditService.record("INSPECTION_TEMPLATE_CREATED", "InspectionTemplate", saved.getId(),
                saved.getName() + " with " + saved.getItems().size() + " check(s)");
        return InspectionTemplateResponse.from(saved);
    }

    @Transactional
    public InspectionTemplateResponse updateTemplate(Long id, InspectionTemplateRequest request) {
        InspectionTemplate template = findTemplate(id);
        if (!template.getName().equals(request.name()) && templateRepository.existsByName(request.name())) {
            throw new BadRequestException("A template named '" + request.name() + "' already exists");
        }
        // Past job cards hold their own copies, so replacing items is safe here.
        template.getItems().clear();
        applyTemplate(request, template);
        InspectionTemplate saved = templateRepository.save(template);
        auditService.record("INSPECTION_TEMPLATE_UPDATED", "InspectionTemplate", id, saved.getName());
        return InspectionTemplateResponse.from(saved);
    }

    @Transactional
    public void deleteTemplate(Long id) {
        InspectionTemplate template = findTemplate(id);
        templateRepository.delete(template);
        auditService.record("INSPECTION_TEMPLATE_DELETED", "InspectionTemplate", id, template.getName());
    }

    // --- job cards ----------------------------------------------------------

    @Transactional(readOnly = true)
    public List<InspectionResponse> listForWorkOrder(Long workOrderId) {
        requireAccessible(workOrderId);
        return inspectionRepository.findByWorkOrderIdOrderByCreatedAtDesc(workOrderId)
                .stream().map(InspectionResponse::from).toList();
    }

    @Transactional(readOnly = true)
    public InspectionResponse get(Long id) {
        Inspection inspection = find(id);
        requireAccessible(inspection.getWorkOrderId());
        return InspectionResponse.from(inspection);
    }

    /** Starts a job card, snapshotting the template's checks onto it. */
    @Transactional
    public InspectionResponse start(InspectionRequest request) {
        MaintenanceJob job = requireAccessible(request.workOrderId());
        InspectionTemplate template = findTemplate(request.templateId());
        UserPrincipal principal = SecurityUtils.currentPrincipal();

        Inspection inspection = new Inspection();
        inspection.setWorkOrderId(job.getId());
        inspection.setTemplateId(template.getId());
        inspection.setTemplateName(template.getName());
        inspection.setPerformedByUserId(principal.getId());
        inspection.setPerformedByName(principal.getUser().getFullName());
        inspection.setMileage(request.mileage() != null
                ? request.mileage()
                : (job.getVehicle() != null ? job.getVehicle().getMileage() : null));

        for (InspectionTemplateItem item : template.getItems()) {
            InspectionResult result = new InspectionResult();
            result.setSection(item.getSection());
            result.setLabel(item.getLabel());
            result.setOrderIndex(item.getOrderIndex());
            result.setSuggestedSparePartId(item.getSuggestedSparePartId());
            result.setSuggestedLabourHours(item.getSuggestedLabourHours());
            inspection.addResult(result);
        }

        Inspection saved = inspectionRepository.save(inspection);
        auditService.record("INSPECTION_STARTED", "WorkOrder", job.getId(),
                template.getName() + " (inspection #" + saved.getId() + ")");
        return InspectionResponse.from(saved);
    }

    /** Records verdicts. Can be called repeatedly as the technician works through. */
    @Transactional
    public InspectionResponse record(Long id, InspectionResultRequest request) {
        Inspection inspection = find(id);
        requireAccessible(inspection.getWorkOrderId());

        if (inspection.getStatus() == Inspection.Status.COMPLETED) {
            throw new BadRequestException("This job card has already been completed");
        }

        for (InspectionResultRequest.Entry entry : request.results()) {
            InspectionResult result = inspection.getResults().stream()
                    .filter(r -> r.getId().equals(entry.resultId()))
                    .findFirst()
                    .orElseThrow(() -> new ResourceNotFoundException(
                            "Check " + entry.resultId() + " is not on this job card"));

            result.setOutcome(entry.outcome());
            result.setNote(entry.note());
            result.setRecommendedAction(entry.recommendedAction());
            if (entry.suggestedLabourHours() != null) {
                result.setSuggestedLabourHours(entry.suggestedLabourHours());
            }
        }

        if (request.summary() != null) {
            inspection.setSummary(request.summary());
        }
        return InspectionResponse.from(inspectionRepository.save(inspection));
    }

    @Transactional
    public InspectionResponse complete(Long id) {
        Inspection inspection = find(id);
        requireAccessible(inspection.getWorkOrderId());

        inspection.setStatus(Inspection.Status.COMPLETED);
        inspection.setCompletedAt(Instant.now());
        Inspection saved = inspectionRepository.save(inspection);

        auditService.record("INSPECTION_COMPLETED", "WorkOrder", saved.getWorkOrderId(),
                saved.getTemplateName() + ": "
                        + saved.countByOutcome(InspectionOutcome.FAIL) + " fail, "
                        + saved.countByOutcome(InspectionOutcome.ATTENTION) + " advisory");
        return InspectionResponse.from(saved);
    }

    /**
     * Turns the advisories on a completed card into a quotation: one line per
     * flagged check, priced from the suggested part and labour. This is the step
     * that makes an inspection worth doing commercially.
     */
    @Transactional
    public QuotationResponse quoteAdvisories(Long id, Integer validDays, BigDecimal taxRate) {
        Inspection inspection = find(id);
        MaintenanceJob job = requireAccessible(inspection.getWorkOrderId());

        if (job.getVehicle() == null || job.getVehicle().getOwner() == null) {
            throw new BadRequestException("Only a customer-vehicle job card can be quoted");
        }

        List<InspectionResult> advisories = inspection.getResults().stream()
                .filter(InspectionResult::isAdvisory)
                .toList();

        if (advisories.isEmpty()) {
            throw new BadRequestException("Nothing on this job card needs attention");
        }

        List<LineItemDto> lines = new ArrayList<>();
        for (InspectionResult advisory : advisories) {
            String description = advisory.getSection() + " — " + advisory.getLabel()
                    + (advisory.getRecommendedAction() != null && !advisory.getRecommendedAction().isBlank()
                    ? ": " + advisory.getRecommendedAction() : "");

            if (advisory.getSuggestedSparePartId() != null) {
                SparePart part = sparePartRepository.findById(advisory.getSuggestedSparePartId()).orElse(null);
                if (part != null) {
                    lines.add(new LineItemDto(description + " (" + part.getName() + ")",
                            BigDecimal.ONE, part.getUnitPrice(), null));
                } else {
                    lines.add(new LineItemDto(description, BigDecimal.ONE, BigDecimal.ZERO, null));
                }
            } else {
                lines.add(new LineItemDto(description, BigDecimal.ONE, BigDecimal.ZERO, null));
            }

            if (advisory.getSuggestedLabourHours() != null
                    && advisory.getSuggestedLabourHours().signum() > 0) {
                lines.add(new LineItemDto("Labour — " + advisory.getLabel(),
                        advisory.getSuggestedLabourHours(), laborRate, null));
            }
        }

        QuotationResponse quotation = quotationService.create(new QuotationRequest(
                job.getVehicle().getOwner().getId(),
                job.getVehicle().getId(),
                "Work advised by inspection #" + inspection.getId(),
                taxRate,
                LocalDate.now().plusDays(validDays != null ? validDays : 30),
                null,
                lines));

        auditService.record("INSPECTION_QUOTED", "Inspection", inspection.getId(),
                "raised quotation #" + quotation.id() + " from " + advisories.size() + " advisory item(s)");
        return quotation;
    }

    // --- helpers ------------------------------------------------------------

    private void applyTemplate(InspectionTemplateRequest request, InspectionTemplate template) {
        template.setName(request.name());
        template.setDescription(request.description());
        if (request.active() != null) {
            template.setActive(request.active());
        }

        int index = 0;
        for (InspectionTemplateRequest.Item item : request.items()) {
            InspectionTemplateItem entity = new InspectionTemplateItem();
            entity.setSection(item.section());
            entity.setLabel(item.label());
            entity.setOrderIndex(index++);
            entity.setSuggestedSparePartId(item.suggestedSparePartId());
            entity.setSuggestedLabourHours(item.suggestedLabourHours());
            template.addItem(entity);
        }
    }

    /** Staff may see any job card; a mechanic only those on their own jobs. */
    private MaintenanceJob requireAccessible(Long workOrderId) {
        MaintenanceJob job = jobRepository.findById(workOrderId)
                .orElseThrow(() -> new ResourceNotFoundException("Work order not found: " + workOrderId));

        if (SecurityUtils.isStaffOverseer()) {
            return job;
        }
        if (job.getMechanic() != null
                && job.getMechanic().getId().equals(SecurityUtils.currentUserId())) {
            return job;
        }
        throw new AccessDeniedException("You are not assigned to this job");
    }

    private InspectionTemplate findTemplate(Long id) {
        return templateRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Inspection template not found: " + id));
    }

    private Inspection find(Long id) {
        return inspectionRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Inspection not found: " + id));
    }
}
