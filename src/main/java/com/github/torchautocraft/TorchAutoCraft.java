package com.github.torchautocraft;

import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.ModLoadingContext;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import net.minecraftforge.fml.config.ModConfig;
import net.minecraftforge.fml.event.lifecycle.FMLCommonSetupEvent;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

/**
 * Torch AutoCraft —— 1.16.5 Forge 移植版。
 *
 * 与 1.12.2 版本的主要差异：
 *   - Configuration → ForgeConfigSpec（见 Config）
 *   - OreDictionary → 物品标签（原版 minecraft:coals + Forge forge:rods/wooden）
 *   - FML 事件总线合并，PlayerTickEvent 只在 FORGE 总线
 *   - ICommands 系统命令 → Brigadier（/torchautocraft）
 *   - 木炭自 1.13 起为独立物品，不再需要元数据匹配
 */
@Mod(TorchAutoCraft.MODID)
public class TorchAutoCraft {

    public static final String MODID = "torchautocraft";
    public static final String NAME = "Torch AutoCraft";
    public static final String VERSION = "1.1.0";

    public static final Logger logger = LogManager.getLogger(MODID);

    /** 运行时开关：由 /torchautocraft 命令临时控制，不写入配置文件、不持久化 */
    public static volatile boolean runtimeEnabled = true;

    private final TorchAutoCraftHandler handler = new TorchAutoCraftHandler();

    public TorchAutoCraft() {
        // 注册配置文件（config/torchautocraft-common.toml）
        ModLoadingContext.get().registerConfig(ModConfig.Type.COMMON, Config.SPEC);

        // 1.16.5 双总线：生命周期事件（CommonSetup/ModConfigEvent）走 MOD 总线，
        // 游戏事件（RegisterCommandsEvent）与 PlayerTickEvent 走 FORGE 总线。
        // 注意：MOD 总线要求注册对象的所有 @SubscribeEvent 方法都是 IModBusEvent，
        // 因此生命周期监听必须放在独立的静态内部类里。
        FMLJavaModLoadingContext.get().getModEventBus().register(new LifecycleHandler());
        MinecraftForge.EVENT_BUS.register(this);
        MinecraftForge.EVENT_BUS.register(handler);

        logger.info("TorchAutoCraft {} constructed.", VERSION);
    }

    /** MOD 总线监听：生命周期事件（不能与 FORGE 总线事件混在同一个注册对象上） */
    public static class LifecycleHandler {
        @SubscribeEvent
        public void onCommonSetup(FMLCommonSetupEvent event) {
            logger.info("TorchAutoCraft common setup complete. Enabled={}", Config.cfgEnabled);
        }

        @SubscribeEvent
        public void onModConfigEvent(ModConfig.ModConfigEvent event) {
            Config.refresh();
            logger.info("TorchAutoCraft config (re)loaded. Enabled={}", Config.cfgEnabled);
        }
    }

    @SubscribeEvent
    public void onRegisterCommands(RegisterCommandsEvent event) {
        event.getDispatcher().register(TorchAutoCraftCommand.build());
        logger.info("Command '/torchautocraft' registered.");
    }
}
