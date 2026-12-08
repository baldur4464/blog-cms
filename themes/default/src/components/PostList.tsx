import { Link } from 'react-router-dom'
import { formatDate, type PostSummary, useLocale } from '@blog-cms/theme-kit'
import { useT } from '../i18n'

/** Schlichte Beitragsliste: Datum, Titel, Auszug. */
export function PostList({ posts }: { posts: PostSummary[] }) {
  const locale = useLocale()
  const t = useT()

  if (posts.length === 0) {
    return <p className="muted">{t('noPosts')}</p>
  }
  return (
    <ul className="post-list">
      {posts.map((post) => (
        <li key={post.id} className="post-list__item">
          <div className="post-meta">
            {post.categoryName && <span className="chip">{post.categoryName}</span>}
            <time dateTime={post.publishedAt ?? undefined}>{formatDate(post.publishedAt, locale)}</time>
          </div>
          <h3 className="post-list__title">
            <Link to={`/${locale}/blog/${post.slug}`}>{post.title}</Link>
          </h3>
          {post.excerpt && <p className="post-list__excerpt">{post.excerpt}</p>}
          <Link to={`/${locale}/blog/${post.slug}`} className="text-link post-list__more" tabIndex={-1}>
            {t('readMore')} <span className="button__arrow" aria-hidden="true">→</span>
          </Link>
        </li>
      ))}
    </ul>
  )
}
