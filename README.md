# 安静打卡
原生 Java 17，每周重复、默认工作日 09:00，不包含节假日调休。首次保存才启用，可从桌面图标独立配置。删除最后一个小组件会停用并保留偏好。

构建需要 JDK 17、Android SDK Platform 35、Gradle 8.10.2，AGP 8.7.3。使用 ANDROID_HOME 或不入库的 local.properties 配置 sdk.dir。本次仅交付 37 个文本文件，不提供 wrapper 二进制和启动脚本。在独立构建副本执行 `gradle wrapper --gradle-version 8.10.2` 后可用 `./gradlew assembleDebug`、`./gradlew testDebugUnitTest`、`./gradlew lintDebug`；也可直接执行 `gradle assembleDebug`、`gradle :app:testDebugUnitTest`、`gradle assembleRelease`、`gradle lintDebug`。
Release 默认未签名。发布时在独立构建副本使用 keytool 创建 keystore，在 signingConfigs 中从环境变量读取 storeFile、storePassword、keyAlias、keyPassword，再将 release.signingConfig 指向该配置。勿提交密钥及密码。

渠道被改为有声或震动时拒绝发布通知，可从设置页恢复静音。非精确模式可能延迟，延迟超过 15 分钟将跳过本次提醒。全屏显示受渠道、全屏权限、可选悬浮窗权限与设备后台策略影响。预览关闭不取消正式通知。

Layer 1 是源码静态检查，不代表编译通过。Layer 2 JVM 单测、Layer 3 Gradle 构建与 Lint、Layer 4 设备验收均为 UNVERIFIED_ENV，本机缺少完整工具链。设备需覆盖 API 26/27/29/31/33/34/35、五种展示分支、权限撤销、时间回拨、DST、配置取消、预览接管、旧页关闭和日夜大字体显示。未生成 APK。
