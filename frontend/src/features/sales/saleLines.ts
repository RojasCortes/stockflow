import type { Product } from '../products/productsApi'

/** `quantity` is the text in the field, which may be empty while someone edits it. */
export type SaleLine = { product: Product; quantity: string }

/** Adds one unit. A product appears only once per sale, so a second pick raises its quantity. */
export function addLine(lines: SaleLine[], product: Product): SaleLine[] {
  const existing = lines.some((line) => line.product.id === product.id)
  if (!existing) return [...lines, { product, quantity: '1' }]
  return lines.map((line) =>
    line.product.id === product.id ? { product, quantity: String((Number(line.quantity) || 0) + 1) } : line,
  )
}

/** Preview only; the API calculates the real total. Adds whole cents, because 0.1 + 0.2 is not 0.3. */
export function saleTotal(lines: SaleLine[]) {
  const cents = lines.reduce(
    (sum, { product, quantity }) => sum + Math.round(product.price * 100) * Math.max(0, Number(quantity) || 0),
    0,
  )
  return cents / 100
}
