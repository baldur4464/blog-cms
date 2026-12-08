# demo-frontend

Schlichtes Beispiel-Frontend (Theme), das ausschließlich die **Public API** des CMS nutzt.
Es zeigt, wie Seiten aus Sektionen, Menüs, Blog und Mehrsprachigkeit (ADR-018, ADR-020,
ADR-021) in einer echten Website zusammenspielen.

## Starten

```bash
cd demo-frontend
npm install
npm run dev        # http://localhost:5174 – /api und /media werden an :8080 weitergeleitet
```

Konfiguration über `.env.local` (siehe `.env.example`):

| Variable              | Bedeutung                                           | Default  |
|-----------------------|-----------------------------------------------------|----------|
| `VITE_API_URL`        | Backend-Origin; leer = gleiche Origin               | *(leer)* |
| `VITE_SITE_TITLE`     | Name in Kopfzeile und Fenstertitel                  | `Demo`   |
| `VITE_LOCALES`        | Sprachen, passend zu `app.i18n.supported-locales`    | `de,en`  |
| `VITE_DEFAULT_LOCALE` | Fallback, wenn der Browser keine passende Sprache hat | `de`     |

## Routing (ADR-020 Kapitel 10)

```text
/                          → Weiterleitung auf /{Browsersprache}/
/{locale}/                 → Startseite (ohne Startseite: Blog-Übersicht)
/{locale}/{pageSlug}       → Seite aus Sektionen
/{locale}/blog             → Blog-Übersicht (paginiert)
/{locale}/blog/{postSlug}  → Beitrag
/{locale}/category/{slug}  → Kategorie-Archiv
```

## Layout

* **Seite mit Hero-Sektion** → Menü als Leiste ganz oben. Ist der Hero die erste
  Sektion, liegt die Leiste transparent darüber und wird beim Scrollen deckend.
* **Alles andere** (Seiten ohne Hero, Blog, Beiträge) → Menü weicht nach links aus.
* Der Wechsel ist animiert: Die Navigation morpht zwischen Leiste und Spalte, die
  Einträge blenden gestaffelt neu ein. Unter 860 px gibt es immer eine Leiste mit
  ausklappbarem Menü.

Der Header nutzt das Menü `header`, der Footer `footer`. Der Sprachumschalter springt
auf die passende Übersetzung (`availableTranslations`) bzw. auf die Startseite.

## Aufbau

```text
src/
  api/        Typen, fetch-Client, TanStack-Query-Hooks
  layout/     Rahmen, Navigation, Footer, chrome.ts (Routen melden Menümodus/Titel)
  sections/   Darstellung der Sektionstypen (hero, text, image_text, features, cta, gallery, post_list)
  routes/     Startseite, Seite, Blog, Beitrag, Kategorie
  components/ Markdown, responsive Bilder (Varianten), Links auf CMS-Ziele
  styles.css  gesamtes Styling (CSS-Variablen, Dark Mode)
```

Neue Sektionstypen: Typ in `api/types.ts` ergänzen und in `sections/Sections.tsx` rendern.
Unbekannte Typen werden ignoriert.
