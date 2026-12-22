import { useEffect } from 'react'
import { useQuery } from '@tanstack/react-query'
import { api } from './api/client.js'
import type { SeoHead } from './api/types.js'

/**
 * Metadaten im `<head>` (ADR-024 Kapitel 5 und 6).
 *
 * Beim ersten Aufruf setzt das CMS die Tags bereits serverseitig an der Marke
 * `<!--blog-cms:head-->` und bettet den `SeoHead` als JSON ein. `useSeoHead()` übernimmt ihn
 * ohne weiteren Request und aktualisiert `<head>` bei jeder weiteren Navigation über
 * `GET /api/public/v1/seo?path=…`.
 *
 * Alle verwalteten Elemente tragen das Attribut `data-seo`; eigene Tags eines Themes ohne
 * dieses Attribut bleiben unberührt.
 */

/** ID des eingebetteten JSON (`<script id="blog-cms-seo" type="application/json">`). */
export const SEO_EMBED_ID = 'blog-cms-seo'
const MARK = 'data-seo'

let embedded: { path: string; head: SeoHead } | null | undefined

/** Eingebetteter SeoHead – nur für den Pfad, mit dem die Seite geladen wurde. */
function embeddedFor(path: string): SeoHead | undefined {
  if (embedded === undefined) {
    embedded = null
    const el = typeof document === 'undefined' ? null : document.getElementById(SEO_EMBED_ID)
    if (el?.textContent) {
      try {
        embedded = { path: window.location.pathname + window.location.search, head: JSON.parse(el.textContent) }
      } catch {
        embedded = null
      }
    }
  }
  return embedded && embedded.path === path ? embedded.head : undefined
}

/**
 * Hält `<head>` für den aktuellen Pfad aktuell und liefert den `SeoHead`, z. B. um bei
 * `status: 404` eine eigene Fehlerseite zu zeigen. `path` inkl. Query, z. B.
 * `location.pathname + location.search`.
 */
export function useSeoHead(path: string): SeoHead | undefined {
  const initial = embeddedFor(path)
  const { data } = useQuery({
    queryKey: ['seo', path],
    queryFn: () => api.seo(path),
    initialData: initial,
    staleTime: 60_000,
  })
  useEffect(() => {
    if (data) applySeoHead(data)
  }, [data])
  return data
}

/** Ersetzt alle verwalteten Tags in `<head>` durch die des `SeoHead`. */
export function applySeoHead(head: SeoHead): void {
  document.head.querySelectorAll(`[${MARK}]`).forEach((el) => el.remove())
  if (head.locale) document.documentElement.lang = head.locale
  if (head.title) document.title = head.title

  const tags: HTMLElement[] = []
  const meta = (attr: 'name' | 'property', key: string, content: string | number | undefined | null) => {
    if (content === undefined || content === null || content === '') return
    const el = document.createElement('meta')
    el.setAttribute(attr, key)
    el.content = String(content)
    tags.push(el)
  }
  const link = (attrs: Record<string, string>) => {
    const el = document.createElement('link')
    for (const [k, v] of Object.entries(attrs)) el.setAttribute(k, v)
    tags.push(el)
  }

  meta('name', 'description', head.description)
  meta('name', 'robots', head.robots)
  if (head.canonical) link({ rel: 'canonical', href: head.canonical })
  for (const alt of head.alternates ?? []) link({ rel: 'alternate', hreflang: alt.hreflang, href: alt.href })
  for (const feed of head.feeds ?? []) {
    link({ rel: 'alternate', type: 'application/rss+xml', title: feed.title, href: feed.href })
  }

  const og = head.openGraph
  if (og) {
    meta('property', 'og:type', og.type)
    meta('property', 'og:title', og.title)
    meta('property', 'og:description', og.description)
    meta('property', 'og:url', og.url)
    meta('property', 'og:site_name', og.siteName)
    meta('property', 'og:locale', og.locale)
    for (const l of og.localeAlternates ?? []) meta('property', 'og:locale:alternate', l)
    if (og.image?.url) {
      meta('property', 'og:image', og.image.url)
      meta('property', 'og:image:width', og.image.width)
      meta('property', 'og:image:height', og.image.height)
      meta('property', 'og:image:alt', og.image.alt)
    }
    meta('property', 'article:published_time', og.publishedTime)
    meta('property', 'article:modified_time', og.modifiedTime)
  }
  meta('name', 'twitter:card', head.twitter?.card)

  for (const ld of head.jsonLd ?? []) {
    const el = document.createElement('script')
    el.type = 'application/ld+json'
    el.textContent = JSON.stringify(ld)
    tags.push(el)
  }

  for (const el of tags) el.setAttribute(MARK, '')
  document.head.append(...tags)
}
