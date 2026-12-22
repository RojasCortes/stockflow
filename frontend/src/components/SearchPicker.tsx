import { Combobox } from '@once-ui-system/core'
import { useCallback, useEffect, useState } from 'react'
import { useI18n } from '../i18n/useI18n'
import type { Page } from '../lib/page'
import { useLoad } from '../lib/useLoad'

const SEARCH_DELAY_MS = 250

type Props<T> = {
  id: string
  label: string
  /** Searches the server. Declare it outside the component, or it searches on every render. */
  search: (text: string, signal: AbortSignal) => Promise<Page<T>>
  describe: (item: T) => { label: string; description?: string }
  /** Chosen item. Leave it out to clear the field after each choice. */
  selected?: T | null
  onPick: (item: T | null) => void
  description?: string
  error?: string
}

/** Finds one record among any number of them by typing part of its name. */
export function SearchPicker<T extends { id: number }>({
  id,
  label,
  search,
  describe,
  selected,
  onPick,
  description,
  error,
}: Props<T>) {
  const { t } = useI18n()
  const [text, setText] = useState(selected ? describe(selected).label : '')
  const [query, setQuery] = useState('')

  useEffect(() => {
    const timer = setTimeout(() => setQuery(text.trim()), SEARCH_DELAY_MS)
    return () => clearTimeout(timer)
  }, [text])

  const { data, loading, failed } = useLoad(
    useCallback((signal: AbortSignal) => search(query, signal), [search, query]),
  )
  const items = data?.items ?? []

  return (
    <Combobox
      id={id}
      label={label}
      description={description}
      autoComplete="off"
      // The server already filtered them.
      filter={false}
      loading={loading}
      options={items.map((item) => ({ value: String(item.id), ...describe(item) }))}
      emptyState={failed ? t.notResponding : t.noResults}
      value={text}
      onValueChange={(value) => {
        setText(value)
        // Once edited, the text no longer names the chosen item.
        if (selected && value !== describe(selected).label) onPick(null)
      }}
      onOptionSelect={(option) => {
        const item = items.find(({ id: itemId }) => String(itemId) === option.value)
        if (!item) return
        if (selected === undefined) setText('')
        onPick(item)
      }}
      error={Boolean(error)}
      errorMessage={error}
    />
  )
}
