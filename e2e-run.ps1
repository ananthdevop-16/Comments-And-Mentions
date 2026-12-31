$ErrorActionPreference = "Stop"
$root = $PSScriptRoot
$keyDir = Join-Path $env:TEMP "e2e-jwt-keys"
New-Item -ItemType Directory -Force -Path $keyDir | Out-Null
$pubFile = Join-Path $keyDir "public.pem"
$privFile = Join-Path $keyDir "private.pem"

# Generate 2048-bit RSA keys via Java/keytool or openssl if not present
if (!(Test-Path $pubFile) -or !(Test-Path $privFile)) {
    $ErrorActionPreference = "Continue"
    & openssl genpkey -algorithm RSA -out $privFile -pkeyopt rsa_keygen_bits:2048 *> $null
    & openssl rsa -pubout -in $privFile -out $pubFile *> $null
    $ErrorActionPreference = "Stop"
}

$pubUri = "file:///" + ($pubFile -replace "\\", "/")
$privUri = "file:///" + ($privFile -replace "\\", "/")

$backendProc = $null
$frontendProc = $null

try {
    Write-Host "Starting Spring Boot E2E backend..."
    $backendArgs = "spring-boot:run -Dspring-boot.run.profiles=e2e -Dspring-boot.run.arguments=`"--app.jwt.public-key=$pubUri --app.jwt.private-key=$privUri`""
    $backendProc = Start-Process -FilePath "$root\server\mvnw.cmd" -ArgumentList $backendArgs -WorkingDirectory "$root\server" -PassThru -NoNewWindow

    $deadline = (Get-Date).AddSeconds(90)
    $ready = $false
    while ((Get-Date) -lt $deadline) {
        try {
            $resp = Invoke-RestMethod -Uri "http://127.0.0.1:8080/actuator/health" -TimeoutSec 2
            if ($resp.status -eq "UP") { $ready = $true; break }
        } catch {}
    }
    if (-not $ready) { throw "Backend did not become ready within 90s" }
    Write-Host "Backend is UP."

    Write-Host "Starting Vite frontend on port 5174..."
    $frontendProc = Start-Process -FilePath "npm.cmd" -ArgumentList "run dev -- --port 5174 --bypass-lock" -WorkingDirectory "$root\client" -PassThru -NoNewWindow

    $deadline = (Get-Date).AddSeconds(30)
    $feReady = $false
    while ((Get-Date) -lt $deadline) {
        try {
            $r = Invoke-WebRequest -Uri "http://localhost:5174" -UseBasicParsing -TimeoutSec 2
            if ($r.StatusCode -eq 200) { $feReady = $true; break }
        } catch {}
    }
    if (-not $feReady) { throw "Frontend did not become ready within 30s" }
    Write-Host "Frontend is UP."

    $env:E2E_BASE_URL = "http://localhost:5174"

    for ($i = 1; $i -le 3; $i++) {
        Write-Host "=== E2E Run $i of 3 ==="
        $env:PLAYWRIGHT_HTML_OUTPUT_DIR = "playwright-report-run$i"
        Push-Location "$root\client"
        & npx playwright test
        $code = $LASTEXITCODE
        Pop-Location
        if ($code -ne 0) { throw "E2E Run $i failed with exit code $code" }
    }
    Write-Host "All 3 consecutive E2E runs PASSED!"
} finally {
    if ($frontendProc -and !$frontendProc.HasExited) { Stop-Process -Id $frontendProc.Id -Force -ErrorAction SilentlyContinue }
    if ($backendProc -and !$backendProc.HasExited) { Stop-Process -Id $backendProc.Id -Force -ErrorAction SilentlyContinue }
}
