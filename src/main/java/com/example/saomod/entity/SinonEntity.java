package com.example.saomod.entity;

import com.example.saomod.ModItems;
import com.example.saomod.ggo.GgoCustomize;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/**
 * fix269: 特殊NPC シノン. She stands by the merchants of the
 * 総督府 (SBC Glocken) with her ヘカートⅡ; talking to her
 * (right-click) unlocks GGOカスタマイズ for that player
 * ({@link GgoCustomize}). Peaceful and invulnerable, never
 * despawns. Placement is ensured by GgoCustomize.onPlayerTick so
 * already-generated cities get her too.
 */
public class SinonEntity extends PathfinderMob {

    public SinonEntity(EntityType<? extends PathfinderMob> type,
                       Level level) {
        super(type, level);
        setInvulnerable(true);
        setPersistenceRequired();
        setCanPickUpLoot(false);
        setItemSlot(EquipmentSlot.MAINHAND,
                new ItemStack(ModItems.HECATE_II.get()));
        setDropChance(EquipmentSlot.MAINHAND, 0.0F);
    }

    public static AttributeSupplier.Builder attributes() {
        return Mob.createMobAttributes()
                .add(Attributes.MAX_HEALTH, 40.0)
                .add(Attributes.MOVEMENT_SPEED, 0.28)
                .add(Attributes.FOLLOW_RANGE, 32.0)
                .add(Attributes.KNOCKBACK_RESISTANCE, 1.0);
    }

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
        goalSelector.addGoal(6,
                new LookAtPlayerGoal(this, Player.class, 10.0F));
        goalSelector.addGoal(7, new RandomLookAroundGoal(this));
    }

    @Override
    public InteractionResult mobInteract(Player player,
                                         InteractionHand hand) {
        if (level().isClientSide) {
            return InteractionResult.SUCCESS;
        }
        if (player instanceof ServerPlayer serverPlayer) {
            getLookControl().setLookAt(player, 30.0F, 30.0F);
            if (GgoCustomize.hasUnlocked(serverPlayer)) {
                serverPlayer.sendSystemMessage(Component.literal(
                        "シノン「カスタマイズの調子はどう？"
                                + "アタッチメントも強化も、"
                                + "EメニューのCustomizeからいつでもできるよ」"));
            } else {
                serverPlayer.sendSystemMessage(Component.literal(
                        "シノン「あんたもGGOに来たんだ。"
                                + "銃のカスタマイズ、教えてあげる。"
                                + "アタッチメントの付け替えも強化も、"
                                + "これでできるようになるよ」"));
                GgoCustomize.unlock(serverPlayer);
                if (level() instanceof ServerLevel serverLevel) {
                    serverLevel.sendParticles(ParticleTypes.HAPPY_VILLAGER,
                            getX(), getY() + 1.8, getZ(),
                            12, 0.4, 0.3, 0.4, 0.0);
                }
            }
            playSound(SoundEvents.VILLAGER_YES, 0.8F, 1.3F);
        }
        return InteractionResult.CONSUME;
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        return false;
    }

    @Override
    public boolean removeWhenFarAway(double distanceToClosestPlayer) {
        return false;
    }

    @Override
    protected SoundEvent getAmbientSound() {
        return null;
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return SoundEvents.PLAYER_HURT;
    }

    @Override
    protected SoundEvent getDeathSound() {
        return SoundEvents.PLAYER_DEATH;
    }
}
