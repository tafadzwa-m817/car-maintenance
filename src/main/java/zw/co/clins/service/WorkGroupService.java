package zw.co.clins.service;

import zw.co.clins.dto.WorkGroupRequest;
import zw.co.clins.entity.WorkGroup;
import zw.co.clins.exception.BadRequestException;
import zw.co.clins.exception.ResourceNotFoundException;
import zw.co.clins.repository.WorkGroupRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.HashSet;
import java.util.List;

@Service
public class WorkGroupService {

    private final WorkGroupRepository groupRepository;

    public WorkGroupService(WorkGroupRepository groupRepository) {
        this.groupRepository = groupRepository;
    }

    @Transactional(readOnly = true)
    public List<WorkGroup> list() {
        return groupRepository.findAll();
    }

    @Transactional(readOnly = true)
    public WorkGroup get(Long id) {
        return find(id);
    }

    @Transactional
    public WorkGroup create(WorkGroupRequest request) {
        if (groupRepository.existsByName(request.name())) {
            throw new BadRequestException("Group already exists: " + request.name());
        }
        WorkGroup g = new WorkGroup();
        apply(request, g);
        return groupRepository.save(g);
    }

    @Transactional
    public WorkGroup update(Long id, WorkGroupRequest request) {
        WorkGroup g = find(id);
        apply(request, g);
        return groupRepository.save(g);
    }

    @Transactional
    public WorkGroup addMember(Long id, Long userId) {
        WorkGroup g = find(id);
        g.getMemberUserIds().add(userId);
        return groupRepository.save(g);
    }

    @Transactional
    public WorkGroup removeMember(Long id, Long userId) {
        WorkGroup g = find(id);
        g.getMemberUserIds().remove(userId);
        return groupRepository.save(g);
    }

    @Transactional
    public void delete(Long id) {
        groupRepository.delete(find(id));
    }

    private WorkGroup find(Long id) {
        return groupRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Group not found: " + id));
    }

    private void apply(WorkGroupRequest r, WorkGroup g) {
        g.setName(r.name());
        g.setDescription(r.description());
        g.setLeaderUserId(r.leaderUserId());
        g.setMemberUserIds(r.memberUserIds() != null ? new HashSet<>(r.memberUserIds()) : new HashSet<>());
    }
}
