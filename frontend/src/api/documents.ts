import type { DocumentItem } from '../types/api';
import { apiClient } from './client';

export const MAX_DOCUMENT_SIZE_BYTES = 25 * 1024 * 1024;
export const ALLOWED_DOCUMENT_EXTENSIONS = [
  'pdf',
  'txt',
  'md',
  'markdown',
  'csv',
  'json',
  'doc',
  'docx',
] as const;

export function validateDocumentFile(file: File): string | null {
  if (file.size === 0) {
    return 'File is empty. Please choose a non-empty document.';
  }
  if (file.size > MAX_DOCUMENT_SIZE_BYTES) {
    return 'File exceeds the 25 MB upload limit.';
  }
  const dotIndex = file.name.lastIndexOf('.');
  const ext = dotIndex >= 0 ? file.name.slice(dotIndex + 1).toLowerCase() : '';
  if (!ALLOWED_DOCUMENT_EXTENSIONS.includes(ext as (typeof ALLOWED_DOCUMENT_EXTENSIONS)[number])) {
    return `Unsupported file type ".${ext || 'unknown'}". Allowed: ${ALLOWED_DOCUMENT_EXTENSIONS.join(', ')}.`;
  }
  return null;
}

export const documentsApi = {
  list(workspaceId: string, signal?: AbortSignal): Promise<DocumentItem[]> {
    return apiClient.requestJson<DocumentItem[]>(
      `/api/v1/workspaces/${workspaceId}/documents`,
      { method: 'GET', signal }
    );
  },

  upload(workspaceId: string, file: File, signal?: AbortSignal): Promise<DocumentItem> {
    const formData = new FormData();
    formData.append('file', file);
    return apiClient.requestJson<DocumentItem>(
      `/api/v1/workspaces/${workspaceId}/documents`,
      { method: 'POST', body: formData, signal }
    );
  },

  async download(workspaceId: string, documentId: string, fallbackFilename: string): Promise<void> {
    const { blob, filename } = await apiClient.downloadFile(
      `/api/v1/workspaces/${workspaceId}/documents/${documentId}/download`,
      fallbackFilename
    );
    const objectUrl = URL.createObjectURL(blob);
    try {
      const anchor = document.createElement('a');
      anchor.href = objectUrl;
      anchor.download = filename;
      document.body.appendChild(anchor);
      anchor.click();
      anchor.remove();
    } finally {
      setTimeout(() => URL.revokeObjectURL(objectUrl), 1000);
    }
  },

  delete(workspaceId: string, documentId: string): Promise<void> {
    return apiClient.requestJson<void>(
      `/api/v1/workspaces/${workspaceId}/documents/${documentId}`,
      { method: 'DELETE' }
    );
  },
};
