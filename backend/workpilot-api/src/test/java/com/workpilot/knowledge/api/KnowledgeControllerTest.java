package com.workpilot.knowledge.api;

import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.workpilot.common.config.SecurityConfig;
import com.workpilot.document.api.dto.DocumentResponse;
import com.workpilot.document.domain.DocumentStatus;
import com.workpilot.knowledge.api.dto.DocumentPreviewResponse;
import com.workpilot.knowledge.api.dto.DocumentPreviewResponse.ChunkPreview;
import com.workpilot.knowledge.api.dto.KnowledgeAskResponse;
import com.workpilot.knowledge.api.dto.KnowledgeSearchResponse;
import com.workpilot.knowledge.api.dto.KnowledgeStatsResponse;
import com.workpilot.knowledge.repository.KnowledgeSearchHit;
import com.workpilot.knowledge.service.KnowledgeIngestionService;
import com.workpilot.knowledge.service.KnowledgeQueryService;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(KnowledgeController.class)
@Import(SecurityConfig.class)
class KnowledgeControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private KnowledgeQueryService queryService;

    @MockitoBean
    private KnowledgeIngestionService ingestionService;

    @MockitoBean
    private JwtDecoder jwtDecoder;

    @Test
    void knowledgeEndpointsRequireAuthentication() throws Exception {
        mockMvc.perform(get("/api/v1/workspaces/{workspaceId}/knowledge/stats", UUID.randomUUID()))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void searchAskStatsAndReindexWorkForAuthenticatedUser() throws Exception {
        UUID userId = UUID.randomUUID();
        UUID workspaceId = UUID.randomUUID();
        UUID documentId = UUID.randomUUID();
        UUID chunkId = UUID.randomUUID();

        KnowledgeSearchHit hit = new KnowledgeSearchHit(
                chunkId,
                documentId,
                "resume.pdf",
                0,
                "Java 21 and Spring Boot backend systems.",
                "**Java** 21 and **Spring** **Boot** backend systems.",
                0.9,
                "FULL_TEXT"
        );

        when(queryService.search(workspaceId, userId, "Java", 5))
                .thenReturn(new KnowledgeSearchResponse("Java", "FULL_TEXT", 1, List.of(hit)));

        when(queryService.ask(workspaceId, userId, "What stack?", null))
                .thenReturn(new KnowledgeAskResponse(
                        "What stack?",
                        "Top matching excerpt from resume.pdf",
                        false,
                        "none",
                        "FULL_TEXT",
                        List.of(hit)
                ));

        when(queryService.getStats(workspaceId, userId))
                .thenReturn(new KnowledgeStatsResponse(2, 2, 0, 0, 12, 0, "none", "none"));

        when(queryService.getDocumentPreview(workspaceId, documentId, userId))
                .thenReturn(new DocumentPreviewResponse(
                        documentId,
                        "resume.pdf",
                        "application/pdf",
                        1024L,
                        DocumentStatus.INDEXED,
                        null,
                        List.of(new ChunkPreview(chunkId, 0, "Java 21 and Spring Boot.", 6))
                ));

        when(ingestionService.triggerReindex(workspaceId, documentId, userId))
                .thenReturn(new DocumentResponse(
                        documentId,
                        workspaceId,
                        userId,
                        "resume.pdf",
                        "application/pdf",
                        1024L,
                        "a".repeat(64),
                        DocumentStatus.PROCESSING,
                        null,
                        Instant.now(),
                        Instant.now()
                ));

        mockMvc.perform(get("/api/v1/workspaces/{workspaceId}/knowledge/search", workspaceId)
                        .param("q", "Java")
                        .param("limit", "5")
                        .with(jwt().jwt(builder -> builder.subject(userId.toString()))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalHits").value(1))
                .andExpect(jsonPath("$.hits[0].documentFilename").value("resume.pdf"));

        mockMvc.perform(post("/api/v1/workspaces/{workspaceId}/knowledge/ask", workspaceId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"question\":\"What stack?\"}")
                        .with(jwt().jwt(builder -> builder.subject(userId.toString()))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.aiGenerated").value(false))
                .andExpect(jsonPath("$.citations[0].chunkId").value(chunkId.toString()));

        mockMvc.perform(get("/api/v1/workspaces/{workspaceId}/knowledge/stats", workspaceId)
                        .with(jwt().jwt(builder -> builder.subject(userId.toString()))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalChunks").value(12));

        mockMvc.perform(get("/api/v1/workspaces/{workspaceId}/knowledge/documents/{documentId}/preview",
                        workspaceId, documentId)
                        .with(jwt().jwt(builder -> builder.subject(userId.toString()))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.originalFilename").value("resume.pdf"))
                .andExpect(jsonPath("$.chunks[0].content").value("Java 21 and Spring Boot."));

        mockMvc.perform(post("/api/v1/workspaces/{workspaceId}/knowledge/documents/{documentId}/reindex",
                        workspaceId, documentId)
                        .with(jwt().jwt(builder -> builder.subject(userId.toString()))))
                .andExpect(status().isAccepted())
                .andExpect(jsonPath("$.status").value("PROCESSING"));
    }
}
