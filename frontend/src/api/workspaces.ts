import type {
  AddWorkspaceMemberPayload,
  CreateWorkspacePayload,
  WorkspaceMember,
  WorkspaceRole,
  WorkspaceSummary,
} from '../types/api';
import { apiClient } from './client';

export const workspacesApi = {
  list(signal?: AbortSignal): Promise<WorkspaceSummary[]> {
    return apiClient.requestJson<WorkspaceSummary[]>('/api/v1/workspaces', {
      method: 'GET',
      signal,
    });
  },

  create(payload: CreateWorkspacePayload): Promise<WorkspaceSummary> {
    return apiClient.requestJson<WorkspaceSummary>('/api/v1/workspaces', {
      method: 'POST',
      body: JSON.stringify({
        name: payload.name.trim(),
        slug: payload.slug?.trim() ? payload.slug.trim() : undefined,
      }),
    });
  },

  get(workspaceId: string, signal?: AbortSignal): Promise<WorkspaceSummary> {
    return apiClient.requestJson<WorkspaceSummary>(`/api/v1/workspaces/${workspaceId}`, {
      method: 'GET',
      signal,
    });
  },

  listMembers(workspaceId: string, signal?: AbortSignal): Promise<WorkspaceMember[]> {
    return apiClient.requestJson<WorkspaceMember[]>(`/api/v1/workspaces/${workspaceId}/members`, {
      method: 'GET',
      signal,
    });
  },

  addMember(workspaceId: string, payload: AddWorkspaceMemberPayload): Promise<WorkspaceMember> {
    return apiClient.requestJson<WorkspaceMember>(`/api/v1/workspaces/${workspaceId}/members`, {
      method: 'POST',
      body: JSON.stringify({
        email: payload.email.trim(),
        role: payload.role,
      }),
    });
  },

  updateMemberRole(
    workspaceId: string,
    memberUserId: string,
    role: WorkspaceRole
  ): Promise<WorkspaceMember> {
    return apiClient.requestJson<WorkspaceMember>(
      `/api/v1/workspaces/${workspaceId}/members/${memberUserId}`,
      {
        method: 'PATCH',
        body: JSON.stringify({ role }),
      }
    );
  },

  removeMember(workspaceId: string, memberUserId: string): Promise<void> {
    return apiClient.requestJson<void>(
      `/api/v1/workspaces/${workspaceId}/members/${memberUserId}`,
      {
        method: 'DELETE',
      }
    );
  },
};
