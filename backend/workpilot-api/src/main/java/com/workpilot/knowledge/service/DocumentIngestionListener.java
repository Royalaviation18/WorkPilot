package com.workpilot.knowledge.service;

import com.workpilot.events.DocumentUploadedEvent;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

/**
 * Listens for committed document uploads and kicks off asynchronous text extraction and indexing.
 */
@Component
public class DocumentIngestionListener {

    private final KnowledgeIngestionService ingestionService;

    public DocumentIngestionListener(KnowledgeIngestionService ingestionService) {
        this.ingestionService = ingestionService;
    }

    @Async("ingestionTaskExecutor")
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void onDocumentUploaded(DocumentUploadedEvent event) {
        ingestionService.ingestDocument(event.metadata().workspaceId(), event.documentId());
    }
}
