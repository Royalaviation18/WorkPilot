package com.workpilot.workspace.repository;

import com.workpilot.workspace.domain.WorkspaceMember;
import com.workpilot.workspace.domain.WorkspaceRole;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/**
 * Persistence operations for {@link WorkspaceMember}.
 */
public interface WorkspaceMemberRepository extends JpaRepository<WorkspaceMember, UUID> {

    @Query("""
            SELECT m
            FROM WorkspaceMember m
            JOIN FETCH m.workspace
            WHERE m.workspace.id = :workspaceId AND m.userId = :userId
            """)
    Optional<WorkspaceMember> findByWorkspaceIdAndUserId(
            @Param("workspaceId") UUID workspaceId,
            @Param("userId") UUID userId
    );

    @Query("""
            SELECT m
            FROM WorkspaceMember m
            JOIN FETCH m.workspace
            WHERE m.userId = :userId
            ORDER BY m.createdAt ASC
            """)
    List<WorkspaceMember> findAllByUserIdWithWorkspace(@Param("userId") UUID userId);

    List<WorkspaceMember> findAllByWorkspaceIdOrderByCreatedAtAsc(UUID workspaceId);

    long countByWorkspaceIdAndRole(UUID workspaceId, WorkspaceRole role);
}
