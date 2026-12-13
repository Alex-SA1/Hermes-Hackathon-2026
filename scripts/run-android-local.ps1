param(
    [string]$DeviceSerial
)

$ErrorActionPreference = 'Stop'
$repoRoot = Split-Path $PSScriptRoot -Parent
$androidRoot = Join-Path $repoRoot 'android-client'
$sdkProperty = Get-Content (Join-Path $androidRoot 'local.properties') |
    Where-Object { $_ -match '^sdk.dir=' } | Select-Object -First 1
if (-not $sdkProperty) { throw 'Android SDK path is missing from android-client/local.properties.' }
$sdkPath = ($sdkProperty -split '=', 2)[1] -replace '\\:', ':' -replace '\\\\', '\'
$adb = Join-Path $sdkPath 'platform-tools\adb.exe'
if (-not (Test-Path -LiteralPath $adb)) { throw "adb was not found at $adb" }

$connected = @(& $adb devices -l | Select-Object -Skip 1 |
    Where-Object { $_ -match '^\S+\s+device(?:\s|$)' } |
    ForEach-Object { ($_ -split '\s+')[0] })
if ($DeviceSerial) {
    if ($DeviceSerial -notin $connected) { throw "Device $DeviceSerial is not connected." }
    $serial = $DeviceSerial
} elseif ($connected.Count -eq 1) {
    $serial = $connected[0]
} else {
    throw 'Connect one emulator/device, or pass -DeviceSerial when several are connected.'
}

function Test-Backend {
    try {
        $response = Invoke-WebRequest -UseBasicParsing -Uri 'http://127.0.0.1:8080/api/v1/users/me' -TimeoutSec 2
        return $response.StatusCode -eq 200
    } catch {
        $httpResponse = $_.Exception.Response
        return $null -ne $httpResponse -and [int]$httpResponse.StatusCode -eq 401
    }
}

if (-not (Test-Backend)) {
    Push-Location $repoRoot
    try {
        & docker compose up -d postgres
        if ($LASTEXITCODE -ne 0) { throw 'Could not start PostgreSQL with Docker Compose.' }
    } finally { Pop-Location }

    $maven = Get-Command mvn.cmd -ErrorAction SilentlyContinue
    if (-not $maven) { throw 'Maven was not found. Start the backend manually with mvn spring-boot:run.' }
    $logDir = Join-Path $repoRoot '.local'
    New-Item -ItemType Directory -Force -Path $logDir | Out-Null
    Start-Process -FilePath $maven.Source -ArgumentList @('spring-boot:run', '-q') `
        -WorkingDirectory (Join-Path $repoRoot 'backend') -WindowStyle Hidden `
        -RedirectStandardOutput (Join-Path $logDir 'backend.stdout.log') `
        -RedirectStandardError (Join-Path $logDir 'backend.stderr.log') | Out-Null
    $ready = $false
    for ($attempt = 0; $attempt -lt 45; $attempt++) {
        if (Test-Backend) { $ready = $true; break }
        Start-Sleep -Seconds 1
    }
    if (-not $ready) { throw "Backend did not start. Check $logDir for logs." }
}

& $adb -s $serial reverse tcp:8080 tcp:8080
if ($LASTEXITCODE -ne 0) { throw 'Could not forward emulator/device port 8080 to the backend.' }

Push-Location $androidRoot
try {
    & .\gradlew.bat '-PapiBaseUrl=http://127.0.0.1:8080' ':app:installDebug'
    if ($LASTEXITCODE -ne 0) { throw 'Android debug installation failed.' }
} finally { Pop-Location }

& $adb -s $serial shell am start -n com.example.android_client/.MainActivity
if ($LASTEXITCODE -ne 0) { throw 'Could not launch ClemenTime on the device.' }
Write-Host "ClemenTime is connected to the local backend on $serial."
