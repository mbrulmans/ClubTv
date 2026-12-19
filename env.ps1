# Build environment for this project. Dot-source it in a PowerShell session before building:
#   . "C:\Temp\Android TV - Club-app\env.ps1"
$root = $PSScriptRoot
$env:JAVA_HOME        = Join-Path $root 'tools\jdk-17'
$env:ANDROID_HOME     = Join-Path $root 'tools\android-sdk'
$env:ANDROID_SDK_ROOT = $env:ANDROID_HOME
$env:GRADLE_USER_HOME = Join-Path $root 'tools\gradle-home'
$adbDir = Join-Path $env:LOCALAPPDATA 'Microsoft\WinGet\Packages\Google.PlatformTools_Microsoft.Winget.Source_8wekyb3d8bbwe\platform-tools'
$env:Path = "$env:JAVA_HOME\bin;$env:ANDROID_HOME\platform-tools;$adbDir;$env:Path"
Write-Host "JAVA_HOME=$env:JAVA_HOME"
Write-Host "ANDROID_HOME=$env:ANDROID_HOME"
Write-Host "GRADLE_USER_HOME=$env:GRADLE_USER_HOME"
