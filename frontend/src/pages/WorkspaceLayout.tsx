import { useCallback, useEffect, useState } from 'react';
import { Link, Outlet, useOutletContext, useParams } from 'react-router-dom';
import { AlertCircle } from 'lucide-react';
import { getErrorMessage } from '../api/client';
import { workspacesApi } from '../api/workspaces';
import { AppShell } from '../components/AppShell';
import type { WorkspaceSummary } from '../types/api';

export interface WorkspaceOutletContext {
  workspace: WorkspaceSummary;
  workspaces: WorkspaceSummary[];
}

export function useWorkspaceContext(): WorkspaceOutletContext {
  return useOutletContext<WorkspaceOutletContext>();
}

export function WorkspaceLayout() {
  const { workspaceId } = useParams<{ workspaceId: string }>();
  const [workspaces, setWorkspaces] = useState<WorkspaceSummary[]>([]);
  const [workspace, setWorkspace] = useState<WorkspaceSummary | null>(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);

  const load = useCallback(
    async (signal?: AbortSignal) => {
      if (!workspaceId) return;
      setLoading(true);
      setError(null);
      try {
        const [allWorkspaces, current] = await Promise.all([
          workspacesApi.list(signal),
          workspacesApi.get(workspaceId, signal),
        ]);
        setWorkspaces(allWorkspaces);
        setWorkspace(current);
      } catch (err) {
        if (err instanceof DOMException && err.name === 'AbortError') return;
        setWorkspace(null);
        setError(getErrorMessage(err));
      } finally {
        if (!signal?.aborted) {
          setLoading(false);
        }
      }
    },
    [workspaceId]
  );

  useEffect(() => {
    const controller = new AbortController();
    load(controller.signal);
    return () => controller.abort();
  }, [load]);

  return (
    <AppShell workspaces={workspaces} activeWorkspace={workspace}>
      {loading ? (
        <div className="centered-loading">
          <div className="spinner" />
          <p className="text-muted">Loading workspace…</p>
        </div>
      ) : error || !workspace ? (
        <div className="card">
          <div className="alert alert-error" role="alert">
            <AlertCircle size={17} />
            <span>{error ?? 'Workspace not found.'}</span>
          </div>
          <Link to="/workspaces" className="btn btn-secondary">
            Back to Workspaces
          </Link>
        </div>
      ) : (
        <Outlet context={{ workspace, workspaces } satisfies WorkspaceOutletContext} />
      )}
    </AppShell>
  );
}
