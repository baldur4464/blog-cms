import { useEffect, useLayoutEffect, useState } from 'react'
import { Link, Outlet, useLocation } from 'react-router-dom'
import { Img, type MenuItem, SmartLink, useLocale, useMenu, useSeoHead, useSite } from '@blog-cms/theme-kit'
import { ThemeToggle } from '../components/ThemeToggle'
import { useT } from '../i18n'
import { type Chrome, ChromeContext } from './chrome'

/** Dauer des Menü-Morphs (CSS --morph). */
const MORPH_MS = 800
/** Scrollstrecke in px, über die der Übergang über dem Hero abläuft. */
const SCROLL_RANGE = 160

/**
 * Seitenrahmen. Das Menü ist ein einziges fixiertes Element, das zwischen zwei Formen
 * animiert: Leiste oben (Seiten mit Hero) bzw. Spalte links (alles andere).
 */
export function Layout() {
  const locale = useLocale()
  const { pathname, search, hash } = useLocation()
  // Titel, Beschreibung, Canonical, hreflang, Open Graph (ADR-024)
  useSeoHead(pathname + search)
  const [chrome, setChrome] = useState<Chrome | null>(null)
  const [animate, setAnimate] = useState(false)
  const [scrolled, setScrolled] = useState(false)
  const [drawerOpen, setDrawerOpen] = useState(false)
  const [settledKey, setSettledKey] = useState('')

  const mode = chrome?.mode ?? 'side'
  const overlay = mode === 'top' && !!chrome?.overlay
  // Nach Abschluss des Morphs folgt die Leiste direkt dem Scrollen (ohne Transition-Verzug).
  const layoutKey = `${mode}-${overlay}`
  const settled = settledKey === layoutKey

  useEffect(() => {
    const id = window.setTimeout(() => setSettledKey(layoutKey), MORPH_MS)
    return () => window.clearTimeout(id)
  }, [layoutKey])

  // Erste Darstellung ohne Animation, danach animieren alle Wechsel.
  useEffect(() => {
    if (!chrome || animate) return
    const id = requestAnimationFrame(() => requestAnimationFrame(() => setAnimate(true)))
    return () => cancelAnimationFrame(id)
  }, [chrome, animate])

  // Scroll-Fortschritt 0…1 als CSS-Variable --p: Leiste → Pille, Glas → Fläche,
  // Hero-Rundung. Direkt am DOM (pro Frame), ohne React-Render.
  useEffect(() => {
    let frame = 0
    const update = () => {
      frame = 0
      const p = Math.min(1, Math.max(0, window.scrollY / SCROLL_RANGE))
      document.documentElement.style.setProperty('--p', p.toFixed(3))
      setScrolled(p >= 0.5)
    }
    const onScroll = () => {
      if (!frame) frame = requestAnimationFrame(update)
    }
    update()
    window.addEventListener('scroll', onScroll, { passive: true })
    return () => {
      window.removeEventListener('scroll', onScroll)
      cancelAnimationFrame(frame)
    }
  }, [])

  // Neue Seite → nach oben (Sprungmarken übernimmt die jeweilige Route).
  // Der mobile Drawer schließt sich über onNavigate der Links.
  useLayoutEffect(() => {
    if (!hash) window.scrollTo({ top: 0, behavior: 'instant' })
  }, [pathname, hash])

  useEffect(() => {
    document.documentElement.lang = locale
  }, [locale])

  const classes = [
    'site',
    `site--${mode}`,
    overlay && 'site--overlay',
    overlay && !scrolled && 'site--transparent',
    settled && 'site--settled',
    !chrome && 'site--pending',
    animate && 'site--animate',
    drawerOpen && 'site--drawer-open',
  ]
    .filter(Boolean)
    .join(' ')

  return (
    <ChromeContext.Provider value={setChrome}>
      <div className={classes}>
        <Nav
          mode={mode}
          alternates={chrome?.alternates ?? {}}
          drawerOpen={drawerOpen}
          onToggleDrawer={() => setDrawerOpen((o) => !o)}
          onNavigate={() => setDrawerOpen(false)}
        />
        <div className="site__body">
          <main className="site__main">
            <Outlet />
          </main>
          <Footer />
        </div>
      </div>
    </ChromeContext.Provider>
  )
}

// ── Navigation ──────────────────────────────────────────────────────────────

interface NavProps {
  mode: string
  alternates: Record<string, string>
  drawerOpen: boolean
  onToggleDrawer: () => void
  onNavigate: () => void
}

/**
 * Der Rahmen (`.nav`) bleibt bestehen und animiert Größe/Position; der Inhalt wird bei
 * jedem Moduswechsel neu gemountet (`key`) → Einträge blenden gestaffelt ein.
 */
function Nav({ mode, alternates, drawerOpen, onToggleDrawer, onNavigate }: NavProps) {
  const locale = useLocale()
  const t = useT()
  const { data: menu } = useMenu('header', locale)
  const { data: site } = useSite(locale)
  const title = site?.title ?? ''
  let index = 0

  return (
    <header className="nav">
      <div className="nav__inner" key={mode}>
        <Link to={`/${locale}/`} className="nav__brand" onClick={onNavigate} style={{ '--i': index++ } as React.CSSProperties}>
          {/* Mit Logo ersetzt es den Titel (der Titel bleibt Alternativtext). */}
          {site?.logo ? (
            <Img media={site.logo} alt={title} className="nav__logo--image" sizes="320px" eager />
          ) : (
            <>
              <span className="nav__logo" aria-hidden="true">
                {title.charAt(0)}
              </span>
              {title}
            </>
          )}
        </Link>
        {site?.tagline && (
          <p className="nav__tagline" style={{ '--i': index++ } as React.CSSProperties}>
            {site.tagline}
          </p>
        )}

        <button
          type="button"
          className="nav__burger"
          aria-expanded={drawerOpen}
          aria-controls="nav-panel"
          aria-label={drawerOpen ? t('close') : t('menu')}
          onClick={onToggleDrawer}
        >
          <span />
          <span />
          <span />
        </button>

        <div className="nav__panel" id="nav-panel">
          <ul className="nav__menu">
            {menu?.items.map((item) => (
              <NavItem key={item.id} item={item} index={index++} onNavigate={onNavigate} />
            ))}
          </ul>
          <div className="nav__tools" style={{ '--i': index++ } as React.CSSProperties}>
            <LanguageSwitcher alternates={alternates} onNavigate={onNavigate} />
            <ThemeToggle />
          </div>
        </div>
      </div>
      <div className="nav__backdrop" onClick={onToggleDrawer} aria-hidden="true" />
    </header>
  )
}

function NavItem({ item, index, onNavigate }: { item: MenuItem; index: number; onNavigate: () => void }) {
  const hasChildren = item.children.length > 0
  return (
    <li className={`nav__item ${hasChildren ? 'nav__item--parent' : ''}`} style={{ '--i': index } as React.CSSProperties}>
      <SmartLink link={item.target} newTab={item.openInNewTab} className="nav__link" onClick={onNavigate}>
        {item.label}
        {hasChildren && <span className="nav__caret" aria-hidden="true" />}
      </SmartLink>
      {hasChildren && (
        <ul className="nav__submenu">
          {item.children.map((child) => (
            <li key={child.id}>
              <SmartLink link={child.target} newTab={child.openInNewTab} className="nav__sublink" onClick={onNavigate}>
                {child.label}
              </SmartLink>
            </li>
          ))}
        </ul>
      )}
    </li>
  )
}

function LanguageSwitcher({ alternates, onNavigate }: { alternates: Record<string, string>; onNavigate: () => void }) {
  const locale = useLocale()
  const t = useT()
  const locales = useSite().data?.supportedLocales ?? []
  if (locales.length < 2) return null
  return (
    <nav className="lang" aria-label={t('language')}>
      {locales.map((l) => (
        <Link
          key={l}
          to={alternates[l] ?? `/${l}/`}
          className={`lang__link ${l === locale ? 'is-active' : ''}`}
          aria-current={l === locale ? 'true' : undefined}
          hrefLang={l}
          onClick={onNavigate}
        >
          {l.toUpperCase()}
        </Link>
      ))}
    </nav>
  )
}

// ── Footer ──────────────────────────────────────────────────────────────────

function Footer() {
  const locale = useLocale()
  const { data: menu } = useMenu('footer', locale)
  const { data: site } = useSite(locale)
  const items = menu?.items ?? []

  return (
    <footer className="footer">
      <div className="container footer__inner">
        <span className="muted">
          © {new Date().getFullYear()} {site?.title}
        </span>
        {items.length > 0 && (
          <ul className="footer__menu">
            {items.flatMap((item) => [item, ...item.children]).map((item) => (
              <li key={item.id}>
                <SmartLink link={item.target} newTab={item.openInNewTab}>
                  {item.label}
                </SmartLink>
              </li>
            ))}
          </ul>
        )}
      </div>
    </footer>
  )
}
