# TickCam 时间相机

免费、无广告、完全离线的原生 Android 实时时间水印相机。适用于机器人测试、日常拍摄和故障记录，将手机系统时间（可选三位毫秒）永久写入 JPEG 照片像素和 MP4 视频帧。

- 包名：`com.kaiu.tickcam`
- 当前版本：`v1.0.4`（versionCode 5）
- 最低系统：Android 10（API 29）
- 开源协议：MIT，Copyright (c) 2026 ykzzzzzzz

> **待真机验收**　尚未在手机上验证 MP4 逐秒水印、前置镜像、旋转与长时间录像。用于故障取证前，请先试录并回放检查。

## 核心功能

- 点击快门或按音量键拍照，相机取得照片后，取景区会闪白约 0.18 秒。该效果不会触发实体闪光灯，也不会写入照片。请以保存提示确认文件已写入。

- 打开即进入相机，支持拍照/录像、前后摄像头、双指缩放、点击对焦和闪光灯。
- 音量键拍照，横竖屏拍摄，录像声音开关，1080P/720P 清晰度。
- 默认显示 `yyyy-MM-dd HH:mm:ss`，可切换为 `HH:mm:ss`。
- 照片和视频新增三位毫秒水印。在「设置 → 时间格式」选择「日期加时间（毫秒）」或「仅时间（毫秒）」。默认仍显示到秒。水印过宽时会自动缩小字号。
- 视频水印直接嵌入 MP4。视频按帧读取系统时间。30 FPS 下相邻帧约隔 33 毫秒，三位毫秒显示不保证曝光时间有 1 毫秒的测量精度。
- 照片使用拍摄开始回调时的系统时间，水印直接写入 JPEG 像素。
- 字号、颜色、文字透明度、描边、半透明背景、四角位置和拖动位置。
- 设置实时预览、自动保存，重启后继续使用。
- 录像红色状态、独立时长计时、前台录像屏幕常亮，不设人为时长上限。
- 最近拍摄缩略图入口，照片与视频通过 MediaStore 保存并可直接查看。

应用永久免费，无会员、内购、账号、广告、统计、追踪、云服务和任何联网 API。

## 下载与安装

前往 [GitHub Releases](https://github.com/ykzzzzzzz/TickCam/releases/latest) 下载：

- [TickCam-v1.0.4.apk](https://github.com/ykzzzzzzz/TickCam/releases/download/v1.0.4/TickCam-v1.0.4.apk)
- [TickCam-v1.0.4.apk.sha256](https://github.com/ykzzzzzzz/TickCam/releases/download/v1.0.4/TickCam-v1.0.4.apk.sha256)

安装前允许系统安装来自当前文件管理器或浏览器的应用。Windows 可校验：

```powershell
Get-FileHash -Algorithm SHA256 .\TickCam-v1.0.4.apk
Get-Content .\TickCam-v1.0.4.apk.sha256
```

也可连接已授权的 ADB 真机后运行：

```powershell
powershell -ExecutionPolicy Bypass -File .\install.ps1
```

## 开发环境

- Windows 10/11、PowerShell 5.1 或更高版本。
- JDK 17。
- Android SDK Command-line Tools 19.0、Platform 35、Build Tools 35.0.0、Platform Tools。
- Gradle 8.9、Android Gradle Plugin 8.7.3、Kotlin 1.9.24。
- AndroidX CameraX 1.4.1。

不需要 Android Studio，不需要模拟器。自动脚本优先复用兼容 JDK，其余 SDK、命令行工具、Gradle 缓存和下载均放在项目目录，不修改系统全局环境变量。

## Windows 环境配置

```powershell
git clone https://github.com/ykzzzzzzz/TickCam.git
cd TickCam
powershell -ExecutionPolicy Bypass -File .\setup.ps1
```

首次安装 Android SDK 时，按脚本提示阅读许可证并输入 `y`。脚本会验证 Gradle 和 ADB，并清理不再需要的下载压缩包。可重复执行。

## 构建正式 APK

```powershell
powershell -ExecutionPolicy Bypass -File .\build.ps1
```

脚本会执行单元测试、Lint 和 Release 构建。首次构建在项目 `keystore/` 中生成独立密钥，并将密码保存在被 Git 忽略的 `keystore.properties`。请离线备份这两个位置；丢失密钥会无法对后续版本进行同签名覆盖升级。脚本不会输出密码。

输出：

```text
release/TickCam-v1.0.4.apk
release/TickCam-v1.0.4.apk.sha256
```

仅需调试构建时：

```powershell
.\gradlew.bat assembleDebug
```

## 项目结构

```text
app/src/main/java/com/kaiu/tickcam/
├── MainActivity.kt                 # 相机、拍摄、手势与录像生命周期
├── camera/WatermarkFrameRenderer.kt # CameraX 帧旋转、裁剪与镜像处理
├── settings/SettingsRepository.kt   # DataStore 设置持久化
├── storage/MediaStoreManager.kt     # JPEG/MP4 本地保存
├── ui/                              # 设置页和实时预览
└── watermark/                       # 时间格式、布局、配置和 Canvas 渲染
app/src/test/                        # 单元与 Robolectric 测试
setup.ps1                            # 项目级环境配置
build.ps1                            # 测试、签名、打包和校验
install.ps1                          # ADB 覆盖安装
```

## 水印渲染技术

视频和预览使用 `androidx.camera:camera-effects` 的 `OverlayEffect`，队列深度为 0，减少额外缓存和延迟。每帧绘制时读取系统时间，和传感器曝光时刻可能存在处理延迟。预览按比例完整显示，前置视频启用镜像。在 CameraX 提供的透明 Canvas 上绘制。渲染器依据 `cropRect`、`rotationDegrees` 和 `isMirroring` 做逆变换，以保持文字方向和位置，实际效果待真机验证。停止编码前水印已经成为视频帧的一部分，因此复制到其他设备后仍然可见。

照片在 `onCaptureStarted` 记录系统时间，`onCaptureSuccess` 读取 JPEG、应用目标旋转，再以同一布局和样式绘制到位图像素，最后以 JPEG 质量 95 写入 `Pictures/TickCam`。中间数据只存在内存，不保存无水印照片到相册。视频写入 `Movies/TickCam`，格式为 MP4。

## 隐私与权限

| 项目 | 说明 |
| --- | --- |
| 相机 | 取景、拍照和录像所必需 |
| 麦克风 | 仅在开启录音并开始录像时请求 |
| 网络 | 不声明 `INTERNET` 权限 |
| 定位 | 不声明、不采集 |
| 存储 | 使用 MediaStore，不申请全盘访问 |
| 数据 | 所有设置、照片和视频均在本地，无第三方统计或追踪 |

- 点击左下角，在 TickCam 内左右滑动查看本次拍摄的照片和视频，不跳转系统相册或外部播放器。
- 当所有 TickCam 页面退到后台且不再可见时，清空应用内浏览列表。原文件仍保存在系统相册，未加密或删除。
- 启用窗口防截屏保护，截图、录屏及最近任务预览可能受限。
- 更新桌面图标。

## 已知问题与真机测试

- 第一版聚焦前台稳定录像，不提供后台录像。
- 不同厂商相机的可用分辨率、闪光灯和录像中旋转行为可能存在差异；1080P 不可用时由 CameraX 自动降级。
- 应用不包含自定义防烧屏屏保；OLED 长时间录像的设备散热和屏幕老化风险由用户自行评估。
- 当前环境未提供真实截图；截图和逐项真机结论将在实际验收后补充。
- 自动化结果及未验证项见 [TEST_REPORT.md](TEST_REPORT.md)，真机步骤见 [DEVICE_CHECKLIST.md](DEVICE_CHECKLIST.md)。

## 贡献与许可证

欢迎按 [CONTRIBUTING.md](CONTRIBUTING.md) 提交改进。第三方依赖及许可证见 [THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md)。

TickCam 使用 [MIT License](LICENSE)，Copyright (c) 2026 ykzzzzzzz。第三方组件仍受其原始许可证约束。
