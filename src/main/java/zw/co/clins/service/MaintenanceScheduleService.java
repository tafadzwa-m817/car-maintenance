package zw.co.clins.service;

import zw.co.clins.dto.JobResponse;
import zw.co.clins.dto.MaintenanceScheduleRequest;
import zw.co.clins.dto.MaintenanceScheduleResponse;
import zw.co.clins.entity.Equipment;
import zw.co.clins.entity.JobStatus;
import zw.co.clins.entity.MaintenanceJob;
import zw.co.clins.entity.MaintenanceSchedule;
import zw.co.clins.entity.ScheduleTrigger;
import zw.co.clins.entity.Vehicle;
import zw.co.clins.entity.WorkOrderType;
import zw.co.clins.exception.BadRequestException;
import zw.co.clins.exception.ResourceNotFoundException;
import zw.co.clins.repository.EquipmentRepository;
import zw.co.clins.repository.MaintenanceJobRepository;
import zw.co.clins.repository.MaintenanceScheduleRepository;
import zw.co.clins.repository.VehicleRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;

@Service
public class MaintenanceScheduleService {

    private static final Logger log = LoggerFactory.getLogger(MaintenanceScheduleService.class);

    private final MaintenanceScheduleRepository scheduleRepository;
    private final VehicleRepository vehicleRepository;
    private final EquipmentRepository equipmentRepository;
    private final MaintenanceJobRepository jobRepository;

    public MaintenanceScheduleService(MaintenanceScheduleRepository scheduleRepository,
                                      VehicleRepository vehicleRepository,
                                      EquipmentRepository equipmentRepository,
                                      MaintenanceJobRepository jobRepository) {
        this.scheduleRepository = scheduleRepository;
        this.vehicleRepository = vehicleRepository;
        this.equipmentRepository = equipmentRepository;
        this.jobRepository = jobRepository;
    }

    @Transactional(readOnly = true)
    public List<MaintenanceScheduleResponse> list() {
        return scheduleRepository.findAll().stream().map(MaintenanceScheduleResponse::from).toList();
    }

    @Transactional(readOnly = true)
    public MaintenanceScheduleResponse get(Long id) {
        return MaintenanceScheduleResponse.from(find(id));
    }

    @Transactional
    public MaintenanceScheduleResponse create(MaintenanceScheduleRequest request) {
        MaintenanceSchedule s = new MaintenanceSchedule();
        apply(request, s);
        return MaintenanceScheduleResponse.from(scheduleRepository.save(s));
    }

    @Transactional
    public MaintenanceScheduleResponse update(Long id, MaintenanceScheduleRequest request) {
        MaintenanceSchedule s = find(id);
        apply(request, s);
        return MaintenanceScheduleResponse.from(scheduleRepository.save(s));
    }

    @Transactional
    public void delete(Long id) {
        scheduleRepository.delete(find(id));
    }

    /**
     * Evaluates every active schedule and generates a PREVENTIVE work order for
     * each one that is due, resetting its anchors. Returns the generated orders.
     * Invoked on a timer and available as a manual endpoint.
     */
    @Transactional
    public List<JobResponse> generateDueWorkOrders() {
        List<JobResponse> generated = new ArrayList<>();
        for (MaintenanceSchedule s : scheduleRepository.findByActiveTrue()) {
            if (isDue(s)) {
                generated.add(JobResponse.from(spawnWorkOrder(s)));
            }
        }
        if (!generated.isEmpty()) {
            log.info("Preventive maintenance: generated {} work order(s)", generated.size());
        }
        return generated;
    }

    private boolean isDue(MaintenanceSchedule s) {
        return switch (s.getTrigger()) {
            case TIME -> {
                if (s.getLastServiceDate() == null) {
                    yield true;
                }
                long elapsed = ChronoUnit.DAYS.between(s.getLastServiceDate(), LocalDate.now());
                yield elapsed >= s.getIntervalValue();
            }
            case MILEAGE -> {
                Vehicle v = s.getVehicle();
                if (v == null || v.getMileage() == null) {
                    yield false;
                }
                int anchor = s.getLastServiceMileage() != null ? s.getLastServiceMileage() : 0;
                yield (v.getMileage() - anchor) >= s.getIntervalValue();
            }
            case RUN_HOURS -> {
                Equipment e = s.getEquipment();
                if (e == null || e.getRunHours() == null) {
                    yield false;
                }
                double anchor = s.getLastServiceRunHours() != null ? s.getLastServiceRunHours() : 0.0;
                yield (e.getRunHours() - anchor) >= s.getIntervalValue();
            }
        };
    }

    private MaintenanceJob spawnWorkOrder(MaintenanceSchedule s) {
        MaintenanceJob job = new MaintenanceJob();
        job.setVehicle(s.getVehicle());
        job.setEquipment(s.getEquipment());
        job.setDescription(s.getTaskDescription() != null ? s.getTaskDescription()
                : "Scheduled maintenance: " + s.getName());
        job.setStatus(JobStatus.REQUESTED);
        job.setType(WorkOrderType.PREVENTIVE);
        job.setScheduleId(s.getId());
        jobRepository.save(job);

        // Reset the anchors so the next cycle measures from now.
        s.setLastServiceDate(LocalDate.now());
        if (s.getVehicle() != null) {
            s.setLastServiceMileage(s.getVehicle().getMileage());
        }
        if (s.getEquipment() != null) {
            s.setLastServiceRunHours(s.getEquipment().getRunHours());
        }
        scheduleRepository.save(s);
        return job;
    }

    private MaintenanceSchedule find(Long id) {
        return scheduleRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Schedule not found: " + id));
    }

    private void apply(MaintenanceScheduleRequest r, MaintenanceSchedule s) {
        // Validate asset vs trigger pairing.
        if (r.trigger() == ScheduleTrigger.MILEAGE && r.vehicleId() == null) {
            throw new BadRequestException("MILEAGE schedules require a vehicleId");
        }
        if (r.trigger() == ScheduleTrigger.RUN_HOURS && r.equipmentId() == null) {
            throw new BadRequestException("RUN_HOURS schedules require an equipmentId");
        }
        if (r.vehicleId() == null && r.equipmentId() == null) {
            throw new BadRequestException("Provide a vehicleId or equipmentId");
        }

        s.setName(r.name());
        s.setTrigger(r.trigger());
        s.setIntervalValue(r.intervalValue());
        s.setTaskDescription(r.taskDescription());
        s.setActive(r.active() == null || r.active());

        s.setVehicle(r.vehicleId() != null
                ? vehicleRepository.findById(r.vehicleId())
                    .orElseThrow(() -> new ResourceNotFoundException("Vehicle not found: " + r.vehicleId()))
                : null);
        s.setEquipment(r.equipmentId() != null
                ? equipmentRepository.findById(r.equipmentId())
                    .orElseThrow(() -> new ResourceNotFoundException("Equipment not found: " + r.equipmentId()))
                : null);
    }
}
