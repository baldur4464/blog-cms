#!/usr/bin/env node
/**
 * Prüft die veröffentlichten Pakete wie ein Theme-Entwickler außerhalb des Repositorys:
 * Kit und Generator packen, mit dem Generator ein Theme anlegen, gegen das gepackte Kit
 * installieren, typprüfen und als ZIP bauen.
 */
import { execFileSync } from 'node:child_process'
import { existsSync, mkdtempSync, readFileSync, rmSync, writeFileSync } from 'node:fs'
import { tmpdir } from 'node:os'
import { dirname, join } from 'node:path'
import { fileURLToPath } from 'node:url'

const repo = join(dirname(fileURLToPath(import.meta.url)), '..', '..', '..')
const work = mkdtempSync(join(tmpdir(), 'blog-cms-create-'))
const win = process.platform === 'win32'

function run(cmd, args, cwd) {
  console.log(`▸ ${cmd} ${args.join(' ')}`)
  // Windows: npm ist ein .cmd-Skript und läuft über die Shell, Argumente mit Leerzeichen quoten
  if (win) args = args.map((a) => (/\s/.test(a) ? `"${a}"` : a))
  return execFileSync(cmd, args, { cwd, stdio: ['ignore', 'pipe', 'inherit'], shell: win, encoding: 'utf8' })
}

try {
  const pack = (ws) => JSON.parse(run('npm', ['pack', '-w', ws, '--json', '--pack-destination', work], repo))[0]
  const kit = pack('blog-cms-theme-kit')
  const create = pack('create-blog-cms-theme')
  for (const [p, must] of [[kit, ['dist/index.js', 'dist/index.d.ts', 'bin/blog-cms-theme.mjs']], [create, ['index.mjs', 'template/theme.json', 'template/_gitignore']]]) {
    const files = p.files.map((f) => f.path)
    for (const f of must) if (!files.includes(f)) throw new Error(`${p.name}: ${f} fehlt im Paket`)
    console.log(`  ${p.name}@${p.version}: ${p.files.length} Dateien, ${Math.round(p.size / 1024)} KB`)
  }

  run('npm', ['exec', '--yes', '--package', join(work, create.filename), '--', 'create-blog-cms-theme', 'smoke-theme', '--name', 'Smoke Test'], work)
  const theme = join(work, 'smoke-theme')
  for (const f of ['.gitignore', 'theme.json', 'README.md']) if (!existsSync(join(theme, f))) throw new Error(`${f} fehlt im Theme`)
  const manifest = JSON.parse(readFileSync(join(theme, 'theme.json'), 'utf8'))
  if (manifest.id !== 'smoke-theme' || manifest.name !== 'Smoke Test') throw new Error('theme.json nicht angepasst')
  if (readFileSync(join(theme, 'vite.config.ts'), 'utf8').includes('source')) throw new Error('Workspace-Einstellung in der Vorlage')

  // Kit noch nicht auf npm: gepacktes Kit verwenden
  const pkgPath = join(theme, 'package.json')
  const pkg = JSON.parse(readFileSync(pkgPath, 'utf8'))
  pkg.dependencies['blog-cms-theme-kit'] = `file:${join(work, kit.filename)}`
  writeFileSync(pkgPath, JSON.stringify(pkg, null, 2))

  run('npm', ['install', '--no-audit', '--no-fund'], theme)
  run('npm', ['run', 'lint'], theme)
  run('npm', ['run', 'package'], theme)
  if (!existsSync(join(theme, 'release', 'smoke-theme-0.1.0.zip'))) throw new Error('ZIP fehlt')
  console.log('\n✔ Theme außerhalb des Repositorys angelegt, gebaut und gepackt')
} finally {
  rmSync(work, { recursive: true, force: true })
}
