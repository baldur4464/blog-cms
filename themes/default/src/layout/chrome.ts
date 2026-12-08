import { useLocale, useSite } from '@blog-cms/theme-kit'
import { createContext, useContext, useEffect } from 'react'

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

  // Titel & Beschreibung bei Navigation im Browser. Beim ersten Aufruf setzt sie das CMS
  // bereits serverseitig an der Marke <!--blog-cms:head--> (ADR-024).
  const { data: site } = useSite(useLocale())
  const siteTitle = site?.title
  const fallbackDescription = site?.tagline ?? ''

  useEffect(() => {
    if (title === undefined || siteTitle === undefined) return
    document.title = title ? `${title} · ${siteTitle}` : siteTitle
    setMetaDescription(description || (title ? '' : fallbackDescription))
  }, [title, description, siteTitle, fallbackDescription])
}

function setMetaDescription(content: string) {
  let meta = document.querySelector<HTMLMetaElement>('meta[name="description"]')
  if (!meta) {
    meta = document.createElement('meta')
    meta.name = 'description'
    document.head.append(meta)
  }
  meta.content = content
}
