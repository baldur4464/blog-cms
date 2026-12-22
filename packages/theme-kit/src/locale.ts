import { useParams } from 'react-router-dom'
import type { PublicSite } from './api/types.js'

type SiteLocales = Pick<PublicSite, 'defaultLocale' | 'supportedLocales'>

/** Aktuelle Sprache aus der URL (`/{locale}/…`, ADR-020 Kapitel 10); `fallback` außerhalb davon. */
export function useLocale(fallback = ''): string {
  return useParams().locale ?? fallback
}

export function isSupportedLocale(site: SiteLocales, locale: string | undefined): locale is string {
  return !!locale && site.supportedLocales.includes(locale)
}

/** Bevorzugte Sprache des Browsers, sofern das CMS sie anbietet – sonst die Default-Sprache. */
export function detectLocale(site: SiteLocales, languages: readonly string[] = navigator.languages ?? []): string {
  for (const lang of languages) {
    const short = lang.toLowerCase().split('-')[0]
    if (site.supportedLocales.includes(lang)) return lang
    if (site.supportedLocales.includes(short)) return short
  }
  return site.defaultLocale
}

/** Ziel je Sprache für einen Sprachumschalter, z. B. `localeMap(site, (l) => `/${l}/blog`)`. */
export function localeMap(site: SiteLocales, path: (locale: string) => string): Record<string, string> {
  return Object.fromEntries(site.supportedLocales.map((l) => [l, path(l)]))
}

export function formatDate(iso: string | null | undefined, locale: string): string {
  if (!iso) return ''
  return new Intl.DateTimeFormat(locale, { dateStyle: 'long' }).format(new Date(iso))
}
