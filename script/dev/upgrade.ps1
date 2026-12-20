#requires -Version 7.4
param([switch]$Apply, [string]$ComposeFile,
      [ValidatePattern('^(marvel-plus|marvel_restore_[a-z0-9_]+)$')][string]$Database='marvel-plus')
. "$PSScriptRoot/data.ps1"
$exists = Invoke-MarvelSql "select count(*) from information_schema.tables where table_schema=database() and table_name='sys_schema_history'" $Database
$known = @{}
if ($exists -eq '1') {
    foreach ($row in (Invoke-MarvelSql 'select version_id,checksum_sha from sys_schema_history' $Database)) {
        $key,$value = $row -split '\s+'
        $known[$key] = $value
    }
}
. "$PSScriptRoot/migrations.ps1"
$pending = Get-MarvelPendingMigration -Known $known
if (!$pending) { Write-Output 'Schema is current'; return }
$pending | Format-Table Version,Path
if (!$Apply) { return }
if ($Database -eq 'marvel-plus') {
    if (Get-NetTCPConnection -State Listen -LocalPort 8080 -ErrorAction SilentlyContinue) { throw 'Stop backend before applying migrations' }
    & "$PSScriptRoot/backup.ps1" -ComposeFile $ComposeFile
}
Invoke-MarvelSql 'CREATE TABLE IF NOT EXISTS sys_schema_history (version_id VARCHAR(32) NOT NULL PRIMARY KEY, checksum_sha VARCHAR(64) NOT NULL, applied_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP)' $Database
foreach ($item in $pending) {
    Import-MarvelSql $item.Path $Database
    Invoke-MarvelSql "insert into sys_schema_history(version_id,checksum_sha) values ('$($item.Version)','$($item.Hash)')" $Database
    Write-Output "Applied $($item.Version)"
}
