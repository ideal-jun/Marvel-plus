#requires -Version 7.4
param([ValidatePattern('^[a-z0-9][a-z0-9.-]{1,61}[a-z0-9]$')][string]$Bucket, [string]$ComposeFile)
. "$PSScriptRoot/data.ps1"
$directory = "$PSScriptRoot/backups/$(Get-Date -Format yyyyMMdd-HHmmss-fff)"
New-Item -ItemType Directory -Path $directory | Out-Null
$dump = "$directory/marvel-plus.sql"
docker compose @compose exec -T mysql sh -ec 'MYSQL_PWD="$MYSQL_ROOT_PASSWORD" mysqldump -uroot --single-transaction --no-tablespaces --set-gtid-purged=OFF --hex-blob --triggers --events --routines marvel-plus' > $dump
if ((Get-Content $dump -Tail 1) -notmatch 'Dump completed') { throw 'Incomplete dump' }
if ($Bucket) {
    $tmp = '/tmp/' + [guid]::NewGuid().ToString('N')
    try {
        Invoke-MarvelBucket backup $Bucket $tmp | Out-Host
        docker compose @compose cp "minio:$tmp" "$directory/objects"
    } finally {
        docker compose @compose exec -T minio sh -ec 'case "$1" in /tmp/????????????????????????????????) rm -rf -- "$1";; esac' sh $tmp
    }
}
Get-MarvelManifest $directory | Set-Content "$directory/sha256.txt"
$directory
