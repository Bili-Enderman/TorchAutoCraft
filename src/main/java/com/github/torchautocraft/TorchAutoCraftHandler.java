package com.github.torchautocraft;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/**
 * 核心逻辑：监听玩家 tick，检测手持栏（slot 0~8）【原版火把】数量，
 * 不足时消耗背包中的煤炭/木炭+木棍，合成【原版火把】并补充到手持栏。
 *
 * 1.20.6 移植要点（相对 1.8.9）：
 *   - 事件：PlayerTickEvent.Post（1.20.5 起 Pre/Post 拆分，1.20.6 沿用，无 phase）；仅逻辑服务端处理
 *   - 触发判定区仍为手持栏（slot 0~8）；背包主区（slot 9~35）不参与判定；
 *     副手槽虽在 1.9 已存在，但延续旧版设计不参与判定
 *   - 物品匹配：1.13 后煤炭/木炭是独立物品（Items.COAL / Items.CHARCOAL），无需元数据；
 *     木棍匹配原版 Items.STICK（20.5.21-beta 的 Tags.Items 尚无 STICKS/c:sticks 标签，
 *     故不使用标签匹配）
 *   - ItemStack：getCount()/shrink()/grow()/isEmpty()；空槽为 ItemStack.EMPTY
 *   - Inventory（原 InventoryPlayer）：getItem(i)/setItem(i, stack)
 *   - 丢地：player.drop(stack, false)（原 dropPlayerItemWithRandomChoice）
 *   - 同步：ServerPlayer.inventoryMenu.broadcastChanges()（原 detectAndSendChanges）
 *   - 游戏模式：ServerPlayer.gameMode.getGameModeForPlayer()（比旧版 capabilities 组合判断更直接）
 *
 * 触发规则（与旧版一致）：
 *   - 手持栏火把数低于阈值（torchThreshold）时合成补充
 *   - 手持栏火把数为 0（完全清空）时不补充（尊重玩家主动清空）
 *   - 运行时开关：/torchautocraft 命令可临时启用/禁用（不写入 toml）
 */
public class TorchAutoCraftHandler {

    // ========== 原版火把 Item ==========
    // 1.20.6 中火把有独立物品 Items.TORCH（不再需要从 Block 取 ItemBlock）
    private static final Item ITEM_TORCH = Items.TORCH;

    // ========== 槽位范围 ==========
    // Inventory.getContainerSize() 中主物品栏为 36：
    //   slot 0~8  手持栏（触发判定区）
    //   slot 9~35 背包主区（仅作材料来源与合成火把溢出区，火把数量不参与触发判定）
    // 盔甲（36~39）与副手（40）不参与，本 mod 绝不操作
    private static final int HOTBAR_END = 9;
    private static final int MAIN_INVENTORY_END = 36;

    // ========== 每 tick 计时器 ==========
    private int tickCounter = 0;

    // ============================================================
    //                    主事件入口
    // ============================================================

    @SubscribeEvent
    public void onPlayerTick(PlayerTickEvent.Post event) {
        Player player = event.getEntity();

        // 仅逻辑服务端（单人世界/整合包服务端）
        if (player.level().isClientSide()) return;
        if (!(player instanceof ServerPlayer serverPlayer)) return;

        // 检查是否启用（toml 配置 + /torchautocraft 运行时开关）
        if (!TorchAutoCraftConfig.ENABLED.get() || !TorchAutoCraft.runtimeEnabled) return;

        // 检查游戏模式
        if (!isAllowedGameMode(serverPlayer)) return;

        // 节流：每 N tick 检测一次
        tickCounter++;
        if (tickCounter < TorchAutoCraftConfig.CHECK_INTERVAL_TICKS.get()) return;
        tickCounter = 0;

        // 执行检测与合成
        tryAutoCraftTorches(serverPlayer);
    }

    /**
     * 判断玩家当前游戏模式是否允许自动合成。
     * 1.20.6 直接读服务端 GameType，比旧版按 capabilities 组合猜测更可靠。
     */
    private boolean isAllowedGameMode(ServerPlayer player) {
        GameType mode = player.gameMode.getGameModeForPlayer();

        if (mode == GameType.CREATIVE) {
            // 创造模式：survivalOnly=true 时排除
            return !TorchAutoCraftConfig.SURVIVAL_ONLY.get();
        }
        if (mode == GameType.ADVENTURE) {
            return TorchAutoCraftConfig.ADVENTURE_ENABLED.get();
        }
        // 生存模式允许；旁观模式不允许
        return mode == GameType.SURVIVAL;
    }

    // ============================================================
    //                  核心：检测 + 合成
    // ============================================================

    private void tryAutoCraftTorches(ServerPlayer player) {
        Inventory inv = player.getInventory();

        // 1. 统计手持栏（slot 0~8）中的火把数量。背包主区（slot 9~35）不参与判定。
        int hotbarCount = countTorchesInSlots(inv, 0, HOTBAR_END);
        int carriedTorchCount = hotbarCount;

        // 2. 手持栏完全没有火把时不补充（尊重玩家主动清空，避免强行塞火把）。
        if (carriedTorchCount == 0) {
            if (TorchAutoCraftConfig.DEBUG_LOG.get()) {
                TorchAutoCraft.LOGGER.info(
                    "[TorchAutoCraft] Player={}, hotbar={}: no torches at all, skip refill.",
                    player.getName().getString(), hotbarCount
                );
            }
            return;
        }

        if (TorchAutoCraftConfig.DEBUG_LOG.get()) {
            TorchAutoCraft.LOGGER.info(
                "[TorchAutoCraft] Player={}, hotbar={}, threshold={}",
                player.getName().getString(), hotbarCount, TorchAutoCraftConfig.TORCH_THRESHOLD.get()
            );
        }

        // 3. 火把充足，无需合成
        int threshold = TorchAutoCraftConfig.TORCH_THRESHOLD.get();
        if (carriedTorchCount >= threshold) return;

        // 4. 计算需要合成的火把数量
        int needed = threshold - carriedTorchCount;
        int targetCraft = Math.min(needed, TorchAutoCraftConfig.CRAFT_AMOUNT.get());
        // 每 1 煤炭/木炭 + 1 木棍 = 4 火把，所需材料组数 = ceil(targetCraft / 4)
        int requiredPairs = (targetCraft + 3) / 4;

        if (TorchAutoCraftConfig.DEBUG_LOG.get()) {
            TorchAutoCraft.LOGGER.info(
                "[TorchAutoCraft] Need to craft: targetCraft={}, requiredCoalStickPairs={}",
                targetCraft, requiredPairs
            );
        }

        // 5. 在背包中查找燃料（煤炭/木炭）和木棍并合成
        int craftedPairs = consumeMaterialsAndCraft(inv, requiredPairs);
        if (craftedPairs <= 0) {
            if (TorchAutoCraftConfig.DEBUG_LOG.get()) {
                TorchAutoCraft.LOGGER.info("[TorchAutoCraft] No coal/stick found, cannot craft.");
            }
            return;
        }

        int torchesProduced = craftedPairs * 4;

        // 6. 分配合成出的火把：手持栏已有火把格 → 手持栏空槽 → 背包主区 → 丢地
        distributeTorches(inv, player, torchesProduced);

        // 7. 同步库存到客户端（关键！否则客户端显示旧数据，物品会变"幽灵"）
        player.inventoryMenu.broadcastChanges();

        if (TorchAutoCraftConfig.DEBUG_LOG.get()) {
            TorchAutoCraft.LOGGER.info(
                "[TorchAutoCraft] Crafted {} pairs -> {} torches, distributed.",
                craftedPairs, torchesProduced
            );
        }
    }

    // ============================================================
    //                    库存扫描与修改
    // ============================================================

    /** 统计 [start, end) 槽位范围内【原版火把】的数量 */
    private int countTorchesInSlots(Inventory inv, int start, int end) {
        int total = 0;
        for (int i = start; i < end; i++) {
            ItemStack stack = inv.getItem(i);
            if (!stack.isEmpty() && stack.is(ITEM_TORCH)) {
                total += stack.getCount();
            }
        }
        return total;
    }

    /**
     * 在背包中查找煤炭/木炭和木棍，逐组消耗（各 1 个），合成火把。
     *
     * 1.13 后煤炭/木炭为独立物品，直接按物品匹配（无需元数据）。
     *
     * @return 实际成功消耗的 (燃料+木棍) 组数
     */
    private int consumeMaterialsAndCraft(Inventory inv, int maxPairs) {
        // 遍历主物品栏所有槽位，分类收集
        List<Integer> coalSlots     = new ArrayList<>();  // 煤炭
        List<Integer> charcoalSlots = new ArrayList<>();  // 木炭
        List<Integer> stickSlots    = new ArrayList<>();

        for (int i = 0; i < MAIN_INVENTORY_END; i++) {
            ItemStack stack = inv.getItem(i);
            if (stack.isEmpty()) continue;

            boolean matchesCoal     = stack.is(Items.COAL);
            boolean matchesCharcoal = stack.is(Items.CHARCOAL);

            if (matchesCoal || matchesCharcoal) {
                if (matchesCharcoal && TorchAutoCraftConfig.PREFER_CHARCOAL.get()) {
                    charcoalSlots.add(0, i); // 优先木炭时插到前面
                } else if (matchesCoal && !TorchAutoCraftConfig.PREFER_CHARCOAL.get()) {
                    coalSlots.add(0, i);     // 优先煤炭时插到前面
                } else if (matchesCharcoal) {
                    charcoalSlots.add(i);     // 非优先，追加到末尾
                } else if (matchesCoal) {
                    coalSlots.add(i);
                }
            }

            if (stack.is(Items.STICK)) {
                stickSlots.add(i);
            }
        }

        // 合并燃料列表：根据配置决定木炭/煤炭的优先级
        List<Integer> fuelSlots = new ArrayList<>();
        if (TorchAutoCraftConfig.PREFER_CHARCOAL.get()) {
            fuelSlots.addAll(charcoalSlots);
            fuelSlots.addAll(coalSlots);
        } else {
            fuelSlots.addAll(coalSlots);
            fuelSlots.addAll(charcoalSlots);
        }

        if (TorchAutoCraftConfig.DEBUG_LOG.get()) {
            TorchAutoCraft.LOGGER.info(
                "[TorchAutoCraft] fuelSlots={}, stickSlots={}",
                fuelSlots.size(), stickSlots.size()
            );
        }

        // 逐组消耗
        int craftedPairs = 0;
        int fuelIdx  = 0;
        int stickIdx = 0;

        while (craftedPairs < maxPairs
                && fuelIdx < fuelSlots.size()
                && stickIdx < stickSlots.size()) {

            int fuelSlot  = fuelSlots.get(fuelIdx);
            int stickSlot = stickSlots.get(stickIdx);

            ItemStack fuelStack  = inv.getItem(fuelSlot);
            ItemStack stickStack = inv.getItem(stickSlot);

            // 槽位已被消耗空，移动到下一个
            if (fuelStack.isEmpty())  { fuelIdx++; continue; }
            if (stickStack.isEmpty()) { stickIdx++; continue; }

            // 各消耗 1 个
            fuelStack.shrink(1);
            stickStack.shrink(1);

            // 数量为 0 时显式清空槽位并递增索引
            if (fuelStack.isEmpty()) {
                inv.setItem(fuelSlot, ItemStack.EMPTY);
                fuelIdx++;
            }
            if (stickStack.isEmpty()) {
                inv.setItem(stickSlot, ItemStack.EMPTY);
                stickIdx++;
            }

            craftedPairs++;
        }

        return craftedPairs;
    }

    /**
     * 将合成出的火把分配到 手持栏（堆叠已有 → 空槽）→ 背包主区 → 丢地。
     * 策略与旧版一致：
     *   1) 堆叠到手持栏已有的【原版】火把格
     *   2) 填入手持栏空槽
     *   3) 手持栏满了 → 放入背包主区（slot 9~35）
     *   4) 仍放不下 → 丢到玩家脚下
     */
    private void distributeTorches(Inventory inv, Player player, int torchesToAdd) {
        int remaining = torchesToAdd;

        // ---- 第 1 步：堆叠到手持栏已有的【原版】火把格 ----
        for (int i = 0; i < 9 && remaining > 0; i++) {
            ItemStack stack = inv.getItem(i);
            if (!stack.isEmpty() && stack.is(ITEM_TORCH)) {
                int maxStack = stack.getMaxStackSize();
                int canAdd = Math.min(remaining, maxStack - stack.getCount());
                if (canAdd > 0) {
                    stack.grow(canAdd);
                    remaining -= canAdd;
                }
            }
        }

        // ---- 第 2 步：填入手持栏空槽 ----
        for (int i = 0; i < 9 && remaining > 0; i++) {
            ItemStack stack = inv.getItem(i);
            if (stack.isEmpty()) {
                int add = Math.min(remaining, ITEM_TORCH.getDefaultMaxStackSize());
                inv.setItem(i, new ItemStack(ITEM_TORCH, add));
                remaining -= add;
            }
        }

        // ---- 第 3 步：放入背包主区（slot 9~35），先堆叠【原版】火把再填空 ----
        for (int i = 9; i < MAIN_INVENTORY_END && remaining > 0; i++) {
            ItemStack stack = inv.getItem(i);
            if (!stack.isEmpty() && stack.is(ITEM_TORCH)) {
                int maxStack = stack.getMaxStackSize();
                int canAdd = Math.min(remaining, maxStack - stack.getCount());
                if (canAdd > 0) {
                    stack.grow(canAdd);
                    remaining -= canAdd;
                }
            }
        }
        for (int i = 9; i < MAIN_INVENTORY_END && remaining > 0; i++) {
            ItemStack stack = inv.getItem(i);
            if (stack.isEmpty()) {
                int add = Math.min(remaining, ITEM_TORCH.getDefaultMaxStackSize());
                inv.setItem(i, new ItemStack(ITEM_TORCH, add));
                remaining -= add;
            }
        }

        // ---- 第 4 步：实在放不下，丢地上 ----
        while (remaining > 0) {
            int drop = Math.min(remaining, ITEM_TORCH.getDefaultMaxStackSize());
            player.drop(new ItemStack(ITEM_TORCH, drop), false);
            remaining -= drop;
        }
    }
}
