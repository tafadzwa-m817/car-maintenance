package zw.co.clins.controller;

import zw.co.clins.dto.SparePartResponse;
import zw.co.clins.entity.SparePart;
import zw.co.clins.exception.ResourceNotFoundException;
import zw.co.clins.repository.MaintenanceJobRepository;
import zw.co.clins.repository.SparePartRepository;
import zw.co.clins.service.QrCodeService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.CacheControl;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.Duration;

/**
 * Printable codes and the lookups that go with them.
 *
 * <p>A bin label carries the part number, so scanning a shelf finds the part
 * without anyone reading a code off it; a job-card code carries a link to the
 * work order, so a printed sheet opens the right screen on a phone.
 */
@RestController
@RequestMapping("/api/labels")
@PreAuthorize("hasAnyRole('ADMIN', 'MANAGER', 'MECHANIC')")
@Tag(name = "Labels & Scanning", description = "QR codes for part bins and job cards")
public class LabelController {

    private final QrCodeService qrCodeService;
    private final SparePartRepository sparePartRepository;
    private final MaintenanceJobRepository jobRepository;
    private final String frontendBaseUrl;

    public LabelController(QrCodeService qrCodeService,
                           SparePartRepository sparePartRepository,
                           MaintenanceJobRepository jobRepository,
                           @Value("${app.frontend.base-url:http://localhost:5173}") String frontendBaseUrl) {
        this.qrCodeService = qrCodeService;
        this.sparePartRepository = sparePartRepository;
        this.jobRepository = jobRepository;
        this.frontendBaseUrl = frontendBaseUrl;
    }

    @GetMapping(value = "/spare-parts/{id}.png", produces = MediaType.IMAGE_PNG_VALUE)
    @Operation(summary = "Bin label for a part, encoding its part number")
    public ResponseEntity<byte[]> sparePartLabel(@PathVariable Long id,
                                                 @RequestParam(defaultValue = "256") int size) {
        SparePart part = sparePartRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Spare part not found: " + id));

        return image(qrCodeService.png(part.getPartNumber(), clamp(size)));
    }

    @GetMapping(value = "/work-orders/{id}.png", produces = MediaType.IMAGE_PNG_VALUE)
    @Operation(summary = "Job-card code linking to the work order")
    public ResponseEntity<byte[]> workOrderLabel(@PathVariable Long id,
                                                 @RequestParam(defaultValue = "256") int size) {
        if (!jobRepository.existsById(id)) {
            throw new ResourceNotFoundException("Work order not found: " + id);
        }
        return image(qrCodeService.png(frontendBaseUrl + "/work-orders?id=" + id, clamp(size)));
    }

    /**
     * Resolves a scanned part number back to the part. Separate from the normal
     * lookup because a scanner supplies the printed number, not the database id.
     */
    @GetMapping("/scan/spare-part")
    @Operation(summary = "Look up a part from a scanned bin label")
    public SparePartResponse scanSparePart(@RequestParam String code) {
        return sparePartRepository.findByPartNumberIgnoreCase(code.trim())
                .map(SparePartResponse::from)
                .orElseThrow(() -> new ResourceNotFoundException("No part with number " + code));
    }

    private ResponseEntity<byte[]> image(byte[] png) {
        return ResponseEntity.ok()
                .contentType(MediaType.IMAGE_PNG)
                // Labels are deterministic, so they cache well.
                .cacheControl(CacheControl.maxAge(Duration.ofHours(24)).cachePublic())
                .body(png);
    }

    private int clamp(int size) {
        return Math.min(Math.max(size, 64), 1024);
    }
}
