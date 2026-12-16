param(
    [switch]$DatabaseOnly,
    [string]$MySqlBin = 'C:\Program Files\MySQL\MySQL Server 8.0\bin'
)
#requires -Version 7.0
$ErrorActionPreference = 'Stop'
$projectRoot = Split-Path $PSScriptRoot -Parent
$localRoot = Join-Path $projectRoot '.local'
# MySQL 8 的 mysqld 在 datadir 含非 ASCII 字符时会直接拒绝启动（例如项目放在中文路径下）。
# 这种情况下把数据目录挪到 %LOCALAPPDATA% 的纯 ASCII 路径，其余文件仍留在 .local。
$dataPath = Join-Path $localRoot 'mysql-data'
if ($projectRoot -match '[^\x00-\x7F]') {
    $dataPath = Join-Path $env:LOCALAPPDATA 'shihui-local/mysql-data'
    Write-Host "Project path contains non-ASCII characters; MySQL data directory moved to $dataPath"
}
$credentialsPath = Join-Path $localRoot 'db-env.ps1'
New-Item -ItemType Directory -Force $localRoot | Out-Null
New-Item -ItemType Directory -Force (Split-Path $dataPath -Parent) | Out-Null
if (-not (Test-Path (Join-Path $mysqlBin 'mysqld.exe'))) { throw 'MySQL 8.0 is required. Update mysqlBin in scripts/start-local.ps1 for your installation.' }
if (-not (Test-Path $credentialsPath)) {
    if (Test-Path $dataPath) { throw 'Existing local database has no credentials file. Restore .local/db-env.ps1 before continuing.' }
    $appPassword = [Convert]::ToHexString([Security.Cryptography.RandomNumberGenerator]::GetBytes(24))
    $rootPassword = [Convert]::ToHexString([Security.Cryptography.RandomNumberGenerator]::GetBytes(24))
    $demoPassword = [Convert]::ToHexString([Security.Cryptography.RandomNumberGenerator]::GetBytes(12))
    $settings = @"
`$env:DB_URL = 'jdbc:mysql://127.0.0.1:3307/shihui?useUnicode=true&characterEncoding=UTF-8&serverTimezone=Asia/Shanghai'
`$env:DB_USERNAME = 'shihui'
`$env:DB_PASSWORD = '$appPassword'
`$env:SEED_DEMO = 'true'
`$env:DEMO_PASSWORD = '$demoPassword'
"@
    [IO.File]::WriteAllText($credentialsPath, $settings)
    [IO.File]::WriteAllText((Join-Path $localRoot 'mysql-root.txt'), $rootPassword)
    & (Join-Path $mysqlBin 'mysqld.exe') --initialize-insecure "--basedir=$([IO.Path]::GetDirectoryName($mysqlBin))" "--datadir=$dataPath" '--log-error=initialize.log'
    if ($LASTEXITCODE -ne 0) { throw 'MySQL initialization failed. See .local/mysql-data/initialize.log.' }
    $sql = @"
CREATE DATABASE IF NOT EXISTS shihui CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
CREATE DATABASE IF NOT EXISTS shihui_test CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
CREATE USER IF NOT EXISTS 'shihui'@'127.0.0.1' IDENTIFIED BY '$appPassword';
GRANT ALL PRIVILEGES ON shihui.* TO 'shihui'@'127.0.0.1';
GRANT ALL PRIVILEGES ON shihui_test.* TO 'shihui'@'127.0.0.1';
ALTER USER 'root'@'localhost' IDENTIFIED BY '$rootPassword';
"@
    $initFile = Join-Path $localRoot 'mysql-init.sql'
    [IO.File]::WriteAllText($initFile, $sql, [Text.UTF8Encoding]::new($false))
    $mysqlArgs = @("--basedir=$([IO.Path]::GetDirectoryName($mysqlBin))", "--datadir=$dataPath", '--port=3307', '--bind-address=127.0.0.1', '--mysqlx=0', '--log-error=server.log', "--init-file=$initFile")
    Start-Process (Join-Path $mysqlBin 'mysqld.exe') -ArgumentList ($mysqlArgs | ForEach-Object { '"' + $_ + '"' }) -WindowStyle Hidden
} else {
    . $credentialsPath
    $listener = Get-NetTCPConnection -LocalPort 3307 -State Listen -ErrorAction SilentlyContinue
    if (-not $listener) {
        $mysqlArgs = @("--basedir=$([IO.Path]::GetDirectoryName($mysqlBin))", "--datadir=$dataPath", '--port=3307', '--bind-address=127.0.0.1', '--mysqlx=0', '--log-error=server.log')
        Start-Process (Join-Path $mysqlBin 'mysqld.exe') -ArgumentList ($mysqlArgs | ForEach-Object { '"' + $_ + '"' }) -WindowStyle Hidden
    }
}
. $credentialsPath
$env:MYSQL_PWD = $env:DB_PASSWORD
try {
    $ready = $false
    for ($i = 0; $i -lt 30; $i++) {
        & (Join-Path $mysqlBin 'mysql.exe') --protocol=TCP --host=127.0.0.1 --port=3307 --user=shihui --database=shihui --execute='SELECT 1' 2>$null | Out-Null
        if ($LASTEXITCODE -eq 0) { $ready = $true; break }
        Start-Sleep -Milliseconds 500
    }
    if (-not $ready) { throw 'Local MySQL did not become ready. See .local/mysql-data/server.log.' }
} finally { Remove-Item Env:MYSQL_PWD -ErrorAction SilentlyContinue }
$initFile = Join-Path $localRoot 'mysql-init.sql'
if (Test-Path $initFile) { Remove-Item -LiteralPath $initFile }
Write-Host 'Local MySQL ready: 127.0.0.1:3307 / shihui'
if ($DatabaseOnly) { return }
$apiPort = if ($env:API_PORT) { [int]$env:API_PORT } else { 8080 }
$healthUrl = "http://127.0.0.1:$apiPort/api/health"
if (-not (Get-NetTCPConnection -LocalPort $apiPort -State Listen -ErrorAction SilentlyContinue)) {
    $backendRoot = Join-Path $projectRoot 'backend'
    $jarPath = Join-Path $backendRoot 'target/shihui-api-0.2.0.jar'
    if (-not (Test-Path $jarPath)) { throw 'Build backend first: cd backend; .\mvnw.cmd package' }
    Start-Process java -ArgumentList @('-jar', ('"' + $jarPath + '"')) -WorkingDirectory $backendRoot -WindowStyle Hidden -RedirectStandardOutput (Join-Path $localRoot 'api.log') -RedirectStandardError (Join-Path $localRoot 'api-error.log')
}
$healthy = $false
for ($i = 0; $i -lt 40; $i++) {
    try {
        $health = Invoke-RestMethod $healthUrl -TimeoutSec 2
        if ($health.status -eq 'ok' -and $health.database -eq 'connected') { $healthy = $true; break }
    } catch { Start-Sleep -Milliseconds 500 }
}
if (-not $healthy) { throw 'Backend did not become ready. See .local/api.log and .local/api-error.log.' }
Write-Host "Backend ready: $healthUrl"
Write-Host 'Start the frontend with npm run dev.'
