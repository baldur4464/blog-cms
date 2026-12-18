import { createContext, useContext, useEffect } from 'react'

/**
 * „Chrome" = alles um den Inhalt herum: Position des Menüs und Sprachumschalter-Ziele.
 * Routen melden ihren Bedarf, das Layout setzt ihn um. Titel und Metadaten kommen aus dem
 * SeoHead des CMS (`useSeoHead` im Layout, ADR-024).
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
}

export function usePageChrome({ mode, overlay = false, alternates = {} }: ChromeRequest) {
  const setChrome = useContext(ChromeContext)
  const alternatesKey = JSON.stringify(alternates)

  useEffect(() => {
    if (mode) setChrome({ mode, overlay, alternates: JSON.parse(alternatesKey) })
  }, [setChrome, mode, overlay, alternatesKey])
}
