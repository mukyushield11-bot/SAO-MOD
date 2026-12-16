package com.example.saomod.block;

import com.example.saomod.ModBlockEntities;
import com.example.saomod.ModItems;
import com.example.saomod.ModBlocks;
import com.example.saomod.SaoMod;
import java.util.ArrayList;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Containers;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.minecraftforge.registries.ForgeRegistries;

/**
 * fix491: every weapon display the user adopted, in one block
 * class -- static pedestal (blade stuck in the stone),
 * turntable pedestal, low weapon rack, two-tier rack, vertical
 * stand, tabletop stand, wall mount, three-tier wall rail,
 * single wall hook, and the three glass showcases (counter /
 * vertical / cube). Floor fixtures stand on any sturdy top
 * face, so all of them also sit on a table; the tabletop stand
 * is the small one made for that.
 *
 * <p>Wide / tall fixtures are real multi-block structures: the
 * anchor block holds the items, invisible extension blocks fill
 * the rest of the footprint for collision and interaction.
 * Breaking any part drops the fixture and everything on it.
 * Right-click with a weapon = display / swap, empty hand =
 * take back, sneak + empty hand = flip left-right. Only the
 * placer (or creative) may rearrange a display.
 */
public class WeaponDisplayBlock extends HorizontalDirectionalBlock
        implements EntityBlock {

    public enum Kind {
        PEDESTAL("weapon_pedestal", 1, 1, 1, false, false),
        ROTATING_PEDESTAL("rotating_weapon_pedestal", 1, 1, 1, false, false),
        RACK("weapon_rack", 1, 2, 1, false, false),
        TWO_TIER_RACK("two_tier_weapon_rack", 2, 2, 1, false, false),
        VERTICAL_STAND("vertical_weapon_stand", 2, 1, 2, false, false),
        TABLETOP_STAND("tabletop_weapon_stand", 1, 1, 1, false, false),
        WALL_MOUNT("wall_weapon_mount", 1, 2, 1, true, false),
        WALL_RAIL("wall_weapon_rail", 3, 2, 2, true, false),
        WALL_HOOK("wall_weapon_hook", 1, 1, 1, true, false),
        SHOWCASE_COUNTER("glass_showcase_counter", 1, 2, 1, false, false),
        SHOWCASE_VERTICAL("glass_showcase_vertical", 1, 1, 2, false, false),
        SHOWCASE_CUBE("glass_showcase_cube", 1, 1, 1, false, true),
        EXTENSION("weapon_display_extension", 0, 1, 1, false, false);

        public final String id;
        public final int slots;
        public final int width;
        public final int height;
        public final boolean wall;
        /** Cube only: any item, not just weapons. */
        public final boolean acceptAll;

        Kind(String id, int slots, int width, int height,
             boolean wall, boolean acceptAll) {
            this.id = id;
            this.slots = slots;
            this.width = width;
            this.height = height;
            this.wall = wall;
            this.acceptAll = acceptAll;
        }
    }

    private final Kind kind;

    public WeaponDisplayBlock(Properties properties, Kind kind) {
        super(properties);
        this.kind = kind;
        registerDefaultState(stateDefinition.any()
                .setValue(FACING, Direction.NORTH));
    }

    public Kind kind() {
        return kind;
    }

    @Override
    protected void createBlockStateDefinition(
            StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING);
    }

    @Nullable
    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        if (kind.wall) {
            Direction clicked = context.getClickedFace();
            if (!clicked.getAxis().isHorizontal()) {
                return null;
            }
            return defaultBlockState().setValue(FACING, clicked);
        }
        return defaultBlockState().setValue(FACING,
                context.getHorizontalDirection().getOpposite());
    }

    /** Viewer's right when looking at the fixture front. */
    public static Direction rightOf(Direction facing) {
        return facing.getCounterClockWise();
    }

    public static List<BlockPos> footprint(BlockPos anchor,
                                           Direction facing, Kind kind) {
        List<BlockPos> cells = new ArrayList<>();
        Direction right = rightOf(facing);
        for (int dy = 0; dy < kind.height; dy++) {
            for (int dx = 0; dx < kind.width; dx++) {
                cells.add(anchor.relative(right, dx).above(dy));
            }
        }
        return cells;
    }

    private static boolean supportSturdy(BlockGetter level,
                                         BlockPos cell, Direction facing,
                                         Kind kind) {
        if (kind.wall) {
            BlockPos behind = cell.relative(facing.getOpposite());
            return level.getBlockState(behind)
                    .isFaceSturdy(level, behind, facing);
        }
        // Only the bottom row needs a floor / tabletop under it.
        BlockPos below = cell.below();
        return level.getBlockState(below)
                .isFaceSturdy(level, below, Direction.UP);
    }

    /** Whole footprint free, supported and clear of entities
     *  (placement check; vanilla only collision-checks the
     *  anchor cell, so extensions are checked here). */
    public static boolean canPlaceFootprint(Level level, BlockPos anchor,
                                            BlockState placedState,
                                            Kind kind) {
        Direction facing = placedState.getValue(FACING);
        Direction right = rightOf(facing);
        for (int dy = 0; dy < kind.height; dy++) {
            for (int dx = 0; dx < kind.width; dx++) {
                BlockPos cell = anchor.relative(right, dx).above(dy);
                BlockState state = level.getBlockState(cell);
                if (!state.canBeReplaced()
                        || !state.getFluidState().isEmpty()) {
                    return false;
                }
                if ((dx != 0 || dy != 0) && !level.isUnobstructed(
                        placedState, cell, CollisionContext.empty())) {
                    return false;
                }
                if ((kind.wall || dy == 0)
                        && !supportSturdy(level, cell, facing, kind)) {
                    return false;
                }
            }
        }
        return true;
    }

    @Override
    public boolean canSurvive(BlockState state,
                              net.minecraft.world.level.LevelReader level,
                              BlockPos pos) {
        Direction facing = state.getValue(FACING);
        if (kind == Kind.EXTENSION) {
            if (!(level.getBlockEntity(pos)
                    instanceof WeaponDisplayBlockEntity display)
                    || display.anchorPos() == null) {
                return true;
            }
            BlockPos anchor = display.anchorPos();
            return level.getBlockState(anchor).getBlock()
                    instanceof WeaponDisplayBlock anchorBlock
                    && anchorBlock.kind != Kind.EXTENSION;
        }
        Direction right = rightOf(facing);
        for (int dy = 0; dy < kind.height; dy++) {
            for (int dx = 0; dx < kind.width; dx++) {
                BlockPos cell = pos.relative(right, dx).above(dy);
                if ((kind.wall || dy == 0)
                        && !supportSturdy(level, cell, facing, kind)) {
                    return false;
                }
            }
        }
        return true;
    }

    @Override
    public BlockState updateShape(BlockState state, Direction direction,
                                  BlockState neighborState,
                                  LevelAccessor level, BlockPos pos,
                                  BlockPos neighborPos) {
        return canSurvive(state, level, pos)
                ? state : net.minecraft.world.level.block.Blocks.AIR
                        .defaultBlockState();
    }

    @Override
    public VoxelShape getShape(BlockState state, BlockGetter level,
                               BlockPos pos, CollisionContext context) {
        Direction facing = state.getValue(FACING);
        Kind shapeKind = kind;
        if (kind == Kind.EXTENSION
                && level.getBlockEntity(pos)
                        instanceof WeaponDisplayBlockEntity display
                && display.anchorPos() != null
                && level.getBlockState(display.anchorPos()).getBlock()
                        instanceof WeaponDisplayBlock anchorBlock) {
            shapeKind = anchorBlock.kind;
        }
        return shapeFor(shapeKind, facing);
    }

    @Override
    public VoxelShape getCollisionShape(BlockState state,
                                        BlockGetter level, BlockPos pos,
                                        CollisionContext context) {
        return getShape(state, level, pos, context);
    }

    /** Local box: x = viewer's left->right, z = back->front. */
    private static VoxelShape localBox(Direction facing, double x1,
                                       double y1, double z1, double x2,
                                       double y2, double z2) {
        double[] a = rotate(facing, x1, z1);
        double[] b = rotate(facing, x2, z2);
        return Block.box(Math.min(a[0], b[0]), y1, Math.min(a[1], b[1]),
                Math.max(a[0], b[0]), y2, Math.max(a[1], b[1]));
    }

    private static double[] rotate(Direction facing, double x, double z) {
        return switch (facing) {
            case SOUTH -> new double[] {x, z};
            case NORTH -> new double[] {16.0 - x, 16.0 - z};
            case EAST -> new double[] {z, x};
            case WEST -> new double[] {16.0 - z, 16.0 - x};
            default -> new double[] {x, z};
        };
    }

    private static VoxelShape shapeFor(Kind kind, Direction facing) {
        return switch (kind) {
            case PEDESTAL, ROTATING_PEDESTAL ->
                    localBox(facing, 2, 0, 2, 14, 14, 14);
            case TABLETOP_STAND ->
                    localBox(facing, 3, 0, 4, 13, 8, 12);
            case RACK, TWO_TIER_RACK, SHOWCASE_COUNTER ->
                    localBox(facing, 0, 0, 2, 16, 14, 14);
            case VERTICAL_STAND, SHOWCASE_VERTICAL ->
                    localBox(facing, 2, 0, 2, 14, 16, 14);
            case WALL_MOUNT, WALL_RAIL ->
                    localBox(facing, 0, 0, 0, 16, 16, 7);
            case WALL_HOOK ->
                    localBox(facing, 5, 4, 0, 11, 13, 6);
            case SHOWCASE_CUBE ->
                    localBox(facing, 1, 0, 1, 15, 15, 15);
            case EXTENSION ->
                    localBox(facing, 0, 0, 0, 16, 16, 16);
        };
    }

    @Override
    public RenderShape getRenderShape(BlockState state) {
        return RenderShape.MODEL;
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new WeaponDisplayBlockEntity(pos, state);
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state,
                            @Nullable LivingEntity placer,
                            ItemStack stack) {
        super.setPlacedBy(level, pos, state, placer, stack);
        if (level.isClientSide || kind == Kind.EXTENSION) {
            return;
        }
        Direction facing = state.getValue(FACING);
        if (level.getBlockEntity(pos)
                instanceof WeaponDisplayBlockEntity display
                && placer instanceof Player player) {
            display.setOwner(player.getUUID());
        }
        BlockState extension = ModBlocks.WEAPON_DISPLAY_EXTENSION.get()
                .defaultBlockState().setValue(FACING, facing);
        for (BlockPos cell : footprint(pos, facing, kind)) {
            if (cell.equals(pos)) {
                continue;
            }
            level.setBlock(cell, extension, 3);
            if (level.getBlockEntity(cell)
                    instanceof WeaponDisplayBlockEntity ext) {
                ext.setAnchorPos(pos);
            }
        }
    }

    /** Anchor position + entity for a clicked part, or null. */
    @Nullable
    private WeaponDisplayBlockEntity resolveAnchor(Level level,
                                                   BlockPos pos) {
        if (!(level.getBlockEntity(pos)
                instanceof WeaponDisplayBlockEntity display)) {
            return null;
        }
        if (!display.isExtension()) {
            return display;
        }
        BlockPos anchor = display.anchorPos();
        if (anchor == null) {
            return null;
        }
        return level.getBlockEntity(anchor)
                instanceof WeaponDisplayBlockEntity anchorDisplay
                && !anchorDisplay.isExtension() ? anchorDisplay : null;
    }

    private int targetedSlot(WeaponDisplayBlockEntity display,
                             BlockPos anchor, BlockHitResult hit) {
        double localY = hit.getLocation().y - anchor.getY();
        return switch (display.kind()) {
            case TWO_TIER_RACK -> localY > 0.72 ? 1 : 0;
            case VERTICAL_STAND -> localY > 1.15 ? 1 : 0;
            case WALL_RAIL -> localY > 1.40 ? 2
                    : localY > 0.75 ? 1 : 0;
            default -> 0;
        };
    }

    private static boolean canFit(Player player, ItemStack stack) {
        if (player.getAbilities().instabuild) {
            return true;
        }
        int need = stack.getCount();
        for (int i = 0; i < 36 && need > 0; i++) {
            ItemStack slot = player.getInventory().getItem(i);
            if (slot.isEmpty()) {
                need -= Math.min(need, stack.getMaxStackSize());
            } else if (ItemStack.isSameItemSameTags(slot, stack)) {
                need -= Math.max(0, Math.min(
                        slot.getMaxStackSize(),
                        player.getInventory().getMaxStackSize())
                        - slot.getCount());
            }
        }
        return need <= 0;
    }

    @Override
    public InteractionResult use(BlockState state, Level level,
                                 BlockPos pos, Player player,
                                 InteractionHand hand,
                                 BlockHitResult hit) {
        if (level.isClientSide) {
            return InteractionResult.SUCCESS;
        }
        WeaponDisplayBlockEntity display = resolveAnchor(level, pos);
        if (display == null) {
            return InteractionResult.PASS;
        }
        BlockPos anchor = display.getBlockPos();
        Kind displayKind = display.kind();
        boolean creative = player.getAbilities().instabuild;
        ItemStack held = player.getItemInHand(hand);
        int slot = targetedSlot(display, anchor, hit);
        // fix492: player shops. Owner holding a コル袋 prices the
        // slot; a non-owner right-clicking a priced slot in an
        // open shop gets the purchase-confirmation screen
        // (sneak bypasses it for creative rearranging).
        if (player instanceof net.minecraft.server.level
                .ServerPlayer serverPlayer) {
            boolean isOwner = display.owner() != null
                    && display.owner().equals(player.getUUID());
            if (isOwner && held.is(ModItems.COL_BAG.get())) {
                com.example.saomod.shop.ShopManager
                        .openPriceScreen(serverPlayer, display, slot);
                return InteractionResult.CONSUME;
            }
            if (!isOwner && !player.isShiftKeyDown()
                    && com.example.saomod.shop.ShopManager
                            .openBuyScreen(serverPlayer, display,
                                    slot)) {
                return InteractionResult.CONSUME;
            }
        }
        if (!creative && (display.owner() == null
                || !display.owner().equals(player.getUUID()))) {
            player.displayClientMessage(Component.literal(
                    "他の人の展示は動かせない"), true);
            return InteractionResult.CONSUME;
        }

        if (held.isEmpty() && player.isShiftKeyDown()) {
            for (int i = 0; i < display.slotCount(); i++) {
                if (display.reserved(i)) {
                    player.displayClientMessage(Component.literal(
                            "予約中の展示は動かせない"), true);
                    return InteractionResult.CONSUME;
                }
            }
            display.setFlipped(!display.flipped());
            level.playSound(null, anchor, SoundEvents.UI_BUTTON_CLICK
                    .value(), SoundSource.BLOCKS, 0.6F, 1.2F);
            player.displayClientMessage(Component.literal(
                    display.flipped() ? "左右を反転した" : "向きを戻した"),
                    true);
            return InteractionResult.CONSUME;
        }

        if (held.isEmpty()) {
            int take = !display.getItem(slot).isEmpty()
                    ? slot : firstOccupied(display);
            if (take < 0) {
                player.displayClientMessage(Component.literal(
                        displayKind.acceptAll
                                ? "アイテムを持って右クリックで飾る"
                                : "武器を持って右クリックで飾る"), true);
                return InteractionResult.CONSUME;
            }
            if (display.reserved(take)) {
                player.displayClientMessage(Component.literal(
                        "予約中の展示は外せない"), true);
                return InteractionResult.CONSUME;
            }
            ItemStack taken = display.getItem(take);
            display.setItem(take, ItemStack.EMPTY);
            player.setItemInHand(hand, taken);
            level.playSound(null, anchor,
                    SoundEvents.ITEM_FRAME_REMOVE_ITEM,
                    SoundSource.BLOCKS, 0.8F, 1.0F);
            player.displayClientMessage(Component.literal(
                    taken.getHoverName().getString() + " を外した"), true);
            return InteractionResult.CONSUME;
        }

        if (!displayKind.acceptAll
                && !WeaponDisplayRules.isDisplayableWeapon(held)) {
            player.displayClientMessage(Component.literal(
                    "ここに飾れるのは武器だけ"), true);
            return InteractionResult.CONSUME;
        }
        if (display.reserved(slot)) {
            player.displayClientMessage(Component.literal(
                    "予約中の展示は交換できない"), true);
            return InteractionResult.CONSUME;
        }
        ItemStack old = display.getItem(slot);
        boolean swapInHand = !old.isEmpty() && held.getCount() == 1;
        if (!old.isEmpty() && !swapInHand && !canFit(player, old)) {
            player.displayClientMessage(Component.literal(
                    "インベントリがいっぱいで交換できない"), true);
            return InteractionResult.CONSUME;
        }
        ItemStack shown = held.copy();
        shown.setCount(1);
        display.setItem(slot, shown);
        if (!creative) {
            held.shrink(1);
        }
        if (!old.isEmpty()) {
            if (swapInHand && !creative) {
                player.setItemInHand(hand, old);
            } else if (!player.getInventory().add(old)) {
                player.drop(old, false);
            }
        }
        level.playSound(null, anchor, SoundEvents.ITEM_FRAME_ADD_ITEM,
                SoundSource.BLOCKS, 0.8F, 1.0F);
        player.displayClientMessage(Component.literal(
                shown.getHoverName().getString() + " を飾った"), true);
        return InteractionResult.CONSUME;
    }

    private static int firstOccupied(WeaponDisplayBlockEntity display) {
        for (int slot = 0; slot < display.slotCount(); slot++) {
            if (!display.getItem(slot).isEmpty()) {
                return slot;
            }
        }
        return -1;
    }

    @Override
    public void onRemove(BlockState state, Level level, BlockPos pos,
                         BlockState newState, boolean isMoving) {
        if (!state.is(newState.getBlock()) && !level.isClientSide
                && level.getBlockEntity(pos)
                        instanceof WeaponDisplayBlockEntity display) {
            if (display.isExtension()) {
                WeaponDisplayBlockEntity anchor = resolveAnchor(level, pos);
                if (anchor != null && !anchor.removing()) {
                    // Breaking any part breaks the whole fixture;
                    // the anchor loot table never fires for a
                    // setBlock removal, so drop the fixture here.
                    destroyWhole(level, anchor, true, pos);
                }
            } else if (!display.removing()) {
                dropContents(level, display);
                removeExtensions(level, display);
            }
        }
        super.onRemove(state, level, pos, newState, isMoving);
    }

    private static void dropContents(Level level,
                                     WeaponDisplayBlockEntity display) {
        for (int slot = 0; slot < WeaponDisplayBlockEntity.MAX_SLOTS;
                slot++) {
            ItemStack stack = display.getItem(slot);
            if (!stack.isEmpty()) {
                Containers.dropItemStack(level,
                        display.getBlockPos().getX() + 0.5,
                        display.getBlockPos().getY() + 0.5,
                        display.getBlockPos().getZ() + 0.5, stack);
                display.setItem(slot, ItemStack.EMPTY);
            }
        }
    }

    private static void removeExtensions(
            Level level, WeaponDisplayBlockEntity display) {
        removeExtensions(level, display, null);
    }

    private static void removeExtensions(
            Level level, WeaponDisplayBlockEntity display,
            @Nullable BlockPos skip) {
        BlockPos anchor = display.getBlockPos();
        Direction facing = display.getBlockState().getValue(FACING);
        for (BlockPos cell : footprint(anchor, facing, display.kind())) {
            if (!cell.equals(anchor) && !cell.equals(skip)
                    && level.getBlockState(cell).getBlock()
                            instanceof WeaponDisplayBlock ext
                    && ext.kind == Kind.EXTENSION) {
                level.setBlock(cell,
                        net.minecraft.world.level.block.Blocks.AIR
                                .defaultBlockState(), 3);
            }
        }
    }

    private static void destroyWhole(Level level,
                                     WeaponDisplayBlockEntity display,
                                     boolean dropFixture,
                                     @Nullable BlockPos skip) {
        display.setRemoving(true);
        dropContents(level, display);
        if (dropFixture) {
            Item item = ForgeRegistries.ITEMS.getValue(
                    ResourceLocation.fromNamespaceAndPath(SaoMod.MOD_ID,
                            display.kind().id));
            if (item != null) {
                Containers.dropItemStack(level,
                        display.getBlockPos().getX() + 0.5,
                        display.getBlockPos().getY() + 0.5,
                        display.getBlockPos().getZ() + 0.5,
                        new ItemStack(item));
            }
        }
        removeExtensions(level, display, skip);
        level.setBlock(display.getBlockPos(),
                net.minecraft.world.level.block.Blocks.AIR
                        .defaultBlockState(), 3);
    }

    @Override
    public ItemStack getCloneItemStack(BlockGetter level, BlockPos pos,
                                       BlockState state) {
        Kind cloneKind = kind;
        if (kind == Kind.EXTENSION
                && level.getBlockEntity(pos)
                        instanceof WeaponDisplayBlockEntity display
                && display.anchorPos() != null
                && level.getBlockState(display.anchorPos()).getBlock()
                        instanceof WeaponDisplayBlock anchorBlock) {
            cloneKind = anchorBlock.kind;
        }
        Item item = ForgeRegistries.ITEMS.getValue(
                ResourceLocation.fromNamespaceAndPath(SaoMod.MOD_ID, cloneKind.id));
        return item == null ? ItemStack.EMPTY : new ItemStack(item);
    }

    @Override
    public boolean isPathfindable(BlockState state, BlockGetter level,
                                  BlockPos pos,
                                  net.minecraft.world.level.pathfinder
                                          .PathComputationType type) {
        return false;
    }
}
