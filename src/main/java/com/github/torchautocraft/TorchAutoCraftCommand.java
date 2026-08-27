package com.github.torchautocraft;

import net.minecraft.command.CommandBase;
import net.minecraft.command.ICommandSender;
import net.minecraft.server.MinecraftServer;

/**
 * /torchautocraft 命令：临时启用/禁用本 mod 的自动合成。
 *
 * 用法：
 *   /torchautocraft            → toggle
 *   /torchautocraft on|off     → 显式启用/禁用
 *   /torchautocraft status     → 查看当前状态
 *
 * 只影响运行时开关 TorchAutoCraft.runtimeEnabled，不写入 cfg、不持久化。
 */
public class TorchAutoCraftCommand extends CommandBase {

    @Override
    public String getName() {
        return "torchautocraft";
    }

    @Override
    public String getUsage(ICommandSender sender) {
        return "/torchautocraft <on|off|toggle|status>";
    }

    @Override
    public int getRequiredPermissionLevel() {
        // 2 = 管理员/OP 可用；单人模式玩家即 OP
        return 2;
    }

    @Override
    public void execute(MinecraftServer server, ICommandSender sender, String[] args) {
        String action = (args.length == 0) ? "toggle" : args[0].toLowerCase();
        boolean enabled;

        switch (action) {
            case "on":
                enabled = true;
                break;
            case "off":
                enabled = false;
                break;
            case "status":
                notifyCommandListener(sender, this,
                    "TorchAutoCraft is " + (TorchAutoCraft.runtimeEnabled ? "ENABLED" : "DISABLED"));
                return;
            case "toggle":
            default:
                enabled = !TorchAutoCraft.runtimeEnabled;
                break;
        }

        TorchAutoCraft.runtimeEnabled = enabled;
        notifyCommandListener(sender, this,
            "TorchAutoCraft automatic crafting " + (enabled ? "enabled" : "disabled"));
    }
}
