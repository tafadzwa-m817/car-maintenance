package zw.co.clins.controller;

import zw.co.clins.dto.TwinReadingRequest;
import zw.co.clins.dto.TwinSnapshot;
import zw.co.clins.entity.TwinReading;
import zw.co.clins.service.DigitalTwinService;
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

@RestController
@RequestMapping("/api/twin")
@PreAuthorize("hasAnyRole('ADMIN', 'MANAGER', 'MECHANIC')")
public class DigitalTwinController {

    private final DigitalTwinService twinService;

    public DigitalTwinController(DigitalTwinService twinService) {
        this.twinService = twinService;
    }

    /** Ingest a telemetry reading (device or integration). */
    @PostMapping("/readings")
    public ResponseEntity<TwinReading> ingest(@Valid @RequestBody TwinReadingRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(twinService.ingest(request));
    }

    /** Current state of the twin. */
    @GetMapping("/{assetType}/{assetId}/snapshot")
    public TwinSnapshot snapshot(@PathVariable String assetType, @PathVariable Long assetId) {
        return twinService.snapshot(assetType, assetId);
    }

    @GetMapping("/{assetType}/{assetId}/metrics/{metric}/history")
    public List<TwinReading> history(@PathVariable String assetType,
                                     @PathVariable Long assetId,
                                     @PathVariable String metric,
                                     @RequestParam(defaultValue = "200") int limit) {
        return twinService.history(assetType, assetId, metric, limit);
    }
}
