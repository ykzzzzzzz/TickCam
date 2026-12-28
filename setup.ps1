$ErrorActionPreference = "Stop"
$Root = $PSScriptRoot
$Tools = Join-Path $Root ".tools"
$SdkRoot = Join-Path $Root ".android-sdk"
$Downloads = Join-Path $Tools ("downloads-" + [guid]::NewGuid().ToString("N"))

function Test-Jdk17([string]$JdkPath) {
    if (-not $JdkPath) { return $false }
    $java = Join-Path $JdkPath "bin\java.exe"
    if (-not (Test-Path $java)) { return $false }
    $version = (cmd.exe /d /c "`"$java`" -version 2>&1" | Out-String)
    return $version -match 'version "17\.'
}

function Expand-OfficialArchive([string]$Archive, [string]$Destination) {
    if (Test-Path $Destination) { throw "下载解压目录已存在。" }
    New-Item -ItemType Directory -Path $Destination -Force | Out-Null
    Expand-Archive -LiteralPath $Archive -DestinationPath $Destination -Force
}

New-Item -ItemType Directory -Path $Tools, $SdkRoot, $Downloads, (Join-Path $Root ".gradle") -Force | Out-Null

if (-not (Get-Command git -ErrorAction SilentlyContinue)) {
    throw "未找到 Git，请先安装 Git for Windows 并重新打开终端。"
}

$JdkHome = Get-ChildItem (Join-Path $Tools "jdk") -Directory -Filter "jdk-17*" -ErrorAction SilentlyContinue |
    Where-Object { Test-Jdk17 $_.FullName } | Select-Object -First 1 -ExpandProperty FullName
if (-not $JdkHome -and (Test-Jdk17 $env:JAVA_HOME)) {
    $JdkHome = $env:JAVA_HOME
}
if (-not $JdkHome) {
    $jdkDownload = Join-Path $Downloads "jdk"
    $jdkExtract = Join-Path $Downloads "jdk-extracted"
    New-Item -ItemType Directory -Path $jdkDownload -Force | Out-Null
    $archive = Join-Path $jdkDownload "jdk17.zip"
    Invoke-WebRequest -Uri "https://api.adoptium.net/v3/binary/latest/17/ga/windows/x64/jdk/hotspot/normal/eclipse" -OutFile $archive
    Expand-OfficialArchive $archive $jdkExtract
    $jdkTarget = Join-Path $Tools "jdk"
    New-Item -ItemType Directory -Path $jdkTarget -Force | Out-Null
    Copy-Item (Join-Path $jdkExtract "jdk-17*") $jdkTarget -Recurse -Force
    $JdkHome = Get-ChildItem $jdkTarget -Directory -Filter "jdk-17*" | Select-Object -First 1 -ExpandProperty FullName
}
if (-not (Test-Jdk17 $JdkHome)) { throw "JDK 17 配置失败。" }

$env:JAVA_HOME = $JdkHome
$env:ANDROID_HOME = $SdkRoot
$env:ANDROID_SDK_ROOT = $SdkRoot
$env:GRADLE_USER_HOME = Join-Path $Root ".gradle"
$env:PATH = "$JdkHome\bin;$SdkRoot\platform-tools;$Tools\gh\bin;$env:PATH"

$SdkManager = Join-Path $SdkRoot "cmdline-tools\latest\bin\sdkmanager.bat"
if (-not (Test-Path $SdkManager)) {
    $sdkDownload = Join-Path $Downloads "android-cli"
    $sdkExtract = Join-Path $Downloads "android-cli-extracted"
    New-Item -ItemType Directory -Path $sdkDownload -Force | Out-Null
    $archive = Join-Path $sdkDownload "commandlinetools.zip"
    Invoke-WebRequest -Uri "https://dl.google.com/android/repository/commandlinetools-win-13114758_latest.zip" -OutFile $archive
    Expand-OfficialArchive $archive $sdkExtract
    $latest = Join-Path $SdkRoot "cmdline-tools\latest"
    New-Item -ItemType Directory -Path $latest -Force | Out-Null
    Copy-Item (Join-Path $sdkExtract "cmdline-tools\*") $latest -Recurse -Force
}

$GhExe = Join-Path $Tools "gh\bin\gh.exe"
if (-not (Test-Path $GhExe)) {
    $ghDownload = Join-Path $Downloads "gh"
    $ghExtract = Join-Path $Downloads "gh-extracted"
    New-Item -ItemType Directory -Path $ghDownload -Force | Out-Null
    $release = Invoke-RestMethod -Uri "https://api.github.com/repos/cli/cli/releases/latest"
    $asset = $release.assets | Where-Object { $_.name -match "windows_amd64\.zip$" } | Select-Object -First 1
    if (-not $asset) { throw "未找到 GitHub CLI Windows 下载包。" }
    $archive = Join-Path $ghDownload "gh.zip"
    Invoke-WebRequest -Uri $asset.browser_download_url -OutFile $archive
    Expand-OfficialArchive $archive $ghExtract
    $ghTarget = Join-Path $Tools "gh"
    New-Item -ItemType Directory -Path $ghTarget -Force | Out-Null
    if (Test-Path (Join-Path $ghExtract "bin\gh.exe")) {
        Copy-Item (Join-Path $ghExtract "*") $ghTarget -Recurse -Force
    } else {
        $ghHome = Get-ChildItem $ghExtract -Directory | Select-Object -First 1
        if ($ghHome) {
            Copy-Item (Join-Path $ghHome.FullName "*") $ghTarget -Recurse -Force
        } else {
            Copy-Item (Join-Path $ghExtract "*") $ghTarget -Recurse -Force
        }
    }
}

$licenseFiles = Join-Path $SdkRoot "licenses"
if (-not (Test-Path $licenseFiles) -or -not (Get-ChildItem $licenseFiles -File -ErrorAction SilentlyContinue)) {
    Write-Host "请阅读 Android SDK 许可证，并在提示时输入 y 接受。"
    & $SdkManager --licenses
    if ($LASTEXITCODE -ne 0) { throw "Android SDK 许可证尚未全部接受。" }
}

& $SdkManager "platform-tools" "platforms;android-35" "build-tools;35.0.0"
if ($LASTEXITCODE -ne 0) { throw "Android SDK 组件安装失败。" }

$escapedSdk = $SdkRoot.Replace('\', '\\')
[IO.File]::WriteAllText((Join-Path $Root "local.properties"), "sdk.dir=$escapedSdk`n", [Text.UTF8Encoding]::new($false))

$Wrapper = Join-Path $Root "gradlew.bat"
if (-not (Test-Path $Wrapper)) { throw "Gradle Wrapper 不存在，请使用完整 TickCam 源码。" }
& $Wrapper --version --no-daemon
if ($LASTEXITCODE -ne 0) { throw "Gradle 环境验证失败。" }

& (Join-Path $SdkRoot "platform-tools\adb.exe") --version
& $GhExe --version

if (Test-Path $Downloads) { Remove-Item $Downloads -Recurse -Force }
Write-Host "TickCam 开发环境已就绪。所有新增工具和缓存均位于项目目录内。"
Write-Host "JAVA_HOME=$JdkHome"
Write-Host "ANDROID_HOME=$SdkRoot"
Write-Host "GRADLE_USER_HOME=$env:GRADLE_USER_HOME"
