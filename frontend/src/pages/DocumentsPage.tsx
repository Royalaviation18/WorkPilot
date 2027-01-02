import { useCallback, useEffect, useRef, useState, type DragEvent } from 'react';
import {
  AlertCircle,
  Copy,
  Download,
  Eye,
  FileText,
  RefreshCw,
  RotateCw,
  Search,
  Trash2,
  UploadCloud,
  X,
} from 'lucide-react';
import { getErrorMessage } from '../api/client';
import { ALLOWED_DOCUMENT_EXTENSIONS, documentsApi, validateDocumentFile } from '../api/documents';
import { knowledgeApi } from '../api/knowledge';
import { useAuth } from '../auth/AuthContext';
import { AccountMenu } from '../components/AccountMenu';
import { ConfirmDialog } from '../components/ConfirmDialog';
import { useToast } from '../components/ToastProvider';
import type { DocumentItem, DocumentPreviewResponse } from '../types/api';
import {
  formatBytes,
  formatDate,
  formatDateTime,
  formatFileTypeLabel,
  hasRoleAtLeast,
} from '../utils/format';
import { useWorkspaceContext } from './WorkspaceLayout';

export function DocumentsPage() {
  const { workspace } = useWorkspaceContext();
  const { user } = useAuth();
  const { notify } = useToast();

  const [documents, setDocuments] = useState<DocumentItem[]>([]);
  const [loading, setLoading] = useState(true);
  const [loadError, setLoadError] = useState<string | null>(null);
  const [searchQuery, setSearchQuery] = useState('');

  const [uploading, setUploading] = useState(false);
  const [dragActive, setDragActive] = useState(false);
  const [downloadingId, setDownloadingId] = useState<string | null>(null);
  const [reindexingId, setReindexingId] = useState<string | null>(null);
  const [previewDoc, setPreviewDoc] = useState<DocumentItem | null>(null);
  const [previewData, setPreviewData] = useState<DocumentPreviewResponse | null>(null);
  const [previewLoading, setPreviewLoading] = useState(false);
  const [previewError, setPreviewError] = useState<string | null>(null);
  const [deleteTarget, setDeleteTarget] = useState<DocumentItem | null>(null);
  const [deleting, setDeleting] = useState(false);

  const fileInputRef = useRef<HTMLInputElement | null>(null);
  const canUpload = hasRoleAtLeast(workspace.role, 'MEMBER');

  const loadDocuments = useCallback(
    async (signal?: AbortSignal) => {
      setLoading(true);
      setLoadError(null);
      try {
        const list = await documentsApi.list(workspace.id, signal);
        setDocuments(list);
      } catch (error) {
        if (error instanceof DOMException && error.name === 'AbortError') return;
        setLoadError(getErrorMessage(error));
      } finally {
        if (!signal?.aborted) {
          setLoading(false);
        }
      }
    },
    [workspace.id]
  );

  useEffect(() => {
    const controller = new AbortController();
    loadDocuments(controller.signal);
    return () => controller.abort();
  }, [loadDocuments]);

  const hasPendingIngestion = documents.some(
    (doc) => doc.status === 'UPLOADED' || doc.status === 'PROCESSING'
  );

  useEffect(() => {
    if (!hasPendingIngestion) return;
    const controller = new AbortController();
    const timer = window.setInterval(async () => {
      try {
        const fresh = await documentsApi.list(workspace.id, controller.signal);
        setDocuments(fresh);
      } catch {
        // Keep silent during background polling; user can still click Refresh manually.
      }
    }, 2500);
    return () => {
      controller.abort();
      window.clearInterval(timer);
    };
  }, [hasPendingIngestion, workspace.id]);

  const handleUploadFile = async (file: File | undefined) => {
    if (!file || uploading) return;

    const validationError = validateDocumentFile(file);
    if (validationError) {
      notify('error', validationError);
      return;
    }

    setUploading(true);
    try {
      const created = await documentsApi.upload(workspace.id, file);
      setDocuments((prev) => [created, ...prev]);
      notify('success', `Uploaded "${created.originalFilename}".`);
    } catch (error) {
      notify('error', getErrorMessage(error));
    } finally {
      setUploading(false);
      if (fileInputRef.current) {
        fileInputRef.current.value = '';
      }
    }
  };

  const handleDrop = (event: DragEvent<HTMLDivElement>) => {
    event.preventDefault();
    setDragActive(false);
    if (!canUpload) return;
    handleUploadFile(event.dataTransfer.files[0]);
  };

  const handleDownload = async (doc: DocumentItem) => {
    setDownloadingId(doc.id);
    try {
      await documentsApi.download(workspace.id, doc.id, doc.originalFilename);
    } catch (error) {
      notify('error', getErrorMessage(error));
    } finally {
      setDownloadingId(null);
    }
  };

  const handleReindex = async (doc: DocumentItem) => {
    setReindexingId(doc.id);
    try {
      const updated = await knowledgeApi.reindex(workspace.id, doc.id);
      setDocuments((prev) => prev.map((item) => (item.id === updated.id ? updated : item)));
      notify('info', `Queued "${doc.originalFilename}" for indexing.`);
    } catch (error) {
      notify('error', getErrorMessage(error));
    } finally {
      setReindexingId(null);
    }
  };

  const handleOpenPreview = async (doc: DocumentItem) => {
    setPreviewDoc(doc);
    setPreviewData(null);
    setPreviewError(null);
    setPreviewLoading(true);
    try {
      const data = await knowledgeApi.previewDocument(workspace.id, doc.id);
      setPreviewData(data);
    } catch (error) {
      setPreviewError(getErrorMessage(error));
    } finally {
      setPreviewLoading(false);
    }
  };

  const handleCopyPreviewText = async () => {
    if (!previewData || previewData.chunks.length === 0) return;
    const text = previewData.chunks.map((c) => c.content).join('\n\n');
    try {
      await navigator.clipboard.writeText(text);
      notify('success', 'Extracted document text copied to clipboard.');
    } catch {
      notify('error', 'Unable to copy to clipboard.');
    }
  };

  const handleConfirmDelete = async () => {
    if (!deleteTarget) return;
    setDeleting(true);
    try {
      await documentsApi.delete(workspace.id, deleteTarget.id);
      setDocuments((prev) => prev.filter((item) => item.id !== deleteTarget.id));
      notify('success', `Deleted "${deleteTarget.originalFilename}".`);
      setDeleteTarget(null);
    } catch (error) {
      notify('error', getErrorMessage(error));
    } finally {
      setDeleting(false);
    }
  };

  const canDeleteDocument = (doc: DocumentItem): boolean => {
    if (hasRoleAtLeast(workspace.role, 'ADMIN')) return true;
    return hasRoleAtLeast(workspace.role, 'MEMBER') && doc.uploadedBy === user?.id;
  };

  const filteredDocuments = documents.filter((doc) =>
    doc.originalFilename.toLowerCase().includes(searchQuery.trim().toLowerCase())
  );

  return (
    <>
      <div className="page-header">
        <div>
          <h1>{workspace.name} — Documents</h1>
          <p className="text-muted">
            Upload files to RustFS S3 object storage and track background knowledge indexing.
          </p>
        </div>
        <div className="page-header-actions">
          <button
            type="button"
            className="btn btn-secondary"
            onClick={() => loadDocuments()}
            disabled={loading}
          >
            <RefreshCw size={15} className={loading ? 'spin' : ''} />
            Refresh
          </button>
          <AccountMenu />
        </div>
      </div>

      {canUpload ? (
        <div
          className={`card dropzone ${dragActive ? 'dropzone-active' : ''}`}
          onDragOver={(e) => {
            e.preventDefault();
            setDragActive(true);
          }}
          onDragLeave={() => setDragActive(false)}
          onDrop={handleDrop}
        >
          <UploadCloud size={28} className="text-accent" />
          <div className="dropzone-text">
            <strong>{uploading ? 'Uploading document…' : 'Drag & drop a document here'}</strong>
            <span className="text-muted">
              Max 25 MB · Allowed: {ALLOWED_DOCUMENT_EXTENSIONS.join(', ')}
            </span>
          </div>
          <input
            ref={fileInputRef}
            type="file"
            accept={ALLOWED_DOCUMENT_EXTENSIONS.map((ext) => `.${ext}`).join(',')}
            className="sr-only"
            id="document-upload-input"
            disabled={uploading}
            onChange={(e) => handleUploadFile(e.target.files?.[0])}
          />
          <label htmlFor="document-upload-input" className="btn btn-primary">
            {uploading ? 'Uploading…' : 'Choose File'}
          </label>
        </div>
      ) : (
        <div className="alert alert-info">
          <span>You have <strong>VIEWER</strong> access in this workspace (read-only).</span>
        </div>
      )}

      <section className="card">
        <div className="card-header toolbar-header">
          <div className="header-with-count">
            <h2>Workspace Documents</h2>
            <span className="badge badge-neutral">{documents.length}</span>
          </div>
          <div className="search-box">
            <Search size={15} className="text-muted" />
            <input
              type="search"
              className="input search-input"
              placeholder="Filter by filename…"
              value={searchQuery}
              onChange={(e) => setSearchQuery(e.target.value)}
            />
          </div>
        </div>

        {loadError && (
          <div className="alert alert-error" role="alert">
            <AlertCircle size={17} />
            <span>{loadError}</span>
          </div>
        )}

        {loading ? (
          <div className="skeleton-list" aria-busy="true">
            <div className="skeleton-row" />
            <div className="skeleton-row" />
          </div>
        ) : filteredDocuments.length === 0 ? (
          <div className="empty-state">
            <FileText size={28} />
            <p>
              {documents.length === 0
                ? 'No documents uploaded in this workspace yet.'
                : 'No documents match your filter.'}
            </p>
          </div>
        ) : (
          <div className="table-wrap">
            <table className="data-table">
              <thead>
                <tr>
                  <th>Document</th>
                  <th>Status</th>
                  <th>Uploaded</th>
                  <th className="text-right">Actions</th>
                </tr>
              </thead>
              <tbody>
                {filteredDocuments.map((doc) => (
                  <tr key={doc.id}>
                    <td>
                      <div className="doc-cell">
                        <FileText size={16} className="text-muted doc-cell-icon" />
                        <div className="doc-cell-meta">
                          <span className="file-name" title={doc.originalFilename}>
                            {doc.originalFilename}
                          </span>
                          <span className="doc-cell-sub" title={doc.contentType}>
                            {formatFileTypeLabel(doc.contentType, doc.originalFilename)} ·{' '}
                            {formatBytes(doc.sizeBytes)}
                          </span>
                        </div>
                      </div>
                    </td>
                    <td>
                      <div className="status-cell">
                        <span className={`badge badge-status-${doc.status.toLowerCase()}`}>
                          {doc.status}
                        </span>
                        {doc.status === 'FAILED' && doc.errorMessage && (
                          <span className="status-error-hint" title={doc.errorMessage}>
                            {doc.errorMessage}
                          </span>
                        )}
                      </div>
                    </td>
                    <td className="text-muted nowrap-cell" title={formatDateTime(doc.createdAt)}>
                      {formatDate(doc.createdAt)}
                    </td>
                    <td className="text-right">
                      <div className="row-actions">
                        <button
                          type="button"
                          className="btn btn-secondary btn-sm"
                          onClick={() => handleOpenPreview(doc)}
                          title="Preview extracted passages"
                        >
                          <Eye size={14} />
                          Preview
                        </button>
                        {canUpload && (
                          <button
                            type="button"
                            className="btn btn-secondary btn-sm"
                            onClick={() => handleReindex(doc)}
                            disabled={reindexingId === doc.id || doc.status === 'PROCESSING'}
                            title="Extract text and re-index chunks"
                          >
                            <RotateCw size={14} className={reindexingId === doc.id ? 'spin' : ''} />
                            {doc.status === 'INDEXED' ? 'Re-index' : 'Index'}
                          </button>
                        )}
                        <button
                          type="button"
                          className="btn btn-secondary btn-sm"
                          onClick={() => handleDownload(doc)}
                          disabled={downloadingId === doc.id}
                          title="Download document"
                        >
                          <Download size={14} />
                          {downloadingId === doc.id ? 'Downloading…' : 'Download'}
                        </button>
                        {canDeleteDocument(doc) && (
                          <button
                            type="button"
                            className="btn btn-danger-ghost btn-sm"
                            onClick={() => setDeleteTarget(doc)}
                            title="Delete document"
                            aria-label={`Delete ${doc.originalFilename}`}
                          >
                            <Trash2 size={14} />
                          </button>
                        )}
                      </div>
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        )}
      </section>

      <ConfirmDialog
        open={deleteTarget !== null}
        title="Delete document?"
        description={
          deleteTarget
            ? `This permanently deletes "${deleteTarget.originalFilename}" from Postgres (including indexed chunks) and RustFS object storage.`
            : ''
        }
        confirmLabel="Delete document"
        busy={deleting}
        onConfirm={handleConfirmDelete}
        onCancel={() => setDeleteTarget(null)}
      />

      {previewDoc && (
        <div
          className="modal-backdrop"
          role="dialog"
          aria-modal="true"
          aria-labelledby="doc-preview-title"
          onClick={(e) => {
            if (e.target === e.currentTarget) setPreviewDoc(null);
          }}
        >
          <div className="card preview-modal-card">
            <div className="modal-header">
              <div className="preview-modal-title-wrap">
                <h2 id="doc-preview-title" className="file-name" title={previewDoc.originalFilename}>
                  {previewDoc.originalFilename}
                </h2>
                <span className={`badge badge-status-${(previewData?.status ?? previewDoc.status).toLowerCase()}`}>
                  {previewData?.status ?? previewDoc.status}
                </span>
              </div>
              <button
                type="button"
                className="icon-btn"
                onClick={() => setPreviewDoc(null)}
                aria-label="Close preview"
              >
                <X size={18} />
              </button>
            </div>

            <div className="preview-meta-bar">
              <span className="text-muted">
                {previewDoc.contentType} · {formatBytes(previewDoc.sizeBytes)}
                {previewData ? ` · ${previewData.chunks.length} passages` : ''}
              </span>
              <div className="row-actions">
                {previewData && previewData.chunks.length > 0 && (
                  <button
                    type="button"
                    className="btn btn-secondary btn-sm"
                    onClick={handleCopyPreviewText}
                  >
                    <Copy size={14} />
                    Copy text
                  </button>
                )}
                <button
                  type="button"
                  className="btn btn-secondary btn-sm"
                  onClick={() => handleDownload(previewDoc)}
                  disabled={downloadingId === previewDoc.id}
                >
                  <Download size={14} />
                  Download
                </button>
              </div>
            </div>

            {previewLoading ? (
              <div className="skeleton-list" aria-busy="true">
                <div className="skeleton-row" />
                <div className="skeleton-row" />
              </div>
            ) : previewError ? (
              <div className="alert alert-error" role="alert">
                <AlertCircle size={17} />
                <span>{previewError}</span>
              </div>
            ) : previewData && previewData.chunks.length === 0 ? (
              <div className="empty-state">
                <FileText size={28} />
                <p>
                  {previewData.status === 'FAILED'
                    ? previewData.errorMessage ?? 'Text extraction failed for this file.'
                    : 'No extracted passages yet. Index this document or download the original file.'}
                </p>
                {canUpload && previewData.status !== 'PROCESSING' && (
                  <button
                    type="button"
                    className="btn btn-primary btn-sm"
                    onClick={() => {
                      handleReindex(previewDoc);
                      setPreviewDoc(null);
                    }}
                  >
                    <RotateCw size={14} />
                    Index now
                  </button>
                )}
              </div>
            ) : (
              <div className="preview-chunks-scroll">
                {previewData?.chunks.map((chunk) => (
                  <div key={chunk.id} className="preview-chunk-item">
                    <div className="preview-chunk-head">
                      <span className="badge badge-neutral">Passage {chunk.chunkIndex + 1}</span>
                      <span className="text-muted">~{chunk.tokenEstimate} tokens</span>
                    </div>
                    <p className="preview-chunk-body">{chunk.content}</p>
                  </div>
                ))}
              </div>
            )}
          </div>
        </div>
      )}
    </>
  );
}
