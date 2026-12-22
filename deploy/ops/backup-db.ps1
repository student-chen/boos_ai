# PostgreSQL logical backup (custom format dump + SHA-256 sidecar + JSON manifest + retention).
# Usage:
#   $env:PGPASSWORD='***'; powershell -ExecutionPolicy Bypass -File deploy\ops\backup-db.ps1
#   powershell -ExecutionPolicy Bypass -File deploy\ops\backup-db.ps1 -IncludeFiles -BackupDir F:\boss_ai\backups\db -KeepDays 30
param(
    [string]$DbHost = '127.0.0.1',
    [int]$Port = 5432,
    [string]$Database = 'postgres',
    [string]$User = 'postgres',
    [string]$Password = '',
    [string]$BackupDir = 'F:\boss_ai\backups\db',
    [int]$KeepDays = 30,
    [switch]$IncludeFiles,
    [string]$FilesRoot = 'F:\boss_ai\data\files'
)

$ErrorActionPreference = 'Stop'
$pgBin = 'D:\postgresql\bin'
$pgDump = Join-Path $pgBin 'pg_dump.exe'
$pgRestore = Join-Path $pgBin 'pg_restore.exe'
$psql = Join-Path $pgBin 'psql.exe'

if (-not (Test-Path $pgDump)) { throw "pg_dump not found: $pgDump" }
if (-not $Password) { $Password = $env:PGPASSWORD }
if (-not $Password) { throw 'PGPASSWORD env var (or -Password) is required' }
$env:PGPASSWORD = $Password
$env:PGCLIENTENCODING = 'UTF8'

New-Item -ItemType Directory -Path $BackupDir -Force | Out-Null
$stamp = Get-Date -Format 'yyyyMMdd-HHmmss'
$dumpName = "boss_ai_${Database}_${stamp}.dump"
$dumpPath = Join-Path $BackupDir $dumpName
$startedAt = (Get-Date).ToString('yyyy-MM-ddTHH:mm:ssK')

& $pgDump -h $DbHost -p $Port -U $User -d $Database -Fc -Z 6 --no-owner --no-privileges -f $dumpPath
if ($LASTEXITCODE -ne 0) { throw "pg_dump failed with exit code $LASTEXITCODE" }
$dumpInfo = Get-Item $dumpPath
if ($dumpInfo.Length -le 0) { throw 'pg_dump produced an empty file' }
$dumpHash = (Get-FileHash -Path $dumpPath -Algorithm SHA256).Hash.ToLowerInvariant()
Set-Content -Path "$dumpPath.sha256" -Value ("{0}  {1}" -f $dumpHash, $dumpName) -Encoding ASCII

$tocLines = 0
try { $tocLines = @(& $pgRestore -l $dumpPath 2>$null).Count } catch { }
$tables = 0
try {
    $t = & $psql -h $DbHost -p $Port -U $User -d $Database -qAt -c "SELECT count(*) FROM information_schema.tables WHERE table_schema LIKE 'boss\_%' AND table_type='BASE TABLE';"
    if ($t) { $tables = [int]($t | Select-Object -First 1) }
} catch { }

$filesZipName = $null
$filesZipHash = $null
$filesCount = 0
if ($IncludeFiles -and (Test-Path $FilesRoot)) {
    $files = @(Get-ChildItem -Path $FilesRoot -Recurse -File -ErrorAction SilentlyContinue)
    $filesCount = $files.Count
    if ($filesCount -gt 0) {
        $filesZipName = "boss_ai_files_${stamp}.zip"
        $zipPath = Join-Path $BackupDir $filesZipName
        Compress-Archive -Path (Join-Path $FilesRoot '*') -DestinationPath $zipPath -Force
        $filesZipHash = (Get-FileHash -Path $zipPath -Algorithm SHA256).Hash.ToLowerInvariant()
        Set-Content -Path "$zipPath.sha256" -Value ("{0}  {1}" -f $filesZipHash, $filesZipName) -Encoding ASCII
    }
}

$manifest = [pscustomobject]@{
    tool          = 'boss-ai-backup-db'
    createdAt     = (Get-Date).ToString('yyyy-MM-ddTHH:mm:ssK')
    startedAt     = $startedAt
    dbHost        = $DbHost
    dbPort        = $Port
    dbName        = $Database
    dumpFile      = $dumpName
    dumpBytes     = [int64]$dumpInfo.Length
    dumpSha256    = $dumpHash
    tocLines      = $tocLines
    bossTables    = $tables
    filesIncluded = [bool]($filesZipName -ne $null)
    filesRoot     = if ($IncludeFiles) { $FilesRoot } else { $null }
    filesCount    = $filesCount
    filesZip      = $filesZipName
    filesZipSha256 = $filesZipHash
    retentionDays = $KeepDays
}
$manifestPath = Join-Path $BackupDir ("boss_ai_${Database}_${stamp}.json")
$manifest | ConvertTo-Json -Depth 5 | Set-Content -Path $manifestPath -Encoding UTF8

if ($KeepDays -gt 0) {
    $cutoff = (Get-Date).AddDays(-1 * $KeepDays)
    Get-ChildItem -Path $BackupDir -File | Where-Object { $_.LastWriteTime -lt $cutoff } | Remove-Item -Force -ErrorAction SilentlyContinue
}

Write-Host "BACKUP_OK dump=$dumpPath bytes=$($dumpInfo.Length) sha256=$dumpHash tocLines=$tocLines bossTables=$tables filesZip=$filesZipName manifest=$manifestPath"
