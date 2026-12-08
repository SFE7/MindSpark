param(
    [ValidateSet("Stop", "Start")]
    [string]$Action = "Stop"
)

$ErrorActionPreference = "Stop"
$projectRoot = (Resolve-Path (Join-Path $PSScriptRoot "..")).Path

Push-Location $projectRoot
try {
    if ($Action -eq "Stop") {
        & docker compose stop ai-service
        if ($LASTEXITCODE -ne 0) {
            throw "Could not stop ai-service."
        }
        Write-Host "ai-service is stopped. Run Postman requests 06.1-06.7 to demonstrate the Gateway fallback."
    }
    else {
        & docker compose start ai-service
        if ($LASTEXITCODE -ne 0) {
            throw "Could not start ai-service."
        }

        $deadline = (Get-Date).AddMinutes(3)
        $ready = $false
        while (-not $ready -and (Get-Date) -lt $deadline) {
            try {
                $response = Invoke-WebRequest -Uri "http://localhost:8081/actuator/health" -UseBasicParsing -TimeoutSec 5
                if ($response.StatusCode -eq 200) {
                    $ready = $true
                }
            }
            catch {
                Write-Verbose "AI readiness probe failed: $($_.Exception.Message)"
            }
            if (-not $ready) {
                Start-Sleep -Seconds 5
            }
        }

        if (-not $ready) {
            throw "Timed out waiting for ai-service to become ready."
        }
        Write-Host "ai-service is ready again."
    }
}
finally {
    Pop-Location
}
