# 🔥 Torch AutoCraft

[![Minecraft](https://img.shields.io/badge/Minecraft-1.12.2-blue.svg)](https://www.minecraft.net/)
[![Forge](https://img.shields.io/badge/Forge-14.23.5.2847-orange.svg)](https://files.minecraftforge.net/)
[![License](https://img.shields.io/badge/License-MIT-green.svg)](LICENSE)

一个简单的 Minecraft Forge 1.12.2 模组：当你**手持栏**（及可选副手/左手）中的原版火把数量低于阈值时，自动用背包中的**煤炭/木炭 + 木棍**合成原版火把补充。

A tiny Minecraft Forge 1.12.2 mod: when your **hotbar** (and optional offhand) vanilla torch count drops below a threshold, it automatically crafts vanilla torches from **coal/charcoal + stick** in your inventory.

---

## ✨ 功能特性 / Features

- **自动补火把** / Auto-refill torches — 火把不足时自动合成，无需打开合成台。
- **判定区** / Detection region — 手持栏 (0-8) + 副手/左手 (slot 40，可 cfg 开关，默认计入)；**背包主区火把不参与判定**。
  Hotbar (0-8) + offhand (slot 40, configurable, on by default); main inventory torches are ignored.
- **矿物词典匹配** / OreDictionary — 优先按 `coal` / `charcoal` / `stick` 矿词匹配，兼容其他 mod 的燃料/木棍；无矿词时自动回退到原版物品。
- **合成配方** / Recipe — 1 煤炭/木炭 + 1 木棍 = **4 个原版火把**（与原版合成一致）。
- **火把分配** / Distribution — 合成出的火把优先填入手持栏；背包满时多余火把**掉落在地**，绝不进入护甲/副手栏。
- **模式控制** / Game modes — 默认仅生存模式，冒险模式可选开启。
- **多语言** / i18n — 简体中文 / English；游戏语言为简中或繁中时显示简体中文，其他语言显示英文。

## 🌐 语言 / Language

| 游戏语言 | 显示 |
|---|---|
| 简体中文 (zh_CN) | 简体中文 |
| 繁體中文 (zh_TW) | 简体中文 |
| 其他 (en_US, ...) | English |

## ⚙️ 配置 / Config

配置文件位于 `config/torchautocraft.cfg`（注释为英文 en-US）：

| 选项 | 默认值 | 范围 | 说明 |
|---|---|---|---|
| `enabled` | `true` | - | 是否启用自动合成 |
| `torchThreshold` | `16` | 1-64 | 火把总数低于此值触发合成 |
| `craftAmount` | `16` | 1-64 | 每次触发目标合成数量 |
| `checkIntervalTicks` | `20` | 1-1200 | 检测间隔（游戏刻，20 刻 = 1 秒） |
| `survivalOnly` | `true` | - | 仅生存模式启用 |
| `adventureEnabled` | `true` | - | 冒险模式启用 |
| `preferCharcoal` | `false` | - | 优先木炭（`true`）还是煤炭（`false`） |
| `debugLog` | `false` | - | 调试日志 |
| `countOffhand` | `true` | - | 触发判定是否计入副手（左手）槽位火把 |

## 🛠️ 构建 / Build

需要 JDK 8 与 Gradle 4.10.x：

```bash
# Linux / macOS
JAVA_HOME=/path/to/jdk8 gradle build

# Windows (cmd)
set JAVA_HOME=D:\Apps\JDK8
gradle build --offline
```

构建产物位于 `build/libs/torchautocraft-1.0.2.jar`。

## 🚀 安装 / Install

1. 安装 [Minecraft Forge 1.12.2](https://files.minecraftforge.net/)（14.23.5.2847 或更新）。
2. 将 `torchautocraft-1.0.2.jar` 放入 `mods/` 文件夹。
3. 启动游戏即可，无需额外配置。

## 📝 说明 / Notes

- 仅限**单人模式**生效。
- 本 mod 不包含任何网络链接（不含遥测/更新检查）。

## 📄 许可证 / License

[MIT](LICENSE)
