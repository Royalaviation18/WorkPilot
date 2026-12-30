import { useState, type ReactNode } from 'react';
import { Link, NavLink, useNavigate, useParams } from 'react-router-dom';
import { BookOpen, FileText, GitBranch, Layers, Menu, ShieldCheck, Users, X } from 'lucide-react';
import type { WorkspaceRole, WorkspaceSummary } from '../types/api';
import { BrandMark } from './BrandMark';
import { CustomSelect } from './CustomSelect';

const ROLE_DESCRIPTIONS: Record<WorkspaceRole, string> = {
  OWNER: 'Full workspace & member control',
  ADMIN: 'Manage members & all documents',
  MEMBER: 'Upload, index & manage own docs',
  VIEWER: 'Read-only access to workspace',
};

interface AppShellProps {
  workspaces?: WorkspaceSummary[];
  activeWorkspace?: WorkspaceSummary | null;
  children: ReactNode;
}

export function AppShell({ workspaces = [], activeWorkspace, children }: AppShellProps) {
  const navigate = useNavigate();
  const { workspaceId } = useParams();
  const [mobileMenuOpen, setMobileMenuOpen] = useState(false);

  return (
    <div className="app-shell">
      <aside className={`sidebar ${mobileMenuOpen ? 'sidebar-open' : ''}`}>
        <div className="sidebar-brand">
          <Link to="/workspaces" className="brand-link" onClick={() => setMobileMenuOpen(false)}>
            <BrandMark size="md" />
            <span>WorkPilot</span>
          </Link>
          <button
            type="button"
            className="icon-btn mobile-only"
            onClick={() => setMobileMenuOpen(false)}
            aria-label="Close navigation"
          >
            <X size={18} />
          </button>
        </div>

        {workspaces.length > 0 && (
          <div className="sidebar-section">
            <label htmlFor="workspace-switcher" className="sidebar-label">
              Workspace
            </label>
            <CustomSelect
              id="workspace-switcher"
              value={workspaceId ?? ''}
              placeholder="Select a workspace…"
              ariaLabel="Switch workspace"
              options={workspaces.map((ws) => ({
                value: ws.id,
                label: ws.name,
                meta: ws.role,
              }))}
              onChange={(nextId) => {
                setMobileMenuOpen(false);
                if (nextId) {
                  navigate(`/workspaces/${nextId}/documents`);
                }
              }}
            />
          </div>
        )}

        <nav className="sidebar-nav" aria-label="Primary">
          <NavLink
            to="/workspaces"
            end
            className={({ isActive }) => `nav-item ${isActive ? 'nav-item-active' : ''}`}
            onClick={() => setMobileMenuOpen(false)}
          >
            <Layers size={17} />
            <span>All Workspaces</span>
          </NavLink>

          {workspaceId && (
            <>
              <NavLink
                to={`/workspaces/${workspaceId}/documents`}
                className={({ isActive }) => `nav-item ${isActive ? 'nav-item-active' : ''}`}
                onClick={() => setMobileMenuOpen(false)}
              >
                <FileText size={17} />
                <span>Documents</span>
              </NavLink>
              <NavLink
                to={`/workspaces/${workspaceId}/knowledge`}
                className={({ isActive }) => `nav-item ${isActive ? 'nav-item-active' : ''}`}
                onClick={() => setMobileMenuOpen(false)}
              >
                <BookOpen size={17} />
                <span>Knowledge</span>
              </NavLink>
              <NavLink
                to={`/workspaces/${workspaceId}/workflows`}
                className={({ isActive }) => `nav-item ${isActive ? 'nav-item-active' : ''}`}
                onClick={() => setMobileMenuOpen(false)}
              >
                <GitBranch size={17} />
                <span>Workflows</span>
              </NavLink>
              <NavLink
                to={`/workspaces/${workspaceId}/members`}
                className={({ isActive }) => `nav-item ${isActive ? 'nav-item-active' : ''}`}
                onClick={() => setMobileMenuOpen(false)}
              >
                <Users size={17} />
                <span>Members &amp; Roles</span>
              </NavLink>
            </>
          )}
        </nav>

        {activeWorkspace && (
          <div className="sidebar-footer">
            <Link
              to={`/workspaces/${activeWorkspace.id}/members`}
              className="workspace-role-card"
              onClick={() => setMobileMenuOpen(false)}
              title="View workspace members & permissions"
            >
              <div className="workspace-role-header">
                <span className="workspace-role-label">
                  <ShieldCheck size={14} className="text-accent" />
                  <span>Your access</span>
                </span>
                <span className={`badge badge-role-${activeWorkspace.role.toLowerCase()}`}>
                  {activeWorkspace.role}
                </span>
              </div>
              <span className="workspace-role-desc">
                {ROLE_DESCRIPTIONS[activeWorkspace.role]}
              </span>
            </Link>
          </div>
        )}
      </aside>

      <div className="main-area">
        <header className="mobile-topbar mobile-only">
          <button
            type="button"
            className="icon-btn"
            onClick={() => setMobileMenuOpen(true)}
            aria-label="Open navigation"
          >
            <Menu size={20} />
          </button>
          <span className="mobile-title">WorkPilot</span>
        </header>
        <main className="main-content">{children}</main>
      </div>
    </div>
  );
}
