package zw.co.clins.controller;

import zw.co.clins.dto.ClockRequest;
import zw.co.clins.dto.TimeEntryResponse;
import zw.co.clins.service.TimeClockService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/time")
@PreAuthorize("hasAnyRole('ADMIN', 'MANAGER', 'MECHANIC')")
@Tag(name = "Time Clock", description = "Measured labour: clocking on and off work orders")
public class TimeClockController {

    private final TimeClockService timeClockService;

    public TimeClockController(TimeClockService timeClockService) {
        this.timeClockService = timeClockService;
    }

    @PostMapping("/clock-in")
    @Operation(summary = "Start the clock; closes any entry already running")
    public TimeEntryResponse clockIn(@Valid @RequestBody ClockRequest request) {
        return timeClockService.clockIn(request);
    }

    @PostMapping("/clock-out")
    @Operation(summary = "Stop the clock on the entry currently running")
    public TimeEntryResponse clockOut(@RequestParam(required = false) String note) {
        return timeClockService.clockOut(note);
    }

    @GetMapping("/current")
    @Operation(summary = "What you are clocked on to, if anything")
    public ResponseEntity<TimeEntryResponse> current() {
        return timeClockService.current()
                .map(ResponseEntity::ok)
                .orElseGet(() -> ResponseEntity.noContent().build());
    }

    @GetMapping("/mine")
    public List<TimeEntryResponse> mine() {
        return timeClockService.mine();
    }

    @GetMapping("/work-orders/{workOrderId}")
    public List<TimeEntryResponse> forWorkOrder(@PathVariable Long workOrderId) {
        return timeClockService.forWorkOrder(workOrderId);
    }

    @GetMapping("/open")
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER')")
    @Operation(summary = "Everyone currently on the clock")
    public List<TimeEntryResponse> open() {
        return timeClockService.openEntries();
    }
}
