import { EmptyState, SmartLink, Table, type TableColumn } from '@once-ui-system/core'
import { useCallback, type ReactNode } from 'react'
import { LoadFailed } from '../../components/LoadFailed'
import { useI18n } from '../../i18n/useI18n'
import { formatDateTime, formatMoney } from '../../lib/format'
import { PAGE_SIZE, useLastPage, useListParams } from '../../lib/useListParams'
import { useLoad } from '../../lib/useLoad'
import { getSales, type SaleSummary } from './salesApi'
import { SaleStatusTag } from './SaleStatusTag'

type Props = { customerId?: string; status?: string; emptyTitle: string; emptyAction?: ReactNode }

/** Sales, newest first. With a customer, it is that customer's history. */
export function SalesTable({ customerId, status, emptyTitle, emptyAction }: Props) {
  const { language, t } = useI18n()
  const list = useListParams()
  const { page } = list
  const sales = useLoad(
    useCallback(
      (signal: AbortSignal) => getSales({ customerId, status, page: page - 1, size: PAGE_SIZE }, signal),
      [customerId, status, page],
    ),
  )
  useLastPage(list, sales)
  const { data, loading, failed, reload } = sales

  const columns: TableColumn<SaleSummary>[] = [
    {
      key: 'number',
      header: t.sales.sale,
      phone: 'title',
      cell: (sale) => <SmartLink href={`/sales/${sale.id}`}>{t.sales.number(sale.id)}</SmartLink>,
    },
    {
      key: 'date',
      header: t.sales.date,
      phone: 'subtitle',
      cell: (sale) => formatDateTime(sale.createdAt, language),
    },
    {
      key: 'status',
      header: t.sales.status,
      phone: 'meta',
      cell: (sale) => <SaleStatusTag status={sale.status} />,
    },
    ...(customerId
      ? []
      : [
          {
            key: 'customer',
            header: t.sales.customer,
            phone: 'meta',
            cell: (sale) => sale.customerName ?? t.sales.walkIn,
          } satisfies TableColumn<SaleSummary>,
        ]),
    { key: 'user', header: t.sales.seller, phone: 'hide', cell: (sale) => sale.userName },
    {
      key: 'total',
      header: t.sales.total,
      align: 'right',
      phone: 'trailing',
      cell: (sale) => formatMoney(sale.total),
    },
  ]

  if (failed) return <LoadFailed title={t.sales.loadFailed} onRetry={reload} />
  return (
    <Table
      aria-label={t.nav.sales}
      columns={columns}
      rows={data?.items ?? []}
      getRowId={(sale) => String(sale.id)}
      loading={loading}
      keepRowsWhileLoading={data !== undefined}
      paginated={(data?.totalPages ?? 0) > 1}
      page={page}
      perPage={PAGE_SIZE}
      count={data?.totalItems ?? 0}
      onPageChange={(next) => list.setPage(next)}
      emptyState={<EmptyState size="s" icon="payment" title={emptyTitle} action={emptyAction} />}
    />
  )
}
