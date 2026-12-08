const env = import.meta.env

/** Basis-URL des Backends; leer = gleiche Origin. */
export const API_URL: string = (env.VITE_API_URL ?? '').replace(/\/$/, '')

export const SITE_TITLE: string = env.VITE_SITE_TITLE || 'Demo'

/** Unterstützte Sprachen – müssen zu `app.i18n.supported-locales` im Backend passen. */
export const LOCALES: string[] = (env.VITE_LOCALES || 'de,en')
  .split(',')
  .map((l: string) => l.trim())
  .filter(Boolean)

export const DEFAULT_LOCALE: string = env.VITE_DEFAULT_LOCALE || LOCALES[0]

export function isSupportedLocale(locale: string | undefined): locale is string {
  return !!locale && LOCALES.includes(locale)
}

/** Bevorzugte Sprache des Browsers, sonst Default. */
export function detectLocale(): string {
  for (const lang of navigator.languages ?? []) {
    const short = lang.toLowerCase().split('-')[0]
    if (LOCALES.includes(lang)) return lang
    if (LOCALES.includes(short)) return short
  }
  return DEFAULT_LOCALE
}
