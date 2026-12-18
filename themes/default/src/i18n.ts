import { useLocale } from '@blog-cms/theme-kit'

/** Feste UI-Texte des Themes. Inhalte kommen aus dem CMS. */
const messages = {
  de: {
    blog: 'Blog',
    readMore: 'Weiterlesen',
    allPosts: 'Alle Beiträge',
    noPosts: 'Noch keine Beiträge.',
    newer: '← Neuere Beiträge',
    older: 'Ältere Beiträge →',
    category: 'Kategorie',
    notFoundTitle: 'Seite nicht gefunden',
    notFoundText: 'Die angeforderte Seite existiert nicht oder ist in dieser Sprache nicht verfügbar.',
    backHome: 'Zur Startseite',
    error: 'Inhalte konnten nicht geladen werden.',
    loading: 'Lädt …',
    menu: 'Menü',
    close: 'Schließen',
    language: 'Sprache',
    by: 'von',
  },
  en: {
    blog: 'Blog',
    readMore: 'Read more',
    allPosts: 'All posts',
    noPosts: 'No posts yet.',
    newer: '← Newer posts',
    older: 'Older posts →',
    category: 'Category',
    notFoundTitle: 'Page not found',
    notFoundText: 'The requested page does not exist or is not available in this language.',
    backHome: 'Back to home',
    error: 'Content could not be loaded.',
    loading: 'Loading …',
    menu: 'Menu',
    close: 'Close',
    language: 'Language',
    by: 'by',
  },
} satisfies Record<string, Record<string, string>>

export type MessageKey = keyof typeof messages.de

export function translate(locale: string, key: MessageKey): string {
  const table = (messages as Record<string, Record<MessageKey, string>>)[locale] ?? messages.en
  return table[key]
}

export function useT() {
  const locale = useLocale()
  return (key: MessageKey) => translate(locale, key)
}
