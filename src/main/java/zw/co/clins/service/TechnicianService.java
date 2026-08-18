package zw.co.clins.service;

import zw.co.clins.dto.TechnicianProfileRequest;
import zw.co.clins.dto.TechnicianResponse;
import zw.co.clins.entity.Role;
import zw.co.clins.entity.TechnicianProfile;
import zw.co.clins.entity.User;
import zw.co.clins.exception.BadRequestException;
import zw.co.clins.exception.ResourceNotFoundException;
import zw.co.clins.repository.TechnicianProfileRepository;
import zw.co.clins.repository.UserRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class TechnicianService {

    private final UserRepository userRepository;
    private final TechnicianProfileRepository profileRepository;

    public TechnicianService(UserRepository userRepository,
                             TechnicianProfileRepository profileRepository) {
        this.userRepository = userRepository;
        this.profileRepository = profileRepository;
    }

    @Transactional(readOnly = true)
    public List<TechnicianResponse> list() {
        return userRepository.findByRolesContaining(Role.MECHANIC).stream()
                .map(u -> TechnicianResponse.of(u, profileRepository.findByUserId(u.getId()).orElse(null)))
                .toList();
    }

    @Transactional(readOnly = true)
    public TechnicianResponse get(Long userId) {
        User u = requireMechanic(userId);
        return TechnicianResponse.of(u, profileRepository.findByUserId(userId).orElse(null));
    }

    /** Upsert the profile for a mechanic. */
    @Transactional
    public TechnicianResponse upsert(Long userId, TechnicianProfileRequest request) {
        User u = requireMechanic(userId);
        TechnicianProfile p = profileRepository.findByUserId(userId)
                .orElseGet(() -> {
                    TechnicianProfile fresh = new TechnicianProfile();
                    fresh.setUserId(userId);
                    return fresh;
                });
        p.setSpecialization(request.specialization());
        p.setSkills(request.skills());
        p.setCertifications(request.certifications());
        p.setPhone(request.phone());
        p.setHourlyRate(request.hourlyRate());
        p.setBio(request.bio());
        profileRepository.save(p);
        return TechnicianResponse.of(u, p);
    }

    private User requireMechanic(Long userId) {
        User u = userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found: " + userId));
        if (!u.getRoles().contains(Role.MECHANIC)) {
            throw new BadRequestException("User " + userId + " is not a mechanic");
        }
        return u;
    }
}
