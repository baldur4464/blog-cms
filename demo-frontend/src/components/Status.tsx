import { Link, Outlet, useParams } from 'react-router-dom'
import { isSupportedLocale } from '../config'
import { useLocale, useT } from '../i18n'
import { usePageChrome } from '../layout/chrome'

export function Loading() {
  const t = useT()
  return (
    <div className="status" aria-busy="true">
      <span className="spinner" aria-hidden="true" />
      <span className="sr-only">{t('loading')}</span>
    </div>
  )
}

export function ErrorView() {
  const t = useT()
  usePageChrome({ mode: 'side', title: null })
  return (
    <div className="container status">
      <p>{t('error')}</p>
    </div>
  )
}

export function NotFound() {
  const t = useT()
  const locale = useLocale()
  usePageChrome({ mode: 'side', title: t('notFoundTitle') })
  return (
    <div className="container narrow status status--page">
      <p className="eyebrow">404</p>
      <h1>{t('notFoundTitle')}</h1>
      <p className="muted">{t('notFoundText')}</p>
      <Link to={`/${locale}/`} className="button">
        {t('backHome')}
      </Link>
    </div>
  )
}

/** Unbekannte Sprache im Pfad → 404 statt API-Aufrufen mit falscher Locale. */
export function LocaleGuard() {
  const { locale } = useParams()
  return isSupportedLocale(locale) ? <Outlet /> : <NotFound />
}
