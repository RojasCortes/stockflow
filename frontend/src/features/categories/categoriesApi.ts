import { api } from '../../lib/api'

export type Category = { id: number; name: string }

export async function getCategories(signal: AbortSignal) {
  const { data } = await api.get<Category[]>('/api/categories', { signal })
  return data
}

export async function createCategory(name: string) {
  const { data } = await api.post<Category>('/api/categories', { name })
  return data
}
