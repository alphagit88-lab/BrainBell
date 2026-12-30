export type Admin = { id: number; name: string; email: string }

export class ApiError extends Error {
  status: number

  constructor(status: number, message: string) {
    super(message)
    this.status = status
  }
}

/** Calls the backend and returns its `data`. Throws an ApiError with text that can be shown as it is. */
export async function api<T = void>(path: string, method = 'GET', body?: unknown): Promise<T> {
  let response: Response
  try {
    if (method !== 'GET') await fetch('/sanctum/csrf-cookie')
    response = await fetch(`/api/v1/admin/${path}`, {
      method,
      headers: { Accept: 'application/json', 'Content-Type': 'application/json', 'X-XSRF-TOKEN': csrfToken() },
      body: body === undefined ? undefined : JSON.stringify(body),
    })
  } catch {
    throw new ApiError(0, 'Cannot reach the server. Check your internet and try again.')
  }

  const json = await response.json().catch(() => null)
  if (!response.ok) {
    const [firstError] = Object.values<string[]>(json?.errors ?? {}).flat() // `message` adds "(and 2 more errors)"
    throw new ApiError(response.status, messageFor(response.status, firstError ?? json?.message))
  }
  return json?.data
}

function messageFor(status: number, message?: string) {
  if (status === 429) return 'Too many tries. Please wait a minute.'
  if (status === 401 || status === 419) return 'You are logged out. Log in again in a new tab, then try again here.'
  if (status === 403 || status === 409 || status === 422) return message ?? 'This is not allowed.'
  return 'Something went wrong. Please try again.'
}

function csrfToken() {
  const cookie = document.cookie.split('; ').find((it) => it.startsWith('XSRF-TOKEN='))
  return decodeURIComponent(cookie?.slice('XSRF-TOKEN='.length) ?? '')
}

export const dateTime = (value: string | null) =>
  value ? new Date(value).toLocaleString(undefined, { dateStyle: 'medium', timeStyle: 'short' }) : '-'
