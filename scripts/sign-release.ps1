#Requires -Version 7.0
# Sign an unsigned Glenten R8 build on Windows. Never place the signing files in this repository.
param(
    [string]$BuildTools = (Join-Path $env:ANDROID_HOME 'build-tools\36.0.0'),
    [string]$SigningDir = (Join-Path $HOME '.android\Glance')
)
$ErrorActionPreference = 'Stop'
if (-not $IsWindows) { throw 'This signing profile uses Windows DPAPI.' }
$root = Split-Path -Parent $PSScriptRoot
$apkDir = Join-Path $root 'app\build\outputs\apk\release'
$meta = Get-Content -LiteralPath (Join-Path $apkDir 'output-metadata.json') -Raw | ConvertFrom-Json
$artifact = $meta.elements[0]
if ($meta.applicationId -ne 'dev.standplay.preview' -or $artifact.outputFile -ne 'app-release-unsigned.apk' -or
    $artifact.versionName -notmatch '^[0-9]+(\.[0-9]+){1,2}$') {
    throw 'Expected an unsigned Glenten release. Run :app:assembleRelease without testSigning.'
}
$unsigned = Join-Path $apkDir $artifact.outputFile
$target = Join-Path $root ('build\releases\v' + $artifact.versionName)
New-Item -ItemType Directory -Force -Path $target | Out-Null
$base = 'Glenten-v' + $artifact.versionName
$signed = Join-Path $target ($base + '.apk')
$tool = Join-Path $BuildTools 'apksigner.bat'
$pass = Get-Content -LiteralPath (Join-Path $SigningDir 'password.dpapi') -Raw | ConvertTo-SecureString
try {
    $env:GLANCE_STORE_PASS = $pass | ConvertFrom-SecureString -AsPlainText
    & $tool sign --ks (Join-Path $SigningDir 'glance-release.p12') --ks-key-alias glance --ks-pass env:GLANCE_STORE_PASS --out $signed $unsigned
    if ($LASTEXITCODE -ne 0) { throw 'APK signing failed.' }
} finally {
    Remove-Item Env:GLANCE_STORE_PASS -ErrorAction SilentlyContinue
    $pass.Dispose()
}
$verification = & $tool verify --verbose --print-certs $signed
if ($LASTEXITCODE -ne 0 -or -not ($verification -match 'certificate SHA-256 digest: ecb7ca3fe5b8496c8c61e662f6cdd19b7869f3a099fc626cc4aa4f82ee871a94')) {
    throw 'Signature verification failed or certificate differs from the Glenten release identity.'
}
$verification
Copy-Item -LiteralPath (Join-Path $root 'app\build\outputs\mapping\release\mapping.txt') -Destination (Join-Path $target ($base + '-mapping.txt'))
$hash = (Get-FileHash -LiteralPath $signed -Algorithm SHA256).Hash.ToLowerInvariant()
"$hash  $base.apk" | Set-Content -LiteralPath ($signed + '.sha256') -Encoding ascii
Write-Output $signed
Write-Output $hash
