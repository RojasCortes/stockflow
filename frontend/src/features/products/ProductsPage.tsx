import {
  Button,
  Checkbox,
  Column,
  EmptyState,
  Input,
  Row,
  SegmentedControl,
  Select,
  Table,
  Tag,
  Text,
  useToast,
  type TableColumn,
} from '@once-ui-system/core'
import { useCallback, useRef } from 'react'
import { useNavigate } from 'react-router-dom'
import { LoadFailed } from '../../components/LoadFailed'
import { PageHeader } from '../../components/PageHeader'
import SquishSwitch from '../../components/reactbits/SquishSwitch'
import { useI18n } from '../../i18n/useI18n'
import { formatMoney } from '../../lib/format'
import { readProblem } from '../../lib/problem'
import { useDialog } from '../../lib/useDialog'
import { PAGE_SIZE, useLastPage, useListParams } from '../../lib/useListParams'
import { useLoad } from '../../lib/useLoad'
import { useIsAdmin } from '../auth/useAuth'
import { getCategories } from '../categories/categoriesApi'
import { ProductDialog } from './ProductDialog'
import { getProducts, setProductActive, type Product } from './productsApi'
import { StockTag } from './StockTag'

const ALL = 'all'
const activeByStatus: Record<string, boolean | undefined> = { inactive: false, all: undefined }

export function ProductsPage() {
  const { t } = useI18n()
  const isAdmin = useIsAdmin()
  const navigate = useNavigate()
  const { addToast } = useToast()

  const list = useListParams()
  const { params, query, page, updateParams } = list
  const categoryId = params.get('category') ?? ''
  const status = params.get('status') ?? 'active'
  const lowStock = params.get('stock') === 'low'
  const dialog = useDialog<Product>()

  const categories = useLoad(getCategories)
  const products = useLoad(
    useCallback(
      (signal: AbortSignal) =>
        getProducts(
          {
            search: query.trim() || undefined,
            categoryId: categoryId || undefined,
            active: status in activeByStatus ? activeByStatus[status] : true,
            lowStock,
            page: page - 1,
            size: PAGE_SIZE,
          },
          signal,
        ),
      [query, categoryId, status, lowStock, page],
    ),
  )
  useLastPage(list, products)
  const { data, loading, reload } = products

  // Dragging the switch back and forth reports several changes; only the first one counts.
  const pending = useRef(new Set<number>())

  async function changeActive(product: Product, active: boolean, canUndo = true) {
    if (pending.current.has(product.id)) return
    pending.current.add(product.id)
    try {
      await setProductActive(product.id, active)
      addToast({
        tone: 'success',
        children: active ? t.products.activated(product.name) : t.products.deactivated(product.name),
        action: canUndo && (
          <Button size="s" variant="tertiary" label={t.products.undo} onClick={() => void changeActive(product, !active, false)} />
        ),
      })
    } catch (error) {
      addToast({ tone: 'danger', children: readProblem(error, t).message })
    } finally {
      pending.current.delete(product.id)
      reload()
    }
  }

  const columns: TableColumn<Product>[] = [
    {
      key: 'name',
      header: t.products.product,
      phone: 'title',
      cell: (product) => (
        <Column gap="2">
          <Text textVariant="body-strong-s">{product.name}</Text>
          <Text textVariant="body-default-s" onBackground="neutral-medium">
            {product.sku}
          </Text>
        </Column>
      ),
    },
    { key: 'category', header: t.products.category, phone: 'meta', cell: (product) => product.category.name },
    { key: 'price', header: t.products.price, align: 'right', phone: 'meta', cell: (product) => formatMoney(product.price) },
    { key: 'cost', header: t.products.cost, align: 'right', phone: 'hide', cell: (product) => formatMoney(product.cost) },
    {
      key: 'stock',
      header: t.products.stock,
      phone: 'meta',
      cell: (product) => (
        <Row inline gap="8" vertical="center">
          {product.stock}
          <StockTag product={product} />
        </Row>
      ),
    },
    {
      key: 'active',
      header: t.products.active,
      phone: 'trailing',
      cell: (product) =>
        isAdmin ? (
          <SquishSwitch
            checked={product.active}
            onChange={(active) => void changeActive(product, active)}
            ariaLabel={t.products.isActive(product.name)}
            width={40}
            height={22}
            trackColor="var(--neutral-solid-medium)"
            trackOnColor="var(--brand-solid-strong)"
            thumbColor="var(--static-white)"
            thumbOnColor="var(--static-white)"
          />
        ) : (
          <Tag size="s" tone={product.active ? 'success' : 'neutral'} label={product.active ? t.products.active : t.products.inactive} />
        ),
    },
  ]

  const filtered = Boolean(query || categoryId || status !== 'active' || lowStock)
  const newProductButton = <Button prefixIcon="plus" label={t.products.new} onClick={() => dialog.show(null)} />

  return (
    <>
      <PageHeader title={t.products.title}>{isAdmin && newProductButton}</PageHeader>

      <Input
        id="product-search"
        type="search"
        size="xs"
        label={t.products.search}
        value={list.text}
        onChange={(e) => list.setText(e.target.value)}
      />
      <Row fillWidth gap="16" vertical="center" wrap>
        <Row width="16rem" s={{ width: '100%' }}>
          <Select
            id="category-filter"
            size="xs"
            label={t.products.category}
            searchable={(categories.data?.length ?? 0) > 8}
            options={[
              { value: ALL, label: t.products.allCategories },
              ...(categories.data ?? []).map((c) => ({ value: String(c.id), label: c.name })),
            ]}
            value={categoryId || ALL}
            onValueChange={(value) => updateParams({ category: value === ALL ? '' : String(value) })}
          />
        </Row>
        <Row fitWidth s={{ width: '100%' }}>
          <SegmentedControl
            aria-label={t.products.status}
            semantics="radio"
            buttons={[
              { value: 'active', label: t.products.active },
              { value: 'inactive', label: t.products.inactive },
              { value: ALL, label: t.products.all },
            ]}
            value={status}
            onValueChange={(value) => updateParams({ status: value === 'active' ? '' : value })}
          />
        </Row>
        <Row fitWidth s={{ width: '100%' }}>
          <Checkbox
            label={t.products.lowStockOnly}
            checked={lowStock}
            onCheckedChange={(checked) => updateParams({ stock: checked ? 'low' : '' })}
          />
        </Row>
      </Row>

      {products.failed ? (
        <LoadFailed title={t.products.loadFailed} onRetry={reload} />
      ) : (
        <Table
          aria-label={t.products.title}
          columns={columns}
          rows={data?.items ?? []}
          getRowId={(product) => String(product.id)}
          getRowLabel={(product) => product.name}
          loading={loading}
          keepRowsWhileLoading={data !== undefined}
          paginated={(data?.totalPages ?? 0) > 1}
          page={page}
          perPage={PAGE_SIZE}
          count={data?.totalItems ?? 0}
          onPageChange={(next) => list.setPage(next)}
          actions={[
            {
              icon: 'arrowsRightLeft',
              label: t.products.history,
              onClick: (product) => navigate(`/inventory?product=${product.id}`),
            },
            ...(isAdmin
              ? [{ icon: 'edit', label: t.edit, onClick: (product: Product) => dialog.show(product) } as const]
              : []),
          ]}
          emptyState={
            filtered ? (
              <EmptyState size="s" icon="search" title={t.products.noMatches} />
            ) : (
              <EmptyState
                size="s"
                icon="archive"
                title={t.products.empty}
                description={isAdmin ? t.products.emptyHint : undefined}
                action={isAdmin ? newProductButton : undefined}
              />
            )
          }
        />
      )}

      {isAdmin && (
        <ProductDialog
          key={dialog.key}
          open={dialog.open}
          product={dialog.item}
          categories={categories.data ?? []}
          onClose={dialog.close}
          onSaved={(saved) => {
            addToast({
              tone: 'success',
              children: dialog.item ? t.products.updated(saved.name) : t.products.created(saved.name),
            })
            dialog.close()
            reload()
          }}
          onCategoryCreated={categories.reload}
        />
      )}
    </>
  )
}
