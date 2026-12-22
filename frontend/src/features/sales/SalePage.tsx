import {
  Button,
  Column,
  ConfirmButton,
  Row,
  SmartLink,
  Spinner,
  Table,
  Text,
  useToast,
  type TableColumn,
} from '@once-ui-system/core'
import { useCallback, useState } from 'react'
import { useParams } from 'react-router-dom'
import { LoadFailed } from '../../components/LoadFailed'
import { PageHeader } from '../../components/PageHeader'
import { useI18n } from '../../i18n/useI18n'
import { formatDateTime, formatMoney } from '../../lib/format'
import { readProblem } from '../../lib/problem'
import { useLoad } from '../../lib/useLoad'
import { useIsAdmin } from '../auth/useAuth'
import { cancelSale, getSale, type SaleItem } from './salesApi'
import { SaleStatusTag } from './SaleStatusTag'

export function SalePage() {
  const { id = '' } = useParams()
  const { language, t } = useI18n()
  const isAdmin = useIsAdmin()
  const { addToast } = useToast()
  const [cancelling, setCancelling] = useState(false)
  const { data: sale, failed, reload } = useLoad(useCallback((signal: AbortSignal) => getSale(id, signal), [id]))

  if (failed) return <LoadFailed title={t.sales.oneLoadFailed} onRetry={reload} />
  if (!sale) return <Spinner aria-label={t.loading} />

  async function cancel(saleId: number) {
    setCancelling(true)
    try {
      await cancelSale(saleId)
      addToast({ tone: 'success', children: t.sales.cancelled })
    } catch (error) {
      addToast({ tone: 'danger', children: readProblem(error, t).message })
    } finally {
      setCancelling(false)
      reload()
    }
  }

  const columns: TableColumn<SaleItem>[] = [
    {
      key: 'product',
      header: t.sales.product,
      phone: 'title',
      cell: (item) => (
        <Column gap="2">
          <Text textVariant="body-strong-s">{item.productName}</Text>
          <Text textVariant="body-default-s" onBackground="neutral-medium">
            {item.sku}
          </Text>
        </Column>
      ),
    },
    {
      key: 'price',
      header: t.sales.unitPrice,
      align: 'right',
      phone: 'meta',
      cell: (item) => formatMoney(item.unitPrice),
    },
    {
      key: 'quantity',
      header: t.sales.quantity,
      align: 'right',
      phone: 'meta',
      cell: (item) => `× ${item.quantity}`,
    },
    {
      key: 'subtotal',
      header: t.sales.subtotal,
      align: 'right',
      phone: 'trailing',
      cell: (item) => formatMoney(item.subtotal),
    },
  ]

  return (
    <>
      <Button size="s" variant="tertiary" prefixIcon="arrowLeft" href="/sales" label={t.nav.sales} />
      <PageHeader title={t.sales.number(sale.id)}>
        {isAdmin && sale.status === 'COMPLETED' && (
          <ConfirmButton
            variant="secondary"
            tone="danger"
            loading={cancelling}
            label={t.sales.cancel}
            labels={{ confirm: t.sales.confirmCancel, armed: t.sales.confirmCancel }}
            onConfirm={() => void cancel(sale.id)}
          />
        )}
      </PageHeader>
      <Row gap="12" vertical="center" wrap>
        <SaleStatusTag status={sale.status} />
        <Text textVariant="body-default-m" onBackground="neutral-medium">
          {formatDateTime(sale.createdAt, language)} · {t.sales.soldBy(sale.userName)}
        </Text>
      </Row>
      <Text textVariant="body-default-m">
        {t.sales.customer}:{' '}
        {sale.customerId ? (
          <SmartLink href={`/customers/${sale.customerId}`}>{sale.customerName}</SmartLink>
        ) : (
          t.sales.walkIn
        )}
      </Text>
      <Table
        aria-label={t.sales.items}
        columns={columns}
        rows={sale.items}
        getRowId={(item) => String(item.productId)}
      />
      <Row fillWidth horizontal="end" gap="12" vertical="center">
        <Text textVariant="body-default-m">{t.sales.total}</Text>
        <Text textVariant="heading-strong-l">{formatMoney(sale.total)}</Text>
      </Row>
    </>
  )
}
