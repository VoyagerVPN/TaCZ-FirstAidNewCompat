$ErrorActionPreference = 'Stop'
$ProgressPreference = 'SilentlyContinue'
$projectRoot = $PSScriptRoot
$lock = Get-Content (Join-Path $projectRoot 'dependencies.lock.json') -Raw | ConvertFrom-Json

foreach ($artifact in @($lock.mods)) {
    $destination = Join-Path $projectRoot $artifact.path
    New-Item -ItemType Directory -Force (Split-Path $destination) | Out-Null
    if (!(Test-Path -LiteralPath $destination)) {
        Write-Host "Загрузка $($artifact.path)"
        Invoke-WebRequest -Uri $artifact.url -OutFile "$destination.download" -TimeoutSec 300
        if ((Get-FileHash "$destination.download" -Algorithm $artifact.algorithm).Hash -ne $artifact.hash) {
            throw "Контрольная сумма не совпала: $($artifact.path)"
        }
        Move-Item -LiteralPath "$destination.download" -Destination $destination
    }
    if ((Get-FileHash $destination -Algorithm $artifact.algorithm).Hash -ne $artifact.hash) {
        throw "Повреждён локальный файл: $($artifact.path)"
    }
}

Write-Host 'Локальные зависимости проверены. Сборка (JDK 21): .\gradlew.bat build runGameTestServer'
