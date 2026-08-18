package zw.co.clins.controller;

import zw.co.clins.dto.TimelineEvent;
import zw.co.clins.service.TimelineService;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/timeline")
public class TimelineController {

    private final TimelineService timelineService;

    public TimelineController(TimelineService timelineService) {
        this.timelineService = timelineService;
    }

    @GetMapping("/equipment/{id}")
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER', 'MECHANIC')")
    public List<TimelineEvent> equipment(@PathVariable Long id) {
        return timelineService.forEquipment(id);
    }

    /** Vehicle owners and staff; the service enforces ownership. */
    @GetMapping("/vehicle/{id}")
    public List<TimelineEvent> vehicle(@PathVariable Long id) {
        return timelineService.forVehicle(id);
    }
}
