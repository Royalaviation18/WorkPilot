import { useState, type FormEvent } from 'react';
import { Link, Navigate, useLocation, useNavigate } from 'react-router-dom';
import { AlertCircle, ArrowLeft, Layers } from 'lucide-react';
import { ApiClientError, getErrorMessage } from '../api/client';
import { useAuth } from '../auth/AuthContext';
import { useToast } from '../components/ToastProvider';

interface AuthPageProps {
  mode: 'login' | 'register';
}

export function AuthPage({ mode }: AuthPageProps) {
  const { user, isBootstrapping, login, register } = useAuth();
  const { notify } = useToast();
  const navigate = useNavigate();
  const location = useLocation();

  const [email, setEmail] = useState('');
  const [fullName, setFullName] = useState('');
  const [password, setPassword] = useState('');
  const [submitting, setSubmitting] = useState(false);
  const [formError, setFormError] = useState<string | null>(null);
  const [fieldErrors, setFieldErrors] = useState<Record<string, string>>({});

  if (!isBootstrapping && user) {
    const target = (location.state as { from?: string } | null)?.from ?? '/workspaces';
    return <Navigate to={target} replace />;
  }

  const isRegister = mode === 'register';

  const handleSubmit = async (event: FormEvent<HTMLFormElement>) => {
    event.preventDefault();
    setFormError(null);
    setFieldErrors({});

    const clientErrors: Record<string, string> = {};
    if (!email.trim()) clientErrors.email = 'Email is required';
    if (isRegister && fullName.trim().length < 2) {
      clientErrors.fullName = 'Full name must be at least 2 characters';
    }
    if (isRegister && password.length < 8) {
      clientErrors.password = 'Password must be at least 8 characters';
    } else if (!isRegister && !password) {
      clientErrors.password = 'Password is required';
    }

    if (Object.keys(clientErrors).length > 0) {
      setFieldErrors(clientErrors);
      return;
    }

    setSubmitting(true);
    try {
      if (isRegister) {
        await register({ email: email.trim(), fullName: fullName.trim(), password });
        notify('success', 'Account created. Welcome to WorkPilot!');
      } else {
        await login({ email: email.trim(), password });
        notify('success', 'Signed in successfully.');
      }
      const target = (location.state as { from?: string } | null)?.from ?? '/workspaces';
      navigate(target, { replace: true });
    } catch (error) {
      if (error instanceof ApiClientError && Object.keys(error.fieldErrors).length > 0) {
        setFieldErrors(error.fieldErrors);
      }
      setFormError(getErrorMessage(error));
    } finally {
      setSubmitting(false);
    }
  };

  return (
    <div className="auth-shell">
      <div className="card auth-card">
        <Link to="/" className="auth-back-link">
          <ArrowLeft size={14} />
          Back to home
        </Link>
        <div className="auth-header">
          <div className="brand-badge brand-badge-lg">
            <Layers size={22} />
          </div>
          <h1>{isRegister ? 'Create your WorkPilot account' : 'Sign in to WorkPilot'}</h1>
          <p className="text-muted">
            {isRegister
              ? 'Set up your profile to manage workspaces and documents.'
              : 'Access your workspaces, documents, and team permissions.'}
          </p>
        </div>

        {formError && (
          <div className="alert alert-error" role="alert">
            <AlertCircle size={17} />
            <span>{formError}</span>
          </div>
        )}

        <form className="stack-form" onSubmit={handleSubmit} noValidate>
          {isRegister && (
            <div className="field">
              <label htmlFor="fullName">Full name</label>
              <input
                id="fullName"
                type="text"
                className={`input ${fieldErrors.fullName ? 'input-error' : ''}`}
                value={fullName}
                onChange={(e) => setFullName(e.target.value)}
                placeholder="Rohit Priyadarshi"
                autoComplete="name"
                disabled={submitting}
              />
              {fieldErrors.fullName && <span className="field-error">{fieldErrors.fullName}</span>}
            </div>
          )}

          <div className="field">
            <label htmlFor="email">Email address</label>
            <input
              id="email"
              type="email"
              className={`input ${fieldErrors.email ? 'input-error' : ''}`}
              value={email}
              onChange={(e) => setEmail(e.target.value)}
              placeholder="rohit@example.com"
              autoComplete="email"
              disabled={submitting}
            />
            {fieldErrors.email && <span className="field-error">{fieldErrors.email}</span>}
          </div>

          <div className="field">
            <label htmlFor="password">Password</label>
            <input
              id="password"
              type="password"
              className={`input ${fieldErrors.password ? 'input-error' : ''}`}
              value={password}
              onChange={(e) => setPassword(e.target.value)}
              placeholder={isRegister ? 'At least 8 characters' : 'Enter your password'}
              autoComplete={isRegister ? 'new-password' : 'current-password'}
              disabled={submitting}
            />
            {fieldErrors.password && <span className="field-error">{fieldErrors.password}</span>}
          </div>

          <button type="submit" className="btn btn-primary btn-block" disabled={submitting}>
            {submitting
              ? isRegister
                ? 'Creating account…'
                : 'Signing in…'
              : isRegister
                ? 'Create account'
                : 'Sign in'}
          </button>
        </form>

        <div className="auth-footer">
          {isRegister ? (
            <span>
              Already have an account? <Link to="/login">Sign in</Link>
            </span>
          ) : (
            <span>
              New to WorkPilot? <Link to="/register">Create an account</Link>
            </span>
          )}
        </div>
      </div>
    </div>
  );
}
