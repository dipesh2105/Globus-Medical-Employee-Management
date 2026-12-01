# Starts the API locally on http://localhost:8080 using settings from Application/.env.
#
#   powershell -ExecutionPolicy Bypass -File Application\backend\start-local.ps1
#
# The jar is copied to backend/run/ first, so later `mvn package` builds never overwrite
# the file a running server is using. Output goes to backend/run/api.log.
$ErrorActionPreference = 'Stop'
$backend = $PSScriptRoot
$envFile = Join-Path $backend '..\.env'
$builtJar = Join-Path $backend 'target\employee-management-api-0.0.1-SNAPSHOT.jar'
$runDir = Join-Path $backend 'run'

if (-not (Test-Path $envFile)) { throw "Missing $envFile - copy .env.example to .env and fill it in." }
if (-not (Test-Path $builtJar)) { throw "Missing $builtJar - run 'mvn package' in Application\backend first." }
if (Get-NetTCPConnection -LocalPort 8080 -State Listen -ErrorAction SilentlyContinue) {
    throw 'Port 8080 is already in use - stop the running API first.'
}

$settings = @{}
foreach ($line in Get-Content $envFile) {
    if ($line -match '^\s*([A-Za-z_][A-Za-z0-9_]*)\s*=(.*)$') { $settings[$Matches[1]] = $Matches[2].Trim() }
}

# Host-side connection: Docker publishes MySQL on localhost:3307.
$env:SPRING_DATASOURCE_URL = "jdbc:mysql://127.0.0.1:3307/$($settings.MYSQL_DATABASE)?useSSL=false&allowPublicKeyRetrieval=true&serverTimezone=UTC"
$env:SPRING_DATASOURCE_USERNAME = $settings.MYSQL_USER
$env:SPRING_DATASOURCE_PASSWORD = $settings.MYSQL_PASSWORD
foreach ($name in 'JWT_SECRET', 'JWT_EXPIRATION_MS', 'CORS_ALLOWED_ORIGINS', 'APP_ADMIN_PASSWORD', 'APP_READONLY_PASSWORD', 'APP_READONLY_ENABLED') {
    if ($settings.ContainsKey($name)) { Set-Item "env:$name" $settings[$name] }
}

New-Item -ItemType Directory -Force $runDir | Out-Null
$jar = Join-Path $runDir 'app.jar'
Copy-Item $builtJar $jar -Force
$log = Join-Path $runDir 'api.log'

$process = Start-Process java -ArgumentList '-jar', "`"$jar`"" -WorkingDirectory $runDir `
    -RedirectStandardOutput $log -RedirectStandardError (Join-Path $runDir 'api-error.log') -WindowStyle Hidden -PassThru
"API starting (PID $($process.Id)); log: $log"
