package com.github.torchautocraft;

import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.InventoryPlayer;
import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;
import net.minecraftforge.oredict.OreDictionary;

import java.util.ArrayList;
import java.util.List;

/**
 * 核心逻辑：监听玩家 tick，检测手持栏（及可选副手/左手）【原版火把】数量，
 * 不足时通过 OreDictionary 矿词匹配消耗背包中的煤炭/木炭+木棍，
 * 合成【原版火把】并补充到手持栏 / 副手。
 *
 * 设计原则：
 *   - 火把检测 / 产出：固定使用 ITEM_TORCH（原版火把），不走 OreDictionary
 *   - 燃料 / 木棍：走 OreDictionary（"coal" / "charcoal" / "stick"），兼容其他 mod；
 *     矿词为空（纯 Forge 1.12.2 不注册这些矿词）时回退匹配原版煤炭/木炭/木棍
 *   - 触发判定区：手持栏（slot 0~8）+ 副手/左手（slot 40，cfg 可开关，默认计入）；
 *     背包主区（slot 9~35）的火把数量完全不参与触发判定
 *   - 补充规则：副手（左手）有火把时优先补充副手（整批合成火把直至堆叠上限，
 *     满了才轮到手持栏）；手持栏与副手都为空（数量均为 0）时不补充（尊重玩家
 *     主动清空）；只有一侧为 0 时另一侧仍正常补充
 *   - 运行时开关：/torchautocraft 命令可临时启用/禁用本 mod（不写入 cfg）
 *
 * 仅单人模式 / 服务端执行，排除创造模式（可配置冒险模式）。
 */
public class TorchAutoCraftHandler {

    // ========== OreDictionary 矿词常量（仅用于燃料和木棍） ==========
    private static final String ORE_COAL     = "coal";
    private static final String ORE_CHARCOAL = "charcoal";
    private static final String ORE_STICK    = "stick";

    // ========== 原版火把 Item ==========
    // 1.12.2 中火把是方块（Blocks.TORCH），没有 ITEM_TORCH 字段。
    // 通过 Item.getItemFromBlock 取得其 ItemBlock 用于合成/比对。
    private static final Item ITEM_TORCH = Item.getItemFromBlock(Blocks.TORCH);

    // ========== 槽位范围 ==========
    // InventoryPlayer.getSizeInventory() 返回 41：
    //   slot 0~8  手持栏（触发判定主区）
    //   slot 9~35 背包主区（仅作材料来源与合成火把溢出区，火把数量不参与触发判定）
    //   slot 36~39 装甲槽、slot 40 副手槽（本 mod 绝不操作装甲槽）
    //   slot 40   副手/左手（可配置计入触发判定，默认计入）
    private static final int HOTBAR_END = 9;
    private static final int MAIN_INVENTORY_END = 36;
    private static final int OFFHAND_SLOT = 40;

    // ========== OreDictionary ID 缓存 ==========
    private static int oreIdCoal;
    private static int oreIdCharcoal;
    private static int oreIdStick;

    // 初始化标志
    private static boolean oreDictInitialized = false;

    // ========== 每玩家计时器 ==========
    private int tickCounter = 0;

    /**
     * 在 FMLPostInitialization 阶段调用，确保 OreDictionary 已注册完毕
     */
    public static void initOreDictCache() {
        if (oreDictInitialized) return;

        oreIdCoal     = OreDictionary.getOreID(ORE_COAL);
        oreIdCharcoal = OreDictionary.getOreID(ORE_CHARCOAL);
        oreIdStick    = OreDictionary.getOreID(ORE_STICK);

        TorchAutoCraft.logger.info(
            "[TorchAutoCraft] OreDictionary initialized: coal={}, charcoal={}, stick={}",
            oreIdCoal, oreIdCharcoal, oreIdStick
        );

        // 打印注册的矿词物品（调试用）
        debugLogOreEntries(ORE_COAL);
        debugLogOreEntries(ORE_CHARCOAL);
        debugLogOreEntries(ORE_STICK);

        oreDictInitialized = true;
    }

    private static void debugLogOreEntries(String oreName) {
        List<ItemStack> entries = OreDictionary.getOres(oreName);
        TorchAutoCraft.logger.info("[TorchAutoCraft] Ore '{}' has {} entries:", oreName, entries.size());
        for (ItemStack stack : entries) {
            TorchAutoCraft.logger.info("  - {}", stack.toString());
        }
    }

    // ============================================================
    //                    主事件入口
    // ============================================================

    @SubscribeEvent
    public void onPlayerTick(TickEvent.PlayerTickEvent event) {
        // 仅处理 END 阶段，避免一 tick 触发两次
        if (event.phase != TickEvent.Phase.END) return;

        EntityPlayer player = event.player;

        // 服务端/单人世界逻辑端执行（不是客户端渲染端）
        if (player == null || player.world.isRemote) return;

        // 检查是否启用（cfg 配置 + /torchautocraft 运行时开关）
        if (!TorchAutoCraft.cfgEnabled || !TorchAutoCraft.runtimeEnabled) return;

        // 检查游戏模式
        if (!isAllowedGameMode(player)) return;

        // 节流：每 N tick 检测一次
        tickCounter++;
        if (tickCounter < TorchAutoCraft.cfgCheckIntervalTicks) return;
        tickCounter = 0;

        // 执行检测与合成
        tryAutoCraftTorches(player);
    }

    /**
     * 判断玩家当前游戏模式是否允许自动合成。
     *
     * 1.12.2 中可靠判断方式：通过 player 的 capability 字段组合判断。
     *   - isCreativeMode = true  → 创造
     *   - allowEdit = false      → 冒险
     *   - 其余                     → 生存
     */
    private boolean isAllowedGameMode(EntityPlayer player) {
        boolean isCreative = player.capabilities.isCreativeMode;
        boolean allowEdit  = player.capabilities.allowEdit;

        if (isCreative) {
            // 创造模式：survivalOnly=true 时排除
            return !TorchAutoCraft.cfgSurvivalOnly;
        }

        if (!allowEdit) {
            // 冒险模式（allowEdit=false 且非创造）
            return TorchAutoCraft.cfgAdventureEnabled;
        }

        // 生存模式：始终允许
        return true;
    }

    // ============================================================
    //                  核心：检测 + 合成
    // ============================================================

    private void tryAutoCraftTorches(EntityPlayer player) {
        InventoryPlayer inv = player.inventory;

        // 1. 分别统计手持栏（slot 0~8）与副手/左手（slot 40，cfg 可开关）中的火把数量。
        //    背包主区（slot 9~35）的火把数量不参与触发判定。
        int hotbarCount = countTorchesInSlots(inv, 0, HOTBAR_END);
        int offhandCount = TorchAutoCraft.cfgCountOffhand ? countTorchesInSlot(inv, OFFHAND_SLOT) : 0;
        int carriedTorchCount = hotbarCount + offhandCount;

        // 2. 判定区内完全没有火把（手持栏与副手均为 0）时不补充（尊重玩家主动清空）。
        //    只要任一区域还有火把就继续：副手空时补手持栏，手持栏空时补副手。
        if (carriedTorchCount == 0) {
            if (TorchAutoCraft.cfgDebugLog) {
                TorchAutoCraft.logger.info(
                    "[TorchAutoCraft] Player={}, hotbar={}, offhand={}: no torches at all, skip refill.",
                    player.getName(), hotbarCount, offhandCount
                );
            }
            return;
        }

        if (TorchAutoCraft.cfgDebugLog) {
            TorchAutoCraft.logger.info(
                "[TorchAutoCraft] Player={}, hotbar={}, offhand={}, carried={}, threshold={}",
                player.getName(), hotbarCount, offhandCount, carriedTorchCount, TorchAutoCraft.cfgTorchThreshold
            );
        }

        // 3. 火把充足，无需合成
        if (carriedTorchCount >= TorchAutoCraft.cfgTorchThreshold) return;

        // 4. 计算需要合成的火把数量
        int needed = TorchAutoCraft.cfgTorchThreshold - carriedTorchCount;
        int targetCraft = Math.min(needed, TorchAutoCraft.cfgCraftAmount);
        // 每 1 煤炭 + 1 木棍 = 4 火把，所需材料组数 = ceil(targetCraft / 4)
        int requiredPairs = (targetCraft + 3) / 4;

        if (TorchAutoCraft.cfgDebugLog) {
            TorchAutoCraft.logger.info(
                "[TorchAutoCraft] Need to craft: targetCraft={}, requiredCoalStickPairs={}",
                targetCraft, requiredPairs
            );
        }

        // 5. 通过 OreDictionary 在背包中查找燃料（煤炭/木炭）和木棍并合成
        int craftedPairs = consumeMaterialsAndCraft(inv, requiredPairs);
        if (craftedPairs <= 0) {
            if (TorchAutoCraft.cfgDebugLog) {
                TorchAutoCraft.logger.info("[TorchAutoCraft] No coal/stick found, cannot craft.");
            }
            return;
        }

        int torchesProduced = craftedPairs * 4;

        // 6. 分配合成出的火把：副手（左手）低于阈值时优先补充副手，再补手持栏
        distributeTorchesToHotbar(inv, torchesProduced, hotbarCount, offhandCount);

        // 7. 同步库存到客户端（关键！否则客户端显示旧数据，物品会变"幽灵"）
        player.inventoryContainer.detectAndSendChanges();

        if (TorchAutoCraft.cfgDebugLog) {
            TorchAutoCraft.logger.info(
                "[TorchAutoCraft] Crafted {} pairs -> {} torches, distributed.",
                craftedPairs, torchesProduced
            );
        }
    }

    // ============================================================
    //                    库存扫描与修改
    // ============================================================

    /**
     * 统计触发判定区中的【原版火把】数量：
     *   手持栏（slot 0~8）+ 副手/左手（slot 40，cfg.countOffhand 可开关，默认计入）。
     * 背包主区（slot 9~35）的火把数量不参与判定。
     * 仅匹配 ITEM_TORCH，不通过 OreDictionary（避免把其他 mod 的火把也算进来）。
     */
    private int countCarriedTorches(InventoryPlayer inv) {
        int total = countTorchesInSlots(inv, 0, HOTBAR_END);
        if (TorchAutoCraft.cfgCountOffhand) {
            total += countTorchesInSlot(inv, OFFHAND_SLOT);
        }
        return total;
    }

    /** 统计 [start, end) 槽位范围内【原版火把】的数量 */
    private int countTorchesInSlots(InventoryPlayer inv, int start, int end) {
        int total = 0;
        for (int i = start; i < end; i++) {
            ItemStack stack = inv.getStackInSlot(i);
            if (!stack.isEmpty() && stack.getItem() == ITEM_TORCH) {
                total += stack.getCount();
            }
        }
        return total;
    }

    /** 统计单个槽位中的【原版火把】数量 */
    private int countTorchesInSlot(InventoryPlayer inv, int slot) {
        ItemStack stack = inv.getStackInSlot(slot);
        if (stack.isEmpty() || stack.getItem() != ITEM_TORCH) return 0;
        return stack.getCount();
    }

    /**
     * 在背包中通过 OreDictionary 矿词匹配查找煤炭/木炭和木棍，
     * 逐组消耗（各 1 个），合成火把。
     *
     * @return 实际成功消耗的 (燃料+木棍) 组数
     */
    private int consumeMaterialsAndCraft(InventoryPlayer inv, int maxPairs) {
        // 遍历背包所有槽位，分类收集
        List<Integer> coalSlots     = new ArrayList<>();  // "coal" 矿词（主要是煤炭）
        List<Integer> charcoalSlots = new ArrayList<>();  // "charcoal" 矿词（木炭）
        List<Integer> stickSlots    = new ArrayList<>();

        for (int i = 0; i < MAIN_INVENTORY_END; i++) {
            ItemStack stack = inv.getStackInSlot(i);
            if (stack.isEmpty()) continue;

            boolean matchesCoal     = isOreMatch(stack, oreIdCoal)     || matchesVanilla(stack, Items.COAL, 0);
            boolean matchesCharcoal = isOreMatch(stack, oreIdCharcoal) || matchesVanilla(stack, Items.COAL, 1);

            if (matchesCoal || matchesCharcoal) {
                // 一个物品可能同时匹配多个矿词，优先按"主要"矿词分类
                // 木炭的 Item 也是 Items.COAL，damage=1，通常注册到 "charcoal"
                // 煤炭 damage=0，通常注册到 "coal"
                if (matchesCharcoal && TorchAutoCraft.cfgPreferCharcoal) {
                    charcoalSlots.add(0, i); // 优先木炭时插到前面
                } else if (matchesCoal && !TorchAutoCraft.cfgPreferCharcoal) {
                    coalSlots.add(0, i);     // 优先煤炭时插到前面
                } else if (matchesCharcoal) {
                    charcoalSlots.add(i);     // 非优先，追加到末尾
                } else if (matchesCoal) {
                    coalSlots.add(i);
                }
            }

            if (isOreMatch(stack, oreIdStick) || matchesVanilla(stack, Items.STICK, 0)) {
                stickSlots.add(i);
            }
        }

        // 合并燃料列表：根据配置决定木炭/煤炭的优先级
        List<Integer> fuelSlots = new ArrayList<>();
        if (TorchAutoCraft.cfgPreferCharcoal) {
            fuelSlots.addAll(charcoalSlots);
            fuelSlots.addAll(coalSlots);
        } else {
            fuelSlots.addAll(coalSlots);
            fuelSlots.addAll(charcoalSlots);
        }

        if (TorchAutoCraft.cfgDebugLog) {
            TorchAutoCraft.logger.info(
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

            ItemStack fuelStack  = inv.getStackInSlot(fuelSlot);
            ItemStack stickStack = inv.getStackInSlot(stickSlot);

            // 槽位已被消耗空，移动到下一个
            if (fuelStack.isEmpty()) { fuelIdx++; continue; }
            if (stickStack.isEmpty()) { stickIdx++; continue; }

            // 各消耗 1 个
            fuelStack.shrink(1);
            stickStack.shrink(1);

            // 数量为 0 时显式清空槽位并递增索引
            if (fuelStack.isEmpty()) {
                inv.setInventorySlotContents(fuelSlot, ItemStack.EMPTY);
                fuelIdx++;
            }
            if (stickStack.isEmpty()) {
                inv.setInventorySlotContents(stickSlot, ItemStack.EMPTY);
                stickIdx++;
            }

            craftedPairs++;
        }

        return craftedPairs;
    }

    /**
     * 将合成出的火把分配到 副手 → 手持栏 → 背包主区 → 丢地。
     * 策略：
     *   0) 副手（左手）有火把时优先补充副手至堆叠上限（整批优先进副手）
     *   1) 堆叠到手持栏已有的火把格
     *   2) 填入手持栏空槽
     *   3) 手持栏满了 → 放入背包主区（slot 9~35）
     *   4) 仍放不下 → 丢到玩家脚下
     */
    private void distributeTorchesToHotbar(InventoryPlayer inv, int torchesToAdd, int hotbarCount, int offhandCount) {
        int remaining = torchesToAdd;

        // ---- 第 0 步：副手（左手）有火把时优先补充副手（直至堆叠上限 64）----
        // 整批合成火把全部优先进副手，只有副手堆叠满了才轮到手持栏/背包，
        // 避免"副手只补 1 个、多出的 3 个塞进手持栏"的怪行为。
        if (TorchAutoCraft.cfgCountOffhand && offhandCount > 0) {
            int capacity = ITEM_TORCH.getItemStackLimit() - offhandCount;
            int add = Math.min(remaining, Math.max(0, capacity));
            if (add > 0) {
                inv.getStackInSlot(OFFHAND_SLOT).grow(add);
                remaining -= add;
            }
        }

        // ---- 第 1 步：堆叠到手持栏已有的【原版】火把格 ----
        for (int i = 0; i < 9 && remaining > 0; i++) {
            ItemStack stack = inv.getStackInSlot(i);
            if (!stack.isEmpty() && stack.getItem() == ITEM_TORCH) {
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
            ItemStack stack = inv.getStackInSlot(i);
            if (stack.isEmpty()) {
                int add = Math.min(remaining, ITEM_TORCH.getItemStackLimit());
                inv.setInventorySlotContents(i, new ItemStack(ITEM_TORCH, add));
                remaining -= add;
            }
        }

        // ---- 第 3 步：放入背包主区（slot 9~35），先堆叠【原版】火把再填空 ----
        for (int i = 9; i < MAIN_INVENTORY_END && remaining > 0; i++) {
            ItemStack stack = inv.getStackInSlot(i);
            if (!stack.isEmpty() && stack.getItem() == ITEM_TORCH) {
                int maxStack = stack.getMaxStackSize();
                int canAdd = Math.min(remaining, maxStack - stack.getCount());
                if (canAdd > 0) {
                    stack.grow(canAdd);
                    remaining -= canAdd;
                }
            }
        }
        for (int i = 9; i < MAIN_INVENTORY_END && remaining > 0; i++) {
            ItemStack stack = inv.getStackInSlot(i);
            if (stack.isEmpty()) {
                int add = Math.min(remaining, ITEM_TORCH.getItemStackLimit());
                inv.setInventorySlotContents(i, new ItemStack(ITEM_TORCH, add));
                remaining -= add;
            }
        }

        // ---- 第 4 步：实在放不下，丢地上 ----
        while (remaining > 0) {
            int drop = Math.min(remaining, ITEM_TORCH.getItemStackLimit());
            inv.player.dropItem(new ItemStack(ITEM_TORCH, drop), false);
            remaining -= drop;
        }
    }

    // ============================================================
    //                    OreDictionary 工具方法
    // ============================================================

    /**
     * 判断一个 ItemStack 是否匹配指定的 OreDictionary ID。
     * 使用 int ID 比对，避免字符串分配，性能更优。
     */
    private boolean isOreMatch(ItemStack stack, int targetOreId) {
        if (stack.isEmpty() || targetOreId < 0) return false;
        int[] oreIds = OreDictionary.getOreIDs(stack);
        for (int id : oreIds) {
            if (id == targetOreId) return true;
        }
        return false;
    }

    /**
     * 原版回退匹配：当某矿词为空（纯 Forge 1.12.2 不注册 "coal"/"charcoal"/"stick"）时，
     * 直接按物品 + 元数据匹配原版煤炭/木炭/木棍，保证无其他 mod 时也能正常合成。
     */
    private boolean matchesVanilla(ItemStack stack, Item item, int meta) {
        return !stack.isEmpty() && stack.getItem() == item && stack.getMetadata() == meta;
    }
}
