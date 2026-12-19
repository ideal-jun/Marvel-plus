#requires -Version 7.4
$ErrorActionPreference = 'Stop'
$file = Join-Path $PSScriptRoot '.env'
if (Test-Path $file) { throw 'Existing .env preserved.' }
$rsa = [Security.Cryptography.RSA]::Create(2048)
try {
    $values = foreach ($line in Get-Content "$PSScriptRoot/.env.example") {
        $name = $line.Split('=')[0]
        $value = switch ($name) {
            MARVEL_API_PRIVATE_KEY { [Convert]::ToBase64String($rsa.ExportPkcs8PrivateKey()) }
            MARVEL_API_PUBLIC_KEY { [Convert]::ToBase64String($rsa.ExportSubjectPublicKeyInfo()) }
            default { [Convert]::ToHexString([Security.Cryptography.RandomNumberGenerator]::GetBytes(32)) }
        }
        "$name=$value"
    }
    New-Item -ItemType File -Path $file -Value ($values -join [Environment]::NewLine) | Out-Null
} finally { $rsa.Dispose() }
