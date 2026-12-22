# 参与贡献

感谢对九格寻（CaptainLeo）的关注与反馈。

## 环境与构建

- JDK 17
- Android SDK 36（`build-tools;36.0.0`、`platforms;android-36`）
- 项目内置 Gradle Wrapper

```bash
./gradlew testDebugUnitTest lintDebug assembleDebug
```

Debug 安装包输出到 `app/build/outputs/apk/debug/`。

如需构建已签名的 Release 包，可以通过环境变量或未追踪的 `keystore.properties` 提供签名信息（切勿将密钥文件提交到仓库）：

```properties
storeFile=path/to/release.keystore
storePassword=...
keyAlias=...
keyPassword=...
```

也可通过环境变量 `KEYSTORE_FILE`、`KEYSTORE_PASSWORD`、`KEY_ALIAS`、`KEY_PASSWORD` 传入。

## 反馈问题

桌面挂件的按键位置和缩放高度依赖各厂商桌面行为。提交 Issue 时请尽量附带：

- 机型、系统与 Android 版本
- 桌面名称与版本
- 挂件尺寸与屏幕显示/字体缩放设置
- 是否在应用内「预览键盘」中复现

请使用仓库的 Bug Report 模板，并在上传截图前遮挡个人隐私信息。

## 许可协议

提交到本仓库的原创贡献默认在 [`MITNC-1.0`](LICENSE)（`LicenseRef-MITNC-1.0`）条款下发布。请参阅 [`LICENSE`](LICENSE) 和 [`NOTICE`](NOTICE) 了解排除条款与第三方依赖声明。
