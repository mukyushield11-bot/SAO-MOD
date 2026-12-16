package com.example.saomod.menu;

import com.example.saomod.ModBlocks;
import com.example.saomod.ModItems;
import com.example.saomod.ModMenus;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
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
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;

/**
 * fix133 リズベットの炉: put an item in, melt it down, get its
 * materials back.
 *
 * <p>Yields are derived from the item's crafting recipe (the
 * ingredients come back), so every weapon/gun with a recipe melts
 * into its materials with no per-item table. Items with no crafting
 * recipe (anvil-processed 神器, base weapons) use the override
 * table below, mirroring the Lisbeth anvil processing recipes.
 *
 * <p>Salvage rate = remaining durability fraction (an unused item
 * returns everything, a half-worn one about half), floored, but at
 * least 1 piece of the main material always comes back. Enchants
 * and NBT (e.g. メイトチョッパー growth) are lost. One coal or
 * charcoal is burned per melt action; creative needs no fuel.
 *
 * <p>Melting is a menu button (server-side): button 0 melts 1 item,
 * button 1 melts the whole input stack. Outputs are real items in
 * the output slots; overflow goes to the player's inventory (or
 * drops). Closing the UI returns input, fuel and outputs.
 */
public class LisbethFurnaceMenu extends AbstractContainerMenu {

    /** Slot layout, shared with LisbethFurnaceScreen. */
    // fix135: 340x224 background-image layout (LisbethUi), craft
    // slots lower left, player inventory lower right.
    public static final int INPUT_X = 20;
    public static final int INPUT_Y = 96;
    public static final int FUEL_X = 20;
    public static final int FUEL_Y = 128;
    public static final int OUTPUT_X = 94;
    public static final int OUTPUT_Y = 96;
    public static final int INV_X = 168;
    public static final int INV_Y = 138;

    public static final int SLOT_INPUT = 0;
    public static final int SLOT_FUEL = 1;
    public static final int SLOT_OUTPUT_START = 2;
    public static final int OUTPUT_COUNT = 6;
    private static final int INV_START = SLOT_OUTPUT_START + OUTPUT_COUNT;

    public static final int BUTTON_MELT_ONE = 0;
    public static final int BUTTON_MELT_ALL = 1;

    private final SimpleContainer inputs = new SimpleContainer(2);
    private final SimpleContainer outputs = new SimpleContainer(OUTPUT_COUNT);
    private final ContainerLevelAccess access;
    private final Level level;
    // fix489: リズベット variant (pink-line UI) or not.
    private final boolean lisbethVariant;

    /** Client constructor (menu type factory, pos sent by server). */
    public LisbethFurnaceMenu(int windowId, Inventory inventory,
                              FriendlyByteBuf data) {
        this(windowId, inventory, data.readBlockPos());
    }

    private LisbethFurnaceMenu(int windowId, Inventory inventory,
                               BlockPos pos) {
        this(windowId, inventory,
                ContainerLevelAccess.create(inventory.player.level(),
                        pos),
                inventory.player.level().getBlockState(pos).getBlock()
                        instanceof com.example.saomod.block
                                .LisbethFurnaceBlock b
                        && b.isLisbethVariant());
    }

    /** Server constructor. */
    public LisbethFurnaceMenu(int windowId, Inventory inventory,
                              ContainerLevelAccess access,
                              boolean lisbethVariant) {
        super(ModMenus.LISBETH_FURNACE.get(), windowId);
        this.access = access;
        this.level = inventory.player.level();
        this.lisbethVariant = lisbethVariant;
        addSlot(new Slot(inputs, 0, INPUT_X, INPUT_Y));
        addSlot(new Slot(inputs, 1, FUEL_X, FUEL_Y) {
            @Override
            public boolean mayPlace(ItemStack stack) {
                return isFuel(stack);
            }
        });
        for (int i = 0; i < OUTPUT_COUNT; i++) {
            addSlot(new Slot(outputs, i,
                    OUTPUT_X + (i % 3) * 18, OUTPUT_Y + (i / 3) * 18) {
                @Override
                public boolean mayPlace(ItemStack stack) {
                    return false;
                }
            });
        }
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

    /** fix489: true for リズベットの炉 (pink-line UI). */
    public boolean isLisbethVariant() {
        return lisbethVariant;
    }

    public static boolean isFuel(ItemStack stack) {
        return stack.is(Items.COAL) || stack.is(Items.CHARCOAL);
    }

    public ItemStack inputStack() {
        return inputs.getItem(0);
    }

    public boolean hasFuel(Player player) {
        return player.isCreative() || isFuel(inputs.getItem(1));
    }

    /** Materials one melt of {@code count} input items returns. */
    public List<ItemStack> yields(int count) {
        return meltYields(level, inputs.getItem(0), count);
    }

    public boolean canMelt(Player player) {
        return !inputs.getItem(0).isEmpty() && hasFuel(player)
                && !yields(1).isEmpty();
    }

    @Override
    public boolean clickMenuButton(Player player, int id) {
        if (id != BUTTON_MELT_ONE && id != BUTTON_MELT_ALL) {
            return false;
        }
        if (player.level().isClientSide) {
            return true;
        }
        ItemStack input = inputs.getItem(0);
        if (input.isEmpty() || !hasFuel(player)) {
            return false;
        }
        int count = id == BUTTON_MELT_ALL ? input.getCount() : 1;
        List<ItemStack> result = meltYields(level, input, count);
        if (result.isEmpty()) {
            return false;
        }
        input.shrink(count);
        if (input.isEmpty()) {
            inputs.setItem(0, ItemStack.EMPTY);
        }
        if (!player.isCreative()) {
            inputs.getItem(1).shrink(1);
            if (inputs.getItem(1).isEmpty()) {
                inputs.setItem(1, ItemStack.EMPTY);
            }
        }
        for (ItemStack stack : result) {
            addToOutputs(player, stack);
        }
        // fix227: 溶かすと経験値（1個につき1pt）。《精錬》で
        // 確率2倍（かまどと同じ判定）。
        if (player instanceof ServerPlayer serverPlayer
                && !player.isCreative()) {
            serverPlayer.giveExperiencePoints(count);
            com.example.saomod.ability.SkillTree
                    .applySmeltXpBonus(serverPlayer, count);
        }
        inputs.setChanged();
        outputs.setChanged();
        broadcastChanges();
        access.execute((lvl, pos) -> lvl.playSound(null, pos,
                SoundEvents.FURNACE_FIRE_CRACKLE, SoundSource.BLOCKS,
                0.8F, 1.0F));
        return true;
    }

    /** Merge into the output slots; overflow to inventory / drop. */
    private void addToOutputs(Player player, ItemStack stack) {
        ItemStack rest = stack.copy();
        for (int i = 0; i < OUTPUT_COUNT && !rest.isEmpty(); i++) {
            ItemStack slot = outputs.getItem(i);
            if (!slot.isEmpty()
                    && ItemStack.isSameItemSameTags(slot, rest)) {
                int move = Math.min(rest.getCount(),
                        slot.getMaxStackSize() - slot.getCount());
                if (move > 0) {
                    slot.grow(move);
                    rest.shrink(move);
                }
            }
        }
        for (int i = 0; i < OUTPUT_COUNT && !rest.isEmpty(); i++) {
            if (outputs.getItem(i).isEmpty()) {
                int move = Math.min(rest.getCount(), rest.getMaxStackSize());
                outputs.setItem(i, rest.split(move));
            }
        }
        if (!rest.isEmpty() && !player.getInventory().add(rest)) {
            player.drop(rest, false);
        }
    }

    /**
     * Materials returned by melting {@code count} of {@code input}.
     * Empty when the item has no recipe/override or the salvage
     * would be nothing.
     */
    public static List<ItemStack> meltYields(Level level, ItemStack input,
                                             int count) {
        if (input.isEmpty() || count <= 0) {
            return List.of();
        }
        Map<Item, Integer> perCraft = null;
        int resultCount = 1;
        List<ItemStack> override = overrideYields(input.getItem());
        if (override != null) {
            perCraft = new LinkedHashMap<>();
            for (ItemStack stack : override) {
                perCraft.merge(stack.getItem(), stack.getCount(),
                        Integer::sum);
            }
        } else {
            // Best crafting recipe for this item: prefer this mod's
            // recipes, then the one returning the most material
            // (e.g. iron ingot from nuggets, not from a block).
            CraftingRecipe best = null;
            int bestScore = -1;
            for (CraftingRecipe recipe : level.getRecipeManager()
                    .getAllRecipesFor(net.minecraft.world.item.crafting
                            .RecipeType.CRAFTING)) {
                ItemStack result = recipe.getResultItem(
                        level.registryAccess());
                if (!result.is(input.getItem())) {
                    continue;
                }
                int units = 0;
                for (Ingredient ingredient : recipe.getIngredients()) {
                    if (!ingredient.isEmpty()) {
                        units++;
                    }
                }
                int score = units * 1000 / Math.max(1, result.getCount())
                        + (recipe.getId().getNamespace()
                                .equals(com.example.saomod.SaoMod.MOD_ID)
                                ? 1_000_000 : 0);
                if (score > bestScore) {
                    bestScore = score;
                    best = recipe;
                }
            }
            if (best == null) {
                return List.of();
            }
            resultCount = Math.max(1, best.getResultItem(
                    level.registryAccess()).getCount());
            perCraft = new LinkedHashMap<>();
            for (Ingredient ingredient : best.getIngredients()) {
                ItemStack[] choices = ingredient.getItems();
                if (choices.length == 0) {
                    continue;
                }
                // Tag ingredients return their first entry
                // (e.g. planks -> oak planks).
                perCraft.merge(choices[0].getItem(), 1, Integer::sum);
            }
            if (perCraft.isEmpty()) {
                return List.of();
            }
        }
        double fraction = 1.0;
        if (input.isDamageableItem() && input.getMaxDamage() > 0) {
            fraction = 1.0 - (double) input.getDamageValue()
                    / input.getMaxDamage();
        }
        List<ItemStack> yields = new ArrayList<>();
        Item mainItem = null;
        int mainUnits = -1;
        for (Map.Entry<Item, Integer> entry : perCraft.entrySet()) {
            if (entry.getValue() > mainUnits) {
                mainUnits = entry.getValue();
                mainItem = entry.getKey();
            }
            int amount = (int) Math.floor(
                    entry.getValue() * (double) count * fraction
                            / resultCount);
            if (amount > 0) {
                yields.add(new ItemStack(entry.getKey(), amount));
            }
        }
        if (yields.isEmpty() && fraction > 0.1 && mainItem != null
                && count >= resultCount) {
            // Worn down to almost nothing: the main material's last
            // piece still comes back.
            yields.add(new ItemStack(mainItem, 1));
        }
        return yields;
    }

    /**
     * Items with no crafting recipe: anvil-processed weapons melt
     * back into their processing materials; the rest (base weapons,
     * chest/drop 神器) melt into crystallite ingots (placeholder
     * amounts, same spirit as their acquisition placeholders).
     * Null = use the crafting recipe.
     */
    private static List<ItemStack> overrideYields(Item item) {
        if (item == ModItems.FRAGRANT_OLIVE_SWORD.get()) {
            return List.of(new ItemStack(ModItems.FRAGRANT_OLIVE_LOG.get()),
                    new ItemStack(Items.GOLD_INGOT));
        }
        if (item == ModItems.RADIANT_LIGHT.get()) {
            return List.of(new ItemStack(ModItems.LAMBENT_LIGHT.get()),
                    new ItemStack(ModItems.SA_CORE.get()));
        }
        if (item == ModItems.ANNIHILATE_RAY.get()) {
            return List.of(new ItemStack(ModItems.HECATE_II.get()),
                    new ItemStack(ModItems.SA_CORE.get()));
        }
        if (item == ModItems.VERDURAS_ANIMA.get()) {
            return List.of(new ItemStack(ModItems.SWEEP_SABER.get()),
                    new ItemStack(ModItems.SA_CORE.get()));
        }
        if (item == ModItems.GIGAS_CEDAR_INGOT.get()) {
            return List.of(new ItemStack(ModItems.GIGAS_CEDAR_LOG.get()),
                    new ItemStack(Items.DARK_OAK_LOG));
        }
        if (item == ModItems.LARGE_MIRROR_INGOT.get()) {
            return List.of(new ItemStack(ModItems.LARGE_MIRROR.get()),
                    new ItemStack(Items.DIAMOND));
        }
        if (item == ModItems.BLACK_IRON_INGOT.get()) {
            return List.of(new ItemStack(Items.IRON_INGOT),
                    new ItemStack(ModItems.BLACK_LILY.get()));
        }
        if (item == ModItems.HECATE_II.get()) {
            return List.of(new ItemStack(Items.IRON_INGOT, 4));
        }
        if (item == ModItems.LAMBENT_LIGHT.get()
                || item == ModItems.SWEEP_SABER.get()) {
            return List.of(new ItemStack(ModItems.CRYSTALLITE_INGOT.get()),
                    new ItemStack(Items.IRON_INGOT, 2));
        }
        if (item == ModItems.BLUE_ROSE_SWORD.get()
                || item == ModItems.RED_ROSE_SWORD.get()
                || item == ModItems.SCORCHING_FLAME_BOW.get()
                || item == ModItems.TWIN_WING_BLADE.get()
                || item == ModItems.FROST_SCALE_WHIP.get()) {
            return List.of(
                    new ItemStack(ModItems.CRYSTALLITE_INGOT.get(), 2));
        }
        if (item == ModItems.SILVARY_ETERNITY.get()) {
            return List.of(
                    new ItemStack(ModItems.CRYSTALLITE_INGOT.get(), 4));
        }
        return null;
    }

    @Override
    public void removed(Player player) {
        super.removed(player);
        // Input, fuel and melted materials all go back to the player.
        clearContainer(player, inputs);
        clearContainer(player, outputs);
    }

    @Override
    public boolean stillValid(Player player) {
        return access.evaluate((level, pos) ->
                (level.getBlockState(pos).is(ModBlocks.LISBETH_FURNACE.get())
                        || level.getBlockState(pos)
                                .is(ModBlocks.LISBETH_FORGE_FURNACE.get()))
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
        if (index < INV_START) {
            if (!moveItemStackTo(stack, INV_START, slots.size(), true)) {
                return ItemStack.EMPTY;
            }
        } else if (isFuel(stack)
                && !slots.get(SLOT_FUEL).hasItem()) {
            if (!moveItemStackTo(stack, SLOT_FUEL, SLOT_FUEL + 1, false)) {
                return ItemStack.EMPTY;
            }
        } else if (!moveItemStackTo(stack, SLOT_INPUT, SLOT_INPUT + 1,
                false)) {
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
