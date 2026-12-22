import { api } from '../../lib/api'
import type { Page } from '../../lib/page'

export type Customer = { id: number; name: string; email: string | null; document: string | null }
export type CustomerInput = { name: string; email: string; document: string }

export async function getCustomers(params: { search?: string; page: number; size: number }, signal: AbortSignal) {
  const { data } = await api.get<Page<Customer>>('/api/customers', { params, signal })
  return data
}

export async function getCustomer(id: string, signal: AbortSignal) {
  const { data } = await api.get<Customer>(`/api/customers/${id}`, { signal })
  return data
}

export async function saveCustomer(id: number | null, input: CustomerInput) {
  const { data } =
    id === null
      ? await api.post<Customer>('/api/customers', input)
      : await api.put<Customer>(`/api/customers/${id}`, input)
  return data
}

// For SearchPicker.
export const searchCustomers = (search: string, signal: AbortSignal) =>
  getCustomers({ search: search || undefined, page: 0, size: 8 }, signal)

export const describeCustomer = (customer: Customer) => ({
  label: customer.name,
  description: [customer.document, customer.email].filter(Boolean).join(' · ') || undefined,
})
