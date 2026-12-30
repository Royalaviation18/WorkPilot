import { useCallback, useEffect, useState, type FormEvent } from 'react';
import { Link } from 'react-router-dom';
import {
  AlertCircle,
  BookOpen,
  Download,
  FileText,
  RefreshCw,
  Search,
  Sparkles,
} from 'lucide-react';
import { getErrorMessage } from '../api/client';
import { documentsApi } from '../api/documents';
import { knowledgeApi, parseSnippetSegments } from '../api/knowledge';
import { useToast } from '../components/ToastProvider';
import type {
  KnowledgeAskResponse,
  KnowledgeSearchHit,
  KnowledgeSearchResponse,
  KnowledgeStatsResponse,
} from '../types/api';
import { useWorkspaceContext } from './WorkspaceLayout';

type QueryMode = 'search' | 'ask';

export function KnowledgePage() {
  const { workspace } = useWorkspaceContext();
  const { notify } = useToast();

  const [stats, setStats] = useState<KnowledgeStatsResponse | null>(null);
  const [statsLoading, setStatsLoading] = useState(true);
  const [statsError, setStatsError] = useState<string | null>(null);

  const [mode, setMode] = useState<QueryMode>('search');
  const [query, setQuery] = useState('');
  const [searching, setSearching] = useState(false);
  const [queryError, setQueryError] = useState<string | null>(null);
  const [searchResult, setSearchResult] = useState<KnowledgeSearchResponse | null>(null);
  const [askResult, setAskResult] = useState<KnowledgeAskResponse | null>(null);
  const [downloadingDocId, setDownloadingDocId] = useState<string | null>(null);

  const loadStats = useCallback(
    async (signal?: AbortSignal) => {
      setStatsLoading(true);
      setStatsError(null);
      try {
        const data = await knowledgeApi.stats(workspace.id, signal);
        setStats(data);
      } catch (error) {
        if (error instanceof DOMException && error.name === 'AbortError') return;
        setStatsError(getErrorMessage(error));
      } finally {
        if (!signal?.aborted) {
          setStatsLoading(false);
        }
      }
    },
    [workspace.id]
  );

  useEffect(() => {
    setSearchResult(null);
    setAskResult(null);
    setQueryError(null);
    const controller = new AbortController();
    loadStats(controller.signal);
    return () => controller.abort();
  }, [loadStats]);

  const handleSubmit = async (event: FormEvent<HTMLFormElement>) => {
    event.preventDefault();
    const trimmed = query.trim();
    if (trimmed.length < 2) {
      setQueryError('Enter at least 2 characters to search your workspace documents.');
      return;
    }

    setSearching(true);
    setQueryError(null);
    try {
      if (mode === 'search') {
        const result = await knowledgeApi.search(workspace.id, trimmed, 8);
        setSearchResult(result);
        setAskResult(null);
      } else {
        const result = await knowledgeApi.ask(workspace.id, trimmed, 6);
        setAskResult(result);
        setSearchResult(null);
      }
    } catch (error) {
      setQueryError(getErrorMessage(error));
    } finally {
      setSearching(false);
    }
  };

  const handleDownloadSource = async (hit: KnowledgeSearchHit) => {
    setDownloadingDocId(hit.documentId);
    try {
      await documentsApi.download(workspace.id, hit.documentId, hit.documentFilename);
    } catch (error) {
      notify('error', getErrorMessage(error));
    } finally {
      setDownloadingDocId(null);
    }
  };

  const hits = mode === 'search' ? searchResult?.hits ?? [] : askResult?.citations ?? [];
  const hasSubmitted = mode === 'search' ? searchResult !== null : askResult !== null;

  return (
    <>
      <div className="page-header">
        <div>
          <h1>{workspace.name} — Knowledge</h1>
          <p className="text-muted">
            Search extracted document chunks and query indexed workspace knowledge.
          </p>
        </div>
        <button
          type="button"
          className="btn btn-secondary"
          onClick={() => loadStats()}
          disabled={statsLoading}
        >
          <RefreshCw size={15} className={statsLoading ? 'spin' : ''} />
          Refresh
        </button>
      </div>

      {statsError && (
        <div className="alert alert-error" role="alert">
          <AlertCircle size={17} />
          <span>{statsError}</span>
        </div>
      )}

      {stats && (
        <section className="stats-grid" aria-label="Workspace index summary">
          <div className="card stat-card">
            <span className="stat-label">Indexed Documents</span>
            <strong className="stat-value">
              {stats.indexedDocuments} / {stats.totalDocuments}
            </strong>
            {stats.processingDocuments > 0 && (
              <span className="stat-hint">{stats.processingDocuments} processing…</span>
            )}
          </div>
          <div className="card stat-card">
            <span className="stat-label">Stored Chunks</span>
            <strong className="stat-value">{stats.totalChunks}</strong>
            <span className="stat-hint">
              {stats.embeddedChunks > 0
                ? `${stats.embeddedChunks} pgvector embedded`
                : 'PostgreSQL full-text indexed'}
            </span>
          </div>
          <div className="card stat-card">
            <span className="stat-label">Search Engine</span>
            <strong className="stat-value">
              {stats.embeddingProvider === 'none' ? 'Full-Text' : `Hybrid (${stats.embeddingProvider})`}
            </strong>
            <span className="stat-hint">pgvector ready</span>
          </div>
          <div className="card stat-card">
            <span className="stat-label">Q&amp;A Mode</span>
            <strong className="stat-value">
              {stats.chatProvider === 'none' ? 'Extractive' : stats.chatProvider}
            </strong>
            <span className="stat-hint">
              {stats.chatProvider === 'none' ? 'Passage excerpts' : 'AI synthesized'}
            </span>
          </div>
        </section>
      )}

      {stats && stats.indexedDocuments === 0 && (
        <div className="alert alert-info">
          <span>
            No documents are indexed in this workspace yet.{' '}
            <Link to={`/workspaces/${workspace.id}/documents`}>
              Upload or re-index a document
            </Link>{' '}
            to populate searchable chunks.
          </span>
        </div>
      )}

      <section className="card">
        <div className="mode-tabs" role="tablist" aria-label="Knowledge mode">
          <button
            type="button"
            role="tab"
            aria-selected={mode === 'search'}
            className={`mode-tab ${mode === 'search' ? 'mode-tab-active' : ''}`}
            onClick={() => {
              setMode('search');
              setQueryError(null);
            }}
          >
            <Search size={15} />
            Search Passages
          </button>
          <button
            type="button"
            role="tab"
            aria-selected={mode === 'ask'}
            className={`mode-tab ${mode === 'ask' ? 'mode-tab-active' : ''}`}
            onClick={() => {
              setMode('ask');
              setQueryError(null);
            }}
          >
            <Sparkles size={15} />
            Ask Workspace
          </button>
        </div>

        <form className="inline-form" onSubmit={handleSubmit}>
          <input
            type="search"
            className="input"
            value={query}
            onChange={(e) => setQuery(e.target.value)}
            placeholder={
              mode === 'search'
                ? 'Search keywords across PDFs, Markdown, and docs (e.g. Spring Boot)…'
                : 'Ask a question about your workspace documents…'
            }
            aria-label={mode === 'search' ? 'Search workspace knowledge' : 'Ask workspace question'}
          />
          <button type="submit" className="btn btn-primary" disabled={searching}>
            {mode === 'search' ? <Search size={15} /> : <Sparkles size={15} />}
            {searching ? 'Working…' : mode === 'search' ? 'Search' : 'Ask'}
          </button>
        </form>

        {queryError && (
          <div className="alert alert-error" role="alert">
            <AlertCircle size={17} />
            <span>{queryError}</span>
          </div>
        )}

        {askResult && (
          <div className="knowledge-answer-card">
            <div className="knowledge-answer-header">
              <strong>{askResult.aiGenerated ? 'Synthesized Answer' : 'Top Workspace Answer'}</strong>
              <span className="badge badge-neutral">
                {askResult.aiGenerated ? askResult.chatProvider : 'Extractive'}
              </span>
            </div>
            <p className="knowledge-answer-body">{askResult.answer}</p>
          </div>
        )}

        {hasSubmitted && hits.length === 0 ? (
          <div className="empty-state">
            <BookOpen size={28} />
            <p>No matching passages found in indexed documents for that query.</p>
          </div>
        ) : hits.length > 0 ? (
          <div className="hit-list">
            <div className="hit-list-meta">
              <span className="text-muted">
                {hits.length} matching {hits.length === 1 ? 'passage' : 'passages'}
                {searchResult ? ` · ${searchResult.searchMode}` : ''}
              </span>
            </div>
            {hits.map((hit) => (
              <article key={hit.chunkId} className="hit-card">
                <div className="hit-header">
                  <div className="file-cell">
                    <FileText size={15} className="text-muted" />
                    <span className="file-name">{hit.documentFilename}</span>
                    <span className="badge badge-neutral">Chunk #{hit.chunkIndex + 1}</span>
                    <span className="badge badge-neutral">{hit.matchType}</span>
                  </div>
                  <button
                    type="button"
                    className="btn btn-secondary btn-sm"
                    onClick={() => handleDownloadSource(hit)}
                    disabled={downloadingDocId === hit.documentId}
                  >
                    <Download size={14} />
                    {downloadingDocId === hit.documentId ? 'Downloading…' : 'Download'}
                  </button>
                </div>
                <p className="hit-snippet">
                  {parseSnippetSegments(hit.snippet || hit.content).map((seg, idx) =>
                    seg.highlighted ? (
                      <mark key={idx} className="search-highlight">
                        {seg.text}
                      </mark>
                    ) : (
                      <span key={idx}>{seg.text}</span>
                    )
                  )}
                </p>
              </article>
            ))}
          </div>
        ) : (
          !searching && (
            <div className="empty-state">
              <BookOpen size={28} />
              <p>
                Search across extracted document chunks or switch to Ask Workspace to query with citations.
              </p>
            </div>
          )
        )}
      </section>
    </>
  );
}
