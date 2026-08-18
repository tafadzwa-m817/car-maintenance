package zw.co.clins;

import zw.co.clins.dto.JobRequest;
import zw.co.clins.dto.JobResponse;
import zw.co.clins.dto.StatusUpdateRequest;
import zw.co.clins.dto.WarrantyCoverage;
import zw.co.clins.dto.WorkOrderPartRequest;
import zw.co.clins.entity.JobStatus;
import zw.co.clins.entity.SparePart;
import zw.co.clins.entity.User;
import zw.co.clins.entity.Vehicle;
import zw.co.clins.repository.SparePartRepository;
import zw.co.clins.repository.UserRepository;
import zw.co.clins.repository.VehicleRepository;
import zw.co.clins.service.MaintenanceService;
import zw.co.clins.service.WarrantyService;
import zw.co.clins.support.TestAuth;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

import java.math.BigDecimal;
import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Completing a work order is the moment warranty starts and the SLA verdict is
 * fixed, so both are asserted against the same completion.
 */
@SpringBootTest
@ActiveProfiles("test")
class WarrantyAndSlaTest {

    @Autowired
    private MaintenanceService maintenanceService;

    @Autowired
    private WarrantyService warrantyService;

    @Autowired
    private VehicleRepository vehicleRepository;

    @Autowired
    private SparePartRepository sparePartRepository;

    @Autowired
    private UserRepository userRepository;

    private Vehicle vehicle;
    private SparePart part;

    @BeforeEach
    void setUp() {
        User manager = TestAuth.as(userRepository, "manager");
        assertThat(manager).isNotNull();

        User customer = userRepository.findByUsername("customer").orElseThrow();

        vehicle = new Vehicle();
        vehicle.setMake("Nissan");
        vehicle.setModel("NP200");
        vehicle.setYear(2020);
        vehicle.setLicensePlate("WAR-" + (System.nanoTime() % 100000));
        vehicle.setMileage(50_000);
        vehicle.setOwner(customer);
        vehicle = vehicleRepository.save(vehicle);

        part = new SparePart();
        part.setPartNumber("WAR-" + System.nanoTime());
        part.setName("Alternator");
        part.setUnitPrice(new BigDecimal("180.00"));
        part.setQuantityInStock(5);
        part.setWarrantyMonths(12);
        part = sparePartRepository.save(part);
    }

    @AfterEach
    void tearDown() {
        TestAuth.clear();
    }

    private JobResponse aJobDue(LocalDate dueDate) {
        return maintenanceService.createRequest(new JobRequest(
                vehicle.getId(), null, "Replace alternator", null, null, dueDate, null));
    }

    @Test
    @DisplayName("completing a job starts labour warranty and dates the parts fitted")
    void completionStartsWarranty() {
        JobResponse job = aJobDue(LocalDate.now().plusDays(2));
        maintenanceService.addPart(job.id(), new WorkOrderPartRequest(part.getId(), 1));

        JobResponse completed = maintenanceService.updateStatus(job.id(),
                new StatusUpdateRequest(JobStatus.COMPLETED, "Fitted and tested", 2.5, null));

        assertThat(completed.completedAt()).isNotNull();
        assertThat(completed.underLabourWarranty()).isTrue();
        assertThat(completed.warrantyUntilDate()).isAfter(LocalDate.now());
        // The vehicle read 50 000 km, and the configured labour cover is 5 000 km.
        assertThat(completed.warrantyUntilMileage()).isEqualTo(55_000);
        assertThat(completed.parts()).hasSize(1);
        assertThat(completed.parts().get(0).underWarranty()).isTrue();
        assertThat(completed.parts().get(0).warrantyUntil())
                .isEqualTo(LocalDate.now().plusMonths(12));
    }

    @Test
    @DisplayName("warranty coverage lists both the labour and the parts for a vehicle")
    void coverageIsDerivedFromCompletedWork() {
        JobResponse job = aJobDue(LocalDate.now().plusDays(2));
        maintenanceService.addPart(job.id(), new WorkOrderPartRequest(part.getId(), 1));
        maintenanceService.updateStatus(job.id(),
                new StatusUpdateRequest(JobStatus.COMPLETED, null, 1.0, null));

        WarrantyCoverage coverage = warrantyService.forVehicle(vehicle.getId(), true);

        assertThat(coverage.items()).extracting(WarrantyCoverage.Item::kind)
                .contains("LABOUR", "PART");
        assertThat(coverage.items()).allSatisfy(item -> assertThat(item.active()).isTrue());
    }

    @Test
    @DisplayName("a job finished before its due date counts as on time")
    void onTimeCompletion() {
        JobResponse job = aJobDue(LocalDate.now().plusDays(5));

        JobResponse completed = maintenanceService.updateStatus(job.id(),
                new StatusUpdateRequest(JobStatus.COMPLETED, null, 1.0, null));

        assertThat(completed.onTime()).isTrue();
        assertThat(completed.turnaroundHours()).isNotNull();
    }

    @Test
    @DisplayName("a job finished after its due date counts as late")
    void lateCompletion() {
        JobResponse job = aJobDue(LocalDate.now().minusDays(1));

        JobResponse completed = maintenanceService.updateStatus(job.id(),
                new StatusUpdateRequest(JobStatus.COMPLETED, null, 1.0, null));

        assertThat(completed.onTime()).isFalse();
    }

    @Test
    @DisplayName("an open job has no SLA verdict yet")
    void openJobHasNoVerdict() {
        JobResponse job = aJobDue(LocalDate.now().plusDays(5));
        assertThat(job.onTime()).isNull();
        assertThat(job.completedAt()).isNull();
    }
}
