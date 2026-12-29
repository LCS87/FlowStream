export type Session = { token: string; subject?: string; organizationId?: string; roles: string[] }

const KEY = 'flowstream_token'

export function getToken(): string | null {
  return localStorage.getItem(KEY)
}

export function setToken(token: string) {
  localStorage.setItem(KEY, token.trim())
}

export function clearToken() {
  localStorage.removeItem(KEY)
}

function decodePayload(token: string): any {
  const part = token.split('.')[1]
  if (!part) return {}
  const base = part.replace(/-/g, '+').replace(/_/g, '/')
  const padded = base + '='.repeat((4 - (base.length % 4)) % 4)
  return JSON.parse(atob(padded))
}

export function getSession(): Session | null {
  const token = getToken()
  if (!token) return null
  try {
    const p = decodePayload(token)
    const roles = Array.isArray(p.roles) ? p.roles : (p.realm_access?.roles ?? [])
    return { token, subject: p.sub, organizationId: p.organization_id, roles }
  } catch {
    return { token, roles: [] }
  }
}

export function hasRole(session: Session | null, ...roles: string[]) {
  if (!session) return false
  return roles.some(r => session.roles.includes(r))
}
