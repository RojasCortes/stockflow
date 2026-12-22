import type { Language } from './language'

const currency = new Intl.NumberFormat('en-US', { style: 'currency', currency: 'USD' })

export const formatMoney = (amount: number) => currency.format(amount)

export const formatDateTime = (iso: string, language: Language) =>
  new Intl.DateTimeFormat(language, { dateStyle: 'medium', timeStyle: 'short' }).format(new Date(iso))

/** `date` is a calendar day such as 2026-01-31, with no time zone. */
export const formatDay = (date: string, language: Language) =>
  new Intl.DateTimeFormat(language, { day: 'numeric', month: 'short', timeZone: 'UTC' }).format(new Date(date))

export const formatChange = (quantity: number) => (quantity > 0 ? `+${quantity}` : `−${-quantity}`)
