import type { AuthResponse, ProblemDetailBody } from '../types/api';

const DEFAULT_TIMEOUT_MS = 15_000;
const UPLOAD_TIMEOUT_MS = 120_000;

export interface StoredSession {
  accessToken: string;
  refreshToken: string;
}

export class ApiClientError extends Error {
  readonly status: number;
  readonly title?: string;
  readonly detail: string;
  readonly fieldErrors: Record<string, string>;
  readonly isNetworkError: boolean;

  constructor(params: {
    status: number;
    title?: string;
    detail: string;
    fieldErrors?: Record<string, string>;
    isNetworkError?: boolean;
  }) {
    super(params.detail);
    this.name = 'ApiClientError';
    this.status = params.status;
    this.title = params.title;
    this.detail = params.detail;
    this.fieldErrors = params.fieldErrors ?? {};
    this.isNetworkError = Boolean(params.isNetworkError);
  }
}

export function getErrorMessage(error: unknown, fallback = 'Something went wrong'): string {
  if (error instanceof ApiClientError) {
    return error.detail;
  }
  if (error instanceof Error && error.message) {
    return error.message;
  }
  return fallback;
}

export function parseProblemDetail(
  status: number,
  body: unknown,
  fallbackDetail: string
): ApiClientError {
  if (body && typeof body === 'object') {
    const problem = body as ProblemDetailBody;
    const detail =
      typeof problem.detail === 'string' && problem.detail.trim().length > 0
        ? problem.detail
        : typeof problem.title === 'string' && problem.title.trim().length > 0
          ? problem.title
          : fallbackDetail;

    const fieldErrors: Record<string, string> = {};
    if (problem.errors && typeof problem.errors === 'object') {
      for (const [key, value] of Object.entries(problem.errors)) {
        if (typeof value === 'string') {
          fieldErrors[key] = value;
        }
      }
    }

    return new ApiClientError({
      status: typeof problem.status === 'number' ? problem.status : status,
      title: typeof problem.title === 'string' ? problem.title : undefined,
      detail,
      fieldErrors,
    });
  }

  return new ApiClientError({
    status,
    detail: fallbackDetail,
  });
}

export interface ApiClientDeps {
  baseUrl: string;
  fetchImpl: typeof fetch;
  getSession: () => StoredSession | null;
  onSessionUpdated: (auth: AuthResponse) => void;
  onSessionExpired: () => void;
}

const defaultBaseUrl =
  typeof import.meta !== 'undefined' && import.meta.env?.VITE_API_BASE_URL
    ? String(import.meta.env.VITE_API_BASE_URL).replace(/\/+$/, '')
    : '';

export function createApiClient(deps: ApiClientDeps) {
  let refreshPromise: Promise<StoredSession | null> | null = null;

  async function refreshSessionSingleFlight(): Promise<StoredSession | null> {
    if (refreshPromise) {
      return refreshPromise;
    }

    const current = deps.getSession();
    if (!current?.refreshToken) {
      return null;
    }

    refreshPromise = (async () => {
      try {
        const response = await executeFetch('/api/v1/auth/refresh', {
          method: 'POST',
          headers: { 'Content-Type': 'application/json' },
          body: JSON.stringify({ refreshToken: current.refreshToken }),
        });

        if (!response.ok) {
          deps.onSessionExpired();
          return null;
        }

        const auth = (await response.json()) as AuthResponse;
        deps.onSessionUpdated(auth);
        return {
          accessToken: auth.accessToken,
          refreshToken: auth.refreshToken,
        };
      } catch {
        return null;
      } finally {
        refreshPromise = null;
      }
    })();

    return refreshPromise;
  }

  async function executeFetch(
    path: string,
    init: RequestInit & { timeoutMs?: number } = {}
  ): Promise<Response> {
    const { timeoutMs = DEFAULT_TIMEOUT_MS, signal: callerSignal, ...fetchInit } = init;
    const controller = new AbortController();
    const timer = setTimeout(() => controller.abort(), timeoutMs);

    const onCallerAbort = () => controller.abort();
    if (callerSignal) {
      if (callerSignal.aborted) {
        clearTimeout(timer);
        throw new DOMException('Aborted', 'AbortError');
      }
      callerSignal.addEventListener('abort', onCallerAbort, { once: true });
    }

    try {
      return await deps.fetchImpl(`${deps.baseUrl}${path}`, {
        ...fetchInit,
        signal: controller.signal,
      });
    } catch (error) {
      if (error instanceof DOMException && error.name === 'AbortError') {
        if (callerSignal?.aborted) {
          throw error;
        }
        throw new ApiClientError({
          status: 408,
          detail: 'Request timed out. Please check your connection and try again.',
          isNetworkError: true,
        });
      }
      throw new ApiClientError({
        status: 0,
        detail: 'Unable to reach WorkPilot server. Make sure the backend is running.',
        isNetworkError: true,
      });
    } finally {
      clearTimeout(timer);
      if (callerSignal) {
        callerSignal.removeEventListener('abort', onCallerAbort);
      }
    }
  }

  async function fetchWithAuth(
    path: string,
    options: RequestInit & { auth?: boolean; timeoutMs?: number } = {}
  ): Promise<Response> {
    const { auth = true, headers: rawHeaders, ...rest } = options;

    const buildHeaders = (accessToken?: string): Headers => {
      const headers = new Headers(rawHeaders);
      if (auth && accessToken) {
        headers.set('Authorization', `Bearer ${accessToken}`);
      }
      return headers;
    };

    const session = auth ? deps.getSession() : null;
    let response = await executeFetch(path, {
      ...rest,
      headers: buildHeaders(session?.accessToken),
    });

    if (auth && response.status === 401 && session?.refreshToken) {
      const refreshed = await refreshSessionSingleFlight();
      if (refreshed) {
        response = await executeFetch(path, {
          ...rest,
          headers: buildHeaders(refreshed.accessToken),
        });
      }
    }

    if (!response.ok) {
      if (auth && response.status === 401) {
        deps.onSessionExpired();
      }
      throw await extractError(response);
    }

    return response;
  }

  async function extractError(response: Response): Promise<ApiClientError> {
    const fallback = defaultStatusMessage(response.status);
    const contentType = response.headers.get('content-type') ?? '';
    if (contentType.includes('json')) {
      try {
        const body: unknown = await response.json();
        return parseProblemDetail(response.status, body, fallback);
      } catch {
        return new ApiClientError({ status: response.status, detail: fallback });
      }
    }
    return new ApiClientError({ status: response.status, detail: fallback });
  }

  return {
    async requestJson<T>(
      path: string,
      options: RequestInit & { auth?: boolean; timeoutMs?: number } = {}
    ): Promise<T> {
      const headers = new Headers(options.headers);
      if (options.body && !(options.body instanceof FormData) && !headers.has('Content-Type')) {
        headers.set('Content-Type', 'application/json');
      }
      const timeoutMs =
        options.timeoutMs ?? (options.body instanceof FormData ? UPLOAD_TIMEOUT_MS : DEFAULT_TIMEOUT_MS);

      const response = await fetchWithAuth(path, { ...options, headers, timeoutMs });
      if (response.status === 204) {
        return undefined as T;
      }
      return (await response.json()) as T;
    },

    async downloadFile(
      path: string,
      fallbackFilename: string,
      signal?: AbortSignal
    ): Promise<{ blob: Blob; filename: string }> {
      const response = await fetchWithAuth(path, { method: 'GET', signal, timeoutMs: UPLOAD_TIMEOUT_MS });
      const blob = await response.blob();
      const disposition = response.headers.get('content-disposition');
      const filename = parseContentDispositionFilename(disposition) ?? fallbackFilename;
      return { blob, filename };
    },
  };
}

function defaultStatusMessage(status: number): string {
  switch (status) {
    case 400:
      return 'Invalid request. Please check your input.';
    case 401:
      return 'Your session has expired. Please sign in again.';
    case 403:
      return 'You do not have permission to perform this action.';
    case 404:
      return 'The requested resource was not found.';
    case 409:
      return 'This resource already exists or conflicts with an existing record.';
    case 413:
      return 'The uploaded file exceeds the 25 MB limit.';
    case 502:
    case 503:
      return 'A backing service (storage or database) is temporarily unavailable.';
    default:
      return `Request failed with status ${status}.`;
  }
}

export function parseContentDispositionFilename(header: string | null): string | null {
  if (!header) return null;
  const utf8Match = /filename\*=UTF-8''([^;\n]+)/i.exec(header);
  if (utf8Match?.[1]) {
    try {
      return decodeURIComponent(utf8Match[1].trim());
    } catch {
      return utf8Match[1].trim();
    }
  }
  const plainMatch = /filename="?([^";\n]+)"?/i.exec(header);
  return plainMatch?.[1]?.trim() ?? null;
}

const SESSION_STORAGE_KEY = 'workpilot.session.v1';

export function readStoredSession(): StoredSession | null {
  if (typeof window === 'undefined') return null;
  try {
    const raw = window.localStorage.getItem(SESSION_STORAGE_KEY);
    if (!raw) return null;
    const parsed = JSON.parse(raw) as Partial<StoredSession>;
    if (typeof parsed.accessToken === 'string' && typeof parsed.refreshToken === 'string') {
      return { accessToken: parsed.accessToken, refreshToken: parsed.refreshToken };
    }
    return null;
  } catch {
    return null;
  }
}

export function writeStoredSession(session: StoredSession | null): void {
  if (typeof window === 'undefined') return;
  try {
    if (!session) {
      window.localStorage.removeItem(SESSION_STORAGE_KEY);
    } else {
      window.localStorage.setItem(SESSION_STORAGE_KEY, JSON.stringify(session));
    }
  } catch {
    // Ignore storage quota / private-mode errors gracefully
  }
}

type SessionListener = (auth: AuthResponse | null) => void;
const listeners = new Set<SessionListener>();

export function subscribeSessionEvents(listener: SessionListener): () => void {
  listeners.add(listener);
  return () => {
    listeners.delete(listener);
  };
}

export const apiClient = createApiClient({
  baseUrl: defaultBaseUrl,
  fetchImpl: (...args) => fetch(...args),
  getSession: readStoredSession,
  onSessionUpdated: (auth) => {
    writeStoredSession({ accessToken: auth.accessToken, refreshToken: auth.refreshToken });
    listeners.forEach((listener) => listener(auth));
  },
  onSessionExpired: () => {
    writeStoredSession(null);
    listeners.forEach((listener) => listener(null));
  },
});
