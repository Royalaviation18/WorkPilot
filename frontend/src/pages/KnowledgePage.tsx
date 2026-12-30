import { useCallback, useEffect, useState, type FormEvent } from 'react';
import { Link } from 'react-router-dom';
import {
  AlertCircle,
  BookOpen,
  ChevronDown,
  ChevronUp,
  Download,
  FileCheck2,
  FileText,
  RefreshCw,
  Search,
  Sparkles,
} from 'lucide-react';
import { getErrorMessage } from '../api/client';
import { documentsApi } from '../api/documents';
import { knowledgeApi, parseSnippetSegments } from '../api/knowledge';
import { AccountMenu } from '../components/AccountMenu';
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
  const [submittedQuery, setSubmittedQuery] = useState('');
  const [searching, setSearching] = useState(false);
  const [queryError, setQueryError] = useState<string | null>(null);
  const [searchResult, setSearchResult] = useState<KnowledgeSearchResponse | null>(null);
  const [askResult, setAskResult] = useState<KnowledgeAskResponse | null>(null);
  const [expandedChunks, setExpandedChunks] = useState<Record<string, boolean>>({});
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
    setSubmittedQuery('');
    setExpandedChunks({});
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
    setExpandedChunks({});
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
      setSubmittedQuery(trimmed);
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

  const toggleChunkExpanded = (chunkId: string) => {
    setExpandedChunks((prev) => ({ ...prev, [chunkId]: !prev[chunkId] }));
  };

  const hits = mode === 'search' ? searchResult?.hits ?? [] : askResult?.citations ?? [];
  const hasSubmitted = mode === 'search' ? searchResult !== null : askResult !== null;

  return (
    <>
      <div className="page-header">
        <div>
          <h1>{workspace.name} — Knowledge</h1>
          <p className="text-muted">
            Search inside your workspace documents and ask questions with source citations.
          </p>
        </div>
        <div className="page-header-actions">
          <button
            type="button"
            className="btn btn-secondary"
            onClick={() => loadStats()}
            disabled={statsLoading}
          >
            <RefreshCw size={15} className={statsLoading ? 'spin' : ''} />
            Refresh
          </button>
          <AccountMenu />
        </div>
      </div>

      {statsError && (
        <div className="alert alert-error" role="alert">
          <AlertCircle size={17} />
          <span>{statsError}</span>
        </div>
      )}

      {stats && (
        <section className="card knowledge-summary-bar" aria-label="Searchable documents">
          <div className="knowledge-summary-main">
            <FileCheck2 size={18} className="text-accent" />
            <div className="knowledge-summary-text">
              <strong>
                {stats.indexedDocuments} of {stats.totalDocuments}{' '}
                {stats.totalDocuments === 1 ? 'document' : 'documents'} searchable
              </strong>
              {stats.processingDocuments > 0 && (
                <span className="text-muted"> · {stats.processingDocuments} processing…</span>
              )}
              {stats.failedDocuments > 0 && (
                <span className="text-danger"> · {stats.failedDocuments} failed</span>
              )}
            </div>
          </div>
          <Link to={`/workspaces/${workspace.id}/documents`} className="btn btn-secondary btn-sm">
            Manage documents
          </Link>
        </section>
      )}

      {stats && stats.indexedDocuments === 0 && (
        <div className="alert alert-info">
          <span>
            No documents are ready to search in this workspace yet.{' '}
            <Link to={`/workspaces/${workspace.id}/documents`}>
              Upload or index a document
            </Link>{' '}
            to get started.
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
            onChange={(e) => {
              const next = e.target.value;
              setQuery(next);
              if (queryError && next.trim().length >= 2) {
                setQueryError(null);
              }
            }}
            placeholder={
              mode === 'search'
                ? 'Search keywords across your PDFs, Word docs, and notes…'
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
              <strong>{askResult.aiGenerated ? 'Answer' : 'Answer from your documents'}</strong>
            </div>
            <p className="knowledge-answer-body">{askResult.answer}</p>
          </div>
        )}

        {hasSubmitted && hits.length === 0 ? (
          <div className="empty-state">
            <BookOpen size={28} />
            <p>No matching passages found in your workspace documents for that query.</p>
          </div>
        ) : hits.length > 0 ? (
          <div className="hit-list">
            <div className="hit-list-meta">
              <span className="text-muted">
                {hits.length} matching {hits.length === 1 ? 'passage' : 'passages'}
              </span>
            </div>
            {hits.map((hit) => {
              const isExpanded = Boolean(expandedChunks[hit.chunkId]);
              const canExpand = hit.content.length > (hit.snippet?.length ?? 0) + 12;
              const displayedText = isExpanded ? hit.content : hit.snippet || hit.content;

              return (
                <article key={hit.chunkId} className="hit-card">
                  <div className="hit-header">
                    <div className="hit-source">
                      <FileText size={15} className="text-muted hit-source-icon" />
                      <span className="hit-filename" title={hit.documentFilename}>
                        {hit.documentFilename}
                      </span>
                      <div className="hit-badges">
                        <span className="badge badge-neutral">Passage {hit.chunkIndex + 1}</span>
                      </div>
                    </div>
                    <div className="hit-actions">
                      {canExpand && (
                        <button
                          type="button"
                          className="btn btn-secondary btn-sm"
                          onClick={() => toggleChunkExpanded(hit.chunkId)}
                        >
                          {isExpanded ? <ChevronUp size={14} /> : <ChevronDown size={14} />}
                          {isExpanded ? 'Show less' : 'Show more'}
                        </button>
                      )}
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
                  </div>
                  <p className="hit-snippet">
                    {parseSnippetSegments(displayedText, submittedQuery).map((seg, idx) =>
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
              );
            })}
          </div>
        ) : (
          !searching && (
            <div className="empty-state">
              <BookOpen size={28} />
              <p>
                Search across your documents or switch to Ask Workspace to get cited answers.
              </p>
            </div>
          )
        )}
      </section>
    </>
  );
}
