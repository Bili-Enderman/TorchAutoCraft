package com.github.torchautocraft;

import net.minecraftforge.common.config.Configuration;
import net.minecraftforge.common.config.Property;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.Mod.EventHandler;
import net.minecraftforge.fml.common.event.FMLPreInitializationEvent;
import net.minecraftforge.fml.common.event.FMLPostInitializationEvent;
import net.minecraftforge.fml.common.event.FMLServerStartingEvent;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.fml.common.FMLCommonHandler;
import org.apache.logging.log4j.Logger;
import org.apache.logging.log4j.LogManager;

import java.io.File;

@Mod(
    modid = TorchAutoCraft.MODID,
    name = TorchAutoCraft.NAME,
    version = TorchAutoCraft.VERSION,
    useMetadata = true,
    acceptableRemoteVersions = "*"
)
public class TorchAutoCraft {

    public static final String MODID = "torchautocraft";
    public static final String NAME = "Torch AutoCraft";
    public static final String VERSION = "1.0.4";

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
    public static boolean cfgCountOffhand;

    // 运行时开关：由 /torchautocraft 命令临时控制，不写入 cfg、不持久化
    public static volatile boolean runtimeEnabled = true;

    @EventHandler
    public void preInit(FMLPreInitializationEvent event) {
        // 加载配置文件
        File configFile = event.getSuggestedConfigurationFile();
        config = new Configuration(configFile);
        loadConfig();

        // 注册事件处理器
        // 关键：1.12.2 中 PlayerTickEvent 只投递到 FMLCommonHandler.instance().bus()，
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

        Property pEnabled = config.get(
            "enabled", "general", true,
            "Whether to enable automatic torch crafting."
        );
        cfgEnabled = pEnabled.getBoolean(true);

        Property pTorchThreshold = config.get(
            "torchThreshold", "general", 16,
            "Auto-craft when the torches in the hotbar (and offhand, if counted) drop below this value. Main inventory torches are always ignored.",
            1, 64
        );
        cfgTorchThreshold = pTorchThreshold.getInt(16);

        Property pCraftAmount = config.get(
            "craftAmount", "general", 16,
            "Target number of torches to craft per trigger.",
            1, 64
        );
        cfgCraftAmount = pCraftAmount.getInt(16);

        Property pCheckInterval = config.get(
            "checkIntervalTicks", "general", 20,
            "Check interval in game ticks. 20 ticks = 1 second.",
            1, 1200
        );
        cfgCheckIntervalTicks = pCheckInterval.getInt(20);

        Property pSurvivalOnly = config.get(
            "survivalOnly", "general", true,
            "Only enable in survival mode. Disable to also apply in creative mode."
        );
        cfgSurvivalOnly = pSurvivalOnly.getBoolean(true);

        Property pAdventure = config.get(
            "adventureEnabled", "general", true,
            "Whether to enable auto-crafting in adventure mode."
        );
        cfgAdventureEnabled = pAdventure.getBoolean(true);

        Property pPreferCharcoal = config.get(
            "preferCharcoal", "general", false,
            "Prefer charcoal (true) or coal (false) as fuel."
        );
        cfgPreferCharcoal = pPreferCharcoal.getBoolean(false);

        Property pDebugLog = config.get(
            "debugLog", "general", false,
            "Enable debug logging (prints info on every check)."
        );
        cfgDebugLog = pDebugLog.getBoolean(false);

        Property pCountOffhand = config.get(
            "countOffhand", "general", true,
            "Include the offhand (left hand) slot when counting torches for the auto-craft trigger. Main inventory torches are always ignored."
        );
        cfgCountOffhand = pCountOffhand.getBoolean(true);

        if (config.hasChanged()) {
            config.save();
        }
    }
}
