package zw.co.clins.service;

import zw.co.clins.dto.CalendarEvent;
import zw.co.clins.entity.Availability;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

/**
 * Builds a unified calendar from the caller's visible work orders (by due date)
 * and their visible availability entries. Reuses the visibility rules of the
 * underlying services, so scoping by role is automatic.
 */
@Service
public class CalendarService {

    private final MaintenanceService maintenanceService;
    private final AvailabilityService availabilityService;

    public CalendarService(MaintenanceService maintenanceService,
                           AvailabilityService availabilityService) {
        this.maintenanceService = maintenanceService;
        this.availabilityService = availabilityService;
    }

    @Transactional(readOnly = true)
    public List<CalendarEvent> events(LocalDate from, LocalDate to) {
        List<CalendarEvent> events = new ArrayList<>();

        maintenanceService.listVisibleJobs().stream()
                .filter(j -> j.dueDate() != null)
                .filter(j -> !j.dueDate().isBefore(from) && !j.dueDate().isAfter(to))
                .forEach(j -> events.add(new CalendarEvent(
                        "WORK_ORDER", j.id(),
                        j.assetLabel(), j.description(),
                        j.dueDate(), null, null,
                        j.status().name(), j.mechanicName())));

        for (Availability a : availabilityService.list(null, from, to)) {
            events.add(new CalendarEvent(
                    "AVAILABILITY", a.getId(),
                    a.getStatus().name(), a.getNote(),
                    a.getDate(), a.getStartTime(), a.getEndTime(),
                    a.getStatus().name(),
                    "tech#" + a.getTechnicianUserId()));
        }

        return events;
    }
}
