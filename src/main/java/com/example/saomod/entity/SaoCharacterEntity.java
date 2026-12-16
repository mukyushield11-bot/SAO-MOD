package com.example.saomod.entity;

import com.example.saomod.ModItems;
import com.example.saomod.ModSaopItems;
import com.example.saomod.ability.AbilityManager;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.RandomSource;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.CombatRules;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.NeutralMob;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.SpawnGroupData;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

/**
 * fix163: 中立MOB ヒースクリフ / ユウキ.
 *
 * <p>Both are neutral: they never pick a fight with a player, but
 * retaliate (and stay angry for a while, vanilla NeutralMob anger)
 * when attacked. Equipment is fixed and always worn:
 * ヒースクリフ = リベレイターの剣 + リベレイターの盾,
 * ユウキ = マクアフィテル.
 *
 * <p>Drops are guaranteed and exact: on death ヒースクリフ drops
 * one ザ・シード (fix511; リベレイター sword/shield do NOT drop,
 * user-confirmed 2026-12-16 -- their acquisition route is still
 * undecided), ユウキ drops one
 * マクアフィテル — always 100%, regardless of who/what killed them,
 * and ドロップ増加 (Looting) never adds more (the looting level
 * passed to {@link #dropCustomDeathLoot} is deliberately ignored and
 * the worn equipment itself has a 0% equipment-drop chance, so the
 * fixed drop is the only copy).
 */
public class SaoCharacterEntity extends PathfinderMob implements NeutralMob {

    public enum Kind { HEATHCLIFF, YUUKI, OBERON }

    private static final EntityDataAccessor<Integer> DATA_REMAINING_ANGER_TIME =
            SynchedEntityData.defineId(SaoCharacterEntity.class,
                    EntityDataSerializers.INT);

    private final Kind kind;
    @Nullable
    private UUID persistentAngerTarget;
    private int shieldBlockTicks;
    private int dashCooldown;
    // fix381: NPC sword skills. skillTicks < 0 = idle; otherwise the
    // elapsed ticks of the running skill (ユウキ マザーズ・ロザリオ /
    // ヒースクリフ ヴォーパルストライク), skillStep = next hit index.
    private int skillTicks = -1;
    private int skillStep;
    private int skillCooldown = 40;
    private int counterStanceTicks;
    private boolean counterNext = true;
    // fix396: オベイロン alternates 《重力魔法》 / 大剣の斬撃.
    private boolean gravityNext = true;
    private int incarnationMsgCooldown;
    private static final DustParticleOptions YUUKI_PURPLE =
            new DustParticleOptions(new Vector3f(0.72F, 0.35F, 1.0F), 1.4F);
    // マザーズ・ロザリオ 11連撃: 高速3突き→溜めて重い一撃→横ステップ
    // 6突き→跳躍して重い一突き (プレイヤー版 fix298 と同じ構成)。
    private static final int[] ROSARIO_TICKS =
            {0, 4, 8, 24, 36, 40, 44, 48, 52, 56, 72};
    private static final float[] ROSARIO_DAMAGE =
            {3.0F, 3.0F, 3.0F, 7.0F, 3.0F, 3.0F, 3.0F, 3.0F, 3.0F, 3.0F, 9.0F};

    public SaoCharacterEntity(EntityType<? extends PathfinderMob> type, Level level,
                              Kind kind) {
        super(type, level);
        this.kind = kind;
        equipFixedGear();
        // Weapons/shield never drop as equipment; the guaranteed fixed
        // drop in dropCustomDeathLoot is the only one.
        for (EquipmentSlot slot : EquipmentSlot.values()) {
            setDropChance(slot, 0.0F);
        }
        setCanPickUpLoot(false);
    }

    public Kind kind() {
        return kind;
    }

    public static AttributeSupplier.Builder attributes(double health, double attack,
                                                        double speed, double armor,
                                                        double toughness,
                                                        double knockbackResist) {
        return Mob.createMobAttributes()
                .add(Attributes.MAX_HEALTH, health)
                .add(Attributes.ATTACK_DAMAGE, attack)
                .add(Attributes.MOVEMENT_SPEED, speed)
                .add(Attributes.ARMOR, armor)
                .add(Attributes.ARMOR_TOUGHNESS, toughness)
                .add(Attributes.FOLLOW_RANGE, 40.0)
                .add(Attributes.KNOCKBACK_RESISTANCE, knockbackResist);
    }

    /** fix381: 既存ワールドに居る個体にも新ステータスを反映する
     *  (属性の基礎値はセーブに残るため)。HPは割合を保つ。 */
    private void applyStats() {
        // fix402: オベイロン = 攻撃・HP・防御が強く、素早さは遅い。
        double health = switch (kind) {
            case HEATHCLIFF -> 600.0;
            case YUUKI -> 400.0;
            case OBERON -> 1600.0;
        };
        double ratio = getMaxHealth() > 0
                ? getHealth() / getMaxHealth() : 1.0;
        setBase(Attributes.MAX_HEALTH, health);
        setBase(Attributes.ATTACK_DAMAGE, switch (kind) {
            case HEATHCLIFF -> 22.0;
            case YUUKI -> 18.0;
            case OBERON -> 28.0;
        });
        setBase(Attributes.MOVEMENT_SPEED, switch (kind) {
            case HEATHCLIFF -> 0.32;
            case YUUKI -> 0.46;
            case OBERON -> 0.24;
        });
        setBase(Attributes.ARMOR, switch (kind) {
            case HEATHCLIFF -> 16.0;
            case YUUKI -> 6.0;
            case OBERON -> 18.0;
        });
        setBase(Attributes.ARMOR_TOUGHNESS, switch (kind) {
            case HEATHCLIFF -> 8.0;
            case YUUKI -> 2.0;
            case OBERON -> 8.0;
        });
        setBase(Attributes.KNOCKBACK_RESISTANCE, switch (kind) {
            case HEATHCLIFF -> 0.8;
            case YUUKI -> 0.4;
            case OBERON -> 1.0;
        });
        setHealth((float) Math.max(1.0, health * ratio));
    }

    private void setBase(net.minecraft.world.entity.ai.attributes.Attribute attr,
                         double value) {
        var instance = getAttribute(attr);
        if (instance != null) {
            instance.setBaseValue(value);
        }
    }

    /** Fixed gear, (re)applied on construction and spawn finalisation
     *  so it is present however the mob was summoned. */
    private void equipFixedGear() {
        if (kind == Kind.HEATHCLIFF) {
            setItemSlot(EquipmentSlot.MAINHAND,
                    new ItemStack(ModSaopItems.LIBERATOR_SWORD.get()));
            setItemSlot(EquipmentSlot.OFFHAND,
                    new ItemStack(ModSaopItems.LIBERATOR_SHIELD.get()));
        } else if (kind == Kind.YUUKI) {
            setItemSlot(EquipmentSlot.MAINHAND,
                    new ItemStack(ModSaopItems.MACUAHUITL.get()));
            setItemSlot(EquipmentSlot.OFFHAND, ItemStack.EMPTY);
        } else {
            // fix400: オベイロンはユニーク剣エクスキャリバーを構える
            // (倒すとドロップする)。
            setItemSlot(EquipmentSlot.MAINHAND,
                    new ItemStack(ModSaopItems.EXCALIBUR.get()));
            setItemSlot(EquipmentSlot.OFFHAND, ItemStack.EMPTY);
        }
    }

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
        goalSelector.addGoal(2, new MeleeAttackGoal(this, 1.15, true));
        goalSelector.addGoal(5, new WaterAvoidingRandomStrollGoal(this, 0.7));
        goalSelector.addGoal(6, new LookAtPlayerGoal(this, Player.class, 8.0F));
        goalSelector.addGoal(7, new RandomLookAroundGoal(this));
        // Neutral: only fight back. HurtByTargetGoal makes the attacker
        // the target; the anger timer keeps them hostile for a while
        // even if line of sight is broken.
        targetSelector.addGoal(1, new HurtByTargetGoal(this));
        // fix396: オベイロンは敵対ボス — 近くのプレイヤーを常時狙う
        // (kind は super() 中は未設定なので述語で遅延判定する)。
        targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this,
                Player.class, 10, true, false,
                target -> kind == Kind.OBERON
                        && !(target instanceof Player p
                                && (p.isCreative() || p.isSpectator()))));
        targetSelector.addGoal(3, new NearestAttackableTargetGoal<>(this,
                Player.class, 10, true, false,
                target -> kind != Kind.OBERON && isAngryAt(target)));
    }

    @Nullable
    @Override
    public SpawnGroupData finalizeSpawn(ServerLevelAccessor level,
                                        DifficultyInstance difficulty,
                                        MobSpawnType spawnType,
                                        @Nullable SpawnGroupData spawnData,
                                        @Nullable CompoundTag dataTag) {
        SpawnGroupData result = super.finalizeSpawn(level, difficulty, spawnType,
                spawnData, dataTag);
        equipFixedGear();
        applyStats();
        if (kind != Kind.YUUKI) {
            // No natural spawn; once placed he stays.
            setPersistenceRequired();
        }
        return result;
    }

    /** fix511: ユウキ has no natural spawn any more. She is
     *  fixed at the Alfheim arrival plaza (SaoNpcPlacement);
     *  the old 妖精の森 natural spawn is abolished
     *  (user-confirmed: she does not wander the world). The
     *  biome-modifier data file stays but this predicate
     *  refuses every natural spawn. */
    public static boolean checkYuukiSpawn(EntityType<SaoCharacterEntity> type,
                                          ServerLevelAccessor level,
                                          MobSpawnType spawnType, BlockPos pos,
                                          RandomSource random) {
        return false;
    }

    @Override
    public void tick() {
        super.tick();
        if (level().isClientSide) {
            return;
        }
        updatePersistentAnger((ServerLevel) level(), true);
        if (shieldBlockTicks > 0 && --shieldBlockTicks == 0 && isUsingItem()) {
            stopUsingItem();
        }
        if (dashCooldown > 0) {
            dashCooldown--;
        }
        if (skillCooldown > 0) {
            skillCooldown--;
        }
        if (incarnationMsgCooldown > 0) {
            incarnationMsgCooldown--;
        }
        if (counterStanceTicks > 0 && --counterStanceTicks == 0
                && isUsingItem()) {
            stopUsingItem();
        }
        tickSwordSkill();
        // ユウキ: occasional dash-in when her target is a few blocks off.
        if (kind == Kind.YUUKI && skillTicks < 0 && dashCooldown == 0 && onGround()) {
            LivingEntity target = getTarget();
            if (target != null && target.isAlive()) {
                double distSq = distanceToSqr(target);
                if (distSq > 16.0 && distSq < 81.0) {
                    Vec3 dir = target.position().subtract(position())
                            .multiply(1.0, 0.0, 1.0).normalize();
                    setDeltaMovement(dir.x * 0.9, 0.42, dir.z * 0.9);
                    dashCooldown = 60;
                }
            }
        }
    }


    // ---- fix381: NPCソードスキル ----

    private void tickSwordSkill() {
        LivingEntity target = getTarget();
        if (skillTicks >= 0) {
            if (target == null || !target.isAlive()
                    || distanceToSqr(target) > 400.0) {
                skillTicks = -1;
                return;
            }
            getNavigation().stop();
            faceTarget(target);
            if (kind == Kind.YUUKI) {
                tickRosario(target);
            } else if (kind == Kind.OBERON) {
                tickOberonSkill(target);
            } else {
                tickVorpalStrike(target);
            }
            return;
        }
        if (target == null || !target.isAlive() || skillCooldown > 0
                || counterStanceTicks > 0) {
            return;
        }
        double distSq = distanceToSqr(target);
        if (kind == Kind.OBERON) {
            // 《重力魔法》とエクスキャリバーの斬撃を交互に使う。
            if (distSq < 256.0) {
                startSkill(target, gravityNext
                        ? "オベイロン 《重力魔法》"
                        : "オベイロン 《エクスキャリバー》");
            }
        } else if (kind == Kind.YUUKI) {
            // マザーズ・ロザリオ: 14m以内で発動、突きごとに踏み込む。
            if (distSq < 196.0) {
                startSkill(target, "ユウキ 《マザーズ・ロザリオ》");
            }
        } else if (counterNext) {
            // 神聖剣: 盾を構えるカウンター状態 (6秒)。
            if (distSq < 100.0) {
                counterNext = false;
                counterStanceTicks = 120;
                skillCooldown = 16 * 20;
                startUsingItem(InteractionHand.OFF_HAND);
                announce(target, "ヒースクリフ 《神聖剣》");
                playSound(SoundEvents.SHIELD_BLOCK, 1.0F, 0.7F);
                particles(ParticleTypes.END_ROD, 24, 0.6);
            }
        } else if (distSq > 9.0 && distSq < 225.0) {
            // ヴォーパルストライク: 間合いから一気に斬り込む。
            counterNext = true;
            startSkill(target, "ヒースクリフ 《ヴォーパルストライク》");
        }
    }

    private void startSkill(LivingEntity target, String name) {
        skillTicks = 0;
        skillStep = 0;
        skillCooldown = kind == Kind.YUUKI ? 14 * 20
                : kind == Kind.OBERON
                        ? (getHealth() < getMaxHealth() * 0.5F ? 8 : 11) * 20
                        : 12 * 20;
        announce(target, name);
        playSound(SoundEvents.PLAYER_ATTACK_SWEEP, 1.0F, 1.5F);
    }

    private void announce(LivingEntity target, String text) {
        if (target instanceof ServerPlayer player) {
            player.displayClientMessage(Component.literal(text), true);
        }
    }

    private void faceTarget(LivingEntity target) {
        Vec3 to = target.position().subtract(position());
        setYRot((float) Math.toDegrees(Math.atan2(-to.x, to.z)));
        yBodyRot = getYRot();
        yHeadRot = getYRot();
    }

    private void tickRosario(LivingEntity target) {
        while (skillStep < ROSARIO_TICKS.length
                && skillTicks >= ROSARIO_TICKS[skillStep]) {
            int step = skillStep++;
            // 横ステップ (5〜10撃目) は少し横にずれながら突く。
            Vec3 dir = target.position().subtract(position())
                    .multiply(1.0, 0.0, 1.0);
            double dist = dir.length();
            if (dist > 0.01) {
                dir = dir.normalize();
                Vec3 side = new Vec3(-dir.z, 0.0, dir.x)
                        .scale(step >= 4 && step <= 9 ? 0.35 : 0.0);
                double dash = dist > 2.2 ? Math.min(0.85, (dist - 1.6) * 0.45) : 0.0;
                double vy = step == 10 && onGround() ? 0.45
                        : getDeltaMovement().y;
                setDeltaMovement(dir.x * dash + side.x, vy,
                        dir.z * dash + side.z);
            }
            swing(InteractionHand.MAIN_HAND);
            playSound(SoundEvents.PLAYER_ATTACK_SWEEP, 0.9F,
                    1.4F + step * 0.04F);
            if (distanceToSqr(target) < 16.0) {
                target.invulnerableTime = 0;
                target.hurt(damageSources().mobAttack(this),
                        ROSARIO_DAMAGE[step]);
            }
            particles(YUUKI_PURPLE, 10, 0.5);
        }
        skillTicks++;
        if (skillStep >= ROSARIO_TICKS.length
                && skillTicks > ROSARIO_TICKS[ROSARIO_TICKS.length - 1] + 8) {
            skillTicks = -1;
        }
    }

    private void tickVorpalStrike(LivingEntity target) {
        if (skillTicks == 6) {
            Vec3 dir = target.position().subtract(position())
                    .multiply(1.0, 0.0, 1.0).normalize();
            setDeltaMovement(dir.x * 1.1, 0.32, dir.z * 1.1);
            playSound(SoundEvents.PLAYER_ATTACK_STRONG, 1.0F, 0.8F);
        }
        if (skillTicks == 12) {
            swing(InteractionHand.MAIN_HAND);
            particles(ParticleTypes.SWEEP_ATTACK, 6, 0.8);
            if (distanceToSqr(target) < 20.25) {
                target.invulnerableTime = 0;
                target.hurt(damageSources().mobAttack(this), 18.0F);
                Vec3 dir = target.position().subtract(position())
                        .multiply(1.0, 0.0, 1.0).normalize();
                target.push(dir.x * 0.9, 0.35, dir.z * 0.9);
            }
        }
        skillTicks++;
        if (skillTicks > 20) {
            skillTicks = -1;
        }
    }

    /** fix396: オベイロン — 《重力魔法》は周囲のプレイヤーを
     *  引き寄せて鈍足+ダメージ、大剣の斬撃は踏み込んで重い一撃。
     *  HP半分以下で発動間隔が短くなる。数値は仮。 */
    private void tickOberonSkill(LivingEntity target) {
        if (gravityNext) {
            if (skillTicks == 10) {
                playSound(SoundEvents.ILLUSIONER_CAST_SPELL, 1.2F, 0.6F);
                particles(ParticleTypes.PORTAL, 80, 2.2);
                particles(ParticleTypes.END_ROD, 30, 1.6);
                if (level() instanceof ServerLevel server) {
                    for (ServerPlayer player : server.getEntitiesOfClass(
                            ServerPlayer.class,
                            getBoundingBox().inflate(16.0),
                            p -> p.isAlive() && !p.isCreative()
                                    && !p.isSpectator())) {
                        Vec3 pull = position().subtract(player.position())
                                .multiply(1.0, 0.0, 1.0);
                        if (pull.lengthSqr() > 0.01) {
                            pull = pull.normalize().scale(0.85);
                            player.setDeltaMovement(pull.x, -0.45, pull.z);
                            player.hurtMarked = true;
                        }
                        player.addEffect(new net.minecraft.world.effect
                                .MobEffectInstance(net.minecraft.world.effect
                                        .MobEffects.MOVEMENT_SLOWDOWN,
                                        70, 2));
                        player.invulnerableTime = 0;
                        player.hurt(damageSources().mobAttack(this), 10.0F);
                    }
                }
            }
        } else {
            if (skillTicks == 6) {
                Vec3 dir = target.position().subtract(position())
                        .multiply(1.0, 0.0, 1.0).normalize();
                setDeltaMovement(dir.x * 1.15, 0.34, dir.z * 1.15);
                playSound(SoundEvents.PLAYER_ATTACK_STRONG, 1.1F, 0.7F);
            }
            if (skillTicks == 13) {
                swing(InteractionHand.MAIN_HAND);
                particles(ParticleTypes.SWEEP_ATTACK, 10, 1.1);
                particles(ParticleTypes.END_ROD, 20, 0.9);
                if (distanceToSqr(target) < 25.0) {
                    target.invulnerableTime = 0;
                    target.hurt(damageSources().mobAttack(this), 32.0F);
                    Vec3 dir = target.position().subtract(position())
                            .multiply(1.0, 0.0, 1.0).normalize();
                    target.push(dir.x * 1.1, 0.4, dir.z * 1.1);
                }
            }
        }
        skillTicks++;
        if (skillTicks > 24) {
            skillTicks = -1;
            gravityNext = !gravityNext;
        }
    }

    private void particles(net.minecraft.core.particles.ParticleOptions particle,
                           int count, double spread) {
        if (level() instanceof ServerLevel server) {
            server.sendParticles(particle, getX(), getY() + 1.2, getZ(),
                    count, spread, 0.6, spread, 0.02);
        }
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        // fix381/fix402/fix404: ヒースクリフとオベイロンは心意状態の
        // プレイヤーにしか殺せない (/kill・奈落とクリエイティブは
        // テスト用に例外)。下限はオベイロンがHP1、ヒースクリフは
        // HP半分+1 (黄色ゲージにならないよう半分より少し上) で、
        // 心意でない攻撃ではそこから下へ削れない。
        if ((kind == Kind.HEATHCLIFF || kind == Kind.OBERON)
                && !level().isClientSide
                && !source.is(net.minecraft.tags.DamageTypeTags
                        .BYPASSES_INVULNERABILITY)) {
            boolean canKill = source.getEntity() instanceof ServerPlayer player
                    && (player.isCreative()
                            || AbilityManager.isIncarnationActive(player));
            if (!canKill) {
                float floor = kind == Kind.HEATHCLIFF
                        ? getMaxHealth() * 0.5F + 1.0F : 1.0F;
                float afterArmor = CombatRules.getDamageAfterAbsorb(amount,
                        (float) getArmorValue(),
                        (float) getAttributeValue(
                                Attributes.ARMOR_TOUGHNESS));
                if (afterArmor >= getHealth() - floor) {
                    if (getHealth() <= floor + 0.01F) {
                        incarnationGuardNotice(source);
                        return false;
                    }
                    amount *= (getHealth() - floor) / afterArmor;
                    incarnationGuardNotice(source);
                }
            }
        }
        // fix381: 神聖剣カウンター状態中は正面の攻撃を無効化して反撃。
        if (kind == Kind.HEATHCLIFF && counterStanceTicks > 0
                && !level().isClientSide
                && source.getEntity() instanceof LivingEntity attacker
                && attacker != this) {
            Vec3 toAttacker = attacker.position().subtract(position())
                    .multiply(1.0, 0.0, 1.0);
            Vec3 facing = getLookAngle().multiply(1.0, 0.0, 1.0);
            if (toAttacker.lengthSqr() > 0.01 && facing.lengthSqr() > 0.01
                    && toAttacker.normalize().dot(facing.normalize()) > 0.0) {
                playSound(SoundEvents.SHIELD_BLOCK, 1.0F, 0.8F);
                swing(InteractionHand.MAIN_HAND);
                particles(ParticleTypes.END_ROD, 16, 0.6);
                attacker.invulnerableTime = 0;
                attacker.hurt(damageSources().mobAttack(this), 10.0F);
                Vec3 dir = toAttacker.normalize();
                attacker.push(dir.x * 0.8, 0.3, dir.z * 0.8);
                setPersistentAngerTarget(attacker.getUUID());
                startPersistentAngerTimer();
                setTarget(attacker);
                return false;
            }
        }
        // ヒースクリフ: sometimes blocks a frontal hit with the shield.
        if (kind == Kind.HEATHCLIFF && !level().isClientSide
                && !source.is(net.minecraft.tags.DamageTypeTags.BYPASSES_SHIELD)
                && source.getEntity() instanceof LivingEntity attacker
                && attacker != this && random.nextFloat() < 0.35F) {
            Vec3 toAttacker = attacker.position().subtract(position())
                    .multiply(1.0, 0.0, 1.0);
            Vec3 facing = getLookAngle().multiply(1.0, 0.0, 1.0);
            if (toAttacker.lengthSqr() > 0.01 && facing.lengthSqr() > 0.01
                    && toAttacker.normalize().dot(facing.normalize()) > 0.0) {
                startUsingItem(net.minecraft.world.InteractionHand.OFF_HAND);
                shieldBlockTicks = 12;
                playSound(SoundEvents.SHIELD_BLOCK, 1.0F, 1.0F);
                amount *= 0.2F;
            }
        }
        boolean hurt = super.hurt(source, amount);
        if (hurt && source.getEntity() instanceof LivingEntity attacker) {
            setPersistentAngerTarget(attacker.getUUID());
            startPersistentAngerTimer();
            setTarget(attacker);
        }
        return hurt;
    }


    private void incarnationGuardNotice(DamageSource source) {
        particles(ParticleTypes.END_ROD, 20, 0.7);
        playSound(SoundEvents.SHIELD_BLOCK, 1.0F, 1.8F);
        if (incarnationMsgCooldown == 0
                && source.getEntity() instanceof ServerPlayer player) {
            incarnationMsgCooldown = 40;
            player.displayClientMessage(Component.literal(
                    kind == Kind.OBERON
                            ? "オベイロンは心意状態でなければ倒せない"
                            : "ヒースクリフは心意状態でなければHP半分以下に削れない"),
                    true);
        }
    }

    @Override
    protected void dropCustomDeathLoot(DamageSource source, int looting,
                                       boolean recentlyHit) {
        super.dropCustomDeathLoot(source, looting, recentlyHit);
        // Guaranteed exact drops. Looting (ドロップ増加) intentionally
        // has no effect, and recentlyHit is ignored so the drop happens
        // even when killed by the environment / another mob.
        if (kind == Kind.HEATHCLIFF) {
            // fix511: ザ・シード only. The final duel is a
            // later stage; until then any ヒースクリフ kill
            // is the drop hook (placeholder access).
            spawnAtLocation(new ItemStack(
                    com.example.saomod.ModItems.THE_SEED.get()));
        } else if (kind == Kind.YUUKI) {
            spawnAtLocation(new ItemStack(ModSaopItems.MACUAHUITL.get()));
        } else {
            // fix400: オベイロンはエクスキャリバーを落とす。
            // fix405: SAコアはボスドロップから削除。
            spawnAtLocation(new ItemStack(ModSaopItems.EXCALIBUR.get()));
        }
    }

    @Override
    public boolean removeWhenFarAway(double distanceToClosestPlayer) {
        // ヒースクリフ never despawns; fix511: ユウキ is the
        // fixed Alfheim plaza NPC (named + persistent there),
        // so she never despawns either. An unnamed summoned
        // copy still despawns like a normal creature.
        return kind == Kind.YUUKI && !hasCustomName();
    }

    // ---- NeutralMob anger plumbing (vanilla pattern) ----

    @Override
    protected void defineSynchedData() {
        super.defineSynchedData();
        entityData.define(DATA_REMAINING_ANGER_TIME, 0);
    }

    @Override
    public int getRemainingPersistentAngerTime() {
        return entityData.get(DATA_REMAINING_ANGER_TIME);
    }

    @Override
    public void setRemainingPersistentAngerTime(int time) {
        entityData.set(DATA_REMAINING_ANGER_TIME, time);
    }

    @Nullable
    @Override
    public UUID getPersistentAngerTarget() {
        return persistentAngerTarget;
    }

    @Override
    public void setPersistentAngerTarget(@Nullable UUID target) {
        persistentAngerTarget = target;
    }

    @Override
    public void startPersistentAngerTimer() {
        setRemainingPersistentAngerTime(400 + random.nextInt(400));
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        addPersistentAngerSaveData(tag);
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        readPersistentAngerSaveData(level(), tag);
        // Gear is fixed; restore it even if an old save lost it.
        equipFixedGear();
        applyStats();
    }

    // ---- Sounds (placeholder: villager-ish / player hurt) ----

    @Nullable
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
