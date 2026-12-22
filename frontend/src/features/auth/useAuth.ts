import { createContext, useContext } from 'react'
import type { User } from './authApi'

export type AuthState =
  | { status: 'loading' }
  | { status: 'unreachable' }
  | { status: 'signedOut'; expired: boolean }
  | { status: 'signedIn'; user: User }

type Auth = {
  state: AuthState
  signIn: (email: string, password: string) => Promise<void>
  signOut: () => void
  retry: () => void
}

export const AuthContext = createContext<Auth | null>(null)

export function useAuth() {
  const auth = useContext(AuthContext)
  if (!auth) throw new Error('useAuth must be used inside AuthProvider')
  return auth
}

export function useIsAdmin() {
  const { state } = useAuth()
  return state.status === 'signedIn' && state.user.role === 'ADMIN'
}
