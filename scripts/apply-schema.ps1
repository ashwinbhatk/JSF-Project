$ErrorActionPreference = 'Stop'
$repoRoot = Split-Path -Parent $PSScriptRoot
Push-Location $repoRoot
try {
    # Java loads .env directly; no database CLI or shell evaluation is required.
    & mvn -B -ntp -f idp-server/pom.xml '-DskipTests' compile exec:java
    if ($LASTEXITCODE -ne 0) {
        throw 'Schema application failed. Check the Maven output.'
    }
}
finally {
    Pop-Location
}
