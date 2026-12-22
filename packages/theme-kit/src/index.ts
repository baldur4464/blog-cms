/**
 * blog-cms-theme-kit – SDK für Themes und eigene Headless-Frontends (ADR-023 Kapitel 11).
 * Nutzt ausschließlich die Public API des CMS.
 */
export { configure, getConfig, type KitConfig } from './config.js'
export * from './api/types.js'
export { api, ApiError, isNotFound, mediaUrl, type PostQuery } from './api/client.js'
export {
  FALLBACK_SITE,
  useCategories,
  useHomePage,
  useMenu,
  usePage,
  usePost,
  usePosts,
  useSite,
} from './api/queries.js'
export { linkHref, type Href } from './links.js'
export { detectLocale, formatDate, isSupportedLocale, localeMap, useLocale } from './locale.js'
export { applySeoHead, SEO_EMBED_ID, useSeoHead } from './seo.js'
export { Img } from './components/Img.js'
export { RichText } from './components/RichText.js'
export { SmartLink } from './components/SmartLink.js'
