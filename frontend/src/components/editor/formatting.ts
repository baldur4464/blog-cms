import { Extension, Mark, Node, type CommandProps } from '@tiptap/core';
import { NodeRange } from '@tiptap/pm/model';
import { liftTarget } from '@tiptap/pm/transform';

/**
 * Gestaltung aus ADR-027 Kapitel 3, Stufe 2. Gespeichert wird die Bedeutung („Akzentfarbe“),
 * das Aussehen bestimmt das Theme. Unbekannte Werte entfallen, wie im Backend.
 */
export const ALIGNMENTS = ['center', 'right'] as const;
export const TEXT_COLORS = ['accent', 'muted'] as const;
export const IMAGE_WIDTHS = ['wide', 'full'] as const;
export const CALLOUTS = ['info', 'success', 'warning'] as const;
export const BUTTONS = ['primary', 'secondary'] as const;

export type Alignment = (typeof ALIGNMENTS)[number];
export type TextColor = (typeof TEXT_COLORS)[number];
export type ImageWidth = (typeof IMAGE_WIDTHS)[number];
export type CalloutKind = (typeof CALLOUTS)[number];
export type ButtonStyle = (typeof BUTTONS)[number];

declare module '@tiptap/core' {
  interface Commands<ReturnType> {
    formatting: {
      /** {@code null} = linksbündig. */
      setAlignment: (align: Alignment | null) => ReturnType;
      /** {@code null} = Standardfarbe. */
      setTextColor: (color: TextColor | null) => ReturnType;
      /** Setzt oder wechselt die Hinweisbox um die Auswahl; {@code null} entfernt sie. */
      setCallout: (kind: CalloutKind | null) => ReturnType;
    };
  }
}

/** Wert des Attributs, sofern er zum Vokabular gehört. */
export function readValue(element: HTMLElement, attribute: string, allowed: readonly string[]): string | null {
  const value = element.getAttribute(attribute);
  return value && allowed.includes(value) ? value : null;
}

/** Tiptap-Attribut, das unverändert als data-Attribut gespeichert wird. */
export function dataAttribute(name: string, attribute: string, allowed: readonly string[]) {
  return {
    default: null,
    parseHTML: (element: HTMLElement) => readValue(element, attribute, allowed),
    renderHTML: (attributes: Record<string, unknown>) => (attributes[name] ? { [attribute]: attributes[name] } : {}),
  };
}

export const Alignable = Extension.create({
  name: 'alignment',
  addGlobalAttributes() {
    return [{ types: ['paragraph', 'heading'], attributes: { align: dataAttribute('align', 'data-align', ALIGNMENTS) } }];
  },
  addCommands() {
    return {
      setAlignment:
        (align) =>
        ({ commands }: CommandProps) =>
          // Beide Typen, weil die Auswahl Absätze und Überschriften enthalten kann
          [commands.updateAttributes('paragraph', { align }), commands.updateAttributes('heading', { align })].some(Boolean),
    };
  },
});

export const TextColorMark = Mark.create({
  name: 'textColor',
  addAttributes: () => ({ color: dataAttribute('color', 'data-color', TEXT_COLORS) }),
  parseHTML: () => [
    { tag: 'span[data-color]', getAttrs: (element) => (readValue(element, 'data-color', TEXT_COLORS) ? null : false) },
  ],
  renderHTML: ({ HTMLAttributes }) => ['span', HTMLAttributes, 0],
  addCommands() {
    return {
      setTextColor:
        (color) =>
        ({ commands }: CommandProps) =>
          color ? commands.setMark(this.name, { color }) : commands.unsetMark(this.name),
    };
  },
});

export const Highlight = Mark.create({
  name: 'highlight',
  parseHTML: () => [{ tag: 'mark' }],
  renderHTML: () => ['mark', 0],
});

export const Superscript = Mark.create({
  name: 'superscript',
  excludes: 'superscript subscript',
  parseHTML: () => [{ tag: 'sup' }],
  renderHTML: () => ['sup', 0],
});

export const Subscript = Mark.create({
  name: 'subscript',
  excludes: 'superscript subscript',
  parseHTML: () => [{ tag: 'sub' }],
  renderHTML: () => ['sub', 0],
});

export const Callout = Node.create({
  name: 'callout',
  group: 'block',
  content: 'block+',
  defining: true,
  addAttributes: () => ({ kind: dataAttribute('kind', 'data-callout', CALLOUTS) }),
  parseHTML: () => [
    { tag: 'div[data-callout]', getAttrs: (element) => (readValue(element, 'data-callout', CALLOUTS) ? null : false) },
  ],
  renderHTML: ({ HTMLAttributes }) => ['div', HTMLAttributes, 0],
  addCommands() {
    return {
      setCallout:
        (kind) =>
        ({ commands, editor, state, tr, dispatch }: CommandProps) => {
          const active = editor.isActive(this.name);
          if (kind) {
            return active ? commands.updateAttributes(this.name, { kind }) : commands.wrapIn(this.name, { kind });
          }
          // Nur die Box auflösen; der Standardbefehl „lift“ würde darin zuerst Listen auflösen
          const { $from } = state.selection;
          for (let depth = $from.depth; depth > 0; depth--) {
            if ($from.node(depth).type.name !== this.name) continue;
            const range = new NodeRange(tr.doc.resolve($from.start(depth)), tr.doc.resolve($from.end(depth)), depth);
            const target = liftTarget(range);
            if (target === null) return false;
            if (dispatch) tr.lift(range, target);
            return true;
          }
          return false;
        },
    };
  },
});
