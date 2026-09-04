package com.github.torchautocraft;

import net.minecraft.command.CommandBase;
import net.minecraft.command.ICommandSender;
import net.minecraft.util.ChatComponentText;

/**
 * /torchautocraft 命令：临时启用/禁用本 mod 的自动合成。
 *
 * 1.8.9 旧版 CommandBase 命名（与 1.7.10 相同，命令大改版是 1.9+ 的事）：
 *   - getCommandName()（非 getName()）
 *   - getCommandUsage(sender)（非 getUsage(sender)）
 *   - processCommand(sender, args)（非 execute(server, sender, args)）
 * 反馈消息使用 ChatComponentText（1.11 才改为 ITextComponent/TextComponentString）。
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
    public String getCommandName() {
        return "torchautocraft";
    }

    @Override
    public String getCommandUsage(ICommandSender sender) {
        return "/torchautocraft <on|off|toggle|status>";
    }

    @Override
    public int getRequiredPermissionLevel() {
        // 2 = 管理员/OP 可用；单人模式玩家即 OP
        return 2;
    }

    @Override
    public void processCommand(ICommandSender sender, String[] args) {
        String action = (args.length == 0) ? "toggle" : args[0].toLowerCase();

        switch (action) {
            case "on":
                TorchAutoCraft.runtimeEnabled = true;
                sender.addChatMessage(new ChatComponentText("TorchAutoCraft automatic crafting enabled"));
                break;
            case "off":
                TorchAutoCraft.runtimeEnabled = false;
                sender.addChatMessage(new ChatComponentText("TorchAutoCraft automatic crafting disabled"));
                break;
            case "status":
                sender.addChatMessage(new ChatComponentText(
                    "TorchAutoCraft is " + (TorchAutoCraft.runtimeEnabled ? "ENABLED" : "DISABLED")));
                break;
            case "toggle":
            default:
                TorchAutoCraft.runtimeEnabled = !TorchAutoCraft.runtimeEnabled;
                sender.addChatMessage(new ChatComponentText(
                    "TorchAutoCraft automatic crafting " + (TorchAutoCraft.runtimeEnabled ? "enabled" : "disabled")));
                break;
        }
    }
}
