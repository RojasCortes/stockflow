import { Button, EmptyState, Input, SmartLink, Table, useToast, type TableColumn } from '@once-ui-system/core'
import { useCallback } from 'react'
import { LoadFailed } from '../../components/LoadFailed'
import { PageHeader } from '../../components/PageHeader'
import { useI18n } from '../../i18n/useI18n'
import { useDialog } from '../../lib/useDialog'
import { PAGE_SIZE, useLastPage, useListParams } from '../../lib/useListParams'
import { useLoad } from '../../lib/useLoad'
import { CustomerDialog } from './CustomerDialog'
import { getCustomers, type Customer } from './customersApi'

export function CustomersPage() {
  const { t } = useI18n()
  const { addToast } = useToast()
  const list = useListParams()
  const { query, page } = list
  const dialog = useDialog<Customer>()

  const customers = useLoad(
    useCallback(
      (signal: AbortSignal) =>
        getCustomers({ search: query.trim() || undefined, page: page - 1, size: PAGE_SIZE }, signal),
      [query, page],
    ),
  )
  useLastPage(list, customers)
  const { data, loading, reload } = customers

  const columns: TableColumn<Customer>[] = [
    {
      key: 'name',
      header: t.customers.name,
      phone: 'title',
      cell: (customer) => <SmartLink href={`/customers/${customer.id}`}>{customer.name}</SmartLink>,
    },
    { key: 'email', header: t.customers.email, phone: 'subtitle', cell: (customer) => customer.email ?? '—' },
    { key: 'document', header: t.customers.document, phone: 'meta', cell: (customer) => customer.document ?? '—' },
  ]
  const newButton = <Button prefixIcon="plus" label={t.customers.new} onClick={() => dialog.show(null)} />

  return (
    <>
      <PageHeader title={t.nav.customers}>{newButton}</PageHeader>
      <Input
        id="customer-search"
        type="search"
        size="xs"
        label={t.customers.search}
        value={list.text}
        onChange={(e) => list.setText(e.target.value)}
      />
      {customers.failed ? (
        <LoadFailed title={t.customers.loadFailed} onRetry={reload} />
      ) : (
        <Table
          aria-label={t.nav.customers}
          columns={columns}
          rows={data?.items ?? []}
          getRowId={(customer) => String(customer.id)}
          getRowLabel={(customer) => customer.name}
          loading={loading}
          keepRowsWhileLoading={data !== undefined}
          paginated={(data?.totalPages ?? 0) > 1}
          page={page}
          perPage={PAGE_SIZE}
          count={data?.totalItems ?? 0}
          onPageChange={(next) => list.setPage(next)}
          actions={[{ icon: 'edit', label: t.edit, onClick: (customer) => dialog.show(customer) }]}
          emptyState={
            query ? (
              <EmptyState size="s" icon="search" title={t.customers.noMatches} />
            ) : (
              <EmptyState size="s" icon="people" title={t.customers.empty} action={newButton} />
            )
          }
        />
      )}
      <CustomerDialog
        key={dialog.key}
        open={dialog.open}
        customer={dialog.item}
        onClose={dialog.close}
        onSaved={(saved) => {
          addToast({ tone: 'success', children: t.saved(saved.name) })
          dialog.close()
          reload()
        }}
      />
    </>
  )
}
