package com.github.torchautocraft;

import net.minecraft.tags.ItemTags;
import net.minecraft.tags.Tag;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraftforge.common.Tags;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * 核心逻辑：监听玩家 tick，检测手持栏（及可选副手/左手）【原版火把】数量，
 * 不足时通过物品标签匹配消耗背包中的煤炭/木炭+木棍，
 * 合成【原版火把】并补充到手持栏 / 副手。
 *
 * 设计原则（与 1.12.2 版一致）：
 *   - 火把检测 / 产出：固定使用 Items.TORCH（原版火把），不走标签
 *     （1.13+ 火把有了独立 Item，不再需要 Item.getItemFromBlock）
 *   - 燃料 / 木棍：走物品标签（minecraft:coals / forge:rods/wooden），
 *     并回退匹配原版煤炭/木炭/木棍，兼容其他 mod
 *   - 触发判定区：手持栏（slot 0~8）+ 副手（slot 40，cfg 可开关，默认计入）；
 *     背包主区（slot 9~35）的火把数量完全不参与触发判定
 *   - 补充规则：副手有火把时优先补充副手（直至堆叠上限）；两侧均为 0 时不补充
 *   - 运行时开关：/torchautocraft 命令可临时启用/禁用（不写入配置）
 *
 * 仅逻辑端执行，排除创造模式（可配置冒险模式）。
 */
public class TorchAutoCraftHandler {

    // ========== 原版火把 Item（1.13+ 独立物品） ==========
    private static final Item ITEM_TORCH = Items.TORCH;
    private static final int TORCH_MAX_STACK = new ItemStack(ITEM_TORCH).getMaxStackSize();

    // ========== 槽位范围（1.16.5 Inventory 布局与 1.12.2 相同，共 41 格） ==========
    //   slot 0~8   手持栏（触发判定主区）
    //   slot 9~35  背包主区（材料来源与溢出区，火把数量不参与触发判定）
    //   slot 36~39 装甲槽（本 mod 绝不操作）、slot 40 副手
    private static final int HOTBAR_END = 9;
    private static final int MAIN_INVENTORY_END = 36;
    private static final int OFFHAND_SLOT = 40;

    // ========== 每玩家计时器 ==========
    private final Map<UUID, Integer> tickCounters = new HashMap<>();

    // ============================================================
    //                    主事件入口
    // ============================================================

    @SubscribeEvent
    public void onPlayerTick(TickEvent.PlayerTickEvent event) {
        // 仅处理 END 阶段，避免一 tick 触发两次
        if (event.phase != TickEvent.Phase.END) return;

        Player player = event.player;

        // 仅逻辑端（服务端 / 单人世界逻辑端）执行
        if (player == null || player.level.isClientSide) return;

        // 检查是否启用（配置 + /torchautocraft 运行时开关）
        if (!Config.cfgEnabled || !TorchAutoCraft.runtimeEnabled) return;

        // 检查游戏模式
        if (!isAllowedGameMode(player)) return;

        // 节流：每 N tick 检测一次（按玩家独立计时）
        int ticks = tickCounters.merge(player.getUUID(), 1, Integer::sum);
        if (ticks < Config.cfgCheckIntervalTicks) return;
        tickCounters.put(player.getUUID(), 0);

        // 执行检测与合成
        tryAutoCraftTorches(player);
    }

    /**
     * 判断玩家当前游戏模式是否允许自动合成。
     *
     * 1.16.5 中通过 Abilities 组合判断：
     *   - instabuild = true → 创造
     *   - mayBuild = false  → 冒险
     *   - 其余              → 生存
     */
    private boolean isAllowedGameMode(Player player) {
        boolean isCreative = player.abilities.instabuild;
        boolean allowEdit = player.abilities.mayBuild;

        if (isCreative) {
            return !Config.cfgSurvivalOnly;
        }
        if (!allowEdit) {
            return Config.cfgAdventureEnabled;
        }
        return true;
    }

    // ============================================================
    //                  核心：检测 + 合成
    // ============================================================

    private void tryAutoCraftTorches(Player player) {
        Inventory inv = player.inventory;

        // 1. 统计手持栏（slot 0~8）与副手（slot 40，可开关）中的火把数量。
        int hotbarCount = countTorchesInSlots(inv, 0, HOTBAR_END);
        int offhandCount = Config.cfgCountOffhand ? countTorchesInSlot(inv, OFFHAND_SLOT) : 0;
        int carriedTorchCount = hotbarCount + offhandCount;

        // 2. 判定区完全没有火把时不补充（尊重玩家主动清空）
        if (carriedTorchCount == 0) {
            if (Config.cfgDebugLog) {
                TorchAutoCraft.logger.info(
                        "[TorchAutoCraft] Player={}, hotbar={}, offhand={}: no torches at all, skip refill.",
                        player.getName().getString(), hotbarCount, offhandCount);
            }
            return;
        }

        if (Config.cfgDebugLog) {
            TorchAutoCraft.logger.info(
                    "[TorchAutoCraft] Player={}, hotbar={}, offhand={}, carried={}, threshold={}",
                    player.getName().getString(), hotbarCount, offhandCount,
                    carriedTorchCount, Config.cfgTorchThreshold);
        }

        // 3. 火把充足，无需合成
        if (carriedTorchCount >= Config.cfgTorchThreshold) return;

        // 4. 计算需要合成的数量（1 煤 + 1 木棍 = 4 火把）
        int needed = Config.cfgTorchThreshold - carriedTorchCount;
        int targetCraft = Math.min(needed, Config.cfgCraftAmount);
        int requiredPairs = (targetCraft + 3) / 4;

        if (Config.cfgDebugLog) {
            TorchAutoCraft.logger.info(
                    "[TorchAutoCraft] Need to craft: targetCraft={}, requiredCoalStickPairs={}",
                    targetCraft, requiredPairs);
        }

        // 5. 在背包中查找燃料与木棍并合成
        int craftedPairs = consumeMaterialsAndCraft(inv, requiredPairs);
        if (craftedPairs <= 0) {
            if (Config.cfgDebugLog) {
                TorchAutoCraft.logger.info("[TorchAutoCraft] No coal/stick found, cannot craft.");
            }
            return;
        }

        int torchesProduced = craftedPairs * 4;

        // 6. 分配合成出的火把：副手优先，再补手持栏
        distributeTorches(inv, torchesProduced, hotbarCount, offhandCount);

        // 7. 同步库存到客户端（否则客户端显示旧数据，物品会变"幽灵"）
        player.inventoryMenu.broadcastChanges();

        if (Config.cfgDebugLog) {
            TorchAutoCraft.logger.info("[TorchAutoCraft] Crafted {} pairs -> {} torches, distributed.",
                    craftedPairs, torchesProduced);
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
            if (!stack.isEmpty() && stack.getItem() == ITEM_TORCH) {
                total += stack.getCount();
            }
        }
        return total;
    }

    /** 统计单个槽位中的【原版火把】数量 */
    private int countTorchesInSlot(Inventory inv, int slot) {
        ItemStack stack = inv.getItem(slot);
        if (stack.isEmpty() || stack.getItem() != ITEM_TORCH) return 0;
        return stack.getCount();
    }

    /**
     * 在背包中通过物品标签匹配查找煤炭/木炭和木棍，
     * 逐组消耗（各 1 个），合成火把。
     *
     * @return 实际成功消耗的 (燃料+木棍) 组数
     */
    private int consumeMaterialsAndCraft(Inventory inv, int maxPairs) {
        List<Integer> coalSlots = new ArrayList<>();
        List<Integer> charcoalSlots = new ArrayList<>();
        List<Integer> stickSlots = new ArrayList<>();

        for (int i = 0; i < MAIN_INVENTORY_END; i++) {
            ItemStack stack = inv.getItem(i);
            if (stack.isEmpty()) continue;

            Item item = stack.getItem();

            // 木炭自 1.13 起是独立物品；minecraft:coals 标签包含煤炭+木炭及其他 mod 的煤
            boolean isCharcoal = item == Items.CHARCOAL;
            boolean matchesCoal = (item == Items.COAL) || (item.is(ItemTags.COALS) && !isCharcoal);

            if (matchesCoal || isCharcoal) {
                if (isCharcoal && Config.cfgPreferCharcoal) {
                    charcoalSlots.add(0, i); // 优先木炭时插到前面
                } else if (matchesCoal && !Config.cfgPreferCharcoal) {
                    coalSlots.add(0, i);     // 优先煤炭时插到前面
                } else if (isCharcoal) {
                    charcoalSlots.add(i);
                } else {
                    coalSlots.add(i);
                }
            }

            // 木棍：forge:rods/wooden 标签（含原版木棍）+ 原版回退
            if (item == Items.STICK || item.is(Tags.Items.RODS_WOODEN)) {
                stickSlots.add(i);
            }
        }

        // 合并燃料列表：根据配置决定木炭/煤炭的优先级
        List<Integer> fuelSlots = new ArrayList<>();
        if (Config.cfgPreferCharcoal) {
            fuelSlots.addAll(charcoalSlots);
            fuelSlots.addAll(coalSlots);
        } else {
            fuelSlots.addAll(coalSlots);
            fuelSlots.addAll(charcoalSlots);
        }

        if (Config.cfgDebugLog) {
            TorchAutoCraft.logger.info("[TorchAutoCraft] fuelSlots={}, stickSlots={}",
                    fuelSlots.size(), stickSlots.size());
        }

        // 逐组消耗
        int craftedPairs = 0;
        int fuelIdx = 0;
        int stickIdx = 0;

        while (craftedPairs < maxPairs
                && fuelIdx < fuelSlots.size()
                && stickIdx < stickSlots.size()) {

            int fuelSlot = fuelSlots.get(fuelIdx);
            int stickSlot = stickSlots.get(stickIdx);

            ItemStack fuelStack = inv.getItem(fuelSlot);
            ItemStack stickStack = inv.getItem(stickSlot);

            // 槽位已被消耗空，移动到下一个
            if (fuelStack.isEmpty()) { fuelIdx++; continue; }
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
     * 将合成出的火把分配到 副手 → 手持栏 → 背包主区 → 丢地。
     * 策略与 1.12.2 版一致：
     *   0) 副手有火把时优先补充副手至堆叠上限
     *   1) 堆叠到手持栏已有的火把格
     *   2) 填入手持栏空槽
     *   3) 放入背包主区（先堆叠后填空）
     *   4) 仍放不下 → 丢到玩家脚下
     */
    private void distributeTorches(Inventory inv, int torchesToAdd, int hotbarCount, int offhandCount) {
        int remaining = torchesToAdd;

        // ---- 第 0 步：副手优先 ----
        if (Config.cfgCountOffhand && offhandCount > 0) {
            int capacity = TORCH_MAX_STACK - offhandCount;
            int add = Math.min(remaining, Math.max(0, capacity));
            if (add > 0) {
                inv.getItem(OFFHAND_SLOT).grow(add);
                remaining -= add;
            }
        }

        // ---- 第 1 步：堆叠到手持栏已有的火把格 ----
        for (int i = 0; i < 9 && remaining > 0; i++) {
            ItemStack stack = inv.getItem(i);
            if (!stack.isEmpty() && stack.getItem() == ITEM_TORCH) {
                int canAdd = Math.min(remaining, stack.getMaxStackSize() - stack.getCount());
                if (canAdd > 0) {
                    stack.grow(canAdd);
                    remaining -= canAdd;
                }
            }
        }

        // ---- 第 2 步：填入手持栏空槽 ----
        for (int i = 0; i < 9 && remaining > 0; i++) {
            if (inv.getItem(i).isEmpty()) {
                int add = Math.min(remaining, TORCH_MAX_STACK);
                inv.setItem(i, new ItemStack(ITEM_TORCH, add));
                remaining -= add;
            }
        }

        // ---- 第 3 步：放入背包主区（先堆叠再填空）----
        for (int i = 9; i < MAIN_INVENTORY_END && remaining > 0; i++) {
            ItemStack stack = inv.getItem(i);
            if (!stack.isEmpty() && stack.getItem() == ITEM_TORCH) {
                int canAdd = Math.min(remaining, stack.getMaxStackSize() - stack.getCount());
                if (canAdd > 0) {
                    stack.grow(canAdd);
                    remaining -= canAdd;
                }
            }
        }
        for (int i = 9; i < MAIN_INVENTORY_END && remaining > 0; i++) {
            if (inv.getItem(i).isEmpty()) {
                int add = Math.min(remaining, TORCH_MAX_STACK);
                inv.setItem(i, new ItemStack(ITEM_TORCH, add));
                remaining -= add;
            }
        }

        // ---- 第 4 步：实在放不下，丢地上 ----
        while (remaining > 0) {
            int drop = Math.min(remaining, TORCH_MAX_STACK);
            inv.player.drop(new ItemStack(ITEM_TORCH, drop), false);
            remaining -= drop;
        }
    }
}
