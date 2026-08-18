package zw.co.clins.service;

import zw.co.clins.dto.MobileTask;
import zw.co.clins.entity.JobStatus;
import zw.co.clins.entity.MaintenanceJob;
import zw.co.clins.repository.MaintenanceJobRepository;
import zw.co.clins.security.SecurityUtils;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;

/**
 * Technician-facing feed for the mobile app. Read models here are deliberately
 * compact so a phone on a poor connection transfers as little as possible.
 */
@Service
public class MobileWorkflowService {

    private final MaintenanceJobRepository jobRepository;

    public MobileWorkflowService(MaintenanceJobRepository jobRepository) {
        this.jobRepository = jobRepository;
    }

    /** Open work orders assigned to the calling technician (newest first). */
    @Transactional(readOnly = true)
    public List<MobileTask> myTasks() {
        return jobRepository.findByMechanicId(SecurityUtils.currentUserId()).stream()
                .filter(j -> j.getStatus() != JobStatus.COMPLETED
                        && j.getStatus() != JobStatus.CANCELLED)
                .map(MobileTask::from)
                .toList();
    }

    /** Quick counts for the mobile home badge. */
    @Transactional(readOnly = true)
    public Map<String, Long> summary() {
        List<MaintenanceJob> mine = jobRepository.findByMechanicId(SecurityUtils.currentUserId());
        long open = mine.stream().filter(j -> j.getStatus() == JobStatus.ASSIGNED).count();
        long inProgress = mine.stream().filter(j -> j.getStatus() == JobStatus.IN_PROGRESS).count();
        long completed = mine.stream().filter(j -> j.getStatus() == JobStatus.COMPLETED).count();
        return Map.of("assigned", open, "inProgress", inProgress, "completed", completed);
    }
}
