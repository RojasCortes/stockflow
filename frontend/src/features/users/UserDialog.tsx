import { Button, Column, Dialog, Feedback, Input, Select, Switch } from '@once-ui-system/core'
import { useState, type FormEvent } from 'react'
import { useI18n } from '../../i18n/useI18n'
import { readProblem } from '../../lib/problem'
import type { User } from '../auth/authApi'
import { createUser, updateUser, type Account } from './usersApi'

const FORM_ID = 'user-form'

type Props = {
  open: boolean
  user: Account | null
  /** The account belongs to the person signed in, who cannot remove their own access. */
  isSelf: boolean
  onClose: () => void
  onSaved: (user: Account) => void
}

/** Mount it with a new `key` each time it opens. */
export function UserDialog({ open, user, isSelf, onClose, onSaved }: Props) {
  const { t } = useI18n()
  const [role, setRole] = useState<User['role']>(user?.role ?? 'EMPLOYEE')
  const [active, setActive] = useState(user?.active ?? true)
  const [problem, setProblem] = useState<{ message: string; fields: Record<string, string> } | null>(null)
  const [saving, setSaving] = useState(false)
  const errors = problem?.fields ?? {}
  const errorProps = (field: string) => ({ error: Boolean(errors[field]), errorMessage: errors[field] })

  async function handleSubmit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault()
    const form = new FormData(event.currentTarget)
    const input = { name: String(form.get('name')), role, password: String(form.get('password')) }
    setSaving(true)
    setProblem(null)
    try {
      onSaved(
        user
          ? await updateUser(user.id, { ...input, active })
          : await createUser({ ...input, email: String(form.get('email')) }),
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
      title={user ? t.users.edit : t.users.new}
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
          id="user-name"
          name="name"
          label={t.users.name}
          required
          maxLength={120}
          defaultValue={user?.name}
          {...errorProps('name')}
        />
        <Input
          id="user-email"
          name="email"
          type="email"
          label={t.users.email}
          autoComplete="off"
          required
          maxLength={254}
          defaultValue={user?.email}
          disabled={Boolean(user)}
          {...errorProps('email')}
        />
        <Input
          id="user-password"
          name="password"
          type="password"
          reveal={false}
          label={user ? t.users.newPasswordOptional : t.users.password}
          description={t.users.passwordHint}
          autoComplete="new-password"
          required={!user}
          minLength={12}
          maxLength={64}
          {...errorProps('password')}
        />
        <Select
          id="user-role"
          label={t.users.role}
          options={(['EMPLOYEE', 'ADMIN'] as const).map((value) => ({ value, label: t.roles[value] }))}
          value={role}
          onValueChange={(value) => setRole(value as User['role'])}
          disabled={isSelf}
          {...errorProps('role')}
        />
        {user && (
          <Switch
            label={t.users.hasAccess}
            checked={active}
            onCheckedChange={setActive}
            disabled={isSelf}
          />
        )}
      </Column>
    </Dialog>
  )
}
