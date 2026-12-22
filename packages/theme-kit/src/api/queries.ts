import { useQuery } from '@tanstack/react-query'
import { api, isNotFound, type PostQuery } from './client.js'
import type { PublicSite } from './types.js'

export function useMenu(location: string, locale: string) {
  return useQuery({
    queryKey: ['menu', location, locale],
    queryFn: () => api.menu(location, locale),
    staleTime: 5 * 60_000,
  })
}

export function useHomePage(locale: string) {
  return useQuery({ queryKey: ['page', 'home', locale], queryFn: () => api.homePage(locale) })
}

export function usePage(slug: string, locale: string) {
  return useQuery({ queryKey: ['page', slug, locale], queryFn: () => api.page(slug, locale) })
}

export function usePosts(locale: string, opts: PostQuery = {}) {
  return useQuery({
    queryKey: ['posts', locale, opts],
    queryFn: () => api.posts(locale, opts),
    placeholderData: (prev) => prev,
  })
}

export function usePost(slug: string, locale: string) {
  return useQuery({ queryKey: ['post', slug, locale], queryFn: () => api.post(slug, locale) })
}

export function useCategories(locale: string) {
  return useQuery({
    queryKey: ['categories', locale],
    queryFn: () => api.categories(locale),
    staleTime: 5 * 60_000,
  })
}

/** Ersatzwerte für ein CMS ohne Site-Endpunkt (vor ADR-022). */
export const FALLBACK_SITE: PublicSite = {
  locale: 'en',
  title: 'blog-cms',
  tagline: null,
  logo: null,
  defaultLocale: 'en',
  supportedLocales: ['en'],
}

/**
 * Website-Informationen (Titel, Tagline, Logo, Sprachen). Ohne `locale` in der
 * Default-Sprache – reicht für Sprachliste und Weiterleitung.
 */
export function useSite(locale?: string) {
  return useQuery({
    queryKey: ['site', locale ?? ''],
    queryFn: () =>
      api.site(locale).catch((error: unknown) => {
        if (isNotFound(error)) return { ...FALLBACK_SITE, locale: locale ?? FALLBACK_SITE.locale }
        throw error
      }),
    staleTime: 5 * 60_000,
  })
}
