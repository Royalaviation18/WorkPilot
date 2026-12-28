import { describe, expect, it, vi } from 'vitest';
import {
  ApiClientError,
  createApiClient,
  parseContentDispositionFilename,
  parseProblemDetail,
  type StoredSession,
} from './client';
import type { AuthResponse } from '../types/api';

describe('parseProblemDetail', () => {
  it('extracts RFC 7807 detail and field validation errors', () => {
    const error = parseProblemDetail(
      400,
      {
        status: 400,
        title: 'Bad Request',
        detail: 'Request validation failed',
        errors: { email: 'Email must be valid', password: 'Password must be between 8 and 128 characters' },
      },
      'Fallback'
    );

    expect(error).toBeInstanceOf(ApiClientError);
    expect(error.status).toBe(400);
    expect(error.detail).toBe('Request validation failed');
    expect(error.fieldErrors).toEqual({
      email: 'Email must be valid',
      password: 'Password must be between 8 and 128 characters',
    });
  });

  it('falls back cleanly when body is missing or malformed', () => {
    const error = parseProblemDetail(502, null, 'Object storage unavailable');
    expect(error.status).toBe(502);
    expect(error.detail).toBe('Object storage unavailable');
    expect(error.fieldErrors).toEqual({});
  });
});

describe('parseContentDispositionFilename', () => {
  it('extracts quoted and RFC 5987 filenames', () => {
    expect(parseContentDispositionFilename('attachment; filename="architecture.pdf"')).toBe('architecture.pdf');
    expect(parseContentDispositionFilename("attachment; filename*=UTF-8''my%20notes.md")).toBe('my notes.md');
    expect(parseContentDispositionFilename(null)).toBeNull();
  });
});

describe('createApiClient single-flight refresh', () => {
  it('coalesces concurrent 401 responses into a single refresh call and retries requests', async () => {
    let session: StoredSession | null = {
      accessToken: 'expired-access',
      refreshToken: 'initial-refresh',
    };
    const expiredCalls = vi.fn();
    let refreshCount = 0;

    const fetchMock = vi.fn(async (input: RequestInfo | URL, init?: RequestInit) => {
      const url = String(input);
      const authHeader = new Headers(init?.headers).get('Authorization');

      if (url === '/api/v1/auth/refresh') {
        refreshCount++;
        const authResponse: AuthResponse = {
          tokenType: 'Bearer',
          accessToken: 'fresh-access',
          expiresInSeconds: 900,
          refreshToken: 'rotated-refresh',
          user: {
            id: 'user-1',
            email: 'rohit@example.com',
            fullName: 'Rohit',
            status: 'ACTIVE',
            createdAt: '2026-12-28T00:00:00Z',
          },
        };
        return new Response(JSON.stringify(authResponse), {
          status: 200,
          headers: { 'Content-Type': 'application/json' },
        });
      }

      if (authHeader === 'Bearer expired-access') {
        return new Response(null, { status: 401 });
      }

      if (authHeader === 'Bearer fresh-access') {
        return new Response(JSON.stringify({ ok: true, path: url }), {
          status: 200,
          headers: { 'Content-Type': 'application/json' },
        });
      }

      return new Response(null, { status: 401 });
    });

    const client = createApiClient({
      baseUrl: '',
      fetchImpl: fetchMock,
      getSession: () => session,
      onSessionUpdated: (auth) => {
        session = { accessToken: auth.accessToken, refreshToken: auth.refreshToken };
      },
      onSessionExpired: expiredCalls,
    });

    const [resA, resB] = await Promise.all([
      client.requestJson<{ ok: boolean; path: string }>('/api/v1/workspaces'),
      client.requestJson<{ ok: boolean; path: string }>('/api/v1/users/me'),
    ]);

    expect(refreshCount).toBe(1);
    expect(expiredCalls).not.toHaveBeenCalled();
    expect(resA).toEqual({ ok: true, path: '/api/v1/workspaces' });
    expect(resB).toEqual({ ok: true, path: '/api/v1/users/me' });
    expect(session).toEqual({ accessToken: 'fresh-access', refreshToken: 'rotated-refresh' });
  });
});
