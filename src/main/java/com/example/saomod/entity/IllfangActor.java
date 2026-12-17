package com.example.saomod.entity;

import com.example.saomod.entity.illfang.IllfangFight;
import com.example.saomod.entity.illfang.IllfangFight.Hit;
import com.example.saomod.entity.illfang.IllfangFight.Input;
import com.example.saomod.entity.illfang.IllfangFight.Move;
import com.example.saomod.entity.illfang.IllfangFight.Pos;
import com.example.saomod.entity.illfang.IllfangFight.Rig;
import com.example.saomod.entity.illfang.IllfangFight.Step;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.core.animation.AnimatableManager;
import software.bernie.geckolib.core.animation.AnimationController;
import software.bernie.geckolib.core.animation.RawAnimation;
import software.bernie.geckolib.core.object.PlayState;

/**
 * fix526: shared wiring for the Illfang-01 actors (the boss and
 * his ruin kobold sentinels). The supplied IllfangFight logic
 * (package name only changed) decides move / facing / hits each
 * server tick; this class feeds it the visible players, applies
 * Step.requestedMove() with collision, facing and hit damage /
 * knockback, syncs rig + move + sequence for the GeckoLib clip,
 * and persists the fight snapshot in NBT.
 */
public interface IllfangActor extends GeoEntity {

    /** Synced rig ordinal (IllfangFight.Rig). */
    int getRigOrdinal();

    /** Synced move ordinal (IllfangFight.Move). */
    int getMoveOrdinal();

    /** Synced clip sequence; parity alternates controllers. */
    int getSeq();

    /** RawAnimation per rig/move, indexed [rig][move]. */
    static RawAnimation[][] buildAnims() {
        RawAnimation[][] anims =
                new RawAnimation[Rig.values().length][Move.values().length];
        for (Rig rig : Rig.values()) {
            for (Move move : Move.values()) {
                String clip = "animation." + rig.id + "."
                        + move.name().toLowerCase(java.util.Locale.ROOT);
                anims[rig.ordinal()][move.ordinal()] = move.neutral()
                        ? RawAnimation.begin().thenLoop(clip)
                        : RawAnimation.begin().thenPlay(clip);
            }
        }
        return anims;
    }

    RawAnimation[][] ANIMS = buildAnims();

    /**
     * Two controllers alternate by sequence parity so a repeated
     * clip (chop twice, a second sensha) restarts instead of
     * being treated as already playing. The rig switch
     * (discard -> draw) is a move change, so it restarts too.
     */
    static <T extends Mob & IllfangActor> void registerControllers(
            AnimatableManager.ControllerRegistrar controllers, T self) {
        for (int i = 0; i < 2; i++) {
            final int parity = i;
            controllers.add(new AnimationController<>(self,
                    "motion" + i, 2, state -> {
                        if ((self.getSeq() & 1) != parity) {
                            return PlayState.STOP;
                        }
                        state.setAndContinue(ANIMS[self.getRigOrdinal()]
                                [self.getMoveOrdinal()]);
                        return PlayState.CONTINUE;
                    }));
        }
    }

    /** Players the fight logic may see: alive, hostile-mode,
     *  within 48 blocks and with line of sight (specification). */
    static List<IllfangFight.Player> visiblePlayers(Mob self) {
        List<IllfangFight.Player> players = new ArrayList<>();
        if (!(self.level() instanceof ServerLevel server)) {
            return players;
        }
        for (Player p : server.players()) {
            if (p.isAlive() && !p.isCreative() && !p.isSpectator()
                    && p.distanceToSqr(self) < 48.0 * 48.0
                    && self.hasLineOfSight(p)) {
                players.add(new IllfangFight.Player(p.getUUID(),
                        new Pos(p.getX(), p.getY(), p.getZ())));
            }
        }
        return players;
    }

    /**
     * One server tick of the supplied fight logic: feed input,
     * apply facing + requestedMove (collision via move()) and
     * hit damage / knockback. Returns the Step for syncing.
     */
    static Step drive(Mob self, IllfangFight fight) {
        ServerLevel server = (ServerLevel) self.level();
        Step step = fight.tick(new Input(
                new Pos(self.getX(), self.getY(), self.getZ()),
                self.getHealth(), self.getMaxHealth(),
                self.onGround(), visiblePlayers(self)));
        Pos facing = step.facing();
        if (facing.horizontal() > 1.0e-6) {
            float yaw = (float) Math.toDegrees(
                    Math.atan2(-facing.x(), facing.z()));
            self.setYRot(yaw);
            self.setYBodyRot(yaw);
            self.setYHeadRot(yaw);
        }
        Pos delta = step.requestedMove();
        if (delta.horizontal() > 1.0e-9) {
            self.move(MoverType.SELF,
                    new Vec3(delta.x(), 0.0, delta.z()));
        }
        for (Hit hit : step.hits()) {
            Player victim = server.getPlayerByUUID(hit.player());
            if (victim == null || !victim.isAlive()
                    || victim.isCreative() || victim.isSpectator()) {
                continue;
            }
            if (victim.hurt(server.damageSources().mobAttack(self),
                    hit.damage())) {
                Vec3 dir = victim.position().subtract(self.position());
                if (dir.lengthSqr() > 0.01) {
                    victim.setDeltaMovement(dir.normalize()
                            .scale(hit.knockback() * 0.45)
                            .add(0, 0.35, 0));
                    victim.hurtMarked = true;
                }
                server.sendParticles(ParticleTypes.CRIT,
                        victim.getX(), victim.getY() + 1.0,
                        victim.getZ(), 16, 0.4, 0.4, 0.4, 0.1);
                server.playSound(null, victim.blockPosition(),
                        SoundEvents.PLAYER_ATTACK_SWEEP,
                        SoundSource.HOSTILE, 1.0F, 0.7F);
            }
        }
        return step;
    }

    /** Swing / draw sounds when a non-neutral clip starts. */
    static void playMoveSound(Mob self, Move move) {
        if (move.neutral()
                || !(self.level() instanceof ServerLevel server)) {
            return;
        }
        switch (move) {
            case DISCARD -> server.playSound(null, self.blockPosition(),
                    SoundEvents.ITEM_BREAK, SoundSource.HOSTILE,
                    1.2F, 0.6F);
            case DRAW -> server.playSound(null, self.blockPosition(),
                    SoundEvents.ARMOR_EQUIP_IRON, SoundSource.HOSTILE,
                    1.2F, 0.8F);
            case BLOCK -> server.playSound(null, self.blockPosition(),
                    SoundEvents.SHIELD_BLOCK, SoundSource.HOSTILE,
                    0.8F, 0.9F);
            default -> server.playSound(null, self.blockPosition(),
                    SoundEvents.PLAYER_ATTACK_SWEEP,
                    SoundSource.HOSTILE, 1.2F, 0.55F);
        }
    }

    // ---- snapshot persistence ------------------------------------

    String NBT_KEY = "SaoIllfangFight";

    static void saveSnapshot(CompoundTag tag, IllfangFight fight) {
        IllfangFight.Snapshot s = fight.snapshot();
        CompoundTag out = new CompoundTag();
        out.putInt("Slot", s.slot());
        out.putDouble("Threshold", s.threshold());
        out.putInt("Rig", s.rig().ordinal());
        out.putInt("Move", s.move().ordinal());
        out.putInt("Age", s.age());
        out.putDouble("FaceX", s.facing().x());
        out.putDouble("FaceZ", s.facing().z());
        out.putInt("SpawnMask", s.spawnMask());
        out.putInt("Recovery", s.recovery());
        out.putInt("SpinCD", s.spinCD());
        out.putInt("Pattern", s.pattern());
        out.putBoolean("Dead", s.dead());
        ListTag hit = new ListTag();
        for (java.util.UUID id : s.alreadyHit()) {
            hit.add(NbtUtils.createUUID(id));
        }
        out.put("AlreadyHit", hit);
        tag.put(NBT_KEY, out);
    }

    /** Restored fight, or null when no snapshot was saved. */
    static IllfangFight loadSnapshot(CompoundTag tag) {
        if (!tag.contains(NBT_KEY, Tag.TAG_COMPOUND)) {
            return null;
        }
        CompoundTag in = tag.getCompound(NBT_KEY);
        java.util.Set<java.util.UUID> hit = new java.util.HashSet<>();
        for (Tag t : in.getList("AlreadyHit", Tag.TAG_INT_ARRAY)) {
            hit.add(NbtUtils.loadUUID(t));
        }
        try {
            return IllfangFight.restore(new IllfangFight.Snapshot(
                    in.getInt("Slot"), in.getDouble("Threshold"),
                    Rig.values()[in.getInt("Rig")],
                    Move.values()[in.getInt("Move")],
                    in.getInt("Age"),
                    new Pos(in.getDouble("FaceX"), 0,
                            in.getDouble("FaceZ")),
                    in.getInt("SpawnMask"), in.getInt("Recovery"),
                    in.getInt("SpinCD"), in.getInt("Pattern"),
                    hit, in.getBoolean("Dead")));
        } catch (RuntimeException e) {
            return null; // corrupt snapshot: start a fresh fight
        }
    }

    /** Direction-to-source Pos for incomingMultiplier(). */
    static Pos directionTo(Entity self, Entity source) {
        if (source == null) {
            return Pos.ZERO;
        }
        return new Pos(source.getX() - self.getX(), 0,
                source.getZ() - self.getZ());
    }
}
