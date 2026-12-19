param([switch]$Build)
. "$PSScriptRoot/common.ps1"
if (!(Test-Path "$PSScriptRoot/.env")) { throw 'Run init.ps1 once.' }
if (!(Test-Path "$frontend/node_modules/vite/bin/vite.js")) { throw 'Install frontend dependencies first.' }
if ($Build -or !(Test-Path "$backend/marvel-admin/target/marvel-admin.jar")) {
    if (Get-MarvelProcess api) { throw 'Stop the API before rebuilding.' }
    Push-Location $backend
    try { & ./mvnw.cmd -B -ntp -Pdev package } finally { Pop-Location }
}
Invoke-MarvelCompose up -d --wait
New-Item -ItemType Directory -Force -Path $runtime | Out-Null
$cfg = @{}
foreach ($line in Get-Content "$PSScriptRoot/.env") {
    if ($line -match '^([A-Z_]+)=(.+)$') { $cfg[$Matches[1]] = $Matches[2] }
}
function Start-MarvelProcess($name,$dir,$exe,$arguments,$variables) {
    if (Get-MarvelProcess $name) { return }
    $proc = Start-Process -FilePath $exe -WorkingDirectory $dir -ArgumentList $arguments -Environment $variables -WindowStyle Hidden -PassThru -RedirectStandardOutput "$runtime/$name.log" -RedirectStandardError "$runtime/$name.err"
    @{id=$proc.Id; ticks=$proc.StartTime.ToUniversalTime().Ticks} | ConvertTo-Json | Set-Content "$runtime/$name.json"
}
Start-MarvelProcess api $backend java.exe '-jar marvel-admin/target/marvel-admin.jar --server.address=127.0.0.1 --server.port=8080 --spring.profiles.active=dev' @{
    MARVEL_DB_URL='jdbc:mysql://127.0.0.1:13306/marvel-plus?serverTimezone=Asia/Shanghai&characterEncoding=utf8&allowPublicKeyRetrieval=true'
    MARVEL_DB_USERNAME='marvel_plus'
    MARVEL_DB_PASSWORD=$cfg.MARVEL_DB_PASSWORD
    SPRING_DATA_REDIS_HOST='127.0.0.1'
    SPRING_DATA_REDIS_PORT='16379'
    SPRING_DATA_REDIS_DATABASE='12'
    MARVEL_REDIS_PASSWORD=$cfg.MARVEL_REDIS_PASSWORD
    MARVEL_JWT_SECRET=$cfg.MARVEL_JWT_SECRET
    MARVEL_API_PUBLIC_KEY=$cfg.MARVEL_API_PUBLIC_KEY
    MARVEL_API_PRIVATE_KEY=$cfg.MARVEL_API_PRIVATE_KEY
}
Start-MarvelProcess web $frontend node.exe 'node_modules/vite/bin/vite.js --mode test --host 127.0.0.1 --port 9527 --strictPort' @{
    VITE_SERVICE_BASE_URL='http://127.0.0.1:8080'
    VITE_MARVEL_PUBLIC_KEY=$cfg.MARVEL_API_PUBLIC_KEY
}
foreach ($attempt in 1..60) {
    Start-Sleep -Seconds 2
    if (!(Get-MarvelProcess api) -or !(Get-MarvelProcess web)) { break }
    try {
        $health = Invoke-RestMethod 'http://127.0.0.1:9527/proxy-default/auth/code' -TimeoutSec 3
        if ($health.code -eq 200) { Write-Output 'http://127.0.0.1:9527'; return }
    } catch { continue }
}
throw "Startup failed. Check $runtime and run stop.ps1 before retrying."
