package com.example.saomod.menu;

import com.example.saomod.ModBlocks;
import com.example.saomod.ModItems;
import com.example.saomod.ModMenus;
import com.example.saomod.ability.SkillTree;
import com.example.saomod.block.LisbethAnvilBlockEntity;
import com.example.saomod.item.HammerItem;
import java.util.List;
import java.util.Optional;
import java.util.OptionalInt;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/**
 * fix131 リズベットの金床専用UI (user sketch image-dad4c2e2):
 * top row = left item + right material = result.
 *
 * <p>fix342 forging presentation: the two material slots are
 * the anvil block entity's own slots, so what is put here stays
 * on the anvil and is drawn on top of it in the world (closing
 * the UI no longer hands the items back; sneak + right-click
 * the anvil to take them back). The hammer slot is gone: the
 * result slot is a preview only, and the craft itself is done
 * in the world -- right-click the anvil with a hammer in hand,
 * 3 strikes of the forging motion, then the result pops out
 * (LisbethAnvilBlockEntity). While forging, the material slots
 * are locked.
 */
public class LisbethAnvilMenu extends AbstractContainerMenu {

    /** Slot layout, shared with LisbethAnvilScreen. */
    // fix135: 340x224 background-image layout (LisbethUi), craft
    // slots lower left, player inventory lower right.
    public static final int LEFT_X = 20;
    public static final int RIGHT_X = 62;
    public static final int RESULT_X = 116;
    public static final int TOP_Y = 96;
    public static final int INV_X = 168;
    public static final int INV_Y = 138;

    public static final int SLOT_LEFT = 0;
    public static final int SLOT_RIGHT = 1;
    public static final int SLOT_RESULT = 2;
    private static final int INV_START = 3;

    /**
     * fix372→fix377: requiredStage = 制作系の段階（1=かけだし〜
     * 5=マスタースミス）。素材グレードで加工可否を分ける:
     * かけだし=木、いっぱし=石、うできき=鉄・金、
     * たつじん=ダイヤ・ネザライト、マスタースミス=すべて。
     * 各加工は素材のうち最高グレードの段階が必要
     * （ギガスシダー=原木で木=1、黒鉄=鉄=3、金木犀=金=3、
     * 大鏡=ダイヤ=4、SAコア神器化3種=グレード外=5）。
     * マスタースミスはすべて使用可能（canForgeの明示バイパス）。
     */
    private record Processing(Item a, Item b, Item result,
                              int requiredStage) {}

    private static List<Processing> recipes() {
        return List.of(
                new Processing(ModItems.GIGAS_CEDAR_LOG.get(), Items.DARK_OAK_LOG,
                        ModItems.GIGAS_CEDAR_INGOT.get(), 1),
                new Processing(ModItems.LARGE_MIRROR.get(), Items.DIAMOND,
                        ModItems.LARGE_MIRROR_INGOT.get(), 4),
                new Processing(Items.IRON_INGOT, ModItems.BLACK_LILY.get(),
                        ModItems.BLACK_IRON_INGOT.get(), 3),
                new Processing(ModItems.FRAGRANT_OLIVE_LOG.get(), Items.GOLD_INGOT,
                        ModItems.FRAGRANT_OLIVE_SWORD.get(), 3),
                new Processing(ModItems.LAMBENT_LIGHT.get(), ModItems.SA_CORE.get(),
                        ModItems.RADIANT_LIGHT.get(), 5),
                new Processing(ModItems.HECATE_II.get(), ModItems.SA_CORE.get(),
                        ModItems.ANNIHILATE_RAY.get(), 5),
                new Processing(ModItems.SWEEP_SABER.get(), ModItems.SA_CORE.get(),
                        ModItems.VERDURAS_ANIMA.get(), 5));
    }

    private static Optional<Processing> recipeFor(ItemStack left,
                                                  ItemStack right) {
        if (left.isEmpty() || right.isEmpty()) {
            return Optional.empty();
        }
        for (Processing recipe : recipes()) {
            if ((left.is(recipe.a()) && right.is(recipe.b()))
                    || (left.is(recipe.b()) && right.is(recipe.a()))) {
                return Optional.of(recipe);
            }
        }
        return Optional.empty();
    }

    /** Recipe result for the two materials (order does not matter). */
    public static Optional<ItemStack> recipeResult(ItemStack left, ItemStack right) {
        return recipeFor(left, right)
                .map(recipe -> new ItemStack(recipe.result()));
    }

    /** fix372: この組み合わせに必要な制作段階（レシピ無しは空）。 */
    public static OptionalInt requiredStage(ItemStack left,
                                            ItemStack right) {
        Optional<Processing> recipe = recipeFor(left, right);
        return recipe.isPresent()
                ? OptionalInt.of(recipe.get().requiredStage())
                : OptionalInt.empty();
    }

    /**
     * fix372→fix377: このプレイヤーがこの組み合わせを加工
     * できるか。素材グレードに対応する制作段階以上なら可
     * （木=かけだし／石=いっぱし／鉄・金=うできき／
     * ダイヤ・ネザライト=たつじん）。マスタースミスはすべて
     * 使用可能。クリエイティブはテスト用に免除。
     */
    public static boolean canForge(Player player, ItemStack left,
                                   ItemStack right) {
        OptionalInt required = requiredStage(left, right);
        if (required.isEmpty()) {
            return false;
        }
        return player.isCreative()
                || SkillTree.isMasterSmith(player)
                || SkillTree.craftStage(player) >= required.getAsInt();
    }

    private final LisbethAnvilBlockEntity anvil;
    private final Player player;
    private final SimpleContainer result = new SimpleContainer(1);
    private final ContainerLevelAccess access;

    /** Client constructor (menu type factory, pos sent by server). */
    public LisbethAnvilMenu(int windowId, Inventory inventory, FriendlyByteBuf data) {
        this(windowId, inventory, clientAnvil(inventory, data.readBlockPos()));
    }

    private static LisbethAnvilBlockEntity clientAnvil(Inventory inventory,
                                                       BlockPos pos) {
        if (inventory.player.level().getBlockEntity(pos)
                instanceof LisbethAnvilBlockEntity be) {
            return be;
        }
        // Block entity not loaded on the client yet: a detached
        // stand-in, filled by slot sync.
        return new LisbethAnvilBlockEntity(pos,
                ModBlocks.LISBETH_ANVIL.get().defaultBlockState());
    }

    /** Server constructor (the anvil's own slots). */
    public LisbethAnvilMenu(int windowId, Inventory inventory,
                            LisbethAnvilBlockEntity anvil) {
        super(ModMenus.LISBETH_ANVIL.get(), windowId);
        this.anvil = anvil;
        this.player = inventory.player;
        this.access = anvil.getLevel() == null
                ? ContainerLevelAccess.NULL
                : ContainerLevelAccess.create(
                        anvil.getLevel(), anvil.getBlockPos());
        checkContainerSize(anvil, 2);
        anvil.startOpen(inventory.player);
        addSlot(materialSlot(LisbethAnvilBlockEntity.SLOT_LEFT, LEFT_X));
        addSlot(materialSlot(LisbethAnvilBlockEntity.SLOT_RIGHT, RIGHT_X));
        addSlot(new Slot(result, 0, RESULT_X, TOP_Y) {
            @Override
            public boolean mayPlace(ItemStack stack) {
                return false;
            }

            @Override
            public boolean mayPickup(Player player) {
                // Preview only (fix342): the real craft is the
                // hammer right-click forging motion in the world.
                return false;
            }
        });
        for (int row = 0; row < 3; row++) {
            for (int col = 0; col < 9; col++) {
                addSlot(new Slot(inventory, col + row * 9 + 9,
                        INV_X + col * 18, INV_Y + row * 18));
            }
        }
        for (int col = 0; col < 9; col++) {
            addSlot(new Slot(inventory, col,
                    INV_X + col * 18, INV_Y + 58));
        }
        updateResult();
    }

    private Slot materialSlot(int index, int x) {
        return new Slot(anvil, index, x, TOP_Y) {
            @Override
            public boolean mayPlace(ItemStack stack) {
                // The hammer is held and swung, never placed.
                return !anvil.isForging()
                        && !(stack.getItem() instanceof HammerItem);
            }

            @Override
            public boolean mayPickup(Player player) {
                return !anvil.isForging();
            }

            @Override
            public void setChanged() {
                super.setChanged();
                updateResult();
            }
        };
    }

    private void updateResult() {
        ItemStack preview = recipeResult(
                anvil.getItem(LisbethAnvilBlockEntity.SLOT_LEFT),
                anvil.getItem(LisbethAnvilBlockEntity.SLOT_RIGHT))
                .orElse(ItemStack.EMPTY);
        if (!ItemStack.matches(result.getItem(0), preview)) {
            result.setItem(0, preview);
        }
    }

    public boolean hasRecipe() {
        return anvil.hasRecipe();
    }

    /** fix372: 開いているプレイヤーが今の組み合わせを加工できるか。 */
    public boolean canForge() {
        return canForge(player,
                anvil.getItem(LisbethAnvilBlockEntity.SLOT_LEFT),
                anvil.getItem(LisbethAnvilBlockEntity.SLOT_RIGHT));
    }

    /** fix372: 必要段階の表示名（レシピ無しは空文字）。 */
    public String requiredStageName() {
        OptionalInt required = requiredStage(
                anvil.getItem(LisbethAnvilBlockEntity.SLOT_LEFT),
                anvil.getItem(LisbethAnvilBlockEntity.SLOT_RIGHT));
        return required.isPresent()
                ? SkillTree.craftStageName(required.getAsInt()) : "";
    }

    /** fix372: 開いているプレイヤーの制作段階の表示名。 */
    public String currentStageName() {
        return player.isCreative() ? "クリエイティブ"
                : SkillTree.craftStageName(SkillTree.craftStage(player));
    }

    public boolean isForging() {
        return anvil.isForging() || anvil.forgeStage() > 0;
    }

    @Override
    public void removed(Player player) {
        super.removed(player);
        // fix342: the item + material stay on the anvil (drawn on
        // top of it); sneak + right-click takes them back. The
        // result preview is discarded, it was never a real item.
        anvil.stopOpen(player);
    }

    @Override
    public boolean stillValid(Player player) {
        return access.evaluate((level, pos) ->
                level.getBlockState(pos).is(ModBlocks.LISBETH_ANVIL.get())
                        && player.distanceToSqr(pos.getX() + 0.5,
                                pos.getY() + 0.5, pos.getZ() + 0.5) <= 64.0,
                true);
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        Slot slot = slots.get(index);
        if (!slot.hasItem()) {
            return ItemStack.EMPTY;
        }
        ItemStack stack = slot.getItem();
        ItemStack copy = stack.copy();
        if (index == SLOT_RESULT) {
            // Preview only, never taken (fix342).
            return ItemStack.EMPTY;
        } else if (index < INV_START) {
            if (!moveItemStackTo(stack, INV_START, slots.size(), false)) {
                return ItemStack.EMPTY;
            }
        } else if (!moveItemStackTo(stack, SLOT_LEFT, SLOT_RIGHT + 1, false)) {
            return ItemStack.EMPTY;
        }
        if (stack.isEmpty()) {
            slot.setByPlayer(ItemStack.EMPTY);
        } else {
            slot.setChanged();
        }
        return copy;
    }
}
