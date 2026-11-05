param(
    [Parameter(Position=0, Mandatory=$true)]
    [ValidateSet('setup','start','stop','status','logs','doctor','sync','build','launch','wait','key','type','hold','move','look','click','shot','record','close')]
    [string]$Action,
    [string]$Distro,
    [Parameter(ValueFromRemainingArguments=$true)]
    [string[]]$ArgumentList = @()
)
$ErrorActionPreference = 'Stop'
$project = Split-Path -Parent $PSScriptRoot
# Native Linux uses the same authenticated Xvfb controller and source mirror.
# Keep the Windows/WSL workflow below intact for Windows checkouts.
if ($IsLinux) {
    if ($Distro) { throw '-Distro is only supported on Windows.' }
    if ($Action -eq 'setup') {
        throw 'Install Java 21, Xvfb, Xauth, xdpyinfo, xdotool, Mesa tools, scrot, Openbox and rsync. See docs/minecraft-graphical-testing.md.'
    }
    $project64 = [Convert]::ToBase64String([Text.Encoding]::UTF8.GetBytes($project))
    $arguments64 = [Convert]::ToBase64String([Text.Encoding]::UTF8.GetBytes((ConvertTo-Json -InputObject @($ArgumentList) -Compress)))
    & python3 (Join-Path $PSScriptRoot 'minecraft-qa/driver.py') $project64 $Action $arguments64
    if ($LASTEXITCODE -ne 0) { throw "Isolated Minecraft command '$Action' failed (exit $LASTEXITCODE). Inspect .minecraft-qa logs." }
    exit 0
}
$configFile = Join-Path $project '.minecraft-qa\config.json'
if (-not $Distro -and (Test-Path -LiteralPath $configFile)) {
    $Distro = (Get-Content -Raw -LiteralPath $configFile | ConvertFrom-Json).distro
}
if (-not $Distro) { $Distro = 'Witchcraft-QA' }
if ($Distro -like 'docker-desktop*') { throw 'Use a normal Ubuntu WSL2 distribution, not Docker Desktop.' }
$distributions = ((& wsl.exe --list --verbose | Out-String) -replace "`0", '')
if ($LASTEXITCODE -ne 0) { throw 'WSL is unavailable. See docs/minecraft-graphical-testing.md.' }
$escaped = [regex]::Escape($Distro)
if ($distributions -notmatch "(?m)^\s*\*?\s*$escaped\s+\S+\s+2\s*$") {
    throw "WSL2 distribution '$Distro' not found. Install with: wsl.exe --install Ubuntu-24.04 --name Witchcraft-QA --no-launch --version 2 --web-download"
}
$linuxProject = (& wsl.exe -d $Distro -u root --exec wslpath -a -u $project | Out-String).Trim()
if ($LASTEXITCODE -ne 0 -or -not $linuxProject.StartsWith('/')) { throw 'Could not translate project path.' }
if ($Action -eq 'setup') {
    & wsl.exe -d $Distro -u root --exec bash "$linuxProject/tools/minecraft-qa/setup.sh"
    if ($LASTEXITCODE -ne 0) { throw 'Linux dependency installation failed.' }
    New-Item -ItemType Directory -Force -Path (Split-Path -Parent $configFile) | Out-Null
    @{ distro=$Distro } | ConvertTo-Json | Set-Content -LiteralPath $configFile -Encoding utf8
    Write-Output "Configured $Distro. Codex and the default WSL distribution are unchanged."
    exit 0
}
$project64 = [Convert]::ToBase64String([Text.Encoding]::UTF8.GetBytes($linuxProject))
$arguments64 = [Convert]::ToBase64String([Text.Encoding]::UTF8.GetBytes((ConvertTo-Json -InputObject @($ArgumentList) -Compress)))
& wsl.exe -d $Distro -u witchcraftqa --exec python3 "$linuxProject/tools/minecraft-qa/driver.py" $project64 $Action $arguments64
if ($LASTEXITCODE -ne 0) { throw "Isolated Minecraft command '$Action' failed (exit $LASTEXITCODE). Diagnose inside WSL; never launch a Windows client as fallback." }
