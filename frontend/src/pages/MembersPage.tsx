import { useCallback, useEffect, useState, type FormEvent } from 'react';
import { useNavigate } from 'react-router-dom';
import { AlertCircle, LogOut, RefreshCw, UserMinus, UserPlus, Users } from 'lucide-react';
import { ApiClientError, getErrorMessage } from '../api/client';
import { workspacesApi } from '../api/workspaces';
import { useAuth } from '../auth/AuthContext';
import { AccountMenu } from '../components/AccountMenu';
import { ConfirmDialog } from '../components/ConfirmDialog';
import { CustomSelect, type SelectOption } from '../components/CustomSelect';
import { useToast } from '../components/ToastProvider';
import type { WorkspaceMember, WorkspaceRole } from '../types/api';
import { formatDate, formatDateTime, getInitials, hasRoleAtLeast } from '../utils/format';
import { useWorkspaceContext } from './WorkspaceLayout';

const ROLE_OPTIONS: SelectOption<WorkspaceRole>[] = [
  { value: 'VIEWER', label: 'VIEWER', description: 'Read-only access to documents and knowledge' },
  { value: 'MEMBER', label: 'MEMBER', description: 'Upload, index, and manage own documents' },
  { value: 'ADMIN', label: 'ADMIN', description: 'Manage workspace members and all documents' },
  { value: 'OWNER', label: 'OWNER', description: 'Full workspace ownership and permissions' },
];

export function MembersPage() {
  const { workspace } = useWorkspaceContext();
  const { user } = useAuth();
  const { notify } = useToast();
  const navigate = useNavigate();

  const [members, setMembers] = useState<WorkspaceMember[]>([]);
  const [loading, setLoading] = useState(true);
  const [loadError, setLoadError] = useState<string | null>(null);

  const [inviteEmail, setInviteEmail] = useState('');
  const [inviteRole, setInviteRole] = useState<WorkspaceRole>('MEMBER');
  const [inviting, setInviting] = useState(false);
  const [inviteError, setInviteError] = useState<string | null>(null);
  const [fieldErrors, setFieldErrors] = useState<Record<string, string>>({});

  const [updatingUserId, setUpdatingUserId] = useState<string | null>(null);
  const [removeTarget, setRemoveTarget] = useState<WorkspaceMember | null>(null);
  const [removing, setRemoving] = useState(false);

  const isAdminOrOwner = hasRoleAtLeast(workspace.role, 'ADMIN');
  const isOwner = workspace.role === 'OWNER';

  const loadMembers = useCallback(
    async (signal?: AbortSignal) => {
      setLoading(true);
      setLoadError(null);
      try {
        const list = await workspacesApi.listMembers(workspace.id, signal);
        setMembers(list);
      } catch (error) {
        if (error instanceof DOMException && error.name === 'AbortError') return;
        setLoadError(getErrorMessage(error));
      } finally {
        if (!signal?.aborted) {
          setLoading(false);
        }
      }
    },
    [workspace.id]
  );

  useEffect(() => {
    const controller = new AbortController();
    loadMembers(controller.signal);
    return () => controller.abort();
  }, [loadMembers]);

  const handleInvite = async (event: FormEvent<HTMLFormElement>) => {
    event.preventDefault();
    setInviteError(null);
    setFieldErrors({});

    if (!inviteEmail.trim()) {
      setFieldErrors({ email: 'Email is required' });
      return;
    }

    setInviting(true);
    try {
      const added = await workspacesApi.addMember(workspace.id, {
        email: inviteEmail,
        role: inviteRole,
      });
      setMembers((prev) => [...prev, added]);
      setInviteEmail('');
      setInviteRole('MEMBER');
      notify('success', `Added ${added.email ?? added.userId} as ${added.role}.`);
    } catch (error) {
      if (error instanceof ApiClientError && Object.keys(error.fieldErrors).length > 0) {
        setFieldErrors(error.fieldErrors);
      }
      setInviteError(getErrorMessage(error));
    } finally {
      setInviting(false);
    }
  };

  const handleRoleChange = async (member: WorkspaceMember, newRole: WorkspaceRole) => {
    if (member.role === newRole) return;
    setUpdatingUserId(member.userId);
    try {
      const updated = await workspacesApi.updateMemberRole(workspace.id, member.userId, newRole);
      setMembers((prev) =>
        prev.map((item) => (item.userId === member.userId ? updated : item))
      );
      notify('success', `Updated role to ${updated.role}.`);
    } catch (error) {
      notify('error', getErrorMessage(error));
    } finally {
      setUpdatingUserId(null);
    }
  };

  const handleConfirmRemove = async () => {
    if (!removeTarget) return;
    setRemoving(true);
    try {
      await workspacesApi.removeMember(workspace.id, removeTarget.userId);
      const isSelf = removeTarget.userId === user?.id;
      setRemoveTarget(null);
      if (isSelf) {
        notify('info', `You left "${workspace.name}".`);
        navigate('/workspaces', { replace: true });
      } else {
        setMembers((prev) => prev.filter((item) => item.userId !== removeTarget.userId));
        notify('success', `Removed ${removeTarget.email ?? 'member'} from workspace.`);
      }
    } catch (error) {
      notify('error', getErrorMessage(error));
    } finally {
      setRemoving(false);
    }
  };

  const assignableRoles = isOwner
    ? ROLE_OPTIONS
    : ROLE_OPTIONS.filter((option) => option.value !== 'OWNER');

  return (
    <>
      <div className="page-header">
        <div>
          <h1>{workspace.name} — Members &amp; Roles</h1>
          <p className="text-muted">Manage workspace access and role-based permissions.</p>
        </div>
        <div className="page-header-actions">
          <button
            type="button"
            className="btn btn-secondary"
            onClick={() => loadMembers()}
            disabled={loading}
          >
            <RefreshCw size={15} className={loading ? 'spin' : ''} />
            Refresh
          </button>
          <AccountMenu />
        </div>
      </div>

      <div className={isAdminOrOwner ? 'two-col-grid' : ''}>
        <section className="card">
          <div className="card-header">
            <div className="header-with-count">
              <h2>Members</h2>
              <span className="badge badge-neutral">{members.length}</span>
            </div>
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
          ) : members.length === 0 ? (
            <div className="empty-state">
              <Users size={28} />
              <p>No members found.</p>
            </div>
          ) : (
            <div className="member-list">
              {members.map((member) => {
                const isSelf = member.userId === user?.id;
                const canEditRole =
                  isAdminOrOwner && (isOwner || member.role !== 'OWNER');
                const canRemove =
                  isSelf || (isAdminOrOwner && (isOwner || member.role !== 'OWNER'));

                return (
                  <div key={member.userId} className="member-row">
                    <div className="member-identity">
                      <div className="member-avatar" aria-hidden="true">
                        {getInitials(member.fullName ?? member.email)}
                      </div>
                      <div className="member-info">
                        <div className="member-name-row">
                          <strong className="member-name">
                            {member.fullName ?? 'Unknown user'}
                          </strong>
                          {isSelf && <span className="badge badge-neutral">You</span>}
                        </div>
                        <span className="member-sub" title={formatDateTime(member.joinedAt)}>
                          {member.email ?? member.userId} · Joined {formatDate(member.joinedAt)}
                        </span>
                      </div>
                    </div>

                    <div className="member-actions">
                      {canEditRole ? (
                        <CustomSelect
                          size="sm"
                          value={member.role}
                          disabled={updatingUserId === member.userId}
                          ariaLabel={`Role for ${member.email ?? member.userId}`}
                          options={assignableRoles}
                          onChange={(newRole) => handleRoleChange(member, newRole)}
                        />
                      ) : (
                        <span className={`badge badge-role-${member.role.toLowerCase()}`}>
                          {member.role}
                        </span>
                      )}

                      {canRemove && (
                        <button
                          type="button"
                          className="btn btn-danger-ghost btn-sm"
                          onClick={() => setRemoveTarget(member)}
                          title={isSelf ? 'Leave workspace' : 'Remove member'}
                        >
                          {isSelf ? <LogOut size={14} /> : <UserMinus size={14} />}
                          {isSelf ? 'Leave' : 'Remove'}
                        </button>
                      )}
                    </div>
                  </div>
                );
              })}
            </div>
          )}
        </section>

        {isAdminOrOwner && (
          <section className="card">
            <div className="card-header">
              <h2>Add Member</h2>
            </div>

            {inviteError && (
              <div className="alert alert-error" role="alert">
                <AlertCircle size={17} />
                <span>{inviteError}</span>
              </div>
            )}

            <form className="stack-form" onSubmit={handleInvite} noValidate>
              <div className="field">
                <label htmlFor="invite-email">Registered user email</label>
                <input
                  id="invite-email"
                  type="email"
                  className={`input ${fieldErrors.email ? 'input-error' : ''}`}
                  value={inviteEmail}
                  onChange={(e) => setInviteEmail(e.target.value)}
                  placeholder="teammate@example.com"
                  disabled={inviting}
                />
                {fieldErrors.email && <span className="field-error">{fieldErrors.email}</span>}
              </div>

              <div className="field">
                <label htmlFor="invite-role">Role</label>
                <CustomSelect
                  id="invite-role"
                  value={inviteRole}
                  options={assignableRoles}
                  disabled={inviting}
                  ariaLabel="Member role"
                  onChange={(role) => setInviteRole(role)}
                />
              </div>

              <button type="submit" className="btn btn-primary" disabled={inviting}>
                <UserPlus size={16} />
                {inviting ? 'Adding…' : 'Add Member'}
              </button>
            </form>
          </section>
        )}
      </div>

      <ConfirmDialog
        open={removeTarget !== null}
        title={removeTarget?.userId === user?.id ? 'Leave workspace?' : 'Remove member?'}
        description={
          removeTarget?.userId === user?.id
            ? `You will lose access to "${workspace.name}" unless an admin re-adds you.`
            : `Remove ${removeTarget?.email ?? 'this member'} from "${workspace.name}"?`
        }
        confirmLabel={removeTarget?.userId === user?.id ? 'Leave workspace' : 'Remove member'}
        busy={removing}
        onConfirm={handleConfirmRemove}
        onCancel={() => setRemoveTarget(null)}
      />
    </>
  );
}
