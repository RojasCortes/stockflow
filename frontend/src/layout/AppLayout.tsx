import {
  Avatar,
  Column,
  Dropdown,
  Icon,
  Logo,
  Nav,
  NavItem,
  NavSection,
  Option,
  Row,
  Sidebar,
  SidebarContent,
  SidebarFooter,
  SidebarHeader,
  SidebarProvider,
  SidebarTrigger,
  SkipLink,
  Spinner,
  Text,
  ThemeSwitcher,
  type IconName,
} from '@once-ui-system/core'
import { Suspense } from 'react'
import { Outlet, useLocation } from 'react-router-dom'
import { useAuth } from '../features/auth/useAuth'
import { LanguageSwitcher } from '../i18n/LanguageSwitcher'
import { useI18n } from '../i18n/useI18n'

const initials = (name: string) =>
  name
    .split(' ')
    .map((part) => part.charAt(0))
    .join('')
    .slice(0, 2)
    .toUpperCase()

type NavLink = { path: string; label: string; icon: IconName }

export function AppLayout() {
  const { state, signOut } = useAuth()
  const { t } = useI18n()
  const { pathname } = useLocation()
  if (state.status !== 'signedIn') return null
  const { user } = state

  const sections: { label?: string; links: NavLink[] }[] = [
    { links: [{ path: '/dashboard', label: t.nav.dashboard, icon: 'barChart' }] },
    {
      label: t.nav.selling,
      links: [
        { path: '/sales', label: t.nav.sales, icon: 'payment' },
        { path: '/customers', label: t.nav.customers, icon: 'people' },
      ],
    },
    {
      label: t.nav.warehouse,
      links: [
        { path: '/products', label: t.nav.products, icon: 'archive' },
        { path: '/inventory', label: t.nav.inventory, icon: 'arrowsRightLeft' },
      ],
    },
    {
      label: t.nav.management,
      links: [
        ...(user.role === 'ADMIN' ? [{ path: '/users', label: t.nav.users, icon: 'personAdd' } satisfies NavLink] : []),
        { path: '/status', label: t.nav.status, icon: 'radialGauge' },
      ],
    },
  ]

  return (
    <SidebarProvider persist="stockflow">
      <SkipLink href="#main" label={t.nav.skipToContent} />
      <Row fillWidth height="100dvh">
        <Sidebar aria-label="StockFlow" background="brand-alpha-weak" borderRight="brand-alpha-medium">
          <SidebarHeader>
            <Row fillWidth vertical="center" horizontal="between" gap="8" paddingLeft="8">
              <Logo text="StockFlow" icon="/favicon.svg" size="s" href="/dashboard" />
              {/* On a phone the drawer has its own close button. */}
              <Row s={{ hide: true }}>
                <SidebarTrigger icon="sidebar" />
              </Row>
            </Row>
          </SidebarHeader>
          <SidebarContent>
            <Nav tone="brand" aria-label={t.nav.main}>
              {sections.map(({ label, links }, i) => (
                <NavSection key={i} label={label}>
                  {links.map(({ path, label, icon }) => (
                    <NavItem
                      key={path}
                      href={path}
                      icon={icon}
                      label={label}
                      selected={pathname === path || pathname.startsWith(`${path}/`)}
                    />
                  ))}
                </NavSection>
              ))}
            </Nav>
          </SidebarContent>
          <SidebarFooter>
            <Nav aria-label={t.nav.account}>
              <Dropdown
                placement="top-start"
                trigger={<NavItem label={user.name} prefix={<Avatar size="xs" value={initials(user.name)} />} />}
              >
                <Column padding="4" gap="2" minWidth="12rem">
                  <Column paddingX="12" paddingY="8">
                    <Text textVariant="label-strong-s">{t.roles[user.role]}</Text>
                    <Text textVariant="body-default-s" onBackground="neutral-medium">
                      {user.email}
                    </Text>
                  </Column>
                  <Option
                    value="sign-out"
                    label={t.nav.signOut}
                    prefix={<Icon name="logout" size="s" />}
                    onClick={signOut}
                  />
                </Column>
              </Dropdown>
            </Nav>
          </SidebarFooter>
        </Sidebar>

        <Column
          as="main"
          id="main"
          flex={1}
          minWidth={0}
          overflowY="auto"
          horizontal="center"
          background="surface"
        >
          <Row fillWidth vertical="center" horizontal="between" paddingX="16" paddingY="8">
            {/* Opens the sidebar drawer on a phone. */}
            <Row>
              <Row hide s={{ hide: false }}>
                <SidebarTrigger />
              </Row>
            </Row>
            <Row gap="8" vertical="center">
              <LanguageSwitcher />
              <ThemeSwitcher collapsed />
            </Row>
          </Row>
          <Column maxWidth="xl" paddingX="24" paddingBottom="32" gap="24" fitHeight s={{ paddingX: '16' }}>
            <Suspense fallback={<Spinner aria-label={t.loading} />}>
              <Outlet />
            </Suspense>
          </Column>
        </Column>
      </Row>
    </SidebarProvider>
  )
}
