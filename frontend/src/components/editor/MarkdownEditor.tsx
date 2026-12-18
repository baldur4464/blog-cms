import { useEffect, useLayoutEffect, useMemo, useRef, useState } from 'react';
import { useTranslation } from 'react-i18next';
import { EditorContent, useEditor } from '@tiptap/react';
import type { EditorView } from '@tiptap/pm/view';
import { TextSelection } from '@tiptap/pm/state';
import { isImage, mediaApi, type MediaResponse } from '../../api/media';
import { useToast } from '../useToast';
import { markdownExtensions } from './extensions';
import EditorToolbar from './EditorToolbar';
import MediaLibraryDialog from '../../media/MediaLibraryDialog';

export type EditorMode = 'wysiwyg' | 'markdown';

interface Props {
  /** Markdown-Quelltext – das einzige Speicherformat (ADR-003, ADR-019). */
  value: string;
  onChange: (markdown: string) => void;
  /** Kompakte Variante, z. B. für Sektionsfelder. */
  compact?: boolean;
  maxLength?: number;
  /** id des sichtbaren Labels; benennt Editor und Quelltext-Ansicht für Screenreader. */
  labelledBy?: string;
}

/**
 * WYSIWYG-Editor auf Basis von Tiptap, der Markdown liest und schreibt (ADR-019).
 * Umschaltbar auf die Markdown-Quelltext-Ansicht.
 */
export default function MarkdownEditor({ value, onChange, compact = false, maxLength, labelledBy }: Props) {
  const { t } = useTranslation();
  const { showToast } = useToast();
  const [mode, setMode] = useState<EditorMode>('wysiwyg');
  const [picker, setPicker] = useState<{ initial?: MediaResponse } | null>(null);
  const [uploading, setUploading] = useState(false);

  // Zuletzt vom Editor erzeugtes Markdown – erkennt, ob `value` von außen kam
  const lastMarkdown = useRef(value);
  const onChangeRef = useRef(onChange);

  // Upload per Drag & Drop / Einfügen: danach Picker mit vorausgewähltem Medium (Alt-Text abfragen).
  // Die Tiptap-Handler werden einmalig registriert und greifen daher über Refs auf den aktuellen Stand zu.
  const uploadAndPick = useRef<(file: File) => void>(() => {});
  useLayoutEffect(() => {
    onChangeRef.current = onChange;
    uploadAndPick.current = (file: File) => {
      setUploading(true);
      mediaApi
        .upload(file)
        .then((media) => setPicker({ initial: media }))
        .catch(() => showToast(t('media.uploadHint'), 'error'))
        .finally(() => setUploading(false));
    };
  });

  const extensions = useMemo(() => markdownExtensions(), []);

  const editor = useEditor({
    extensions,
    content: value,
    contentType: 'markdown',
    editorProps: {
      attributes: {
        class: `prose ${compact ? 'prose-sm min-h-32' : 'min-h-96'} max-w-none px-4 py-3 focus:outline-none`,
        role: 'textbox',
        'aria-multiline': 'true',
        ...(labelledBy ? { 'aria-labelledby': labelledBy } : {}),
      },
      handlePaste: (_view, event) => handleFiles(event.clipboardData?.files),
      handleDrop: (view, event, _slice, moved) => {
        if (moved) return false;
        const files = event.dataTransfer?.files;
        if (!files?.length) return false;
        placeCursorAt(view, event);
        return handleFiles(files);
      },
    },
    onUpdate: ({ editor }) => {
      const markdown = editor.getMarkdown();
      lastMarkdown.current = markdown;
      onChangeRef.current(markdown);
    },
  });

  function handleFiles(files: FileList | undefined | null): boolean {
    const file = files?.[0];
    if (!file || !(file.type.startsWith('image/') || file.type === 'application/pdf')) return false;
    uploadAndPick.current(file);
    return true;
  }

  // Externe Änderungen (Laden des Beitrags, Rückkehr aus der Quelltext-Ansicht) übernehmen
  useEffect(() => {
    if (!editor || mode !== 'wysiwyg' || value === lastMarkdown.current) return;
    lastMarkdown.current = value;
    editor.commands.setContent(value, { contentType: 'markdown', emitUpdate: false });
  }, [editor, value, mode]);

  const insertMedia = (media: MediaResponse, text: string) => {
    setPicker(null);
    if (!editor) return;
    if (isImage(media)) {
      editor
        .chain()
        .focus()
        .setImage({ src: media.url, alt: text })
        // Danach ist das Bild ausgewählt – ein weiteres Einfügen würde es ersetzen.
        // Cursor daher in den Absatz dahinter setzen (bei Bedarf anlegen).
        .command(({ tr, state }) => {
          const after = tr.selection.to;
          if (!tr.doc.resolve(after).nodeAfter?.isTextblock) {
            tr.insert(after, state.schema.nodes.paragraph.create());
          }
          tr.setSelection(TextSelection.near(tr.doc.resolve(after + 1)));
          return true;
        })
        .run();
    } else {
      const label = text || media.title || media.originalName;
      editor
        .chain()
        .focus()
        .insertContent({ type: 'text', text: label, marks: [{ type: 'link', attrs: { href: media.url } }] })
        .run();
    }
  };

  return (
    <div className="border border-gray-300 rounded-lg focus-within:ring-2 focus-within:ring-blue-500 bg-white">
      <EditorToolbar
        editor={editor}
        mode={mode}
        compact={compact}
        uploading={uploading}
        onModeChange={setMode}
        onPickMedia={() => setPicker({})}
      />

      {mode === 'wysiwyg' ? (
        <EditorContent editor={editor} />
      ) : (
        <textarea
          value={value}
          maxLength={maxLength}
          onChange={(e) => onChange(e.target.value)}
          spellCheck={false}
          className={`block w-full ${compact ? 'min-h-32' : 'min-h-96'} px-4 py-3 text-sm font-mono resize-y rounded-b-lg focus:outline-none`}
          aria-label={labelledBy ? undefined : t('editor.sourceView')}
          aria-labelledby={labelledBy}
        />
      )}

      {maxLength && (
        <div className={`px-4 pb-1 text-right text-[11px] ${value.length > maxLength ? 'text-red-600' : 'text-gray-400'}`}>
          {value.length} / {maxLength}
        </div>
      )}

      {picker && (
        <MediaLibraryDialog
          insertText
          title={t('editor.mediaTitle')}
          submitLabel={t('editor.insert')}
          initial={picker.initial}
          onClose={() => setPicker(null)}
          onSelect={([media], { text }) => insertMedia(media, text)}
        />
      )}
    </div>
  );
}

function placeCursorAt(view: EditorView, event: DragEvent) {
  const pos = view.posAtCoords({ left: event.clientX, top: event.clientY });
  if (!pos) return;
  const { state } = view;
  view.dispatch(state.tr.setSelection(TextSelection.near(state.doc.resolve(pos.pos))));
}
