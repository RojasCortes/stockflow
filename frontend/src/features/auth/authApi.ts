import { api } from '../../lib/api'

export type User = {
  id: number
  name: string
  email: string
  role: 'ADMIN' | 'EMPLOYEE'
}

type LoginResponse = { accessToken: string; expiresAt: string; user: User }

export async function login(email: string, password: string) {
  const { data } = await api.post<LoginResponse>('/api/auth/login', { email, password })
  return data
}

export async function getCurrentUser(signal: AbortSignal) {
  const { data } = await api.get<User>('/api/auth/me', { signal })
  return data
}
