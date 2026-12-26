import { execSync } from 'node:child_process'

const wrapper = process.platform === 'win32' ? 'mvnw.cmd' : 'sh mvnw'
execSync(`${wrapper} -Preview -DskipTests clean package`, { cwd: 'backend', stdio: 'inherit' })
