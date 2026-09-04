package com.github.torchautocraft;

import net.minecraftforge.common.ForgeConfigSpec;

/**
 * 1.16.5 配置：使用 ForgeConfigSpec（1.12.2 的 Configuration 已移除）。
 * 数值默认值与 1.12.2 版本完全一致。
 */
public class Config {

    public static final ForgeConfigSpec SPEC;

    // ---- 配置项句柄 ----
    private static final ForgeConfigSpec.BooleanValue ENABLED;
    private static final ForgeConfigSpec.IntValue TORCH_THRESHOLD;
    private static final ForgeConfigSpec.IntValue CRAFT_AMOUNT;
    private static final ForgeConfigSpec.IntValue CHECK_INTERVAL;
    private static final ForgeConfigSpec.BooleanValue SURVIVAL_ONLY;
    private static final ForgeConfigSpec.BooleanValue ADVENTURE_ENABLED;
    private static final ForgeConfigSpec.BooleanValue PREFER_CHARCOAL;
    private static final ForgeConfigSpec.BooleanValue DEBUG_LOG;
    private static final ForgeConfigSpec.BooleanValue COUNT_OFFHAND;

    // ---- 缓存值（ModConfigEvent.Loading/Reloading 时刷新）----
    public static boolean cfgEnabled;
    public static int cfgTorchThreshold;
    public static int cfgCraftAmount;
    public static int cfgCheckIntervalTicks;
    public static boolean cfgSurvivalOnly;
    public static boolean cfgAdventureEnabled;
    public static boolean cfgPreferCharcoal;
    public static boolean cfgDebugLog;
    public static boolean cfgCountOffhand;

    static {
        ForgeConfigSpec.Builder b = new ForgeConfigSpec.Builder();
        b.push("general");

        ENABLED = b.comment("Whether to enable automatic torch crafting.")
                .define("enabled", true);

        TORCH_THRESHOLD = b.comment(
                        "Auto-craft when the torches in the hotbar (and offhand, if counted) drop below this value. Main inventory torches are always ignored.")
                .defineInRange("torchThreshold", 16, 1, 64);

        CRAFT_AMOUNT = b.comment("Target number of torches to craft per trigger.")
                .defineInRange("craftAmount", 16, 1, 64);

        CHECK_INTERVAL = b.comment("Check interval in game ticks. 20 ticks = 1 second.")
                .defineInRange("checkIntervalTicks", 20, 1, 1200);

        SURVIVAL_ONLY = b.comment("Only enable in survival mode. Disable to also apply in creative mode.")
                .define("survivalOnly", true);

        ADVENTURE_ENABLED = b.comment("Whether to enable auto-crafting in adventure mode.")
                .define("adventureEnabled", true);

        PREFER_CHARCOAL = b.comment("Prefer charcoal (true) or coal (false) as fuel.")
                .define("preferCharcoal", false);

        DEBUG_LOG = b.comment("Enable debug logging (prints info on every check).")
                .define("debugLog", false);

        COUNT_OFFHAND = b.comment(
                        "Include the offhand (left hand) slot when counting torches for the auto-craft trigger. Main inventory torches are always ignored.")
                .define("countOffhand", true);

        b.pop();
        SPEC = b.build();
    }

    /** 将配置值刷入缓存。在 ModConfigEvent.Loading / Reloading 时调用。 */
    public static void refresh() {
        cfgEnabled = ENABLED.get();
        cfgTorchThreshold = TORCH_THRESHOLD.get();
        cfgCraftAmount = CRAFT_AMOUNT.get();
        cfgCheckIntervalTicks = CHECK_INTERVAL.get();
        cfgSurvivalOnly = SURVIVAL_ONLY.get();
        cfgAdventureEnabled = ADVENTURE_ENABLED.get();
        cfgPreferCharcoal = PREFER_CHARCOAL.get();
        cfgDebugLog = DEBUG_LOG.get();
        cfgCountOffhand = COUNT_OFFHAND.get();
    }

    static {
        // 类加载即刷新一次，保证配置文件尚未载入时也有正确默认值
        refresh();
    }
}
