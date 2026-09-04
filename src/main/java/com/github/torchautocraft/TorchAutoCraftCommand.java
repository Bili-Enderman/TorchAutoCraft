package com.github.torchautocraft;

import com.mojang.brigadier.Command;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.TranslatableComponent;

/**
 * /torchautocraft 命令（1.16.5 Brigadier 实现，替代 1.12.2 的 ICommand）。
 *
 * 用法：
 *   /torchautocraft            → toggle
 *   /torchautocraft on|off     → 显式启用/禁用
 *   /torchautocraft status     → 查看当前状态
 *
 * 只影响运行时开关 TorchAutoCraft.runtimeEnabled，不写入配置、不持久化。
 * 权限等级 2 = OP；单人模式玩家即 OP。
 */
public class TorchAutoCraftCommand {

    public static LiteralArgumentBuilder<CommandSourceStack> build() {
        return Commands.literal("torchautocraft")
                .requires(src -> src.hasPermission(2))
                .executes(ctx -> toggle(ctx.getSource()))
                .then(Commands.literal("on")
                        .executes(ctx -> set(ctx.getSource(), true)))
                .then(Commands.literal("off")
                        .executes(ctx -> set(ctx.getSource(), false)))
                .then(Commands.literal("status")
                        .executes(ctx -> status(ctx.getSource())));
    }

    private static int toggle(CommandSourceStack source) {
        return set(source, !TorchAutoCraft.runtimeEnabled);
    }

    private static int set(CommandSourceStack source, boolean enabled) {
        TorchAutoCraft.runtimeEnabled = enabled;
        source.sendSuccess(new TranslatableComponent(
                enabled ? "commands.torchautocraft.enabled" : "commands.torchautocraft.disabled"), false);
        return Command.SINGLE_SUCCESS;
    }

    private static int status(CommandSourceStack source) {
        source.sendSuccess(new TranslatableComponent(
                TorchAutoCraft.runtimeEnabled ? "commands.torchautocraft.status.enabled"
                        : "commands.torchautocraft.status.disabled"), false);
        return Command.SINGLE_SUCCESS;
    }
}
