import StarterKit from '@tiptap/starter-kit';
import Heading from '@tiptap/extension-heading';
import Image from '@tiptap/extension-image';
import Link from '@tiptap/extension-link';
import { Table, TableCell, TableHeader, TableRow } from '@tiptap/extension-table';

export const HEADING_LEVELS = [2, 3, 4] as const;

/**
 * H1 ist dem Titel vorbehalten (ADR-027). H1/H5/H6 aus eingefügtem HTML werden auf den
 * nächsten erlaubten Level gezogen statt stillschweigend zum Absatz zu werden.
 */
const ClampedHeading = Heading.extend({
  parseHTML() {
    return [1, 2, 3, 4, 5, 6].map((level) => ({
      tag: `h${level}`,
      attrs: { level: Math.min(Math.max(level, HEADING_LEVELS[0]), HEADING_LEVELS[HEADING_LEVELS.length - 1]) },
    }));
  },
}).configure({ levels: [...HEADING_LEVELS] });

/** Nur das Ziel gehört zum Vokabular; target und rel setzt das Theme. */
const PlainLink = Link.extend({
  addAttributes: () => ({
    href: { default: null, parseHTML: (element: HTMLElement) => element.getAttribute('href') },
  }),
}).configure({
  openOnClick: false,
  autolink: true,
  defaultProtocol: 'https',
  HTMLAttributes: { rel: null, target: null },
});

/** Tabellen ohne die Spaltenbreiten und Inline-Styles von Tiptap. */
const PlainTable = Table.extend({
  renderHTML: () => ['table', ['tbody', 0]],
}).configure({ resizable: false });

/** Von den Zell-Attributen gehören nur colspan und rowspan zum Vokabular. */
const spanAttributes = () => ({ colspan: { default: 1 }, rowspan: { default: 1 } });

/**
 * Editor-Schema: genau das Vokabular aus ADR-027 Kapitel 3. Der Server bereinigt nach derselben
 * Liste ({@code HtmlContentSanitizer}); {@code extensions.test.ts} prüft beide gegen dieselben
 * Beispiele.
 */
export function editorExtensions() {
  return [
    StarterKit.configure({
      heading: false,
      underline: false,
      link: false,
    }),
    PlainLink,
    ClampedHeading,
    Image.configure({ inline: false, allowBase64: false }),
    PlainTable,
    TableRow,
    TableHeader.extend({ addAttributes: spanAttributes }),
    TableCell.extend({ addAttributes: spanAttributes }),
  ];
}
