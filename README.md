# 直播推流器（StreamCaster）

StreamCaster 是一个原生 Android 直播推流应用，可将手机相机画面和麦克风音频实时推送到 RTMP、RTMPS 和 SRT 接收端。

项目支持 Google Play、F-Droid 和直接安装 APK。`foss` 版本不包含无关的 Google Play 服务依赖；`gms` 版本面向 Play 商店发布。

## 主要功能

- 相机与麦克风实时推流，支持 RTMP、RTMPS 和 SRT
- 前置、后置和外接相机切换
- 横屏优先界面，支持竖屏切换
- 自适应码率与设备温度管理
- 推流端点配置、二维码导入和加密凭据存储
- 后台推流、自动重连和实时状态显示
- 同时进行本地 MP4 录像
- 支持纯音频或纯视频模式
- 支持 H.264、H.265 和部分设备上的 AV1 编码

## 技术栈

- Kotlin 2.0.21
- Jetpack Compose + Material 3
- MVVM + Hilt + StateFlow
- RootEncoder：RTMP/RTMPS 和 SRT
- Camera2 相机采集
- CameraX + ML Kit 二维码扫描
- EncryptedSharedPreferences 加密保存推流密钥和密码
- Gradle Kotlin DSL

最低支持 Android 6.0（API 23），目标版本为 Android 15（API 35）。

## 构建项目

需要 JDK 17、Android SDK API 35 和 Android Studio 或命令行 Gradle。

构建两个发布类型：

```bash
./gradlew assembleFossDebug assembleGmsDebug
```

运行单元测试：

```bash
./gradlew testFossDebugUnitTest
```

## 首次使用

1. 打开“设置 → 推流端点”。
2. 添加或扫码导入 RTMP、RTMPS 或 SRT 端点。
3. 填写服务器地址、推流密钥或认证口令。
4. 返回直播页面。
5. 选择相机，并授予相机、麦克风和通知权限。
6. 点击“开始推流”。

RTMP 推流地址通常为：

```text
rtmp://服务器地址/live/流名称
```

平台可能要求分别填写服务器地址和推流密钥，不要把密钥写入公开二维码或日志。

## 安装 APK

连接 Android 设备后使用：

```bash
adb install app/build/outputs/apk/foss/debug/app-foss-debug.apk
```

## 安全说明

- 推流密钥、密码和口令使用 Keystore 加密存储
- 日志和崩溃报告会脱敏推流地址和凭据
- 不会把凭据放进 Intent
- RTMPS 使用系统默认 TrustManager
- 公共网络上不建议使用未加密的 RTMP

## 项目结构

```text
app/src/main/java/com/port80/app/
├── audio/       音频采集与焦点处理
├── camera/      相机能力查询
├── data/        设置、配置和加密存储
├── service/     推流服务、编码器和网络重连
├── ui/          Compose 界面
└── util/        工具类
```

## 许可证

具体许可证以仓库中的 `LICENSE` 文件为准。
