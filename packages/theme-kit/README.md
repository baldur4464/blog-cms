# blog-cms-theme-kit

SDK für **Themes** und eigene **Headless-Frontends** des blog-cms (ADR-023 Kapitel 11).
Es nutzt ausschließlich die Public API und ist auf React, React Router und TanStack Query
ausgelegt.

| Bereich     | Inhalt                                                                             |
|-------------|------------------------------------------------------------------------------------|
| API         | Typen & Client (`api`), Query-Hooks (`useSite`, `usePage`, `usePosts`, `useMenu`, …) |
| Website     | `useSite(locale?)` – Titel, Tagline, Logo, Sprachen (ADR-022)                      |
| Links       | `linkHref`, `<SmartLink>` – Link-Ziele aus dem CMS → URL-Schema (ADR-020 Kap. 10)   |
| Sprachen    | `useLocale`, `isSupportedLocale`, `detectLocale`, `localeMap`, `formatDate`         |
| Medien      | `<Img>` mit `srcset` aus den Varianten (ADR-021), `mediaUrl`                        |
| Fließtext   | `<RichText>` – HTML aus dem CMS mit Router-Links und Medien-URLs (ADR-027)          |
| SEO         | `useSeoHead(path)`, `applySeoHead` – Titel, Canonical, hreflang, Open Graph (ADR-024) |
| Packaging   | CLI `blog-cms-theme package` – Theme-ZIP nach ADR-023 Kapitel 4                     |

## Installation

Neues Theme aus der Vorlage (empfohlen):

```bash
npm create blog-cms-theme@latest mein-theme
```

Oder in ein bestehendes Projekt:

```bash
npm install blog-cms-theme-kit react react-dom react-router-dom @tanstack/react-query
npm install -D vite
```

## Verwendung

```tsx
import { Img, SmartLink, useLocale, useMenu, useSite } from 'blog-cms-theme-kit'

function Header() {
  const locale = useLocale()
  const { data: site } = useSite(locale)
  const { data: menu } = useMenu('header', locale)
  return (
    <header>
      {site?.logo ? <Img media={site.logo} alt={site.title} /> : site?.title}
      {menu?.items.map((item) => (
        <SmartLink key={item.id} link={item.target}>{item.label}</SmartLink>
      ))}
    </header>
  )
}
```

Die Hooks erwarten einen `QueryClientProvider` und einen React Router mit `/:locale/…`.

### Fließtext

Beiträge (`content`) und Sektionsfelder (`html`) enthalten HTML mit festem Vokabular ohne
Klassen und Inline-Styles. Das Theme gestaltet es unterhalb von `.prose`:

```tsx
<RichText>{post.content}</RichText>
```

```text
p br h2 h3 h4 strong em s u sup sub mark code  pre > code.language-*  a
ul ol li  blockquote hr img  figure > img + figcaption  table thead tbody tr th td
```

Gestaltung steht in `data-`Attributen. Das Theme bestimmt das Aussehen; ohne eigenes CSS
bleibt der Inhalt lesbar:

| Selektor | Werte |
|----------|-------|
| `[data-align]` (an `p`, `h2`–`h4`) | `center`, `right` |
| `span[data-color]` | `accent`, `muted` |
| `figure[data-width]` | `wide`, `full`; ohne Attribut Textbreite |
| `div[data-callout]` | `info`, `success`, `warning` |
| `a[data-button]` | `primary`, `secondary` |

Listenpunkte und Tabellenzellen enthalten in der Regel Absätze (`li > p`, `td > p`).
Das Vokabular gehört zum Theme-Vertrag und steht in ADR-027 Kapitel 3.

### Metadaten im `<head>`

Einmal im Layout aufrufen; Titel und Beschreibung setzt das Theme dann nicht mehr selbst:

```tsx
const { pathname, search } = useLocation()
const seo = useSeoHead(pathname + search)   // seo?.status === 404 → eigene Fehlerseite möglich
```

Beim ersten Aufruf nutzt der Hook den vom CMS eingebetteten `SeoHead` und braucht keinen
Request. Danach fragt er bei jeder Navigation `GET /api/public/v1/seo?path=…` ab. Verwaltete
Tags tragen `data-seo`; eigene Tags ohne dieses Attribut bleiben unberührt.

### Eigenes Hosting (headless)

Vom CMS gehostete Themes sprechen die API auf derselben Origin an. Läuft das Frontend
woanders, einmal beim Start konfigurieren:

```ts
import { configure } from 'blog-cms-theme-kit'
configure({ apiUrl: 'https://cms.example.com' })
```

## Theme-Paket bauen

Im Theme-Verzeichnis (mit `theme.json`):

```bash
blog-cms-theme package [--skip-build] [--out <dir>]
```

1. prüft `theme.json` (id, SemVer, `requires.api`, Menüpositionen, Sektionstypen, Routen),
2. baut mit `vite build --base /themes/{id}/`,
3. prüft Dateitypen, Anzahl (≤ 2.000) und Größe (≤ 20 MB) wie der Upload im CMS,
4. schreibt `release/{id}-{version}.zip` mit `theme.json`, `screenshot.png` und `dist/`.

Warnungen gibt es bei fehlendem `screenshot.png`, fehlender Marke `<!--blog-cms:head-->`
und eigenem `<title>` in `index.html`.

## Versionen

Das Kit hat eine eigene Version (ADR-025). Kit 0.3 passt zu blog-cms ab 0.3 (HTML-Inhalte,
ADR-027). Im Repository nutzt das Default-Theme die Quellen direkt (Bedingung `source` in
`exports`); das npm-Paket enthält gebautes JavaScript mit Typen.
