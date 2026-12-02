# DentalCare - test Eureka and the API Gateway (run after scripts\start-all.ps1)
#   powershell -ExecutionPolicy Bypass -File scripts\test-eureka-gateway.ps1
#   powershell -ExecutionPolicy Bypass -File scripts\test-eureka-gateway.ps1 -Gateway 8080
# Read-only: it never creates data (the POST test sends an invalid body on purpose).

param([int]$Gateway = 0)

if ($Gateway -eq 0) {   # find the Gateway: 8080, or 8090 when Oracle holds 8080
    $Gateway = 8080
    try { Invoke-WebRequest -UseBasicParsing -TimeoutSec 3 "http://127.0.0.1:8080/actuator/health" | Out-Null } catch { $Gateway = 8090 }
}
$G = "http://127.0.0.1:$Gateway"
$pass = 0; $fail = 0

function Check([string]$label, [bool]$ok, [string]$detail) {
    if ($ok) { $script:pass++; Write-Host ("  [PASS] {0,-52} {1}" -f $label, $detail) -ForegroundColor Green }
    else     { $script:fail++; Write-Host ("  [FAIL] {0,-52} {1}" -f $label, $detail) -ForegroundColor Red }
}

function Get-Status([string]$method, [string]$url, [string]$body = $null) {
    try {
        $p = @{ UseBasicParsing = $true; TimeoutSec = 15; Method = $method; Uri = $url }
        if ($body) { $p.ContentType = "application/json"; $p.Body = $body }
        return (Invoke-WebRequest @p).StatusCode
    } catch {
        if ($_.Exception.Response) { return [int]$_.Exception.Response.StatusCode } else { return 0 }
    }
}

# ---------- 1. Eureka ----------
Write-Host "`n1. Eureka registry (http://localhost:8761)"
$expected = "API-GATEWAY", "DOSSIER-MEDICAL", "PLAN-TRAITEMENT", "AGENDA-CLINIQUE",
            "ODONTOGRAMME-ACTES", "LABORATOIRE-PROTHESES", "SUIVI-POSTOPERATOIRE"
try {
    $apps = (Invoke-RestMethod -TimeoutSec 10 -Headers @{ Accept = "application/json" } "http://127.0.0.1:8761/eureka/apps").applications.application
    foreach ($name in $expected) {
        $app = $apps | Where-Object { $_.name -eq $name }
        $inst = @($app.instance)
        $status = if ($app) { ($inst | ForEach-Object { "$($_.status) $($_.hostName):$($_.port.'$')" }) -join ", " } else { "not registered" }
        Check "$name registered" ($null -ne $app -and $inst[0].status -eq "UP") $status
    }
} catch { Check "Eureka answers" $false $_.Exception.Message }

# ---------- 2. Every Gateway route reaches its service (found by name in Eureka: lb://service) ----------
Write-Host "`n2. Gateway routes ($G -> lb://<service> via Eureka)"
$routes = [ordered]@{
    "/api/dossiers"                    = "dossier-medical"
    "/api/actes-catalogue"             = "plan-traitement"
    "/api/plans"                       = "plan-traitement"
    "/api/fauteuils"                   = "agenda-clinique"
    "/api/liste-attente"               = "agenda-clinique"
    "/api/odontogrammes/patient-ahmed" = "odontogramme-actes"
    "/api/actes?patientId=patient-ahmed" = "odontogramme-actes"
    "/api/ordonnances?patientId=patient-ahmed" = "odontogramme-actes"
    "/api/protheses/en-retard"         = "laboratoire-protheses"
    "/api/protocoles"                  = "suivi-postoperatoire"
    "/api/suivis/alertes"              = "suivi-postoperatoire"
}
foreach ($path in $routes.Keys) {
    $code = Get-Status "GET" "$G$path"
    Check "GET $path" ($code -ge 200 -and $code -lt 300) "$code -> $($routes[$path])"
}

# ---------- 3. Requests with a body, errors and path variables pass through unchanged ----------
Write-Host "`n3. Gateway forwards bodies, path variables and error codes"
$code = Get-Status "POST" "$G/api/actes" "{}"
Check "POST /api/actes with empty body -> 400 from service" ($code -eq 400) "$code"
$code = Get-Status "GET" "$G/api/odontogrammes/patient-ahmed/dents/46/historique"
Check "GET /api/odontogrammes/patient-ahmed/dents/46/historique" ($code -eq 200) "$code"
$code = Get-Status "GET" "$G/api/actes/999999"
Check "GET /api/actes/999999 -> 404 from service" ($code -eq 404) "$code"
$code = Get-Status "PUT" "$G/api/actes/1" "{}"
Check "PUT /api/actes/1 -> 405 (append-only history)" ($code -eq 405) "$code"

# ---------- 4. Paths with no route are rejected by the Gateway itself ----------
Write-Host "`n4. Unknown path"
$code = Get-Status "GET" "$G/api/inconnu"
Check "GET /api/inconnu -> 404 (no route)" ($code -eq 404) "$code"

# ---------- 5. Same answer through the Gateway as directly on the service ----------
Write-Host "`n5. Gateway answer = direct answer"
try {
    $viaGw = Invoke-RestMethod -TimeoutSec 15 "$G/api/odontogrammes/patient-ahmed"
    $direct = Invoke-RestMethod -TimeoutSec 15 "http://127.0.0.1:8084/api/odontogrammes/patient-ahmed"
    $a = ($viaGw.dents | ForEach-Object { "$($_.dent)=$($_.etat)" }) -join ","
    $b = ($direct.dents | ForEach-Object { "$($_.dent)=$($_.etat)" }) -join ","
    Check "odontogram via :$Gateway equals direct :8084" ($a -eq $b) "32 teeth compared"
} catch { Check "odontogram via Gateway" $false $_.Exception.Message }

Write-Host ""
$color = if ($fail -eq 0) { "Green" } else { "Red" }
Write-Host "Result: $pass passed, $fail failed" -ForegroundColor $color
