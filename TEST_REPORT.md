# TickCam v1.0.4 测试报告

Debug 和 Release 各通过 18 项自动化测试，包含毫秒补零、跨午夜进位、帧间像素变化与竖屏宽度检查。离线 Lint 为 0 错误、2 条警告。毫秒水印尚待真机验收。

视频按帧读取系统时间。30 FPS 下相邻帧约隔 33 毫秒，三位毫秒显示不保证曝光时间有 1 毫秒的测量精度。

## v1.0.3 历史测试记录

Debug 和 Release 各通过 16 项回归测试。离线 Lint 为 0 错误、2 条警告。闪白效果尚待真机验证。

## v1.0.2 历史测试记录

Debug 和 Release 各通过 16 项自动化测试。离线 Lint 为 0 错误、2 条警告（图标目录与重复背景）。OPPO 真机上的后台切换、锁屏、回放和图标显示仍待验收。

新增测试覆盖旧会话延迟保存与旧链接打开限制。

## v1.0.1 历史测试记录

点击相机左下角的视频缩略图，直接在 TickCam 内播放，不再打开 OPPO 视频等外部播放器。支持暂停、拖动进度、切到后台暂停和返回相机。照片查看方式不变。

下载 TickCam-v1.0.1.apk 即可覆盖安装官方 v1.0.0，无需卸载。仅从系统相册打开视频时，播放方式仍由系统决定。

Debug 和 Release 各通过 14 项自动化测试。应用内回放的实际画面、声音和后台切换仍待真机验收。

Robolectric 验证播放页未对外导出、包含 VideoView，启动时未调用其他应用。离线 Release Lint 为 0 错误、1 条警告。APK 签名证书与 v1.0.0 一致。

## v1.0.0 历史测试记录

测试日期：2026-12-28
测试平台：Windows 11 x64，PowerShell 5.1
原则：只记录实际执行结果，未执行项目一律标记待验证。

## 环境与静态检查

| 检查项 | 实际结果 |
| --- | --- |
| 便携 JDK | Temurin 17.0.21.1，`java` 与 `javac` 验证通过 |
| Android SDK | Command-line Tools 19.0、Platform 35、Build Tools 35.0.0、Platform Tools 37.0.3 |
| Gradle Wrapper | Gradle 8.9，项目独立缓存，启动与构建通过 |
| 环境脚本幂等性 | `setup.ps1` 重复执行通过；JDK 检测、SDK 组件、Gradle、ADB、GitHub CLI 验证通过 |
| PowerShell 脚本语法 | `setup.ps1`、`build.ps1`、`install.ps1` 均通过解析检查 |
| Android XML | 全部资源与 Manifest 通过 XML 格式检查 |
| 合并 Manifest | Release 仅包含 CAMERA、RECORD_AUDIO 和 AndroidX 生成的应用内 signature 权限 |
| 禁止权限 | 最终 APK 无 INTERNET、定位或外部存储权限 |
| 调试标志 | Release Manifest 未设置 `android:debuggable` |
| APK ABI | 单个通用 APK 包含 arm64-v8a、armeabi-v7a、x86、x86_64 |

## 自动化测试

修订版在保留本地 SDK 和依赖缓存的环境执行 Gradle clean，禁用构建缓存，重新编译 Debug 与 Release。以下 13 个用例分别在两个变体各运行一次。环境安装记录来自初版，修订后对脚本做了语法检查，未在新电脑上复测首次安装和新密钥生成。

测试由 Gradle `testDebugUnitTest` 和 `testReleaseUnitTest` 实际执行，报告位于 `app/build/test-results/`。

| 测试类 | 覆盖内容 | 结果 |
| --- | --- | --- |
| `WatermarkFormatterTest` | 时间格式、跨秒、跨分钟、跨小时、跨日期、独立录像时长 | 4 项通过 |
| `WatermarkLayoutTest` | 四角位置、横竖屏尺寸、自定义边界、旋转和字号 | 5 项通过 |
| `WatermarkRendererTest` | Robolectric 原生图形后端，直接位图差异、JPEG 解码后亮色文字、关闭水印、跨秒画面变化 | 3 项通过 |
| `SettingsRepositoryTest` | DataStore 写入及新仓库实例读取 | 1 项通过 |
| **合计** | **0 失败、0 错误、0 跳过** | **13 项通过** |

说明：JVM 测试验证了 JPEG 像素嵌入，但不能替代真实 MP4 逐秒水印和播放验证。

## 构建与 Lint

| 项目 | 实际结果 |
| --- | --- |
| Debug 构建 | 成功 |
| Release R8 构建 | 成功 |
| 干净构建 | Gradle clean test lintRelease assembleDebug assembleRelease |
| Release Lint（离线） | **0 错误，1 条非阻塞警告** |
| 警告内容 | 自适应图标目录 v26 限定符可简化。保留普通矢量和自适应图标两种资源。离线检查不代表依赖均已更新。 |

未通过增加 baseline 或关闭检查来消除错误。修复过程中解决了 PreviewView XML 枚举、麦克风权限显式检查、PowerShell 5.1 编码与 JDK stderr 兼容、标准自适应图标目录等问题。

## 正式 APK 验证

| 项目 | 实际结果 |
| --- | --- |
| 文件 | `release/TickCam-v1.0.0.apk` |
| 包名 / 版本 | `com.kaiu.tickcam` / `1.0.0` / versionCode 1 |
| 文件大小 | 2,239,799 字节 |
| SHA-256 | `bf9d6e23b303a008bccc93b85cf4f358dd9269a34d460ed32e29572060c61030` |
| ZIP 完整性 | Python zipfile.testzip() 全部条目通过，无压缩错误 |
| APK 签名 | APK Signature Scheme v2 验证通过，1 个签名者 |
| 签名算法 | RSA 3072 位 |
| 证书 SHA-256 | `edf364a5a73c15b6e8087fb5231397542aa96d62cb7d701faa8eeb073a78c89d` |
| 密钥与密码 | 密钥存在本地，密码未出现在测试日志或 Git 暂存文件中 |

## 真机测试

项目内 ADB 已安装并启动，`adb devices` 没有返回已连接设备。当前没有已授权 Android 真机，未安装模拟器。

以下项目全部为**待验收**，没有标记通过：

- APK 安装与覆盖升级。
- 实际拍照和录像保存、系统相册查看。
- MP4 水印逐秒变化、跨分钟/小时/日期和传输后可见性。
- 前后摄像头镜像、横竖屏及录像中旋转。
- 录音、音画同步、720P/1080P 和自动降级。
- 连续至少 10 分钟录像、不自动黑屏、内存/发热/掉帧。
- 权限拒绝、存储不足、系统中断和应用切换。
- 结束真实应用进程后的设置恢复。

完整步骤见 `DEVICE_CHECKLIST.md`。不得由静态检查、编译或 JVM 测试推断真机结果。

## GitHub 发布

远程仓库、MIT 识别、Tag 与 Release 附件的最终状态以 GitHub Public 页面及实际下载验证为准。本报告仅记录本地实际执行结果，不预先声明远程成功结论。
