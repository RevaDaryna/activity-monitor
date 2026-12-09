# Вимірювання власного навантаження сервісу збору (НФВ-2: у середньому <= 1 % CPU і <= 150 МБ RAM).
#
# Кожні 5 секунд записує для процесу ActivityMonitorService:
#   - завантаження CPU у відсотках від УСІЄЇ потужності процесора (усіх ядер);
#   - робочий набір пам'яті (Working Set) у МБ - скільки фізичної пам'яті займає процес.
# Наприкінці виводить середні та максимальні значення і зберігає всі виміри в CSV.
#
# Запуск (сервіс уже має працювати):
#   powershell -ExecutionPolicy Bypass -File installer\measure-load.ps1            # 30 хвилин
#   powershell -ExecutionPolicy Bypass -File installer\measure-load.ps1 -Minutes 2 # швидка перевірка

param(
    [int]$Minutes = 30,
    [int]$IntervalSeconds = 5,
    [string]$Output = "load-measurement.csv",
    [int]$Port = 47800
)

$ErrorActionPreference = "Stop"
$processName = "ActivityMonitorService"
$cores = [Environment]::ProcessorCount
$samples = [math]::Floor($Minutes * 60 / $IntervalSeconds)

# Міряємо саме той процес, що слухає порт API (на випадок, якщо запущено кілька копій).
$listener = Get-NetTCPConnection -LocalPort $Port -State Listen -ErrorAction SilentlyContinue | Select-Object -First 1
if (-not $listener) { throw "Nothing listens on port $Port - is $processName running?" }
$processId = $listener.OwningProcess
$process = Get-Process -Id $processId
$copies = @(Get-Process -Name $processName -ErrorAction SilentlyContinue).Count
if ($copies -gt 1) { Write-Warning "$copies copies of $processName are running; measuring PID $processId (the one serving the API)" }

Write-Host "Measuring $processName for $Minutes min ($samples samples, every $IntervalSeconds s, $cores logical CPUs)"
$rows = @()
$previousCpu = $process.TotalProcessorTime.TotalSeconds
$previousTime = Get-Date

for ($i = 1; $i -le $samples; $i++) {
    Start-Sleep -Seconds $IntervalSeconds
    $process = Get-Process -Id $processId
    $now = Get-Date
    $cpuSeconds = $process.TotalProcessorTime.TotalSeconds
    # Частка процесорного часу за інтервал, поділена на кількість ядер = % від усього процесора.
    $cpuPercent = ($cpuSeconds - $previousCpu) / (($now - $previousTime).TotalSeconds * $cores) * 100
    $workingSetMb = $process.WorkingSet64 / 1MB
    $rows += [pscustomobject]@{
        time          = $now.ToString("HH:mm:ss")
        cpu_percent   = [math]::Round($cpuPercent, 2)
        working_set_mb = [math]::Round($workingSetMb, 1)
    }
    $previousCpu = $cpuSeconds
    $previousTime = $now
    Write-Progress -Activity "Measuring $processName" -Status "$i / $samples" -PercentComplete ($i * 100 / $samples)
}

$rows | Export-Csv -Path $Output -NoTypeInformation -Delimiter ";" -Encoding UTF8

$cpu = $rows | Measure-Object -Property cpu_percent -Average -Maximum
$ram = $rows | Measure-Object -Property working_set_mb -Average -Maximum
Write-Host ""
Write-Host ("CPU: average {0:N2} %, max {1:N2} %  (requirement: average <= 1 %)" -f $cpu.Average, $cpu.Maximum)
Write-Host ("RAM: average {0:N1} MB, max {1:N1} MB  (requirement: <= 150 MB)" -f $ram.Average, $ram.Maximum)
Write-Host "All samples saved to $Output"
