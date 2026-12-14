/** Typen der Public API (ADR-004, ADR-020, ADR-021, ADR-022). */

export interface MediaVariant {
  url: string
  width: number
  height: number
}

export interface Media {
  id: string
  url: string
  mimeType: string
  width?: number | null
  height?: number | null
  alt?: string | null
  caption?: string | null
  variants?: Record<string, MediaVariant> | null
}

export type LinkType = 'HOME' | 'PAGE' | 'BLOG' | 'CATEGORY' | 'URL' | 'ANCHOR' | 'NONE'

/** Aufgelöstes Link-Ziel – das Frontend baut daraus die URL (ADR-020 Kapitel 7). */
export interface ResolvedLink {
  type: LinkType
  slug?: string
  anchor?: string
  url?: string
}

export interface PageResponse<T> {
  content: T[]
  page: number
  size: number
  totalElements: number
  totalPages: number
}

export interface PostSummary {
  id: string
  locale: string
  title: string
  slug: string
  excerpt: string | null
  authorUsername: string
  categoryName: string | null
  coverImage: Media | null
  publishedAt: string | null
}

export interface TranslationRef {
  locale: string
  slug: string
  status?: string
}

export interface PostDetail extends PostSummary {
  content: string
  tags: string[]
  categoryId: string | null
  availableTranslations: TranslationRef[]
}

export interface Category {
  id: string
  locale: string
  name: string
  slug: string
  description: string | null
}

// ── Seiten & Sektionen ──────────────────────────────────────────────────────

interface SectionBase<T extends string, D> {
  id: string
  type: T
  anchor?: string | null
  data: D
}

export interface Cta {
  label: string
  link: ResolvedLink | null
}

export type HeroSection = SectionBase<'hero', {
  title: string
  subtitle?: string | null
  image?: Media | null
  cta?: Cta | null
}>

export type TextSection = SectionBase<'text', {
  title?: string | null
  markdown: string
}>

export type ImageTextSection = SectionBase<'image_text', {
  title?: string | null
  markdown: string
  image?: Media | null
  imagePosition: 'LEFT' | 'RIGHT'
}>

export type FeaturesSection = SectionBase<'features', {
  title?: string | null
  items: { title: string; markdown?: string | null; image?: Media | null }[]
}>

export type CtaSection = SectionBase<'cta', {
  title: string
  markdown?: string | null
  button: Cta
}>

export type GallerySection = SectionBase<'gallery', {
  title?: string | null
  images: Media[]
}>

export type PostListSection = SectionBase<'post_list', {
  title?: string | null
  limit: number
  category?: { id: string; slug: string; name: string } | null
}>

export type Section =
  | HeroSection
  | TextSection
  | ImageTextSection
  | FeaturesSection
  | CtaSection
  | GallerySection
  | PostListSection

export interface PageDetail {
  id: string
  locale: string
  title: string
  slug: string
  seoTitle: string | null
  seoDescription: string | null
  home: boolean
  sections: Section[]
  availableTranslations: TranslationRef[]
}

// ── Menüs ───────────────────────────────────────────────────────────────────

export interface MenuItem {
  id: string
  label: string
  target: ResolvedLink
  openInNewTab: boolean
  children: MenuItem[]
}

export interface Menu {
  location: string
  items: MenuItem[]
}

// ── Website ─────────────────────────────────────────────────────────────────

/** `GET /api/public/v1/site` (ADR-022 Kapitel 5). */
export interface PublicSite {
  /** Sprache, in der Titel und Tagline geliefert wurden. */
  locale: string
  title: string
  tagline: string | null
  logo: Media | null
  defaultLocale: string
  supportedLocales: string[]
}

/** Metadaten einer Route der Website (ADR-024 Kapitel 4). Absolute URLs nur mit `app.site.public-url`. */
export interface SeoHead {
  /** 200, 404 oder 301 (dann mit `location`). */
  status: 200 | 301 | 404
  location?: string
  title?: string
  description?: string
  canonical?: string
  robots?: string
  locale?: string
  /** Kanonischer relativer Pfad, z. B. `/de/blog/mein-post`. */
  path?: string
  alternates?: { hreflang: string; href: string }[]
  openGraph?: {
    type: string
    title?: string
    description?: string
    url?: string
    image?: { url?: string; width?: number; height?: number; alt?: string }
    siteName?: string
    locale?: string
    localeAlternates?: string[]
    publishedTime?: string
    modifiedTime?: string
  }
  twitter?: { card: string }
  jsonLd?: Record<string, unknown>[]
  feeds?: { title: string; href: string }[]
}
