import { type ReactNode, useState } from 'react';
import { useTranslation } from 'react-i18next';
import { type Editor, useEditorState } from '@tiptap/react';
import { HEADING_LEVELS } from './extensions';
import LinkDialog from './LinkDialog';
import EditorDialog from './EditorDialog';
import type { EditorMode } from './MarkdownEditor';

interface Props {
  editor: Editor | null;
  mode: EditorMode;
  compact: boolean;
  uploading: boolean;
  onModeChange: (mode: EditorMode) => void;
  onPickMedia: () => void;
}

type HeadingLevel = (typeof HEADING_LEVELS)[number];

export default function EditorToolbar({ editor, mode, compact, uploading, onModeChange, onPickMedia }: Props) {
  const { t } = useTranslation();
  const [linkOpen, setLinkOpen] = useState(false);
  const [altOpen, setAltOpen] = useState(false);

  const state = useEditorState({
    editor,
    selector: ({ editor: e }) =>
      e && {
        block: HEADING_LEVELS.find((l) => e.isActive('heading', { level: l })) ?? 'p',
        bold: e.isActive('bold'),
        italic: e.isActive('italic'),
        strike: e.isActive('strike'),
        code: e.isActive('code'),
        link: e.isActive('link'),
        bulletList: e.isActive('bulletList'),
        orderedList: e.isActive('orderedList'),
        blockquote: e.isActive('blockquote'),
        codeBlock: e.isActive('codeBlock'),
        image: e.isActive('image'),
        table: e.isActive('table'),
        canUndo: e.can().undo(),
        canRedo: e.can().redo(),
        empty: e.state.selection.empty,
      },
  });

  const wysiwyg = mode === 'wysiwyg';
  const disabled = !editor || !state || !wysiwyg;
  const chain = () => editor!.chain().focus();

  const setBlock = (v: string) => {
    if (v === 'p') chain().setParagraph().run();
    else chain().setHeading({ level: Number(v) as HeadingLevel }).run();
  };

  return (
    <div className="sticky top-0 z-10 flex flex-wrap items-center gap-0.5 border-b border-gray-200 bg-gray-50 px-2 py-1.5 rounded-t-lg">
      <select
        value={state?.block ?? 'p'}
        disabled={disabled}
        onChange={(e) => setBlock(e.target.value)}
        className="text-sm border border-gray-200 rounded px-1.5 py-1 bg-white mr-1 disabled:opacity-40"
        aria-label={t('editor.blockType')}
      >
        <option value="p">{t('editor.paragraph')}</option>
        {HEADING_LEVELS.map((l) => (
          <option key={l} value={l}>
            {t('editor.heading', { level: l })}
          </option>
        ))}
      </select>

      <Btn label={t('editor.hardBreak')} disabled={disabled || state?.codeBlock} onClick={() => chain().setHardBreak().run()}>
        <Icon d="M20 5v7a3 3 0 0 1-3 3H5m0 0 4-4m-4 4 4 4" />
      </Btn>

      <Sep />

      <Btn label={t('editor.bold')} active={state?.bold} disabled={disabled} onClick={() => chain().toggleBold().run()}>
        <b>B</b>
      </Btn>
      <Btn label={t('editor.italic')} active={state?.italic} disabled={disabled} onClick={() => chain().toggleItalic().run()}>
        <i className="font-serif">I</i>
      </Btn>
      <Btn label={t('editor.strike')} active={state?.strike} disabled={disabled} onClick={() => chain().toggleStrike().run()}>
        <s>S</s>
      </Btn>
      <Btn label={t('editor.code')} active={state?.code} disabled={disabled} onClick={() => chain().toggleCode().run()}>
        <span className="font-mono text-xs">{'</>'}</span>
      </Btn>
      <Btn label={t('editor.link')} active={state?.link} disabled={disabled} onClick={() => setLinkOpen(true)}>
        <Icon d="M10 14a4 4 0 0 0 5.66 0l3-3a4 4 0 0 0-5.66-5.66l-1 1M14 10a4 4 0 0 0-5.66 0l-3 3a4 4 0 0 0 5.66 5.66l1-1" />
      </Btn>

      <Sep />

      <Btn label={t('editor.bulletList')} active={state?.bulletList} disabled={disabled} onClick={() => chain().toggleBulletList().run()}>
        <Icon d="M9 6h11M9 12h11M9 18h11M4.5 6h.01M4.5 12h.01M4.5 18h.01" />
      </Btn>
      <Btn label={t('editor.orderedList')} active={state?.orderedList} disabled={disabled} onClick={() => chain().toggleOrderedList().run()}>
        <span className="text-xs font-semibold">1.</span>
      </Btn>
      <Btn label={t('editor.blockquote')} active={state?.blockquote} disabled={disabled} onClick={() => chain().toggleBlockquote().run()}>
        <span className="font-serif text-lg leading-none">”</span>
      </Btn>
      <Btn label={t('editor.codeBlock')} active={state?.codeBlock} disabled={disabled} onClick={() => chain().toggleCodeBlock().run()}>
        <span className="font-mono text-xs">{'{ }'}</span>
      </Btn>
      <Btn label={t('editor.horizontalRule')} disabled={disabled} onClick={() => chain().setHorizontalRule().run()}>
        <Icon d="M4 12h16" />
      </Btn>

      <Sep />

      <Btn label={t('editor.media')} disabled={disabled || uploading} onClick={onPickMedia}>
        <Icon d="M4 5h16v14H4zM4 15l4-4 4 4 3-3 5 5M15 9h.01" />
        <span className="ml-1 text-xs font-medium">{t('editor.image')}</span>
      </Btn>
      {state?.image && (
        <Btn label={t('editor.altText')} disabled={disabled} onClick={() => setAltOpen(true)}>
          <span className="text-xs font-semibold">Alt</span>
        </Btn>
      )}
      {!compact && (
        <Btn
          label={t('editor.table')}
          active={state?.table}
          disabled={disabled}
          onClick={() => chain().insertTable({ rows: 3, cols: 3, withHeaderRow: true }).run()}
        >
          <Icon d="M4 5h16v14H4zM4 10h16M4 15h16M10 5v14M15 5v14" />
        </Btn>
      )}
      {state?.table && wysiwyg && (
        <span className="flex items-center gap-0.5 ml-1 pl-1 border-l border-gray-200 text-xs">
          <TextBtn onClick={() => chain().addRowAfter().run()}>{t('editor.addRow')}</TextBtn>
          <TextBtn onClick={() => chain().addColumnAfter().run()}>{t('editor.addColumn')}</TextBtn>
          <TextBtn onClick={() => chain().deleteRow().run()}>{t('editor.deleteRow')}</TextBtn>
          <TextBtn onClick={() => chain().deleteColumn().run()}>{t('editor.deleteColumn')}</TextBtn>
          <TextBtn danger onClick={() => chain().deleteTable().run()}>
            {t('editor.deleteTable')}
          </TextBtn>
        </span>
      )}

      <Sep />

      <Btn label={t('editor.undo')} disabled={disabled || !state?.canUndo} onClick={() => chain().undo().run()}>
        <Icon d="M9 14 4 9l5-5M4 9h10a6 6 0 0 1 0 12h-3" />
      </Btn>
      <Btn label={t('editor.redo')} disabled={disabled || !state?.canRedo} onClick={() => chain().redo().run()}>
        <Icon d="m15 14 5-5-5-5M20 9H10a6 6 0 0 0 0 12h3" />
      </Btn>

      {uploading && <span className="text-xs text-gray-500 ml-2">{t('media.uploading')}</span>}

      <div className="ml-auto flex rounded-md border border-gray-200 overflow-hidden text-xs">
        {(['wysiwyg', 'markdown'] as const).map((m) => (
          <button
            key={m}
            type="button"
            onClick={() => onModeChange(m)}
            className={`px-2.5 py-1 ${mode === m ? 'bg-blue-600 text-white' : 'bg-white text-gray-600 hover:bg-gray-100'}`}
          >
            {m === 'wysiwyg' ? t('editor.visual') : 'Markdown'}
          </button>
        ))}
      </div>

      {linkOpen && editor && (
        <LinkDialog
          initialUrl={(editor.getAttributes('link').href as string) ?? ''}
          askText={editor.state.selection.empty && !editor.isActive('link')}
          onClose={() => setLinkOpen(false)}
          onRemove={editor.isActive('link') ? () => (chain().extendMarkRange('link').unsetLink().run(), setLinkOpen(false)) : undefined}
          onSubmit={(href, text) => {
            setLinkOpen(false);
            if (editor.state.selection.empty && !editor.isActive('link')) {
              chain()
                .insertContent({ type: 'text', text, marks: [{ type: 'link', attrs: { href } }] })
                .run();
            } else {
              chain().extendMarkRange('link').setLink({ href }).run();
            }
          }}
        />
      )}

      {altOpen && editor && (
        <AltDialog
          initial={(editor.getAttributes('image').alt as string) ?? ''}
          onClose={() => setAltOpen(false)}
          onSubmit={(alt) => {
            setAltOpen(false);
            chain().updateAttributes('image', { alt }).run();
          }}
        />
      )}
    </div>
  );
}

function AltDialog({ initial, onClose, onSubmit }: { initial: string; onClose: () => void; onSubmit: (alt: string) => void }) {
  const { t } = useTranslation();
  const [alt, setAlt] = useState(initial);
  return (
    <EditorDialog title={t('editor.altText')} submitLabel={t('editor.apply')} onClose={onClose} onSubmit={() => onSubmit(alt.trim())}>
      <input
        autoFocus
        value={alt}
        onChange={(e) => setAlt(e.target.value)}
        className="w-full border border-gray-300 rounded-lg px-3 py-2 text-sm focus:outline-none focus:ring-2 focus:ring-blue-500"
      />
      <p className="text-xs text-gray-500">{t('editor.altHint')}</p>
    </EditorDialog>
  );
}

function Btn({
  label,
  active,
  disabled,
  onClick,
  children,
}: {
  label: string;
  active?: boolean;
  disabled?: boolean;
  onClick: () => void;
  children: ReactNode;
}) {
  return (
    <button
      type="button"
      title={label}
      aria-label={label}
      aria-pressed={active}
      disabled={disabled}
      // Fokus im Editor behalten, damit die Auswahl erhalten bleibt
      onMouseDown={(e) => e.preventDefault()}
      onClick={onClick}
      className={`h-8 min-w-8 px-1.5 inline-flex items-center justify-center rounded text-sm text-gray-700 disabled:opacity-30 ${
        active ? 'bg-blue-100 text-blue-700' : 'hover:bg-gray-200'
      }`}
    >
      {children}
    </button>
  );
}

function TextBtn({ onClick, danger, children }: { onClick: () => void; danger?: boolean; children: ReactNode }) {
  return (
    <button
      type="button"
      onMouseDown={(e) => e.preventDefault()}
      onClick={onClick}
      className={`px-1.5 py-1 rounded hover:bg-gray-200 ${danger ? 'text-red-600' : 'text-gray-600'}`}
    >
      {children}
    </button>
  );
}

function Icon({ d }: { d: string }) {
  return (
    <svg viewBox="0 0 24 24" className="h-4 w-4" fill="none" stroke="currentColor" strokeWidth={2} strokeLinecap="round" strokeLinejoin="round">
      <path d={d} />
    </svg>
  );
}

function Sep() {
  return <span className="mx-1 h-5 w-px bg-gray-200" />;
}
