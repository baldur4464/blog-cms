# create-blog-cms-theme

Legt ein neues Theme für [blog-cms](https://github.com/baldur4464/blog-cms) an. Grundlage ist
das Default-Theme; es nutzt [`blog-cms-theme-kit`](https://www.npmjs.com/package/blog-cms-theme-kit).

```bash
npm create blog-cms-theme@latest mein-theme
cd mein-theme
npm install
npm run dev
```

Der Verzeichnisname ist die Theme-ID (2–50 Zeichen aus a–z, 0–9 und Bindestrich). Den
Anzeigenamen setzt `--name`:

```bash
npm create blog-cms-theme@latest mein-theme -- --name "Mein Theme"
```

Anleitung: [docs/themes.md](https://github.com/baldur4464/blog-cms/blob/main/docs/themes.md)

## Entwicklung

Die Vorlage entsteht beim Packen aus `themes/default` (`scripts/copy-template.mjs`).
`npm run test:create` im Repository-Root packt Kit und Generator und baut damit ein Theme
außerhalb des Repositorys.
