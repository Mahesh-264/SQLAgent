$ErrorActionPreference = 'Stop'
Set-Location $PSScriptRoot
if (Test-Path .env) { Write-Host '.env already exists; not overwriting.'; exit }
function New-Secret {
    $bytes = New-Object byte[] 32
    $rng = [System.Security.Cryptography.RandomNumberGenerator]::Create()
    try { $rng.GetBytes($bytes) } finally { $rng.Dispose() }
    return ([BitConverter]::ToString($bytes)).Replace('-', '').ToLowerInvariant()
}
$text = Get-Content .env.example -Raw
$text = $text.Replace('replace_me_root', (New-Secret)).Replace('replace_me_app', (New-Secret)).Replace('replace_me_reader', (New-Secret)).Replace('replace_with_a_long_random_secret', (New-Secret))
[System.IO.File]::WriteAllText((Join-Path $PSScriptRoot '.env'), $text, (New-Object System.Text.UTF8Encoding($false)))
Write-Host 'Created .env with local secrets. Demo mode is active.'
