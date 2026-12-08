import { Link } from 'react-router-dom'
import { mediaUrl } from '../api/client'
import { usePosts } from '../api/queries'
import type {
  Cta,
  CtaSection,
  FeaturesSection,
  GallerySection,
  HeroSection,
  ImageTextSection,
  PostListSection,
  Section,
  TextSection,
} from '../api/types'
import { Img } from '../components/Img'
import { Markdown } from '../components/Markdown'
import { PostList } from '../components/PostList'
import { SmartLink } from '../components/SmartLink'
import { useLocale, useT } from '../i18n'

/** Rendert die Sektionen einer Seite (ADR-020 Kapitel 4). Unbekannte Typen werden ignoriert. */
export function Sections({ sections }: { sections: Section[] }) {
  return (
    <>
      {sections.map((section, index) => (
        <section
          key={section.id}
          id={section.anchor ?? undefined}
          className={`section section--${section.type.replace('_', '-')}`}
          style={{ '--i': index } as React.CSSProperties}
        >
          <SectionBody section={section} first={index === 0} />
        </section>
      ))}
    </>
  )
}

function SectionBody({ section, first }: { section: Section; first: boolean }) {
  switch (section.type) {
    case 'hero':
      return <Hero section={section} first={first} />
    case 'text':
      return <Text section={section} />
    case 'image_text':
      return <ImageText section={section} />
    case 'features':
      return <Features section={section} />
    case 'cta':
      return <CallToAction section={section} />
    case 'gallery':
      return <Gallery section={section} />
    case 'post_list':
      return <LatestPosts section={section} />
    default:
      return null
  }
}

function Button({ cta, variant = 'primary' }: { cta: Cta | null | undefined; variant?: 'primary' | 'light' }) {
  if (!cta?.link) return null
  return (
    <SmartLink link={cta.link} className={`button button--${variant}`}>
      {cta.label}
      <span className="button__arrow" aria-hidden="true">→</span>
    </SmartLink>
  )
}

function SectionTitle({ children }: { children: string | null | undefined }) {
  return children ? <h2 className="section__title">{children}</h2> : null
}

// ── Typen ───────────────────────────────────────────────────────────────────

function Hero({ section, first }: { section: HeroSection; first: boolean }) {
  const { title, subtitle, image, cta } = section.data
  return (
    <div className={`hero ${image ? 'hero--image' : ''}`}>
      <div className="hero__blobs" aria-hidden="true">
        <span />
        <span />
        <span />
      </div>
      {image && (
        <div className="hero__media">
          <Img media={image} eager={first} />
        </div>
      )}
      <div className="hero__content container">
        {first ? <h1 className="hero__title">{title}</h1> : <h2 className="hero__title">{title}</h2>}
        {subtitle && <p className="hero__subtitle">{subtitle}</p>}
        <Button cta={cta} />
      </div>
    </div>
  )
}

function Text({ section }: { section: TextSection }) {
  return (
    <div className="container narrow">
      <SectionTitle>{section.data.title}</SectionTitle>
      <Markdown>{section.data.markdown}</Markdown>
    </div>
  )
}

function ImageText({ section }: { section: ImageTextSection }) {
  const { title, markdown, image, imagePosition } = section.data
  return (
    <div className={`container split ${imagePosition === 'RIGHT' ? 'split--reverse' : ''}`}>
      <div className="split__media">
        <Img media={image} sizes="(min-width: 900px) 50vw, 100vw" />
      </div>
      <div className="split__text">
        <SectionTitle>{title}</SectionTitle>
        <Markdown>{markdown}</Markdown>
      </div>
    </div>
  )
}

function Features({ section }: { section: FeaturesSection }) {
  return (
    <div className="container">
      <SectionTitle>{section.data.title}</SectionTitle>
      <div className="features">
        {section.data.items.map((item, i) => (
          <article key={i} className="feature">
            {item.image ? (
              <Img media={item.image} className="feature__image" sizes="(min-width: 900px) 33vw, 100vw" />
            ) : (
              <span className="feature__num" aria-hidden="true">
                {String(i + 1).padStart(2, '0')}
              </span>
            )}
            <h3 className="feature__title">{item.title}</h3>
            <Markdown className="prose--small">{item.markdown}</Markdown>
          </article>
        ))}
      </div>
    </div>
  )
}

function CallToAction({ section }: { section: CtaSection }) {
  const { title, markdown, button } = section.data
  return (
    <div className="container">
      <div className="cta-box">
        <h2 className="cta-box__title">{title}</h2>
        <Markdown className="prose--invert">{markdown}</Markdown>
        <Button cta={button} variant="light" />
      </div>
    </div>
  )
}

function Gallery({ section }: { section: GallerySection }) {
  return (
    <div className="container">
      <SectionTitle>{section.data.title}</SectionTitle>
      <div className="gallery">
        {section.data.images.map((image) => (
          <a key={image.id} href={mediaUrl(image.url)} target="_blank" rel="noopener noreferrer" className="gallery__item">
            <Img media={image} sizes="(min-width: 900px) 25vw, 50vw" />
          </a>
        ))}
      </div>
    </div>
  )
}

function LatestPosts({ section }: { section: PostListSection }) {
  const locale = useLocale()
  const t = useT()
  const { title, limit, category } = section.data
  const { data } = usePosts(locale, { size: limit, category: category?.slug })

  return (
    <div className="container narrow">
      <SectionTitle>{title}</SectionTitle>
      {data && <PostList posts={data.content} />}
      <p>
        <Link to={category ? `/${locale}/category/${category.slug}` : `/${locale}/blog`} className="text-link">
          {t('allPosts')} →
        </Link>
      </p>
    </div>
  )
}
