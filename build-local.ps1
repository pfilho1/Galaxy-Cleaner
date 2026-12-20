param([switch]$Verify)
$ErrorActionPreference = 'Stop'
Push-Location $PSScriptRoot
try {
    $portableJava = Get-ChildItem -LiteralPath '.tools\java' -Directory -ErrorAction SilentlyContinue | Select-Object -First 1
    if ($portableJava) { $env:JAVA_HOME = $portableJava.FullName }
    if (Test-Path -LiteralPath '.tools\sdk') { $env:ANDROID_HOME = Join-Path $PSScriptRoot '.tools\sdk' }
    $env:GRADLE_USER_HOME = Join-Path $PSScriptRoot '.tools\gradle-home'
    $gradle = if (Test-Path -LiteralPath '.tools\gradle-8.11.1\bin\gradle.bat') { '.tools\gradle-8.11.1\bin\gradle.bat' } else { '.\gradlew.bat' }
    $tasks = if ($Verify) { @('test', ':app:lintDebug', ':app:assembleDebug') } else { @(':app:assembleDebug') }
    & $gradle @tasks --no-daemon --console=plain
    if ($LASTEXITCODE -ne 0) { throw 'A compilação ou verificação falhou.' }
    New-Item -ItemType Directory -Path 'dist' -Force | Out-Null
    Copy-Item -LiteralPath 'app\build\outputs\apk\debug\app-debug.apk' -Destination 'dist\Galaxy-Cleaner-0.2.0.apk' -Force
    Get-FileHash -LiteralPath 'dist\Galaxy-Cleaner-0.2.0.apk' -Algorithm SHA256
} finally { Pop-Location }
