import type {
  DocumentItem,
  DocumentPreviewResponse,
  KnowledgeAskResponse,
  KnowledgeSearchResponse,
  KnowledgeStatsResponse,
} from '../types/api';
import { apiClient } from './client';

export interface SnippetSegment {
  text: string;
  highlighted: boolean;
}

/**
 * Splits PostgreSQL ts_headline **match** markers safely into plain text segments,
 * falling back to highlighting matching query tokens when ts_headline didn't emit markers.
 */
export function parseSnippetSegments(snippet: string, fallbackQuery = ''): SnippetSegment[] {
  if (!snippet) return [];
  if (snippet.includes('**')) {
    const parts = snippet.split(/(\*\*[^*]+\*\*)/g);
    return parts
      .filter((part) => part.length > 0)
      .map((part) => {
        if (part.startsWith('**') && part.endsWith('**') && part.length > 4) {
          return { text: part.slice(2, -2), highlighted: true };
        }
        return { text: part, highlighted: false };
      });
  }

  const tokens = fallbackQuery
    .trim()
    .split(/\s+/)
    .map((t) => t.replace(/[.*+?^${}()|[\]\\]/g, '\\$&'))
    .filter((t) => t.length >= 2);
  if (tokens.length === 0) {
    return [{ text: snippet, highlighted: false }];
  }

  const regex = new RegExp(`(${tokens.join('|')})`, 'gi');
  return snippet
    .split(regex)
    .filter((part) => part.length > 0)
    .map((part, index) => ({
      text: part,
      highlighted: index % 2 === 1,
    }));
}

export const knowledgeApi = {
  search(
    workspaceId: string,
    query: string,
    limit = 8,
    signal?: AbortSignal
  ): Promise<KnowledgeSearchResponse> {
    const params = new URLSearchParams({ q: query.trim(), limit: String(limit) });
    return apiClient.requestJson<KnowledgeSearchResponse>(
      `/api/v1/workspaces/${workspaceId}/knowledge/search?${params.toString()}`,
      { method: 'GET', signal }
    );
  },

  ask(
    workspaceId: string,
    question: string,
    limit = 6,
    signal?: AbortSignal
  ): Promise<KnowledgeAskResponse> {
    return apiClient.requestJson<KnowledgeAskResponse>(
      `/api/v1/workspaces/${workspaceId}/knowledge/ask`,
      {
        method: 'POST',
        body: JSON.stringify({ question: question.trim(), limit }),
        signal,
      }
    );
  },

  stats(workspaceId: string, signal?: AbortSignal): Promise<KnowledgeStatsResponse> {
    return apiClient.requestJson<KnowledgeStatsResponse>(
      `/api/v1/workspaces/${workspaceId}/knowledge/stats`,
      { method: 'GET', signal }
    );
  },

  reindex(workspaceId: string, documentId: string): Promise<DocumentItem> {
    return apiClient.requestJson<DocumentItem>(
      `/api/v1/workspaces/${workspaceId}/knowledge/documents/${documentId}/reindex`,
      { method: 'POST' }
    );
  },

  previewDocument(
    workspaceId: string,
    documentId: string,
    signal?: AbortSignal
  ): Promise<DocumentPreviewResponse> {
    return apiClient.requestJson<DocumentPreviewResponse>(
      `/api/v1/workspaces/${workspaceId}/knowledge/documents/${documentId}/preview`,
      { method: 'GET', signal }
    );
  },
};
