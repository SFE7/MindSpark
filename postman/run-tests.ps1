$ErrorActionPreference = 'Stop'

$collection = Join-Path $PSScriptRoot 'MindSpark.postman_collection.json'
$environment = Join-Path $PSScriptRoot 'MindSpark.local.postman_environment.json'

if (-not (Test-Path $collection)) {
    throw "Postman collection not found: $collection"
}
if (-not (Test-Path $environment)) {
    throw "Postman environment not found: $environment"
}

Write-Host 'Running MindSpark Postman collection with Newman...'
Push-Location $PSScriptRoot
try {
    $newmanArgs = @(
        '--yes',
        'newman',
        'run',
        $collection,
        '--environment',
        $environment,
        '--reporters',
        'cli'
    )
    $previousErrorActionPreference = $ErrorActionPreference
    $ErrorActionPreference = 'Continue'
    & npx @newmanArgs
    $exitCode = $LASTEXITCODE
    $ErrorActionPreference = $previousErrorActionPreference
}
finally {
    $ErrorActionPreference = $previousErrorActionPreference
    Pop-Location
}

if ($exitCode -eq 0) {
    Write-Host 'PASS: Newman completed with no failed requests or assertions.'
}
else {
    Write-Host "FAIL: Newman exited with code $exitCode."
}

exit $exitCode
