package com.workpilot.workflow.repository;

import com.workpilot.workflow.domain.WorkflowRunStep;
import java.util.Collection;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

/**
 * Persistence operations for {@link WorkflowRunStep}.
 */
public interface WorkflowRunStepRepository extends JpaRepository<WorkflowRunStep, UUID> {

    List<WorkflowRunStep> findAllByRunIdOrderByStepOrderAsc(UUID runId);

    List<WorkflowRunStep> findAllByRunIdInOrderByStepOrderAsc(Collection<UUID> runIds);
}
