#!/usr/bin/env node
/**
 * blog-cms-theme package [--skip-build] [--out <dir>]
 *
 * Baut das Theme im aktuellen Verzeichnis mit dem Basispfad /themes/{id}/ und erzeugt das
 * Theme-Paket nach ADR-023 Kapitel 4:
 *
 *   {id}-{version}.zip
 *   ├── theme.json
 *   ├── screenshot.png   (optional)
 *   └── dist/…
 *
 * Geprüft wird dasselbe wie beim Upload im CMS (Manifest, Dateitypen, Größe, Anzahl),
 * damit Fehler schon beim Entwickeln auffallen.
 */
import { spawnSync } from 'node:child_process'
import { existsSync, mkdirSync, readdirSync, readFileSync, statSync, writeFileSync } from 'node:fs'
import { join, relative, resolve, sep } from 'node:path'
import { zipSync } from 'fflate'

// ── Regeln (ADR-023 Kapitel 4 und 5) ─────────────────────────────────────────

const API_VERSIONS = ['v1']
const SECTION_TYPES = ['hero', 'text', 'image_text', 'features', 'cta', 'gallery', 'post_list']
const ROUTE_KEYS = ['home', 'page', 'blog', 'post', 'category']
const ALLOWED_EXTENSIONS = new Set([
  'html', 'js', 'mjs', 'css', 'json', 'map', 'txt', 'svg', 'png', 'jpg', 'jpeg', 'gif',
  'webp', 'avif', 'ico', 'woff', 'woff2', 'ttf', 'otf',
])
const MAX_FILES = 2000
const MAX_BYTES = 20 * 1024 * 1024
const HEAD_MARKER = '<!--blog-cms:head-->'

const ID_PATTERN = /^[a-z0-9-]{2,50}$/
const SEMVER = /^(0|[1-9]\d*)\.(0|[1-9]\d*)\.(0|[1-9]\d*)(?:-[0-9A-Za-z.-]+)?(?:\+[0-9A-Za-z.-]+)?$/
const LOCATION_KEY = /^[a-z0-9-]+$/

/** Prüft ein Manifest; liefert Fehlermeldungen (leer = gültig). */
function validateManifest(m) {
  const errors = []
  const isObject = (v) => v !== null && typeof v === 'object' && !Array.isArray(v)
  if (!isObject(m)) return ['theme.json: muss ein JSON-Objekt sein']

  if (typeof m.id !== 'string' || !ID_PATTERN.test(m.id)) errors.push('id: [a-z0-9-]{2,50} erwartet')
  if (typeof m.name !== 'string' || !m.name.trim() || m.name.length > 100) errors.push('name: Pflicht, max. 100 Zeichen')
  if (typeof m.version !== 'string' || !SEMVER.test(m.version)) errors.push('version: SemVer erwartet, z. B. 1.0.0')

  if (!isObject(m.requires) || !API_VERSIONS.includes(m.requires.api)) {
    errors.push(`requires.api: Pflicht, unterstützt: ${API_VERSIONS.join(', ')}`)
  } else if (m.requires.cms !== undefined && typeof m.requires.cms !== 'string') {
    errors.push('requires.cms: SemVer-Range als Text erwartet')
  }

  if (!Array.isArray(m.menuLocations) || m.menuLocations.length > 10) {
    errors.push('menuLocations: Liste mit 0–10 Einträgen erwartet')
  } else {
    const keys = new Set()
    m.menuLocations.forEach((loc, i) => {
      if (!isObject(loc) || typeof loc.key !== 'string' || !LOCATION_KEY.test(loc.key)) {
        errors.push(`menuLocations[${i}].key: [a-z0-9-]+ erwartet`)
      } else if (keys.has(loc.key)) {
        errors.push(`menuLocations[${i}].key: „${loc.key}" doppelt`)
      } else {
        keys.add(loc.key)
      }
      if (loc?.label !== undefined && !isObject(loc.label)) errors.push(`menuLocations[${i}].label: Objekt je Sprache erwartet`)
    })
  }

  if (!Array.isArray(m.sectionTypes)) {
    errors.push('sectionTypes: Liste erwartet')
  } else {
    const unknown = m.sectionTypes.filter((t) => !SECTION_TYPES.includes(t))
    if (unknown.length) errors.push(`sectionTypes: unbekannt: ${unknown.join(', ')} (bekannt: ${SECTION_TYPES.join(', ')})`)
  }

  if (m.routes !== undefined) {
    if (!isObject(m.routes)) {
      errors.push('routes: Objekt erwartet')
    } else {
      for (const [key, value] of Object.entries(m.routes)) {
        if (!ROUTE_KEYS.includes(key)) errors.push(`routes.${key}: unbekannt (bekannt: ${ROUTE_KEYS.join(', ')})`)
        else if (typeof value !== 'string' || !value.startsWith('/')) errors.push(`routes.${key}: Pfad mit führendem / erwartet`)
        else if (key !== 'home' && key !== 'blog' && !value.includes('{slug}')) errors.push(`routes.${key}: {slug} fehlt`)
      }
    }
  }
  return errors
}

// ── Hilfen ───────────────────────────────────────────────────────────────────

function fail(message, details = []) {
  console.error(`\n✖ ${message}`)
  for (const d of details) console.error(`  - ${d}`)
  process.exit(1)
}

function listFiles(dir) {
  return readdirSync(dir, { withFileTypes: true }).flatMap((entry) => {
    const path = join(dir, entry.name)
    if (entry.isSymbolicLink()) fail(`Symlinks sind nicht erlaubt: ${path}`)
    return entry.isDirectory() ? listFiles(path) : [path]
  })
}

function parseArgs(argv) {
  const [command, ...rest] = argv
  const options = { command, skipBuild: false, out: 'release' }
  for (let i = 0; i < rest.length; i++) {
    if (rest[i] === '--skip-build') options.skipBuild = true
    else if (rest[i] === '--out') options.out = rest[++i]
    else fail(`Unbekannte Option: ${rest[i]}`)
  }
  return options
}

// ── package ──────────────────────────────────────────────────────────────────

function packageTheme({ skipBuild, out }) {
  const root = process.cwd()
  const manifestPath = join(root, 'theme.json')
  if (!existsSync(manifestPath)) fail('theme.json fehlt im aktuellen Verzeichnis')

  let manifest
  try {
    manifest = JSON.parse(readFileSync(manifestPath, 'utf8'))
  } catch (e) {
    fail(`theme.json ist kein gültiges JSON: ${e.message}`)
  }
  const errors = validateManifest(manifest)
  if (errors.length) fail('theme.json ist ungültig', errors)

  const base = `/themes/${manifest.id}/`
  if (!skipBuild) {
    console.log(`▸ Baue ${manifest.name} ${manifest.version} mit base ${base}`)
    const result = spawnSync('npx', ['vite', 'build', '--base', base, '--emptyOutDir'], {
      cwd: root,
      stdio: 'inherit',
      shell: process.platform === 'win32',
    })
    if (result.status !== 0) fail('Build fehlgeschlagen')
  }

  const distDir = join(root, 'dist')
  const indexPath = join(distDir, 'index.html')
  if (!existsSync(indexPath)) fail('dist/index.html fehlt – Build prüfen')
  const indexHtml = readFileSync(indexPath, 'utf8')
  if (!indexHtml.includes(`${base}`)) {
    fail(`dist/index.html verweist nicht auf ${base} – mit --skip-build muss vorher mit --base ${base} gebaut werden`)
  }

  const warnings = []
  if (!indexHtml.includes(HEAD_MARKER)) warnings.push(`index.html enthält keine Marke ${HEAD_MARKER} (SEO, ADR-024)`)
  if (/<title>/i.test(indexHtml)) warnings.push('index.html enthält ein eigenes <title> – das setzt das CMS (ADR-023 Kapitel 4)')

  const entries = {}
  let totalBytes = 0
  const add = (absolute, zipPath) => {
    const ext = zipPath.split('.').pop().toLowerCase()
    if (!ALLOWED_EXTENSIONS.has(ext)) fail(`Dateityp nicht erlaubt: ${zipPath}`, [`erlaubt: ${[...ALLOWED_EXTENSIONS].join(', ')}`])
    const data = readFileSync(absolute)
    totalBytes += data.length
    entries[zipPath] = [data, { level: /\.(png|jpe?g|gif|webp|avif|woff2?)$/i.test(zipPath) ? 0 : 9 }]
  }

  add(manifestPath, 'theme.json')
  const screenshot = join(root, 'screenshot.png')
  if (existsSync(screenshot)) add(screenshot, 'screenshot.png')
  else warnings.push('screenshot.png fehlt (empfohlen: 1200×900)')
  for (const file of listFiles(distDir)) {
    add(file, `dist/${relative(distDir, file).split(sep).join('/')}`)
  }

  const count = Object.keys(entries).length
  if (count > MAX_FILES) fail(`Zu viele Dateien: ${count} (max. ${MAX_FILES})`)
  if (totalBytes > MAX_BYTES) fail(`Paket zu groß: ${(totalBytes / 1024 / 1024).toFixed(1)} MB (max. 20 MB)`)

  const zip = zipSync(entries)
  const outDir = resolve(root, out)
  mkdirSync(outDir, { recursive: true })
  const target = join(outDir, `${manifest.id}-${manifest.version}.zip`)
  writeFileSync(target, zip)

  for (const w of warnings) console.warn(`⚠ ${w}`)
  const kb = (statSync(target).size / 1024).toFixed(0)
  console.log(`✔ ${relative(root, target)} (${count} Dateien, ${kb} KB)`)
}

// ── CLI ──────────────────────────────────────────────────────────────────────

{
  const options = parseArgs(process.argv.slice(2))
  switch (options.command) {
    case 'package':
      packageTheme(options)
      break
    default:
      console.log('Verwendung: blog-cms-theme package [--skip-build] [--out <dir>]')
      process.exit(options.command ? 1 : 0)
  }
}
