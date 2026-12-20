#requires -Version 7.4
# 本地升级和 CI 共用相同的版本顺序、校验和与历史检查。
function Get-MarvelPendingMigration {
    param([hashtable]$Known = @{}, [string]$Directory = "$PSScriptRoot/../sql/update/mysql")
    $remaining = $Known.Clone()
    $versions = @{}
    $files = foreach ($file in Get-ChildItem -LiteralPath $Directory -Filter '*.sql' -File) {
        if ($file.Name -cnotmatch '^(V(0|[1-9]\d*)\.(0|[1-9]\d*)\.(0|[1-9]\d*))__[a-z0-9_]+\.sql$') {
            throw "Invalid migration name $($file.Name)"
        }
        $id = $Matches[1]
        if ($versions.ContainsKey($id)) { throw "Duplicate migration $id" }
        $versions[$id] = $true
        $content = [IO.File]::ReadAllText($file.FullName).Replace("`r`n","`n").Trim()
        if (!$content) { throw "Empty migration $id" }
        $hash = [Convert]::ToHexString([Security.Cryptography.SHA256]::HashData([Text.Encoding]::UTF8.GetBytes($content)))
        [pscustomobject]@{ Version=$id; Path=$file.FullName; Hash=$hash.ToLowerInvariant() }
    }
    $gap = $false
    $pending = foreach ($file in $files | Sort-Object { [version]$_.Version.Substring(1) }) {
        $id = $file.Version
        if (!$remaining.ContainsKey($id)) {
            $gap = $true
            $file
            continue
        }
        if ($gap) { throw "Missing or backfilled migration before $id" }
        if ($remaining[$id] -ne $file.Hash) { throw "Checksum changed for $id" }
        $remaining.Remove($id)
    }
    if ($remaining.Count) { throw "Unknown schema version: $($remaining.Keys -join ', ')" }
    return $pending
}
