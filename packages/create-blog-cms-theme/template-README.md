# {{name}}

Theme für [blog-cms](https://github.com/baldur4464/blog-cms), erzeugt mit
`npm create blog-cms-theme`. Grundlage ist das Default-Theme des CMS.

## Entwickeln

```bash
npm install
cp .env.example .env.local   # CMS_URL anpassen, falls das CMS nicht auf localhost:8080 läuft
npm run dev                  # http://localhost:5174
```

Der Dev-Server leitet `/api` und `/media` an das CMS weiter. Inhalte, Menüs und Sprachen
kommen von dort.

## Paket bauen

```bash
npm run package              # → release/{{id}}-<version>.zip
```

Das ZIP im Admin unter **Darstellung → Themes** hochladen. Für ein Update die `version` in
`theme.json` erhöhen.

## Aufbau

```text
theme.json      Manifest: id, Version, Menüpositionen, Sektionstypen, Routen
screenshot.png  Vorschau im Admin (1200×900) – durch ein eigenes Bild ersetzen
index.html      enthält <!--blog-cms:head--> für Titel und Meta-Tags vom CMS
src/
  layout/       Rahmen, Navigation, Footer
  sections/     Darstellung der Sektionstypen
  routes/       Startseite, Seite, Blog, Beitrag, Kategorie
  styles.css    gesamtes Styling, auch für den Fließtext (.prose)
```

Ausführliche Anleitung: [docs/themes.md](https://github.com/baldur4464/blog-cms/blob/main/docs/themes.md)
