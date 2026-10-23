import { spawnSync } from 'node:child_process'
import { copyFileSync, existsSync, mkdirSync, mkdtempSync, readFileSync, rmSync, writeFileSync } from 'node:fs'
import { createHash } from 'node:crypto'
import { homedir, tmpdir } from 'node:os'
import { join } from 'node:path'

const supported = ['toast', 'baguette', 'croissant', 'bagel']
const selected = process.argv.slice(2)
const foods = selected.length ? [...new Set(selected)] : supported
if (foods.some(food => !supported.includes(food))) throw new Error('Unknown food mascot')
const skillDir = process.env.MASCOT_SKILL_DIR ?? join(homedir(), '.agents', 'skills', 'page-mascot')
const python = process.env.PYTHON ?? 'python'
if (!existsSync(join(skillDir, 'scripts', 'verify.py'))) {
  throw new Error('Install page-mascot or set MASCOT_SKILL_DIR to its directory.')
}
function run(command, args, env = process.env) {
  const result = spawnSync(command, args, { stdio: 'inherit', env })
  if (result.error) throw result.error
  if (result.status !== 0) throw new Error(`${command} failed with exit code ${result.status}`)
}
const manifestPath = 'src/auth/mascot-assets.json'
const assets = existsSync(manifestPath) ? JSON.parse(readFileSync(manifestPath, 'utf8')) : {}
const staging = mkdtempSync(join(tmpdir(), 'shihui-mascots-'))
const stagedEnv = { ...process.env, MASCOT_DEST: staging }
const digest = file => createHash('sha256').update(readFileSync(file)).digest('hex').slice(0, 12)
try {
  run(process.execPath, ['scripts/draw-food-mascots.mjs', ...foods])
  for (const food of foods) {
    run(python, [join(skillDir, 'scripts', 'screen.py'), `characters/${food}/directions.png`, `characters/${food}/reactions.png`])
    // Keep served files intact until both sheets have built and passed verification.
    run(python, ['scripts/pack-food-mascots.py', food], stagedEnv)
    run(python, [join(skillDir, 'scripts', 'verify.py'), food], stagedEnv)
  }
  mkdirSync('public/mascots', { recursive: true })
  for (const food of foods) {
    assets[food] = {}
    for (const sheet of ['directions', 'reactions']) {
      const source = join(staging, `${food}-${sheet}.webp`)
      const hash = digest(source)
      const file = `${food}-${sheet}.${hash}.webp`
      const target = join('public/mascots', file)
      // Immutable names avoid Windows locks on old assets and stale browser caches.
      if (!existsSync(target)) copyFileSync(source, target)
      if (digest(target) !== hash) throw new Error(`Atlas verification failed: ${file}`)
      assets[food][sheet] = `/mascots/${file}`
    }
  }
  if (supported.some(food => !assets[food]?.directions || !assets[food]?.reactions)) {
    throw new Error('Missing mascot assets. Run the full mascots:build command.')
  }
  // Publish a single manifest only after every requested direction/reaction pair is ready.
  writeFileSync(manifestPath, JSON.stringify(assets, null, 2) + String.fromCharCode(10))
  console.log('Published matching mascot direction and reaction atlases.')
} finally {
  rmSync(staging, { recursive: true, force: true })
}
