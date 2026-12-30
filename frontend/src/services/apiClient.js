const API_BASE_URL = (import.meta.env.VITE_API_BASE_URL || '/api').replace(/\/$/, '');

let inMemoryAccessToken = null;
let refreshInFlight = null;
let onUnauthorizedCallback = null;

export function setAccessToken(token) {
  inMemoryAccessToken = token || null;
}

export function getAccessToken() {
  return inMemoryAccessToken;
}

export function setOnUnauthorized(handler) {
  onUnauthorizedCallback = handler;
}

export class ApiError extends Error {
  constructor(message, status, code, fieldErrors = null) {
    super(message);
    this.name = 'ApiError';
    this.status = status;
    this.code = code;
    this.fieldErrors = fieldErrors;
  }
}

async function parseErrorResponse(response) {
  try {
    const data = await response.json();
    return new ApiError(
      data?.message || `Request failed with status ${response.status}.`,
      response.status,
      data?.code || 'REQUEST_FAILED',
      data?.fieldErrors || null
    );
  } catch {
    return new ApiError(
      `Request failed with status ${response.status}.`,
      response.status,
      'REQUEST_FAILED'
    );
  }
}

export async function refreshAccessToken() {
  if (refreshInFlight) {
    return refreshInFlight;
  }
  refreshInFlight = (async () => {
    const response = await fetch(`${API_BASE_URL}/auth/refresh`, {
      method: 'POST',
      credentials: 'include',
      headers: { Accept: 'application/json' },
    });
    if (!response.ok) {
      setAccessToken(null);
      return null;
    }
    const data = await response.json();
    setAccessToken(data.accessToken);
    return data;
  })().finally(() => {
    refreshInFlight = null;
  });
  return refreshInFlight;
}

export async function apiRequest(path, options = {}, { skipAuthRefresh = false } = {}) {
  const { method = 'GET', body, headers = {} } = options;

  const requestHeaders = {
    Accept: 'application/json',
    ...headers,
  };
  if (body !== undefined) {
    requestHeaders['Content-Type'] = 'application/json';
  }
  if (inMemoryAccessToken) {
    requestHeaders.Authorization = `Bearer ${inMemoryAccessToken}`;
  }

  let response = await fetch(`${API_BASE_URL}${path}`, {
    method,
    credentials: 'include',
    headers: requestHeaders,
    body: body !== undefined ? JSON.stringify(body) : undefined,
  });

  if (response.status === 401 && !skipAuthRefresh && !path.startsWith('/auth/')) {
    const refreshed = await refreshAccessToken();
    if (refreshed?.accessToken) {
      requestHeaders.Authorization = `Bearer ${refreshed.accessToken}`;
      response = await fetch(`${API_BASE_URL}${path}`, {
        method,
        credentials: 'include',
        headers: requestHeaders,
        body: body !== undefined ? JSON.stringify(body) : undefined,
      });
    } else if (onUnauthorizedCallback) {
      onUnauthorizedCallback();
    }
  }

  if (!response.ok) {
    throw await parseErrorResponse(response);
  }

  if (response.status === 204) {
    return null;
  }
  return response.json();
}
