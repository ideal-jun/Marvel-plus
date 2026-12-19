param([switch]$Build)
$ErrorActionPreference = 'Stop'
& "$PSScriptRoot/stop.ps1"
& "$PSScriptRoot/start.ps1" -Build:$Build
