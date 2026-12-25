# TickHub

[![CI](https://github.com/luxxcas/TickHub/actions/workflows/build-release.yml/badge.svg)](https://github.com/luxxcas/TickHub/actions/workflows/build-release.yml)
[![Release](https://img.shields.io/github/v/release/luxxcas/TickHub)](https://github.com/luxxcas/TickHub/releases)
[![License](https://img.shields.io/github/license/luxxcas/TickHub)](LICENSE)
[![Platform](https://img.shields.io/badge/Android%2013%2B-3DDC84?logo=android&logoColor=white)](#快速开始)

[English](README_EN.md) · 简体中文

**把手机变成 GitHub Actions 的本地定时调度中心。**

[下载最新版 APK](https://github.com/luxxcas/TickHub/releases/latest) · Android 13+ · 无需 root

GitHub 的 `on.schedule` 在高峰期可能延迟或被跳过。TickHub 把「什么时候触发」放到你的手机上：到点调用 `workflow_dispatch`，工作流代码不用改。

## 界面预览

<p>
  <a href="assets/repos.webp"><img src="assets/repos.webp" width="22%" alt="仓库与工作流"/></a><!--
--><a href="assets/rules.webp"><img src="assets/rules.webp" width="22%" alt="任务"/></a><!--
--><a href="assets/history.webp"><img src="assets/history.webp" width="22%" alt="记录"/></a><!--
--><a href="assets/settings.webp"><img src="assets/settings.webp" width="22%" alt="设置"/></a>
</p>

## 核心特性

- **按时触发**：每天、每周、每隔 N 天、一次性规则；支持多个时间点、随机漂移和中国法定节假日。
- **断网不误事**：到点没网会等最多 3 分钟；关机或后台被清理后，开机/重开自动补上漏掉的触发。
- **失败只补失败的**：请求失败与工作流执行失败分开处理；响应丢失时会先确认是否已触发，不会重复签到。
- **结果看得见**：计划与实际时间、真实耗时、执行结果通知，一眼看清每次触发。
- **轻巧省心**：无常驻服务、无广告与分析 SDK；深浅主题、中英双语、柔光玻璃界面。
- **凭据只留在本机**：登录令牌加密保存在 Android Keystore，不上传、不写日志。

## 快速开始

1. **安装**：从 [Releases](https://github.com/luxxcas/TickHub/releases) 下载最新 APK。

   > 1.0.11 更换过签名：从 1.0.10 或更早版本升级请先卸载旧版。
   > 从 `1.2.0-beta32` 及更早版本升级到正式版需**重新 GitHub 登录一次**，规则、历史与勾选均保留。

2. **关闭仓库里的 `on.schedule`**（否则 GitHub 与 TickHub 会各触发一次）：

   ```yaml
   on:
     # schedule:
     #   - cron: '0 0 * * *'
     workflow_dispatch:
   ```

   <details>
   <summary>让 coding agent 帮你改</summary>

   ```text
   请检查这个 GitHub 仓库中的所有工作流文件，关闭 on.schedule（包括 cron），只保留 workflow_dispatch。另建一个独立工作流，只负责定期检测上游更新：发现更新后合并到当前分支，合并后再次关闭被带回的 schedule；触发仓库里原本由 schedule 驱动的工作流时，统一走这个独立入口，并按原时间表通过 workflow_dispatch 或 workflow_call 依次触发。先给我看 diff，确认后再提交。
   ```

   </details>

3. **登录 GitHub**：点「使用 GitHub 登录」，在浏览器输入设备码授权。授权页显示 “GitHub CLI” 属正常现象。
4. **开启权限**：在「设置」页打开「忽略电池优化」「自启动（国产 ROM）」「精确闹钟」，否则后台被清后闹钟可能不响。
5. **选工作流、建规则**：「仓库与工作流」页扫描并勾选 →「任务」页新建规则 →「记录」页查看结果。

## 使用说明

- **卡片操作**：点右上角选择按钮进入多选（无左滑删除）；长按拖拽手柄排序，顺序重启后保持不变；点击仓库卡片展开工作流，点击任务卡片进入编辑。
- **排障**：「设置」→「调试日志」打开后复现一次，再到日志页查看或导出。日志不含 token、设备码、仓库全名与凭据，分享前仍建议检查；默认关闭，最多保留 800 行。
- **隐私**：数据只保存在本机，无云同步；卸载会清空本地规则与登录态。App 仅在触发、扫描或手动操作时访问 GitHub。
- **适用边界**：需要 Android 13+ 并允许精确闹钟与后台运行；对秒级精度或服务端高可用有硬要求的场景，请使用 GitHub 原生 `on.schedule` 或自有调度服务。
- **参与开发**：JDK 21 + Android SDK，运行 `./gradlew :app:test`。更多变更见 [CHANGELOG.md](CHANGELOG.md)，第三方许可见 [THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md)。

## 致谢

- **[Miuix](https://github.com/compose-miuix-ui/miuix)**：整套界面基于它的 HyperOS 风格组件构建。
- **[Reorderable](https://github.com/Calvin-LL/Reorderable)**：卡片长按拖拽排序。
- **[OkHttp](https://github.com/square/okhttp)**、**[kotlinx.serialization](https://github.com/Kotlin/kotlinx.serialization)**、**[kotlinx.coroutines](https://github.com/Kotlin/kotlinx.coroutines)**、**[Jetpack Compose](https://developer.android.com/jetpack/compose)**、**WorkManager**、**DataStore**、**[Lucide Icons](https://github.com/lucide-icons/lucide)**（ISC）。

## 许可

[GNU General Public License v3.0](LICENSE)
