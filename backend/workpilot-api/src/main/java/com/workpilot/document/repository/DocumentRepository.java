package com.workpilot.document.repository;

import com.workpilot.document.domain.Document;
import com.workpilot.document.domain.DocumentStatus;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

/**
 * Persistence operations for {@link Document}.
 */
public interface DocumentRepository extends JpaRepository<Document, UUID> {

    List<Document> findAllByWorkspaceIdOrderByCreatedAtDesc(UUID workspaceId);

    Optional<Document> findByIdAndWorkspaceId(UUID id, UUID workspaceId);

    long countByWorkspaceId(UUID workspaceId);

    long countByWorkspaceIdAndStatus(UUID workspaceId, DocumentStatus status);
}
