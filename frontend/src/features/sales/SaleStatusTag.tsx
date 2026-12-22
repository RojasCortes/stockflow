import { Tag } from '@once-ui-system/core'
import { useI18n } from '../../i18n/useI18n'
import type { SaleStatus } from './salesApi'

export function SaleStatusTag({ status }: { status: SaleStatus }) {
  const { t } = useI18n()
  return <Tag size="s" tone={status === 'COMPLETED' ? 'success' : 'neutral'} label={t.sales.statuses[status]} />
}
