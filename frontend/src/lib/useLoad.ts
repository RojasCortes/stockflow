import { useCallback, useEffect, useState } from 'react'

type Result<T> = {
  data?: T
  failed: boolean
  load?: (signal: AbortSignal) => Promise<T>
  version: number
}

/**
 * Runs `load` whenever it changes (wrap it in useCallback) or `reload` is called.
 * The previous data stays available while new data loads.
 */
export function useLoad<T>(load: (signal: AbortSignal) => Promise<T>) {
  const [version, setVersion] = useState(0)
  const [result, setResult] = useState<Result<T>>({ failed: false, version })

  useEffect(() => {
    const controller = new AbortController()
    load(controller.signal)
      .then((data) => setResult({ data, failed: false, load, version }))
      .catch(() => {
        if (controller.signal.aborted) return
        setResult((previous) => ({ data: previous.data, failed: true, load, version }))
      })
    return () => controller.abort()
  }, [load, version])

  const reload = useCallback(() => setVersion((v) => v + 1), [])
  const loading = result.load !== load || result.version !== version

  return { data: result.data, loading, failed: result.failed && !loading, reload }
}
