$ErrorActionPreference = "Stop"
$Root = $PSScriptRoot
$JdkHome = Get-ChildItem (Join-Path $Root ".tools\jdk") -Directory -Filter "jdk-17*" -ErrorAction SilentlyContinue |
    Select-Object -First 1 -ExpandProperty FullName
$SdkRoot = Join-Path $Root ".android-sdk"
if (-not $JdkHome -or -not (Test-Path (Join-Path $SdkRoot "platforms\android-35"))) {
    & (Join-Path $Root "setup.ps1")
    $JdkHome = Get-ChildItem (Join-Path $Root ".tools\jdk") -Directory -Filter "jdk-17*" |
        Select-Object -First 1 -ExpandProperty FullName
}
if (-not $JdkHome -and $env:JAVA_HOME) { $JdkHome = $env:JAVA_HOME }
if (-not $JdkHome) { throw "未找到 JDK 17，请先运行 setup.ps1。" }

$env:JAVA_HOME = $JdkHome
$env:ANDROID_HOME = $SdkRoot
$env:ANDROID_SDK_ROOT = $SdkRoot
$env:GRADLE_USER_HOME = Join-Path $Root ".gradle"
$env:PATH = "$JdkHome\bin;$SdkRoot\platform-tools;$env:PATH"

$KeyStoreDir = Join-Path $Root "keystore"
$KeyStoreProperties = Join-Path $Root "keystore.properties"
$KeyStore = Join-Path $KeyStoreDir "tickcam-release.p12"
New-Item -ItemType Directory -Path $KeyStoreDir -Force | Out-Null

if (-not (Test-Path $KeyStoreProperties)) {
    if (Test-Path $KeyStore) { throw "检测到已有密钥但缺少配置，请保留并恢复 keystore.properties，避免覆盖升级签名变化。" }
    $bytes = [byte[]]::new(36)
    $random = [Security.Cryptography.RandomNumberGenerator]::Create()
    $random.GetBytes($bytes)
    $random.Dispose()
    $password = [Convert]::ToBase64String($bytes).Replace('+', '-').Replace('/', '_').TrimEnd('=')
    try {
        $env:TICKCAM_NEW_STORE_PASSWORD = $password
        & (Join-Path $JdkHome "bin\keytool.exe") -genkeypair -keystore $KeyStore -storetype PKCS12 `
            -storepass:env TICKCAM_NEW_STORE_PASSWORD -keypass:env TICKCAM_NEW_STORE_PASSWORD -alias tickcam -keyalg RSA -keysize 3072 -validity 10000 `
            -dname "CN=TickCam, OU=Open Source, O=ykzzzzzzz"
    } finally {
        $env:TICKCAM_NEW_STORE_PASSWORD = $null
    }
    if ($LASTEXITCODE -ne 0) { throw "Release 签名密钥创建失败。" }
    $content = "storeFile=keystore/tickcam-release.p12`nstorePassword=$password`nkeyAlias=tickcam`nkeyPassword=$password`n"
    [IO.File]::WriteAllText($KeyStoreProperties, $content, [Text.UTF8Encoding]::new($false))
    $identity = [Security.Principal.WindowsIdentity]::GetCurrent().Name
    & icacls.exe $KeyStore /inheritance:r /grant:r "${identity}:(F)" | Out-Null
    & icacls.exe $KeyStoreProperties /inheritance:r /grant:r "${identity}:(F)" | Out-Null
    $password = $null
    Write-Host "已创建项目独立 Release 密钥。请离线备份 keystore 目录和 keystore.properties。"
}

& (Join-Path $Root "gradlew.bat") -p $Root --no-daemon test lintRelease assembleRelease
if ($LASTEXITCODE -ne 0) { throw "测试、Lint 或 Release 构建失败。" }

$SourceApk = Join-Path $Root "app\build\outputs\apk\release\app-release.apk"
$ReleaseDir = Join-Path $Root "release"
$Apk = Join-Path $ReleaseDir "TickCam-v1.0.0.apk"
New-Item -ItemType Directory -Path $ReleaseDir -Force | Out-Null
Copy-Item $SourceApk $Apk -Force

$Signer = Join-Path $SdkRoot "build-tools\35.0.0\apksigner.bat"
& $Signer verify --verbose --print-certs $Apk
if ($LASTEXITCODE -ne 0) { throw "APK 签名验证失败。" }

$Hash = (Get-FileHash -Algorithm SHA256 $Apk).Hash.ToLowerInvariant()
$HashFile = "$Apk.sha256"
[IO.File]::WriteAllText($HashFile, "$Hash  TickCam-v1.0.0.apk`n", [Text.UTF8Encoding]::new($false))
$Size = (Get-Item $Apk).Length
Write-Host "APK=$Apk"
Write-Host "APK_SIZE=$Size"
Write-Host "APK_SHA256=$Hash"
Write-Host "SHA256_FILE=$HashFile"
