package com.github.torchautocraft;

import net.neoforged.neoforge.common.ModConfigSpec;

/**
 * 配置：ModConfigSpec（NeoForge 1.20.5 的 TOML 配置系统，取代旧版 Configuration/cfg）。
 *
 * 文件位置：config/torchautocraft-common.toml（Type.COMMON 的默认命名）。
 * 注释全英文，延续本 mod「仅英文、无本地化」的约定。
 * 选项与 1.7.10/1.8.9 版完全一致。
 */
public class TorchAutoCraftConfig {

    private static final ModConfigSpec.Builder BUILDER = new ModConfigSpec.Builder();

    public static final ModConfigSpec.BooleanValue ENABLED = BUILDER
            .comment("Whether to enable automatic torch crafting.")
            .define("enabled", true);

    public static final ModConfigSpec.IntValue TORCH_THRESHOLD = BUILDER
            .comment("Auto-craft when the torches in the hotbar drop below this value. Main inventory torches are always ignored.")
            .defineInRange("torchThreshold", 16, 1, 64);

    public static final ModConfigSpec.IntValue CRAFT_AMOUNT = BUILDER
            .comment("Target number of torches to craft per trigger.")
            .defineInRange("craftAmount", 16, 1, 64);

    public static final ModConfigSpec.IntValue CHECK_INTERVAL_TICKS = BUILDER
            .comment("Check interval in game ticks. 20 ticks = 1 second.")
            .defineInRange("checkIntervalTicks", 20, 1, 1200);

    public static final ModConfigSpec.BooleanValue SURVIVAL_ONLY = BUILDER
            .comment("Only enable in survival mode. Disable to also apply in creative mode.")
            .define("survivalOnly", true);

    public static final ModConfigSpec.BooleanValue ADVENTURE_ENABLED = BUILDER
            .comment("Whether to enable auto-crafting in adventure mode.")
            .define("adventureEnabled", true);

    public static final ModConfigSpec.BooleanValue PREFER_CHARCOAL = BUILDER
            .comment("Prefer charcoal (true) or coal (false) as fuel.")
            .define("preferCharcoal", false);

    public static final ModConfigSpec.BooleanValue DEBUG_LOG = BUILDER
            .comment("Enable debug logging (prints info on every check).")
            .define("debugLog", false);

    public static final ModConfigSpec SPEC = BUILDER.build();
}
