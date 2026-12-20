#requires -Version 7.4
. "$PSScriptRoot/common.ps1"
$compose = @('--env-file', "$PSScriptRoot/.env", '-f', "$PSScriptRoot/compose.yml")
if ($ComposeFile) {
    $file = Get-Item -LiteralPath $ComposeFile
    $compose = @('--env-file', "$($file.DirectoryName)/.env", '-f', $file.FullName)
}
function Invoke-MarvelSql([string]$Query, [string]$Database = 'marvel-plus') {
    $Query | docker compose @compose exec -T mysql sh -ec 'MYSQL_PWD="$MYSQL_ROOT_PASSWORD" mysql --default-character-set=utf8mb4 -uroot -BN "$1"' sh $Database
}
function Import-MarvelSql([string]$Source, [string]$Database) {
    $tmp = '/tmp/' + [guid]::NewGuid().ToString('N') + '.sql'
    docker compose @compose cp $Source "mysql:$tmp"
    docker compose @compose exec -T mysql sh -ec 'trap ''rm -f "$2"'' EXIT; MYSQL_PWD="$MYSQL_ROOT_PASSWORD" mysql --default-character-set=utf8mb4 -uroot "$1" < "$2"' sh $Database $tmp
}
function Invoke-MarvelBucket([string]$Operation, [string]$Name, [string]$Stage) {
    $cmd = 'mc alias set localbackup http://localhost:9000 "$MINIO_ROOT_USER" "$MINIO_ROOT_PASSWORD" >/dev/null; '
    if ($Operation -eq 'backup') {
        $cmd += 'mkdir "$2"; mc mirror --quiet "localbackup/$1" "$2"'
    } else {
        $cmd += 'mc mb "localbackup/$1"; mc mirror --quiet "$2" "localbackup/$1"'
    }
    docker compose @compose exec -T minio sh -ec $cmd sh $Name $Stage
}
function Get-MarvelManifest([string]$Folder) {
    Get-ChildItem -LiteralPath $Folder -File -Recurse -Force | Sort-Object FullName | ForEach-Object {
        $name = [IO.Path]::GetRelativePath($Folder, $_.FullName).Replace('\','/')
        if ($name -ne 'sha256.txt') { "$( (Get-FileHash -LiteralPath $_.FullName).Hash )  $name" }
    }
}
