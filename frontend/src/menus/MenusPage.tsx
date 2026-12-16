import { useState } from 'react';
import { useTranslation } from 'react-i18next';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { menusApi, type MenuItem } from '../api/menus';
import { errorMessageOf, fieldErrorsOf, type LinkType } from '../api/pages';
import LinkTargetInput from '../components/LinkTargetInput';
import { useToast } from '../components/useToast';
import { DEFAULT_LOCALE, SUPPORTED_LOCALES } from '../i18n';

/** Erlaubte Ziele in Menüs (ADR-020: NONE ja, ANCHOR nein). */
const MENU_LINK_TYPES: LinkType[] = ['PAGE', 'HOME', 'BLOG', 'CATEGORY', 'URL', 'NONE'];

type Path = number[];

function updateAt(items: MenuItem[], path: Path, fn: (item: MenuItem) => MenuItem): MenuItem[] {
  const [head, ...rest] = path;
  return items.map((item, i) =>
    i !== head ? item : rest.length === 0 ? fn(item) : { ...item, children: updateAt(item.children, rest, fn) },
  );
}

function updateList(items: MenuItem[], parentPath: Path, fn: (list: MenuItem[]) => MenuItem[]): MenuItem[] {
  if (parentPath.length === 0) return fn(items);
  return updateAt(items, parentPath, (parent) => ({ ...parent, children: fn(parent.children) }));
}

function swap<T>(list: T[], i: number, j: number): T[] {
  if (j < 0 || j >= list.length) return list;
  const next = [...list];
  [next[i], next[j]] = [next[j], next[i]];
  return next;
}

const newItem = (): MenuItem => ({ labels: {}, target: { type: 'PAGE' }, openInNewTab: false, children: [] });

/** Feldpfad wie in Server-Fehlern, z. B. {@code items[1].children[0]}. */
function toPath(path: Path) {
  return 'items' + path.map((p, i) => (i === 0 ? `[${p}]` : `.children[${p}]`)).join('');
}

export default function MenusPage() {
  const { t, i18n } = useTranslation();
  const [location, setLocation] = useState('');
  const [dirty, setDirty] = useState(false);

  const { data: config } = useQuery({ queryKey: ['menus-config'], queryFn: menusApi.config });
  const unused = config?.unusedLocations ?? [];
  const allLocations = [...(config?.locations ?? []), ...unused];
  const active = (allLocations.includes(location) && location) || config?.locations[0] || '';
  // Beschriftung aus dem Manifest des aktiven Themes, sonst Übersetzung bzw. Schlüssel
  const locationLabel = (loc: string) => {
    const labels = config?.labels?.[loc] ?? {};
    return labels[i18n.resolvedLanguage ?? DEFAULT_LOCALE] ?? labels[DEFAULT_LOCALE]
      ?? t(`menus.locations.${loc}`, { defaultValue: loc });
  };

  const { data: menu } = useQuery({
    queryKey: ['menu', active],
    queryFn: () => menusApi.get(active),
    enabled: !!active,
  });

  const switchLocation = (loc: string) => {
    if (loc === active || (dirty && !confirm(t('menus.discardChanges')))) return;
    setDirty(false);
    setLocation(loc);
  };

  return (
    <div className="p-8 max-w-5xl">
      <h1 className="text-xl font-semibold text-gray-900 mb-2">{t('menus.title')}</h1>
      <p className="text-sm text-gray-500 mb-5">{t('menus.hint')}</p>

      <div className="flex gap-1 border-b border-gray-200 mb-5">
        {allLocations.map((loc) => (
          <button
            key={loc}
            onClick={() => switchLocation(loc)}
            title={unused.includes(loc) ? t('menus.unusedHint') : undefined}
            className={`px-4 py-2 text-sm -mb-px border-b-2 ${
              loc === active ? 'border-blue-600 text-blue-700 font-medium' : 'border-transparent text-gray-500 hover:text-gray-700'
            } ${unused.includes(loc) ? 'italic' : ''}`}
          >
            {locationLabel(loc)}
            {unused.includes(loc) && <span className="ml-1 text-xs text-amber-600">({t('menus.unused')})</span>}
          </button>
        ))}
      </div>

      {unused.includes(active) && (
        <p className="text-sm bg-amber-50 border border-amber-200 text-amber-800 rounded-lg px-4 py-3 mb-5">
          {t('menus.unusedHint')}
        </p>
      )}

      {menu && menu.location === active ? (
        <MenuEditor
          key={active}
          location={active}
          initialItems={menu.items}
          maxDepth={config?.maxDepth ?? 2}
          onDirtyChange={setDirty}
        />
      ) : (
        <p className="text-sm text-gray-500">{t('common.loading')}</p>
      )}
    </div>
  );
}

interface EditorProps {
  location: string;
  initialItems: MenuItem[];
  maxDepth: number;
  onDirtyChange: (dirty: boolean) => void;
}

function MenuEditor({ location, initialItems, maxDepth, onDirtyChange }: EditorProps) {
  const { t } = useTranslation();
  const { showToast } = useToast();
  const queryClient = useQueryClient();
  const [items, setItems] = useState<MenuItem[]>(initialItems);
  const [dirty, setDirtyState] = useState(false);
  const [errors, setErrors] = useState<Map<string, string>>(new Map());

  const setDirty = (value: boolean) => {
    setDirtyState(value);
    onDirtyChange(value);
  };

  const saveMutation = useMutation({
    mutationFn: () => menusApi.replace(location, items),
    onSuccess: (saved) => {
      queryClient.setQueryData(['menu', location], saved);
      // Server-IDs für neue Einträge übernehmen
      setItems(saved.items);
      setDirty(false);
      setErrors(new Map());
      showToast(t('menus.saved'));
    },
    onError: (err) => {
      setErrors(new Map(fieldErrorsOf(err).map((f) => [f.field, f.message])));
      showToast(errorMessageOf(err) ?? t('menus.saveError'), 'error');
    },
  });

  const change = (next: MenuItem[]) => {
    setItems(next);
    setDirty(true);
  };

  const renderLevel = (list: MenuItem[], parentPath: Path, depth: number) => (
    <div className={depth > 1 ? 'ml-8 mt-2 space-y-2' : 'space-y-2'}>
      {list.map((item, i) => {
        const path = [...parentPath, i];
        const errPrefix = toPath(path);
        const itemErrors = [...errors.entries()].filter(
          ([p]) => p === errPrefix || (p.startsWith(`${errPrefix}.`) && !p.startsWith(`${errPrefix}.children[`)),
        );
        const canNest = depth < maxDepth;
        return (
          <div key={item.id ?? `new-${errPrefix}`}>
            <div className={`bg-white border rounded-xl p-3 ${itemErrors.length ? 'border-red-300' : 'border-gray-200'}`}>
              <div className="flex flex-wrap items-center gap-2">
                {SUPPORTED_LOCALES.map((loc) => (
                  <input
                    key={loc}
                    type="text"
                    value={item.labels[loc] ?? ''}
                    maxLength={100}
                    onChange={(e) =>
                      change(updateAt(items, path, (it) => ({ ...it, labels: { ...it.labels, [loc]: e.target.value } })))
                    }
                    placeholder={`${t('menus.label')} ${loc.toUpperCase()}${loc === DEFAULT_LOCALE ? '' : ` (${t('menus.optional')})`}`}
                    className="text-sm border border-gray-300 rounded-lg px-3 py-2 w-40"
                  />
                ))}
                <div className="ml-auto flex gap-2 text-sm">
                  <button
                    type="button"
                    disabled={i === 0}
                    onClick={() => change(updateList(items, parentPath, (l) => swap(l, i, i - 1)))}
                    className="text-gray-500 disabled:opacity-30"
                    aria-label={t('common.moveUp')}
                  >
                    ↑
                  </button>
                  <button
                    type="button"
                    disabled={i === list.length - 1}
                    onClick={() => change(updateList(items, parentPath, (l) => swap(l, i, i + 1)))}
                    className="text-gray-500 disabled:opacity-30"
                    aria-label={t('common.moveDown')}
                  >
                    ↓
                  </button>
                  <button
                    type="button"
                    onClick={() => change(updateList(items, parentPath, (l) => l.filter((_, j) => j !== i)))}
                    className="text-xs text-red-500 hover:text-red-700"
                  >
                    {t('common.remove')}
                  </button>
                </div>
              </div>
              <div className="mt-2 flex flex-wrap items-center gap-3">
                <LinkTargetInput
                  value={item.target}
                  onChange={(target) => change(updateAt(items, path, (it) => ({ ...it, target })))}
                  allowedTypes={MENU_LINK_TYPES}
                />
                {item.target.type !== 'NONE' && (
                  <label className="flex items-center gap-1.5 text-xs text-gray-600">
                    <input
                      type="checkbox"
                      checked={!!item.openInNewTab}
                      onChange={(e) => change(updateAt(items, path, (it) => ({ ...it, openInNewTab: e.target.checked })))}
                    />
                    {t('menus.newTab')}
                  </label>
                )}
                {canNest && (
                  <button
                    type="button"
                    onClick={() => change(updateAt(items, path, (it) => ({ ...it, children: [...it.children, newItem()] })))}
                    className="text-xs text-blue-600 hover:text-blue-800"
                  >
                    + {t('menus.addChild')}
                  </button>
                )}
              </div>
              {itemErrors.map(([p, msg]) => (
                <p key={p} className="text-xs text-red-600 mt-1">
                  {msg}
                </p>
              ))}
            </div>
            {item.children.length > 0 && renderLevel(item.children, path, depth + 1)}
          </div>
        );
      })}
    </div>
  );

  return (
    <div>
      {items.length === 0 && <p className="text-sm text-gray-400 mb-3">{t('menus.empty')}</p>}
      {renderLevel(items, [], 1)}
      <div className="flex items-center gap-3 mt-4">
        <button
          type="button"
          onClick={() => change([...items, newItem()])}
          className="text-sm px-3 py-2 rounded-lg border border-blue-600 text-blue-600 hover:bg-blue-50"
        >
          + {t('menus.addItem')}
        </button>
        <button
          onClick={() => saveMutation.mutate()}
          disabled={!dirty || saveMutation.isPending}
          className="bg-blue-600 hover:bg-blue-700 disabled:opacity-40 text-white text-sm font-medium px-4 py-2 rounded-lg"
        >
          {saveMutation.isPending ? t('common.saving') : t('common.save')}
        </button>
      </div>
    </div>
  );
}
