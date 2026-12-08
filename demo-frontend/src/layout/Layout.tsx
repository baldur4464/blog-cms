import { useEffect, useLayoutEffect, useState } from 'react'
import { Link, Outlet, useLocation } from 'react-router-dom'
import { useMenu } from '../api/queries'
import type { MenuItem } from '../api/types'
import { SmartLink } from '../components/SmartLink'
import { LOCALES, SITE_TITLE } from '../config'
import { useLocale, useT } from '../i18n'
import { type Chrome, ChromeContext } from './chrome'

/**
 * Seitenrahmen. Das Menü ist ein einziges fixiertes Element, das zwischen zwei Formen
 * animiert: Leiste oben (Seiten mit Hero) bzw. Spalte links (alles andere).
 */
export function Layout() {
  const locale = useLocale()
  const { pathname, hash } = useLocation()
  const [chrome, setChrome] = useState<Chrome | null>(null)
  const [animate, setAnimate] = useState(false)
  const [scrolled, setScrolled] = useState(false)
  const [drawerOpen, setDrawerOpen] = useState(false)

  const mode = chrome?.mode ?? 'side'
  const overlay = mode === 'top' && !!chrome?.overlay

  // Erste Darstellung ohne Animation, danach animieren alle Wechsel.
  useEffect(() => {
    if (!chrome || animate) return
    const id = requestAnimationFrame(() => requestAnimationFrame(() => setAnimate(true)))
    return () => cancelAnimationFrame(id)
  }, [chrome, animate])

  useEffect(() => {
    const onScroll = () => setScrolled(window.scrollY > 24)
    onScroll()
    window.addEventListener('scroll', onScroll, { passive: true })
    return () => window.removeEventListener('scroll', onScroll)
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
  let index = 0

  return (
    <header className="nav">
      <div className="nav__inner" key={mode}>
        <Link to={`/${locale}/`} className="nav__brand" onClick={onNavigate} style={{ '--i': index++ } as React.CSSProperties}>
          <span className="nav__logo" aria-hidden="true" />
          {SITE_TITLE}
        </Link>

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
          <LanguageSwitcher alternates={alternates} index={index++} onNavigate={onNavigate} />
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

function LanguageSwitcher({ alternates, index, onNavigate }: { alternates: Record<string, string>; index: number; onNavigate: () => void }) {
  const locale = useLocale()
  const t = useT()
  if (LOCALES.length < 2) return null
  return (
    <nav className="lang" aria-label={t('language')} style={{ '--i': index } as React.CSSProperties}>
      {LOCALES.map((l) => (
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
  const items = menu?.items ?? []

  return (
    <footer className="footer">
      <div className="container footer__inner">
        <span className="muted">
          © {new Date().getFullYear()} {SITE_TITLE}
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
