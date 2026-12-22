import { Button, Column, Dialog, Feedback, Input, SegmentedControl, Text } from '@once-ui-system/core'
import { useState, type FormEvent } from 'react'
import { SearchPicker } from '../../components/SearchPicker'
import { useI18n } from '../../i18n/useI18n'
import { readProblem } from '../../lib/problem'
import { describeProduct, searchActiveProducts } from '../products/productPicker'
import type { Product } from '../products/productsApi'
import { movementTypes, recordMovement, type Movement, type MovementType } from './inventoryApi'

const FORM_ID = 'movement-form'

type Props = {
  open: boolean
  /** Product already chosen when it opens. */
  product: Product | null
  canAdjust: boolean
  onClose: () => void
  onSaved: (movement: Movement) => void
}

/** Mount it with a new `key` each time it opens. */
export function MovementDialog({ open, product: initial, canAdjust, onClose, onSaved }: Props) {
  const { t } = useI18n()
  const [product, setProduct] = useState(initial)
  const [type, setType] = useState<MovementType>('IN')
  const [quantity, setQuantity] = useState('')
  const [note, setNote] = useState('')
  const [problem, setProblem] = useState<{ message: string; fields: Record<string, string> } | null>(null)
  const [saving, setSaving] = useState(false)
  const errors = problem?.fields ?? {}

  const units = Number(quantity)
  const valid = quantity !== '' && Number.isInteger(units) && units >= 0
  const result =
    product && valid ? (type === 'ADJUSTMENT' ? units : product.stock + (type === 'IN' ? units : -units)) : null

  async function handleSubmit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault()
    if (!product) {
      setProblem({ message: '', fields: { productId: t.inventory.chooseProduct } })
      return
    }
    setSaving(true)
    setProblem(null)
    try {
      onSaved(await recordMovement({ productId: product.id, type, quantity: units, note }))
    } catch (error) {
      setProblem(readProblem(error, t))
    } finally {
      setSaving(false)
    }
  }

  return (
    <Dialog
      open={open}
      onClose={onClose}
      closeOnClickaway={false}
      closeLabel={t.close}
      title={t.inventory.record}
      footer={
        <>
          <Button variant="secondary" label={t.cancel} onClick={onClose} />
          <Button type="submit" form={FORM_ID} loading={saving} label={t.inventory.save} />
        </>
      }
    >
      <Column as="form" id={FORM_ID} onSubmit={handleSubmit} fillWidth gap="16">
        {problem && Object.keys(errors).length === 0 && <Feedback tone="danger" description={problem.message} />}
        <SearchPicker
          id="movement-product"
          label={t.inventory.product}
          search={searchActiveProducts}
          describe={describeProduct}
          selected={product}
          onPick={(picked) => {
            setProduct(picked)
            setProblem(null)
          }}
          error={errors.productId}
        />
        <SegmentedControl
          aria-label={t.inventory.type}
          semantics="radio"
          buttons={movementTypes
            .filter((value) => canAdjust || value !== 'ADJUSTMENT')
            .map((value) => ({ value, label: t.inventory.types[value] }))}
          value={type}
          onValueChange={(value) => {
            setType(value as MovementType)
            setProblem(null)
          }}
        />
        <Input
          id="movement-quantity"
          type="number"
          label={type === 'ADJUSTMENT' ? t.inventory.counted : t.inventory.units}
          required
          min={type === 'ADJUSTMENT' ? 0 : 1}
          max={2147483647}
          step={1}
          value={quantity}
          onChange={(e) => setQuantity(e.target.value)}
          error={Boolean(errors.quantity)}
          errorMessage={errors.quantity}
        />
        <Input
          id="movement-note"
          label={t.inventory.noteOptional}
          maxLength={200}
          value={note}
          onChange={(e) => setNote(e.target.value)}
          error={Boolean(errors.note)}
          errorMessage={errors.note}
        />
        {product && (
          <Text textVariant="body-default-s" onBackground="neutral-medium" aria-live="polite">
            {result === null || result < 0
              ? t.inventory.currentStock(product.stock)
              : t.inventory.stockChange(product.stock, result)}
          </Text>
        )}
      </Column>
    </Dialog>
  )
}
