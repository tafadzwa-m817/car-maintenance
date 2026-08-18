package zw.co.clins.controller;

import zw.co.clins.dto.GpsPingRequest;
import zw.co.clins.entity.GpsPing;
import zw.co.clins.service.GpsTrackingService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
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

/**
 * GPS tracking. Devices POST pings to /api/gps/pings (authenticated as a device
 * or staff account); staff query current and historical positions.
 */
@RestController
@RequestMapping("/api/gps")
@PreAuthorize("hasAnyRole('ADMIN', 'MANAGER', 'MECHANIC')")
public class GpsTrackingController {

    private final GpsTrackingService gpsService;

    public GpsTrackingController(GpsTrackingService gpsService) {
        this.gpsService = gpsService;
    }

    @PostMapping("/pings")
    public ResponseEntity<GpsPing> ingest(@Valid @RequestBody GpsPingRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(gpsService.ingest(request));
    }

    @GetMapping("/vehicles/{id}/latest")
    public GpsPing latest(@PathVariable Long id) {
        return gpsService.latest(id);
    }

    @GetMapping("/vehicles/{id}/history")
    public List<GpsPing> history(@PathVariable Long id,
                                 @RequestParam(defaultValue = "100") int limit) {
        return gpsService.history(id, limit);
    }

    /** Last known position of every tracked vehicle (for a fleet map). */
    @GetMapping("/latest")
    public List<GpsPing> latestAll() {
        return gpsService.latestForAllVehicles();
    }
}
