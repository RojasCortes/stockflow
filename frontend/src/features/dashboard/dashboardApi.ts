import { api } from '../../lib/api'
import type { Movement } from '../inventory/inventoryApi'
import type { Product } from '../products/productsApi'
import type { SaleSummary } from '../sales/salesApi'

export type Dashboard = {
  activeProducts: number
  lowStockProducts: number
  sales: number
  revenue: number
  salesByDay: { date: string; sales: number; revenue: number }[]
  lowStock: Product[]
  recentSales: SaleSummary[]
  recentMovements: Movement[]
}

export async function getDashboard(days: number, signal: AbortSignal) {
  // Days start at midnight where the person is.
  const zone = Intl.DateTimeFormat().resolvedOptions().timeZone
  const { data } = await api.get<Dashboard>('/api/dashboard', { params: { days, zone }, signal })
  return data
}
