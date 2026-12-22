import { Column, Heading, Row, Text } from '@once-ui-system/core'
import { useEffect, useState } from 'react'
import StatusMark, { type StatusMarkStatus } from '../../components/reactbits/StatusMark'
import { useI18n } from '../../i18n/useI18n'
import { getHealth } from './getHealth'

function StatusRow({ name, status }: { name: string; status: StatusMarkStatus }) {
  const { t } = useI18n()
  const labels: Partial<Record<StatusMarkStatus, string>> = {
    running: t.status.checking,
    done: t.status.connected,
    failed: t.status.unavailable,
  }

  return (
    <Row fillWidth horizontal="between" vertical="center" paddingY="16" gap="16">
      <Text textVariant="body-default-m">{name}</Text>
      <StatusMark
        status={status}
        label={labels[status]}
        strike={false}
        doneColor="var(--success-on-background-medium)"
        errorColor="var(--danger-on-background-medium)"
      />
    </Row>
  )
}

export function StatusPage() {
  const { t } = useI18n()
  const [api, setApi] = useState<StatusMarkStatus>('running')
  const [db, setDb] = useState<StatusMarkStatus>('running')

  useEffect(() => {
    const controller = new AbortController()
    getHealth(controller.signal)
      .then((health) => {
        setApi('done')
        setDb(health.components?.db?.status === 'UP' ? 'done' : 'failed')
      })
      .catch(() => {
        if (controller.signal.aborted) return
        setApi('failed')
        setDb('failed')
      })
    return () => controller.abort()
  }, [])

  return (
    <>
      <Heading as="h1" textVariant="heading-strong-xl">
        {t.status.title}
      </Heading>
      <Column maxWidth="28rem" border radius="l" paddingX="24" paddingY="8">
        <StatusRow name="API" status={api} />
        <Row fillWidth borderTop>
          <StatusRow name={t.status.database} status={db} />
        </Row>
      </Column>
    </>
  )
}
