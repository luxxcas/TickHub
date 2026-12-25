# TickHub

[![CI](https://github.com/luxxcas/TickHub/actions/workflows/build-release.yml/badge.svg)](https://github.com/luxxcas/TickHub/actions/workflows/build-release.yml)
[![Release](https://img.shields.io/github/v/release/luxxcas/TickHub)](https://github.com/luxxcas/TickHub/releases/latest)
[![License](https://img.shields.io/github/license/luxxcas/TickHub)](LICENSE)
[![Platform](https://img.shields.io/badge/Android%2013%2B-3DDC84?logo=android&logoColor=white)](#快速开始)

[English](README_EN.md) · 简体中文

**一个装在手机上的 GitHub Actions 定时触发器。**

[下载最新版 APK](https://github.com/luxxcas/TickHub/releases/latest) · Android 13+ · 无需 root · 界面支持简体中文 / English 双语

> 请只安装带 **Latest** 徽章的正式版；标有 **Pre-release** 的是较稳定的公测版，供愿意提前体验的用户自行下载，日常使用仍建议正式版。

GitHub 自带的 `on.schedule` 在高峰期经常延迟甚至跳过，签到、定时抓取、日报这类任务说漏就漏。
**TickHub 把「什么时候触发」搬到你的手机上**：到点由手机调用 GitHub 的 `workflow_dispatch`，你的工作流代码不用重写，也不依赖 GitHub 云端排期。

> **适合谁**：需要每天 / 每周定时运行 GitHub Actions（签到、抓取、备份、日报）的人。
> **不适合谁**：需要秒级精度或 7×24 服务端高可用的场景，那种情况请继续用服务器或 GitHub 原生调度。

## 界面预览

<p align="center">
  <a href="assets/repos.webp"><img src="assets/repos.webp" width="16%" alt="仓库与工作流"/></a>&nbsp;&nbsp;<!--
--><a href="assets/rules.webp"><img src="assets/rules.webp" width="16%" alt="任务"/></a>&nbsp;&nbsp;<!--
--><a href="assets/history.webp"><img src="assets/history.webp" width="16%" alt="记录"/></a>&nbsp;&nbsp;<!--
--><a href="assets/settings.webp"><img src="assets/settings.webp" width="16%" alt="设置"/></a>&nbsp;&nbsp;<!--
--><a href="assets/rule-edit.webp"><img src="assets/rule-edit.webp" width="16%" alt="新建触发规则"/></a>
</p>

## 为什么用 TickHub

| | GitHub 原生 `on.schedule` | TickHub |
| --- | --- | --- |
| 谁决定触发时间 | GitHub 云端队列 | 你手机上的精确闹钟 |
| 高峰期延迟 / 漏跑 | 常见，且漏了不会补 | 到点唤醒；断网最多等 3 分钟，关机或离线后自动补跑 |
| 失败处理 | 需要自己写重试逻辑 | 请求失败与工作流失败分开处理，只重试失败的工作流 |
| 结果查看 | 去 Actions 页面翻 | 手机里直接看计划/实际时间、真实耗时与结果通知 |

其他特性：多个触发时间点、随机漂移、中国法定节假日、深浅主题、中英双语、登录令牌加密保存在本机、无常驻服务无广告。

## 快速开始

### 第 1 步：先关闭 GitHub 上的定时触发（重要）

**这一步不能跳过。** 如果仓库里的 `on.schedule` 还开着，到点时 GitHub 和 TickHub 会各触发一次，等于每个周期跑两遍。

打开你要托管的那个仓库 → `.github/workflows/` 下每个含 `schedule` 的 `.yml` 文件 → 点右上角编辑（铅笔图标）→ 注释掉 `schedule`，**保留 `workflow_dispatch`**：

```yaml
on:
  # schedule:
  #   - cron: '0 0 * * *'   # 关掉 GitHub 云端定时，交给 TickHub
  workflow_dispatch:        # 必须保留，TickHub 通过它触发
```

两个容易踩的坑：

- **检查工作流里的条件判断**：如果原来写了 `if: github.event_name == 'schedule'`，改成手动触发后这段条件会不成立，工作流会被直接跳过，需要一并调整。
- **多个工作流文件都要检查**：一个仓库里可能有多个 `.yml` 各自带 `schedule`，逐个改完再保存。

> 如果目标仓库是从上游同步 / fork 的，每次合并都可能把 `schedule` 带回来，合并后记得复查一遍。
>
> <details>
> <summary>让 coding agent 帮你检查并关掉</summary>
>
> ```text
> 请检查这个 GitHub 仓库中的所有工作流文件，关闭 on.schedule（包括 cron），只保留 workflow_dispatch；同时检查是否存在 if: github.event_name == 'schedule' 这类条件并一并调整。另建一个独立工作流，只负责定期检测上游更新：发现更新后合并到当前分支，合并后再次关闭被带回的 schedule；触发仓库里原本由 schedule 驱动的工作流时，统一走这个独立入口，并按原时间表通过 workflow_dispatch 或 workflow_call 依次触发。先给我看 diff，确认后再提交。
> ```
>
> </details>

### 第 2 步：安装并登录

1. 从 [最新正式版](https://github.com/luxxcas/TickHub/releases/latest) 下载最新 APK 并安装（Android 13+）。
2. 打开 App，点「使用 GitHub 登录」，在浏览器输入设备码完成授权。授权页显示应用名为 “GitHub CLI” 属正常现象。

   <details>
   <summary>从旧版升级？</summary>

   - 1.0.11 更换过签名：从 1.0.10 或更早版本升级请先卸载旧版。
   - 从 `1.2.0-beta32` 及更早版本升级到正式版需**重新 GitHub 登录一次**，规则、历史与勾选均保留。

   </details>

### 第 3 步：开启后台权限

在「设置」页打开以下三项，否则 App 被清理后台后闹钟可能不响：

- **忽略电池优化 / 电池无限制**
- **自启动**（国产 ROM）
- **允许设置精确闹钟**

### 第 4 步：选工作流、建规则

1. 在「仓库与工作流」页点「扫描仓库与工作流」，勾选要托管的工作流；可点「立即触发」先验证连通性。
2. 在「任务」页点右上角 `＋` 新建规则，选择工作流、时间点与周期，按需添加随机漂移或法定节假日规则。
3. 在「记录」页查看每次触发的计划时间、实际时间、真实耗时和结果；开启「执行结果通知」后还能收到完成提醒。

一个周期跑完后，建议对照 GitHub Actions 运行列表看一眼：每条规则只应产生**一条** run，确认没有与平台 `schedule` 重复触发。

## 使用说明

- **卡片操作**：点右上角选择按钮进入多选（无左滑删除）；长按拖拽手柄排序，顺序重启后保持不变；点击仓库卡片展开工作流，点击任务卡片进入编辑。
- **排障**：「设置」→「调试日志」打开后复现一次，再到日志页查看或导出。日志不含 token、设备码、仓库全名与凭据，分享前仍建议检查；默认关闭，最多保留 800 行。
- **隐私**：数据只保存在本机，无云同步；卸载会清空本地规则与登录态。App 仅在触发、扫描或手动操作时访问 GitHub。
- **参与开发**：JDK 21 + Android SDK，运行 `./gradlew :app:test`。更多变更见 [CHANGELOG.md](CHANGELOG.md)，第三方许可见 [THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md)。

## 致谢

- **[Miuix](https://github.com/compose-miuix-ui/miuix)**：整套界面基于它的 HyperOS 风格组件构建。
- **[Reorderable](https://github.com/Calvin-LL/Reorderable)**：卡片长按拖拽排序。

其余依赖的许可信息见 [THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md)。

## 许可

[GNU General Public License v3.0](LICENSE)
