# DentalCare - start the whole platform on one Windows machine (S5 validation)
# Eureka -> the 6 business services -> API Gateway, then a smoke test through the Gateway.
#
# Usage (PowerShell, from the repository root):
#   powershell -ExecutionPolicy Bypass -File scripts\start-all.ps1
#   powershell -ExecutionPolicy Bypass -File scripts\stop-all.ps1
#
# Prerequisites: Java 17, MySQL on 3306 (odontogramme-actes, suivi-postoperatoire),
# PostgreSQL on 5432 (laboratoire-protheses). The H2 services need nothing.
#
# Machine-specific settings (optional, set them before running the script):
#   $env:GATEWAY_PORT      Gateway port if 8080 is taken (Oracle XE uses 8080)
#   $env:SUIVI_DB_URL / $env:SUIVI_DB_USER / $env:SUIVI_DB_PASSWORD   suivi-postoperatoire MySQL
#   $env:LABO_DB_USER / $env:LABO_DB_PASSWORD                         laboratoire-protheses PostgreSQL
# Output is plain ASCII on purpose (Windows PowerShell 5.1 and accents do not mix well).

$ErrorActionPreference = "Stop"
$Root = Split-Path -Parent $PSScriptRoot
$Backend = Join-Path $Root "Backend"
$LogDir = Join-Path $env:TEMP "dentalcare-logs"
New-Item -ItemType Directory -Force -Path $LogDir | Out-Null

function Test-PortInUse([int]$Port) {
    return $null -ne (Get-NetTCPConnection -LocalPort $Port -State Listen -ErrorAction SilentlyContinue)
}

function Start-DentalService([string]$Name, [int]$Port, [hashtable]$ExtraEnv = @{}) {
    if (Test-PortInUse $Port) {
        Write-Host "[skip]  $Name : port $Port already in use (already running?)"
        return
    }
    $dir = Join-Path $Backend $Name
    # Environment variables only for this service: set, start, then remove
    foreach ($k in $ExtraEnv.Keys) { Set-Item -Path "Env:$k" -Value $ExtraEnv[$k] }
    $p = Start-Process -FilePath (Join-Path $dir "mvnw.cmd") -ArgumentList "-q", "spring-boot:run" `
        -WorkingDirectory $dir -WindowStyle Hidden -PassThru `
        -RedirectStandardOutput (Join-Path $LogDir "$Name.log") `
        -RedirectStandardError (Join-Path $LogDir "$Name.err.log")
    foreach ($k in $ExtraEnv.Keys) { Remove-Item -Path "Env:$k" -ErrorAction SilentlyContinue }
    Set-Content -Path (Join-Path $LogDir "$Name.pid") -Value $p.Id
    Write-Host "[start] $Name on port $Port (pid $($p.Id))"
}

function Wait-Healthy([string]$Name, [int]$Port, [int]$TimeoutSec = 240) {
    $deadline = (Get-Date).AddSeconds($TimeoutSec)
    while ((Get-Date) -lt $deadline) {
        try {
            $r = Invoke-WebRequest -UseBasicParsing -TimeoutSec 3 "http://127.0.0.1:$Port/actuator/health"
            if ($r.StatusCode -eq 200) { Write-Host "[ok]    $Name is UP"; return $true }
        } catch { }
        Start-Sleep -Seconds 2
    }
    Write-Host "[FAIL]  $Name did not start in $TimeoutSec s - see $LogDir\$Name.log" -ForegroundColor Red
    return $false
}

# ---------- Gateway port ----------
$GatewayPort = if ($env:GATEWAY_PORT) { [int]$env:GATEWAY_PORT } else { 8080 }
if ((Test-PortInUse $GatewayPort) -and -not (Get-NetTCPConnection -LocalPort $GatewayPort -State Listen |
        Where-Object { (Get-Process -Id $_.OwningProcess).ProcessName -eq "java" })) {
    $owner = (Get-Process -Id (Get-NetTCPConnection -LocalPort $GatewayPort -State Listen | Select-Object -First 1).OwningProcess).ProcessName
    Write-Host "[warn]  Port $GatewayPort is used by '$owner'. The Gateway will use port 8090 instead." -ForegroundColor Yellow
    if ($owner -eq "TNSLSNR") {
        Write-Host "        It is the Oracle listener. To free 8080 for the demo, in an ADMIN PowerShell run:" -ForegroundColor Yellow
        Write-Host "        Stop-Service OracleXETNSListener" -ForegroundColor Yellow
    }
    $GatewayPort = 8090
}

# ---------- 1. Eureka ----------
Start-DentalService "eureka-server" 8761
if (-not (Wait-Healthy "eureka-server" 8761)) { exit 1 }

# ---------- 2. Business services (started in parallel) ----------
Start-DentalService "dossier-medical" 8081
Start-DentalService "plan-traitement" 8082
Start-DentalService "agenda-clinique" 8083
# The service defaults to H2. This script keeps the MySQL database the Windows demo expects.
$odontoUrl = if ($env:ODONTOGRAMME_DB_URL) { $env:ODONTOGRAMME_DB_URL } else {
    "jdbc:mysql://127.0.0.1:3306/odontogramme_actes?createDatabaseIfNotExist=true&useSSL=false&allowPublicKeyRetrieval=true&serverTimezone=UTC" }
$odontoUser = if ($env:ODONTOGRAMME_DB_USER) { $env:ODONTOGRAMME_DB_USER } else { "dentalcare" }
$odontoPwd = if ($null -ne $env:ODONTOGRAMME_DB_PASSWORD) { $env:ODONTOGRAMME_DB_PASSWORD } else { "change-me-mysql" }
Start-DentalService "odontogramme-actes" 8084 @{ ODONTOGRAMME_DB_URL = $odontoUrl; ODONTOGRAMME_DB_USER = $odontoUser; ODONTOGRAMME_DB_PASSWORD = $odontoPwd }
$labo = @{}
if ($env:LABO_DB_USER) { $labo["LABO_DB_USER"] = $env:LABO_DB_USER }
if ($env:LABO_DB_PASSWORD) { $labo["LABO_DB_PASSWORD"] = $env:LABO_DB_PASSWORD }
Start-DentalService "laboratoire-protheses" 8085 $labo
# suivi-postoperatoire reads SPRING_DATASOURCE_URL / DB_USER / DB_PASSWORD (defaults: port 3307, root).
# SPRING_DATASOURCE_URL would override every Spring app, so it is set for this process only.
$suiviUrl = if ($env:SUIVI_DB_URL) { $env:SUIVI_DB_URL } else {
    "jdbc:mysql://127.0.0.1:3306/suivi_postoperatoire?createDatabaseIfNotExist=true&useSSL=false&allowPublicKeyRetrieval=true&serverTimezone=UTC" }
$suiviUser = if ($env:SUIVI_DB_USER) { $env:SUIVI_DB_USER } else { "root" }
$suiviPwd = if ($null -ne $env:SUIVI_DB_PASSWORD) { $env:SUIVI_DB_PASSWORD } else { "" }
Start-DentalService "suivi-postoperatoire" 8086 @{ SPRING_DATASOURCE_URL = $suiviUrl; DB_USER = $suiviUser; DB_PASSWORD = $suiviPwd }

$services = [ordered]@{
    "dossier-medical" = 8081; "plan-traitement" = 8082; "agenda-clinique" = 8083
    "odontogramme-actes" = 8084; "laboratoire-protheses" = 8085; "suivi-postoperatoire" = 8086
}
$up = @{}
foreach ($s in $services.Keys) { $up[$s] = Wait-Healthy $s $services[$s] }

# ---------- 3. API Gateway ----------
Start-DentalService "api-gateway" $GatewayPort @{ GATEWAY_PORT = "$GatewayPort" }
if (-not (Wait-Healthy "api-gateway" $GatewayPort)) { exit 1 }

# ---------- 4. Smoke test through the Gateway (waits for Eureka registration) ----------
Write-Host ""
Write-Host "Smoke test through the Gateway (http://localhost:$GatewayPort):"
$checks = [ordered]@{
    "dossier-medical"       = "/api/dossiers"
    "plan-traitement"       = "/api/actes-catalogue"
    "agenda-clinique"       = "/api/fauteuils"
    "odontogramme-actes"    = "/api/odontogrammes/patient-ahmed"
    "laboratoire-protheses" = "/api/protheses/en-retard"
    "suivi-postoperatoire"  = "/api/protocoles"
}
foreach ($s in $checks.Keys) {
    if (-not $up[$s]) { Write-Host ("  [down] {0,-22} not started" -f $s) -ForegroundColor Red; continue }
    $ok = $false; $code = "-"
    for ($i = 0; $i -lt 30 -and -not $ok; $i++) {   # the Gateway needs a few seconds to see new instances
        try {
            $r = Invoke-WebRequest -UseBasicParsing -TimeoutSec 5 "http://127.0.0.1:$GatewayPort$($checks[$s])"
            $code = $r.StatusCode; $ok = $code -lt 400
        } catch { $code = if ($_.Exception.Response) { [int]$_.Exception.Response.StatusCode } else { "no answer" } }
        if (-not $ok) { Start-Sleep -Seconds 2 }
    }
    $color = if ($ok) { "Green" } else { "Red" }
    Write-Host ("  [{0}] {1,-22} GET {2}" -f $code, $s, $checks[$s]) -ForegroundColor $color
}

Write-Host ""
Write-Host "Eureka : http://localhost:8761"
Write-Host "Gateway: http://localhost:$GatewayPort"
Write-Host "Swagger: http://localhost:<8081..8086>/swagger-ui/index.html"
Write-Host "Logs   : $LogDir"
Write-Host "Stop   : powershell -ExecutionPolicy Bypass -File scripts\stop-all.ps1"
