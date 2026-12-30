import { useState, type ReactNode } from 'react';
import { Link, NavLink, useNavigate, useParams } from 'react-router-dom';
import { BookOpen, FileText, Layers, LogOut, Menu, Shield, Users, X } from 'lucide-react';
import { useAuth } from '../auth/AuthContext';
import type { WorkspaceSummary } from '../types/api';
import { BrandMark } from './BrandMark';

interface AppShellProps {
  workspaces?: WorkspaceSummary[];
  activeWorkspace?: WorkspaceSummary | null;
  children: ReactNode;
}

export function AppShell({ workspaces = [], activeWorkspace, children }: AppShellProps) {
  const { user, logout } = useAuth();
  const navigate = useNavigate();
  const { workspaceId } = useParams();
  const [mobileMenuOpen, setMobileMenuOpen] = useState(false);

  const handleLogout = async () => {
    await logout();
    navigate('/login', { replace: true });
  };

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
            <select
              id="workspace-switcher"
              className="input select-input"
              value={workspaceId ?? ''}
              onChange={(event) => {
                const nextId = event.target.value;
                setMobileMenuOpen(false);
                if (nextId) {
                  navigate(`/workspaces/${nextId}/documents`);
                }
              }}
            >
              {!workspaceId && <option value="">Select a workspace…</option>}
              {workspaces.map((ws) => (
                <option key={ws.id} value={ws.id}>
                  {ws.name} ({ws.role})
                </option>
              ))}
            </select>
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

        <div className="sidebar-footer">
          {activeWorkspace && (
            <div className="role-pill">
              <Shield size={14} />
              <span>Role: {activeWorkspace.role}</span>
            </div>
          )}
          <div className="user-card">
            <div className="user-avatar" aria-hidden="true">
              {user?.fullName.slice(0, 1).toUpperCase() ?? 'U'}
            </div>
            <div className="user-meta">
              <div className="user-name">{user?.fullName}</div>
              <div className="user-email">{user?.email}</div>
            </div>
            <button
              type="button"
              className="icon-btn"
              onClick={handleLogout}
              title="Sign out"
              aria-label="Sign out"
            >
              <LogOut size={16} />
            </button>
          </div>
        </div>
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
