<#
.SYNOPSIS
  Times each Docker step of one Java Jr run, and tests whether a javac class-data archive would help.
  Docker must be running and the sandbox image built. The backend does not need to run.

.EXAMPLE
  powershell -ExecutionPolicy Bypass -File .\scripts\pipeline-breakdown.ps1
#>
[CmdletBinding()]
param(
  [int]$Iterations = 15,
  [string]$Image = 'javajr-sandbox:21',
  [string]$OutDir = ''
)

$ErrorActionPreference = 'Stop'
if (-not $OutDir) {
  $scriptFolder = Split-Path -Parent $MyInvocation.MyCommand.Path
  $OutDir = Join-Path $scriptFolder '..\docs\benchmarks'
}
$invariant = [Globalization.CultureInfo]::InvariantCulture

$hello = @'
public class Main { public static void main(String[] a) { System.out.println("Hello"); } }
'@

# The same options the backend uses to start a sandbox, and to call javac and java.
$runArgs = @('run', '-d', '--rm', '--init', '--label', 'javajr.sandbox=true', '--network', 'none',
  '--memory', '512m', '--memory-swap', '512m', '--cpus', '1.00', '--pids-limit', '128', '--read-only',
  '--tmpfs', '/workspace:rw,nosuid,nodev,size=16m,mode=1777',
  '--tmpfs', '/tmp:rw,noexec,nosuid,nodev,size=32m,mode=1777',
  '--cap-drop', 'ALL', '--security-opt', 'no-new-privileges', '--ulimit', 'nofile=1024:1024',
  '--workdir', '/workspace')
$javacArgs = @('-J-XX:+UseSerialGC', '-J-XX:TieredStopAtLevel=1', '-J-Xmx256m', '-proc:none',
  '-encoding', 'UTF-8', '-g', '-d', '/workspace', '/workspace/Main.java')
$javaArgs = @('-Xss512k', '-XX:MaxRAMPercentage=70', '-XX:+UseSerialGC', '-XX:-UsePerfData',
  '-Dfile.encoding=UTF-8', '-Dstdout.encoding=UTF-8', '-Dstderr.encoding=UTF-8', '-cp', '/workspace', 'Main')

function F {
  param($Value, [int]$Decimals = 0)
  ([double]$Value).ToString("N$Decimals", $invariant)
}

function Get-Stats {
  param([double[]]$Values)
  $sorted = @($Values | Sort-Object)
  $n = $sorted.Count
  [pscustomobject]@{
    Count = $n
    Mean  = ($Values | Measure-Object -Average).Average
    P50   = $sorted[[Math]::Min($n - 1, [int][Math]::Floor($n / 2))]
    Max   = $sorted[$n - 1]
  }
}

function Measure-Step {
  param([scriptblock]$Action)
  $watch = [Diagnostics.Stopwatch]::StartNew()
  & $Action | Out-Null
  $elapsed = $watch.Elapsed.TotalMilliseconds
  if ($LASTEXITCODE -ne 0) { throw "A Docker command failed (exit code $LASTEXITCODE)." }
  $elapsed
}

function Remove-Quietly {
  param([string]$Name)
  try { docker rm -f $Name 2>$null | Out-Null } catch { }
}

$kRun = 'docker run (start the sandbox)'
$kIdle = 'docker exec that does nothing'
$kWrite = 'docker exec: write the source'
$kJavac = 'docker exec: javac'
$kJava = 'docker exec: java'
$kRemove = 'docker rm (clean up, after the answer)'

$steps = [ordered]@{}
foreach ($key in $kRun, $kIdle, $kWrite, $kJavac, $kJava, $kRemove) { $steps[$key] = @() }

# ---- Experiment 1: each step on its own ---------------------------------------------------------

Write-Host "Experiment 1: timing each Docker step ($Iterations iterations)..." -ForegroundColor Cyan
1..2 | ForEach-Object {   # warm-up, not measured
  $warm = 'javajr-bench-' + [guid]::NewGuid().ToString('N')
  try { docker @runArgs --name $warm $Image sleep 600 | Out-Null } finally { Remove-Quietly $warm }
}

for ($i = 1; $i -le $Iterations; $i++) {
  $name = 'javajr-bench-' + [guid]::NewGuid().ToString('N')
  try {
    $steps[$kRun] += Measure-Step { docker @runArgs --name $name $Image sleep 600 }
    $steps[$kIdle] += Measure-Step { docker exec $name true }
    $steps[$kWrite] += Measure-Step { $hello | docker exec -i --workdir /workspace $name sh -c 'cat > /workspace/Main.java' }
    $steps[$kJavac] += Measure-Step { docker exec --workdir /workspace $name javac @javacArgs }
    $steps[$kJava] += Measure-Step { docker exec --workdir /workspace $name java @javaArgs }
    $steps[$kRemove] += Measure-Step { docker rm -f $name }
  } finally {
    Remove-Quietly $name
  }
  if ($i % 5 -eq 0) { Write-Host "  $i / $Iterations" }
}

# ---- Experiment 2: javac with a class-data archive -----------------------------------------------

Write-Host 'Experiment 2: javac without and with a class-data archive...' -ForegroundColor Cyan
$plain = @()
$archived = @()
$archiveInfo = ''
$name = 'javajr-bench-' + [guid]::NewGuid().ToString('N')
try {
  docker @runArgs --name $name $Image sleep 600 | Out-Null
  $hello | docker exec -i --workdir /workspace $name sh -c 'cat > /workspace/Main.java'
  # Create the archive once. This run is slower and is not timed.
  docker exec --workdir /workspace $name javac '-J-XX:ArchiveClassesAtExit=/tmp/javac.jsa' @javacArgs | Out-Null
  $archiveInfo = (docker exec $name ls -l /tmp/javac.jsa 2>$null) -join ' '
  for ($i = 1; $i -le $Iterations; $i++) {
    $plain += Measure-Step { docker exec --workdir /workspace $name javac @javacArgs }
    $archived += Measure-Step { docker exec --workdir /workspace $name javac '-J-XX:SharedArchiveFile=/tmp/javac.jsa' @javacArgs }
  }
} finally {
  Remove-Quietly $name
}

# ---- report --------------------------------------------------------------------------------------

$lines = New-Object System.Collections.Generic.List[string]
$lines.Add('# Where the time goes in one run')
$lines.Add('')
$lines.Add("Measured on $(Get-Date -Format 'yyyy-MM-dd HH:mm'), $Iterations iterations per step, times in milliseconds.")
$lines.Add('The commands are the ones the backend issues, so these steps add up to a run.')
$lines.Add('')
$lines.Add('## Experiment 1: each Docker step')
$lines.Add('')
$lines.Add('| Step | Mean | Median | Slowest |')
$lines.Add('|---|---:|---:|---:|')
foreach ($key in $steps.Keys) {
  $s = Get-Stats ([double[]]$steps[$key])
  $lines.Add("| $key | $(F $s.Mean) | $(F $s.P50) | $(F $s.Max) |")
}

$beforeAnswer = for ($k = 0; $k -lt $Iterations; $k++) {
  $steps[$kRun][$k] + $steps[$kWrite][$k] + $steps[$kJavac][$k] + $steps[$kJava][$k]
}
$sum = Get-Stats ([double[]]$beforeAnswer)
$idle = (Get-Stats ([double[]]$steps[$kIdle])).Mean
$start = (Get-Stats ([double[]]$steps[$kRun])).Mean
$javacMean = (Get-Stats ([double[]]$steps[$kJavac])).Mean
$javaMean = (Get-Stats ([double[]]$steps[$kJava])).Mean
$dockerFixed = $start + 3 * $idle

$lines.Add('')
$lines.Add("Start, write, javac and java together (the time before the answer): mean **$(F $sum.Mean) ms**, median $(F $sum.P50) ms.")
$lines.Add('')
$lines.Add('Estimates from the table above:')
$lines.Add('')
$lines.Add("- Docker's fixed cost per run (start + 3 calls that do nothing): about **$(F $dockerFixed) ms** ($(F ($dockerFixed / $sum.Mean * 100)) percent).")
$lines.Add("- Compiler work (javac minus one empty call): about **$(F ($javacMean - $idle)) ms**.")
$lines.Add("- Program run (java minus one empty call): about **$(F ($javaMean - $idle)) ms**.")

$p = Get-Stats ([double[]]$plain)
$a = Get-Stats ([double[]]$archived)
$saved = $p.Mean - $a.Mean
$lines.Add('')
$lines.Add('## Experiment 2: javac with a class-data archive')
$lines.Add('')
$lines.Add("Archive file: $archiveInfo")
$lines.Add('')
$lines.Add('| javac | Mean | Median | Slowest |')
$lines.Add('|---|---:|---:|---:|')
$lines.Add("| without the archive | $(F $p.Mean) | $(F $p.P50) | $(F $p.Max) |")
$lines.Add("| with the archive | $(F $a.Mean) | $(F $a.P50) | $(F $a.Max) |")
$lines.Add('')
$lines.Add("Difference: **$(F $saved) ms faster** on average ($(F ($saved / $p.Mean * 100)) percent of a compile).")
$lines.Add('')

New-Item -ItemType Directory -Force -Path $OutDir | Out-Null
$file = Join-Path $OutDir ("breakdown-{0}.md" -f (Get-Date -Format 'yyyyMMdd-HHmmss'))
Set-Content -Path $file -Value $lines -Encoding UTF8
Write-Host ''
Write-Host "Report written to $file" -ForegroundColor Green
Write-Host ''
Get-Content $file