import { Link, useParams, useSearchParams } from 'react-router-dom'
import { isNotFound } from '../api/client'
import { useCategories, useHomePage, usePage, usePost, usePosts } from '../api/queries'
import { Img } from '../components/Img'
import { Markdown } from '../components/Markdown'
import { PostList } from '../components/PostList'
import { ErrorView, Loading, NotFound } from '../components/Status'
import { LOCALES } from '../config'
import { formatDate, useLocale, useT } from '../i18n'
import { usePageChrome } from '../layout/chrome'
import { PageView } from './PageView'

const PAGE_SIZE = 10

function localeMap(path: (locale: string) => string) {
  return Object.fromEntries(LOCALES.map((l) => [l, path(l)]))
}

/** `/{locale}/` – Startseite; ohne Startseite Fallback auf die Blog-Übersicht (ADR-020 Kapitel 5). */
export function HomeRoute() {
  const locale = useLocale()
  const { data, error, isPending } = useHomePage(locale)

  if (isPending) return <Loading />
  if (isNotFound(error)) return <BlogRoute home />
  if (error) return <ErrorView />
  return <PageView page={data} />
}

/** `/{locale}/{slug}` */
export function PageRoute() {
  const locale = useLocale()
  const { slug = '' } = useParams()
  const { data, error, isPending } = usePage(slug, locale)

  if (isPending) return <Loading />
  if (isNotFound(error)) return <NotFound />
  if (error) return <ErrorView />
  return <PageView page={data} />
}

/** `/{locale}/blog` – auch Fallback der Startseite (`home`). */
export function BlogRoute({ home = false }: { home?: boolean }) {
  const t = useT()
  usePageChrome({
    mode: 'side',
    alternates: localeMap((l) => (home ? `/${l}/` : `/${l}/blog`)),
    title: home ? null : t('blog'),
  })
  return (
    <div className="container narrow">
      <header className="page__header">
        <h1>{t('blog')}</h1>
      </header>
      <PagedPosts />
    </div>
  )
}

/** `/{locale}/category/{slug}` */
export function CategoryRoute() {
  const locale = useLocale()
  const t = useT()
  const { slug = '' } = useParams()
  const { data: categories, isPending } = useCategories(locale)
  const category = categories?.find((c) => c.slug === slug)

  usePageChrome({
    mode: 'side',
    alternates: localeMap((l) => `/${l}/blog`),
    title: isPending ? undefined : category?.name ?? t('notFoundTitle'),
  })

  if (isPending) return <Loading />
  if (!category) return <NotFound />
  return (
    <div className="container narrow">
      <header className="page__header">
        <p className="eyebrow">{t('category')}</p>
        <h1>{category.name}</h1>
        {category.description && <p className="lead">{category.description}</p>}
      </header>
      <PagedPosts category={category.slug} />
    </div>
  )
}

function PagedPosts({ category }: { category?: string }) {
  const locale = useLocale()
  const t = useT()
  const [params, setParams] = useSearchParams()
  const page = Math.max(0, Number(params.get('page') ?? 0) || 0)
  const { data, isPending, error } = usePosts(locale, { page, size: PAGE_SIZE, category })

  if (isPending) return <Loading />
  if (error) return <p className="muted">{t('error')}</p>

  const go = (p: number) => {
    setParams(p > 0 ? { page: String(p) } : {})
    window.scrollTo({ top: 0, behavior: 'smooth' })
  }
  return (
    <>
      <PostList posts={data.content} />
      {data.totalPages > 1 && (
        <nav className="pager">
          <button type="button" className="text-link" disabled={page === 0} onClick={() => go(page - 1)}>
            {t('newer')}
          </button>
          <span className="muted">
            {page + 1} / {data.totalPages}
          </span>
          <button type="button" className="text-link" disabled={page + 1 >= data.totalPages} onClick={() => go(page + 1)}>
            {t('older')}
          </button>
        </nav>
      )}
    </>
  )
}

/** `/{locale}/blog/{slug}` – schlichte Artikelansicht. */
export function PostRoute() {
  const locale = useLocale()
  const t = useT()
  const { slug = '' } = useParams()
  const { data: post, error, isPending } = usePost(slug, locale)
  const { data: categories } = useCategories(locale)
  const category = categories?.find((c) => c.id === post?.categoryId)

  usePageChrome({
    mode: post ? 'side' : undefined,
    alternates: Object.fromEntries((post?.availableTranslations ?? []).map((tr) => [tr.locale, `/${tr.locale}/blog/${tr.slug}`])),
    title: post?.title,
    description: post?.excerpt,
  })

  if (isPending) return <Loading />
  if (isNotFound(error)) return <NotFound />
  if (error) return <ErrorView />

  return (
    <article className="container narrow post">
      <header className="post__header">
        <p className="post-meta">
          {post.categoryName &&
            (category ? (
              <Link to={`/${locale}/category/${category.slug}`} className="chip">
                {post.categoryName}
              </Link>
            ) : (
              <span className="chip">{post.categoryName}</span>
            ))}
          <time dateTime={post.publishedAt ?? undefined}>{formatDate(post.publishedAt, locale)}</time>
          <span>
            {t('by')} {post.authorUsername}
          </span>
        </p>
        <h1>{post.title}</h1>
        {post.excerpt && <p className="lead">{post.excerpt}</p>}
      </header>
      {post.coverImage && (
        <figure className="post__cover">
          <Img media={post.coverImage} eager sizes="(min-width: 800px) 720px, 100vw" />
          {post.coverImage.caption && <figcaption>{post.coverImage.caption}</figcaption>}
        </figure>
      )}
      <Markdown>{post.content}</Markdown>
      {post.tags.length > 0 && (
        <ul className="tags">
          {post.tags.map((tag) => (
            <li key={tag}>#{tag}</li>
          ))}
        </ul>
      )}
      <p className="post__back">
        <Link to={`/${locale}/blog`} className="text-link">
          ← {t('allPosts')}
        </Link>
      </p>
    </article>
  )
}
