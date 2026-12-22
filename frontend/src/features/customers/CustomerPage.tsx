import { Button, Heading, Spinner, Text, useToast } from '@once-ui-system/core'
import { useCallback } from 'react'
import { useParams } from 'react-router-dom'
import { LoadFailed } from '../../components/LoadFailed'
import { PageHeader } from '../../components/PageHeader'
import { useI18n } from '../../i18n/useI18n'
import { useDialog } from '../../lib/useDialog'
import { useLoad } from '../../lib/useLoad'
import { SalesTable } from '../sales/SalesTable'
import { CustomerDialog } from './CustomerDialog'
import { getCustomer, type Customer } from './customersApi'

export function CustomerPage() {
  const { id = '' } = useParams()
  const { t } = useI18n()
  const { addToast } = useToast()
  const dialog = useDialog<Customer>()
  const { data: customer, failed, reload } = useLoad(
    useCallback((signal: AbortSignal) => getCustomer(id, signal), [id]),
  )

  if (failed) return <LoadFailed title={t.customers.oneLoadFailed} onRetry={reload} />
  if (!customer) return <Spinner aria-label={t.loading} />

  return (
    <>
      <Button size="s" variant="tertiary" prefixIcon="arrowLeft" href="/customers" label={t.nav.customers} />
      <PageHeader title={customer.name}>
        <Button variant="secondary" prefixIcon="edit" label={t.edit} onClick={() => dialog.show(customer)} />
      </PageHeader>
      <Text textVariant="body-default-m" onBackground="neutral-medium">
        {[customer.document, customer.email].filter(Boolean).join(' · ') || t.customers.noDetails}
      </Text>
      <Heading as="h2" textVariant="heading-strong-m">
        {t.customers.history}
      </Heading>
      <SalesTable customerId={id} emptyTitle={t.customers.noPurchases} />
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
