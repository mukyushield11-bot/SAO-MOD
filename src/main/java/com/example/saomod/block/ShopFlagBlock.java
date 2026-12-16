package com.example.saomod.block;

import com.example.saomod.ModBlockEntities;
import com.example.saomod.shop.ShopManager;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.DyeItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * fix492: 吊り型・店旗 (player shop flag). Click a wall to hang
 * it from a wall bracket, click a ceiling underside to hang it
 * from the ceiling -- same item either way. The cloth (drawn by
 * ShopFlagRenderer, slight sway, coin emblem + shop-name plate)
 * has no collision; only the bracket/rod is solid, and losing
 * the support drops the flag and closes the shop. Owner
 * right-click opens the range-setting screen (the shop closes
 * while editing); dye right-click recolours the cloth (one dye
 * consumed, owner only). Anyone else right-clicking sees the
 * shop name / owner / open state.
 */
public class ShopFlagBlock extends HorizontalDirectionalBlock
        implements EntityBlock {

    public static final BooleanProperty CEILING =
            BooleanProperty.create("ceiling");

    private static final VoxelShape WALL_SHAPE = Shapes.or(
            Block.box(1, 13, 0, 15, 15, 3),   // bracket arm
            Block.box(2, 2, 1, 14, 13, 2));   // cloth (outline)
    private static final VoxelShape CEILING_SHAPE = Shapes.or(
            Block.box(7, 13, 7, 9, 16, 9),    // ceiling mount
            Block.box(2, 2, 7, 14, 13, 8));   // cloth (outline)
    private static final VoxelShape WALL_COLLISION =
            Block.box(1, 13, 0, 15, 15, 3);
    private static final VoxelShape CEILING_COLLISION =
            Block.box(7, 13, 7, 9, 16, 9);

    public ShopFlagBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any()
                .setValue(FACING, Direction.NORTH)
                .setValue(CEILING, false));
    }

    @Override
    protected void createBlockStateDefinition(
            StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, CEILING);
    }

    @Nullable
    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        Direction clicked = context.getClickedFace();
        if (clicked == Direction.DOWN) {
            // Clicked the underside of a ceiling block.
            return defaultBlockState()
                    .setValue(FACING, context.getHorizontalDirection()
                            .getOpposite())
                    .setValue(CEILING, true);
        }
        if (clicked.getAxis().isHorizontal()) {
            return defaultBlockState()
                    .setValue(FACING, clicked)
                    .setValue(CEILING, false);
        }
        return null; // floor placement is not a hanging flag
    }

    @Override
    public boolean canSurvive(BlockState state,
                              net.minecraft.world.level.LevelReader level,
                              BlockPos pos) {
        if (state.getValue(CEILING)) {
            BlockPos above = pos.above();
            return level.getBlockState(above)
                    .isFaceSturdy(level, above, Direction.DOWN);
        }
        Direction facing = state.getValue(FACING);
        BlockPos behind = pos.relative(facing.getOpposite());
        return level.getBlockState(behind)
                .isFaceSturdy(level, behind, facing);
    }

    @Override
    public BlockState updateShape(BlockState state, Direction direction,
                                  BlockState neighborState,
                                  LevelAccessor level, BlockPos pos,
                                  BlockPos neighborPos) {
        return canSurvive(state, level, pos)
                ? state : Blocks.AIR.defaultBlockState();
    }

    private static VoxelShape rotate(Direction facing, VoxelShape shape) {
        // Shapes are authored facing south (cloth at low z,
        // bracket against the north wall); rotate per facing.
        return switch (facing) {
            case SOUTH -> shape;
            case NORTH -> Shapes.or(
                    Block.box(1, 13, 13, 15, 15, 16),
                    Block.box(2, 2, 14, 14, 13, 15));
            case EAST -> Shapes.or(
                    Block.box(0, 13, 1, 3, 15, 15),
                    Block.box(1, 2, 2, 2, 13, 14));
            case WEST -> Shapes.or(
                    Block.box(13, 13, 1, 16, 15, 15),
                    Block.box(14, 2, 2, 15, 13, 14));
            default -> shape;
        };
    }

    @Override
    public VoxelShape getShape(BlockState state, BlockGetter level,
                               BlockPos pos, CollisionContext context) {
        if (state.getValue(CEILING)) {
            return CEILING_SHAPE;
        }
        return rotate(state.getValue(FACING), WALL_SHAPE);
    }

    @Override
    public VoxelShape getCollisionShape(BlockState state,
                                        BlockGetter level, BlockPos pos,
                                        CollisionContext context) {
        // The cloth has no collision (preview spec).
        if (state.getValue(CEILING)) {
            return CEILING_COLLISION;
        }
        Direction facing = state.getValue(FACING);
        return switch (facing) {
            case SOUTH -> WALL_COLLISION;
            case NORTH -> Block.box(1, 13, 13, 15, 15, 16);
            case EAST -> Block.box(0, 13, 1, 3, 15, 15);
            case WEST -> Block.box(13, 13, 1, 16, 15, 15);
            default -> WALL_COLLISION;
        };
    }

    @Override
    public RenderShape getRenderShape(BlockState state) {
        return RenderShape.MODEL;
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new ShopFlagBlockEntity(pos, state);
    }

    @Nullable
    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(
            Level level, BlockState state, BlockEntityType<T> type) {
        if (level.isClientSide
                || type != ModBlockEntities.SHOP_FLAG.get()) {
            return null;
        }
        return (lvl, pos, st, be) -> ShopManager.tickFlag(
                (net.minecraft.server.level.ServerLevel) lvl,
                (ShopFlagBlockEntity) be);
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state,
                            @Nullable LivingEntity placer,
                            ItemStack stack) {
        super.setPlacedBy(level, pos, state, placer, stack);
        if (level.isClientSide
                || !(level.getBlockEntity(pos)
                        instanceof ShopFlagBlockEntity flag)
                || !(placer instanceof Player player)) {
            return;
        }
        flag.setOwner(player.getUUID(),
                player.getGameProfile().getName());
        player.displayClientMessage(Component.literal(
                "店旗を設置した。右クリックで範囲を設定して確定すると"
                        + "開店できる"), false);
    }

    @Override
    public InteractionResult use(BlockState state, Level level,
                                 BlockPos pos, Player player,
                                 InteractionHand hand,
                                 BlockHitResult hit) {
        if (level.isClientSide) {
            return InteractionResult.SUCCESS;
        }
        if (!(level.getBlockEntity(pos)
                instanceof ShopFlagBlockEntity flag)
                || !(player instanceof ServerPlayer serverPlayer)) {
            return InteractionResult.PASS;
        }
        boolean owner = flag.owner() != null
                && flag.owner().equals(player.getUUID());
        boolean creative = player.getAbilities().instabuild;
        ItemStack held = player.getItemInHand(hand);
        if (held.getItem() instanceof DyeItem dye) {
            if (!owner && !creative) {
                player.displayClientMessage(Component.literal(
                        "他の人の店旗は染め替えできない"), true);
                return InteractionResult.CONSUME;
            }
            flag.setColor(dye.getDyeColor().getId());
            if (!creative) {
                held.shrink(1);
            }
            level.playSound(null, pos, SoundEvents.DYE_USE,
                    SoundSource.BLOCKS, 0.8F, 1.0F);
            return InteractionResult.CONSUME;
        }
        if (owner || creative) {
            ShopManager.beginEdit(serverPlayer, flag);
            return InteractionResult.CONSUME;
        }
        player.displayClientMessage(Component.literal(
                "「" + flag.shopName() + "」（店主 "
                        + flag.ownerName() + "）"
                        + (flag.open() ? " 営業中" : " 閉店中")
                        + "。値付けされた展示を右クリックで買える"),
                false);
        return InteractionResult.CONSUME;
    }

    @Override
    public void onRemove(BlockState state, Level level, BlockPos pos,
                         BlockState newState, boolean isMoving) {
        // Unpaid offline sales are never lost with the flag:
        // they drop as コル袋(s) where the flag stood.
        if (!state.is(newState.getBlock()) && !level.isClientSide
                && level.getBlockEntity(pos)
                        instanceof ShopFlagBlockEntity flag
                && flag.pendingCol() > 0) {
            long left = flag.pendingCol();
            flag.clearPendingCol();
            while (left > 0) {
                long chunk = Math.min(left,
                        com.example.saomod.currency.ColManager
                                .BAG_MAX);
                net.minecraft.world.Containers.dropItemStack(level,
                        pos.getX() + 0.5, pos.getY() + 0.5,
                        pos.getZ() + 0.5,
                        com.example.saomod.item.ColBagItem
                                .create(chunk));
                left -= chunk;
            }
        }
        super.onRemove(state, level, pos, newState, isMoving);
    }

    @Override
    public boolean isPathfindable(BlockState state, BlockGetter level,
                                  BlockPos pos,
                                  net.minecraft.world.level.pathfinder
                                          .PathComputationType type) {
        return false;
    }
}
