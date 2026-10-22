let csrfToken = ''
export class ApiError extends Error {
  constructor(message: string, public status: number, public code: string) { super(message) }
}

export async function resetCsrf() {
  const response = await fetch('/api/auth/csrf', { credentials: 'same-origin', cache: 'no-store' })
  if (!response.ok) throw new Error('暂时无法连接服务，请稍后重试')
  csrfToken = (await response.json()).token
}

export async function api<T>(path: string, method = 'GET', body?: unknown, retry = true): Promise<T> {
  const mutation = !['GET', 'HEAD'].includes(method)
  if (mutation && !csrfToken) await resetCsrf()
  const response = await fetch(`/api${path}`, {
    method, credentials: 'same-origin', cache: 'no-store',
    headers: { ...(body === undefined ? {} : { 'Content-Type': 'application/json' }), ...(mutation ? { 'X-CSRF-TOKEN': csrfToken } : {}) },
    ...(body === undefined ? {} : { body: JSON.stringify(body) }),
  })
  const result = await response.json().catch(() => ({ message: '服务响应异常，请稍后重试' }))
  if (!response.ok) {
    if (result.code === 'CSRF_INVALID' && retry) { await resetCsrf(); return api<T>(path, method, body, false) }
    throw new ApiError(result.message ?? '操作失败，请重试', response.status, result.code ?? '')
  }
  return result as T
}
