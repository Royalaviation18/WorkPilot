import { useEffect, useState, type FormEvent } from 'react';
import { Link, useNavigate } from 'react-router-dom';
import { AlertCircle, ArrowLeft, KeyRound, LogOut, Save, UserCheck } from 'lucide-react';
import { authApi } from '../api/auth';
import { ApiClientError, getErrorMessage } from '../api/client';
import { workspacesApi } from '../api/workspaces';
import { useAuth } from '../auth/AuthContext';
import { AccountMenu } from '../components/AccountMenu';
import { AppShell } from '../components/AppShell';
import { useToast } from '../components/ToastProvider';
import type { WorkspaceSummary } from '../types/api';
import { formatDateTime } from '../utils/format';

export function ProfilePage() {
  const { user, updateUser, logout } = useAuth();
  const { notify } = useToast();
  const navigate = useNavigate();

  const [workspaces, setWorkspaces] = useState<WorkspaceSummary[]>([]);

  const [fullName, setFullName] = useState(user?.fullName ?? '');
  const [savingProfile, setSavingProfile] = useState(false);
  const [profileError, setProfileError] = useState<string | null>(null);
  const [profileFieldErrors, setProfileFieldErrors] = useState<Record<string, string>>({});

  const [currentPassword, setCurrentPassword] = useState('');
  const [newPassword, setNewPassword] = useState('');
  const [confirmPassword, setConfirmPassword] = useState('');
  const [changingPassword, setChangingPassword] = useState(false);
  const [passwordError, setPasswordError] = useState<string | null>(null);
  const [passwordFieldErrors, setPasswordFieldErrors] = useState<Record<string, string>>({});

  useEffect(() => {
    setFullName(user?.fullName ?? '');
  }, [user?.fullName]);

  useEffect(() => {
    const controller = new AbortController();
    workspacesApi
      .list(controller.signal)
      .then(setWorkspaces)
      .catch(() => {
        // Sidebar switcher gracefully omits workspaces if fetch fails
      });
    return () => controller.abort();
  }, []);

  const handleSaveProfile = async (event: FormEvent<HTMLFormElement>) => {
    event.preventDefault();
    setProfileError(null);
    setProfileFieldErrors({});

    const trimmed = fullName.trim();
    if (trimmed.length < 2) {
      setProfileFieldErrors({ fullName: 'Full name must be at least 2 characters' });
      return;
    }

    setSavingProfile(true);
    try {
      const updated = await authApi.updateProfile(trimmed);
      updateUser(updated);
      notify('success', 'Profile updated.');
    } catch (error) {
      if (error instanceof ApiClientError && Object.keys(error.fieldErrors).length > 0) {
        setProfileFieldErrors(error.fieldErrors);
      }
      setProfileError(getErrorMessage(error));
    } finally {
      setSavingProfile(false);
    }
  };

  const handleChangePassword = async (event: FormEvent<HTMLFormElement>) => {
    event.preventDefault();
    setPasswordError(null);
    setPasswordFieldErrors({});

    const errors: Record<string, string> = {};
    if (!currentPassword) errors.currentPassword = 'Current password is required';
    if (newPassword.length < 8) errors.newPassword = 'New password must be at least 8 characters';
    if (newPassword !== confirmPassword) errors.confirmPassword = 'Passwords do not match';

    if (Object.keys(errors).length > 0) {
      setPasswordFieldErrors(errors);
      return;
    }

    setChangingPassword(true);
    try {
      await authApi.changePassword(currentPassword, newPassword);
      setCurrentPassword('');
      setNewPassword('');
      setConfirmPassword('');
      notify('success', 'Password changed successfully.');
    } catch (error) {
      if (error instanceof ApiClientError && Object.keys(error.fieldErrors).length > 0) {
        setPasswordFieldErrors(error.fieldErrors);
      }
      setPasswordError(getErrorMessage(error));
    } finally {
      setChangingPassword(false);
    }
  };

  const handleLogout = async () => {
    await logout();
    navigate('/login', { replace: true });
  };

  return (
    <AppShell workspaces={workspaces}>
      <div className="page-header">
        <div>
          <h1>Manage Profile</h1>
          <p className="text-muted">Update your account details, password, and active session.</p>
        </div>
        <div className="page-header-actions">
          <Link to="/workspaces" className="btn btn-secondary">
            <ArrowLeft size={15} />
            Workspaces
          </Link>
          <AccountMenu />
        </div>
      </div>

      <div className="two-col-grid">
        <section className="card">
          <div className="card-header">
            <h2>Account Details</h2>
            {user && <span className="badge badge-status-indexed">{user.status}</span>}
          </div>

          {profileError && (
            <div className="alert alert-error" role="alert">
              <AlertCircle size={17} />
              <span>{profileError}</span>
            </div>
          )}

          <form className="stack-form" onSubmit={handleSaveProfile} noValidate>
            <div className="field">
              <label htmlFor="profile-email">Email</label>
              <input
                id="profile-email"
                type="email"
                className="input"
                value={user?.email ?? ''}
                disabled
              />
            </div>

            <div className="field">
              <label htmlFor="profile-full-name">Full name</label>
              <input
                id="profile-full-name"
                type="text"
                className={`input ${profileFieldErrors.fullName ? 'input-error' : ''}`}
                value={fullName}
                onChange={(e) => setFullName(e.target.value)}
                disabled={savingProfile}
              />
              {profileFieldErrors.fullName && (
                <span className="field-error">{profileFieldErrors.fullName}</span>
              )}
            </div>

            {user?.createdAt && (
              <p className="text-muted">Member since {formatDateTime(user.createdAt)}</p>
            )}

            <div>
              <button type="submit" className="btn btn-primary" disabled={savingProfile}>
                {savingProfile ? <Save size={15} /> : <UserCheck size={15} />}
                {savingProfile ? 'Saving…' : 'Save changes'}
              </button>
            </div>
          </form>
        </section>

        <div className="stack-form">
          <section className="card">
            <div className="card-header">
              <h2>Change Password</h2>
            </div>

            {passwordError && (
              <div className="alert alert-error" role="alert">
                <AlertCircle size={17} />
                <span>{passwordError}</span>
              </div>
            )}

            <form className="stack-form" onSubmit={handleChangePassword} noValidate>
              <div className="field">
                <label htmlFor="current-password">Current password</label>
                <input
                  id="current-password"
                  type="password"
                  className={`input ${passwordFieldErrors.currentPassword ? 'input-error' : ''}`}
                  value={currentPassword}
                  onChange={(e) => setCurrentPassword(e.target.value)}
                  disabled={changingPassword}
                />
                {passwordFieldErrors.currentPassword && (
                  <span className="field-error">{passwordFieldErrors.currentPassword}</span>
                )}
              </div>

              <div className="field">
                <label htmlFor="new-password">New password</label>
                <input
                  id="new-password"
                  type="password"
                  className={`input ${passwordFieldErrors.newPassword ? 'input-error' : ''}`}
                  value={newPassword}
                  onChange={(e) => setNewPassword(e.target.value)}
                  placeholder="At least 8 characters"
                  disabled={changingPassword}
                />
                {passwordFieldErrors.newPassword && (
                  <span className="field-error">{passwordFieldErrors.newPassword}</span>
                )}
              </div>

              <div className="field">
                <label htmlFor="confirm-password">Confirm new password</label>
                <input
                  id="confirm-password"
                  type="password"
                  className={`input ${passwordFieldErrors.confirmPassword ? 'input-error' : ''}`}
                  value={confirmPassword}
                  onChange={(e) => setConfirmPassword(e.target.value)}
                  disabled={changingPassword}
                />
                {passwordFieldErrors.confirmPassword && (
                  <span className="field-error">{passwordFieldErrors.confirmPassword}</span>
                )}
              </div>

              <div>
                <button type="submit" className="btn btn-primary" disabled={changingPassword}>
                  <KeyRound size={15} />
                  {changingPassword ? 'Updating…' : 'Update password'}
                </button>
              </div>
            </form>
          </section>

          <section className="card">
            <div className="card-header">
              <h2>Session</h2>
            </div>
            <p className="text-muted">
              Sign out of WorkPilot on this browser and revoke your current refresh token.
            </p>
            <div>
              <button type="button" className="btn btn-danger-ghost" onClick={handleLogout}>
                <LogOut size={15} />
                Log out
              </button>
            </div>
          </section>
        </div>
      </div>
    </AppShell>
  );
}
