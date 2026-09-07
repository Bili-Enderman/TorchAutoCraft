package com.github.torchautocraft;

import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.server.permissions.Permission;
import net.minecraft.server.permissions.PermissionLevel;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

/**
 * /torchautocraft 命令：临时启用/禁用本 mod 的自动合成。
 *
 * 1.21.11 命令体系：Brigadier 不变；权限检查重做 ——
 *   hasPermission(int) → permissions().hasPermission(new Permission.HasCommandLevel(level))。
 *   旧 level 2（OP）对应 PermissionLevel.GAMEMASTERS。
 * 经 RegisterCommandsEvent 注册（NeoForge 游戏事件总线）。
 * 反馈：CommandSourceStack.sendSuccess(Supplier<Component>, broadcast)（1.20.2+ 为 Supplier 形式，1.21.11 沿用）。
 *
 * 用法（与 1.7.10/1.8.9 版一致）：
 *   /torchautocraft            → toggle
 *   /torchautocraft on|off     → 显式启用/禁用
 *   /torchautocraft status     → 查看当前状态
 *
 * 权限：需要等级 2（OP/管理员；单人开启作弊即可用）。
 * 只影响运行时开关 TorchAutoCraft.runtimeEnabled，不写入 toml、不持久化。
 *
 * 本地化（运行时规范）：反馈一律走 Component.translatable + 语言文件
 * assets/torchautocraft/lang/{en_us.json, zh_cn.json}，与 1.16.5 版一致。
 */
public class TorchAutoCraftCommand {

    /** 语言文件键前缀 */
    private static final String LANG_PREFIX = "commands.torchautocraft.";

    @SubscribeEvent
    public static void onRegisterCommands(RegisterCommandsEvent event) {
        LiteralArgumentBuilder<CommandSourceStack> root = Commands.literal("torchautocraft")
                .requires(source -> source.permissions()
                        .hasPermission(new Permission.HasCommandLevel(PermissionLevel.GAMEMASTERS)))
                .executes(ctx -> {
                    TorchAutoCraft.runtimeEnabled = !TorchAutoCraft.runtimeEnabled;
                    return feedback(ctx.getSource(),
                            TorchAutoCraft.runtimeEnabled ? "enabled" : "disabled");
                })
                .then(Commands.literal("on").executes(ctx -> {
                    TorchAutoCraft.runtimeEnabled = true;
                    return feedback(ctx.getSource(), "enabled");
                }))
                .then(Commands.literal("off").executes(ctx -> {
                    TorchAutoCraft.runtimeEnabled = false;
                    return feedback(ctx.getSource(), "disabled");
                }))
                .then(Commands.literal("toggle").executes(ctx -> {
                    TorchAutoCraft.runtimeEnabled = !TorchAutoCraft.runtimeEnabled;
                    return feedback(ctx.getSource(),
                            TorchAutoCraft.runtimeEnabled ? "enabled" : "disabled");
                }))
                .then(Commands.literal("status").executes(ctx ->
                        feedback(ctx.getSource(), "status_" + (TorchAutoCraft.runtimeEnabled ? "enabled" : "disabled"))));

        event.getDispatcher().register(root);
    }

    /**
     * 发送本地化反馈。state 为语言键后缀：enabled / disabled / status_enabled / status_disabled。
     */
    private static int feedback(CommandSourceStack source, String state) {
        source.sendSuccess(() -> Component.translatable(LANG_PREFIX + state), false);
        return 1;
    }
}
