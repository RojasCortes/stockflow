import { Button, Table, Tag, useToast, type TableColumn } from '@once-ui-system/core'
import { LoadFailed } from '../../components/LoadFailed'
import { PageHeader } from '../../components/PageHeader'
import { useI18n } from '../../i18n/useI18n'
import { useDialog } from '../../lib/useDialog'
import { useLoad } from '../../lib/useLoad'
import { useAuth } from '../auth/useAuth'
import { UserDialog } from './UserDialog'
import { getUsers, type Account } from './usersApi'

export function UsersPage() {
  const { t } = useI18n()
  const { state } = useAuth()
  const { addToast } = useToast()
  const dialog = useDialog<Account>()
  const { data, loading, failed, reload } = useLoad(getUsers)

  const columns: TableColumn<Account>[] = [
    { key: 'name', header: t.users.name, phone: 'title', cell: (user) => user.name },
    { key: 'email', header: t.users.email, phone: 'subtitle', cell: (user) => user.email },
    { key: 'role', header: t.users.role, phone: 'meta', cell: (user) => t.roles[user.role] },
    {
      key: 'active',
      header: t.users.access,
      phone: 'meta',
      cell: (user) => (
        <Tag
          size="s"
          tone={user.active ? 'success' : 'neutral'}
          label={user.active ? t.users.active : t.users.inactive}
        />
      ),
    },
  ]

  return (
    <>
      <PageHeader title={t.nav.users}>
        <Button prefixIcon="plus" label={t.users.new} onClick={() => dialog.show(null)} />
      </PageHeader>
      {failed ? (
        <LoadFailed title={t.users.loadFailed} onRetry={reload} />
      ) : (
        <Table
          aria-label={t.nav.users}
          columns={columns}
          rows={data ?? []}
          getRowId={(user) => String(user.id)}
          getRowLabel={(user) => user.name}
          loading={loading}
          keepRowsWhileLoading={data !== undefined}
          actions={[{ icon: 'edit', label: t.edit, onClick: (user) => dialog.show(user) }]}
        />
      )}
      <UserDialog
        key={dialog.key}
        open={dialog.open}
        user={dialog.item}
        isSelf={state.status === 'signedIn' && state.user.id === dialog.item?.id}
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
