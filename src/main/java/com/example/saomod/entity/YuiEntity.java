package com.example.saomod.entity;

import com.example.saomod.network.ModNetwork;
import com.example.saomod.race.FairyRace;
import com.example.saomod.race.RaceManager;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraftforge.network.PacketDistributor;

/**
 * fix165: 特殊NPC ユイ. She lives in the 妖精の森 (fairy forest biome,
 * which also contains the 妖精の村) and is the one who grants a fairy
 * race + wings: right-click to talk and the race selection UI opens;
 * choosing a race there gives the wings (RaceManager.select).
 *
 * <p>Peaceful and invulnerable, never despawns once present. Natural
 * spawns are capped to one ユイ per wide area (spawn predicate), so
 * the village / forest cannot fill up with copies.
 */
public class YuiEntity extends PathfinderMob {

    public YuiEntity(EntityType<? extends PathfinderMob> type, Level level) {
        super(type, level);
        setInvulnerable(true);
        setPersistenceRequired();
        setCanPickUpLoot(false);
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
        goalSelector.addGoal(5, new WaterAvoidingRandomStrollGoal(this, 0.6));
        goalSelector.addGoal(6, new LookAtPlayerGoal(this, Player.class, 10.0F));
        goalSelector.addGoal(7, new RandomLookAroundGoal(this));
    }

    /** Natural spawn: ground + daylight, and no other ユイ nearby. */
    public static boolean checkSpawn(EntityType<YuiEntity> type,
                                     ServerLevelAccessor level,
                                     MobSpawnType spawnType, BlockPos pos,
                                     RandomSource random) {
        if (!Mob.checkMobSpawnRules(type, level, spawnType, pos, random)
                || level.getRawBrightness(pos, 0) <= 8) {
            return false;
        }
        // One ユイ per area: she is a named NPC, not a mob population.
        return level.getEntitiesOfClass(YuiEntity.class,
                new net.minecraft.world.phys.AABB(pos).inflate(96.0),
                e -> e.isAlive()).isEmpty();
    }

    @Override
    public InteractionResult mobInteract(Player player, InteractionHand hand) {
        if (level().isClientSide) {
            return InteractionResult.SUCCESS;
        }
        if (player instanceof ServerPlayer serverPlayer) {
            // Face the player and talk: race selection = wings granted.
            getLookControl().setLookAt(player, 30.0F, 30.0F);
            FairyRace current = RaceManager.raceOf(serverPlayer);
            if (current == null) {
                serverPlayer.sendSystemMessage(Component.literal(
                        "ユイ「こんにちは！ わたしはユイ。妖精の種族を選ぶと、羽をあげるよ」"));
            } else {
                serverPlayer.sendSystemMessage(Component.literal(
                        "ユイ「いまは" + current.title + " " + current.displayName
                                + "だね。羽はLv." + RaceManager.wingLevel(serverPlayer)
                                + "。種族を変えたくなったら選んでね」"));
            }
            ModNetwork.CHANNEL.send(
                    PacketDistributor.PLAYER.with(() -> serverPlayer),
                    new ModNetwork.OpenRaceSelectPacket());
            if (level() instanceof ServerLevel serverLevel) {
                serverLevel.sendParticles(ParticleTypes.HEART,
                        getX(), getY() + 1.6, getZ(), 5, 0.3, 0.2, 0.3, 0.0);
            }
            playSound(SoundEvents.VILLAGER_YES, 0.8F, 1.4F);
        }
        return InteractionResult.CONSUME;
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        // Special NPC: nothing hurts her (void / kill command aside,
        // which bypass through invulnerability checks in vanilla).
        return false;
    }

    @Override
    public boolean removeWhenFarAway(double distanceToClosestPlayer) {
        return false;
    }

    @Override
    public void tick() {
        super.tick();
        if (!level().isClientSide && tickCount % 40 == 0
                && level() instanceof ServerLevel serverLevel) {
            serverLevel.sendParticles(ParticleTypes.END_ROD,
                    getX(), getY() + 1.0, getZ(), 2, 0.4, 0.5, 0.4, 0.005);
        }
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
