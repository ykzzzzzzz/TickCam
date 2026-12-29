param(
    [string]$ApkPath = (Join-Path $PSScriptRoot "release\TickCam-v1.0.3.apk"),
    [string]$DeviceSerial = ""
)

$ErrorActionPreference = "Stop"
$Adb = Join-Path $PSScriptRoot ".android-sdk\platform-tools\adb.exe"
if (-not (Test-Path $Adb)) { throw "未找到 ADB，请先运行 setup.ps1。" }
if (-not (Test-Path $ApkPath)) { throw "未找到 APK，请先运行 build.ps1。" }

$arguments = @()
if ($DeviceSerial) { $arguments += @("-s", $DeviceSerial) }
$deviceList = & $Adb devices
$authorized = $deviceList | Where-Object { $_ -match "`tdevice$" }
if (-not $authorized) { throw "未发现已授权的 Android 真机，请连接设备并允许 USB 调试。" }
if ($authorized.Count -gt 1 -and -not $DeviceSerial) { throw "检测到多台设备，请使用 -DeviceSerial 指定设备。" }

& $Adb @arguments install -r $ApkPath
if ($LASTEXITCODE -ne 0) { throw "APK 安装失败。" }
Write-Host "TickCam v1.0.3 已安装。"
