package com.example.saomod.block;

import com.example.saomod.ModBlockEntities;
import com.example.saomod.ability.SkillTree;
import com.example.saomod.item.HammerItem;
import com.example.saomod.menu.LisbethAnvilMenu;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.NonNullList;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Container;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/**
 * fix342 リズベットの金床演出: the item + material placed on the
 * anvil live in this block entity (2 slots) and are drawn on top
 * of the anvil by LisbethAnvilRenderer. Right-clicking the anvil
 * with a hammer in hand starts the forging motion: the striker's
 * arm swings and the hammer hits the anvil 3 times (every
 * {@link #STRIKE_INTERVAL} ticks, anvil clang + sparks, the two
 * items slide together on top), then the craft succeeds -- 1 of
 * each material is consumed, the hammer wears by 1 (the usual
 * 鍛冶-skill / creative exemptions), and the result pops out of
 * the anvil. Walking away, swapping the hammer away, dying or
 * the recipe breaking mid-motion cancels with nothing consumed.
 */
public class LisbethAnvilBlockEntity extends BlockEntity implements Container {

    public static final int SLOT_LEFT = 0;
    public static final int SLOT_RIGHT = 1;
    /** Ticks between hammer strikes (3 strikes, then success). */
    public static final int STRIKE_INTERVAL = 14;
    /** Ticks from the 3rd strike to the finished item popping out. */
    private static final int FINISH_DELAY = 10;
    private static final int FORGE_TICKS = STRIKE_INTERVAL * 2 + FINISH_DELAY;
    private static final double STRIKER_RANGE_SQR = 36.0;

    private final NonNullList<ItemStack> items =
            NonNullList.withSize(2, ItemStack.EMPTY);

    /** -1 = idle; otherwise ticks since the forging motion began. */
    private int forgeTicks = -1;
    /** Strikes already landed (0-3); synced for the renderer. */
    private int forgeStage = 0;
    @Nullable
    private UUID strikerId;
    private InteractionHand strikerHand = InteractionHand.MAIN_HAND;

    public LisbethAnvilBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.LISBETH_ANVIL.get(), pos, state);
    }

    public boolean isForging() {
        return forgeTicks >= 0;
    }

    /** 0 idle, 1-3 = strikes landed so far (client-synced). */
    public int forgeStage() {
        return forgeStage;
    }

    public boolean hasRecipe() {
        return LisbethAnvilMenu.recipeResult(
                items.get(SLOT_LEFT), items.get(SLOT_RIGHT)).isPresent();
    }

    /** First empty material slot, or -1 when both are filled. */
    public int emptySlot() {
        if (items.get(SLOT_LEFT).isEmpty()) {
            return SLOT_LEFT;
        }
        if (items.get(SLOT_RIGHT).isEmpty()) {
            return SLOT_RIGHT;
        }
        return -1;
    }

    /**
     * Start the 3-strike forging motion. Caller (the block) has
     * already checked the recipe and the hammer in hand.
     */
    public void startForging(ServerPlayer striker, InteractionHand hand) {
        forgeTicks = 0;
        forgeStage = 0;
        strikerId = striker.getUUID();
        strikerHand = hand;
        setChanged();
    }

    private void cancelForging(@Nullable ServerPlayer striker) {
        forgeTicks = -1;
        forgeStage = 0;
        strikerId = null;
        if (striker != null) {
            striker.displayClientMessage(
                    Component.literal("作成が中断された"), true);
        }
        setChanged();
    }

    public static void tick(Level level, BlockPos pos, BlockState state,
                            LisbethAnvilBlockEntity anvil) {
        if (!(level instanceof ServerLevel serverLevel)) {
            return;
        }
        if (!anvil.isForging()) {
            // Idle sparkle over a valid pair, so a ready-to-forge
            // anvil reads at a glance.
            if (anvil.hasRecipe() && level.getGameTime() % 16 == 0) {
                serverLevel.sendParticles(ParticleTypes.ENCHANT,
                        pos.getX() + 0.5, pos.getY() + 1.25, pos.getZ() + 0.5,
                        3, 0.3, 0.1, 0.3, 0.02);
            }
            return;
        }
        ServerPlayer striker = anvil.strikerId == null ? null
                : serverLevel.getServer().getPlayerList()
                        .getPlayer(anvil.strikerId);
        boolean strikerOk = striker != null && striker.isAlive()
                && striker.level() == serverLevel
                && striker.distanceToSqr(pos.getX() + 0.5, pos.getY() + 0.5,
                        pos.getZ() + 0.5) <= STRIKER_RANGE_SQR
                && striker.getItemInHand(anvil.strikerHand).getItem()
                        instanceof HammerItem;
        // fix372: 加工可否（制作段階／マスタースミス）も
        // 毎tick再検証する。途中で条件を失えば消費なしで中断。
        if (!strikerOk || !anvil.hasRecipe()
                || !LisbethAnvilMenu.canForge(striker,
                        anvil.items.get(SLOT_LEFT),
                        anvil.items.get(SLOT_RIGHT))) {
            anvil.cancelForging(striker);
            return;
        }
        int t = anvil.forgeTicks;
        if (t == 0 || t == STRIKE_INTERVAL || t == STRIKE_INTERVAL * 2) {
            anvil.strike(serverLevel, pos, striker);
        }
        anvil.forgeTicks++;
        if (anvil.forgeTicks > FORGE_TICKS) {
            anvil.finishForging(serverLevel, pos, striker);
        }
    }

    /** One hammer strike: arm swing, clang, sparks on the items. */
    private void strike(ServerLevel level, BlockPos pos, ServerPlayer striker) {
        forgeStage++;
        striker.swing(strikerHand, true);
        level.playSound(null, pos, SoundEvents.ANVIL_USE,
                SoundSource.BLOCKS, 0.9F, 0.9F + forgeStage * 0.12F);
        level.sendParticles(ParticleTypes.CRIT,
                pos.getX() + 0.5, pos.getY() + 1.1, pos.getZ() + 0.5,
                14, 0.35, 0.08, 0.35, 0.12);
        level.sendParticles(ParticleTypes.END_ROD,
                pos.getX() + 0.5, pos.getY() + 1.15, pos.getZ() + 0.5,
                4, 0.25, 0.05, 0.25, 0.03);
        striker.displayClientMessage(Component.literal(
                "カン！（" + forgeStage + " / 3）"), true);
        setChanged(); // sync forgeStage so the items slide together
    }

    /** 3 strikes done: consume, wear the hammer, pop the result. */
    private void finishForging(ServerLevel level, BlockPos pos,
                               ServerPlayer striker) {
        ItemStack result = LisbethAnvilMenu.recipeResult(
                items.get(SLOT_LEFT), items.get(SLOT_RIGHT))
                .orElse(ItemStack.EMPTY);
        forgeTicks = -1;
        forgeStage = 0;
        strikerId = null;
        if (result.isEmpty()) {
            setChanged();
            return;
        }
        items.get(SLOT_LEFT).shrink(1);
        items.get(SLOT_RIGHT).shrink(1);
        if (items.get(SLOT_LEFT).isEmpty()) {
            items.set(SLOT_LEFT, ItemStack.EMPTY);
        }
        if (items.get(SLOT_RIGHT).isEmpty()) {
            items.set(SLOT_RIGHT, ItemStack.EMPTY);
        }
        // Hammer wear: 1 durability per craft, creative exempt,
        // 鍛冶 skill sometimes spares it (same rule as fix131/201).
        ItemStack hammer = striker.getItemInHand(strikerHand);
        if (!striker.isCreative()
                && hammer.getItem() instanceof HammerItem
                && !(SkillTree.normalSkillRank(striker,
                        SkillTree.NormalSkill.SMITHING) > 0
                        && striker.getRandom().nextFloat()
                                < SkillTree.normalSkillRank(striker,
                                        SkillTree.NormalSkill.SMITHING)
                                        * 0.08F)) {
            hammer.hurtAndBreak(1, striker,
                    p -> p.broadcastBreakEvent(strikerHand));
        }
        ItemEntity drop = new ItemEntity(level,
                pos.getX() + 0.5, pos.getY() + 1.15, pos.getZ() + 0.5,
                result.copy());
        drop.setDeltaMovement(
                (level.random.nextDouble() - 0.5) * 0.08, 0.28,
                (level.random.nextDouble() - 0.5) * 0.08);
        drop.setPickUpDelay(8);
        level.addFreshEntity(drop);
        level.playSound(null, pos, SoundEvents.ANVIL_USE,
                SoundSource.BLOCKS, 0.8F, 1.35F);
        level.playSound(null, pos, SoundEvents.EXPERIENCE_ORB_PICKUP,
                SoundSource.BLOCKS, 0.6F, 1.2F);
        level.sendParticles(ParticleTypes.HAPPY_VILLAGER,
                pos.getX() + 0.5, pos.getY() + 1.3, pos.getZ() + 0.5,
                12, 0.4, 0.25, 0.4, 0.02);
        level.sendParticles(ParticleTypes.END_ROD,
                pos.getX() + 0.5, pos.getY() + 1.3, pos.getZ() + 0.5,
                10, 0.3, 0.2, 0.3, 0.05);
        striker.displayClientMessage(Component.literal("作成成功！ ")
                .append(result.getHoverName()), true);
        setChanged();
    }

    // --- Container (the menu's two material slots) ---

    @Override
    public int getContainerSize() {
        return items.size();
    }

    @Override
    public boolean isEmpty() {
        return items.stream().allMatch(ItemStack::isEmpty);
    }

    @Override
    public ItemStack getItem(int slot) {
        return items.get(slot);
    }

    @Override
    public ItemStack removeItem(int slot, int amount) {
        ItemStack removed = ContainerHelper.removeItem(items, slot, amount);
        if (!removed.isEmpty()) {
            setChanged();
        }
        return removed;
    }

    @Override
    public ItemStack removeItemNoUpdate(int slot) {
        return ContainerHelper.takeItem(items, slot);
    }

    @Override
    public void setItem(int slot, ItemStack stack) {
        items.set(slot, stack);
        if (stack.getCount() > getMaxStackSize()) {
            stack.setCount(getMaxStackSize());
        }
        setChanged();
    }

    @Override
    public boolean stillValid(Player player) {
        return Container.stillValidBlockEntity(this, player);
    }

    @Override
    public void clearContent() {
        items.clear();
        setChanged();
    }

    // --- Persistence + client sync (items on top, forge stage) ---

    @Override
    protected void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag);
        ContainerHelper.saveAllItems(tag, items);
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        items.clear();
        ContainerHelper.loadAllItems(tag, items);
        forgeStage = tag.getInt("forge_stage");
        // A forging motion never survives a reload; the client
        // only needs the stage for the slide-together display.
        if (level != null && !level.isClientSide) {
            forgeTicks = -1;
            strikerId = null;
            forgeStage = 0;
        }
    }

    @Override
    public CompoundTag getUpdateTag() {
        CompoundTag tag = super.getUpdateTag();
        ContainerHelper.saveAllItems(tag, items);
        tag.putInt("forge_stage", forgeStage);
        return tag;
    }

    @Nullable
    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    @Override
    public void setChanged() {
        super.setChanged();
        if (level != null && !level.isClientSide) {
            level.sendBlockUpdated(worldPosition, getBlockState(),
                    getBlockState(), 3);
        }
    }
}
