package zw.co.clins.service;

import zw.co.clins.dto.JobResponse;
import zw.co.clins.dto.LineItemDto;
import zw.co.clins.dto.QuotationRequest;
import zw.co.clins.dto.QuotationResponse;
import zw.co.clins.dto.ServicePackageRequest;
import zw.co.clins.dto.ServicePackageResponse;
import zw.co.clins.dto.WorkOrderPartRequest;
import zw.co.clins.entity.MaintenanceJob;
import zw.co.clins.entity.ServicePackage;
import zw.co.clins.entity.ServicePackageItem;
import zw.co.clins.entity.SparePart;
import zw.co.clins.exception.BadRequestException;
import zw.co.clins.exception.ResourceNotFoundException;
import zw.co.clins.repository.MaintenanceJobRepository;
import zw.co.clins.repository.ServicePackageRepository;
import zw.co.clins.repository.SparePartRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

/**
 * Named bundles of labour and parts, and the two things you do with one: fit it
 * to a work order, or quote it to a customer.
 */
@Service
public class ServicePackageService {

    private final ServicePackageRepository packageRepository;
    private final SparePartRepository sparePartRepository;
    private final MaintenanceJobRepository jobRepository;
    private final MaintenanceService maintenanceService;
    private final QuotationService quotationService;
    private final AuditService auditService;
    private final BigDecimal laborRate;

    public ServicePackageService(ServicePackageRepository packageRepository,
                                 SparePartRepository sparePartRepository,
                                 MaintenanceJobRepository jobRepository,
                                 MaintenanceService maintenanceService,
                                 QuotationService quotationService,
                                 AuditService auditService,
                                 @Value("${app.billing.labor-rate}") BigDecimal laborRate) {
        this.packageRepository = packageRepository;
        this.sparePartRepository = sparePartRepository;
        this.jobRepository = jobRepository;
        this.maintenanceService = maintenanceService;
        this.quotationService = quotationService;
        this.auditService = auditService;
        this.laborRate = laborRate;
    }

    @Transactional(readOnly = true)
    public List<ServicePackageResponse> list(boolean activeOnly) {
        List<ServicePackage> packages = activeOnly
                ? packageRepository.findByActiveTrueOrderByNameAsc()
                : packageRepository.findAll();
        return packages.stream().map(p -> ServicePackageResponse.from(p, laborRate)).toList();
    }

    @Transactional(readOnly = true)
    public ServicePackageResponse get(Long id) {
        return ServicePackageResponse.from(find(id), laborRate);
    }

    @Transactional
    public ServicePackageResponse create(ServicePackageRequest request) {
        if (packageRepository.existsByCode(request.code())) {
            throw new BadRequestException("A package with code '" + request.code() + "' already exists");
        }
        ServicePackage entity = new ServicePackage();
        apply(request, entity);
        ServicePackage saved = packageRepository.save(entity);
        auditService.record("SERVICE_PACKAGE_CREATED", "ServicePackage", saved.getId(),
                saved.getCode() + " — " + saved.getName());
        return ServicePackageResponse.from(saved, laborRate);
    }

    @Transactional
    public ServicePackageResponse update(Long id, ServicePackageRequest request) {
        ServicePackage entity = find(id);
        if (!entity.getCode().equals(request.code()) && packageRepository.existsByCode(request.code())) {
            throw new BadRequestException("A package with code '" + request.code() + "' already exists");
        }
        entity.getItems().clear();
        apply(request, entity);
        ServicePackage saved = packageRepository.save(entity);
        auditService.record("SERVICE_PACKAGE_UPDATED", "ServicePackage", id, saved.getCode());
        return ServicePackageResponse.from(saved, laborRate);
    }

    @Transactional
    public void delete(Long id) {
        ServicePackage entity = find(id);
        packageRepository.delete(entity);
        auditService.record("SERVICE_PACKAGE_DELETED", "ServicePackage", id, entity.getCode());
    }

    /**
     * Fits the package to a work order: sets the labour hours and issues every
     * part from stock through the normal work-order path, so the inventory ledger
     * records each one exactly as a manual addition would.
     */
    @Transactional
    public JobResponse applyToWorkOrder(Long workOrderId, Long packageId) {
        ServicePackage servicePackage = find(packageId);
        MaintenanceJob job = jobRepository.findById(workOrderId)
                .orElseThrow(() -> new ResourceNotFoundException("Work order not found: " + workOrderId));

        // Check the whole kit is available before issuing any of it, so a package
        // never lands half-fitted.
        for (ServicePackageItem item : servicePackage.getItems()) {
            SparePart part = item.getSparePart();
            if (part.getQuantityInStock() < item.getQuantity()) {
                throw new BadRequestException("Not enough " + part.getName() + " in stock: need "
                        + item.getQuantity() + ", have " + part.getQuantityInStock());
            }
        }

        JobResponse result = null;
        for (ServicePackageItem item : servicePackage.getItems()) {
            result = maintenanceService.addPart(workOrderId,
                    new WorkOrderPartRequest(item.getSparePart().getId(), item.getQuantity()));
        }

        if (servicePackage.getLabourHours() != null && servicePackage.getLabourHours().signum() > 0) {
            BigDecimal existing = job.getLaborHours() != null
                    ? BigDecimal.valueOf(job.getLaborHours())
                    : BigDecimal.ZERO;
            job.setLaborHours(existing.add(servicePackage.getLabourHours()).doubleValue());
            jobRepository.save(job);
        }

        auditService.record("SERVICE_PACKAGE_APPLIED", "WorkOrder", workOrderId,
                servicePackage.getCode() + " — " + servicePackage.getName());

        return result != null ? result : maintenanceService.getJob(workOrderId);
    }

    /** Quotes the package to a customer, as labour plus a line per part. */
    @Transactional
    public QuotationResponse quote(Long packageId, Long customerUserId, Long vehicleId,
                                   BigDecimal taxRate, Integer validDays) {
        ServicePackage servicePackage = find(packageId);
        List<LineItemDto> lines = new ArrayList<>();

        if (servicePackage.getFixedPrice() != null) {
            // A fixed-price package is quoted as one line; the breakdown is internal.
            lines.add(new LineItemDto(servicePackage.getName(), BigDecimal.ONE,
                    servicePackage.getFixedPrice(), null));
        } else {
            if (servicePackage.getLabourHours().signum() > 0) {
                lines.add(new LineItemDto("Labour — " + servicePackage.getName(),
                        servicePackage.getLabourHours(), laborRate, null));
            }
            for (ServicePackageItem item : servicePackage.getItems()) {
                lines.add(new LineItemDto(item.getSparePart().getName(),
                        BigDecimal.valueOf(item.getQuantity()),
                        item.getSparePart().getUnitPrice(), null));
            }
        }

        if (lines.isEmpty()) {
            throw new BadRequestException("This package has no labour or parts to quote");
        }

        QuotationResponse quotation = quotationService.create(new QuotationRequest(
                customerUserId, vehicleId, servicePackage.getName(), taxRate,
                LocalDate.now().plusDays(validDays != null ? validDays : 30), null, lines));

        auditService.record("SERVICE_PACKAGE_QUOTED", "ServicePackage", packageId,
                "quotation #" + quotation.id() + " for customer " + customerUserId);
        return quotation;
    }

    private void apply(ServicePackageRequest request, ServicePackage entity) {
        entity.setCode(request.code());
        entity.setName(request.name());
        entity.setDescription(request.description());
        entity.setLabourHours(request.labourHours() != null ? request.labourHours() : BigDecimal.ZERO);
        entity.setFixedPrice(request.fixedPrice());
        entity.setAppliesTo(request.appliesTo());
        if (request.active() != null) {
            entity.setActive(request.active());
        }

        if (request.items() != null) {
            for (ServicePackageRequest.Item item : request.items()) {
                SparePart part = sparePartRepository.findById(item.sparePartId())
                        .orElseThrow(() -> new ResourceNotFoundException(
                                "Spare part not found: " + item.sparePartId()));
                ServicePackageItem entry = new ServicePackageItem();
                entry.setSparePart(part);
                entry.setQuantity(item.quantity());
                entity.addItem(entry);
            }
        }
    }

    private ServicePackage find(Long id) {
        return packageRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Service package not found: " + id));
    }
}
