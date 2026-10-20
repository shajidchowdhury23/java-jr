<#
.SYNOPSIS
  Measures Java Jr end to end and writes a Markdown report to docs\benchmarks.

.DESCRIPTION
  Start the backend first, in a clean session, with relaxed visitor limits so the benchmark
  is not rate limited by Java Jr's own protection:

    $env:RATE_LIMIT_EXECUTIONS_PER_MINUTE = '6000'
    $env:RATE_LIMIT_LIGHT_PER_MINUTE      = '60000'
    $env:MAX_ACTIVE_EXECUTIONS_PER_CLIENT = '20'
    $env:METRICS_TOKEN                    = '<any long random text>'
    mvn spring-boot:run

  Then run (from the project root):

    powershell -ExecutionPolicy Bypass -File .\scripts\benchmark.ps1 -AdminToken '<the same token>'
#>
[CmdletBinding()]
param(
  [string]$BaseUrl = 'http://localhost:8080',
  [int]$Runs = 30,
  [int]$ApiCalls = 200,
  [int[]]$Batches = @(1, 2, 4, 8),
  [string]$AdminToken = $env:METRICS_TOKEN,
  [string]$OutDir = ''
)

$ErrorActionPreference = 'Stop'

if (-not $OutDir) {
  $scriptFolder = Split-Path -Parent $MyInvocation.MyCommand.Path
  $OutDir = Join-Path $scriptFolder '..\docs\benchmarks'
}

Add-Type -AssemblyName System.Net.Http
$client = New-Object System.Net.Http.HttpClient
$client.Timeout = [TimeSpan]::FromSeconds(60)
$invariant = [Globalization.CultureInfo]::InvariantCulture

$HelloCode = @'
public class Main {
    public static void main(String[] args) {
        System.out.println("Hello, Java Jr!");
    }
}
'@

$MessyCode = @'
public class Main{public static void main(String[]args){int x=1;if(x>0){System.out.println("positive");}}}
'@

$AnalysisCode = @'
public class Main {
    public static void main(String[] args) {
        int unused = 5;
        String name = "bob";
        if (name == "bob") {
            System.out.println("hello");
        }
        for (int i = 0; i < 0; i++) {
            System.out.println(i);
        }
    }
}
'@

# ---- helpers ----------------------------------------------------------------------------------

function Invoke-Api {
  param([string]$Method, [string]$Path, $Body = $null, [switch]$Raw)
  $request = New-Object System.Net.Http.HttpRequestMessage ([System.Net.Http.HttpMethod]::new($Method), "$BaseUrl$Path")
  if ($null -ne $Body) {
    $json = $Body | ConvertTo-Json -Compress
    $request.Content = New-Object System.Net.Http.StringContent ($json, [Text.Encoding]::UTF8, 'application/json')
  }
  if ($AdminToken -and $Path -like '/api/v1/metrics*') { $request.Headers.Add('X-Admin-Token', $AdminToken) }
  $response = $client.SendAsync($request).GetAwaiter().GetResult()
  $text = $response.Content.ReadAsStringAsync().GetAwaiter().GetResult()
  if (-not $response.IsSuccessStatusCode) { throw "HTTP $([int]$response.StatusCode) on $Method $Path : $text" }
  if ($Raw) { return $text }
  if ($text) { return ($text | ConvertFrom-Json) }
}

function Get-Stats {
  param([double[]]$Values)
  if (-not $Values -or $Values.Count -eq 0) {
    return [pscustomobject]@{ Count = 0; Mean = 0; P50 = 0; P95 = 0; Min = 0; Max = 0 }
  }
  $sorted = @($Values | Sort-Object)
  $n = $sorted.Count
  $pick = { param($p) $sorted[[Math]::Min($n - 1, [Math]::Max(0, [int][Math]::Ceiling($p / 100.0 * $n) - 1))] }
  [pscustomobject]@{
    Count = $n
    Mean  = ($Values | Measure-Object -Average).Average
    P50   = (& $pick 50)
    P95   = (& $pick 95)
    Min   = $sorted[0]
    Max   = $sorted[$n - 1]
  }
}

function F {
  param($Value, [int]$Decimals = 0)
  ([double]$Value).ToString("N$Decimals", $invariant)
}

function Row {
  param([string]$Label, $S, [int]$Decimals = 0)
  "| $Label | $($S.Count) | $(F $S.Mean $Decimals) | $(F $S.P50 $Decimals) | $(F $S.P95 $Decimals) | $(F $S.Max $Decimals) |"
}

$StatsHeader = @('| Measure | Samples | Mean | p50 | p95 | Max |', '|---|---:|---:|---:|---:|---:|')

function Measure-Calls {
  param([string]$Label, [int]$Count, [scriptblock]$Call)
  1..5 | ForEach-Object { & $Call | Out-Null }
  $times = foreach ($i in 1..$Count) {
    $watch = [Diagnostics.Stopwatch]::StartNew()
    & $Call | Out-Null
    $watch.Elapsed.TotalMilliseconds
  }
  $stats = Get-Stats ([double[]]$times)
  Write-Host ("  {0,-28} p50 {1,7} ms   p95 {2,7} ms" -f $Label, (F $stats.P50 1), (F $stats.P95 1))
  [pscustomobject]@{ Label = $Label; Stats = $stats }
}

function Invoke-HelloRun {
  $watch = [Diagnostics.Stopwatch]::StartNew()
  $accepted = Invoke-Api POST '/api/v1/execute' @{ code = $HelloCode }
  do {
    Start-Sleep -Milliseconds 20
    $result = Invoke-Api GET "/api/v1/executions/$($accepted.executionId)"
  } until ($result.finished)
  [pscustomobject]@{
    Wall    = $watch.Elapsed.TotalMilliseconds
    Compile = [double]$result.compileTimeMs
    Run     = [double]$result.runTimeMs
    Status  = $result.status
  }
}

# ---- environment ------------------------------------------------------------------------------

Write-Host 'Java Jr benchmark' -ForegroundColor Cyan
$health = Invoke-Api GET '/api/v1/health'
$os = (Get-CimInstance Win32_OperatingSystem).Caption
$cpu = Get-CimInstance Win32_Processor | Select-Object -First 1
$ramGb = [Math]::Round((Get-CimInstance Win32_ComputerSystem).TotalPhysicalMemory / 1GB, 1)
$dockerVersion = (docker version --format '{{.Server.Version}}' 2>$null)
Write-Host "  Backend is up (Java $($health.javaVersion)). Docker $dockerVersion."

# ---- 1. API latency ---------------------------------------------------------------------------

Write-Host "1/4 API latency ($ApiCalls calls each)"
$api = @(
  (Measure-Calls 'GET /health' $ApiCalls { Invoke-Api GET '/api/v1/health' }),
  (Measure-Calls 'POST /format' $ApiCalls { Invoke-Api POST '/api/v1/format' @{ code = $MessyCode } }),
  (Measure-Calls 'POST /diagnostics' $ApiCalls { Invoke-Api POST '/api/v1/diagnostics' @{ code = $AnalysisCode } })
)

# ---- 2. Sequential runs -----------------------------------------------------------------------

Write-Host "2/4 Sequential runs (1 first run, 2 warm-up, $Runs measured)"
$first = Invoke-HelloRun
Write-Host ("  first run (cold): {0} ms [{1}]" -f (F $first.Wall), $first.Status)
1..2 | ForEach-Object { Invoke-HelloRun | Out-Null }

$runResults = @()
foreach ($i in 1..$Runs) {
  $runResults += Invoke-HelloRun
  if ($i % 10 -eq 0) { Write-Host "  $i / $Runs" }
}
$failed = @($runResults | Where-Object { $_.Status -ne 'COMPLETED' }).Count
$wallStats = Get-Stats ([double[]]($runResults | ForEach-Object { $_.Wall }))
$compileStats = Get-Stats ([double[]]($runResults | ForEach-Object { $_.Compile }))
$runStats = Get-Stats ([double[]]($runResults | ForEach-Object { $_.Run }))
$setupStats = Get-Stats ([double[]]($runResults | ForEach-Object { $_.Wall - $_.Compile - $_.Run }))

# ---- 3. Concurrency ---------------------------------------------------------------------------

Write-Host '3/4 Concurrency (runs submitted at the same moment)'
$batchResults = @()
foreach ($size in $Batches) {
  $watch = [Diagnostics.Stopwatch]::StartNew()
  $pending = @{}
  foreach ($i in 1..$size) {
    $accepted = Invoke-Api POST '/api/v1/execute' @{ code = $HelloCode }
    $pending[$accepted.executionId] = $true
  }
  $latencies = @()
  $batchFailed = 0
  while ($pending.Count -gt 0) {
    foreach ($id in @($pending.Keys)) {
      $r = Invoke-Api GET "/api/v1/executions/$id"
      if ($r.finished) {
        $latencies += $watch.Elapsed.TotalMilliseconds
        $pending.Remove($id)
        if ($r.status -ne 'COMPLETED') { $batchFailed++ }
      }
    }
    Start-Sleep -Milliseconds 20
  }
  $makespan = $watch.Elapsed.TotalMilliseconds
  $stats = Get-Stats ([double[]]$latencies)
  $perMinute = $size / ($makespan / 60000.0)
  $batchResults += [pscustomobject]@{ Size = $size; Stats = $stats; Makespan = $makespan; PerMinute = $perMinute; Failed = $batchFailed }
  Write-Host ("  {0,2} at once: all done in {1,6} ms  ({2} runs/min)" -f $size, (F $makespan), (F $perMinute 1))
  Start-Sleep -Seconds 1
}

# ---- 4. Server metrics ------------------------------------------------------------------------

Write-Host '4/4 Server metrics'
$server = $null
$heapMb = $null
if ($AdminToken) {
  try {
    $server = Invoke-Api GET '/api/v1/metrics'
    $prometheus = Invoke-Api GET '/api/v1/metrics/prometheus' -Raw
    $heapBytes = 0.0
    foreach ($line in ($prometheus -split "`n")) {
      if ($line -match '^jvm_memory_used_bytes\{[^}]*area="heap"[^}]*\}\s+([0-9.eE+]+)') {
        $heapBytes += [double]::Parse($Matches[1], $invariant)
      }
    }
    $heapMb = [Math]::Round($heapBytes / 1MB, 0)
  } catch {
    Write-Host "  (could not read metrics: $($_.Exception.Message))" -ForegroundColor Yellow
  }
} else {
  Write-Host '  (no -AdminToken given, skipping the server-side view)' -ForegroundColor Yellow
}

# ---- report -----------------------------------------------------------------------------------

$lines = New-Object System.Collections.Generic.List[string]
$lines.Add("# Java Jr benchmark report")
$lines.Add('')
$lines.Add("Measured on $(Get-Date -Format 'yyyy-MM-dd HH:mm'). All times are in milliseconds unless noted.")
$lines.Add('')
$lines.Add('## Environment')
$lines.Add('')
$lines.Add('| Item | Value |')
$lines.Add('|---|---|')
$lines.Add("| OS | $os |")
$lines.Add("| CPU | $($cpu.Name.Trim()) ($($cpu.NumberOfCores) cores, $($cpu.NumberOfLogicalProcessors) threads) |")
$lines.Add("| Memory | $ramGb GB |")
$lines.Add("| Docker engine | $dockerVersion |")
$lines.Add("| Java (backend) | $($health.javaVersion) |")
$lines.Add("| Program | Hello World (one println), compiled and run in a fresh sandbox each time |")
$lines.Add("| Sandbox limits | defaults unless you changed them (512 MB, 1 CPU, 128 processes, no network) |")
$lines.Add('')
$lines.Add('## Run pipeline, one run at a time')
$lines.Add('')
$lines.Add("First run after backend start (cold): **$(F $first.Wall) ms** (status $($first.Status)).")
$lines.Add('')
$lines.Add("Steady state: $Runs runs after 2 warm-up runs, $failed not completed. Times are checked every 20 ms, so each is accurate to about 20 ms.")
$lines.Add('')
$StatsHeader | ForEach-Object { $lines.Add($_) }
$lines.Add((Row 'Total, request to finished' $wallStats))
$lines.Add((Row 'Compile (javac)' $compileStats))
$lines.Add((Row 'Run (java)' $runStats))
$lines.Add((Row 'Everything else (sandbox start, queue, polling)' $setupStats))
$lines.Add('')
$lines.Add('## API speed')
$lines.Add('')
$lines.Add("$ApiCalls calls each over one open connection, after 5 warm-up calls.")
$lines.Add('')
$StatsHeader | ForEach-Object { $lines.Add($_) }
foreach ($entry in $api) { $lines.Add((Row $entry.Label $entry.Stats 1)) }
$lines.Add('')
$lines.Add('## Several runs at once')
$lines.Add('')
$lines.Add('| Runs at once | Slowest finished after | Typical (p50) | Runs per minute | Not completed |')
$lines.Add('|---:|---:|---:|---:|---:|')
foreach ($b in $batchResults) {
  $lines.Add("| $($b.Size) | $(F $b.Makespan) | $(F $b.Stats.P50) | $(F $b.PerMinute 1) | $($b.Failed) |")
}
if ($server) {
  $lines.Add('')
  $lines.Add('## Server view (since the backend started)')
  $lines.Add('')
  $lines.Add("Runs recorded: $($server.executions.total). Backend heap in use: $heapMb MB.")
  $lines.Add('')
  $lines.Add('| Measure | Samples | Mean | p50 | p95 | Max |')
  $lines.Add('|---|---:|---:|---:|---:|---:|')
  foreach ($name in 'sandboxStart', 'queueWait', 'compile', 'run') {
    $t = $server.timings.$name
    $lines.Add("| $name | $($t.count) | $(F $t.meanMs 1) | $(F $t.p50Ms 1) | $(F $t.p95Ms 1) | $(F $t.maxMs 1) |")
  }
}
$lines.Add('')

New-Item -ItemType Directory -Force -Path $OutDir | Out-Null
$file = Join-Path $OutDir ("benchmark-{0}.md" -f (Get-Date -Format 'yyyyMMdd-HHmmss'))
Set-Content -Path $file -Value $lines -Encoding UTF8
Write-Host ''
Write-Host "Report written to $file" -ForegroundColor Green
Write-Host ''
Get-Content $file