#requires -Version 7.4
param([Parameter(Mandatory)][string]$Backup,
      [Parameter(Mandatory)][ValidatePattern('^marvel_restore_[a-z0-9_]+$')][string]$Database,
      [ValidatePattern('^marvel-restore-[a-z0-9-]+$')][string]$Bucket, [string]$ComposeFile)
. "$PSScriptRoot/data.ps1"
$directory = (Get-Item -LiteralPath $Backup).FullName
if (Compare-Object @(Get-Content "$directory/sha256.txt") @(Get-MarvelManifest $directory)) { throw 'Backup checksum mismatch' }
if ($Bucket -and !(Test-Path "$directory/objects")) { throw 'No objects in backup' }
Invoke-MarvelSql "create database $Database character set utf8mb4 collate utf8mb4_general_ci"
Import-MarvelSql "$directory/marvel-plus.sql" $Database
Invoke-MarvelSql 'select count(*) from sys_menu' $Database
if ($Bucket) {
    $tmp = '/tmp/' + [guid]::NewGuid().ToString('N')
    try {
        docker compose @compose cp "$directory/objects" "minio:$tmp"
        Invoke-MarvelBucket restore $Bucket $tmp
    } finally {
        docker compose @compose exec -T minio sh -ec 'case "$1" in /tmp/????????????????????????????????) rm -rf -- "$1";; esac' sh $tmp
    }
}
