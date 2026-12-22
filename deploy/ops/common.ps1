# BossAI ops helper library (ASCII only for Windows PowerShell 5.1 compatibility)
$ErrorActionPreference = 'Stop'

$script:BossRoot = 'F:\boss_ai'
$script:BackendRoot = Join-Path $script:BossRoot 'boss-ai-backend'
$script:ReleasesRoot = Join-Path $script:BossRoot 'releases'
$script:JavaHome = if ($env:JAVA_HOME) { $env:JAVA_HOME } else { 'D:\java\jdk1.8.0_514' }
$script:JavaExe = Join-Path $script:JavaHome 'bin\java.exe'
$script:MvnCmd = 'F:\boss_ai\.tools\apache-maven-3.8.8\bin\mvn.cmd'
$script:PgBin = 'D:\postgresql\bin'

$script:BossServices = [ordered]@{
    gateway      = @{ Module = 'boss-gateway';      Port = 8080; Log = 'gateway'; Heap = '-Xmx256m' }
    auth         = @{ Module = 'boss-auth';         Port = 8081; Log = 'auth';    Heap = '' }
    user         = @{ Module = 'boss-user';         Port = 8082; Log = 'user';    Heap = '-Xmx384m' }
    job          = @{ Module = 'boss-job';          Port = 8083; Log = 'job';     Heap = '' }
    search       = @{ Module = 'boss-search';       Port = 8084; Log = 'search';  Heap = '' }
    resume       = @{ Module = 'boss-resume';       Port = 8085; Log = 'resume';  Heap = '' }
    application  = @{ Module = 'boss-application';  Port = 8086; Log = 'app';     Heap = '' }
    im           = @{ Module = 'boss-im';           Port = 8087; Log = 'im';      Heap = '' }
    notification = @{ Module = 'boss-notification'; Port = 8088; Log = 'ntc';     Heap = '' }
    payment      = @{ Module = 'boss-payment';      Port = 8089; Log = 'pay';     Heap = '' }
    admin        = @{ Module = 'boss-admin';        Port = 8090; Log = 'admin';   Heap = '-Xmx512m' }
    file         = @{ Module = 'boss-file';         Port = 8091; Log = 'file';    Heap = '' }
}

function Get-BossServiceNames {
    return @($script:BossServices.Keys)
}

function Get-BossService {
    param([Parameter(Mandatory = $true)][string]$Name)
    if (-not $script:BossServices.Contains($Name)) {
        throw "Unknown service '$Name'. Valid: $((Get-BossServiceNames) -join ', ')"
    }
    $c = $script:BossServices[$Name]
    $targetDir = Join-Path (Join-Path $script:BackendRoot $c.Module) 'target'
    $jarName = "$($c.Module)-1.0.0.jar"
    return [pscustomobject]@{
        Name      = $Name
        Module    = $c.Module
        Port      = [int]$c.Port
        Log       = $c.Log
        Heap      = $c.Heap
        TargetDir = $targetDir
        JarName   = $jarName
        JarPath   = (Join-Path $targetDir $jarName)
        OutLog    = (Join-Path $targetDir "$($c.Log).out.log")
        ErrLog    = (Join-Path $targetDir "$($c.Log).err.log")
    }
}

function Get-BossProcesses {
    param([Parameter(Mandatory = $true)]$Service)
    $jarName = $Service.JarName
    $all = Get-CimInstance Win32_Process -Filter "Name='java.exe'" -ErrorAction SilentlyContinue
    $matched = @()
    foreach ($p in $all) {
        if ($p.CommandLine -and $p.CommandLine -like "*$jarName*") {
            $matched += $p
        }
    }
    return $matched
}

function Stop-BossService {
    param([Parameter(Mandatory = $true)]$Service, [int]$WaitSeconds = 20)
    $procs = @(Get-BossProcesses -Service $Service)
    if ($procs.Count -eq 0) { return 0 }
    foreach ($p in $procs) {
        try { Stop-Process -Id $p.ProcessId -Force -ErrorAction Stop } catch { }
    }
    $deadline = (Get-Date).AddSeconds($WaitSeconds)
    while ((Get-Date) -lt $deadline) {
        Start-Sleep -Milliseconds 400
        if (@(Get-BossProcesses -Service $Service).Count -eq 0) { break }
    }
    $left = @(Get-BossProcesses -Service $Service)
    if ($left.Count -gt 0) {
        throw "Failed to stop service $($Service.Name); pid(s): $($left | ForEach-Object { $_.ProcessId } | Out-String)"
    }
    return $procs.Count
}

function Load-BossEnvFile {
    param([Parameter(Mandatory = $true)][string]$Path)
    if (-not (Test-Path $Path)) { throw "Env file not found: $Path" }
    $vars = @{}
    $lines = Get-Content -Path $Path -Encoding UTF8
    foreach ($raw in $lines) {
        if ($null -eq $raw) { continue }
        $line = $raw.Trim()
        if ($line -eq '' -or $line.StartsWith('#')) { continue }
        $idx = $line.IndexOf('=')
        if ($idx -lt 1) { continue }
        $k = $line.Substring(0, $idx).Trim()
        $v = $line.Substring($idx + 1).Trim()
        if ($v.Length -ge 2 -and (($v.StartsWith('"') -and $v.EndsWith('"')) -or ($v.StartsWith("'") -and $v.EndsWith("'")))) {
            $v = $v.Substring(1, $v.Length - 2)
        }
        $vars[$k] = $v
    }
    return $vars
}

function Start-BossService {
    param(
        [Parameter(Mandatory = $true)][string]$Name,
        [string]$EnvFile = '',
        [string]$JavaOpts = '',
        [hashtable]$EnvVars = $null
    )
    $svc = Get-BossService -Name $Name
    if (-not (Test-Path $svc.JarPath)) { throw "Jar not found: $($svc.JarPath)" }
    if (-not (Test-Path $script:JavaExe)) { throw "Java not found: $($script:JavaExe)" }

    if ($EnvFile -and $EnvFile.Trim() -ne '') {
        $vars = Load-BossEnvFile -Path $EnvFile
        foreach ($k in $vars.Keys) { [Environment]::SetEnvironmentVariable($k, $vars[$k], 'Process') }
    }
    if ($EnvVars) {
        foreach ($k in $EnvVars.Keys) { [Environment]::SetEnvironmentVariable($k, [string]$EnvVars[$k], 'Process') }
    }
    if (-not $env:JAVA_HOME) { $env:JAVA_HOME = $script:JavaHome }

    $argList = New-Object System.Collections.Generic.List[string]
    $opts = if ($JavaOpts -and $JavaOpts.Trim() -ne '') { $JavaOpts } else { $svc.Heap }
    if ($opts -and $opts.Trim() -ne '') {
        foreach ($tok in ($opts -split '\s+')) {
            if ($tok -ne '') { $argList.Add($tok) }
        }
    }
    $argList.Add('-jar')
    $argList.Add($svc.JarPath)

    $proc = Start-Process -FilePath $script:JavaExe -ArgumentList $argList.ToArray() -WindowStyle Hidden `
        -RedirectStandardOutput $svc.OutLog -RedirectStandardError $svc.ErrLog -PassThru
    return $proc.Id
}

function Wait-BossHealth {
    param([Parameter(Mandatory = $true)][string]$Name, [int]$TimeoutSec = 120)
    $svc = Get-BossService -Name $Name
    $url = "http://127.0.0.1:$($svc.Port)/actuator/health"
    $deadline = (Get-Date).AddSeconds($TimeoutSec)
    while ((Get-Date) -lt $deadline) {
        try {
            $resp = Invoke-WebRequest -Uri $url -UseBasicParsing -TimeoutSec 3 -ErrorAction Stop
            if ($resp.StatusCode -eq 200) {
                $content = $resp.Content
                if ($content -is [byte[]]) { $content = [System.Text.Encoding]::UTF8.GetString($content) }
                $json = $content | ConvertFrom-Json
                if ($json.status -eq 'UP') { return $true }
            }
        } catch { }
        Start-Sleep -Milliseconds 800
    }
    return $false
}

function Show-BossLogTail {
    param([Parameter(Mandatory = $true)]$Service, [int]$Lines = 12)
    if (Test-Path $Service.ErrLog) {
        Write-Host "--- $($Service.ErrLog) (tail $Lines) ---"
        Get-Content -Path $Service.ErrLog -Tail $Lines -ErrorAction SilentlyContinue | ForEach-Object { Write-Host $_ }
    }
    if (Test-Path $Service.OutLog) {
        Write-Host "--- $($Service.OutLog) (tail $Lines) ---"
        Get-Content -Path $Service.OutLog -Tail $Lines -ErrorAction SilentlyContinue | ForEach-Object { Write-Host $_ }
    }
}
