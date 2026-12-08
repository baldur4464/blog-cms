import { createContext, useContext, useEffect } from 'react'
import { SITE_TITLE } from '../config'

/**
 * „Chrome" = alles um den Inhalt herum: Position des Menüs, Sprachumschalter-Ziele,
 * Fenstertitel. Routen melden ihren Bedarf, das Layout setzt ihn um.
 *
 * - `top`:  Seite mit Hero → Menü als Leiste ganz oben
 * - `side`: alles andere → Menü weicht nach links aus
 */
export type NavMode = 'top' | 'side'

export interface Chrome {
  mode: NavMode
  /** Erste Sektion ist ein Hero → Kopfleiste liegt transparent darüber. */
  overlay: boolean
  /** Ziel je Sprache für den Sprachumschalter; fehlende Sprachen → Startseite. */
  alternates: Record<string, string>
}

export const ChromeContext = createContext<(chrome: Chrome) => void>(() => {})

interface ChromeRequest {
  /** `undefined` = Daten laden noch → bisherigen Zustand behalten (kein Flackern). */
  mode: NavMode | undefined
  overlay?: boolean
  alternates?: Record<string, string>
  title?: string | null
  description?: string | null
}

export function usePageChrome({ mode, overlay = false, alternates = {}, title, description }: ChromeRequest) {
  const setChrome = useContext(ChromeContext)
  const alternatesKey = JSON.stringify(alternates)

  useEffect(() => {
    if (mode) setChrome({ mode, overlay, alternates: JSON.parse(alternatesKey) })
  }, [setChrome, mode, overlay, alternatesKey])

  useEffect(() => {
    if (title === undefined) return
    document.title = title ? `${title} · ${SITE_TITLE}` : SITE_TITLE
    document.querySelector('meta[name="description"]')?.setAttribute('content', description ?? '')
  }, [title, description])
}
