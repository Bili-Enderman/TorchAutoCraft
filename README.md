# 🔥 Torch AutoCraft

> **This branch is the Minecraft Forge 1.8.9 port.** The 1.12.2 version lives on the `main` branch, the 1.7.10 port on the `mc1710` branch.

[![Minecraft](https://img.shields.io/badge/Minecraft-1.8.9-green.svg)](https://www.minecraft.net/)
[![Forge](https://img.shields.io/badge/Forge-11.15.1.2318-orange.svg)](https://files.minecraftforge.net/)
[![License](https://img.shields.io/badge/License-MIT-green.svg)](LICENSE)

一个简单的 Minecraft Forge 1.8.9 模组：当你**手持栏**中的原版火把数量低于阈值时，自动用背包中的**煤炭/木炭 + 木棍**合成原版火把补充。

A tiny Minecraft Forge 1.8.9 mod: when your **hotbar** vanilla torch count drops below a threshold, it automatically crafts vanilla torches from **coal/charcoal + stick** in your inventory.

---

## ✨ 功能特性 / Features

- **自动补火把** / Auto-refill torches — 火把不足时自动合成，无需打开合成台。
- **判定区** / Detection region — 手持栏 (0-8)；**背包主区 (9-35) 火把不参与判定**。
  1.8.9 没有副手槽（1.9 才引入），因此没有副手/左手逻辑。
  Hotbar (0-8) only; main inventory torches are ignored. 1.8.9 has no offhand slot, so there is no offhand logic.
- **矿物词典匹配** / OreDictionary — 优先按 `coal` / `charcoal` / `stickWood` 矿词匹配，兼容其他 mod 的燃料/木棍；无矿词时自动回退到原版物品。
- **合成配方** / Recipe — 1 煤炭/木炭 + 1 木棍 = **4 个原版火把**（与原版合成一致）。
- **火把分配** / Distribution — 堆叠到手持栏已有火把格 → 手持栏空槽 → 背包主区；背包满时多余火把**掉落在地**，绝不进入护甲栏。
- **零值守卫** / Zero guard — 手持栏火把数为 **0**（完全清空）时不自动补充（尊重玩家主动清空）。
- **命令开关** / Command toggle — `/torchautocraft on|off|toggle|status` 可临时启用/禁用本 mod（不写入 cfg）。
- **模式控制** / Game modes — 默认仅生存模式，冒险模式可选开启。
- **纯英文** / English-only — 不包含任何语言文件与本地化。

## ⚙️ 配置 / Config

配置文件位于 `config/torchautocraft.cfg`（注释为英文 en-US）：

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

需要 JDK 8 与 Gradle 4.10.3 + ForgeGradle 2.1.6（Forge 官方重发版，所有下载源均存活，无需手工补 jar）：

```powershell
# Windows (PowerShell)
$env:JAVA_HOME = "D:\Apps\JDK8"
& "C:\Users\<you>\.gradle\wrapper\dists\gradle-4.10.3-bin\<hash>\gradle-4.10.3\bin\gradle.bat" build --no-daemon
```

构建产物位于 `build/libs/torchautocraft-1.8.9-1.0.1.jar`。

## ⌨️ 命令 / Command

`/torchautocraft`（OP/管理员权限，单人模式直接可用）

| 子命令 | 作用 |
|---|---|
| `on` | 启用自动合成 |
| `off` | 禁用自动合成 |
| `toggle`（缺省） | 切换开关 |
| `status` | 查看当前状态 |

仅临时修改运行时开关，**不写入 cfg、重启后恢复 cfg 配置**。

## 🚀 安装 / Install

1. 安装 [Minecraft Forge 1.8.9](https://files.minecraftforge.net/)（11.15.1.2318 或更新）。
2. 将 `torchautocraft-1.8.9-1.0.1.jar` 放入 `mods/` 文件夹。
3. 启动游戏即可，无需额外配置。

## 📝 说明 / Notes

- 仅限**单人模式**生效。
- 1.8.9 移植要点（相对 1.7.10）：
  - FML 包名迁移：`cpw.mods.fml.*` → `net.minecraftforge.fml.*`
  - 事件总线合并：1.8 起 `TickEvent` 等游戏事件并入 `MinecraftForge.EVENT_BUS`，只注册一条总线
  - `getCommandSenderName()` → `getName()`
  - 其余 API（`worldObj`、`ItemStack.stackSize`、空栈 `null`、`Blocks.torch` 小写字段、旧版命令 API、`ChatComponentText`）与 1.7.10 一致，大改版发生在 1.9+ / 1.11
  - 木棍矿词仍为 `stickWood`；无副手槽，仅手持栏判定
- 本 mod 不包含任何网络链接（不含遥测/更新检查）。

## 📄 许可证 / License

[MIT](LICENSE)
