import { useState } from 'react'
import { useLocale } from '@blog-cms/theme-kit'

type Theme = 'light' | 'dark'

const STORAGE_KEY = 'demo-theme'

function currentTheme(): Theme {
  return document.documentElement.dataset.theme === 'dark' ? 'dark' : 'light'
}

/**
 * Hell/Dunkel-Umschalter. Standard ist hell; die Wahl wird im Browser gemerkt.
 * Das Inline-Script in index.html setzt das Theme schon vor dem ersten Rendern.
 */
export function ThemeToggle() {
  const locale = useLocale()
  const [theme, setTheme] = useState<Theme>(currentTheme)
  const next: Theme = theme === 'dark' ? 'light' : 'dark'

  const toggle = () => {
    document.documentElement.dataset.theme = next
    try {
      localStorage.setItem(STORAGE_KEY, next)
    } catch {
      // Speicher gesperrt (privates Fenster) → gilt nur für diese Sitzung
    }
    setTheme(next)
  }

  const label =
    locale === 'de'
      ? next === 'dark' ? 'Dunkles Design' : 'Helles Design'
      : next === 'dark' ? 'Dark theme' : 'Light theme'

  return (
    <button type="button" className="theme-toggle" onClick={toggle} aria-label={label} title={label}>
      {theme === 'dark' ? (
        <svg viewBox="0 0 24 24" aria-hidden="true">
          <circle cx="12" cy="12" r="4.5" />
          <path d="M12 2v2.5M12 19.5V22M2 12h2.5M19.5 12H22M4.9 4.9l1.8 1.8M17.3 17.3l1.8 1.8M4.9 19.1l1.8-1.8M17.3 6.7l1.8-1.8" />
        </svg>
      ) : (
        <svg viewBox="0 0 24 24" aria-hidden="true">
          <path d="M20.5 14.5A8.5 8.5 0 0 1 9.5 3.5a8.5 8.5 0 1 0 11 11Z" />
        </svg>
      )}
    </button>
  )
}
