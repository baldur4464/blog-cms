import { useEffect } from 'react'
import { useLocation } from 'react-router-dom'
import type { PageDetail } from '@blog-cms/theme-kit'
import { usePageChrome } from '../layout/chrome'
import { Sections } from '../sections/Sections'

/** Darstellung einer Seite aus Sektionen – gemeinsam für Startseite und `/{locale}/{slug}`. */
export function PageView({ page }: { page: PageDetail }) {
  const hasHero = page.sections.some((s) => s.type === 'hero')
  const alternates = Object.fromEntries(
    page.availableTranslations
      .filter((tr) => !tr.status || tr.status === 'PUBLISHED')
      .map((tr) => [tr.locale, page.home ? `/${tr.locale}/` : `/${tr.locale}/${tr.slug}`]),
  )

  usePageChrome({
    mode: hasHero ? 'top' : 'side',
    overlay: page.sections[0]?.type === 'hero',
    alternates,
    title: page.home ? null : page.seoTitle || page.title,
    description: page.seoDescription,
  })
  useScrollToHash()

  return (
    <article className="page">
      {!hasHero && (
        <header className="container narrow page__header">
          <h1>{page.title}</h1>
        </header>
      )}
      <Sections sections={page.sections} />
    </article>
  )
}

/** Sprungmarke nach dem Laden ansteuern (`/de/leistungen#beratung`). */
function useScrollToHash() {
  const { hash } = useLocation()
  useEffect(() => {
    if (!hash) return
    const el = document.getElementById(decodeURIComponent(hash.slice(1)))
    el?.scrollIntoView({ behavior: 'smooth' })
  }, [hash])
}
