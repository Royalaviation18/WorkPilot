package com.workpilot.knowledge.api;

import com.workpilot.document.api.dto.DocumentResponse;
import com.workpilot.knowledge.api.dto.DocumentPreviewResponse;
import com.workpilot.knowledge.api.dto.KnowledgeAskRequest;
import com.workpilot.knowledge.api.dto.KnowledgeAskResponse;
import com.workpilot.knowledge.api.dto.KnowledgeSearchResponse;
import com.workpilot.knowledge.api.dto.KnowledgeStatsResponse;
import com.workpilot.knowledge.service.KnowledgeIngestionService;
import com.workpilot.knowledge.service.KnowledgeQueryService;
import jakarta.validation.Valid;
import java.util.UUID;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * Workspace-scoped endpoints for knowledge search, RAG Q&amp;A, stats, and document re-indexing.
 */
@RestController
@RequestMapping("/api/v1/workspaces/{workspaceId}/knowledge")
public class KnowledgeController {

    private final KnowledgeQueryService queryService;
    private final KnowledgeIngestionService ingestionService;

    public KnowledgeController(
            KnowledgeQueryService queryService,
            KnowledgeIngestionService ingestionService
    ) {
        this.queryService = queryService;
        this.ingestionService = ingestionService;
    }

    @GetMapping("/search")
    public ResponseEntity<KnowledgeSearchResponse> search(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable UUID workspaceId,
            @RequestParam("q") String query,
            @RequestParam(value = "limit", required = false) Integer limit
    ) {
        UUID userId = UUID.fromString(jwt.getSubject());
        return ResponseEntity.ok(queryService.search(workspaceId, userId, query, limit));
    }

    @PostMapping("/ask")
    public ResponseEntity<KnowledgeAskResponse> ask(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable UUID workspaceId,
            @Valid @RequestBody KnowledgeAskRequest request
    ) {
        UUID userId = UUID.fromString(jwt.getSubject());
        return ResponseEntity.ok(queryService.ask(workspaceId, userId, request.question(), request.limit()));
    }

    @GetMapping("/stats")
    public ResponseEntity<KnowledgeStatsResponse> stats(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable UUID workspaceId
    ) {
        UUID userId = UUID.fromString(jwt.getSubject());
        return ResponseEntity.ok(queryService.getStats(workspaceId, userId));
    }

    @GetMapping("/documents/{documentId}/preview")
    public ResponseEntity<DocumentPreviewResponse> previewDocument(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable UUID workspaceId,
            @PathVariable UUID documentId
    ) {
        UUID userId = UUID.fromString(jwt.getSubject());
        return ResponseEntity.ok(queryService.getDocumentPreview(workspaceId, documentId, userId));
    }

    @PostMapping("/documents/{documentId}/reindex")
    public ResponseEntity<DocumentResponse> reindex(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable UUID workspaceId,
            @PathVariable UUID documentId
    ) {
        UUID userId = UUID.fromString(jwt.getSubject());
        return ResponseEntity.accepted().body(ingestionService.triggerReindex(workspaceId, documentId, userId));
    }
}
