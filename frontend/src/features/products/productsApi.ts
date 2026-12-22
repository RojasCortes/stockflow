import { api } from '../../lib/api'
import type { Page } from '../../lib/page'
import type { Category } from '../categories/categoriesApi'

export type Product = {
  id: number
  category: Category
  sku: string
  name: string
  price: number
  cost: number
  stock: number
  minStock: number
  active: boolean
}

export type ProductInput = {
  categoryId: number | null
  sku: string
  name: string
  price: number
  cost: number
  minStock: number
}

export type ProductQuery = {
  search?: string
  categoryId?: string
  active?: boolean
  lowStock?: boolean
  page: number
  size: number
}

export async function getProducts(params: ProductQuery, signal: AbortSignal) {
  const { data } = await api.get<Page<Product>>('/api/products', { params, signal })
  return data
}

export async function getProduct(id: string, signal: AbortSignal) {
  const { data } = await api.get<Product>(`/api/products/${id}`, { signal })
  return data
}

export async function saveProduct(id: number | null, input: ProductInput) {
  const { data } =
    id === null
      ? await api.post<Product>('/api/products', input)
      : await api.put<Product>(`/api/products/${id}`, input)
  return data
}

export async function setProductActive(id: number, active: boolean) {
  await (active ? api.post(`/api/products/${id}/activate`) : api.delete(`/api/products/${id}`))
}
