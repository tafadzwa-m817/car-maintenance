package zw.co.clins.service;

import zw.co.clins.dto.PredictiveAlert;
import zw.co.clins.entity.Equipment;
import zw.co.clins.entity.EquipmentStatus;
import zw.co.clins.entity.MaintenanceSchedule;
import zw.co.clins.entity.SparePart;
import zw.co.clins.entity.Vehicle;
import zw.co.clins.repository.EquipmentRepository;
import zw.co.clins.repository.MaintenanceScheduleRepository;
import zw.co.clins.repository.SparePartRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;

/**
 * A rule-based predictive-maintenance engine. It projects each active schedule
 * forward against the asset's current time/mileage/run-hours and raises alerts
 * as the asset approaches or passes its service interval, plus low-stock and
 * out-of-service alerts.
 */
@Service
public class PredictiveMaintenanceService {

    /** Alert once an asset has consumed at least this fraction of its interval. */
    private static final double DUE_SOON_THRESHOLD = 0.8;

    private final MaintenanceScheduleRepository scheduleRepository;
    private final SparePartRepository sparePartRepository;
    private final EquipmentRepository equipmentRepository;

    public PredictiveMaintenanceService(MaintenanceScheduleRepository scheduleRepository,
                                        SparePartRepository sparePartRepository,
                                        EquipmentRepository equipmentRepository) {
        this.scheduleRepository = scheduleRepository;
        this.sparePartRepository = sparePartRepository;
        this.equipmentRepository = equipmentRepository;
    }

    @Transactional(readOnly = true)
    public List<PredictiveAlert> alerts() {
        List<PredictiveAlert> alerts = new ArrayList<>();
        scheduleRepository.findByActiveTrue().forEach(s -> scheduleAlert(s).ifPresent(alerts::add));
        stockAlerts(alerts);
        equipmentAlerts(alerts);
        return alerts;
    }

    private java.util.Optional<PredictiveAlert> scheduleAlert(MaintenanceSchedule s) {
        Double percent = percentConsumed(s);
        if (percent == null || percent < DUE_SOON_THRESHOLD) {
            return java.util.Optional.empty();
        }

        boolean overdue = percent >= 1.0;
        String severity = overdue ? "CRITICAL" : "WARNING";
        String assetType;
        Long assetId;
        String label;
        if (s.getVehicle() != null) {
            Vehicle v = s.getVehicle();
            assetType = "VEHICLE";
            assetId = v.getId();
            label = v.getMake() + " " + v.getModel() + " (" + v.getLicensePlate() + ")";
        } else if (s.getEquipment() != null) {
            Equipment e = s.getEquipment();
            assetType = "EQUIPMENT";
            assetId = e.getId();
            label = e.getName();
        } else {
            assetType = null;
            assetId = null;
            label = "(unassigned)";
        }

        String message = String.format("%s: schedule '%s' is %.0f%% of its %s interval",
                overdue ? "OVERDUE" : "Due soon", s.getName(), percent * 100, s.getTrigger());
        return java.util.Optional.of(new PredictiveAlert(
                "SCHEDULE", severity, assetType, assetId, label, s.getId(), message, percent));
    }

    /** Fraction of the schedule's interval consumed so far; null if not measurable. */
    private Double percentConsumed(MaintenanceSchedule s) {
        if (s.getIntervalValue() <= 0) {
            return null;
        }
        return switch (s.getTrigger()) {
            case TIME -> {
                if (s.getLastServiceDate() == null) {
                    yield 1.0; // never serviced -> treat as due
                }
                long elapsed = ChronoUnit.DAYS.between(s.getLastServiceDate(), LocalDate.now());
                yield elapsed / s.getIntervalValue();
            }
            case MILEAGE -> {
                Vehicle v = s.getVehicle();
                if (v == null || v.getMileage() == null) {
                    yield null;
                }
                int anchor = s.getLastServiceMileage() != null ? s.getLastServiceMileage() : 0;
                yield (v.getMileage() - anchor) / s.getIntervalValue();
            }
            case RUN_HOURS -> {
                Equipment e = s.getEquipment();
                if (e == null || e.getRunHours() == null) {
                    yield null;
                }
                double anchor = s.getLastServiceRunHours() != null ? s.getLastServiceRunHours() : 0.0;
                yield (e.getRunHours() - anchor) / s.getIntervalValue();
            }
        };
    }

    private void stockAlerts(List<PredictiveAlert> alerts) {
        for (SparePart p : sparePartRepository.findBelowReorderLevel()) {
            String severity = p.getQuantityInStock() == 0 ? "CRITICAL" : "WARNING";
            alerts.add(new PredictiveAlert("STOCK", severity, "PART", p.getId(),
                    p.getName() + " (" + p.getPartNumber() + ")", null,
                    "Stock " + p.getQuantityInStock() + " at/below reorder level " + p.getReorderLevel(),
                    null));
        }
    }

    private void equipmentAlerts(List<PredictiveAlert> alerts) {
        for (Equipment e : equipmentRepository.findByStatus(EquipmentStatus.OUT_OF_SERVICE)) {
            alerts.add(new PredictiveAlert("EQUIPMENT", "CRITICAL", "EQUIPMENT", e.getId(),
                    e.getName(), null, "Equipment is out of service", null));
        }
    }
}
