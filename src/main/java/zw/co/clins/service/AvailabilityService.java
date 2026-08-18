package zw.co.clins.service;

import zw.co.clins.dto.AvailabilityRequest;
import zw.co.clins.entity.Availability;
import zw.co.clins.exception.ResourceNotFoundException;
import zw.co.clins.repository.AvailabilityRepository;
import zw.co.clins.security.SecurityUtils;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.List;

@Service
public class AvailabilityService {

    private final AvailabilityRepository availabilityRepository;

    public AvailabilityService(AvailabilityRepository availabilityRepository) {
        this.availabilityRepository = availabilityRepository;
    }

    /**
     * Staff see everyone (optionally filtered by technician/date range); a mechanic
     * sees only their own entries.
     */
    @Transactional(readOnly = true)
    public List<Availability> list(Long technicianUserId, LocalDate from, LocalDate to) {
        boolean staff = SecurityUtils.isStaffOverseer();
        Long scopeUser = staff ? technicianUserId : SecurityUtils.currentUserId();

        boolean hasRange = from != null && to != null;
        if (scopeUser != null && hasRange) {
            return availabilityRepository
                    .findByTechnicianUserIdAndDateBetweenOrderByDateAsc(scopeUser, from, to);
        }
        if (scopeUser != null) {
            return availabilityRepository.findByTechnicianUserIdOrderByDateAsc(scopeUser);
        }
        if (hasRange) {
            return availabilityRepository.findByDateBetweenOrderByDateAsc(from, to);
        }
        return availabilityRepository.findAll();
    }

    @Transactional
    public Availability create(AvailabilityRequest request) {
        Availability a = new Availability();
        a.setTechnicianUserId(resolveTechnician(request.technicianUserId()));
        apply(request, a);
        return availabilityRepository.save(a);
    }

    @Transactional
    public Availability update(Long id, AvailabilityRequest request) {
        Availability a = find(id);
        // A mechanic may only edit their own entries.
        if (!SecurityUtils.isStaffOverseer()
                && !a.getTechnicianUserId().equals(SecurityUtils.currentUserId())) {
            throw new AccessDeniedException("Not your availability entry");
        }
        apply(request, a);
        return availabilityRepository.save(a);
    }

    @Transactional
    public void delete(Long id) {
        Availability a = find(id);
        if (!SecurityUtils.isStaffOverseer()
                && !a.getTechnicianUserId().equals(SecurityUtils.currentUserId())) {
            throw new AccessDeniedException("Not your availability entry");
        }
        availabilityRepository.delete(a);
    }

    private Long resolveTechnician(Long requested) {
        if (SecurityUtils.isStaffOverseer() && requested != null) {
            return requested;
        }
        return SecurityUtils.currentUserId();
    }

    private Availability find(Long id) {
        return availabilityRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Availability not found: " + id));
    }

    private void apply(AvailabilityRequest r, Availability a) {
        a.setDate(r.date());
        a.setStartTime(r.startTime());
        a.setEndTime(r.endTime());
        a.setStatus(r.status() != null ? r.status() : Availability.Status.AVAILABLE);
        a.setNote(r.note());
    }
}
