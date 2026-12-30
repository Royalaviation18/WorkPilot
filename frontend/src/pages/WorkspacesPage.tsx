import { useCallback, useEffect, useState, type FormEvent } from 'react';
import { Link, useNavigate } from 'react-router-dom';
import { AlertCircle, ArrowRight, FolderKanban, Plus, RefreshCw } from 'lucide-react';
import { ApiClientError, getErrorMessage } from '../api/client';
import { workspacesApi } from '../api/workspaces';
import { AccountMenu } from '../components/AccountMenu';
import { AppShell } from '../components/AppShell';
import { useToast } from '../components/ToastProvider';
import type { WorkspaceSummary } from '../types/api';
import { formatDateTime } from '../utils/format';

export function WorkspacesPage() {
  const { notify } = useToast();
  const navigate = useNavigate();

  const [workspaces, setWorkspaces] = useState<WorkspaceSummary[]>([]);
  const [loading, setLoading] = useState(true);
  const [loadError, setLoadError] = useState<string | null>(null);

  const [name, setName] = useState('');
  const [slug, setSlug] = useState('');
  const [creating, setCreating] = useState(false);
  const [createError, setCreateError] = useState<string | null>(null);
  const [fieldErrors, setFieldErrors] = useState<Record<string, string>>({});

  const loadWorkspaces = useCallback(async (signal?: AbortSignal) => {
    setLoading(true);
    setLoadError(null);
    try {
      const data = await workspacesApi.list(signal);
      setWorkspaces(data);
    } catch (error) {
      if (error instanceof DOMException && error.name === 'AbortError') return;
      setLoadError(getErrorMessage(error));
    } finally {
      if (!signal?.aborted) {
        setLoading(false);
      }
    }
  }, []);

  useEffect(() => {
    const controller = new AbortController();
    loadWorkspaces(controller.signal);
    return () => controller.abort();
  }, [loadWorkspaces]);

  const handleCreate = async (event: FormEvent<HTMLFormElement>) => {
    event.preventDefault();
    setCreateError(null);
    setFieldErrors({});

    if (name.trim().length < 2) {
      setFieldErrors({ name: 'Workspace name must be at least 2 characters' });
      return;
    }

    setCreating(true);
    try {
      const created = await workspacesApi.create({ name, slug });
      setWorkspaces((prev) => [...prev, created]);
      setName('');
      setSlug('');
      notify('success', `Workspace "${created.name}" created.`);
      navigate(`/workspaces/${created.id}/documents`);
    } catch (error) {
      if (error instanceof ApiClientError && Object.keys(error.fieldErrors).length > 0) {
        setFieldErrors(error.fieldErrors);
      }
      setCreateError(getErrorMessage(error));
    } finally {
      setCreating(false);
    }
  };

  return (
    <AppShell workspaces={workspaces}>
      <div className="page-header">
        <div>
          <h1>Workspaces</h1>
          <p className="text-muted">
            Select a tenant workspace to manage its documents and team access, or create a new one.
          </p>
        </div>
        <div className="page-header-actions">
          <button
            type="button"
            className="btn btn-secondary"
            onClick={() => loadWorkspaces()}
            disabled={loading}
          >
            <RefreshCw size={15} className={loading ? 'spin' : ''} />
            Refresh
          </button>
          <AccountMenu />
        </div>
      </div>

      <div className="two-col-grid">
        <section className="card">
          <div className="card-header">
            <h2>Your Workspaces</h2>
            <span className="badge badge-neutral">{workspaces.length}</span>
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
          ) : workspaces.length === 0 ? (
            <div className="empty-state">
              <FolderKanban size={28} />
              <p>You don&apos;t belong to any workspaces yet. Create your first workspace on the right.</p>
            </div>
          ) : (
            <div className="workspace-list">
              {workspaces.map((ws) => (
                <Link
                  key={ws.id}
                  to={`/workspaces/${ws.id}/documents`}
                  className="workspace-item"
                >
                  <div>
                    <div className="workspace-item-title">
                      <span>{ws.name}</span>
                      <span className={`badge badge-role-${ws.role.toLowerCase()}`}>{ws.role}</span>
                    </div>
                    <div className="workspace-item-meta">
                      <code>/{ws.slug}</code>
                      <span>· Created {formatDateTime(ws.createdAt)}</span>
                    </div>
                  </div>
                  <ArrowRight size={17} className="text-muted" />
                </Link>
              ))}
            </div>
          )}
        </section>

        <section className="card">
          <div className="card-header">
            <h2>Create Workspace</h2>
          </div>

          {createError && (
            <div className="alert alert-error" role="alert">
              <AlertCircle size={17} />
              <span>{createError}</span>
            </div>
          )}

          <form className="stack-form" onSubmit={handleCreate} noValidate>
            <div className="field">
              <label htmlFor="ws-name">Workspace name</label>
              <input
                id="ws-name"
                type="text"
                className={`input ${fieldErrors.name ? 'input-error' : ''}`}
                value={name}
                onChange={(e) => setName(e.target.value)}
                placeholder="e.g. Platform Engineering"
                disabled={creating}
              />
              {fieldErrors.name && <span className="field-error">{fieldErrors.name}</span>}
            </div>

            <div className="field">
              <label htmlFor="ws-slug">
                URL slug <span className="text-muted">(optional)</span>
              </label>
              <input
                id="ws-slug"
                type="text"
                className={`input ${fieldErrors.slug ? 'input-error' : ''}`}
                value={slug}
                onChange={(e) => setSlug(e.target.value)}
                placeholder="auto-generated from name"
                disabled={creating}
              />
              {fieldErrors.slug && <span className="field-error">{fieldErrors.slug}</span>}
            </div>

            <button type="submit" className="btn btn-primary" disabled={creating}>
              <Plus size={16} />
              {creating ? 'Creating…' : 'Create Workspace'}
            </button>
          </form>
        </section>
      </div>
    </AppShell>
  );
}
