import type { Account } from './types'

export const roleNames: Record<Account['role'], string> = { CUSTOMER: '顾客', MERCHANT: '商家', ADMIN: '管理员' }
export function roleHome(role: Account['role']) {
  return role === 'ADMIN' ? '/admin' : role === 'MERCHANT' ? '/seller' : '/'
}
