package zw.co.clins.service;

import zw.co.clins.dto.TimelineEvent;
import zw.co.clins.entity.JobStatus;
import zw.co.clins.entity.MaintenanceJob;
import zw.co.clins.entity.Vehicle;
import zw.co.clins.exception.ResourceNotFoundException;
import zw.co.clins.repository.EquipmentRepository;
import zw.co.clins.repository.MaintenanceJobRepository;
import zw.co.clins.repository.VehicleRepository;
import zw.co.clins.security.SecurityUtils;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

@Service
public class TimelineService {

    private final MaintenanceJobRepository jobRepository;
    private final VehicleRepository vehicleRepository;
    private final EquipmentRepository equipmentRepository;

    public TimelineService(MaintenanceJobRepository jobRepository,
                           VehicleRepository vehicleRepository,
                           EquipmentRepository equipmentRepository) {
        this.jobRepository = jobRepository;
        this.vehicleRepository = vehicleRepository;
        this.equipmentRepository = equipmentRepository;
    }

    @Transactional(readOnly = true)
    public List<TimelineEvent> forEquipment(Long equipmentId) {
        if (!equipmentRepository.existsById(equipmentId)) {
            throw new ResourceNotFoundException("Equipment not found: " + equipmentId);
        }
        return buildTimeline(jobRepository.findByEquipmentIdOrderByCreatedAtDesc(equipmentId));
    }

    @Transactional(readOnly = true)
    public List<TimelineEvent> forVehicle(Long vehicleId) {
        Vehicle vehicle = vehicleRepository.findById(vehicleId)
                .orElseThrow(() -> new ResourceNotFoundException("Vehicle not found: " + vehicleId));
        if (!SecurityUtils.isStaffOverseer()
                && !vehicle.getOwner().getId().equals(SecurityUtils.currentUserId())) {
            throw new AccessDeniedException("This vehicle does not belong to you");
        }
        return buildTimeline(jobRepository.findByVehicleIdOrderByCreatedAtDesc(vehicleId));
    }

    private List<TimelineEvent> buildTimeline(List<MaintenanceJob> jobs) {
        List<TimelineEvent> events = new ArrayList<>();
        for (MaintenanceJob j : jobs) {
            events.add(new TimelineEvent(j.getCreatedAt(), "WORK_ORDER_CREATED",
                    j.getId(), j.getDescription(), j.getStatus().name()));
            if (j.getStatus() == JobStatus.COMPLETED && j.getUpdatedAt() != null) {
                events.add(new TimelineEvent(j.getUpdatedAt(), "WORK_ORDER_COMPLETED",
                        j.getId(), j.getDescription(), j.getStatus().name()));
            }
        }
        events.sort(Comparator.comparing(TimelineEvent::at).reversed());
        return events;
    }
}
