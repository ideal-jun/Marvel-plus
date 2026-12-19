. "$PSScriptRoot/common.ps1"
Invoke-MarvelCompose ps -a
foreach ($name in 'api','web') {
    $proc = Get-MarvelProcess $name
    [pscustomobject]@{Name=$name; Running=[bool]$proc; ProcessId=$proc.Id}
}
