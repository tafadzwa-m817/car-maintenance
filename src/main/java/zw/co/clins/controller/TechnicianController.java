package zw.co.clins.controller;

import zw.co.clins.dto.TechnicianProfileRequest;
import zw.co.clins.dto.TechnicianResponse;
import zw.co.clins.service.TechnicianService;
import jakarta.validation.Valid;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/technicians")
@PreAuthorize("hasAnyRole('ADMIN', 'MANAGER')")
public class TechnicianController {

    private final TechnicianService technicianService;

    public TechnicianController(TechnicianService technicianService) {
        this.technicianService = technicianService;
    }

    @GetMapping
    public List<TechnicianResponse> list() {
        return technicianService.list();
    }

    @GetMapping("/{userId}")
    public TechnicianResponse get(@PathVariable Long userId) {
        return technicianService.get(userId);
    }

    @PutMapping("/{userId}/profile")
    public TechnicianResponse upsertProfile(@PathVariable Long userId,
                                            @Valid @RequestBody TechnicianProfileRequest request) {
        return technicianService.upsert(userId, request);
    }
}
