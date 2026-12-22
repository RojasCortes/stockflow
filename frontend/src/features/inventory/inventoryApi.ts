import { api } from '../../lib/api'
import type { Page } from '../../lib/page'

export const movementTypes = ['IN', 'OUT', 'ADJUSTMENT'] as const
export type MovementType = (typeof movementTypes)[number]

export type Movement = {
  id: number
  productId: number
  sku: string
  productName: string
  type: MovementType
  /** Signed change in stock. */
  quantity: number
  saleId: number | null
  note: string | null
  userName: string
  createdAt: string
}

type MovementQuery = { productId?: string; type?: string; page: number; size: number }

export async function getMovements(params: MovementQuery, signal: AbortSignal) {
  const { data } = await api.get<Page<Movement>>('/api/stock-movements', { params, signal })
  return data
}

/** For ADJUSTMENT, `quantity` is the number of units counted. */
export async function recordMovement(input: {
  productId: number
  type: MovementType
  quantity: number
  note: string
}) {
  const { data } = await api.post<Movement>('/api/stock-movements', input)
  return data
}
