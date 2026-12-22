import { render, screen } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { AxiosError, type InternalAxiosRequestConfig } from 'axios'
import { expect, test } from 'vitest'
import App from './App'
import type { User } from './features/auth/authApi'
import { api } from './lib/api'
import { saveLanguage, type Language } from './lib/language'
import { saveToken } from './lib/session'

type Reply = { status?: number; body: unknown }

/** Opens the app at `path` against a fake API and returns the requests it receives. */
function open(path: string, replies: Record<string, Reply>, role?: User['role'], language: Language = 'en') {
  const requests: InternalAxiosRequestConfig[] = []
  saveLanguage(language)
  if (role) {
    saveToken('test-token')
    replies['GET /api/auth/me'] = { body: { id: 1, name: 'Ana', email: 'ana@example.com', role } }
  }
  api.defaults.adapter = async (config) => {
    requests.push(config)
    const { status = 200, body } = replies[`${config.method?.toUpperCase()} ${config.url}`] ?? { status: 404, body: {} }
    const response = { data: body, status, statusText: '', headers: {}, config }
    if (status >= 400) throw new AxiosError('Refused', undefined, config, undefined, response)
    return response
  }
  window.history.pushState(null, '', path)
  render(<App />)
  return requests
}

const page = (items: unknown[]) => ({ body: { items, page: 0, size: 10, totalItems: items.length, totalPages: 1 } })
const hammer = { id: 7, sku: 'HAM', name: 'Hammer', price: 18.5, stock: 3, minStock: 1, active: true }

async function signIn() {
  await userEvent.type(await screen.findByLabelText('Email'), 'ana@example.com')
  await userEvent.type(screen.getByLabelText('Password'), 'wrong')
  await userEvent.click(screen.getByRole('button', { name: 'Sign in' }))
}

test('a wrong password and a blocked account show different messages', async () => {
  const replies: Record<string, Reply> = { 'POST /api/auth/login': { status: 401, body: {} } }
  open('/login', replies)
  await signIn()
  expect(await screen.findByText(/incorrect email or password/i)).toBeTruthy()

  replies['POST /api/auth/login'] = { status: 429, body: {} }
  await userEvent.click(screen.getByRole('button', { name: 'Sign in' }))
  expect(await screen.findByText(/too many failed attempts/i)).toBeTruthy()
})

test('sends visitors without a session to the sign-in page', async () => {
  open('/sales', {})
  await screen.findByLabelText('Email')
  expect(window.location.pathname).toBe('/login')
})

test('employees cannot open the users page', async () => {
  open('/users', {}, 'EMPLOYEE')
  await screen.findByRole('heading', { name: 'Dashboard' })
  expect(window.location.pathname).toBe('/dashboard')
  expect(screen.queryByRole('link', { name: 'Users' })).toBeNull()
})

test('asks the API for errors in the chosen language', async () => {
  const requests = open('/customers', { 'GET /api/customers': page([]) }, 'EMPLOYEE', 'es')
  await screen.findByText('Todavía no hay clientes')
  expect(requests.at(-1)?.headers['Accept-Language']).toBe('es')
})

test('registers a sale and shows a stock error on its product', async () => {
  const replies: Record<string, Reply> = {
    'GET /api/products': page([hammer]),
    'GET /api/customers': page([]),
    'POST /api/sales': { status: 409, body: { errors: { 'items[0].quantity': 'Only 1 left' } } },
  }
  const requests = open('/sales/new', replies, 'EMPLOYEE')
  const picker = await screen.findByLabelText('Add a product')
  for (let i = 0; i < 2; i++) {
    await userEvent.type(picker, 'ham')
    await userEvent.click(await screen.findByRole('option', { name: /Hammer/ }))
  }
  await screen.findAllByText('$37.00')

  await userEvent.click(screen.getByRole('button', { name: 'Complete sale' }))
  expect(await screen.findByText('Only 1 left')).toBeTruthy()
  expect(JSON.parse(requests.at(-1)?.data)).toEqual({ customerId: null, items: [{ productId: 7, quantity: 2 }] })

  const sale = { id: 31, customerId: null, customerName: null, userName: 'Ana', total: 37, status: 'COMPLETED', createdAt: '2026-01-05T10:00:00Z', items: [] }
  replies['POST /api/sales'] = { body: sale }
  replies['GET /api/sales/31'] = { body: sale }
  await userEvent.click(screen.getByRole('button', { name: 'Complete sale' }))
  await screen.findByRole('heading', { name: 'Sale #31' })
  // Only administrators can cancel.
  expect(screen.queryByRole('button', { name: 'Cancel sale' })).toBeNull()
})
