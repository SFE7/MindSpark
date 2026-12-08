$ErrorActionPreference = "Stop"

$projectRoot = (Resolve-Path (Join-Path $PSScriptRoot "..")).Path
$composeFile = Join-Path $projectRoot "docker-compose.yml"
$overrideFile = Join-Path $env:TEMP "mindspark-eureka-host-override.yml"

$override = @'
services:
  ai-service:
    environment:
      EUREKA_INSTANCE_IP_ADDRESS: host.docker.internal
  subscription-service:
    environment:
      EUREKA_INSTANCE_IP_ADDRESS: host.docker.internal
  session-service:
    environment:
      EUREKA_INSTANCE_IP_ADDRESS: host.docker.internal
  media-service:
    environment:
      EUREKA_INSTANCE_IP_ADDRESS: host.docker.internal
  notification-service:
    environment:
      EUREKA_INSTANCE_IP_ADDRESS: host.docker.internal
'@

Set-Content -Path $overrideFile -Value $override -Encoding ASCII

Push-Location $projectRoot
try {
    $previousErrorActionPreference = $ErrorActionPreference
    $ErrorActionPreference = "Continue"
    & docker compose -f $composeFile -f $overrideFile up --build -d
    $composeExitCode = $LASTEXITCODE
    $ErrorActionPreference = $previousErrorActionPreference
    if ($composeExitCode -ne 0) {
        throw "Docker Compose failed to start the MindSpark stack."
    }
}
finally {
    $ErrorActionPreference = $previousErrorActionPreference
    Pop-Location
    if (Test-Path $overrideFile) {
        Remove-Item -Path $overrideFile -Force
    }
}

$probes = @(
    @{ Name = "Keycloak"; Url = "http://localhost:8180/realms/mindspark/.well-known/openid-configuration" },
    @{ Name = "Eureka"; Url = "http://localhost:8761/eureka/apps" },
    @{ Name = "Config Server"; Url = "http://localhost:8888/mindspark-backend/default" },
    @{ Name = "Gateway"; Url = "http://localhost:8080/actuator/health" },
    @{ Name = "Backend"; Url = "http://localhost:8082/actuator/health" },
    @{ Name = "AI service"; Url = "http://localhost:8081/actuator/health" },
    @{ Name = "Subscription service"; Url = "http://localhost:8083/actuator/health" },
    @{ Name = "Session service"; Url = "http://localhost:8084/api/sessions/health" },
    @{ Name = "Media service"; Url = "http://localhost:8085/actuator/health" },
    @{ Name = "Notification service"; Url = "http://localhost:8086/api/notifications/health" }
)

$pending = @($probes)
$deadline = (Get-Date).AddMinutes(5)
while ($pending.Count -gt 0 -and (Get-Date) -lt $deadline) {
    $remaining = @()
    foreach ($probe in $pending) {
        try {
            $response = Invoke-WebRequest -Uri $probe.Url -UseBasicParsing -TimeoutSec 5
            if ($response.StatusCode -eq 200) {
                Write-Host "$($probe.Name) is ready."
            }
            else {
                $remaining += $probe
            }
        }
        catch {
            Write-Verbose "$($probe.Name) readiness probe failed: $($_.Exception.Message)"
            $remaining += $probe
        }
    }
    $pending = $remaining
    if ($pending.Count -gt 0) {
        Start-Sleep -Seconds 5
    }
}

if ($pending.Count -gt 0) {
    $names = ($pending | ForEach-Object { $_.Name }) -join ", "
    throw "Readiness timed out for: $names"
}

Write-Host "MindSpark is ready. Open http://localhost:8080 or run .\postman\run-tests.ps1."
