package com.workpilot.workflow.repository;

import com.workpilot.workflow.domain.WorkflowDefinitionStep;
import java.util.Collection;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

/**
 * Persistence operations for {@link WorkflowDefinitionStep}.
 */
public interface WorkflowDefinitionStepRepository extends JpaRepository<WorkflowDefinitionStep, UUID> {

    List<WorkflowDefinitionStep> findAllByWorkflowIdOrderByStepOrderAsc(UUID workflowId);

    List<WorkflowDefinitionStep> findAllByWorkflowIdInOrderByStepOrderAsc(Collection<UUID> workflowIds);
}
