# 贡献指南

感谢你改进 TickCam。

## 开发约定

- 保持应用免费、无广告、完全离线，不引入账号、统计、追踪或无关 SDK。
- 不新增 INTERNET、定位或全盘存储权限。
- 优先使用稳定版 Kotlin、AndroidX 和 CameraX，保持 Android 10（API 29）兼容。
- 水印必须写入实际照片像素和视频帧，不能用预览 View、元数据或外挂字幕替代。
- 界面与文档使用简体中文，代码保持清晰、聚焦，不添加无关功能。

## 提交流程

1. Fork 仓库并创建功能分支。
2. 在 Windows 项目目录运行 `setup.ps1`。
3. 修改代码并补充相应测试。
4. 运行 `./gradlew.bat test lintRelease assembleDebug`，确保全部通过。
5. 不提交 SDK、JDK、Gradle 缓存、`local.properties`、APK、签名密钥或密码。
6. 提交 Pull Request，说明修改原因、验证步骤和未验证事项。

涉及水印渲染、旋转、前置镜像或录像生命周期的修改，请提供真机验证结果。不要虚报测试。
