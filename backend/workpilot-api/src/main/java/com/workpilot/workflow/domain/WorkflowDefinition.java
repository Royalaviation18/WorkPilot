package com.workpilot.workflow.domain;

import com.workpilot.common.persistence.BaseAuditEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import java.util.UUID;

/**
 * Reusable workspace-scoped workflow template stored in {@code workflow.workflow_definitions}.
 */
@Entity
@Table(name = "workflow_definitions", schema = "workflow")
public class WorkflowDefinition extends BaseAuditEntity {

    @Column(name = "workspace_id", nullable = false, updatable = false)
    private UUID workspaceId;

    @Column(name = "name", nullable = false, length = 150)
    private String name;

    @Column(name = "description")
    private String description;

    @Column(name = "created_by", nullable = false, updatable = false)
    private UUID createdBy;

    @Column(name = "is_active", nullable = false)
    private boolean active = true;

    protected WorkflowDefinition() {
    }

    public WorkflowDefinition(UUID workspaceId, String name, String description, UUID createdBy) {
        this.workspaceId = workspaceId;
        this.name = name;
        this.description = description;
        this.createdBy = createdBy;
        this.active = true;
    }

    public UUID getWorkspaceId() {
        return workspaceId;
    }

    public String getName() {
        return name;
    }

    public String getDescription() {
        return description;
    }

    public UUID getCreatedBy() {
        return createdBy;
    }

    public boolean isActive() {
        return active;
    }
}
