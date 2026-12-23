import { Column, Grid, Heading, Row, SegmentedControl, SmartLink, StatTile, Text } from '@once-ui-system/core'
import { BarChart, BreakdownList } from '@once-ui-system/core/data'
import { useCallback, type ReactNode } from 'react'
import { LoadFailed } from '../../components/LoadFailed'
import { PageHeader } from '../../components/PageHeader'
import { useI18n } from '../../i18n/useI18n'
import { formatChange, formatDateTime, formatDay, formatMoney, formatPercent, formatTotal } from '../../lib/format'
import { useListParams } from '../../lib/useListParams'
import { useLoad } from '../../lib/useLoad'
import { StockTag } from '../products/StockTag'
import { SaleStatusTag } from '../sales/SaleStatusTag'
import { getDashboard } from './dashboardApi'

const PERIODS = ['7', '30', '90']

export function DashboardPage() {
  const { language, t } = useI18n()
  const { params, updateParams } = useListParams()
  const requested = params.get('days') ?? ''
  const days = PERIODS.includes(requested) ? requested : '30'
  const { data, loading, failed, reload } = useLoad(
    useCallback((signal: AbortSignal) => getDashboard(Number(days), signal), [days]),
  )
  const firstLoad = loading && !data
  const average = data?.sales ? data.revenue / data.sales : 0
  const previousAverage = data?.previous.sales ? data.previous.revenue / data.previous.sales : 0

  const periodHint = data?.previous.sales ? t.dashboard.previous(days) : t.dashboard.lastDays(days)

  /** The change since the previous period. None when there is nothing to compare with. */
  const compare = (now = 0, before = 0) => {
    if (before <= 0) return undefined
    const change = Math.round((now / before - 1) * 100) / 100
    const label = `${change > 0 ? '+' : ''}${formatPercent(change, language)}`
    if (change === 0) return { label }
    return change > 0
      ? { label, direction: 'up' as const, tone: 'success' as const }
      : { label, direction: 'down' as const, tone: 'danger' as const }
  }

  return (
    <>
      <PageHeader title={t.nav.dashboard}>
        <Row fitWidth>
          <SegmentedControl
            aria-label={t.dashboard.period}
            semantics="radio"
            buttons={PERIODS.map((value) => ({ value, label: t.dashboard.days(value) }))}
            value={days}
            onValueChange={(value) => updateParams({ days: value === '30' ? '' : value })}
          />
        </Row>
      </PageHeader>

      {failed ? (
        <LoadFailed title={t.dashboard.loadFailed} onRetry={reload} />
      ) : (
        <>
          <Grid fillWidth columns="3" gap="16" s={{ columns: '2', gap: '8' }}>
            <StatTile
              loading={firstLoad}
              label={t.dashboard.revenue}
              hint={periodHint}
              value={formatTotal(data?.revenue ?? 0)}
              delta={compare(data?.revenue, data?.previous.revenue)}
            />
            <StatTile
              loading={firstLoad}
              label={t.dashboard.profit}
              hint={t.dashboard.margin(formatPercent(data?.revenue ? data.profit / data.revenue : 0, language))}
              value={formatTotal(data?.profit ?? 0)}
              delta={compare(data?.profit, data?.previous.profit)}
            />
            <StatTile
              loading={firstLoad}
              label={t.dashboard.averageSale}
              hint={periodHint}
              value={formatMoney(average)}
              delta={compare(average, previousAverage)}
            />
            <StatTile
              loading={firstLoad}
              label={t.dashboard.sales}
              hint={periodHint}
              value={data?.sales ?? 0}
              delta={compare(data?.sales, data?.previous.sales)}
              href="/sales"
            />
            <StatTile
              loading={firstLoad}
              label={t.dashboard.activeProducts}
              value={data?.activeProducts ?? 0}
              href="/products"
            />
            <StatTile
              loading={firstLoad}
              label={t.dashboard.lowStock}
              value={data?.lowStockProducts ?? 0}
              tone={data?.lowStockProducts ? 'warning' : undefined}
              href="/products?stock=low"
            />
          </Grid>

          <Panel title={t.dashboard.revenueByDay}>
            <BarChart
              height="16rem"
              variant="flat"
              barWidth="s"
              border={false}
              loading={firstLoad}
              data={(data?.salesByDay ?? []).map(({ date, revenue }) => ({ day: formatDay(date, language), revenue }))}
              xKey="day"
              series={{ key: 'revenue', label: t.dashboard.revenue, color: 'brand' }}
              valueFormat={{ style: 'currency', currency: 'USD', maximumFractionDigits: 0 }}
              legend={{ display: false }}
              aria-label={`${t.dashboard.revenueByDay}. ${t.dashboard.lastDays(days)}: ${formatMoney(data?.revenue ?? 0)}`}
            />
          </Panel>

          <Grid fillWidth columns="2" gap="16" m={{ columns: '1' }}>
            <Panel title={t.dashboard.topProducts}>
              <BreakdownList
                loading={firstLoad}
                data={(data?.topProducts ?? []).map(({ name, units }) => ({ label: name, value: units }))}
                valueFormat={(units) => t.dashboard.units(units)}
                color="brand"
                emptyState={t.dashboard.noSales}
              />
            </Panel>
            <Panel title={t.dashboard.topCategories}>
              <BreakdownList
                loading={firstLoad}
                data={(data?.topCategories ?? []).map(({ name, revenue }) => ({ label: name, value: revenue }))}
                valueFormat={formatTotal}
                color="brand"
                emptyState={t.dashboard.noSales}
              />
            </Panel>
          </Grid>

          <Grid fillWidth columns="3" gap="16" m={{ columns: '1' }}>
            <Panel title={t.dashboard.lowStock} href="/products?stock=low" empty={t.dashboard.noLowStock}>
              {data?.lowStock.map((product) => (
                <Item
                  key={product.id}
                  title={<SmartLink href={`/inventory?product=${product.id}`}>{product.name}</SmartLink>}
                  detail={t.dashboard.stockOf(product.stock, product.minStock)}
                  end={<StockTag product={product} />}
                />
              ))}
            </Panel>
            <Panel title={t.dashboard.recentSales} href="/sales" empty={t.sales.empty}>
              {data?.recentSales.map((sale) => (
                <Item
                  key={sale.id}
                  title={
                    <SmartLink href={`/sales/${sale.id}`}>
                      {t.sales.number(sale.id)} · {sale.customerName ?? t.sales.walkIn}
                    </SmartLink>
                  }
                  detail={formatDateTime(sale.createdAt, language)}
                  end={
                    sale.status === 'CANCELLED' ? <SaleStatusTag status={sale.status} /> : formatMoney(sale.total)
                  }
                />
              ))}
            </Panel>
            <Panel title={t.dashboard.recentMovements} href="/inventory" empty={t.inventory.empty}>
              {data?.recentMovements.map((movement) => (
                <Item
                  key={movement.id}
                  title={movement.productName}
                  detail={`${t.inventory.types[movement.type]} · ${formatDateTime(movement.createdAt, language)}`}
                  end={formatChange(movement.quantity)}
                />
              ))}
            </Panel>
          </Grid>
        </>
      )}
    </>
  )
}

function Panel({ title, href, empty, children }: {
  title: string
  href?: string
  /** Shown when there are no children to list. */
  empty?: string
  children?: ReactNode
}) {
  const { t } = useI18n()
  const isEmpty = Array.isArray(children) && children.length === 0
  return (
    <Column as="section" fillWidth minWidth={0} border radius="l" padding="16" gap="12">
      <Row fillWidth horizontal="between" vertical="center" gap="8">
        <Heading as="h2" textVariant="heading-strong-s">
          {title}
        </Heading>
        {href && (
          <SmartLink
            href={href}
            aria-label={`${t.dashboard.viewAll}: ${title}`}
            style={{ flexShrink: 0, whiteSpace: 'nowrap' }}
          >
            {t.dashboard.viewAll}
          </SmartLink>
        )}
      </Row>
      <Column fillWidth>
        {isEmpty ? (
          <Text textVariant="body-default-s" onBackground="neutral-medium">
            {empty}
          </Text>
        ) : (
          children
        )}
      </Column>
    </Column>
  )
}

function Item({ title, detail, end }: { title: ReactNode; detail: string; end: ReactNode }) {
  return (
    <Row fillWidth horizontal="between" vertical="center" gap="12" paddingY="8">
      <Column minWidth={0} gap="2">
        <Text textVariant="body-strong-s">{title}</Text>
        <Text textVariant="body-default-s" onBackground="neutral-medium">
          {detail}
        </Text>
      </Column>
      <Text as="span" textVariant="body-strong-s" style={{ flexShrink: 0 }}>
        {end}
      </Text>
    </Row>
  )
}
