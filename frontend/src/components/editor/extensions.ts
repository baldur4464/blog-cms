import StarterKit from '@tiptap/starter-kit';
import Heading from '@tiptap/extension-heading';
import Image from '@tiptap/extension-image';
import Link from '@tiptap/extension-link';
import { Table, TableCell, TableHeader, TableRow } from '@tiptap/extension-table';
import {
  Alignable,
  BUTTONS,
  Callout,
  dataAttribute,
  Highlight,
  IMAGE_WIDTHS,
  readValue,
  Subscript,
  Superscript,
  TextColorMark,
} from './formatting';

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

/** Nur Ziel und Button-Stil gehören zum Vokabular; target und rel setzt das Theme. */
const PlainLink = Link.extend({
  addAttributes: () => ({
    href: { default: null, parseHTML: (element: HTMLElement) => element.getAttribute('href') },
    button: dataAttribute('button', 'data-button', BUTTONS),
  }),
}).configure({
  openOnClick: false,
  autolink: true,
  defaultProtocol: 'https',
  HTMLAttributes: { rel: null, target: null },
});

const imageOf = (element: HTMLElement) => (element.matches('img') ? element : element.querySelector('img'));

/**
 * Bild mit optionaler Breite und Unterschrift. Nur dann wird es als {@code <figure>}
 * gespeichert, sonst als einfaches {@code <img>}.
 */
const Figure = Image.extend({
  addAttributes: () => ({
    src: { default: null, parseHTML: (element: HTMLElement) => imageOf(element)?.getAttribute('src') },
    alt: { default: null, parseHTML: (element: HTMLElement) => imageOf(element)?.getAttribute('alt') },
    width: { default: null, parseHTML: (element: HTMLElement) => readValue(element, 'data-width', IMAGE_WIDTHS) },
    caption: {
      default: null,
      parseHTML: (element: HTMLElement) =>
        element.querySelector('figcaption')?.textContent?.replace(/\s+/g, ' ').trim() || null,
    },
  }),
  parseHTML: () => [
    {
      tag: 'figure',
      getAttrs: (element) => (element.querySelectorAll('img[src]:not([src^="data:"])').length === 1 ? null : false),
    },
    { tag: 'img[src]:not([src^="data:"])' },
  ],
  renderHTML({ node }) {
    const { src, alt, width, caption } = node.attrs;
    const img = ['img', { src, alt }] as const;
    if (!width && !caption) return img;
    return caption
      ? ['figure', { 'data-width': width }, img, ['figcaption', {}, caption]]
      : ['figure', { 'data-width': width }, img];
  },
}).configure({ inline: false, allowBase64: false });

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
      link: false,
    }),
    PlainLink,
    ClampedHeading,
    Figure,
    Alignable,
    TextColorMark,
    Highlight,
    Superscript,
    Subscript,
    Callout,
    PlainTable,
    TableRow,
    TableHeader.extend({ addAttributes: spanAttributes }),
    TableCell.extend({ addAttributes: spanAttributes }),
  ];
}
