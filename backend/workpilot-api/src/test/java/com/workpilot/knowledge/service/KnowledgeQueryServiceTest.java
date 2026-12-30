package com.workpilot.knowledge.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.workpilot.common.exception.ApiException;
import com.workpilot.document.domain.DocumentStatus;
import com.workpilot.document.repository.DocumentRepository;
import com.workpilot.knowledge.ai.AnswerSynthesisClient;
import com.workpilot.knowledge.ai.EmbeddingClient;
import com.workpilot.knowledge.api.dto.KnowledgeAskResponse;
import com.workpilot.knowledge.api.dto.KnowledgeSearchResponse;
import com.workpilot.knowledge.api.dto.KnowledgeStatsResponse;
import com.workpilot.knowledge.config.KnowledgeProperties;
import com.workpilot.knowledge.repository.KnowledgeChunkStore;
import com.workpilot.knowledge.repository.KnowledgeSearchHit;
import com.workpilot.workspace.domain.WorkspaceRole;
import com.workpilot.workspace.service.WorkspaceAccessService;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class KnowledgeQueryServiceTest {

    @Mock
    private WorkspaceAccessService workspaceAccessService;

    @Mock
    private DocumentRepository documentRepository;

    @Mock
    private KnowledgeChunkStore chunkStore;

    @Mock
    private EmbeddingClient embeddingClient;

    @Mock
    private AnswerSynthesisClient answerSynthesisClient;

    private KnowledgeQueryService service;

    @BeforeEach
    void setUp() {
        service = new KnowledgeQueryService(
                workspaceAccessService,
                documentRepository,
                chunkStore,
                embeddingClient,
                answerSynthesisClient,
                new KnowledgeProperties(900, 150, 8, null, null)
        );
    }

    @Test
    void searchUsesFullTextWhenEmbeddingsAreDisabled() {
        UUID workspaceId = UUID.randomUUID();
        UUID userId = UUID.randomUUID();
        KnowledgeSearchHit hit = new KnowledgeSearchHit(
                UUID.randomUUID(),
                UUID.randomUUID(),
                "resume.pdf",
                0,
                "Built Spring Boot microservices with Kafka.",
                "Built **Spring** **Boot** microservices with Kafka.",
                0.85,
                "FULL_TEXT"
        );

        when(embeddingClient.isEnabled()).thenReturn(false);
        when(chunkStore.searchFullText(workspaceId, "Spring Boot", 8)).thenReturn(List.of(hit));

        KnowledgeSearchResponse response = service.search(workspaceId, userId, "  Spring Boot  ", null);

        verify(workspaceAccessService).requireAccess(workspaceId, userId, WorkspaceRole.VIEWER);
        assertThat(response.searchMode()).isEqualTo("FULL_TEXT");
        assertThat(response.totalHits()).isEqualTo(1);
        assertThat(response.hits().get(0).documentFilename()).isEqualTo("resume.pdf");
    }

    @Test
    void searchUsesHybridVectorRetrievalWhenEmbeddingsEnabled() {
        UUID workspaceId = UUID.randomUUID();
        UUID userId = UUID.randomUUID();
        float[] vec = new float[]{0.1f, 0.2f};
        KnowledgeSearchHit hit = new KnowledgeSearchHit(
                UUID.randomUUID(),
                UUID.randomUUID(),
                "hld.md",
                1,
                "pgvector cosine similarity search",
                "pgvector cosine similarity search",
                0.92,
                "HYBRID"
        );

        when(embeddingClient.isEnabled()).thenReturn(true);
        when(embeddingClient.embed("semantic search")).thenReturn(vec);
        when(chunkStore.searchHybrid(workspaceId, "semantic search", vec, 5)).thenReturn(List.of(hit));

        KnowledgeSearchResponse response = service.search(workspaceId, userId, "semantic search", 5);

        assertThat(response.searchMode()).isEqualTo("HYBRID_PGVECTOR");
        assertThat(response.totalHits()).isEqualTo(1);
    }

    @Test
    void askDelegatesSynthesisAndReturnsCitations() {
        UUID workspaceId = UUID.randomUUID();
        UUID userId = UUID.randomUUID();
        KnowledgeSearchHit hit = new KnowledgeSearchHit(
                UUID.randomUUID(),
                UUID.randomUUID(),
                "notes.md",
                0,
                "RustFS runs on port 9000.",
                "RustFS runs on port 9000.",
                0.75,
                "FULL_TEXT"
        );

        when(embeddingClient.isEnabled()).thenReturn(false);
        when(chunkStore.searchFullText(workspaceId, "Where does RustFS run?", 8)).thenReturn(List.of(hit));
        when(answerSynthesisClient.isEnabled()).thenReturn(false);
        when(answerSynthesisClient.providerName()).thenReturn("none");
        when(answerSynthesisClient.synthesize("Where does RustFS run?", List.of(hit)))
                .thenReturn("Top matching excerpt from notes.md");

        KnowledgeAskResponse response = service.ask(workspaceId, userId, "Where does RustFS run?", null);

        assertThat(response.aiGenerated()).isFalse();
        assertThat(response.chatProvider()).isEqualTo("none");
        assertThat(response.answer()).contains("notes.md");
        assertThat(response.citations()).hasSize(1);
    }

    @Test
    void rejectsTooShortQuery() {
        assertThatThrownBy(() -> service.search(UUID.randomUUID(), UUID.randomUUID(), "a", null))
                .isInstanceOf(ApiException.class)
                .hasMessageContaining("at least 2 characters");
    }

    @Test
    void getStatsAggregatesDocumentAndChunkCounts() {
        UUID workspaceId = UUID.randomUUID();
        UUID userId = UUID.randomUUID();

        when(documentRepository.countByWorkspaceId(workspaceId)).thenReturn(4L);
        when(documentRepository.countByWorkspaceIdAndStatus(workspaceId, DocumentStatus.INDEXED)).thenReturn(3L);
        when(documentRepository.countByWorkspaceIdAndStatus(workspaceId, DocumentStatus.PROCESSING)).thenReturn(1L);
        when(documentRepository.countByWorkspaceIdAndStatus(workspaceId, DocumentStatus.FAILED)).thenReturn(0L);
        when(chunkStore.countChunksByWorkspace(workspaceId)).thenReturn(28L);
        when(chunkStore.countEmbeddedChunksByWorkspace(workspaceId)).thenReturn(0L);
        when(embeddingClient.providerName()).thenReturn("none");
        when(answerSynthesisClient.providerName()).thenReturn("none");

        KnowledgeStatsResponse stats = service.getStats(workspaceId, userId);

        verify(workspaceAccessService).requireAccess(workspaceId, userId, WorkspaceRole.VIEWER);
        assertThat(stats.totalDocuments()).isEqualTo(4L);
        assertThat(stats.indexedDocuments()).isEqualTo(3L);
        assertThat(stats.totalChunks()).isEqualTo(28L);
    }
}
