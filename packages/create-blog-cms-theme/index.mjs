#!/usr/bin/env node
/**
 * npm create blog-cms-theme [verzeichnis] [--name "Anzeigename"]
 *
 * Legt ein neues Theme auf Basis des Default-Themes an (ADR-023 Kapitel 11). Die Theme-ID
 * ist der Verzeichnisname; sie bestimmt den Pfad /themes/{id}/ im CMS.
 */
import { cpSync, existsSync, readdirSync, readFileSync, renameSync, writeFileSync } from 'node:fs'
import { basename, dirname, join, relative, resolve } from 'node:path'
import { createInterface } from 'node:readline/promises'
import { fileURLToPath } from 'node:url'

const ID = /^[a-z0-9-]{2,50}$/
const template = join(dirname(fileURLToPath(import.meta.url)), 'template')

function fail(message) {
  console.error(`\n✖ ${message}\n`)
  process.exit(1)
}

function parseArgs(argv) {
  const args = { dir: null, name: null }
  for (let i = 0; i < argv.length; i++) {
    if (argv[i] === '--name') args.name = argv[++i]
    else if (argv[i] === '--help' || argv[i] === '-h') args.help = true
    else if (!args.dir) args.dir = argv[i]
    else fail(`Unbekanntes Argument: ${argv[i]}`)
  }
  return args
}

const args = parseArgs(process.argv.slice(2))
if (args.help) {
  console.log('npm create blog-cms-theme@latest <verzeichnis> [-- --name "Anzeigename"]')
  process.exit(0)
}

if (!args.dir) {
  if (!process.stdin.isTTY) fail('Bitte ein Verzeichnis angeben: npm create blog-cms-theme@latest mein-theme')
  const rl = createInterface({ input: process.stdin, output: process.stdout })
  args.dir = (await rl.question('Verzeichnis und Theme-ID (z. B. mein-theme): ')).trim() || 'mein-theme'
  rl.close()
}

const target = resolve(args.dir)
const id = basename(target)
if (!ID.test(id)) {
  fail(`„${id}“ ist keine gültige Theme-ID: 2–50 Zeichen aus a–z, 0–9 und Bindestrich.`)
}
if (existsSync(target) && readdirSync(target).length > 0) {
  fail(`${target} ist nicht leer.`)
}
const name = args.name?.trim() || id.split('-').map((w) => w[0].toUpperCase() + w.slice(1)).join(' ')

cpSync(template, target, { recursive: true })
renameSync(join(target, '_gitignore'), join(target, '.gitignore'))

const editJson = (file, change) => {
  const path = join(target, file)
  const json = JSON.parse(readFileSync(path, 'utf8'))
  change(json)
  writeFileSync(path, JSON.stringify(json, null, 2) + '\n')
}
editJson('package.json', (p) => {
  p.name = id
  p.version = '0.1.0'
})
editJson('theme.json', (t) => {
  t.id = id
  t.name = name
  t.version = '0.1.0'
  t.description = `${name} – ein Theme für blog-cms`
  t.author = { name: process.env.npm_config_init_author_name || 'Unbekannt' }
})
const readme = join(target, 'README.md')
writeFileSync(readme, readFileSync(readme, 'utf8').replaceAll('{{name}}', name).replaceAll('{{id}}', id))

const cd = relative(process.cwd(), target) || '.'
console.log(`
✔ Theme „${name}“ (id: ${id}) angelegt in ${target}

Weiter geht's:

  cd ${cd}
  npm install
  npm run dev        # http://localhost:5174, braucht ein laufendes blog-cms (CMS_URL in .env.local)
  npm run package    # → release/${id}-0.1.0.zip, im Admin unter Darstellung → Themes hochladen

Anleitung: https://github.com/baldur4464/blog-cms/blob/main/docs/themes.md
`)
