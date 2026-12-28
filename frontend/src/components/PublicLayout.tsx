import type { ReactNode } from 'react';
import { Link } from 'react-router-dom';
import { ArrowUpRight } from 'lucide-react';
import { useAuth } from '../auth/AuthContext';
import { BrandMark } from './BrandMark';

export function PublicLayout({ children }: { children: ReactNode }) {
  const { user } = useAuth();

  return (
    <div className="landing-page">
      <header className="landing-nav">
        <div className="landing-container landing-nav-inner">
          <Link to="/" className="brand-link">
            <BrandMark />
            <span className="brand-wordmark">workpilot</span>
          </Link>

          <nav className="landing-nav-right" aria-label="Primary">
            <Link to="/features" className="landing-link">
              Product
            </Link>
            <Link to="/#workflows" className="landing-link">
              Workflows
            </Link>
            {!user && (
              <Link to="/login" className="landing-link">
                Sign in
              </Link>
            )}
            <Link to={user ? '/workspaces' : '/register'} className="btn btn-outline-nav">
              {user ? 'Open workspaces' : 'Get started'}
              <ArrowUpRight size={15} strokeWidth={1.75} />
            </Link>
          </nav>
        </div>
      </header>

      <main className="landing-container">{children}</main>

      <footer className="landing-footer">
        <div className="landing-container landing-footer-inner">
          <span className="brand-wordmark">workpilot</span>
          <span className="text-muted">Workspaces · Documents · Workflows</span>
        </div>
      </footer>
    </div>
  );
}
