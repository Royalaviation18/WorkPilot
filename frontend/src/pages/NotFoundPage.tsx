import { Link } from 'react-router-dom';

export function NotFoundPage() {
  return (
    <div className="auth-shell">
      <div className="card auth-card text-center">
        <h1>Page not found</h1>
        <p className="text-muted">The page you requested does not exist.</p>
        <Link to="/workspaces" className="btn btn-primary">
          Go to Workspaces
        </Link>
      </div>
    </div>
  );
}
