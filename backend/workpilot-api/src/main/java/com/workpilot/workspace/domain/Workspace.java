package com.workpilot.workspace.domain;

import com.workpilot.common.persistence.BaseAuditEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import java.util.UUID;

/**
 * Multi-tenant workspace container stored in {@code workspace.workspaces}.
 */
@Entity
@Table(name = "workspaces", schema = "workspace")
public class Workspace extends BaseAuditEntity {

    @Column(name = "name", nullable = false, length = 120)
    private String name;

    @Column(name = "slug", nullable = false, unique = true, length = 80)
    private String slug;

    @Column(name = "created_by", nullable = false, updatable = false)
    private UUID createdBy;

    protected Workspace() {
    }

    public Workspace(String name, String slug, UUID createdBy) {
        this.name = name;
        this.slug = slug;
        this.createdBy = createdBy;
    }

    public String getName() {
        return name;
    }

    public String getSlug() {
        return slug;
    }

    public UUID getCreatedBy() {
        return createdBy;
    }
}
