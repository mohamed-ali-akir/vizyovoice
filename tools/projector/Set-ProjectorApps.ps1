<#
.SYNOPSIS
    Disables the apps the family never uses (YouTube TV, replaced by SmartTube; WPS Office), or enables them again.

.DESCRIPTION
    Reversible: "pm disable-user" hides the app and stops it from running or updating, without uninstalling it or
    deleting its data. -Undo enables the same apps again. The list of what was disabled is written to
    docs/projector-state/disabled-by-vizyovoice.txt, and -Undo reads it back.
    VizyoVoice keeps working: it opens YouTube links in SmartTube first.

.EXAMPLE
    .\tools\projector\Set-ProjectorApps.ps1 -Device 192.168.1.50:5555            # disable
    .\tools\projector\Set-ProjectorApps.ps1 -Device 192.168.1.50:5555 -Undo      # enable again
    .\tools\projector\Set-ProjectorApps.ps1 -Device 192.168.1.50:5555 -DryRun    # only print the adb commands
#>
param(
    [Parameter(Mandatory = $true)][string]$Device,
    [switch]$Undo,
    [switch]$DryRun,
    [string]$Adb = "$env:LOCALAPPDATA\Android\Sdk\platform-tools\adb.exe",
    [string]$StateFile = (Join-Path $PSScriptRoot "..\..\docs\projector-state\disabled-by-vizyovoice.txt")
)

$ErrorActionPreference = "Stop"

# Exact names or prefixes (ending in a dot) of the apps to disable.
$Targets = @("com.google.android.youtube.tv", "cn.wps.")

# Never disabled, whatever the list says: the assistant, its YouTube player, the launcher and the system.
$Protected = '^(dev\.vizyovoice\.|org\.smarttube\.|com\.liskovsoft\.|android$|com\.android\.|com\.google\.android\.tvlauncher)'

function Invoke-Adb([string[]]$Arguments) {
    if ($DryRun) { Write-Output "adb -s $Device $($Arguments -join ' ')"; return }
    $output = & $Adb -s $Device @Arguments 2>&1
    if ($LASTEXITCODE -ne 0) { throw "adb $($Arguments -join ' ') failed: $output" }
    return $output
}

function Get-Installed {
    if ($DryRun) { return @("com.google.android.youtube.tv", "cn.wps.moffice_eng", "org.smarttube.stable") }
    return Invoke-Adb @("shell", "pm list packages") | ForEach-Object { ($_ -replace '^package:', '').Trim() }
}

if (-not $DryRun) {
    & $Adb connect $Device | Out-Null
    if ((& $Adb -s $Device get-state 2>&1) -ne "device") { throw "Projecteur injoignable ($Device) : réactivez « Débogage USB » puis adb connect." }
}

if ($Undo) {
    if (-not (Test-Path $StateFile)) { throw "Rien à réactiver : $StateFile n'existe pas." }
    $packages = Get-Content $StateFile | Where-Object { $_ -and $_ -notmatch '^#' }
    foreach ($package in $packages) {
        Invoke-Adb @("shell", "pm enable $package")
        Write-Output "Réactivée : $package"
    }
    if (-not $DryRun) { Remove-Item $StateFile }
    return
}

$installed = Get-Installed
# Without SmartTube, YouTube TV is the only YouTube player left: it stays.
$hasSmartTube = @($installed | Where-Object { $_ -match '^(org\.smarttube\.|com\.liskovsoft\.smarttubetv)' }).Count -gt 0
if (-not $hasSmartTube) { Write-Output "SmartTube absent : YouTube TV reste activée." }
$chosen = $installed | Where-Object {
    $name = $_
    ($Targets | Where-Object { $name -eq $_ -or ($_.EndsWith(".") -and $name.StartsWith($_)) }) -and
        ($name -notmatch $Protected) -and ($hasSmartTube -or $name -ne "com.google.android.youtube.tv")
}
if (-not $chosen) { Write-Output "Aucune appli à désactiver."; return }

if (-not $DryRun -and -not (Test-Path $StateFile)) {
    New-Item -ItemType Directory -Force -Path (Split-Path $StateFile) | Out-Null
    "# Désactivées par tools/projector/Set-ProjectorApps.ps1 ; -Undo les réactive." | Out-File -FilePath $StateFile -Encoding utf8
}
foreach ($package in $chosen) {
    Invoke-Adb @("shell", "pm disable-user --user 0 $package")
    # Written at once: if the next one fails, -Undo still knows this one.
    if (-not $DryRun) { $package | Out-File -FilePath $StateFile -Encoding utf8 -Append }
    Write-Output "Désactivée : $package"
}
