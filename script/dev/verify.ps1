#requires -Version 7.4
$ErrorActionPreference = 'Stop'
foreach ($url in 'http://127.0.0.1:8080', 'http://127.0.0.1:9527/proxy-default') {
    $health = Invoke-RestMethod "$url/actuator/health" -TimeoutSec 10 -ResponseHeadersVariable headers
    if ($health.status -ne 'UP' -or !$headers['X-Trace-Id']) { throw "Health check failed for $url" }
    if ((Invoke-RestMethod "$url/auth/code" -TimeoutSec 10).code -ne 200) { throw "Captcha failed for $url" }
    Write-Output "$url OK"
}
if ((Invoke-WebRequest 'http://127.0.0.1:9527/login' -TimeoutSec 10).StatusCode -ne 200) { throw 'Login page unavailable' }
