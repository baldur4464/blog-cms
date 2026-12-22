import type { ResolvedLink } from './api/types.js'

export interface Href {
  href: string
  /** `true` → normales `<a>` statt Router-Link (externe URL oder reine Sprungmarke). */
  native: boolean
}

/** URL-Schema des Themes (ADR-020 Kapitel 10). `null` = nicht klickbar oder Ziel fehlt. */
export function linkHref(link: ResolvedLink | null | undefined, locale: string): Href | null {
  if (!link) return null
  const hash = link.anchor ? `#${link.anchor}` : ''
  switch (link.type) {
    case 'HOME':
      return { href: `/${locale}/${hash}`, native: false }
    case 'PAGE':
      return link.slug ? { href: `/${locale}/${link.slug}${hash}`, native: false } : null
    case 'BLOG':
      return { href: `/${locale}/blog`, native: false }
    case 'CATEGORY':
      return link.slug ? { href: `/${locale}/category/${link.slug}`, native: false } : null
    case 'URL':
      return link.url ? { href: link.url, native: true } : null
    case 'ANCHOR':
      return link.anchor ? { href: hash, native: true } : null
    default:
      return null
  }
}
