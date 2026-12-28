package com.workpilot.document.api;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.workpilot.common.config.SecurityConfig;
import com.workpilot.document.api.dto.DocumentResponse;
import com.workpilot.document.domain.DocumentStatus;
import com.workpilot.document.service.DocumentService;
import com.workpilot.document.service.DocumentService.DownloadedDocument;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(DocumentController.class)
@Import(SecurityConfig.class)
class DocumentControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private DocumentService documentService;

    @MockitoBean
    private JwtDecoder jwtDecoder;

    @Test
    void documentsEndpointRequiresAuthentication() throws Exception {
        mockMvc.perform(get("/api/v1/workspaces/{workspaceId}/documents", UUID.randomUUID()))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void uploadListDownloadAndDeleteWorkForAuthenticatedUser() throws Exception {
        UUID userId = UUID.randomUUID();
        UUID workspaceId = UUID.randomUUID();
        UUID documentId = UUID.randomUUID();
        byte[] content = "hello workpilot".getBytes(StandardCharsets.UTF_8);

        DocumentResponse response = new DocumentResponse(
                documentId,
                workspaceId,
                userId,
                "notes.txt",
                "text/plain",
                content.length,
                "b".repeat(64),
                DocumentStatus.UPLOADED,
                null,
                Instant.now(),
                Instant.now()
        );

        when(documentService.upload(eq(workspaceId), eq(userId), any())).thenReturn(response);
        when(documentService.listDocuments(workspaceId, userId)).thenReturn(List.of(response));
        when(documentService.downloadDocument(workspaceId, documentId, userId))
                .thenReturn(new DownloadedDocument("notes.txt", "text/plain", content));

        MockMultipartFile file = new MockMultipartFile("file", "notes.txt", "text/plain", content);

        mockMvc.perform(multipart("/api/v1/workspaces/{workspaceId}/documents", workspaceId)
                        .file(file)
                        .with(jwt().jwt(builder -> builder.subject(userId.toString()))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(documentId.toString()))
                .andExpect(jsonPath("$.originalFilename").value("notes.txt"))
                .andExpect(jsonPath("$.status").value("UPLOADED"));

        mockMvc.perform(get("/api/v1/workspaces/{workspaceId}/documents", workspaceId)
                        .with(jwt().jwt(builder -> builder.subject(userId.toString()))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value(documentId.toString()));

        mockMvc.perform(get("/api/v1/workspaces/{workspaceId}/documents/{documentId}/download", workspaceId, documentId)
                        .with(jwt().jwt(builder -> builder.subject(userId.toString()))))
                .andExpect(status().isOk())
                .andExpect(header().string("Content-Disposition", "attachment; filename=\"notes.txt\""))
                .andExpect(content().bytes(content));

        mockMvc.perform(delete("/api/v1/workspaces/{workspaceId}/documents/{documentId}", workspaceId, documentId)
                        .with(jwt().jwt(builder -> builder.subject(userId.toString()))))
                .andExpect(status().isNoContent());

        verify(documentService).deleteDocument(workspaceId, documentId, userId);
    }
}
