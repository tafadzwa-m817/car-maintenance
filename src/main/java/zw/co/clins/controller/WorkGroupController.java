package zw.co.clins.controller;

import zw.co.clins.dto.WorkGroupRequest;
import zw.co.clins.entity.WorkGroup;
import zw.co.clins.service.WorkGroupService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/groups")
@PreAuthorize("hasAnyRole('ADMIN', 'MANAGER')")
public class WorkGroupController {

    private final WorkGroupService groupService;

    public WorkGroupController(WorkGroupService groupService) {
        this.groupService = groupService;
    }

    @GetMapping
    public List<WorkGroup> list() {
        return groupService.list();
    }

    @GetMapping("/{id}")
    public WorkGroup get(@PathVariable Long id) {
        return groupService.get(id);
    }

    @PostMapping
    public ResponseEntity<WorkGroup> create(@Valid @RequestBody WorkGroupRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(groupService.create(request));
    }

    @PutMapping("/{id}")
    public WorkGroup update(@PathVariable Long id, @Valid @RequestBody WorkGroupRequest request) {
        return groupService.update(id, request);
    }

    @PutMapping("/{id}/members/{userId}")
    public WorkGroup addMember(@PathVariable Long id, @PathVariable Long userId) {
        return groupService.addMember(id, userId);
    }

    @DeleteMapping("/{id}/members/{userId}")
    public WorkGroup removeMember(@PathVariable Long id, @PathVariable Long userId) {
        return groupService.removeMember(id, userId);
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable Long id) {
        groupService.delete(id);
        return ResponseEntity.noContent().build();
    }
}
