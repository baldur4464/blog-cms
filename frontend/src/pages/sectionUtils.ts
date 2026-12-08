import type { FieldSpec, LinkTarget, LinkType, PageStatus, SectionData } from '../api/pages';

/** Erlaubte Link-Ziele in Sektionen (ADR-020: ANCHOR ja, NONE nein). */
export const SECTION_LINK_TYPES: LinkType[] = ['PAGE', 'ANCHOR', 'URL', 'HOME', 'BLOG', 'CATEGORY'];

export const PAGE_STATUS_COLORS: Record<PageStatus, string> = {
  DRAFT: 'bg-gray-100 text-gray-700',
  PUBLISHED: 'bg-green-100 text-green-800',
  ARCHIVED: 'bg-red-100 text-red-700',
};

/** Startwerte für eine neue Sektion bzw. ein neues Listenelement aus dem Schema. */
export function defaultData(specs: FieldSpec[]): SectionData {
  const data: SectionData = {};
  for (const spec of specs) {
    if (!spec.required) continue;
    switch (spec.kind) {
      case 'OBJECT':
        data[spec.name] = defaultData(spec.fields ?? []);
        break;
      case 'LIST':
        data[spec.name] = Array.from({ length: spec.min ?? 0 }, () => defaultData(spec.fields ?? []));
        break;
      case 'INTEGER':
        data[spec.name] = spec.min ?? 0;
        break;
      case 'ENUM':
        data[spec.name] = spec.values?.[0];
        break;
      case 'LINK':
        data[spec.name] = { type: SECTION_LINK_TYPES[0] } satisfies LinkTarget;
        break;
      case 'MEDIA_LIST':
        data[spec.name] = [];
        break;
      default:
        break;
    }
  }
  return data;
}

export function move<T>(list: T[], index: number, delta: number): T[] {
  const target = index + delta;
  if (target < 0 || target >= list.length) return list;
  const next = [...list];
  [next[index], next[target]] = [next[target], next[index]];
  return next;
}
