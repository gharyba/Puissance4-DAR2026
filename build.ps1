$ErrorActionPreference = 'Stop'
Push-Location $PSScriptRoot
try {
    & mvn -q package dependency:copy-dependencies -DoutputDirectory=target/dependency
    if ($LASTEXITCODE -ne 0) { throw 'La compilation Maven a échoué.' }
    Write-Output 'Compilation réussie : target/classes et target/dependency'
} finally {
    Pop-Location
}
