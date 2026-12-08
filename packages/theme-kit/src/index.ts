/**
 * @blog-cms/theme-kit – SDK für Themes und eigene Headless-Frontends (ADR-023 Kapitel 11).
 * Nutzt ausschließlich die Public API des CMS.
 */
export { configure, getConfig, type KitConfig } from './config'
export * from './api/types'
export { api, ApiError, isNotFound, mediaUrl, type PostQuery } from './api/client'
export {
  FALLBACK_SITE,
  useCategories,
  useHomePage,
  useMenu,
  usePage,
  usePost,
  usePosts,
  useSite,
} from './api/queries'
export { linkHref, type Href } from './links'
export { detectLocale, formatDate, isSupportedLocale, localeMap, useLocale } from './locale'
export { applySeoHead, SEO_EMBED_ID, useSeoHead } from './seo'
export { Img } from './components/Img'
export { Markdown } from './components/Markdown'
export { SmartLink } from './components/SmartLink'
