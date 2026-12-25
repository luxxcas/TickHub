# TickHub

[![CI](https://github.com/luxxcas/TickHub/actions/workflows/build-release.yml/badge.svg)](https://github.com/luxxcas/TickHub/actions/workflows/build-release.yml)
[![Release](https://img.shields.io/github/v/release/luxxcas/TickHub)](https://github.com/luxxcas/TickHub/releases)
[![License](https://img.shields.io/badge/license-GPL--3.0-blue.svg)](LICENSE)
[![Platform](https://img.shields.io/badge/platform-Android%2013%2B-green.svg)](#quick-start)

[English](README_EN.md) · 简体中文

**把手机变成 GitHub Actions 的本地定时调度中心。**

GitHub 的 `on.schedule` 在高峰期可能延迟甚至被跳过。TickHub 把「什么时候触发」放到你的手机上：到点由本机调用 GitHub 的 `workflow_dispatch`。工作流代码仍然留在 GitHub，不需要任何改动。

## 为什么需要 TickHub

- **本地精确调度**：每天、每周、每隔 N 天、一次性规则；支持多个时间点、随机漂移和中国法定工作日/节假日。
- **断网不误判**：到点唤醒后若暂无可用网络，最多等待 3 分钟恢复，而不是直接把本次触发判成失败。
- **错过可补跑**：关机、离线或 App 被清理后恢复时，按槽位顺序补上遗漏的触发，带上限防刷屏。
- **失败精准重试**：区分「请求失败」与「工作流执行失败」，重试只覆盖真正失败的工作流；响应丢失时会探测 run 是否已创建，避免重复签到。
- **结果可回看**：记录计划/实际时间、HTTP 状态、真实耗时和 GitHub Actions 最终结论，完成后可发通知。
- **单一触发源**：关闭仓库里的 `on.schedule` 后，TickHub 是唯一的定时入口，不会双重触发。
- **轻量低耗**：无常驻服务、无 Firebase/分析/广告 SDK；后台仅靠系统精确闹钟按需唤醒，调试日志默认关闭。
- **Miuix 原生观感**：界面基于 [Miuix](https://github.com/compose-miuix-ui/miuix) `0.9.5-rc06` 的柔光玻璃与官方组件，支持深浅主题、中英双语。

## 快速开始

### 1. 关闭仓库里的 `on.schedule`

如果目标仓库已有 `on.schedule`，先注释掉或删除，否则 GitHub 云端与 TickHub 会各触发一次。

```yaml
on:
  # schedule:
  #   - cron: '0 0 * * *'
  workflow_dispatch:
```

从上游同步后也检查一遍，合并可能把 `schedule` 带回来。

<details>
<summary>让 coding agent 帮你改</summary>

```text
请检查这个 GitHub 仓库中的所有工作流文件，关闭 on.schedule（包括 cron），只保留 workflow_dispatch。另建一个独立工作流，只负责定期检测上游更新：发现更新后合并到当前分支，合并后再次关闭被带回的 schedule；触发仓库里原本由 schedule 驱动的工作流时，统一走这个独立入口，并按原时间表通过 workflow_dispatch 或 workflow_call 依次触发。先给我看 diff，确认后再提交。
```

</details>

### 2. 安装

从 [Releases](https://github.com/luxxcas/TickHub/releases) 下载最新 APK，需要 Android 13 及以上。

> 1.0.11 更换过签名：从 1.0.10 或更早版本升级请先卸载旧版；1.0.11 及之后可直接覆盖安装。卸载会清空本地规则和登录态。
> 从 1.2.0 之前的 beta 升级到正式版时，因凭据存储改用 Android Keystore 直连且不迁移旧数据，需要重新 GitHub 登录一次；规则、触发历史与仓库勾选均保留。

### 3. 登录 GitHub

打开 App，点击「使用 GitHub 登录」，在浏览器输入设备码并在 GitHub 官方页面授权，然后回到 App。

授权页显示应用名为 “GitHub CLI” 属正常现象，本项目使用 GitHub 官方公开 Client ID，不含任何密钥。

### 4. 打开必要权限

在「设置」页开启：

- 忽略电池优化 / 电池无限制
- 自启动（国产 ROM）
- 允许设置精确闹钟

未开启时，App 被清理后台后闹钟可能无法按时触发。

### 5. 选择工作流并建规则

在「仓库与工作流」页扫描并选择要管理的工作流，可先点「立即触发」验证连通性。

在「任务」页创建规则，选择工作流、时间点与周期，按需添加随机漂移或法定节假日规则。一条规则可以包含多个时间点。

### 6. 查看结果

「记录」页展示计划时间、实际时间、HTTP 状态与真实用时。开启「执行结果通知」后，还能追踪 GitHub Actions run 的最终结论并收到通知。

## 工作原理

```mermaid
flowchart LR
    A[AlarmManager / 手动触发] --> B[WorkManager]
    B --> C[DispatchEngine]
    C --> D[GitHub workflow_dispatch API]
    D --> E[RunTrackerWorker]
    E --> F[记录与通知]
    G[(DataStore 单事务)] <--> C
    G <--> F
```

- **DataStore 是业务真相源**：规则、触发记录、扫描结果和设置都持久化在本机；日志与规则状态在同一事务内原子提交。
- **AlarmManager 只负责到点唤醒**：闹钟丢失不会永久停摆，启动、开机、时区变化与节假日数据到达后都会自愈。
- **网络等待由 DispatchEngine 统一裁决**：不用 WorkManager 的 `NetworkType.CONNECTED` 约束，保证到点即醒、无网最多等 3 分钟。
- **状态迁移集中处理**：调度、重试、补跑和手动触发不会互相覆盖；包级依赖为单向 `ui → di → session → scheduler/repository → domain/network/data → util`，无循环依赖。
- **凭据安全**：OAuth token 由 Android Keystore AES-256-GCM 加密后存入 SharedPreferences，不写日志、不上传。

## 卡片操作

- 点击右上角选择按钮进入多选；顶栏提供全选、删除与取消，无左滑删除。
- 长按拖拽手柄调整顺序（仓库页、任务页），顺序持久化，重启首帧即为自定义顺序。
- 点击仓库卡片展开/收起工作流；点击任务卡片进入编辑。

## 适用边界

- 需要一台 Android 13+ 设备，并允许精确闹钟与后台运行。
- 数据只保存在本机，不提供云同步；卸载会清空本地规则与登录态。
- 任务本身仍运行在 GitHub Actions 上；TickHub 只负责按时触发、补跑与追踪。
- 对秒级精度或服务端高可用有硬要求的场景，仍应使用 GitHub 原生 `on.schedule` 或自有调度服务。

## 排障

到「设置」打开「调试日志」，复现一次，再到日志页查看或导出。日志会记录闹钟注册与触发、网络等待、每次请求的状态码。

日志不含 token、设备码、仓库全名或凭据，但可能包含 GitHub 用户名与工作流 ID；分享前请自行检查。调试日志默认关闭，只有打开时才会写文件，最多保留 800 行滚动。

## 隐私与安全

- token 由 Android Keystore AES-256-GCM 加密保存，随机 IV，不写入日志，不上传。
- App 只在规则触发、扫描或手动操作时向 GitHub 发 HTTPS 请求。
- OAuth Client ID 是 GitHub 官方公开值，不是密钥。
- 调试日志默认关闭，可随时导出并手动检查。

## 项目结构

```text
app/src/main/java/com/luxxcas/tickhub/
├── data/        数据模型、TokenStore 与 Keystore 凭据格式
├── di/          依赖图与进程级服务容器（组合根）
├── domain/      纯规则引擎与节假日判定（无 Android 依赖）
├── network/     GitHub OAuth 与 REST API
├── repository/  DataStore、扫描/规则/日志/设置仓储与纯变换
├── scheduler/   闹钟、WorkManager、派发引擎与结果追踪
├── session/     进程级会话与偏好状态
├── ui/          Miuix Compose 页面与 ViewModel
└── util/        触感、日志、通知、多语言与头像缓存
```

`domain` 与关键纯函数可直接 JVM 单测；CI 在每次 tag 发布前自动跑单测、校验 R8 keep 规则、验签并创建 Release。

## 参与开发

需要 JDK 21 和 Android SDK。

```bash
./gradlew :app:test
./gradlew :app:assembleRelease -PtickhubDevBuild=true \
  -PversionName=1.2.0-dev-local -PversionCode=1
```

`-PtickhubDevBuild=true` 使用 debug 签名，不会触碰正式密钥，仅供本地调试。正式发布由推送 `v*` tag 触发 GitHub Actions 自动完成。

完整变更记录见 [`CHANGELOG.md`](CHANGELOG.md)，第三方许可见 [`THIRD_PARTY_NOTICES.md`](THIRD_PARTY_NOTICES.md)。

## 致谢

- **[Miuix](https://github.com/compose-miuix-ui/miuix)**：整套界面基于它的 HyperOS 风格组件构建。
- **[Reorderable](https://github.com/Calvin-LL/Reorderable)**：卡片长按拖拽排序。
- **[OkHttp](https://github.com/square/okhttp)**：HTTPS 网络请求。
- **[kotlinx.serialization](https://github.com/Kotlin/kotlinx.serialization)** 与 **[kotlinx.coroutines](https://github.com/Kotlin/kotlinx.coroutines)**：数据解析与并发。
- **[Jetpack Compose](https://developer.android.com/jetpack/compose)**、**WorkManager**、**DataStore**：UI、后台执行与本地存储。
- **[Lucide Icons](https://github.com/lucide-icons/lucide)**：部分图标源自它（ISC 许可）。

完整清单与许可信息见 [THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md)。

## 许可

本项目以 [GNU General Public License v3.0](LICENSE) 开源。
