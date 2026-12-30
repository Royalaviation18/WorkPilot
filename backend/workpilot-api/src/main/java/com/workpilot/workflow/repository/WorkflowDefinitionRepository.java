package com.workpilot.workflow.repository;

import com.workpilot.workflow.domain.WorkflowDefinition;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

/**
 * Persistence operations for {@link WorkflowDefinition}.
 */
public interface WorkflowDefinitionRepository extends JpaRepository<WorkflowDefinition, UUID> {

    List<WorkflowDefinition> findAllByWorkspaceIdOrderByCreatedAtDesc(UUID workspaceId);

    Optional<WorkflowDefinition> findByIdAndWorkspaceId(UUID id, UUID workspaceId);

    boolean existsByWorkspaceIdAndNameIgnoreCase(UUID workspaceId, String name);
}
