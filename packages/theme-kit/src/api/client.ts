import { getConfig } from '../config.js'
import type { Category, Menu, PageDetail, PageResponse, PostDetail, PostSummary, PublicSite, SeoHead } from './types.js'

export class ApiError extends Error {
  readonly status: number

  constructor(status: number, message: string) {
    super(message)
    this.status = status
  }
}

export function isNotFound(error: unknown): boolean {
  return error instanceof ApiError && error.status === 404
}

async function get<T>(path: string, params: Record<string, string | number | undefined> = {}): Promise<T> {
  const query = new URLSearchParams()
  for (const [key, value] of Object.entries(params)) {
    if (value !== undefined && value !== '') query.set(key, String(value))
  }
  const qs = query.size ? `?${query}` : ''
  const res = await fetch(`${getConfig().apiUrl}/api/public/v1${path}${qs}`, {
    headers: { Accept: 'application/json' },
  })
  if (!res.ok) {
    throw new ApiError(res.status, `${res.status} ${res.statusText}`)
  }
  return res.json() as Promise<T>
}

/** Medien-URLs kommen relativ (`/media/…`) – bei separatem Backend die Origin voranstellen. */
export function mediaUrl(url: string): string {
  return url.startsWith('/') ? `${getConfig().apiUrl}${url}` : url
}

export interface PostQuery {
  page?: number
  size?: number
  category?: string
}

export const api = {
  /** Titel, Tagline, Logo und Sprachen (ADR-022). Ohne `locale` → Default-Sprache. */
  site: (locale?: string) => get<PublicSite>('/site', { locale }),
  homePage: (locale: string) => get<PageDetail>('/pages/home', { locale }),
  page: (slug: string, locale: string) => get<PageDetail>(`/pages/${encodeURIComponent(slug)}`, { locale }),
  menu: (location: string, locale: string) => get<Menu>(`/menus/${location}`, { locale }),
  posts: (locale: string, opts: PostQuery = {}) =>
    get<PageResponse<PostSummary>>('/posts', { locale, ...opts }),
  post: (slug: string, locale: string) => get<PostDetail>(`/posts/${encodeURIComponent(slug)}`, { locale }),
  categories: (locale: string) => get<Category[]>('/categories', { locale }),
  /** Metadaten für einen Pfad der Website inkl. Query (ADR-024 Kapitel 6). */
  seo: (path: string) => get<SeoHead>('/seo', { path }),
}
