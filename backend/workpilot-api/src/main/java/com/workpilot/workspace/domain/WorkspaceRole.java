package com.workpilot.workspace.domain;

/**
 * Role hierarchy within a WorkPilot workspace.
 */
public enum WorkspaceRole {
    VIEWER(1),
    MEMBER(2),
    ADMIN(3),
    OWNER(4);

    private final int level;

    WorkspaceRole(int level) {
        this.level = level;
    }

    public boolean hasAtLeast(WorkspaceRole required) {
        return this.level >= required.level;
    }
}
