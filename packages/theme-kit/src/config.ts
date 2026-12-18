/**
 * Laufzeit-Konfiguration des Kits. Themes, die vom CMS gehostet werden (ADR-023), brauchen
 * nichts einzustellen: Die API liegt auf derselben Origin. Headless-Frontends auf eigenem
 * Hosting setzen `apiUrl` einmal beim Start.
 *
 * ```ts
 * configure({ apiUrl: 'https://cms.example.com' })
 * ```
 */
export interface KitConfig {
  /** Origin des CMS ohne abschließenden Slash; leer = gleiche Origin. */
  apiUrl: string
}

const config: KitConfig = { apiUrl: '' }

export function configure(options: Partial<KitConfig>): void {
  if (options.apiUrl !== undefined) config.apiUrl = options.apiUrl.replace(/\/$/, '')
}

export function getConfig(): Readonly<KitConfig> {
  return config
}
