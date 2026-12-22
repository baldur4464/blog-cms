import type { ReactNode } from 'react'
import { Link, NavLink } from 'react-router-dom'
import type { ResolvedLink } from '../api/types.js'
import { useLocale } from '../locale.js'
import { linkHref } from '../links.js'

interface Props {
  link: ResolvedLink | null | undefined
  newTab?: boolean
  className?: string
  children: ReactNode
  onClick?: () => void
}

/** Link auf ein CMS-Ziel. Nicht auflösbare Ziele werden als reiner Text dargestellt. */
export function SmartLink({ link, newTab, className, children, onClick }: Props) {
  const locale = useLocale()
  const target = linkHref(link, locale)

  if (!target) {
    return <span className={className}>{children}</span>
  }
  const tabProps = newTab ? { target: '_blank', rel: 'noopener noreferrer' } : {}
  if (target.native) {
    return (
      <a href={target.href} className={className} onClick={onClick} {...tabProps}>
        {children}
      </a>
    )
  }
  // Ohne Sprungmarke → NavLink, damit die aktive Seite `aria-current="page"` bekommt.
  const RouterLink = target.href.includes('#') ? Link : NavLink
  return (
    <RouterLink to={target.href} end className={className} onClick={onClick} {...tabProps}>
      {children}
    </RouterLink>
  )
}
