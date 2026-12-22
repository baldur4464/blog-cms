import parse, { domToReact, Element, type DOMNode, type HTMLReactParserOptions } from 'html-react-parser'
import { Link } from 'react-router-dom'
import { mediaUrl } from '../api/client.js'

const options: HTMLReactParserOptions = {
  replace(node) {
    if (!(node instanceof Element)) return undefined
    if (node.name === 'a') {
      const href = node.attribs.href ?? ''
      const button = node.attribs['data-button']
      const children = domToReact(node.children as DOMNode[], options)
      if (href.startsWith('/') && !href.startsWith('/media/')) {
        return (
          <Link to={href} data-button={button}>
            {children}
          </Link>
        )
      }
      const external = /^https?:/i.test(href)
      return (
        <a
          href={href.startsWith('/media/') ? mediaUrl(href) : href}
          data-button={button}
          {...(external ? { target: '_blank', rel: 'noopener noreferrer' } : {})}
        >
          {children}
        </a>
      )
    }
    if (node.name === 'img') {
      const { src = '', alt = '' } = node.attribs
      return <img src={src.startsWith('/media/') ? mediaUrl(src) : src} alt={alt} loading="lazy" />
    }
    return undefined
  },
}

/**
 * Fließtext aus dem CMS: HTML mit festem Vokabular (ADR-027). Interne Links laufen über den
 * Router. Das CMS bereinigt das HTML beim Speichern; für HTML aus anderen Quellen ist die
 * Komponente nicht gedacht.
 */
export function RichText({ children, className = '' }: { children: string | null | undefined; className?: string }) {
  if (!children) return null
  return <div className={`prose ${className}`}>{parse(children, options)}</div>
}
