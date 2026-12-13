package com.example.saomod.block;

import com.example.saomod.ModBlockEntities;
import com.example.saomod.guild.GuildData;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * fix132: フラグ・オブ・バラー as a placeable banner (no sword
 * skill). Buffs players within 300 m (see FlagOfValorBlockEntity).
 * Placing it while in a guild sets it as that guild's flag.
 * Right-click: show current setting. Sneak + right-click (empty
 * hand): set to your guild / clear it (leader only for a set flag).
 */
public class FlagOfValorBlock extends HorizontalDirectionalBlock implements EntityBlock {
    private static final VoxelShape SHAPE = Shapes.or(
            Block.box(7, 0, 7, 9, 16, 9),      // pole
            Block.box(3, 4, 7, 13, 13, 9));    // banner

    public FlagOfValorBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING);
    }

    @Nullable
    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return defaultBlockState().setValue(FACING,
                context.getHorizontalDirection().getOpposite());
    }

    @Override
    public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos,
                               CollisionContext context) {
        return SHAPE;
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new FlagOfValorBlockEntity(pos, state);
    }

    @Nullable
    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(
            Level level, BlockState state, BlockEntityType<T> type) {
        if (level.isClientSide || type != ModBlockEntities.FLAG_OF_VALOR.get()) {
            return null;
        }
        return (lvl, pos, st, be) ->
                FlagOfValorBlockEntity.tick(lvl, pos, st, (FlagOfValorBlockEntity) be);
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state,
                            @Nullable LivingEntity placer, ItemStack stack) {
        super.setPlacedBy(level, pos, state, placer, stack);
        if (!(level instanceof ServerLevel serverLevel)
                || !(placer instanceof Player player)
                || !(level.getBlockEntity(pos) instanceof FlagOfValorBlockEntity flag)) {
            return;
        }
        flag.setOwner(player.getUUID());
        String guild = GuildData.get(serverLevel.getServer()).guildOf(player.getUUID());
        if (guild != null) {
            flag.setGuild(guild);
            player.sendSystemMessage(Component.literal(
                    "ギルド「" + guild + "」の旗として設置しました"
                            + "（300m以内のメンバーにバフ）"));
        } else {
            player.sendSystemMessage(Component.literal(
                    "フラグ・オブ・バラーを設置しました（300m以内に耐性バフ）。"
                            + "/guild create <名前> でギルドを作るとメンバー専用バフになります"));
        }
    }

    @Override
    public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player,
                                 InteractionHand hand, BlockHitResult hit) {
        if (!(level instanceof ServerLevel serverLevel)) {
            return InteractionResult.SUCCESS;
        }
        if (!(level.getBlockEntity(pos) instanceof FlagOfValorBlockEntity flag)) {
            return InteractionResult.PASS;
        }
        GuildData guilds = GuildData.get(serverLevel.getServer());
        String current = flag.guild();
        boolean currentValid = current != null && guilds.exists(current);
        if (!player.isShiftKeyDown()) {
            player.sendSystemMessage(Component.literal(currentValid
                    ? "ギルド「" + current + "」の旗: 300m以内のメンバーに"
                            + "耐性・攻撃力上昇・素早さバフ。スニーク+右クリック（手ぶら）で設定変更"
                    : "未設定の旗: 300m以内の全員に耐性バフ。"
                            + "スニーク+右クリック（手ぶら）で自分のギルドの旗に設定"));
            return InteractionResult.CONSUME;
        }
        // Sneak + right-click: set / clear.
        String mine = guilds.guildOf(player.getUUID());
        if (currentValid && !current.equals(mine)) {
            if (!guilds.isLeader(current, player.getUUID())) {
                player.sendSystemMessage(Component.literal(
                        "他ギルドの旗は変更できません"));
                return InteractionResult.CONSUME;
            }
        }
        if (currentValid && current.equals(mine)) {
            if (!guilds.isLeader(current, player.getUUID())) {
                player.sendSystemMessage(Component.literal(
                        "設定を外せるのはリーダーのみです"));
                return InteractionResult.CONSUME;
            }
            flag.setGuild(null);
            player.sendSystemMessage(Component.literal(
                    "旗のギルド設定を外しました（300m以内の全員に耐性バフ）"));
        } else if (mine != null) {
            flag.setGuild(mine);
            player.sendSystemMessage(Component.literal(
                    "ギルド「" + mine + "」の旗に設定しました"
                            + "（300m以内のメンバーにバフ）"));
        } else {
            player.sendSystemMessage(Component.literal(
                    "ギルドに所属していません（/guild create <名前>）"));
        }
        return InteractionResult.CONSUME;
    }
}
