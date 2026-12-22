import { api } from '../../lib/api'
import type { Page } from '../../lib/page'

export type SaleStatus = 'COMPLETED' | 'CANCELLED'

export type SaleSummary = {
  id: number
  /** Null for a walk-in sale. */
  customerId: number | null
  customerName: string | null
  userName: string
  total: number
  status: SaleStatus
  createdAt: string
}

export type SaleItem = {
  productId: number
  sku: string
  productName: string
  quantity: number
  unitPrice: number
  subtotal: number
}

export type Sale = SaleSummary & { items: SaleItem[] }

type SaleQuery = { customerId?: string; status?: string; page: number; size: number }

export async function getSales(params: SaleQuery, signal: AbortSignal) {
  const { data } = await api.get<Page<SaleSummary>>('/api/sales', { params, signal })
  return data
}

export async function getSale(id: string, signal: AbortSignal) {
  const { data } = await api.get<Sale>(`/api/sales/${id}`, { signal })
  return data
}

export async function createSale(input: {
  customerId: number | null
  items: { productId: number; quantity: number }[]
}) {
  const { data } = await api.post<Sale>('/api/sales', input)
  return data
}

export async function cancelSale(id: number) {
  const { data } = await api.post<Sale>(`/api/sales/${id}/cancel`)
  return data
}
