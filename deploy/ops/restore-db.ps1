# Restore a PostgreSQL custom-format dump, with optional restore to a new database and full row-count comparison.
# Usage (safe drill, new DB):
#   powershell -ExecutionPolicy Bypass -File deploy\ops\restore-db.ps1 -DumpFile <dump> -TargetDb boss_ai_restore -CompareDb postgres -Force
# Usage (overwrite live DB, requires explicit confirmation):
#   powershell -ExecutionPolicy Bypass -File deploy\ops\restore-db.ps1 -DumpFile <dump> -ConfirmRestore
param(
    [Parameter(Mandatory = $true)][string]$DumpFile,
    [string]$DbHost = '127.0.0.1',
    [int]$Port = 5432,
    [string]$Database = 'postgres',
    [string]$TargetDb = '',
    [string]$User = 'postgres',
    [string]$Password = '',
    [string]$CompareDb = '',
    [switch]$Force,
    [switch]$ConfirmRestore,
    [switch]$SkipChecksum
)

$ErrorActionPreference = 'Stop'
$pgBin = 'D:\postgresql\bin'
$pgRestore = Join-Path $pgBin 'pg_restore.exe'
$psql = Join-Path $pgBin 'psql.exe'
$createdb = Join-Path $pgBin 'createdb.exe'
$dropdb = Join-Path $pgBin 'dropdb.exe'

if (-not (Test-Path $DumpFile)) { throw "Dump file not found: $DumpFile" }
if (-not $Password) { $Password = $env:PGPASSWORD }
if (-not $Password) { throw 'PGPASSWORD env var (or -Password) is required' }
$env:PGPASSWORD = $Password
$env:PGCLIENTENCODING = 'UTF8'

$fullDump = (Resolve-Path -Path $DumpFile).Path
if (-not $SkipChecksum -and (Test-Path "$fullDump.sha256")) {
    $side = (Get-Content -Path "$fullDump.sha256" -TotalCount 1).Trim()
    $expected = ($side -split '\s+')[0].ToLowerInvariant()
    $actual = (Get-FileHash -Path $fullDump -Algorithm SHA256).Hash.ToLowerInvariant()
    if ($expected -ne $actual) { throw "Checksum mismatch for $fullDump (expected $expected, actual $actual)" }
    Write-Host "Checksum OK sha256=$actual"
}

$liveTarget = ($TargetDb -and $TargetDb -eq $Database) -or (-not $TargetDb)
if ($liveTarget -and -not $ConfirmRestore) {
    throw 'Refusing to overwrite the live database without -ConfirmRestore (or pass -TargetDb <new_db>)'
}
$destDb = if ($TargetDb) { $TargetDb } else { $Database }

if ($TargetDb -and ($TargetDb -ne $Database)) {
    if ($TargetDb -notmatch '^[A-Za-z0-9_]+$') { throw "Invalid TargetDb name: $TargetDb" }
    $exists = (& $psql -h $DbHost -p $Port -U $User -d postgres -qAt -c "SELECT 1 FROM pg_database WHERE datname = '$TargetDb';") | Select-Object -First 1
    if ($exists -eq '1') {
        if (-not $Force) { throw "TargetDb $TargetDb already exists; pass -Force to drop and recreate" }
        & $dropdb -h $DbHost -p $Port -U $User --if-exists $TargetDb
        if ($LASTEXITCODE -ne 0) { throw "dropdb $TargetDb failed" }
    }
    & $createdb -h $DbHost -p $Port -U $User -T template0 $TargetDb
    if ($LASTEXITCODE -ne 0) { throw "createdb $TargetDb failed" }
}

Write-Host "Restoring $fullDump -> db=$destDb host=$DbHost port=$Port"
& $pgRestore -h $DbHost -p $Port -U $User -d $destDb --no-owner --no-privileges --exit-on-error $fullDump
if ($LASTEXITCODE -ne 0) { throw "pg_restore failed with exit code $LASTEXITCODE" }

function Get-BossTableCounts {
    param([string]$Database)
    $listOut = & $psql -h $DbHost -p $Port -U $User -d $Database -v ON_ERROR_STOP=1 -qAt -c "SELECT table_schema || '.' || table_name FROM information_schema.tables WHERE table_schema LIKE 'boss\_%' AND table_type='BASE TABLE' ORDER BY 1;"
    if ($LASTEXITCODE -ne 0) { throw "failed to list tables in $Database" }
    $tables = @($listOut | Where-Object { $_ -and $_.Trim() -ne '' } | ForEach-Object { $_.Trim() })
    if ($tables.Count -eq 0) { return @{} }
    $parts = @()
    foreach ($t in $tables) {
        $parts += ("SELECT '{0}' AS t, count(*) AS c FROM {0}" -f $t)
    }
    $sql = ($parts -join ' UNION ALL ')
    $countOut = & $psql -h $DbHost -p $Port -U $User -d $Database -v ON_ERROR_STOP=1 -qAt -F '|' -c $sql
    if ($LASTEXITCODE -ne 0) { throw "failed to count rows in $Database" }
    $map = [ordered]@{}
    foreach ($line in $countOut) {
        if (-not $line) { continue }
        $kv = $line.Trim() -split '\|'
        if ($kv.Count -ge 2) { $map[$kv[0]] = [int64]$kv[1] }
    }
    return $map
}

$restored = Get-BossTableCounts -Database $destDb
$totalRows = 0
foreach ($k in $restored.Keys) { $totalRows += $restored[$k] }

$compareStatus = 'SKIPPED'
if ($CompareDb) {
    $source = Get-BossTableCounts -Database $CompareDb
    $diffs = @()
    foreach ($k in $source.Keys) {
        if (-not $restored.Contains($k)) { $diffs += "${k}:missing" }
        elseif ($restored[$k] -ne $source[$k]) { $diffs += ("{0}:{1}!={2}" -f $k, $restored[$k], $source[$k]) }
    }
    foreach ($k in $restored.Keys) {
        if (-not $source.Contains($k)) { $diffs += "${k}:extra" }
    }
    if ($diffs.Count -gt 0) {
        Write-Host ("COMPARE_FAIL source={0} target={1} diffs={2}" -f $CompareDb, $destDb, ($diffs -join ','))
        exit 1
    }
    $compareStatus = "OK($($source.Keys.Count) tables)"
}

Write-Host "RESTORE_OK target=$destDb tables=$($restored.Keys.Count) rows=$totalRows compare=$compareStatus dump=$fullDump"
