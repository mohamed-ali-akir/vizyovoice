<#
.SYNOPSIS
    Saves the projector's configuration (apps, permissions, settings) to docs/projector-state/<date>/.

.DESCRIPTION
    Read-only: nothing is changed on the projector. What is saved lets us see, later, what an update or a reset
    changed, and put back the apps the debloat script disabled.
    Never saved: the apps' private data (the VizyoVoice pairing token lives there), Wi-Fi networks, passwords,
    identifiers (android_id, Bluetooth address, serial number).

.EXAMPLE
    .\tools\projector\Backup-Projector.ps1 -Device 192.168.1.50:5555
#>
param(
    [Parameter(Mandatory = $true)][string]$Device,
    [string]$Adb = "$env:LOCALAPPDATA\Android\Sdk\platform-tools\adb.exe",
    [string]$OutRoot = (Join-Path $PSScriptRoot "..\..\docs\projector-state"),
    [switch]$DryRun
)

$ErrorActionPreference = "Stop"

# Lines that identify the device or the network, or hold a secret: never written to the repository.
$Private = '(?i)device_name|owner_info|android_id|bluetooth_address|bluetooth_name|serial|ssid|wifi_|password|passwd|token|secret|imei|mac_address|account|email|@'

function Invoke-Adb([string[]]$Arguments) {
    if ($DryRun) { Write-Output "adb -s $Device $($Arguments -join ' ')"; return @() }
    $output = & $Adb -s $Device @Arguments 2>&1
    if ($LASTEXITCODE -ne 0) { throw "adb $($Arguments -join ' ') failed: $output" }
    return $output
}

function Save([string]$Name, [string[]]$Arguments) {
    $lines = Invoke-Adb $Arguments | Where-Object { $_ -notmatch $Private }
    if ($DryRun) { $lines; return }
    $lines | Out-File -FilePath (Join-Path $OutDir $Name) -Encoding utf8
    Write-Output ("{0,-28} {1,5} lignes" -f $Name, @($lines).Count)
}

if (-not $DryRun) {
    & $Adb connect $Device | Out-Null
    $state = (& $Adb -s $Device get-state 2>&1)
    if ($state -ne "device") { throw "Projecteur injoignable ($Device) : réactivez « Débogage USB » puis adb connect." }
}

$OutDir = Join-Path $OutRoot (Get-Date -Format "yyyy-MM-dd")
if (-not $DryRun) { New-Item -ItemType Directory -Force -Path $OutDir | Out-Null }

Save "device.txt" @("shell", "getprop ro.product.model; getprop ro.build.version.release; getprop ro.build.version.sdk; getprop ro.build.display.id")
Save "packages-all.txt" @("shell", "pm list packages -f")
Save "packages-third-party.txt" @("shell", "pm list packages -3")
Save "packages-disabled.txt" @("shell", "pm list packages -d")
Save "settings-global.txt" @("shell", "settings list global")
Save "settings-secure.txt" @("shell", "settings list secure")
Save "settings-system.txt" @("shell", "settings list system")
Save "vizyovoice-permissions.txt" @("shell", "dumpsys package dev.vizyovoice.hub | grep -E 'versionName|granted=true|SYSTEM_ALERT_WINDOW'")
Save "appops-vizyovoice.txt" @("shell", "appops get dev.vizyovoice.hub")
Save "accessibility.txt" @("shell", "settings get secure enabled_accessibility_services")

if (-not $DryRun) { Write-Output "Sauvegardé dans $OutDir" }
