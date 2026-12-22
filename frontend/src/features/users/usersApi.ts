import { api } from '../../lib/api'
import type { User } from '../auth/authApi'

export type Account = User & { active: boolean }

export async function getUsers(signal: AbortSignal) {
  const { data } = await api.get<Account[]>('/api/users', { signal })
  return data
}

type AccountInput = { name: string; role: User['role']; password: string }

export async function createUser(input: AccountInput & { email: string }) {
  const { data } = await api.post<Account>('/api/users', input)
  return data
}

/** An empty password keeps the current one. */
export async function updateUser(id: number, input: AccountInput & { active: boolean }) {
  const { data } = await api.put<Account>(`/api/users/${id}`, { ...input, password: input.password || null })
  return data
}
