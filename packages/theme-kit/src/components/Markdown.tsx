import ReactMarkdown, { defaultUrlTransform } from 'react-markdown'
import { Link } from 'react-router-dom'
import remarkGfm from 'remark-gfm'
import { mediaUrl } from '../api/client'

/** Markdown aus dem CMS (ADR-019). Interne Links laufen über den Router. */
export function Markdown({ children, className = '' }: { children: string | null | undefined; className?: string }) {
  if (!children) return null
  return (
    <div className={`prose ${className}`}>
      <ReactMarkdown
        remarkPlugins={[remarkGfm]}
        urlTransform={(url) => defaultUrlTransform(url.startsWith('/media/') ? mediaUrl(url) : url)}
        components={{
          a: ({ href = '', children: text }) =>
            href.startsWith('/') && !href.startsWith('/media/') ? (
              <Link to={href}>{text}</Link>
            ) : (
              <a href={href} {...(/^https?:/.test(href) ? { target: '_blank', rel: 'noopener noreferrer' } : {})}>
                {text}
              </a>
            ),
          img: ({ src, alt }) => <img src={typeof src === 'string' ? src : undefined} alt={alt ?? ''} loading="lazy" />,
        }}
      >
        {children}
      </ReactMarkdown>
    </div>
  )
}
