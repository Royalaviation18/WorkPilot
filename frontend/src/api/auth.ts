import type { AuthResponse, LoginPayload, RegisterPayload, UserProfile } from '../types/api';
import { apiClient } from './client';

export const authApi = {
  register(payload: RegisterPayload): Promise<AuthResponse> {
    return apiClient.requestJson<AuthResponse>('/api/v1/auth/register', {
      method: 'POST',
      auth: false,
      body: JSON.stringify(payload),
    });
  },

  login(payload: LoginPayload): Promise<AuthResponse> {
    return apiClient.requestJson<AuthResponse>('/api/v1/auth/login', {
      method: 'POST',
      auth: false,
      body: JSON.stringify(payload),
    });
  },

  logout(refreshToken: string): Promise<void> {
    return apiClient.requestJson<void>('/api/v1/auth/logout', {
      method: 'POST',
      auth: false,
      body: JSON.stringify({ refreshToken }),
    });
  },

  getCurrentUser(signal?: AbortSignal): Promise<UserProfile> {
    return apiClient.requestJson<UserProfile>('/api/v1/users/me', {
      method: 'GET',
      signal,
    });
  },

  updateProfile(fullName: string): Promise<UserProfile> {
    return apiClient.requestJson<UserProfile>('/api/v1/users/me', {
      method: 'PATCH',
      body: JSON.stringify({ fullName }),
    });
  },

  changePassword(currentPassword: string, newPassword: string): Promise<void> {
    return apiClient.requestJson<void>('/api/v1/users/me/password', {
      method: 'POST',
      body: JSON.stringify({ currentPassword, newPassword }),
    });
  },
};
