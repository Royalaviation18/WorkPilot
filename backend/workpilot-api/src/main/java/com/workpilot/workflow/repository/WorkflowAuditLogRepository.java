package com.workpilot.workflow.repository;

import com.workpilot.workflow.domain.WorkflowAuditLog;
import java.util.Collection;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

/**
 * Persistence operations for {@link WorkflowAuditLog}.
 */
public interface WorkflowAuditLogRepository extends JpaRepository<WorkflowAuditLog, UUID> {

    List<WorkflowAuditLog> findAllByRunIdOrderByCreatedAtAsc(UUID runId);

    List<WorkflowAuditLog> findAllByRunIdInOrderByCreatedAtAsc(Collection<UUID> runIds);
}
