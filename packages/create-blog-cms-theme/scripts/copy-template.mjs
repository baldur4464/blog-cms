#!/usr/bin/env node
/**
 * Erzeugt template/ aus themes/default (vor npm pack/publish, Skript „prepack“).
 *
 * Die Vorlage ist das Default-Theme ohne die Teile, die nur im Repository gelten: Es nutzt
 * dort die Quellen des Kits (Zeilen mit „blog-cms:workspace“) und dessen Workspace-Version.
 */
import { cpSync, existsSync, readFileSync, renameSync, rmSync, writeFileSync } from 'node:fs'
import { basename, dirname, join } from 'node:path'
import { fileURLToPath } from 'node:url'

const here = dirname(fileURLToPath(import.meta.url))
const pkg = join(here, '..')
const source = join(pkg, '..', '..', 'themes', 'default')
const kit = JSON.parse(readFileSync(join(pkg, '..', 'theme-kit', 'package.json'), 'utf8'))
const target = join(pkg, 'template')

const SKIP = new Set(['node_modules', 'dist', 'release', '.env', '.env.local'])

rmSync(target, { recursive: true, force: true })
cpSync(source, target, {
  recursive: true,
  filter: (path) => !SKIP.has(basename(path)) && !/\.tsbuildinfo$/.test(path),
})

// npm entfernt .gitignore aus Paketen; der Generator benennt die Datei zurück
renameSync(join(target, '.gitignore'), join(target, '_gitignore'))

for (const file of ['vite.config.ts', 'tsconfig.app.json']) {
  const path = join(target, file)
  const lines = readFileSync(path, 'utf8').split(/\r?\n/)
  writeFileSync(path, lines.filter((line) => !line.includes('blog-cms:workspace')).join('\n'))
}

const vite = join(target, 'vite.config.ts')
writeFileSync(vite, readFileSync(vite, 'utf8').replace('defaultClientConditions, ', ''))

const theme = JSON.parse(readFileSync(join(target, 'package.json'), 'utf8'))
theme.dependencies['blog-cms-theme-kit'] = `^${kit.version}`
writeFileSync(join(target, 'package.json'), JSON.stringify(theme, null, 2) + '\n')

// Eigene Anleitung statt der des Default-Themes
cpSync(join(pkg, 'template-README.md'), join(target, 'README.md'))

for (const required of ['theme.json', 'index.html', 'src/main.tsx', '_gitignore']) {
  if (!existsSync(join(target, required))) throw new Error(`Vorlage unvollständig: ${required} fehlt`)
}
console.error(`template/ aus themes/default erzeugt (blog-cms-theme-kit ^${kit.version})`)
