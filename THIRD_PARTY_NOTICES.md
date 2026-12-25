# 第三方声明 / Third-Party Notices

TickHub 使用了以下第三方组件。本项目自身以 [GNU General Public License v3.0](LICENSE) 开源；各第三方组件按其各自许可分发。Apache-2.0 授权的依赖与 GPL-3.0 兼容，其原始许可声明与版权通知在此保留。

## Apache License 2.0 依赖

以下依赖（含其传递依赖）以 Apache License 2.0 授权，许可证全文见 <https://www.apache.org/licenses/LICENSE-2.0>。

| 组件 | 项目链接 | 用途 |
| --- | --- | --- |
| Jetpack Compose | <https://developer.android.com/jetpack/compose> | UI 工具包基础 |
| Miuix | <https://github.com/compose-miuix-ui/miuix> | HyperOS 风格 Compose UI 组件库 |
| WorkManager / Room | <https://developer.android.com/jetpack/androidx/releases/work> · <https://developer.android.com/jetpack/androidx/releases/room> | 后台任务调度与本地数据库（经 WorkManager 传递引入） |
| OkHttp | <https://github.com/square/okhttp> | HTTPS 网络请求 |
| kotlinx.serialization | <https://github.com/Kotlin/kotlinx.serialization> | Kotlin 原生序列化 |
| Reorderable | <https://github.com/Calvin-LL/Reorderable> | Compose 列表长按拖拽排序 |

此外还使用了 Kotlin 标准库、Kotlinx Coroutines、AndroidX Core / Lifecycle / Activity / DataStore 等组件，均按其各自许可（Apache-2.0）分发。

## ISC 许可资源

| 组件 | 项目链接 | 用途 |
| --- | --- | --- |
| Lucide Icons | <https://github.com/lucide-icons/lucide> | 部分图标源自该项目（ISC License） |

## 平台能力

凭据加密直接使用 Android 平台提供的 **Android Keystore**（AES-256-GCM），未使用 `androidx.security:security-crypto` 或 Tink 等第三方加密库。
