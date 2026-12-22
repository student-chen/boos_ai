# Deploy / rollback / stop one BossAI service with health gating and automatic rollback on failure.
# Usage:
#   powershell -ExecutionPolicy Bypass -File deploy\ops\deploy-service.ps1 -Service gateway -Version v1.0.0
#   powershell -ExecutionPolicy Bypass -File deploy\ops\deploy-service.ps1 -Service gateway -Version v1.0.0 -EnvFile deploy\env\prod.env
#   powershell -ExecutionPolicy Bypass -File deploy\ops\deploy-service.ps1 -Service gateway -Rollback
#   powershell -ExecutionPolicy Bypass -File deploy\ops\deploy-service.ps1 -Service gateway -Stop
param(
    [Parameter(Mandatory = $true)]
    [ValidateSet('gateway', 'auth', 'user', 'job', 'search', 'resume', 'application', 'im', 'notification', 'payment', 'admin', 'file')]
    [string]$Service,
    [string]$Version = '',
    [string]$JarFile = '',
    [string]$EnvFile = '',
    [string]$JavaOpts = '',
    [int]$HealthTimeoutSec = 120,
    [switch]$Rollback,
    [switch]$Stop
)

. (Join-Path $PSScriptRoot 'common.ps1')

$svc = Get-BossService -Name $Service
$currentDir = Join-Path $script:ReleasesRoot 'current'
$rollbackDir = Join-Path $script:ReleasesRoot "rollback\$Service"

if ($Stop) {
    $n = Stop-BossService -Service $svc
    Write-Host "STOP_OK service=$Service stopped=$n"
    exit 0
}

if ($Rollback) {
    if (-not (Test-Path $rollbackDir)) { Write-Host "ROLLBACK_FAILED service=$Service reason=no_backup_dir"; exit 1 }
    $latest = Get-ChildItem -Path $rollbackDir -Filter '*.jar' -File | Sort-Object Name -Descending | Select-Object -First 1
    if ($null -eq $latest) { Write-Host "ROLLBACK_FAILED service=$Service reason=no_backup_jar"; exit 1 }
    Stop-BossService -Service $svc | Out-Null
    Copy-Item -Path $latest.FullName -Destination $svc.JarPath -Force
    $newPid = Start-BossService -Name $Service -EnvFile $EnvFile -JavaOpts $JavaOpts
    $healthy = Wait-BossHealth -Name $Service -TimeoutSec $HealthTimeoutSec
    if (-not $healthy) {
        Show-BossLogTail -Service $svc -Lines 15
        Write-Host "ROLLBACK_FAILED service=$Service backup=$($latest.Name) health=timeout"
        exit 1
    }
    $hash = (Get-FileHash -Path $svc.JarPath -Algorithm SHA256).Hash.ToLowerInvariant()
    New-Item -ItemType Directory -Path $currentDir -Force | Out-Null
    [pscustomobject]@{
        service    = $Service
        version    = 'rollback'
        backup     = $latest.Name
        sha256     = $hash
        pid        = $newPid
        deployedAt = (Get-Date).ToString('yyyy-MM-ddTHH:mm:ssK')
    } | ConvertTo-Json -Depth 4 | Set-Content -Path (Join-Path $currentDir "$Service.json") -Encoding UTF8
    Write-Host "ROLLBACK_OK service=$Service backup=$($latest.Name) port=$($svc.Port) pid=$newPid sha256=$hash health=UP"
    exit 0
}

if (-not $JarFile) {
    if (-not $Version) { throw 'Version (or JarFile) is required for deploy; use -Rollback or -Stop as needed' }
    $JarFile = Join-Path $script:ReleasesRoot "$Version\jars\$($svc.JarName)"
}
if (-not (Test-Path $JarFile)) { throw "Release jar not found: $JarFile" }

$srcHash = (Get-FileHash -Path $JarFile -Algorithm SHA256).Hash.ToLowerInvariant()
Write-Host "Deploying service=$Service port=$($svc.Port) source=$JarFile sha256=$srcHash"

Stop-BossService -Service $svc | Out-Null

$backupPath = $null
if (Test-Path $svc.JarPath) {
    New-Item -ItemType Directory -Path $rollbackDir -Force | Out-Null
    $curHash = (Get-FileHash -Path $svc.JarPath -Algorithm SHA256).Hash.ToLowerInvariant()
    $stamp = Get-Date -Format 'yyyyMMdd-HHmmss'
    $backupPath = Join-Path $rollbackDir ("{0}-{1}.jar" -f $stamp, $curHash.Substring(0, 8))
    Copy-Item -Path $svc.JarPath -Destination $backupPath -Force
    Write-Host "Backup previous jar -> $backupPath"
}

Copy-Item -Path $JarFile -Destination $svc.JarPath -Force
$newPid = Start-BossService -Name $Service -EnvFile $EnvFile -JavaOpts $JavaOpts
$healthy = Wait-BossHealth -Name $Service -TimeoutSec $HealthTimeoutSec
if (-not $healthy) {
    Write-Host "DEPLOY_FAILED service=$Service health=timeout; attempting auto rollback"
    Show-BossLogTail -Service $svc -Lines 12
    Stop-BossService -Service $svc | Out-Null
    if ($backupPath -and (Test-Path $backupPath)) {
        Copy-Item -Path $backupPath -Destination $svc.JarPath -Force
        $oldPid = Start-BossService -Name $Service
        $oldOk = Wait-BossHealth -Name $Service -TimeoutSec $HealthTimeoutSec
        Write-Host "AUTO_ROLLBACK service=$Service backup=$backupPath pid=$oldPid health=$(if ($oldOk) { 'UP' } else { 'DOWN' })"
    }
    exit 1
}

New-Item -ItemType Directory -Path $currentDir -Force | Out-Null
[pscustomobject]@{
    service    = $Service
    version    = if ($Version) { $Version } else { 'custom' }
    sourceJar  = $JarFile
    sha256     = $srcHash
    backup     = $backupPath
    pid        = $newPid
    deployedAt = (Get-Date).ToString('yyyy-MM-ddTHH:mm:ssK')
} | ConvertTo-Json -Depth 4 | Set-Content -Path (Join-Path $currentDir "$Service.json") -Encoding UTF8

Write-Host "DEPLOY_OK service=$Service version=$Version port=$($svc.Port) pid=$newPid sha256=$srcHash health=UP backup=$backupPath"
