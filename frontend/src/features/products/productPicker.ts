import { formatMoney } from '../../lib/format'
import { getProducts, type Product } from './productsApi'

// For SearchPicker.
export const searchActiveProducts = (search: string, signal: AbortSignal) =>
  getProducts({ search: search || undefined, active: true, page: 0, size: 8 }, signal)

export const describeProduct = (product: Product) => ({
  label: product.name,
  description: `${product.sku} · ${formatMoney(product.price)} · ${product.stock}`,
})
