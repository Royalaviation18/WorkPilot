package com.workpilot.workflow.repository;

import com.workpilot.workflow.domain.WorkflowRun;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

/**
 * Persistence operations for {@link WorkflowRun}.
 */
public interface WorkflowRunRepository extends JpaRepository<WorkflowRun, UUID> {

    List<WorkflowRun> findAllByWorkspaceIdOrderByCreatedAtDesc(UUID workspaceId);

    Optional<WorkflowRun> findByIdAndWorkspaceId(UUID id, UUID workspaceId);
}
