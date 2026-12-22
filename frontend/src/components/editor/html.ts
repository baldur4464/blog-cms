import type { Editor } from '@tiptap/react';

/**
 * HTML des Editors zum Speichern: leer, wenn nichts eingegeben wurde, und ohne die leeren
 * Absätze am Ende, die Tiptap als Cursorposition anhängt.
 */
export function editorHtml(editor: Pick<Editor, 'isEmpty' | 'getHTML'>): string {
  return editor.isEmpty ? '' : editor.getHTML().replace(/(<p><\/p>)+$/, '');
}

/**
 * Zeilenumbrüche für die Quelltext-Ansicht. Nur zwischen Blöcken; Editor und Server ignorieren
 * sie dort. In {@code <pre>} steht Text maskiert, dort kommen diese Tags nicht vor.
 */
export function formatHtml(html: string): string {
  return html
    .replace(/<\/(?:p|h[2-4]|ul|ol|li|blockquote|pre|table|thead|tbody|tr|th|td|div|figure)>|<hr>/g, '$&\n')
    .replace(/<(?:ul|ol(?: start="\d+")?|blockquote|table|thead|tbody|tr|div [^>]*)>/g, '$&\n')
    .replace(/\n{2,}(?=<)/g, '\n')
    .trimEnd();
}
