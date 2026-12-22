import { Button, Row, SegmentedControl } from '@once-ui-system/core'
import { PageHeader } from '../../components/PageHeader'
import { useI18n } from '../../i18n/useI18n'
import { useListParams } from '../../lib/useListParams'
import { SalesTable } from './SalesTable'

const ALL = 'all'

export function SalesPage() {
  const { t } = useI18n()
  const { params, updateParams } = useListParams()
  const status = params.get('status') ?? ''
  const newButton = <Button prefixIcon="plus" href="/sales/new" label={t.sales.new} />

  return (
    <>
      <PageHeader title={t.nav.sales}>{newButton}</PageHeader>
      <Row fitWidth s={{ width: '100%' }}>
        <SegmentedControl
          aria-label={t.sales.status}
          semantics="radio"
          buttons={[
            { value: ALL, label: t.sales.all },
            { value: 'COMPLETED', label: t.sales.statuses.COMPLETED },
            { value: 'CANCELLED', label: t.sales.statuses.CANCELLED },
          ]}
          value={status || ALL}
          onValueChange={(value) => updateParams({ status: value === ALL ? '' : value })}
        />
      </Row>
      <SalesTable
        status={status || undefined}
        emptyTitle={status ? t.sales.noMatches : t.sales.empty}
        emptyAction={status ? undefined : newButton}
      />
    </>
  )
}
