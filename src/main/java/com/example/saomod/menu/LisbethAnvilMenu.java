package com.example.saomod.menu;

import com.example.saomod.ModBlocks;
import com.example.saomod.ModItems;
import com.example.saomod.ModMenus;
import com.example.saomod.item.HammerItem;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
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
 * top row = left material + right material = result, below it a
 * dedicated hammer slot. The hammer is put in the slot to work
 * (fix127's "carry it in the inventory" is replaced) and loses
 * 1 durability per processing (user follow-up: 加工でハンマー耐久
 * 削れる); it is not consumed unless it breaks.
 *
 * <p>Processing recipes are the former AnvilUpdateEvent set from
 * ModEvents, moved here; the vanilla anvil UI (rename/repair) is
 * no longer opened by this block. Result is a preview: taking it
 * consumes 1 of each material and damages the hammer, server-side
 * only, then the preview recomputes for the next craft.
 */
public class LisbethAnvilMenu extends AbstractContainerMenu {

    /** Slot layout, shared with LisbethAnvilScreen. */
    // fix135: 340x224 background-image layout (LisbethUi), craft
    // slots lower left, player inventory lower right.
    public static final int LEFT_X = 20;
    public static final int RIGHT_X = 62;
    public static final int RESULT_X = 116;
    public static final int TOP_Y = 96;
    public static final int HAMMER_X = 20;
    public static final int HAMMER_Y = 128;
    public static final int INV_X = 168;
    public static final int INV_Y = 138;

    public static final int SLOT_LEFT = 0;
    public static final int SLOT_RIGHT = 1;
    public static final int SLOT_HAMMER = 2;
    public static final int SLOT_RESULT = 3;
    private static final int INV_START = 4;

    private record Processing(Item a, Item b, Item result) {}

    private static List<Processing> recipes() {
        return List.of(
                new Processing(ModItems.GIGAS_CEDAR_LOG.get(), Items.DARK_OAK_LOG,
                        ModItems.GIGAS_CEDAR_INGOT.get()),
                new Processing(ModItems.LARGE_MIRROR.get(), Items.DIAMOND,
                        ModItems.LARGE_MIRROR_INGOT.get()),
                new Processing(Items.IRON_INGOT, ModItems.BLACK_LILY.get(),
                        ModItems.BLACK_IRON_INGOT.get()),
                new Processing(ModItems.FRAGRANT_OLIVE_LOG.get(), Items.GOLD_INGOT,
                        ModItems.FRAGRANT_OLIVE_SWORD.get()),
                new Processing(ModItems.LAMBENT_LIGHT.get(), ModItems.SA_CORE.get(),
                        ModItems.RADIANT_LIGHT.get()),
                new Processing(ModItems.HECATE_II.get(), ModItems.SA_CORE.get(),
                        ModItems.ANNIHILATE_RAY.get()),
                new Processing(ModItems.SWEEP_SABER.get(), ModItems.SA_CORE.get(),
                        ModItems.VERDURAS_ANIMA.get()));
    }

    /** Recipe result for the two materials (order does not matter). */
    public static Optional<ItemStack> recipeResult(ItemStack left, ItemStack right) {
        if (left.isEmpty() || right.isEmpty()) {
            return Optional.empty();
        }
        for (Processing recipe : recipes()) {
            if ((left.is(recipe.a()) && right.is(recipe.b()))
                    || (left.is(recipe.b()) && right.is(recipe.a()))) {
                return Optional.of(new ItemStack(recipe.result()));
            }
        }
        return Optional.empty();
    }

    private final SimpleContainer inputs = new SimpleContainer(3);
    private final SimpleContainer result = new SimpleContainer(1);
    private final ContainerLevelAccess access;

    /** Client constructor (menu type factory, pos sent by server). */
    public LisbethAnvilMenu(int windowId, Inventory inventory, FriendlyByteBuf data) {
        this(windowId, inventory,
                ContainerLevelAccess.create(inventory.player.level(),
                        data.readBlockPos()));
    }

    /** Server constructor. */
    public LisbethAnvilMenu(int windowId, Inventory inventory,
                            ContainerLevelAccess access) {
        super(ModMenus.LISBETH_ANVIL.get(), windowId);
        this.access = access;
        inputs.addListener(c -> updateResult());
        addSlot(new Slot(inputs, 0, LEFT_X, TOP_Y));
        addSlot(new Slot(inputs, 1, RIGHT_X, TOP_Y));
        addSlot(new Slot(inputs, 2, HAMMER_X, HAMMER_Y) {
            @Override
            public boolean mayPlace(ItemStack stack) {
                return stack.getItem() instanceof HammerItem;
            }

            @Override
            public int getMaxStackSize() {
                return 1;
            }

            @Override
            public int getMaxStackSize(ItemStack stack) {
                return 1;
            }
        });
        addSlot(new Slot(result, 0, RESULT_X, TOP_Y) {
            @Override
            public boolean mayPlace(ItemStack stack) {
                return false;
            }

            @Override
            public void onTake(Player player, ItemStack stack) {
                super.onTake(player, stack);
                onResultTaken(player);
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
    }

    private void updateResult() {
        ItemStack preview = ItemStack.EMPTY;
        if (inputs.getItem(2).getItem() instanceof HammerItem) {
            preview = recipeResult(inputs.getItem(0), inputs.getItem(1))
                    .orElse(ItemStack.EMPTY);
        }
        if (!ItemStack.matches(result.getItem(0), preview)) {
            result.setItem(0, preview);
        }
    }

    /** Materials match a recipe but no hammer is in the slot. */
    public boolean needsHammer() {
        return !(inputs.getItem(2).getItem() instanceof HammerItem)
                && recipeResult(inputs.getItem(0), inputs.getItem(1)).isPresent();
    }

    public boolean hasRecipe() {
        return recipeResult(inputs.getItem(0), inputs.getItem(1)).isPresent();
    }

    /**
     * Taking the result: consume 1 of each material and wear the
     * hammer by 1 durability (breaks normally). Server only --
     * the client prediction is corrected by slot sync. Creative
     * keeps the hammer unworn, like the other creative exemptions.
     */
    private void onResultTaken(Player player) {
        if (player.level().isClientSide) {
            return;
        }
        inputs.getItem(0).shrink(1);
        inputs.getItem(1).shrink(1);
        ItemStack hammer = inputs.getItem(2);
        if (!player.isCreative() && hammer.getItem() instanceof HammerItem
                && !(player instanceof net.minecraft.server.level
                        .ServerPlayer serverPlayer
                        && com.example.saomod.ability.SkillTree
                                .normalSkillRank(serverPlayer,
                                        com.example.saomod.ability
                                                .SkillTree.NormalSkill
                                                .SMITHING) > 0
                        && player.getRandom().nextFloat()
                                < com.example.saomod.ability.SkillTree
                                        .normalSkillRank(serverPlayer,
                                                com.example.saomod
                                                        .ability.SkillTree
                                                        .NormalSkill
                                                        .SMITHING)
                                        * 0.08F)) {
            // fix201: 通常スキル《鍛冶》で減らないことがある。
            hammer.hurtAndBreak(1, player, p -> {});
            if (hammer.isEmpty()) {
                inputs.setItem(2, ItemStack.EMPTY);
            }
        }
        inputs.setChanged(); // fires updateResult for the next craft
        access.execute((level, pos) -> level.playSound(null, pos,
                SoundEvents.ANVIL_USE, SoundSource.BLOCKS, 0.7F, 1.1F));
    }

    @Override
    public void removed(Player player) {
        super.removed(player);
        // Materials + hammer go back to the player (or drop); the
        // result preview is discarded, it was never a real item.
        clearContainer(player, inputs);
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
            if (!moveItemStackTo(stack, INV_START, slots.size(), true)) {
                return ItemStack.EMPTY;
            }
            slot.onQuickCraft(stack, copy);
        } else if (index < INV_START) {
            if (!moveItemStackTo(stack, INV_START, slots.size(), false)) {
                return ItemStack.EMPTY;
            }
        } else if (stack.getItem() instanceof HammerItem
                && !slots.get(SLOT_HAMMER).hasItem()) {
            if (!moveItemStackTo(stack, SLOT_HAMMER, SLOT_HAMMER + 1, false)) {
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
        if (index == SLOT_RESULT) {
            slot.onTake(player, copy);
        }
        return copy;
    }
}
