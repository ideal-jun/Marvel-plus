#requires -Version 7.4
. "$PSScriptRoot/common.ps1"
New-Item -ItemType Directory -Force -Path "$PSScriptRoot/backups" | Out-Null
$file = "$PSScriptRoot/backups/marvel-plus-$(Get-Date -Format yyyyMMdd-HHmmss-fff).sql"
docker compose --env-file "$PSScriptRoot/.env" -f "$PSScriptRoot/compose.yml" exec -T mysql sh -ec 'MYSQL_PWD="$MYSQL_ROOT_PASSWORD" mysqldump -uroot --single-transaction --no-tablespaces --set-gtid-purged=OFF --hex-blob --triggers --events --routines marvel-plus' > "$file.partial"
if ((Get-Content "$file.partial" -Tail 1) -notmatch 'Dump completed') { throw 'Incomplete dump' }
Move-Item -LiteralPath "$file.partial" -Destination $file
Get-FileHash $file
