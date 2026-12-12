const configuredUrl = import.meta.env.WXT_API_BASE_URL || 'http://127.0.0.1:8080';
const apiUrl = new URL(configuredUrl);
if (apiUrl.protocol !== 'https:' && !(apiUrl.protocol === 'http:' &&
    ['127.0.0.1', 'localhost'].includes(apiUrl.hostname))) {
  throw new Error('ClemenTime API requires HTTPS outside local development');
}

export class ApiError extends Error {
  constructor(readonly status: number, message: string) { super(message); }
}

export async function apiRequest(path: string, method: 'GET' | 'POST' | 'DELETE',
    body?: unknown, bearer?: string): Promise<unknown> {
  const response = await fetch(new URL(path, apiUrl), {
    method,
    headers: {
      Accept: 'application/json',
      ...(body === undefined ? {} : { 'Content-Type': 'application/json' }),
      ...(bearer ? { Authorization: `Bearer ${bearer}` } : {}),
    },
    body: body === undefined ? undefined : JSON.stringify(body),
    cache: 'no-store',
  });
  if (!response.ok) {
    throw new ApiError(response.status, response.status === 401
      ? 'Sign-in was not accepted. Create your account on Android first, then retry.'
      : `Request failed (${response.status}).`);
  }
  return response.status === 204 ? null : response.json() as Promise<unknown>;
}

export function object(value: unknown): Record<string, unknown> {
  if (typeof value !== 'object' || value === null || Array.isArray(value)) throw new Error('Invalid server response');
  return value as Record<string, unknown>;
}

export function stringField(value: Record<string, unknown>, key: string): string {
  if (typeof value[key] !== 'string') throw new Error('Invalid server response');
  return value[key] as string;
}
