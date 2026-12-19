#requires -Version 7.4
$ErrorActionPreference = 'Stop'
$PSNativeCommandUseErrorActionPreference = $true
$backend = (Resolve-Path "$PSScriptRoot/../..").Path
$frontend = Join-Path (Split-Path $backend) 'marvel-admin-vuetify'
$runtime = Join-Path $PSScriptRoot '.runtime'
function Invoke-MarvelCompose {
    docker compose --env-file "$PSScriptRoot/.env" -f "$PSScriptRoot/compose.yml" @args
}
function Get-MarvelProcess([string]$Name) {
    $file = "$runtime/$Name.json"
    if (!(Test-Path $file)) { return }
    $state = Get-Content $file -Raw | ConvertFrom-Json
    $proc = Get-Process -Id $state.id -ErrorAction SilentlyContinue
    if ($proc -and $proc.StartTime.ToUniversalTime().Ticks -eq $state.ticks) { $proc }
}
