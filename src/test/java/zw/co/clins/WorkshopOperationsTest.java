package zw.co.clins;

import zw.co.clins.dto.ClockRequest;
import zw.co.clins.dto.InspectionRequest;
import zw.co.clins.dto.InspectionResponse;
import zw.co.clins.dto.InspectionResultRequest;
import zw.co.clins.dto.JobRequest;
import zw.co.clins.dto.JobResponse;
import zw.co.clins.dto.QuotationResponse;
import zw.co.clins.dto.ServicePackageResponse;
import zw.co.clins.dto.StatusUpdateRequest;
import zw.co.clins.dto.TimeEntryResponse;
import zw.co.clins.entity.InspectionOutcome;
import zw.co.clins.entity.JobStatus;
import zw.co.clins.entity.User;
import zw.co.clins.entity.Vehicle;
import zw.co.clins.exception.BadRequestException;
import zw.co.clins.repository.InspectionTemplateRepository;
import zw.co.clins.repository.ServicePackageRepository;
import zw.co.clins.repository.SparePartRepository;
import zw.co.clins.repository.UserRepository;
import zw.co.clins.repository.VehicleRepository;
import zw.co.clins.service.InspectionService;
import zw.co.clins.service.MaintenanceService;
import zw.co.clins.service.ServicePackageService;
import zw.co.clins.service.TimeClockService;
import zw.co.clins.support.TestAuth;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

import java.time.LocalDate;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * The shop-floor workflow: clocking time, running a job card, turning advisories
 * into a quotation, and fitting a service package.
 */
@SpringBootTest
@ActiveProfiles("test")
class WorkshopOperationsTest {

    @Autowired
    private MaintenanceService maintenanceService;

    @Autowired
    private TimeClockService timeClockService;

    @Autowired
    private InspectionService inspectionService;

    @Autowired
    private ServicePackageService servicePackageService;

    @Autowired
    private InspectionTemplateRepository templateRepository;

    @Autowired
    private ServicePackageRepository servicePackageRepository;

    @Autowired
    private SparePartRepository sparePartRepository;

    @Autowired
    private VehicleRepository vehicleRepository;

    @Autowired
    private UserRepository userRepository;

    private Vehicle vehicle;

    @BeforeEach
    void setUp() {
        TestAuth.as(userRepository, "manager");
        User customer = userRepository.findByUsername("customer").orElseThrow();

        vehicle = new Vehicle();
        vehicle.setMake("Mazda");
        vehicle.setModel("BT-50");
        vehicle.setYear(2021);
        vehicle.setLicensePlate("OPS-" + (System.nanoTime() % 100000));
        vehicle.setMileage(30_000);
        vehicle.setOwner(customer);
        vehicle = vehicleRepository.save(vehicle);
    }

    @AfterEach
    void tearDown() {
        TestAuth.clear();
    }

    private JobResponse aJob() {
        return maintenanceService.createRequest(new JobRequest(
                vehicle.getId(), null, "Routine service", null, null,
                LocalDate.now().plusDays(2), null));
    }

    // --- time clock ---------------------------------------------------------

    @Test
    @DisplayName("clocking on moves the job to IN_PROGRESS and records measured hours")
    void clockingRecordsMeasuredTime() {
        JobResponse job = aJob();

        TimeEntryResponse entry = timeClockService.clockIn(new ClockRequest(job.id(), "Starting"));
        assertThat(entry.open()).isTrue();
        assertThat(maintenanceService.getJob(job.id()).status()).isEqualTo(JobStatus.IN_PROGRESS);

        TimeEntryResponse closed = timeClockService.clockOut("Done for now");
        assertThat(closed.open()).isFalse();
        assertThat(closed.endedAt()).isNotNull();
        assertThat(timeClockService.forWorkOrder(job.id())).hasSize(1);
    }

    @Test
    @DisplayName("clocking on elsewhere closes the entry already running")
    void onlyOneEntryRunsAtATime() {
        JobResponse first = aJob();
        JobResponse second = aJob();

        timeClockService.clockIn(new ClockRequest(first.id(), null));
        timeClockService.clockIn(new ClockRequest(second.id(), null));

        assertThat(timeClockService.forWorkOrder(first.id()))
                .singleElement()
                .satisfies(entry -> assertThat(entry.open()).isFalse());
        assertThat(timeClockService.current())
                .get()
                .satisfies(entry -> assertThat(entry.workOrderId()).isEqualTo(second.id()));
    }

    @Test
    @DisplayName("clocking off with nothing running is refused")
    void cannotClockOffWithoutClockingOn() {
        assertThatThrownBy(() -> timeClockService.clockOut(null))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("not clocked on");
    }

    @Test
    @DisplayName("completing a job closes any running entry and bills the measured time")
    void completionUsesMeasuredTime() {
        JobResponse job = aJob();
        timeClockService.clockIn(new ClockRequest(job.id(), null));

        JobResponse completed = maintenanceService.updateStatus(job.id(),
                new StatusUpdateRequest(JobStatus.COMPLETED, null, null, null));

        assertThat(timeClockService.forWorkOrder(job.id()))
                .allSatisfy(entry -> assertThat(entry.open()).isFalse());
        // Labour was never typed in, so the clock supplies it.
        assertThat(completed.laborHours()).isNotNull();
    }

    // --- job cards ----------------------------------------------------------

    @Test
    @DisplayName("a job card snapshots the template's checks")
    void jobCardSnapshotsTheTemplate() {
        Long templateId = templateRepository.findByActiveTrueOrderByNameAsc().get(0).getId();
        JobResponse job = aJob();

        InspectionResponse card = inspectionService.start(
                new InspectionRequest(job.id(), templateId, 31_000));

        assertThat(card.results()).isNotEmpty();
        assertThat(card.status().name()).isEqualTo("IN_PROGRESS");
        assertThat(card.mileage()).isEqualTo(31_000);
        assertThat(card.results()).allSatisfy(r ->
                assertThat(r.outcome()).isEqualTo(InspectionOutcome.NOT_APPLICABLE));
    }

    @Test
    @DisplayName("advisories on a completed card become a priced quotation")
    void advisoriesBecomeAQuotation() {
        Long templateId = templateRepository.findByActiveTrueOrderByNameAsc().get(0).getId();
        JobResponse job = aJob();
        InspectionResponse card = inspectionService.start(new InspectionRequest(job.id(), templateId, null));

        // Fail the first check, pass the rest.
        List<InspectionResultRequest.Entry> entries = card.results().stream()
                .map(r -> new InspectionResultRequest.Entry(
                        r.id(),
                        r.orderIndex() == 0 ? InspectionOutcome.FAIL : InspectionOutcome.PASS,
                        r.orderIndex() == 0 ? "Worn below the limit" : null,
                        r.orderIndex() == 0 ? "Replace front pads" : null,
                        null))
                .toList();

        inspectionService.record(card.id(), new InspectionResultRequest(entries, "One item needs attention"));
        InspectionResponse completed = inspectionService.complete(card.id());

        assertThat(completed.failCount()).isEqualTo(1);
        assertThat(completed.status().name()).isEqualTo("COMPLETED");

        QuotationResponse quotation = inspectionService.quoteAdvisories(card.id(), 14, null);
        assertThat(quotation.lines()).isNotEmpty();
        assertThat(quotation.total()).isGreaterThan(java.math.BigDecimal.ZERO);
        assertThat(quotation.vehicleId()).isEqualTo(vehicle.getId());
    }

    @Test
    @DisplayName("a card with nothing flagged has nothing to quote")
    void nothingToQuoteWhenEverythingPasses() {
        Long templateId = templateRepository.findByActiveTrueOrderByNameAsc().get(0).getId();
        JobResponse job = aJob();
        InspectionResponse card = inspectionService.start(new InspectionRequest(job.id(), templateId, null));

        inspectionService.record(card.id(), new InspectionResultRequest(
                card.results().stream()
                        .map(r -> new InspectionResultRequest.Entry(
                                r.id(), InspectionOutcome.PASS, null, null, null))
                        .toList(),
                null));
        inspectionService.complete(card.id());

        assertThatThrownBy(() -> inspectionService.quoteAdvisories(card.id(), null, null))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("Nothing on this job card");
    }

    // --- service packages ---------------------------------------------------

    @Test
    @DisplayName("applying a package issues its parts from stock and adds its labour")
    void applyingAPackageFitsTheWholeKit() {
        ServicePackageResponse pkg = servicePackageService.get(
                servicePackageRepository.findByActiveTrueOrderByNameAsc().get(0).getId());
        JobResponse job = aJob();

        int stockBefore = sparePartRepository.findById(pkg.items().get(0).sparePartId())
                .orElseThrow().getQuantityInStock();

        JobResponse after = servicePackageService.applyToWorkOrder(job.id(), pkg.id());

        assertThat(after.parts()).hasSize(pkg.items().size());
        assertThat(after.laborHours()).isEqualTo(pkg.labourHours().doubleValue());
        assertThat(sparePartRepository.findById(pkg.items().get(0).sparePartId())
                .orElseThrow().getQuantityInStock())
                .isEqualTo(stockBefore - pkg.items().get(0).quantity());
    }

    @Test
    @DisplayName("a package is quoted as labour plus a line per part")
    void quotingAPackage() {
        ServicePackageResponse pkg = servicePackageService.get(
                servicePackageRepository.findByActiveTrueOrderByNameAsc().get(0).getId());
        Long customerId = userRepository.findByUsername("customer").orElseThrow().getId();

        QuotationResponse quotation = servicePackageService.quote(
                pkg.id(), customerId, vehicle.getId(), null, 30);

        // One labour line plus one per part in the kit.
        assertThat(quotation.lines()).hasSize(pkg.items().size() + 1);
        assertThat(quotation.total()).isGreaterThan(java.math.BigDecimal.ZERO);
    }
}
