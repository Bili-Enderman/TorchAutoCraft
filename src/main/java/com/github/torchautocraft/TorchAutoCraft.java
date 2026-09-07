package com.github.torchautocraft;

import com.mojang.logging.LogUtils;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.neoforge.common.NeoForge;
import org.slf4j.Logger;

/**
 * Torch AutoCraft — Minecraft 1.21.11 NeoForge 移植版。
 *
 * 1.21.11 / NeoForge 21.11 差异（相对 1.20.6）：
 *   - NeoForge 21.11（21.11.45），元数据仍为 META-INF/neoforge.mods.toml
 *   - 21.11 官方大改名 ResourceLocation→Identifier、JSpecify 可空注解、RenderType/BakedQuad 重构；
 *     本 mod 未使用 ResourceLocation/渲染/注册表 API，均不受影响
 *   - 加载器注入、ModConfigSpec、PlayerTickEvent.Post、Brigadier、
 *     Inventory/ItemStack API 与 1.20.6 一致（以编译期验证为准）
 *   - Java 工具链仍为 21
 *
 * 1.20.6 / NeoForge 差异（相对 1.8.9 Forge）：
 *   - 加载器：NeoForge（20.6.141），元数据文件 META-INF/neoforge.mods.toml（1.20.5 起改名）
 *   - @Mod 只带 modid，构造器注入 IEventBus + ModContainer；无需 preInit/postInit 生命周期方法
 *   - 配置：Forge Configuration → ModConfigSpec（TOML，文件 torchautocraft-common.toml），
 *     在构造器中 modContainer.registerConfig(ModConfig.Type.COMMON, ...) 注册
 *   - 事件：TickEvent.PlayerTickEvent → PlayerTickEvent.Post（net.neoforged.neoforge.event.tick，
 *     Pre/Post 拆分，无 phase 字段），注册在 NeoForge.EVENT_BUS
 *   - 无 OreDictionary → 原版物品直比（coal/charcoal 在 1.13 后是两个独立物品）；
 *     木棍直比 Items.STICK（20.5.21-beta 的 Tags.Items 尚无 STICKS，1.20.6 沿用直比以求稳妥）
 *   - 命令：ICommand/CommandBase → Brigadier，经 RegisterCommandsEvent 注册
 *   - ItemStack：stackSize→getCount()，shrink/grow，isEmpty()；Inventory（原 InventoryPlayer），
 *     getItem/setItem（原 getStackInSlot/setInventorySlotContents）
 *   - 保留 1.7.10 时代的设计：无副手判定，仅手持栏（slot 0~8）参与触发
 * 1.20.6 相对 1.20.5（20.6.141 实测，SaveMySaves 同版验证）：
 *   - 本 mod 用到的 API（PlayerTickEvent.Post、ModConfigSpec、Brigadier、Inventory）完全兼容，零逻辑改动
 *   - ⚠️ ModConfigSpec.ConfigValue.get() 在配置未加载时抛 IllegalStateException（1.16.5 是静默默认值），
 *     故配置只允许在 tick 事件回调里读取，严禁类加载期/static 块读取
 *   - 命令反馈语言文件：assets/torchautocraft/lang/{en_us.json, zh_cn.json}（zh_CN+en_us 双语，运行时规范）
 */
@Mod(TorchAutoCraft.MODID)
public class TorchAutoCraft {

    public static final String MODID = "torchautocraft";
    public static final String NAME = "Torch AutoCraft";
    public static final String VERSION = "1.21.11-1.0.0";

    public static final Logger LOGGER = LogUtils.getLogger();

    // 运行时开关：由 /torchautocraft 命令临时控制，不写入 toml、不持久化
    public static volatile boolean runtimeEnabled = true;

    public TorchAutoCraft(IEventBus modEventBus, ModContainer modContainer) {
        // 注册配置（config/torchautocraft-common.toml）
        modContainer.registerConfig(ModConfig.Type.COMMON, TorchAutoCraftConfig.SPEC);

        // 注册游戏事件（玩家 tick、命令注册），均在 NeoForge.EVENT_BUS
        NeoForge.EVENT_BUS.register(new TorchAutoCraftHandler());
        NeoForge.EVENT_BUS.register(TorchAutoCraftCommand.class);

        LOGGER.info("TorchAutoCraft initialized (version {}).", VERSION);
    }
}
