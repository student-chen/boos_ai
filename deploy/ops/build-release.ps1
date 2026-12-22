# Build backend modules offline and stage a versioned release with SHA-256 manifest.
# Usage:
#   powershell -ExecutionPolicy Bypass -File deploy\ops\build-release.ps1 -Version v1.0.0
#   powershell -ExecutionPolicy Bypass -File deploy\ops\build-release.ps1 -Version v1.0.0 -Modules boss-job,boss-search
#   powershell -ExecutionPolicy Bypass -File deploy\ops\build-release.ps1 -Version v1.0.0 -SkipBuild   # stage existing target jars
param(
    [Parameter(Mandatory = $true)][string]$Version,
    [string[]]$Modules = @(),
    [switch]$SkipBuild
)

. (Join-Path $PSScriptRoot 'common.ps1')

if ($Version -notmatch '^[A-Za-z0-9._-]+$') {
    throw "Invalid version '$Version' (allowed: letters, digits, . _ -)"
}

$allServiceModules = @(Get-BossServiceNames | ForEach-Object { "boss-$_" })
$Modules = @($Modules | ForEach-Object { $_ -split ',' } | ForEach-Object { $_.Trim() } | Where-Object { $_ -ne '' })
if ($Modules.Count -eq 0) { $Modules = $allServiceModules }
foreach ($m in $Modules) {
    if ($allServiceModules -notcontains $m) {
        throw "Unknown module '$m'. Allowed: $($allServiceModules -join ', ')"
    }
}

$releaseRoot = Join-Path $script:ReleasesRoot $Version
$jarDir = Join-Path $releaseRoot 'jars'
New-Item -ItemType Directory -Path $jarDir -Force | Out-Null

if (-not $SkipBuild) {
    if (-not (Test-Path $script:MvnCmd)) { throw "Maven not found: $($script:MvnCmd)" }
    $env:JAVA_HOME = $script:JavaHome
    $env:MAVEN_OPTS = '-Xmx512m'
    Write-Host "Maven offline build: $($Modules -join ',')"
    $mvnArgs = @('-q', '-o', '-DskipTests', '-pl', ($Modules -join ','), 'package')
    Push-Location $script:BackendRoot
    try {
        & $script:MvnCmd @mvnArgs
        $mvnExit = $LASTEXITCODE
    } finally {
        Pop-Location
    }
    if ($mvnExit -ne 0) { throw "Maven build failed with exit code $mvnExit" }
}

$jars = @()
foreach ($m in $Modules) {
    $jarName = "$m-1.0.0.jar"
    $targetJar = Join-Path (Join-Path (Join-Path $script:BackendRoot $m) 'target') $jarName
    if (-not (Test-Path $targetJar)) { throw "Target jar not found: $targetJar" }
    $dest = Join-Path $jarDir $jarName
    Copy-Item -Path $targetJar -Destination $dest -Force
    $hash = (Get-FileHash -Path $dest -Algorithm SHA256).Hash.ToLowerInvariant()
    $info = Get-Item $dest
    $jars += [pscustomobject]@{
        module    = $m
        service   = ($m -replace '^boss-', '')
        file      = $jarName
        sizeBytes = [int64]$info.Length
        sha256    = $hash
    }
    Write-Host ("STAGED {0} {1} bytes={2} sha256={3}" -f $m, $jarName, $info.Length, $hash)
}

$manifest = [pscustomobject]@{
    version   = $Version
    createdAt = (Get-Date).ToString('yyyy-MM-ddTHH:mm:ssK')
    skippedBuild = [bool]$SkipBuild
    jars      = $jars
}
$manifestPath = Join-Path $releaseRoot 'manifest.json'
$manifest | ConvertTo-Json -Depth 6 | Set-Content -Path $manifestPath -Encoding UTF8

Write-Host "BUILD_RELEASE_OK version=$Version dir=$releaseRoot jars=$($jars.Count) manifest=$manifestPath"
