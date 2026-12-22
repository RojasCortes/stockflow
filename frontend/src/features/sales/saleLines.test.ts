import { expect, test } from 'vitest'
import type { Product } from '../products/productsApi'
import { addLine, saleTotal } from './saleLines'

const product = (id: number, price: number) => ({ id, price }) as Product

test('picking a product twice raises its quantity', () => {
  const lines = addLine(addLine([], product(1, 5)), product(1, 5))
  expect(lines).toHaveLength(1)
  expect(lines[0].quantity).toBe('2')
})

test('adds whole cents', () => {
  expect(
    saleTotal([
      { product: product(1, 0.1), quantity: '1' },
      { product: product(2, 0.2), quantity: '1' },
    ]),
  ).toBe(0.3)
})

test('an empty quantity counts as zero', () => {
  expect(saleTotal([{ product: product(1, 5), quantity: '' }])).toBe(0)
})
