import { Button, Column, EmptyState, Feedback, IconButton, Input, Row, Text, useToast } from '@once-ui-system/core'
import { useState, type FormEvent } from 'react'
import { useNavigate } from 'react-router-dom'
import { PageHeader } from '../../components/PageHeader'
import { SearchPicker } from '../../components/SearchPicker'
import { useI18n } from '../../i18n/useI18n'
import { formatMoney } from '../../lib/format'
import { readProblem } from '../../lib/problem'
import { describeCustomer, searchCustomers, type Customer } from '../customers/customersApi'
import { describeProduct, searchActiveProducts } from '../products/productPicker'
import type { Product } from '../products/productsApi'
import { addLine, saleTotal, type SaleLine } from './saleLines'
import { createSale } from './salesApi'

export function NewSalePage() {
  const { t } = useI18n()
  const navigate = useNavigate()
  const { addToast } = useToast()
  const [customer, setCustomer] = useState<Customer | null>(null)
  const [lines, setLines] = useState<SaleLine[]>([])
  const [problem, setProblem] = useState<{ message: string; fields: Record<string, string> } | null>(null)
  const [saving, setSaving] = useState(false)

  const errors = problem?.fields ?? {}
  const lineError = (index: number) => errors[`items[${index}].quantity`] ?? errors[`items[${index}].productId`]
  const shownInPlace = errors.customerId || lines.some((_, index) => lineError(index))

  function changeLines(next: SaleLine[]) {
    setLines(next)
    // Errors name lines by position, which may have changed.
    setProblem(null)
  }

  function setQuantity(product: Product, quantity: string) {
    changeLines(lines.map((line) => (line.product.id === product.id ? { ...line, quantity } : line)))
  }

  async function handleSubmit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault()
    setSaving(true)
    setProblem(null)
    try {
      const sale = await createSale({
        customerId: customer?.id ?? null,
        items: lines.map(({ product, quantity }) => ({ productId: product.id, quantity: Number(quantity) })),
      })
      addToast({ tone: 'success', children: t.sales.created(sale.id) })
      navigate(`/sales/${sale.id}`)
    } catch (error) {
      setProblem(readProblem(error, t))
      setSaving(false)
    }
  }

  return (
    <>
      <Button size="s" variant="tertiary" prefixIcon="arrowLeft" href="/sales" label={t.nav.sales} />
      <PageHeader title={t.sales.new} />
      <Column fillWidth maxWidth="48rem" gap="24">
        <Row fillWidth gap="16" s={{ direction: 'column' }}>
          <SearchPicker
            id="sale-customer"
            label={t.sales.customerOptional}
            search={searchCustomers}
            describe={describeCustomer}
            selected={customer}
            onPick={setCustomer}
            error={errors.customerId}
          />
          <SearchPicker
            id="sale-product"
            label={t.sales.addProduct}
            search={searchActiveProducts}
            describe={describeProduct}
            onPick={(product) => product && changeLines(addLine(lines, product))}
          />
        </Row>

        {lines.length === 0 ? (
          <EmptyState size="s" icon="cart" title={t.sales.noLines} />
        ) : (
          <Column as="form" onSubmit={handleSubmit} fillWidth gap="16">
            <Column fillWidth border radius="l" paddingX="16">
              {lines.map(({ product, quantity }, index) => (
                <Row
                  key={product.id}
                  fillWidth
                  gap="16"
                  paddingY="12"
                  vertical="center"
                  borderTop={index > 0}
                  s={{ gap: '8' }}
                >
                  <Column flex={1} minWidth={0} gap="2">
                    <Text textVariant="body-strong-s">{product.name}</Text>
                    <Text textVariant="body-default-s" onBackground="neutral-medium">
                      {formatMoney(product.price)} · {t.sales.available(product.stock)}
                    </Text>
                    {lineError(index) && (
                      <Text textVariant="body-default-s" onBackground="danger-medium" role="alert">
                        {lineError(index)}
                      </Text>
                    )}
                  </Column>
                  <Row width="5rem">
                    <Input
                      id={`quantity-${product.id}`}
                      type="number"
                      size="xs"
                      aria-label={t.sales.quantityOf(product.name)}
                      required
                      min={1}
                      max={product.stock}
                      step={1}
                      value={quantity}
                      onChange={(e) => setQuantity(product, e.target.value)}
                      error={Boolean(lineError(index))}
                    />
                  </Row>
                  <Text textVariant="body-strong-s" align="right" style={{ minWidth: '5.5rem' }}>
                    {formatMoney(saleTotal([{ product, quantity }]))}
                  </Text>
                  <IconButton
                    type="button"
                    icon="close"
                    variant="tertiary"
                    aria-label={t.sales.remove(product.name)}
                    onClick={() => changeLines(lines.filter((line) => line.product.id !== product.id))}
                  />
                </Row>
              ))}
            </Column>
            {problem && !shownInPlace && <Feedback tone="danger" description={problem.message} />}
            <Row fillWidth horizontal="between" vertical="center" gap="16" wrap>
              <Row gap="12" vertical="center" aria-live="polite">
                <Text textVariant="body-default-m">{t.sales.total}</Text>
                <Text textVariant="heading-strong-l">{formatMoney(saleTotal(lines))}</Text>
              </Row>
              <Button type="submit" size="l" loading={saving} label={t.sales.save} />
            </Row>
          </Column>
        )}
      </Column>
    </>
  )
}
