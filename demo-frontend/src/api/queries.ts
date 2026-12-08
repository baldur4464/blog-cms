import { useQuery } from '@tanstack/react-query'
import { api, type PostQuery } from './client'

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
