package com.example.saomod.ability;

import com.example.saomod.SaoMod;
import com.example.saomod.entity.BossEntity;
import com.example.saomod.entity.FieldMobEntity;
import com.example.saomod.entity.InsectMobEntity;
import com.example.saomod.entity.MammalMobEntity;
import com.example.saomod.entity.SlimeMobEntity;
import com.example.saomod.guild.GuildData;
import com.example.saomod.mobkit.KitMobs;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.animal.WaterAnimal;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.entity.living.LivingChangeTargetEvent;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.event.entity.living.LivingDropsEvent;
import net.minecraftforge.event.entity.living.LivingEvent;
import net.minecraftforge.event.entity.living.LivingHurtEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/**
 * fix433: テイム (使い魔) + スイッチ.
 *
 * <p>テイム: SAOのビーストテイマー式。獣系モンスターに食料を
 * 右クリックで与えると確率で使い魔になる (HPが減っているほど、
 * 食料が良いほど成功率UP。ボス・亜人・アンデッド等は不可、
 * ネームドは低確率)。使い魔は1人1体までで、追従して所有者の
 * 標的／所有者を狙う敵と戦い、近くにいると所有者を少し回復する。
 * 所有者が右クリックで待機⇔追従、食料で回復、スニーク+右クリック
 * で解放。味方からは無傷で、ドロップも出ない。死ぬと戻らない。
 *
 * <p>スイッチ: SAOのスイッチ式。チームメンバー (同じギルド優先)
 * 同士で、ボスから離れる動作をしているプレイヤーがHキーで叫ぶと、
 * ボスに近づく動作をしているメンバーと交代する。離れる側は大きく
 * 距離を取って下がり、近づく側はボスへ跳び込んで次の一撃が1.5倍。
 * ボスが攻撃中なら受け流してカウンターが入る (攻撃直後の1秒以内に
 * 被弾した場合も受け流し)。ソロでは自分の使い魔とも可。
 * クールダウン8秒。数値は仮。
 */
@Mod.EventBusSubscriber(modid = SaoMod.MOD_ID)
public final class TameSwitchManager {

    public static final String OWNER_TAG = "saomod_familiar_owner";
    private static final String SITTING_TAG = "saomod_familiar_sitting";
    private static final String FAMILIAR_TAG = "saomod_familiar";
    private static final String TRY_COOLDOWN_TAG = "saomod_tame_try_tick";

    private static final int SWITCH_COOLDOWN_TICKS = 160; // 8s
    private static final int SWITCH_WINDOW_TICKS = 60;    // 3s
    private static final double SWITCH_RANGE = 16.0;

    private record SwitchWindow(UUID partnerId, UUID callerId, long expiry,
            long parryUntil) {}
    private static final Map<UUID, SwitchWindow> SWITCH_WINDOWS =
            new HashMap<>();
    private static final Map<UUID, Long> SWITCH_COOLDOWNS = new HashMap<>();
    // fix433: recent movement per player (for switch direction
    // checks): sample position every 6 ticks, keep the delta.
    private record MoveSample(Vec3 pos, long tick) {}
    private static final Map<UUID, MoveSample> MOVE_SAMPLES =
            new HashMap<>();
    private static final Map<UUID, Vec3> MOVE_VECS = new HashMap<>();

    private TameSwitchManager() {}

    // ------------------------------------------------------------ helpers

    public static boolean isFamiliar(LivingEntity e) {
        return e.getPersistentData().hasUUID(OWNER_TAG);
    }

    public static UUID familiarOwner(LivingEntity e) {
        return isFamiliar(e)
                ? e.getPersistentData().getUUID(OWNER_TAG) : null;
    }

    private static boolean isSitting(Mob mob) {
        return mob.getPersistentData().getBoolean(SITTING_TAG);
    }

    private static void message(Player player, String text,
                                ChatFormatting color) {
        player.displayClientMessage(
                Component.literal(text).withStyle(color), true);
    }

    /** Base tame chance by kind, or -1 when not tameable at all. */
    private static double baseChance(Mob mob) {
        if (mob instanceof BossEntity
                || mob instanceof TamableAnimal) {
            return -1;
        }
        if (mob instanceof KitMobs.Creature kit) {
            if (kit.isFloorBoss() || kit.spec() == null) {
                return -1;
            }
            return switch (kit.spec().category()) {
                case "獣・哺乳類" -> 0.35;
                case "鳥・飛行生物", "爬虫類・両生類",
                        "水棲生物" -> 0.30;
                case "スライム" -> 0.25;
                case "昆虫・節足動物" -> 0.20;
                case "ドラゴン", "神獣・天使" -> 0.08;
                default -> -1; // 亜人/アンデッド/悪魔/ゴーレム/植物/精霊/擬態
            };
        }
        if (mob instanceof FieldMobEntity field) {
            return field.isKobold() ? -1 : 0.35;
        }
        if (mob instanceof MammalMobEntity) {
            return 0.35;
        }
        if (mob instanceof InsectMobEntity) {
            return 0.20;
        }
        if (mob instanceof SlimeMobEntity) {
            return 0.25;
        }
        if (mob instanceof Animal || mob instanceof WaterAnimal) {
            return 0.40;
        }
        return -1;
    }

    /** Named / high-tier individuals resist taming. */
    private static double tierFactor(Mob mob) {
        int tier = -1;
        if (mob instanceof KitMobs.Creature kit && kit.spec() != null) {
            tier = kit.spec().variant();
        } else if (mob instanceof MammalMobEntity mammal) {
            tier = mammal.kind().tier();
        } else if (mob instanceof InsectMobEntity insect) {
            tier = insect.kind().tier();
        } else if (mob instanceof SlimeMobEntity slime) {
            tier = slime.kind().tier();
        } else if (mob instanceof FieldMobEntity field) {
            tier = switch (field.kind()) {
                case RED_FANG_RUGUL, GRADO_FOREST_TYRANT,
                        GOLDEN_RABBIT -> 3;
                case FROST_WOLF, ARMORED_BOAR, BLADE_RABBIT -> 2;
                case NIGHT_WOLF, FLAME_BOAR, SNOW_RABBIT -> 1;
                default -> 0;
            };
        }
        return switch (tier) {
            case 3 -> 0.25;
            case 2 -> 0.60;
            case 1 -> 0.85;
            default -> 1.0;
        };
    }

    private static boolean isFood(ItemStack stack) {
        return stack.getItem().isEdible();
    }

    private static double foodFactor(ItemStack stack) {
        if (stack.is(Items.GOLDEN_APPLE)
                || stack.is(Items.ENCHANTED_GOLDEN_APPLE)
                || stack.is(Items.GOLDEN_CARROT)) {
            return 1.8;
        }
        var food = stack.getItem().getFoodProperties();
        if (food != null && food.isMeat()) {
            return food.getNutrition() >= 6 ? 1.4 : 1.15;
        }
        return 1.0;
    }

    private static String displayName(Mob mob) {
        if (mob instanceof KitMobs.Creature kit && kit.spec() != null) {
            return kit.spec().name();
        }
        return mob.getName().getString();
    }

    // ------------------------------------------------------------ taming

    @SubscribeEvent
    public static void onEntityInteract(
            PlayerInteractEvent.EntityInteract event) {
        if (!(event.getEntity() instanceof ServerPlayer player)
                || !(event.getTarget() instanceof Mob mob)) {
            return;
        }
        ItemStack stack = event.getItemStack();
        if (isFamiliar(mob)) {
            if (!player.getUUID().equals(familiarOwner(mob))) {
                return;
            }
            // Owner interaction: sneak = release, food = heal,
            // plain right-click = sit / follow toggle.
            event.setCanceled(true);
            event.setCancellationResult(InteractionResult.SUCCESS);
            if (player.isShiftKeyDown()) {
                release(player, mob);
            } else if (isFood(stack)
                    && mob.getHealth() < mob.getMaxHealth()) {
                float heal = Math.max(2.0F, mob.getMaxHealth() * 0.15F);
                mob.heal(heal);
                consume(player, stack);
                hearts(mob, 5);
                message(player, displayName(mob) + " を回復した",
                        ChatFormatting.GREEN);
            } else {
                boolean sitting = !isSitting(mob);
                mob.getPersistentData().putBoolean(SITTING_TAG, sitting);
                mob.setTarget(null);
                mob.getNavigation().stop();
                message(player, displayName(mob)
                        + (sitting ? "：待機" : "：追従"),
                        ChatFormatting.GREEN);
            }
            return;
        }
        double base = baseChance(mob);
        if (base < 0 || !isFood(stack)) {
            return;
        }
        event.setCanceled(true);
        event.setCancellationResult(InteractionResult.SUCCESS);
        if (player.getPersistentData().hasUUID(FAMILIAR_TAG)) {
            message(player, "使い魔は1体まで（スニーク+右クリックで解放）",
                    ChatFormatting.RED);
            return;
        }
        long now = player.level().getGameTime();
        if (now < mob.getPersistentData().getLong(TRY_COOLDOWN_TAG)) {
            return; // no spam-feeding
        }
        mob.getPersistentData().putLong(TRY_COOLDOWN_TAG, now + 40);
        consume(player, stack);
        float hpFrac = mob.getHealth() / mob.getMaxHealth();
        double chance = base * tierFactor(mob) * foodFactor(stack)
                * (1.6 - hpFrac);
        if (player.isCreative() || mob.getRandom().nextDouble() < chance) {
            tame(player, mob);
        } else {
            mob.setTarget(player);
            if (mob.level() instanceof ServerLevel level) {
                level.sendParticles(ParticleTypes.SMOKE,
                        mob.getX(), mob.getY() + mob.getBbHeight() + 0.3,
                        mob.getZ(), 6, 0.3, 0.2, 0.3, 0.01);
            }
            message(player, "テイム失敗…（HPを減らす・良い食料で成功率UP）",
                    ChatFormatting.RED);
        }
    }

    private static void consume(ServerPlayer player, ItemStack stack) {
        if (!player.isCreative()) {
            stack.shrink(1);
        }
    }

    private static void tame(ServerPlayer player, Mob mob) {
        mob.getPersistentData().putUUID(OWNER_TAG, player.getUUID());
        mob.getPersistentData().putBoolean(SITTING_TAG, false);
        player.getPersistentData().putUUID(FAMILIAR_TAG, mob.getUUID());
        mob.setTarget(null);
        mob.setPersistenceRequired();
        mob.setCustomName(Component.literal(displayName(mob))
                .withStyle(ChatFormatting.GREEN));
        mob.setCustomNameVisible(true);
        hearts(mob, 12);
        mob.level().playSound(null, mob.blockPosition(),
                SoundEvents.PLAYER_LEVELUP, SoundSource.NEUTRAL,
                0.7F, 1.4F);
        message(player, displayName(mob) + " をテイムした！",
                ChatFormatting.GREEN);
    }

    private static void release(ServerPlayer player, Mob mob) {
        mob.getPersistentData().remove(OWNER_TAG);
        mob.getPersistentData().remove(SITTING_TAG);
        if (player.getPersistentData().hasUUID(FAMILIAR_TAG)
                && player.getPersistentData().getUUID(FAMILIAR_TAG)
                        .equals(mob.getUUID())) {
            player.getPersistentData().remove(FAMILIAR_TAG);
        }
        mob.setCustomName(null);
        mob.setCustomNameVisible(false);
        mob.setTarget(null);
        message(player, displayName(mob) + " を解放した",
                ChatFormatting.YELLOW);
    }

    private static void hearts(Mob mob, int count) {
        if (mob.level() instanceof ServerLevel level) {
            level.sendParticles(ParticleTypes.HEART,
                    mob.getX(), mob.getY() + mob.getBbHeight() + 0.4,
                    mob.getZ(), count, 0.4, 0.3, 0.4, 0.0);
        }
    }

    // ------------------------------------------------------ familiar AI

    @SubscribeEvent
    public static void onLivingTick(LivingEvent.LivingTickEvent event) {
        if (!(event.getEntity() instanceof Mob mob)
                || mob.level().isClientSide || !isFamiliar(mob)) {
            return;
        }
        ServerLevel level = (ServerLevel) mob.level();
        Player owner = level.getPlayerByUUID(familiarOwner(mob));
        if (isSitting(mob)) {
            if (mob.getTarget() != null) {
                mob.setTarget(null);
            }
            if (mob.tickCount % 20 == 0) {
                mob.getNavigation().stop();
            }
            return;
        }
        if (owner == null || !owner.isAlive()) {
            if (mob.getTarget() != null) {
                mob.setTarget(null);
            }
            return;
        }
        // Combat: owner's target first, then whatever is hunting
        // the owner, then the nearest hostile hunting a player.
        LivingEntity target = mob.getTarget();
        if (target != null && (!target.isAlive()
                || !isValidFamiliarTarget(mob, target)
                || mob.distanceToSqr(target) > 48.0 * 48.0)) {
            target = null;
            mob.setTarget(null);
        }
        if (target == null && mob.tickCount % 10 == 0) {
            LivingEntity pick = null;
            LivingEntity ownerTarget = owner.getLastHurtMob();
            if (ownerTarget != null && ownerTarget.isAlive()
                    && isValidFamiliarTarget(mob, ownerTarget)
                    && mob.distanceToSqr(ownerTarget) < 40.0 * 40.0) {
                pick = ownerTarget;
            } else {
                LivingEntity hunter = owner.getLastHurtByMob();
                if (hunter != null && hunter.isAlive()
                        && isValidFamiliarTarget(mob, hunter)) {
                    pick = hunter;
                }
            }
            if (pick != null) {
                mob.setTarget(pick);
                target = pick;
            }
        }
        // Follow the owner when not fighting; teleport when left
        // far behind (dimension change included via owner lookup
        // failing in this level, so no cross-dimension teleport).
        if (target == null) {
            double distSqr = owner.distanceToSqr(mob);
            if (distSqr > 32.0 * 32.0) {
                mob.teleportTo(owner.getX() + 1.5, owner.getY(),
                        owner.getZ() + 1.5);
                mob.getNavigation().stop();
            } else if (distSqr > 6.0 * 6.0
                    && mob.tickCount % 10 == 0) {
                mob.getNavigation().moveTo(owner, 1.15);
            } else if (distSqr < 3.0 * 3.0) {
                mob.getNavigation().stop();
            }
        }
        // Pina-style: a familiar at the owner's side slowly
        // restores the owner's HP (仮: 1 HP / 5s within 8m).
        if (mob.tickCount % 100 == 0
                && owner.getHealth() < owner.getMaxHealth()
                && owner.distanceToSqr(mob) < 8.0 * 8.0) {
            owner.heal(1.0F);
            hearts(mob, 2);
        }
    }

    private static boolean isValidFamiliarTarget(Mob familiar,
                                                 LivingEntity target) {
        return target != familiar
                && !(target instanceof Player)
                && !isFamiliar(target)
                && !(target instanceof BossEntity boss
                        && boss.isAlliedSummon())
                && target instanceof Enemy;
    }

    /** Familiars never turn on players or allies, whatever their
     *  built-in target goals say. */
    @SubscribeEvent
    public static void onChangeTarget(LivingChangeTargetEvent event) {
        if (event.getEntity() instanceof Mob mob && isFamiliar(mob)) {
            LivingEntity next = event.getNewTarget();
            if (next != null && !isValidFamiliarTarget(mob, next)) {
                event.setNewTarget(null);
            }
        }
    }

    // ------------------------------------------------- friendly fire etc.

    @SubscribeEvent
    public static void onLivingHurt(LivingHurtEvent event) {
        if (event.getEntity().level().isClientSide) {
            return;
        }
        LivingEntity victim = event.getEntity();
        Entity attackerEntity = event.getSource().getEntity();
        // Familiar cannot hurt players / other familiars / allied
        // summons; allies cannot hurt a familiar.
        if (attackerEntity instanceof LivingEntity attacker
                && isFamiliar(attacker)
                && (victim instanceof Player || isFamiliar(victim)
                        || (victim instanceof BossEntity boss
                                && boss.isAlliedSummon()))) {
            event.setCanceled(true);
            return;
        }
        if (isFamiliar(victim) && attackerEntity instanceof Player) {
            event.setCanceled(true);
            return;
        }
        if (isFamiliar(victim)
                && attackerEntity instanceof LivingEntity attacker
                && (isFamiliar(attacker)
                        || (attacker instanceof BossEntity boss
                                && boss.isAlliedSummon()))) {
            event.setCanceled(true);
            return;
        }
        // Switch parry: a boss attack landing on either switcher
        // within 1s of the call is deflected into a counter.
        if (attackerEntity instanceof LivingEntity bossAttacker
                && victim instanceof Player) {
            SwitchWindow parry = SWITCH_WINDOWS.get(
                    bossAttacker.getUUID());
            if (parry != null
                    && victim.level().getGameTime() <= parry.parryUntil()
                    && (victim.getUUID().equals(parry.partnerId())
                            || victim.getUUID()
                                    .equals(parry.callerId()))) {
                event.setCanceled(true);
                counter(bossAttacker, victim);
                return;
            }
        }
        // Switch window: the partner's first hit lands harder.
        if (attackerEntity instanceof LivingEntity attacker) {
            SwitchWindow window = SWITCH_WINDOWS.get(victim.getUUID());
            if (window != null
                    && victim.level().getGameTime() <= window.expiry()
                    && attacker.getUUID().equals(window.partnerId())) {
                SWITCH_WINDOWS.remove(victim.getUUID());
                event.setAmount(event.getAmount() * 1.5F);
                if (!AbilityManager.isBoss(victim)) {
                    victim.addEffect(new MobEffectInstance(
                            MobEffects.MOVEMENT_SLOWDOWN, 40, 1));
                }
                if (victim.level() instanceof ServerLevel level) {
                    level.sendParticles(ParticleTypes.CRIT,
                            victim.getX(),
                            victim.getY() + victim.getBbHeight() * 0.7,
                            victim.getZ(), 16, 0.4, 0.4, 0.4, 0.15);
                }
                if (attacker instanceof Player partner) {
                    message(partner, "スイッチ成功！",
                            ChatFormatting.AQUA);
                }
            }
        }
    }

    @SubscribeEvent
    public static void onLivingDeath(LivingDeathEvent event) {
        LivingEntity dead = event.getEntity();
        if (dead.level().isClientSide || !isFamiliar(dead)) {
            return;
        }
        if (dead.level() instanceof ServerLevel level) {
            Player owner = level.getPlayerByUUID(familiarOwner(dead));
            if (owner != null) {
                if (owner.getPersistentData().hasUUID(FAMILIAR_TAG)
                        && owner.getPersistentData()
                                .getUUID(FAMILIAR_TAG)
                                .equals(dead.getUUID())) {
                    owner.getPersistentData().remove(FAMILIAR_TAG);
                }
                message(owner, displayName((Mob) dead)
                        + " が倒れた…", ChatFormatting.RED);
            }
        }
    }

    @SubscribeEvent
    public static void onLivingDrops(LivingDropsEvent event) {
        if (isFamiliar(event.getEntity())) {
            event.setCanceled(true);
        }
    }

    // ------------------------------------------------------------ switch
    /** Track each player's recent movement direction (server). */
    @SubscribeEvent
    public static void onPlayerTick(TickEvent.PlayerTickEvent event) {
        if (event.phase != TickEvent.Phase.END
                || !(event.player instanceof ServerPlayer player)) {
            return;
        }
        long now = player.level().getGameTime();
        MoveSample sample = MOVE_SAMPLES.get(player.getUUID());
        if (sample == null) {
            MOVE_SAMPLES.put(player.getUUID(),
                    new MoveSample(player.position(), now));
        } else if (now - sample.tick() >= 6) {
            Vec3 delta = player.position().subtract(sample.pos());
            MOVE_VECS.put(player.getUUID(),
                    new Vec3(delta.x, 0.0, delta.z));
            MOVE_SAMPLES.put(player.getUUID(),
                    new MoveSample(player.position(), now));
        }
    }

    /** +1 moving toward the enemy, -1 moving away, 0 neither. */
    private static int moveDirection(Player player, LivingEntity enemy) {
        Vec3 move = MOVE_VECS.get(player.getUUID());
        if (move == null || move.lengthSqr() < 0.04) {
            return 0; // barely moving (under ~0.2 blocks / 6 ticks)
        }
        Vec3 toEnemy = enemy.position().subtract(player.position());
        toEnemy = new Vec3(toEnemy.x, 0.0, toEnemy.z);
        if (toEnemy.lengthSqr() < 0.01) {
            return 0;
        }
        double dot = move.normalize().dot(toEnemy.normalize());
        return dot > 0.35 ? 1 : dot < -0.35 ? -1 : 0;
    }

    /**
     * H key: switch call. The caller must be moving away from the
     * boss and the partner moving toward it (team members; same
     * guild first). The caller takes a big step back, the partner
     * dives in with a boosted first hit, and a boss attack in
     * progress is parried into a counter.
     */
    public static void handleSwitch(ServerPlayer player) {
        ServerLevel level = player.serverLevel();
        long now = level.getGameTime();
        long ready = SWITCH_COOLDOWNS.getOrDefault(player.getUUID(), 0L);
        if (now < ready) {
            message(player, "スイッチはクールダウン中",
                    ChatFormatting.RED);
            return;
        }
        LivingEntity enemy = findSwitchEnemy(player);
        if (enemy == null) {
            message(player, "スイッチする相手（敵）がいない",
                    ChatFormatting.RED);
            return;
        }
        if (moveDirection(player, enemy) >= 0) {
            message(player,
                    "スイッチはボスから離れる動作をしながら叫ぶ",
                    ChatFormatting.RED);
            return;
        }
        LivingEntity partner = findSwitchPartner(player, enemy);
        if (partner == null) {
            message(player,
                    "ボスに近づく動作をしているチームメンバーがいない",
                    ChatFormatting.RED);
            return;
        }
        SWITCH_COOLDOWNS.put(player.getUUID(),
                now + SWITCH_COOLDOWN_TICKS);
        boolean bossAttacking = isAttacking(enemy);
        SWITCH_WINDOWS.put(enemy.getUUID(), new SwitchWindow(
                partner.getUUID(), player.getUUID(),
                now + SWITCH_WINDOW_TICKS, now + 20));
        // Hate moves to the partner.
        if (enemy instanceof Mob mob) {
            mob.setTarget(partner);
        }
        // Retreating side: take a big distance from the boss.
        Vec3 away = player.position().subtract(enemy.position());
        away = new Vec3(away.x, 0.0, away.z);
        if (away.lengthSqr() > 0.01) {
            Vec3 hop = away.normalize().scale(1.7);
            player.setDeltaMovement(hop.x, 0.5, hop.z);
            player.hurtMarked = true;
        }
        player.addEffect(new MobEffectInstance(
                MobEffects.MOVEMENT_SPEED, 60, 1));
        player.addEffect(new MobEffectInstance(
                MobEffects.DAMAGE_RESISTANCE, 20, 1));
        level.playSound(null, player.blockPosition(),
                SoundEvents.PLAYER_ATTACK_SWEEP, SoundSource.PLAYERS,
                1.0F, 1.3F);
        level.sendParticles(ParticleTypes.SWEEP_ATTACK,
                player.getX(), player.getY() + 1.0, player.getZ(),
                4, 0.4, 0.3, 0.4, 0.0);
        message(player, "スイッチ！", ChatFormatting.AQUA);
        if (partner instanceof Player ally) {
            // Approaching side: dive at the boss and attack.
            Vec3 toEnemy = enemy.position()
                    .subtract(ally.position());
            toEnemy = new Vec3(toEnemy.x, 0.0, toEnemy.z);
            double dist = toEnemy.length();
            if (dist > 2.0) {
                Vec3 dive = toEnemy.normalize()
                        .scale(Math.min(1.5, 0.35 + dist * 0.12));
                ally.setDeltaMovement(dive.x, 0.38, dive.z);
                ally.hurtMarked = true;
            }
            ally.addEffect(new MobEffectInstance(
                    MobEffects.MOVEMENT_SPEED, 60, 0));
            message(ally, player.getName().getString()
                    + " とスイッチ！次の一撃が強化される",
                    ChatFormatting.AQUA);
            if (bossAttacking) {
                counter(enemy, ally);
            }
        } else if (partner instanceof Mob familiar) {
            familiar.setTarget(enemy);
            Vec3 lunge = enemy.position()
                    .subtract(familiar.position());
            if (lunge.lengthSqr() > 1.0) {
                Vec3 v = lunge.normalize().scale(0.9);
                familiar.setDeltaMovement(v.x, 0.35, v.z);
            }
            if (bossAttacking) {
                counter(enemy, familiar);
            }
        }
    }

    /** Is the enemy mid-attack right now? */
    private static boolean isAttacking(LivingEntity enemy) {
        if (enemy instanceof BossEntity boss) {
            return boss.getAttackTicks() > 0;
        }
        return enemy.swingTime > 0;
    }

    /** Parry: deflect the boss attack and strike back. */
    private static void counter(LivingEntity enemy,
                                LivingEntity counterer) {
        if (!(enemy.level() instanceof ServerLevel level)) {
            return;
        }
        // The counter consumes the switch window.
        SWITCH_WINDOWS.remove(enemy.getUUID());
        double attack = counterer.getAttributeValue(
                Attributes.ATTACK_DAMAGE);
        float damage = (float) Math.max(4.0, attack * 2.0);
        if (counterer instanceof Player partner) {
            enemy.hurt(partner.damageSources()
                    .playerAttack(partner), damage);
            message(partner, "受け流してカウンター！",
                    ChatFormatting.AQUA);
        } else if (counterer instanceof Mob familiar) {
            enemy.hurt(familiar.damageSources()
                    .mobAttack(familiar), damage);
        }
        // Deflected: the boss is knocked off balance (no hard CC
        // on real bosses, just the knockback + slow on others).
        Vec3 push = enemy.position().subtract(counterer.position());
        push = new Vec3(push.x, 0.0, push.z);
        if (push.lengthSqr() > 0.01) {
            Vec3 v = push.normalize().scale(0.7);
            enemy.setDeltaMovement(v.x, 0.3, v.z);
            enemy.hurtMarked = true;
        }
        if (!AbilityManager.isBoss(enemy)) {
            enemy.addEffect(new MobEffectInstance(
                    MobEffects.MOVEMENT_SLOWDOWN, 40, 2));
        }
        level.playSound(null, enemy.blockPosition(),
                SoundEvents.SHIELD_BLOCK, SoundSource.PLAYERS,
                1.0F, 1.2F);
        level.sendParticles(ParticleTypes.CRIT,
                enemy.getX(), enemy.getY() + enemy.getBbHeight() * 0.7,
                enemy.getZ(), 20, 0.4, 0.4, 0.4, 0.2);
    }

    private static LivingEntity findSwitchEnemy(ServerPlayer player) {
        LivingEntity last = player.getLastHurtMob();
        if (last != null && last.isAlive()
                && player.tickCount - player.getLastHurtMobTimestamp()
                        < 100
                && player.distanceToSqr(last)
                        < SWITCH_RANGE * SWITCH_RANGE
                && !isFamiliar(last)) {
            return last;
        }
        LivingEntity hunter = player.getLastHurtByMob();
        if (hunter != null && hunter.isAlive()
                && player.distanceToSqr(hunter)
                        < SWITCH_RANGE * SWITCH_RANGE
                && !isFamiliar(hunter)) {
            return hunter;
        }
        LivingEntity best = null;
        double bestDist = SWITCH_RANGE * SWITCH_RANGE;
        for (Mob mob : player.serverLevel().getEntitiesOfClass(
                Mob.class, player.getBoundingBox()
                        .inflate(SWITCH_RANGE),
                m -> m.isAlive() && m.getTarget() == player
                        && !isFamiliar(m))) {
            double d = player.distanceToSqr(mob);
            if (d < bestDist) {
                bestDist = d;
                best = mob;
            }
        }
        return best;
    }

    private static LivingEntity findSwitchPartner(ServerPlayer player,
                                                  LivingEntity enemy) {
        ServerLevel level = player.serverLevel();
        String guild = GuildData.get(level.getServer())
                .guildOf(player.getUUID());
        Player bestAlly = null;
        double bestScore = Double.MAX_VALUE;
        for (ServerPlayer other : level.players()) {
            if (other == player || !other.isAlive()
                    || other.isSpectator()
                    || player.distanceToSqr(other)
                            > SWITCH_RANGE * SWITCH_RANGE
                    // The partner must be moving toward the boss.
                    || moveDirection(other, enemy) <= 0) {
                continue;
            }
            double score = player.distanceToSqr(other);
            if (guild != null && guild.equals(
                    GuildData.get(level.getServer())
                            .guildOf(other.getUUID()))) {
                score *= 0.25; // team (same guild) first
            }
            if (score < bestScore) {
                bestScore = score;
                bestAlly = other;
            }
        }
        if (bestAlly != null) {
            return bestAlly;
        }
        // Solo: switch with your own familiar.
        for (Mob mob : level.getEntitiesOfClass(Mob.class,
                player.getBoundingBox().inflate(SWITCH_RANGE),
                m -> m.isAlive() && isFamiliar(m)
                        && player.getUUID().equals(familiarOwner(m))
                        && !isSitting(m))) {
            return mob;
        }
        return null;
    }
}
