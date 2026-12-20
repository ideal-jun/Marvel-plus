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
$items = Get-ChildItem "$backend/script/sql/update/mysql/V*.sql" | Sort-Object { [version]($_.BaseName.Split('__')[0].Substring(1)) }
$pending = foreach ($file in $items) {
    if ($file.Name -notmatch '^(V\d+\.\d+\.\d+)__[a-z0-9_]+\.sql$') { throw 'Invalid migration name' }
    $version = $Matches[1]
    $content = (Get-Content $file.FullName -Raw).Replace("`r`n","`n").Trim()
    $hash = [Convert]::ToHexString([Security.Cryptography.SHA256]::HashData([Text.Encoding]::UTF8.GetBytes($content)))
    if ($known.ContainsKey($version)) {
        if ($known[$version] -ne $hash) { throw "Checksum changed for $version" }
        $known.Remove($version)
    } else {
        [pscustomobject]@{ Version=$version; Path=$file.FullName; Hash=$hash.ToLowerInvariant() }
    }
}
if ($known.Count) { throw 'Unknown schema version, check repository revision' }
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
