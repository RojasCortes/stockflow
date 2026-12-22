import {
  Button,
  Column,
  EmptyState,
  Row,
  Select,
  SmartLink,
  Table,
  Tag,
  Text,
  useToast,
  type TableColumn,
} from '@once-ui-system/core'
import { useCallback } from 'react'
import { LoadFailed } from '../../components/LoadFailed'
import { PageHeader } from '../../components/PageHeader'
import { useI18n } from '../../i18n/useI18n'
import { formatChange, formatDateTime } from '../../lib/format'
import { useDialog } from '../../lib/useDialog'
import { PAGE_SIZE, useLastPage, useListParams } from '../../lib/useListParams'
import { useLoad } from '../../lib/useLoad'
import { useIsAdmin } from '../auth/useAuth'
import { getProduct, type Product } from '../products/productsApi'
import { getMovements, movementTypes, type Movement } from './inventoryApi'
import { MovementDialog } from './MovementDialog'

const ALL = 'all'
const typeTone = { IN: 'success', OUT: 'neutral', ADJUSTMENT: 'warning' } as const

export function InventoryPage() {
  const { language, t } = useI18n()
  const isAdmin = useIsAdmin()
  const { addToast } = useToast()
  const list = useListParams()
  const productId = list.params.get('product') ?? ''
  const type = list.params.get('type') ?? ''
  const dialog = useDialog<Product>()

  const { page } = list
  const movements = useLoad(
    useCallback(
      (signal: AbortSignal) =>
        getMovements(
          { productId: productId || undefined, type: type || undefined, page: page - 1, size: PAGE_SIZE },
          signal,
        ),
      [productId, type, page],
    ),
  )
  const product = useLoad(
    useCallback(
      (signal: AbortSignal) => (productId ? getProduct(productId, signal) : Promise.resolve(null)),
      [productId],
    ),
  )
  useLastPage(list, movements)
  const { data, loading, reload } = movements
  // While the filter changes, the previous product is still loaded.
  const filteredProduct = product.data && String(product.data.id) === productId ? product.data : null

  const columns: TableColumn<Movement>[] = [
    {
      key: 'product',
      header: t.inventory.product,
      phone: 'title',
      cell: (movement) => (
        <Column gap="2">
          <Text textVariant="body-strong-s">{movement.productName}</Text>
          <Text textVariant="body-default-s" onBackground="neutral-medium">
            {movement.sku}
          </Text>
        </Column>
      ),
    },
    {
      key: 'type',
      header: t.inventory.type,
      phone: 'meta',
      cell: (movement) => <Tag size="s" tone={typeTone[movement.type]} label={t.inventory.types[movement.type]} />,
    },
    {
      key: 'quantity',
      header: t.inventory.units,
      align: 'right',
      phone: 'trailing',
      cell: (movement) => formatChange(movement.quantity),
    },
    {
      key: 'reason',
      header: t.inventory.reason,
      phone: 'meta',
      cell: (movement) =>
        movement.saleId ? (
          <SmartLink href={`/sales/${movement.saleId}`}>{t.sales.number(movement.saleId)}</SmartLink>
        ) : (
          (movement.note ?? '—')
        ),
    },
    { key: 'user', header: t.inventory.user, phone: 'hide', cell: (movement) => movement.userName },
    {
      key: 'date',
      header: t.inventory.date,
      phone: 'meta',
      cell: (movement) => formatDateTime(movement.createdAt, language),
    },
  ]

  return (
    <>
      <PageHeader title={t.nav.inventory}>
        <Button prefixIcon="plus" label={t.inventory.record} onClick={() => dialog.show(filteredProduct)} />
      </PageHeader>

      <Row fillWidth gap="8" vertical="center" wrap>
        <Row width="16rem" s={{ width: '100%' }}>
          <Select
            id="movement-type-filter"
            size="xs"
            label={t.inventory.type}
            options={[
              { value: ALL, label: t.inventory.allTypes },
              ...movementTypes.map((value) => ({ value, label: t.inventory.types[value] })),
            ]}
            value={type || ALL}
            onValueChange={(value) => list.updateParams({ type: value === ALL ? '' : String(value) })}
          />
        </Row>
        {productId && (
          <Row gap="8" vertical="center">
            <Text textVariant="body-default-s">
              {filteredProduct && t.inventory.onlyProduct(filteredProduct.name, filteredProduct.stock)}
            </Text>
            <Button
              size="s"
              variant="tertiary"
              prefixIcon="close"
              label={t.inventory.showAll}
              onClick={() => list.updateParams({ product: '' })}
            />
          </Row>
        )}
      </Row>

      {movements.failed ? (
        <LoadFailed title={t.inventory.loadFailed} onRetry={reload} />
      ) : (
        <Table
          aria-label={t.nav.inventory}
          columns={columns}
          rows={data?.items ?? []}
          getRowId={(movement) => String(movement.id)}
          loading={loading}
          keepRowsWhileLoading={data !== undefined}
          paginated={(data?.totalPages ?? 0) > 1}
          page={page}
          perPage={PAGE_SIZE}
          count={data?.totalItems ?? 0}
          onPageChange={(next) => list.setPage(next)}
          emptyState={
            <EmptyState
              size="s"
              icon="arrowsRightLeft"
              title={productId || type ? t.inventory.noMatches : t.inventory.empty}
            />
          }
        />
      )}

      <MovementDialog
        key={dialog.key}
        open={dialog.open}
        product={dialog.item}
        canAdjust={isAdmin}
        onClose={dialog.close}
        onSaved={(movement) => {
          addToast({
            tone: 'success',
            children: t.inventory.saved(movement.productName, formatChange(movement.quantity)),
          })
          dialog.close()
          reload()
          product.reload()
        }}
      />
    </>
  )
}
