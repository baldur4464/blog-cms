import { useId } from 'react';
import { useTranslation } from 'react-i18next';
import { useQuery } from '@tanstack/react-query';
import type { FieldSpec, LinkTarget, SectionData } from '../api/pages';
import { SECTION_LINK_TYPES, defaultData, move } from './sectionUtils';
import { categoriesApi } from '../api/categories';
import LinkTargetInput from '../components/LinkTargetInput';
import MediaSelect from '../components/MediaSelect';
import MarkdownEditor from '../components/editor/MarkdownEditor';

const inputClass =
  'w-full border border-gray-300 rounded-lg px-3 py-2 text-sm focus:outline-none focus:ring-2 focus:ring-blue-500';

/** Leere Werte entfernen, damit das Backend optionale Felder als „nicht gesetzt" sieht. */
function withValue(data: SectionData, name: string, value: unknown): SectionData {
  const next = { ...data };
  if (value === undefined || value === '' || value === null) {
    delete next[name];
  } else {
    next[name] = value;
  }
  return next;
}

interface ObjectProps {
  specs: FieldSpec[];
  value: SectionData;
  onChange: (value: SectionData) => void;
  /** Feldpfad wie in Server-Fehlern, z. B. {@code sections[2].data}. */
  path: string;
  errors: Map<string, string>;
  anchors: string[];
}

export function ObjectFields({ specs, value, onChange, path, errors, anchors }: ObjectProps) {
  return (
    <div className="space-y-3">
      {specs.map((spec) => (
        <FieldInput
          key={spec.name}
          spec={spec}
          value={value[spec.name]}
          onChange={(v) => onChange(withValue(value, spec.name, v))}
          path={`${path}.${spec.name}`}
          errors={errors}
          anchors={anchors}
        />
      ))}
    </div>
  );
}

interface FieldProps {
  spec: FieldSpec;
  /** id des Eingabefelds (einfache Felder) bzw. des Labels (Editor). */
  id?: string;
  value: unknown;
  onChange: (value: unknown) => void;
  path: string;
  errors: Map<string, string>;
  anchors: string[];
}

/** Arten mit genau einem Eingabefeld: Label per htmlFor; alle anderen sind Gruppen. */
const SINGLE_CONTROL = new Set(['TEXT', 'ENUM', 'INTEGER', 'CATEGORY']);

function FieldInput({ spec, value, onChange, path, errors, anchors }: FieldProps) {
  const { t } = useTranslation();
  const id = useId();
  const label = t(`sections.fields.${spec.name}`, { defaultValue: spec.name });
  // Fehler direkt am Feld oder an einem Unterfeld (z. B. link.url)
  const ownErrors = [...errors.entries()].filter(
    ([p]) => p === path || (!isNested(spec) && (p.startsWith(`${path}.`) || p.startsWith(`${path}[`))),
  );

  return (
    <div>
      {SINGLE_CONTROL.has(spec.kind) ? (
        <label htmlFor={id} className="block text-xs font-medium text-gray-600 mb-1">
          {label}
          {spec.required && <span className="text-red-500"> *</span>}
        </label>
      ) : (
        <span id={`${id}-label`} className="block text-xs font-medium text-gray-600 mb-1">
          {label}
          {spec.required && <span className="text-red-500"> *</span>}
        </span>
      )}
      {SINGLE_CONTROL.has(spec.kind) ? (
        <Control spec={spec} id={id} value={value} onChange={onChange} path={path} errors={errors} anchors={anchors} />
      ) : spec.kind === 'MARKDOWN' ? (
        <Control spec={spec} id={`${id}-label`} value={value} onChange={onChange} path={path} errors={errors} anchors={anchors} />
      ) : (
        <div role="group" aria-labelledby={`${id}-label`}>
          <Control spec={spec} value={value} onChange={onChange} path={path} errors={errors} anchors={anchors} />
        </div>
      )}
      {ownErrors.map(([p, msg]) => (
        <p key={p} className="text-xs text-red-600 mt-1">
          {msg}
        </p>
      ))}
    </div>
  );
}

/** OBJECT/LIST zeigen Fehler ihrer Unterfelder selbst an. */
function isNested(spec: FieldSpec) {
  return spec.kind === 'OBJECT' || spec.kind === 'LIST';
}

function Control({ spec, id, value, onChange, path, errors, anchors }: FieldProps) {
  const { t } = useTranslation();
  const { data: categories = [] } = useQuery({
    queryKey: ['categories-public'],
    queryFn: categoriesApi.listPublic,
    enabled: spec.kind === 'CATEGORY',
  });

  switch (spec.kind) {
    case 'TEXT':
      return (
        <input
          id={id}
          type="text"
          value={(value as string) ?? ''}
          maxLength={spec.max}
          onChange={(e) => onChange(e.target.value)}
          className={inputClass}
        />
      );
    case 'MARKDOWN':
      return (
        <MarkdownEditor compact labelledBy={id} value={(value as string) ?? ''} maxLength={spec.max} onChange={(v) => onChange(v.trim() ? v : '')} />
      );
    case 'MEDIA':
      return <MediaSelect value={value ? [value as string] : []} onChange={(ids) => onChange(ids[0])} />;
    case 'MEDIA_LIST':
      return <MediaSelect multiple value={(value as string[]) ?? []} onChange={(ids) => onChange(ids)} />;
    case 'LINK':
      return (
        <LinkTargetInput
          value={value as LinkTarget | undefined}
          onChange={onChange}
          allowedTypes={SECTION_LINK_TYPES}
          anchors={anchors}
        />
      );
    case 'ENUM':
      return (
        <select id={id} value={(value as string) ?? ''} onChange={(e) => onChange(e.target.value)} className={inputClass}>
          {!spec.required && <option value="">{t('common.none')}</option>}
          {spec.values?.map((v) => (
            <option key={v} value={v}>
              {t(`sections.values.${v}`, { defaultValue: v })}
            </option>
          ))}
        </select>
      );
    case 'INTEGER':
      return (
        <input
          id={id}
          type="number"
          value={(value as number) ?? ''}
          min={spec.min}
          max={spec.max}
          onChange={(e) => onChange(e.target.value === '' ? undefined : Number(e.target.value))}
          className={`${inputClass} w-32`}
        />
      );
    case 'CATEGORY':
      return (
        <select id={id} value={(value as string) ?? ''} onChange={(e) => onChange(e.target.value)} className={inputClass}>
          <option value="">{t('sections.allCategories')}</option>
          {categories.map((c) => (
            <option key={c.id} value={c.id}>
              {c.name}
            </option>
          ))}
        </select>
      );
    case 'OBJECT': {
      if (value === undefined && !spec.required) {
        return (
          <button
            type="button"
            onClick={() => onChange(defaultData(spec.fields ?? []))}
            className="text-xs text-blue-600 hover:text-blue-800"
          >
            + {t('sections.addOptional', { name: t(`sections.fields.${spec.name}`, { defaultValue: spec.name }) })}
          </button>
        );
      }
      return (
        <div className="border-l-2 border-gray-200 pl-3">
          <ObjectFields
            specs={spec.fields ?? []}
            value={(value as SectionData) ?? {}}
            onChange={onChange}
            path={path}
            errors={errors}
            anchors={anchors}
          />
          {!spec.required && (
            <button type="button" onClick={() => onChange(undefined)} className="text-xs text-red-500 hover:text-red-700 mt-2">
              {t('common.remove')}
            </button>
          )}
        </div>
      );
    }
    case 'LIST': {
      const items = (value as SectionData[]) ?? [];
      const update = (next: SectionData[]) => onChange(next);
      return (
        <div className="space-y-2">
          {items.map((item, i) => (
            <div key={i} className="border border-gray-200 rounded-lg p-3 bg-gray-50">
              <div className="flex justify-end gap-2 mb-1 text-xs">
                <button type="button" disabled={i === 0} onClick={() => update(move(items, i, -1))} className="text-gray-500 disabled:opacity-30">
                  ↑
                </button>
                <button
                  type="button"
                  disabled={i === items.length - 1}
                  onClick={() => update(move(items, i, 1))}
                  className="text-gray-500 disabled:opacity-30"
                >
                  ↓
                </button>
                <button
                  type="button"
                  disabled={items.length <= (spec.min ?? 0)}
                  onClick={() => update(items.filter((_, j) => j !== i))}
                  className="text-red-500 disabled:opacity-30"
                >
                  {t('common.remove')}
                </button>
              </div>
              <ObjectFields
                specs={spec.fields ?? []}
                value={item}
                onChange={(v) => update(items.map((x, j) => (j === i ? v : x)))}
                path={`${path}[${i}]`}
                errors={errors}
                anchors={anchors}
              />
            </div>
          ))}
          {items.length < (spec.max ?? Infinity) && (
            <button
              type="button"
              onClick={() => update([...items, defaultData(spec.fields ?? [])])}
              className="text-xs text-blue-600 hover:text-blue-800"
            >
              + {t('sections.addItem')}
            </button>
          )}
        </div>
      );
    }
    default:
      return null;
  }
}
