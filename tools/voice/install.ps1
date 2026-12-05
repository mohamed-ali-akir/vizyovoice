# Installs the VizyoVoice speech server on this PC (run once, from this folder or anywhere).
# - copies voice_server.py next to Piper in %USERPROFILE%\VizyoVoice\piper (not AppData: packaged apps redirect it)
# - creates the scheduled task "VizyoVoice" that starts it, hidden, at each logon of the current user
# - with administrator rights only: opens TCP port 5002 to the local subnet only (home Wi-Fi is often classed "Public")
# Piper (piper\piper.exe) and the voice fr_FR-siwis-medium.onnx(.json) must already be in that folder.

$ErrorActionPreference = 'Stop'
$piperDir = Join-Path $env:USERPROFILE 'VizyoVoice\piper'
$port = 5002

foreach ($needed in @('piper\piper.exe', 'fr_FR-siwis-medium.onnx', 'fr_FR-siwis-medium.onnx.json')) {
    if (-not (Test-Path (Join-Path $piperDir $needed))) { throw "Missing $needed in $piperDir" }
}
Copy-Item (Join-Path $PSScriptRoot 'voice_server.py') $piperDir -Force

$pythonw = (Get-Command pythonw.exe -ErrorAction Stop).Source
if ($pythonw -like '*\WindowsApps\*') {
    # The Microsoft Store alias cannot be started by the task scheduler: use the real interpreter.
    $pythonw = Join-Path (Split-Path (Get-Command python.exe -All | Where-Object { $_.Source -notlike '*\WindowsApps\*' } | Select-Object -First 1).Source) 'pythonw.exe'
}

$action = New-ScheduledTaskAction -Execute $pythonw -Argument "`"$piperDir\voice_server.py`" --port $port" -WorkingDirectory $piperDir
$trigger = New-ScheduledTaskTrigger -AtLogOn -User "$env:USERDOMAIN\$env:USERNAME"
$settings = New-ScheduledTaskSettingsSet -AllowStartIfOnBatteries -DontStopIfGoingOnBatteries -ExecutionTimeLimit ([TimeSpan]::Zero) `
    -RestartCount 3 -RestartInterval (New-TimeSpan -Minutes 1)
Register-ScheduledTask -TaskName 'VizyoVoice' -Action $action -Trigger $trigger -Settings $settings `
    -Description 'VizyoVoice: French speech (Piper) for the projector, port 5002, local network only' -Force | Out-Null
Start-ScheduledTask -TaskName 'VizyoVoice'
Write-Output "Scheduled task VizyoVoice registered and started ($pythonw)."

$admin = ([Security.Principal.WindowsPrincipal][Security.Principal.WindowsIdentity]::GetCurrent()).IsInRole([Security.Principal.WindowsBuiltInRole]::Administrator)
if ($admin) {
    Get-NetFirewallRule -DisplayName 'VizyoVoice' -ErrorAction SilentlyContinue | Remove-NetFirewallRule
    New-NetFirewallRule -DisplayName 'VizyoVoice' -Direction Inbound -Protocol TCP -LocalPort $port `
        -RemoteAddress LocalSubnet -Profile Private,Public -Action Allow | Out-Null
    Write-Output "Firewall: port $port open to the local subnet only."
} else {
    Write-Output "Firewall not changed (needs administrator). If the projector cannot reach the voice, run as administrator:"
    Write-Output "New-NetFirewallRule -DisplayName VizyoVoice -Direction Inbound -Protocol TCP -LocalPort $port -RemoteAddress LocalSubnet -Profile Private,Public -Action Allow"
}
