import { Tag } from '@once-ui-system/core'
import { useI18n } from '../../i18n/useI18n'
import type { Product } from './productsApi'

export function StockTag({ product }: { product: Product }) {
  const { t } = useI18n()
  if (product.stock === 0) return <Tag size="s" tone="danger" label={t.products.outOfStock} />
  if (product.stock <= product.minStock) return <Tag size="s" tone="warning" label={t.products.lowStock} />
  return <Tag size="s" tone="success" label={t.products.inStock} />
}
