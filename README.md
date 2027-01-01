# Argus Sodium Overlay

[![License: MITNC-1.1](https://img.shields.io/badge/License-MITNC--1.1-blueviolet.svg)](LICENSE)
[![Minecraft](https://img.shields.io/badge/Minecraft-1.20.1%20--%2026.3-brightgreen.svg)](https://github.com/Cyan9EXE/argus-sodium-overlay/releases)
[![Loaders](https://img.shields.io/badge/Loaders-Fabric%20%7C%20Forge%20%7C%20NeoForge-blue.svg)](https://github.com/Cyan9EXE/argus-sodium-overlay/releases)

一个依赖 **[Argus](https://github.com/Ray-lea/Argus) + Sodium + Sodium Extra**（1.20.1 Forge 为 **Embeddium + Rubidium/Embeddium Extra**）的 Minecraft 客户端硬件监控叠加层模组。通过 [Argus](https://github.com/Ray-lea/Argus) 的官方只读接口实时读取内核传感器读数，在全屏 Minecraft 游戏内流畅呈现，支持**自由拖拽位置**与**自由缩放字体大小**。

A Minecraft client hardware telemetry overlay mod depending on **Sodium + Sodium Extra** (or **Embeddium + Rubidium/Embeddium Extra** on 1.20.1 Forge). Reads live kernel hardware sensor metrics from [Argus](https://github.com/Ray-lea/Argus) via its official read-only MCP interface and displays them cleanly inside fullscreen Minecraft with freely adjustable font size and position.

---

## 特性 / Features

- **官方只读接口、零阻塞采样**：后台守护线程连接 `argus.exe --mcp` 轮询读数（单次 0~4 ms），渲染线程仅读取不可变快照，不影响游戏帧率；退出游戏自动清理子进程，Argus 重启自动重连。
- **NVIDIA GPU 实时频率增强**：检测到 NVIDIA 显卡时，优先通过系统自带 `nvml.dll`（借助游戏内置 LWJGL 3，无额外依赖）实时读取核心频率，不可用时自动回退到 Argus 历史快照频率。
- **默认 7 项核心指标 + 5 项可选扩展传感器**：
  - 默认开启：`CPU 占用 (%)`、`CPU 温度 (°C)`、`内存占用 (GB)`、`GPU 占用 (%)`、`显存占用 (%)`、`GPU 频率 (GHz)`、`GPU 功耗 (W)`
  - 可选开启（默认关闭）：`GPU 温度 (°C)`、`CPU 频率 (GHz)`、`CPU 功耗 (W)`、`内存温度 (°C)`、`硬盘温度 (°C)`
- **双样式自由切换**：
  - **Argus 紧凑卡片（默认）**：复刻 Argus 任务栏双行分栏排版、分类配色（CPU 青 / 内存淡紫 / GPU 珊瑚粉）、每项下方可选实时迷你折线图与可调透明度深色背景。
  - **钠扩展极简文本**：自动同步 Sodium Extra 的文本对比度（无 / 背景 / 阴影）与 F3 调试屏隐藏行为。
- **位置与字号完全自由调整**：
  - **Sodium 视频设置页深度集成**：Sodium 0.8/0.9 使用官方 `ConfigEntryPoint` 注册独立侧栏设置页；Sodium 0.5–0.7 与 Embeddium 0.3.31 集成至视频设置标签页。支持「跟随钠扩展」自动避让 FPS/坐标，或「自由定位」+ X/Y 偏移 + 50%–300% 字体缩放滑块。
  - **可视化拖拽编辑器（默认快捷键 `F8`，也可在 Sodium 设置页点击打开）**：
    - **左键拖动**：自由定位，靠近屏幕中线时显示对齐参考线
    - **鼠标滚轮 / `-5%` `+5%`**：实时缩放字号（50%–300%）
    - **方向键**：1px 微调（按住 `Shift` 10px 微调）

---

## 使用前提 / Requirements

1. **Windows 上运行 [Argus](https://github.com/Ray-lea/Argus)**，并在 Argus 设置中开启：
   - **内核传感器（Kernel Sensors）**（读取 CPU 温度/功耗等内核传感器）
   - **AI 访问（AI Access）**（启用本机同用户只读命名管道供 `argus.exe --mcp` 查询）
2. 游戏内已安装对应版本的 **Sodium** 与 **Sodium Extra**（1.20.1 Forge 为 **Embeddium** 与 **Rubidium/Embeddium Extra**）。

---

## 支持版本 / Supported Versions

前往 [Releases](https://github.com/Cyan9EXE/argus-sodium-overlay/releases) 下载对应版本的 JAR 放入 `mods/` 文件夹即可：

| Minecraft | Mod Loader | Java | 依赖模组 |
|---|---|---|---|
| `1.20.1` | Fabric | 17+ | Fabric API, Sodium 0.5+, Sodium Extra 0.5+ |
| `1.20.1` | Forge | 17+ | Embeddium 0.3.31+, Embeddium/Rubidium Extra 0.5.4+ |
| `1.21.1` | Fabric | 21+ | Fabric API, Sodium 0.6+, Sodium Extra 0.6+ |
| `1.21.1` | NeoForge | 21+ | Sodium 0.8+, Sodium Extra 0.9+ |
| `1.21.8` | Fabric | 21+ | Fabric API, Sodium 0.7+, Sodium Extra 0.7+ |
| `1.21.10` | Fabric | 21+ | Fabric API, Sodium 0.7+, Sodium Extra 0.7+ |
| `1.21.11` | Fabric | 21+ | Fabric API, Sodium 0.8+, Sodium Extra 0.8+ |
| `26.1.2` | Fabric | 25+ | Fabric API, Sodium 0.9+, Sodium Extra 0.9+ |
| `26.2` | Fabric | 25+ | Fabric API, Sodium 0.9+, Sodium Extra 0.9+ |
| `26.3` | Fabric | 25+ | Fabric API, Sodium 0.9+, Sodium Extra 0.9+ |

---

## 配置文件 / Configuration

配置自动保存在各游戏目录的 `config/argus-overlay.json`，也支持在其中手动指定 `argusExecutablePath`（留空则自动探测 `C:\Program Files\Argus\argus.exe` 等标准安装路径）或 `gpuIndex`（`-1` 为自动选择独立显卡）。

---

## 从源码构建 / Building from Source

项目结构：
- `common/`：纯 Java 17 共享核心（Argus MCP 客户端、NVML 频率读取、JSON 配置、布局与折线图渲染引擎、双语本地化）
- `fabric-26-common/`：Minecraft 26.x 共享客户端代码
- `fabric-*` / `forge-1.20.1` / `neoforge-1.21.1`：各版本薄适配层

构建步骤：
1. 参考 [local-deps/README.md](local-deps/README.md) 放入对应版本的 Sodium / Sodium Extra 编译依赖 JAR。
2. 进入任意子目录执行 Gradle 构建：
   - `fabric-1.20.1` / `1.21.1` / `1.21.8` / `1.21.10`：Gradle 9.2+（JVM 21）
   - `fabric-1.21.11` / `26.1.2` / `26.2` / `26.3`：Gradle 9.4+（JVM 25）
   - `forge-1.20.1` / `neoforge-1.21.1`：Gradle 8.9+（`forge-1.20.1` 需提供 JDK 17 工具链路径）

```bash
cd fabric-26.3
gradle build
```

---

## 许可证 / License

本项目采用 **MIT + No Capture License (MITNC-1.1)**（`SPDX-License-Identifier: LicenseRef-MITNC-1.1`，Source-Available License，非 OSI 开源许可证）发布。完整协议正文请参阅 [LICENSE](LICENSE)。

> 注意：本项目仅与 Sodium / Sodium Extra / Embeddium / Argus 的公开只读接口进行交互，不包含上述第三方项目的任何代码或二进制文件。
