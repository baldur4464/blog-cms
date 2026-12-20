# Default-Theme

Mitgeliefertes Standard-Theme des CMS (ADR-023). Eine Single-Page-App, die ausschließlich
die **Public API** nutzt: Seiten aus Sektionen, Menüs, Blog und Mehrsprachigkeit
(ADR-018, ADR-020, ADR-021). Titel, Tagline, Logo und Sprachen kommen aus den
Site-Einstellungen (ADR-022, `GET /api/public/v1/site`).

Der Theme-neutrale Teil (API-Client, Links, Sprachen, Bilder, Fließtext, Packaging) liegt in
[`@blog-cms/theme-kit`](../../packages/theme-kit/README.md).

## Entwickeln

Themes und Kit sind ein npm-Workspace im Repository-Root:

```bash
npm install                 # im Repository-Root
npm run dev:theme           # http://localhost:5174 – /api und /media → CMS
```

oder direkt in `themes/default`: `npm run dev`.

Konfiguration über `.env.local` (siehe `.env.example`):

| Variable       | Bedeutung                                                         | Default                 |
|----------------|-------------------------------------------------------------------|-------------------------|
| `CMS_URL`      | CMS, an das der Dev-Server `/api` und `/media` weiterleitet       | `http://localhost:8080` |
| `VITE_API_URL` | Nur für eigenes Hosting (headless): Origin der API; leer = gleiche Origin | *(leer)*        |

## Paket bauen

```bash
npm run package             # → release/default-<version>.zip
```

`blog-cms-theme package` (aus dem Theme-Kit) prüft `theme.json`, baut mit dem Basispfad
`/themes/default/` und packt das ZIP nach ADR-023 Kapitel 4:

```text
default-1.0.0.zip
├── theme.json        Manifest: id, Version, Menüpositionen, Sektionstypen, Routen
├── screenshot.png    Vorschau im Admin (1200×900)
└── dist/             gebaute App
```

Das ZIP wird im Admin unter *Darstellung → Themes* hochgeladen.

## Routing (ADR-020 Kapitel 10)

```text
/                          → Weiterleitung auf /{Browsersprache}/ (sofern vom CMS angeboten)
/{locale}/                 → Startseite (ohne Startseite: Blog-Übersicht)
/{locale}/{pageSlug}       → Seite aus Sektionen
/{locale}/blog             → Blog-Übersicht (paginiert)
/{locale}/blog/{postSlug}  → Beitrag
/{locale}/category/{slug}  → Kategorie-Archiv
```

Dasselbe Schema steht als `routes` in `theme.json` (Grundlage für Sitemap & SEO, ADR-024).

## Layout

* **Seite mit Hero-Sektion** → Menü als Leiste ganz oben. Ist der Hero die erste
  Sektion, liegt die Leiste transparent darüber und wird beim Scrollen deckend.
* **Alles andere** (Seiten ohne Hero, Blog, Beiträge) → Menü weicht nach links aus;
  dort steht auch die Tagline.
* Der Wechsel ist animiert: Die Navigation morpht zwischen Leiste und Spalte, die
  Einträge blenden gestaffelt neu ein. Unter 860 px gibt es immer eine Leiste mit
  ausklappbarem Menü.
* Ist ein Logo hinterlegt, ersetzt es den Titel in der Navigation.

Menüpositionen laut Manifest: `header` (Navigation) und `footer`. Der Sprachumschalter
springt auf die passende Übersetzung (`availableTranslations`) bzw. auf die Startseite.

## Aufbau

```text
theme.json    Manifest (ADR-023 Kapitel 4)
index.html    enthält <!--blog-cms:head--> für Titel/Meta-Tags vom CMS (ADR-024)
src/
  layout/     Rahmen, Navigation, Footer, chrome.ts (Routen melden Menümodus/Titel)
  sections/   Darstellung der Sektionstypen (hero, text, image_text, features, cta, gallery, post_list)
  routes/     Startseite, Seite, Blog, Beitrag, Kategorie
  components/ Beitragsliste, Status (Laden/Fehler/404), Hell/Dunkel-Umschalter
  i18n.ts     feste UI-Texte des Themes
  styles.css  gesamtes Styling (CSS-Variablen, Dark Mode)
```

Neue Sektionstypen: Typ im Theme-Kit (`api/types.ts`) ergänzen, in `sections/Sections.tsx`
rendern und in `theme.json` unter `sectionTypes` eintragen. Unbekannte Typen werden ignoriert.
