# 第三方依赖与许可证

TickCam 不修改第三方许可证。构建工具会保留依赖随附的许可证和 NOTICE 信息。

## 随应用分发的主要依赖

以下组件均使用 Apache License 2.0：

- AndroidX Core、AppCompat、Activity、Lifecycle、ConstraintLayout、DataStore。
- AndroidX CameraX Core、Camera2、Lifecycle、View、Video、Effects。
- Kotlin Standard Library。
- Kotlinx Coroutines。

[随源码附带的 Apache 2.0 条款](third_party/Apache-2.0.txt)取自 CameraX camera-video 1.4.1。完整文本见 https://www.apache.org/licenses/LICENSE-2.0 。

各项目的源码、版权及完整 NOTICE 以其官方仓库为准：

- AndroidX：https://cs.android.com/androidx/platform/frameworks/support
- Kotlin：https://github.com/JetBrains/kotlin
- Kotlinx Coroutines：https://github.com/Kotlin/kotlinx.coroutines

## 仅用于开发与测试、不随正式应用分发

- Android Gradle Plugin、Gradle：Apache License 2.0。
- JUnit 4：Eclipse Public License 1.0。
- Robolectric：Apache License 2.0。
- AndroidX Test：Apache License 2.0。

TickCam 本体采用 MIT License，第三方组件仍分别受其原始许可证约束。
