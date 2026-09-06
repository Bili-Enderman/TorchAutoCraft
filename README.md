# 🔥 Torch AutoCraft

> **NeoForge 1.20.6 版独立项目。** 其他版本：`main` 分支（1.12.2）、`mc1710` 分支（1.7.10）、`mc189` 分支（1.8.9）、`mc1205` 分支（1.20.5）位于 `MC-TorchAutoCraft` 仓库；1.16.5 Forge 版位于 `MC-TorchAutoCraft1165`。

[![Minecraft](https://img.shields.io/badge/Minecraft-1.20.6-blue.svg)](https://www.minecraft.net/)
[![NeoForge](https://img.shields.io/badge/NeoForge-20.6.141-orange.svg)](https://neoforged.net/)
[![License](https://img.shields.io/badge/License-MIT-green.svg)](LICENSE)

一个简单的 Minecraft NeoForge 1.20.6 模组：当你**手持栏**中的原版火把数量低于阈值时，自动用背包中的**煤炭/木炭 + 木棍**合成原版火把补充。

A tiny Minecraft NeoForge 1.20.6 mod: when your **hotbar** vanilla torch count drops below a threshold, it automatically crafts vanilla torches from **coal/charcoal + stick** in your inventory.

---

## ✨ 功能特性 / Features

- **自动补火把** / Auto-refill torches — 火把不足时自动合成，无需打开合成台。
- **判定区** / Detection region — 手持栏 (0-8)；**背包主区 (9-35) 火把不参与判定**。
  延续 1.7.10/1.8.9 版的设计，副手槽不参与判定。
  Hotbar (0-8) only; main inventory and offhand torches are ignored (pre-1.9 design preserved).
- **物品匹配** / Item matching — 煤炭 `minecraft:coal`、木炭 `minecraft:charcoal`、木棍 `minecraft:stick` 直比（1.13 后为独立物品；20.5.21-beta 的 NeoForge `Tags.Items` 尚无 `STICKS`/`c:sticks`，1.20.6 沿用直比以求稳妥；旧版 OreDictionary 的替代方案在 21.x 可用）。
- **合成配方** / Recipe — 1 煤炭/木炭 + 1 木棍 = **4 个原版火把**（与原版合成一致）。
- **火把分配** / Distribution — 堆叠到手持栏已有火把格 → 手持栏空槽 → 背包主区；背包满时多余火把**掉落在地**，绝不进入护甲栏。
- **零值守卫** / Zero guard — 手持栏火把数为 **0**（完全清空）时不自动补充（尊重玩家主动清空）。
- **命令开关** / Command toggle — `/torchautocraft on|off|toggle|status` 可临时启用/禁用本 mod（不写入 toml）。
- **模式控制** / Game modes — 默认仅生存模式，冒险模式可选开启（服务端 `GameType` 直读，比旧版 capabilities 判断更可靠）。
- **双语反馈** / Bilingual feedback — 命令反馈本地化（`en_us` + `zh_cn` 语言文件）；toml 配置注释为英文。

## ⚙️ 配置 / Config

NeoForge TOML 配置：`config/torchautocraft-common.toml`（注释为英文 en-US）：

| 选项 | 默认值 | 范围 | 说明 |
|---|---|---|---|
| `enabled` | `true` | - | 是否启用自动合成 |
| `torchThreshold` | `16` | 1-64 | 手持栏火把总数低于此值触发合成 |
| `craftAmount` | `16` | 1-64 | 每次触发目标合成数量 |
| `checkIntervalTicks` | `20` | 1-1200 | 检测间隔（游戏刻，20 刻 = 1 秒） |
| `survivalOnly` | `true` | - | 仅生存模式启用 |
| `adventureEnabled` | `true` | - | 冒险模式启用 |
| `preferCharcoal` | `false` | - | 优先木炭（`true`）还是煤炭（`false`） |
| `debugLog` | `false` | - | 调试日志 |

## 🛠️ 构建 / Build

需要 JDK 21、Gradle 8.9+ 与 NeoGradle 7.1.38（`net.neoforged.gradle.userdev`）：

```powershell
# Windows (PowerShell)
$env:JAVA_HOME = "<jdk21-path>"
& gradle-8.9\bin\gradle.bat build --no-daemon
```

构建产物位于 `build/libs/torchautocraft-1.20.6-1.0.0.jar`（无 reobf 步骤，直接可用）。

## ⌨️ 命令 / Command

`/torchautocraft`（等级 2 权限，单人开启作弊即可用；Brigadier 注册）

| 子命令 | 作用 |
|---|---|
| `on` | 启用自动合成 |
| `off` | 禁用自动合成 |
| `toggle`（缺省） | 切换开关 |
| `status` | 查看当前状态 |

仅临时修改运行时开关，**不写入 toml、重启后恢复 toml 配置**。

## 🚀 安装 / Install

1. 安装 [NeoForge 1.20.6](https://neoforged.net/)（20.6.x）。
2. 将 `torchautocraft-1.20.6-1.0.0.jar` 放入 `mods/` 文件夹。
3. 启动游戏即可，无需额外配置。

## 📝 说明 / Notes

- 移植要点（1.20.5 移植自 1.8.9 Forge；1.20.6 在其上更新依赖）：
  - 加载器从 Forge 换为 **NeoForge**；元数据为 `META-INF/neoforge.mods.toml`（20.5 起改名，无需 pack.mcmeta）
  - `@Mod` 构造器注入 `IEventBus` + `ModContainer`；配置改用 `ModConfigSpec`（TOML）
  - `PlayerTickEvent.Pre/Post` 拆分（`net.neoforged.neoforge.event.tick`），本 mod 用 `.Post`
  - 命令改 Brigadier，经 `RegisterCommandsEvent` 注册；反馈用 `sendSuccess(Supplier<Component>, ...)`
  - `ItemStack`：`getCount/shrink/grow/isEmpty`；`Inventory.getItem/setItem`；`player.drop(stack, false)` 丢地；`inventoryMenu.broadcastChanges()` 同步
  - 本机需要 **Java 21**（1.20.5 强制）
- 本 mod 不包含任何网络链接（不含遥测/更新检查）。
- 1.20.6 相对 1.20.5 的变化（NeoForge 20.6.141）：本 mod 涉及的 API（`PlayerTickEvent.Post`、`ModConfigSpec`、Brigadier 命令、`Inventory`）完全兼容，零逻辑改动；注意 `ModConfigSpec.ConfigValue.get()` 在配置未加载时会抛异常，故配置仅在 tick 回调中读取。

## 📄 许可证 / License

[MIT](LICENSE)
