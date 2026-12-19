. "$PSScriptRoot/common.ps1"
foreach ($name in 'web','api') {
    $proc = Get-MarvelProcess $name
    if ($proc) { Stop-Process -InputObject $proc; $proc.WaitForExit() }
}
Invoke-MarvelCompose stop
