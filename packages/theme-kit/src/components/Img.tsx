import { mediaUrl } from '../api/client.js'
import type { Media } from '../api/types.js'

interface Props {
  media: Media | null | undefined
  /** `sizes`-Attribut, z. B. `(min-width: 900px) 50vw, 100vw`. */
  sizes?: string
  className?: string
  eager?: boolean
  /** Überschreibt den Alternativtext aus der Mediathek, z. B. Site-Titel beim Logo. */
  alt?: string
}

/** Responsives Bild aus den Varianten der Medienbibliothek (ADR-021). */
export function Img({ media, sizes = '100vw', className, eager, alt }: Props) {
  if (!media || !media.mimeType.startsWith('image/')) return null

  const candidates = Object.values(media.variants ?? {}).map((v) => `${mediaUrl(v.url)} ${v.width}w`)
  if (media.width) candidates.push(`${mediaUrl(media.url)} ${media.width}w`)

  return (
    <img
      src={mediaUrl(media.url)}
      srcSet={candidates.length > 1 ? candidates.join(', ') : undefined}
      sizes={candidates.length > 1 ? sizes : undefined}
      width={media.width ?? undefined}
      height={media.height ?? undefined}
      alt={alt ?? media.alt ?? ''}
      loading={eager ? 'eager' : 'lazy'}
      decoding="async"
      className={className}
    />
  )
}
