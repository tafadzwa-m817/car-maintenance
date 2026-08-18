package zw.co.clins.controller;

import zw.co.clins.dto.AppointmentRequest;
import zw.co.clins.dto.AppointmentResponse;
import zw.co.clins.dto.CapacityDay;
import zw.co.clins.entity.Appointment;
import zw.co.clins.service.AppointmentService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.util.List;

@RestController
@RequestMapping("/api/appointments")
@Tag(name = "Appointments", description = "Customer bookings and the workshop capacity board")
public class AppointmentController {

    private final AppointmentService appointmentService;

    public AppointmentController(AppointmentService appointmentService) {
        this.appointmentService = appointmentService;
    }

    /** Any authenticated user; the service scopes a customer to their own bookings. */
    @GetMapping
    public List<AppointmentResponse> list(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
        return appointmentService.list(from, to);
    }

    @GetMapping("/{id}")
    public AppointmentResponse get(@PathVariable Long id) {
        return appointmentService.get(id);
    }

    @PostMapping
    @Operation(summary = "Request a slot; customers may only book their own vehicles")
    public ResponseEntity<AppointmentResponse> request(@Valid @RequestBody AppointmentRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(appointmentService.request(request));
    }

    @PostMapping("/{id}/confirm")
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER')")
    @Operation(summary = "Confirm a booking, raising the work order for it")
    public AppointmentResponse confirm(@PathVariable Long id,
                                       @RequestParam(required = false) Long technicianUserId,
                                       @RequestParam(required = false) String staffNotes) {
        return appointmentService.confirm(id, technicianUserId, staffNotes);
    }

    @PostMapping("/{id}/cancel")
    @Operation(summary = "Cancel a booking; a customer may cancel their own")
    public AppointmentResponse cancel(@PathVariable Long id,
                                      @RequestParam(required = false) String reason) {
        return appointmentService.cancel(id, reason);
    }

    @PutMapping("/{id}/status")
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER')")
    public AppointmentResponse setStatus(@PathVariable Long id,
                                         @RequestParam Appointment.Status value) {
        return appointmentService.setStatus(id, value);
    }

    @GetMapping("/capacity")
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER')")
    @Operation(summary = "Technician time available against time already committed, per day")
    public List<CapacityDay> capacity(
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
        return appointmentService.capacity(from, to);
    }
}
