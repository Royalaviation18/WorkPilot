package com.workpilot.workspace.domain;

import com.workpilot.common.persistence.BaseAuditEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import java.util.UUID;

/**
 * Links an identity user UUID to a {@link Workspace} with an assigned {@link WorkspaceRole}.
 */
@Entity
@Table(
        name = "workspace_members",
        schema = "workspace",
        uniqueConstraints = @UniqueConstraint(
                name = "uq_workspace_members_workspace_user",
                columnNames = {"workspace_id", "user_id"}
        )
)
public class WorkspaceMember extends BaseAuditEntity {

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "workspace_id", nullable = false, updatable = false)
    private Workspace workspace;

    @Column(name = "user_id", nullable = false, updatable = false)
    private UUID userId;

    @Enumerated(EnumType.STRING)
    @Column(name = "role", nullable = false, length = 32)
    private WorkspaceRole role;

    protected WorkspaceMember() {
    }

    public WorkspaceMember(Workspace workspace, UUID userId, WorkspaceRole role) {
        this.workspace = workspace;
        this.userId = userId;
        this.role = role;
    }

    public Workspace getWorkspace() {
        return workspace;
    }

    public UUID getUserId() {
        return userId;
    }

    public WorkspaceRole getRole() {
        return role;
    }

    public void updateRole(WorkspaceRole newRole) {
        this.role = newRole;
    }
}
