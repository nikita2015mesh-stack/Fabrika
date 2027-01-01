param([switch]$Clean, [switch]$Smoke)
$ErrorActionPreference = 'Stop'
Push-Location $PSScriptRoot
try {
    if (Test-Path ../.tools/jdk21/bin/java.exe) { $env:JAVA_HOME = (Resolve-Path ../.tools/jdk21).Path }
    if (!$env:ANDROID_HOME) { $env:ANDROID_HOME = "$env:USERPROFILE\AppData\Local\Android\Sdk" }
    $tasks = @(':core:test', ':game:test', ':desktop:installDist', ':android:assembleDebug')
    if ($Clean) { $tasks = @('clean') + $tasks }
    if ($Smoke) { $tasks += ':desktop:smoke' }
    $log = Join-Path $PSScriptRoot 'check.log'
    & .\gradlew.bat @tasks --console=plain --continue *> $log
    $code = $LASTEXITCODE
    if ($code -ne 0) {
        Select-String -Path $log -Pattern '^e:|FAILED|^\* What went wrong|^>|Exception' -Context 0,1 |
            Where-Object { $_.Line -notmatch '^> Task .*[^D]$' } | Select-Object -Last 60
        throw "Gradle failed ($code). See $log"
    }
    Get-ChildItem core/build/test-results/test/TEST-*.xml,game/build/test-results/test/TEST-*.xml | ForEach-Object {
        $suite = ([xml](Get-Content -Raw -LiteralPath $_.FullName)).testsuite
        Write-Output "$($suite.name) tests=$($suite.tests) failed=$($suite.failures) errors=$($suite.errors)"
    }
    Copy-Item android/build/outputs/apk/debug/android-debug.apk ../Fabrika-Kotlin-debug.apk
    Get-Content $log -Tail 6
} finally { Pop-Location }
