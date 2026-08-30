package com.github.torchautocraft;

import cpw.mods.fml.common.FMLCommonHandler;
import cpw.mods.fml.common.Mod;
import cpw.mods.fml.common.Mod.EventHandler;
import cpw.mods.fml.common.event.FMLPostInitializationEvent;
import cpw.mods.fml.common.event.FMLPreInitializationEvent;
import cpw.mods.fml.common.event.FMLServerStartingEvent;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.common.config.Configuration;
import net.minecraftforge.common.config.Property;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import java.io.File;

/**
 * Torch AutoCraft — Minecraft Forge 1.7.10 移植版。
 *
 * 1.7.10 差异：
 *   - Forge 包名 net.minecraftforge.fml.* → cpw.mods.fml.*
 *   - 无副手槽（1.9 才有），触发判定区仅手持栏（slot 0~8）
 *   - Configuration API：get(category, key, default, comment)（参数顺序与 1.12.2 相反）
 *   - 语言：英文注释，无需本地化（与 1.12.2 一致，仅英文）
 */
@Mod(
    modid = TorchAutoCraft.MODID,
    name = TorchAutoCraft.NAME,
    version = TorchAutoCraft.VERSION,
    acceptableRemoteVersions = "*"
)
public class TorchAutoCraft {

    public static final String MODID = "torchautocraft";
    public static final String NAME = "Torch AutoCraft";
    public static final String VERSION = "1.7.10-1.0.1";

    public static Logger logger = LogManager.getLogger(MODID);

    // 配置实例（供 Handler 读取）
    public static Configuration config;

    // 配置项缓存（FMLPreInitialization 时加载）
    public static boolean cfgEnabled;
    public static int cfgTorchThreshold;
    public static int cfgCraftAmount;
    public static int cfgCheckIntervalTicks;
    public static boolean cfgSurvivalOnly;
    public static boolean cfgAdventureEnabled;
    public static boolean cfgPreferCharcoal;
    public static boolean cfgDebugLog;

    // 运行时开关：由 /torchautocraft 命令临时控制，不写入 cfg、不持久化
    public static volatile boolean runtimeEnabled = true;

    @EventHandler
    public void preInit(FMLPreInitializationEvent event) {
        // 加载配置文件
        File configFile = event.getSuggestedConfigurationFile();
        config = new Configuration(configFile);
        loadConfig();

        // 注册事件处理器
        // 关键：1.7.10 中 PlayerTickEvent 只投递到 FMLCommonHandler.instance().bus()，
        // 仅注册 MinecraftForge.EVENT_BUS 会导致 handler 永远不触发。因此同时注册两条总线。
        TorchAutoCraftHandler handler = new TorchAutoCraftHandler();
        MinecraftForge.EVENT_BUS.register(handler);
        FMLCommonHandler.instance().bus().register(handler);

        logger.info("TorchAutoCraft preInit complete. Enabled=" + cfgEnabled);
    }

    @EventHandler
    public void postInit(FMLPostInitializationEvent event) {
        // 后初始化阶段：OreDictionary 此时已就绪
        TorchAutoCraftHandler.initOreDictCache();
        logger.info("TorchAutoCraft postInit complete. OreDictionary cache initialized.");
    }

    @EventHandler
    public void serverStarting(FMLServerStartingEvent event) {
        // 注册 /torchautocraft 命令，用于临时启用/禁用本 mod
        event.registerServerCommand(new TorchAutoCraftCommand());
        logger.info("TorchAutoCraft command '/torchautocraft' registered.");
    }

    /**
     * Loads all config options from the Configuration object and caches them.
     *
     * cfg file comments are written in en-US. This mod is English-only and
     * intentionally ships no lang files / localization keys.
     */
    public static void loadConfig() {
        config.load();

        // 1.7.10 Configuration API：get(category, key, default, comment[, min, max]) 返回 Property
        Property pEnabled = config.get(
            Configuration.CATEGORY_GENERAL, "enabled", true,
            "Whether to enable automatic torch crafting."
        );
        cfgEnabled = pEnabled.getBoolean(true);

        Property pTorchThreshold = config.get(
            Configuration.CATEGORY_GENERAL, "torchThreshold", 16,
            "Auto-craft when the torches in the hotbar drop below this value. Main inventory torches are always ignored.",
            1, 64
        );
        cfgTorchThreshold = pTorchThreshold.getInt(16);

        Property pCraftAmount = config.get(
            Configuration.CATEGORY_GENERAL, "craftAmount", 16,
            "Target number of torches to craft per trigger.",
            1, 64
        );
        cfgCraftAmount = pCraftAmount.getInt(16);

        Property pCheckInterval = config.get(
            Configuration.CATEGORY_GENERAL, "checkIntervalTicks", 20,
            "Check interval in game ticks. 20 ticks = 1 second.",
            1, 1200
        );
        cfgCheckIntervalTicks = pCheckInterval.getInt(20);

        Property pSurvivalOnly = config.get(
            Configuration.CATEGORY_GENERAL, "survivalOnly", true,
            "Only enable in survival mode. Disable to also apply in creative mode."
        );
        cfgSurvivalOnly = pSurvivalOnly.getBoolean(true);

        Property pAdventure = config.get(
            Configuration.CATEGORY_GENERAL, "adventureEnabled", true,
            "Whether to enable auto-crafting in adventure mode."
        );
        cfgAdventureEnabled = pAdventure.getBoolean(true);

        Property pPreferCharcoal = config.get(
            Configuration.CATEGORY_GENERAL, "preferCharcoal", false,
            "Prefer charcoal (true) or coal (false) as fuel."
        );
        cfgPreferCharcoal = pPreferCharcoal.getBoolean(false);

        Property pDebugLog = config.get(
            Configuration.CATEGORY_GENERAL, "debugLog", false,
            "Enable debug logging (prints info on every check)."
        );
        cfgDebugLog = pDebugLog.getBoolean(false);

        if (config.hasChanged()) {
            config.save();
        }
    }
}
