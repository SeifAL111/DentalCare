# DentalCare - stop everything started by scripts\start-all.ps1
# Kills each recorded process together with its child java process.

$LogDir = Join-Path $env:TEMP "dentalcare-logs"
if (-not (Test-Path $LogDir)) { Write-Host "Nothing to stop ($LogDir not found)"; exit 0 }

Get-ChildItem -Path $LogDir -Filter "*.pid" | ForEach-Object {
    $name = $_.BaseName
    $procId = (Get-Content $_.FullName | Select-Object -First 1).Trim()
    taskkill /PID $procId /T /F 2>$null | Out-Null
    if ($LASTEXITCODE -eq 0) { Write-Host "[stop] $name (pid $procId)" } else { Write-Host "[gone] $name (pid $procId)" }
    Remove-Item $_.FullName
}
