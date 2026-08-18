package zw.co.clins.service;

import zw.co.clins.dto.BranchRequest;
import zw.co.clins.dto.BranchResponse;
import zw.co.clins.entity.Branch;
import zw.co.clins.entity.JobStatus;
import zw.co.clins.entity.User;
import zw.co.clins.exception.BadRequestException;
import zw.co.clins.exception.ResourceNotFoundException;
import zw.co.clins.repository.BranchRepository;
import zw.co.clins.repository.MaintenanceJobRepository;
import zw.co.clins.repository.UserRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class BranchService {

    private final BranchRepository branchRepository;
    private final UserRepository userRepository;
    private final MaintenanceJobRepository jobRepository;
    private final AuditService auditService;

    public BranchService(BranchRepository branchRepository,
                         UserRepository userRepository,
                         MaintenanceJobRepository jobRepository,
                         AuditService auditService) {
        this.branchRepository = branchRepository;
        this.userRepository = userRepository;
        this.jobRepository = jobRepository;
        this.auditService = auditService;
    }

    @Transactional(readOnly = true)
    public List<BranchResponse> list(boolean activeOnly) {
        List<Branch> branches = activeOnly
                ? branchRepository.findByActiveTrueOrderByNameAsc()
                : branchRepository.findAll();
        return branches.stream().map(this::withCounts).toList();
    }

    @Transactional(readOnly = true)
    public BranchResponse get(Long id) {
        return withCounts(find(id));
    }

    @Transactional
    public BranchResponse create(BranchRequest request) {
        if (branchRepository.existsByName(request.name())) {
            throw new BadRequestException("A branch named '" + request.name() + "' already exists");
        }
        Branch b = new Branch();
        apply(request, b);
        Branch saved = branchRepository.save(b);
        auditService.record("BRANCH_CREATED", "Branch", saved.getId(), saved.getName());
        return withCounts(saved);
    }

    @Transactional
    public BranchResponse update(Long id, BranchRequest request) {
        Branch b = find(id);
        if (!b.getName().equals(request.name()) && branchRepository.existsByName(request.name())) {
            throw new BadRequestException("A branch named '" + request.name() + "' already exists");
        }
        apply(request, b);
        Branch saved = branchRepository.save(b);
        auditService.record("BRANCH_UPDATED", "Branch", saved.getId(), saved.getName());
        return withCounts(saved);
    }

    /** Sets or clears a user's home branch. */
    @Transactional
    public void assignUser(Long branchId, Long userId) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found: " + userId));

        if (branchId != null) {
            find(branchId);
        }
        Long previous = user.getBranchId();
        user.setBranchId(branchId);
        userRepository.save(user);

        auditService.record("USER_BRANCH_CHANGED", "User", userId, previous + " -> " + branchId);
    }

    /**
     * A branch can only be removed once nothing points at it, so history never ends
     * up referencing a site that no longer exists.
     */
    @Transactional
    public void delete(Long id) {
        Branch b = find(id);

        long staff = userRepository.findAll().stream()
                .filter(u -> id.equals(u.getBranchId())).count();
        if (staff > 0) {
            throw new BadRequestException(staff + " user(s) are still assigned to this branch");
        }

        long jobs = jobRepository.findAll().stream()
                .filter(j -> id.equals(j.getBranchId())).count();
        if (jobs > 0) {
            throw new BadRequestException(jobs + " work order(s) still belong to this branch; "
                    + "deactivate it instead of deleting it");
        }

        branchRepository.delete(b);
        auditService.record("BRANCH_DELETED", "Branch", id, b.getName());
    }

    private BranchResponse withCounts(Branch b) {
        long staff = userRepository.findAll().stream()
                .filter(u -> b.getId().equals(u.getBranchId())).count();
        long open = jobRepository.findAll().stream()
                .filter(j -> b.getId().equals(j.getBranchId()))
                .filter(j -> j.getStatus() != JobStatus.COMPLETED && j.getStatus() != JobStatus.CANCELLED)
                .count();
        return BranchResponse.from(b, staff, open);
    }

    private void apply(BranchRequest r, Branch b) {
        b.setName(r.name());
        b.setCode(r.code());
        b.setAddress(r.address());
        b.setPhone(r.phone());
        b.setEmail(r.email());
        b.setManagerUserId(r.managerUserId());
        if (r.active() != null) {
            b.setActive(r.active());
        }
    }

    private Branch find(Long id) {
        return branchRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Branch not found: " + id));
    }
}
