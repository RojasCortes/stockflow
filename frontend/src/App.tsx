import { lazy } from 'react'
import { BrowserRouter, Navigate, Route, Routes } from 'react-router-dom'
import { AuthProvider } from './features/auth/AuthProvider'
import { LoginPage } from './features/auth/LoginPage'
import { RequireAdmin } from './features/auth/RequireAdmin'
import { RequireAuth } from './features/auth/RequireAuth'
import { I18nProvider } from './i18n/I18nProvider'
import { AppLayout } from './layout/AppLayout'
import { UiProviders } from './theme/UiProviders'

// Each page downloads when it is first opened.
const DashboardPage = lazy(() => import('./features/dashboard/DashboardPage').then((m) => ({ default: m.DashboardPage })))
const SalesPage = lazy(() => import('./features/sales/SalesPage').then((m) => ({ default: m.SalesPage })))
const NewSalePage = lazy(() => import('./features/sales/NewSalePage').then((m) => ({ default: m.NewSalePage })))
const SalePage = lazy(() => import('./features/sales/SalePage').then((m) => ({ default: m.SalePage })))
const ProductsPage = lazy(() => import('./features/products/ProductsPage').then((m) => ({ default: m.ProductsPage })))
const InventoryPage = lazy(() => import('./features/inventory/InventoryPage').then((m) => ({ default: m.InventoryPage })))
const CustomersPage = lazy(() => import('./features/customers/CustomersPage').then((m) => ({ default: m.CustomersPage })))
const CustomerPage = lazy(() => import('./features/customers/CustomerPage').then((m) => ({ default: m.CustomerPage })))
const UsersPage = lazy(() => import('./features/users/UsersPage').then((m) => ({ default: m.UsersPage })))
const StatusPage = lazy(() => import('./features/status/StatusPage').then((m) => ({ default: m.StatusPage })))

export default function App() {
  return (
    <BrowserRouter>
      <I18nProvider>
        <UiProviders>
          <AuthProvider>
            <Routes>
              <Route path="/login" element={<LoginPage />} />
              <Route element={<RequireAuth />}>
                <Route element={<AppLayout />}>
                  <Route path="/dashboard" element={<DashboardPage />} />
                  <Route path="/sales" element={<SalesPage />} />
                  <Route path="/sales/new" element={<NewSalePage />} />
                  <Route path="/sales/:id" element={<SalePage />} />
                  <Route path="/products" element={<ProductsPage />} />
                  <Route path="/inventory" element={<InventoryPage />} />
                  <Route path="/customers" element={<CustomersPage />} />
                  <Route path="/customers/:id" element={<CustomerPage />} />
                  <Route element={<RequireAdmin />}>
                    <Route path="/users" element={<UsersPage />} />
                  </Route>
                  <Route path="/status" element={<StatusPage />} />
                  <Route path="*" element={<Navigate to="/dashboard" replace />} />
                </Route>
              </Route>
            </Routes>
          </AuthProvider>
        </UiProviders>
      </I18nProvider>
    </BrowserRouter>
  )
}
