import { Button, Column, Dialog, Feedback, Grid, Input, Row, Select, Text } from '@once-ui-system/core'
import { useState, type FormEvent } from 'react'
import { useI18n } from '../../i18n/useI18n'
import { readProblem } from '../../lib/problem'
import { createCategory, type Category } from '../categories/categoriesApi'
import { saveProduct, type Product } from './productsApi'

const FORM_ID = 'product-form'

type Props = {
  open: boolean
  product: Product | null
  categories: Category[]
  onClose: () => void
  onSaved: (product: Product) => void
  onCategoryCreated: () => void
}

/** Mount it with a new `key` each time it opens, so the form starts clean. */
export function ProductDialog({ open, product, categories, onClose, onSaved, onCategoryCreated }: Props) {
  const { t } = useI18n()
  const [categoryId, setCategoryId] = useState(product ? String(product.category.id) : '')
  const [added, setAdded] = useState<Category[]>([])
  const [newCategory, setNewCategory] = useState<string | null>(null)
  const [categoryError, setCategoryError] = useState<string>()
  const [problem, setProblem] = useState<{ message: string; fields: Record<string, string> } | null>(null)
  const [saving, setSaving] = useState(false)

  // A category just created may not be in the reloaded list yet.
  const options = [...categories, ...added.filter((a) => !categories.some((c) => c.id === a.id))]
  const errors = problem?.fields ?? {}
  const errorProps = (field: string) => ({ error: Boolean(errors[field]), errorMessage: errors[field] })

  function chooseCategory(id: string) {
    setCategoryId(id)
    setProblem((current) => {
      if (!current?.fields.categoryId) return current
      const { categoryId: _, ...fields } = current.fields
      return Object.keys(fields).length > 0 ? { ...current, fields } : null
    })
  }

  async function addCategory() {
    if (!newCategory?.trim()) {
      setCategoryError(t.productForm.enterName)
      return
    }
    setSaving(true)
    setCategoryError(undefined)
    try {
      const category = await createCategory(newCategory)
      setAdded((previous) => [...previous, category])
      chooseCategory(String(category.id))
      setNewCategory(null)
      onCategoryCreated()
    } catch (error) {
      const { message, fields } = readProblem(error, t)
      setCategoryError(fields.name ?? message)
    } finally {
      setSaving(false)
    }
  }

  async function handleSubmit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault()
    if (!categoryId) {
      setProblem({ message: '', fields: { categoryId: t.productForm.chooseCategory } })
      return
    }
    const form = new FormData(event.currentTarget)
    setSaving(true)
    setProblem(null)
    try {
      onSaved(
        await saveProduct(product?.id ?? null, {
          categoryId: Number(categoryId),
          sku: String(form.get('sku')),
          name: String(form.get('name')),
          price: Number(form.get('price')),
          cost: Number(form.get('cost')),
          minStock: Number(form.get('minStock')),
        }),
      )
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
      title={product ? t.productForm.editTitle : t.products.new}
      footer={
        <>
          <Button variant="secondary" label={t.cancel} onClick={onClose} />
          <Button
            type="submit"
            form={FORM_ID}
            loading={saving}
            disabled={newCategory !== null}
            label={product ? t.productForm.save : t.productForm.create}
          />
        </>
      }
    >
      <Column as="form" id={FORM_ID} onSubmit={handleSubmit} fillWidth gap="16">
        {problem && Object.keys(errors).length === 0 && <Feedback tone="danger" description={problem.message} />}
        <Input
          id="product-name"
          name="name"
          label={t.productForm.name}
          required
          maxLength={160}
          defaultValue={product?.name}
          {...errorProps('name')}
        />
        <Grid fillWidth columns="2" gap="16" s={{ columns: '1' }}>
          <Input
            id="product-sku"
            name="sku"
            label="SKU"
            required
            maxLength={40}
            defaultValue={product?.sku}
            {...errorProps('sku')}
          />
          <Input
            id="product-min-stock"
            name="minStock"
            type="number"
            label={t.productForm.minStock}
            required
            min={0}
            max={2147483647}
            step={1}
            defaultValue={product?.minStock ?? 0}
            {...errorProps('minStock')}
          />
          <Input
            id="product-price"
            name="price"
            type="number"
            label={t.productForm.price}
            required
            min={0}
            max={9999999999.99}
            step={0.01}
            defaultValue={product?.price}
            {...errorProps('price')}
          />
          <Input
            id="product-cost"
            name="cost"
            type="number"
            label={t.productForm.cost}
            required
            min={0}
            max={9999999999.99}
            step={0.01}
            defaultValue={product?.cost}
            {...errorProps('cost')}
          />
        </Grid>

        {newCategory === null ? (
          <Row fillWidth gap="8" vertical="start">
            <Select
              id="product-category"
              label={t.products.category}
              searchable={options.length > 8}
              options={options.map((c) => ({ value: String(c.id), label: c.name }))}
              value={categoryId}
              onValueChange={(value) => chooseCategory(String(value))}
              emptyState={t.productForm.noCategories}
              {...errorProps('categoryId')}
            />
            {/* Without a type, a button inside a form submits it, and Enter would press this one. */}
            <Button
              type="button"
              variant="secondary"
              prefixIcon="plus"
              label={t.productForm.newCategory}
              onClick={() => setNewCategory('')}
            />
          </Row>
        ) : (
          <Column fillWidth gap="8">
            <Input
              id="new-category"
              label={t.productForm.newCategoryName}
              autoFocus
              maxLength={80}
              value={newCategory}
              onChange={(e) => setNewCategory(e.target.value)}
              onKeyDown={(e) => {
                // Enter adds the category instead of submitting the product.
                if (e.key !== 'Enter') return
                e.preventDefault()
                if (!saving) void addCategory()
              }}
              error={Boolean(categoryError)}
              errorMessage={categoryError}
            />
            <Row gap="8">
              <Button
                type="button"
                size="s"
                variant="secondary"
                disabled={saving}
                label={t.productForm.addCategory}
                onClick={() => void addCategory()}
              />
              <Button
                type="button"
                size="s"
                variant="tertiary"
                label={t.cancel}
                onClick={() => {
                  setNewCategory(null)
                  setCategoryError(undefined)
                }}
              />
            </Row>
          </Column>
        )}

        {!product && (
          <Text textVariant="body-default-s" onBackground="neutral-medium">
            {t.productForm.startsEmpty}
          </Text>
        )}
      </Column>
    </Dialog>
  )
}
