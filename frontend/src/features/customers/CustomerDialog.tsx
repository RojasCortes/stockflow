import { Button, Column, Dialog, Feedback, Input } from '@once-ui-system/core'
import { useState, type FormEvent } from 'react'
import { useI18n } from '../../i18n/useI18n'
import { readProblem } from '../../lib/problem'
import { saveCustomer, type Customer } from './customersApi'

const FORM_ID = 'customer-form'

type Props = {
  open: boolean
  customer: Customer | null
  onClose: () => void
  onSaved: (customer: Customer) => void
}

/** Mount it with a new `key` each time it opens. */
export function CustomerDialog({ open, customer, onClose, onSaved }: Props) {
  const { t } = useI18n()
  const [problem, setProblem] = useState<{ message: string; fields: Record<string, string> } | null>(null)
  const [saving, setSaving] = useState(false)
  const errors = problem?.fields ?? {}
  const errorProps = (field: string) => ({ error: Boolean(errors[field]), errorMessage: errors[field] })

  async function handleSubmit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault()
    const form = new FormData(event.currentTarget)
    setSaving(true)
    setProblem(null)
    try {
      onSaved(
        await saveCustomer(customer?.id ?? null, {
          name: String(form.get('name')),
          email: String(form.get('email')),
          document: String(form.get('document')),
        }),
      )
    } catch (error) {
      setProblem(readProblem(error, t))
    } finally {
      setSaving(false)
    }
  }

  return (
    <Dialog
      open={open}
      onClose={onClose}
      closeOnClickaway={false}
      closeLabel={t.close}
      title={customer ? t.customers.edit : t.customers.new}
      footer={
        <>
          <Button variant="secondary" label={t.cancel} onClick={onClose} />
          <Button type="submit" form={FORM_ID} loading={saving} label={t.save} />
        </>
      }
    >
      <Column as="form" id={FORM_ID} onSubmit={handleSubmit} fillWidth gap="16">
        {problem && Object.keys(errors).length === 0 && <Feedback tone="danger" description={problem.message} />}
        <Input
          id="customer-name"
          name="name"
          label={t.customers.name}
          required
          maxLength={120}
          defaultValue={customer?.name}
          {...errorProps('name')}
        />
        <Input
          id="customer-email"
          name="email"
          type="email"
          label={t.customers.emailOptional}
          maxLength={254}
          defaultValue={customer?.email ?? ''}
          {...errorProps('email')}
        />
        <Input
          id="customer-document"
          name="document"
          label={t.customers.documentOptional}
          maxLength={40}
          defaultValue={customer?.document ?? ''}
          {...errorProps('document')}
        />
      </Column>
    </Dialog>
  )
}
