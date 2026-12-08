import StarterKit from '@tiptap/starter-kit';
import Heading from '@tiptap/extension-heading';
import Image from '@tiptap/extension-image';
import { TableKit } from '@tiptap/extension-table';
import { Markdown } from '@tiptap/markdown';

export const HEADING_LEVELS = [2, 3, 4] as const;

/**
 * H1 ist dem Titel vorbehalten (ADR-019). Bestehende H1/H5/H6 aus dem Markdown
 * werden beim Einlesen auf den nächsten erlaubten Level gezogen statt
 * stillschweigend zum Absatz zu werden.
 */
const ClampedHeading = Heading.extend({
  parseMarkdown(token, helpers) {
    const depth = (token as { depth?: number }).depth ?? 2;
    const level = Math.min(Math.max(depth, HEADING_LEVELS[0]), HEADING_LEVELS[HEADING_LEVELS.length - 1]);
    return helpers.createNode('heading', { level }, helpers.parseInline(token.tokens ?? []));
  },
}).configure({ levels: [...HEADING_LEVELS] });

/**
 * Editor-Schema nach ADR-019 Kapitel 3: nur Formatierungen, die sich verlustfrei
 * in Markdown (CommonMark + GFM) abbilden lassen.
 */
export function markdownExtensions() {
  return [
    StarterKit.configure({
      heading: false,
      // Kein Markdown-Äquivalent
      underline: false,
      link: {
        openOnClick: false,
        autolink: true,
        defaultProtocol: 'https',
        HTMLAttributes: { rel: null, target: null },
      },
    }),
    ClampedHeading,
    Image.configure({ inline: false, allowBase64: false }),
    TableKit.configure({ table: { resizable: false } }),
    Markdown,
  ];
}
