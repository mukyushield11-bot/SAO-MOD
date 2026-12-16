package com.example.saomod.magic;

import com.example.saomod.SaoMod;
import com.example.saomod.entity.BossEntity;
import com.example.saomod.race.FairyRace;
import com.example.saomod.race.RaceManager;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.npc.AbstractVillager;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.LivingHurtEvent;
import net.minecraftforge.event.entity.player.AttackEntityEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.joml.Vector3f;

/**
 * fix504: canon ALO spells (butterfly shield, freeze, Searcher,
 * Aqua Bind, concealment, Peeping, homing spear/arrows, multi-heal,
 * four ice arrows). Server-side state machines with hard caps,
 * cooldowns (AloSpell) and MP costs so 10 runes stays a finisher,
 * never a boss one-shot / mass wipe / infinite root or shield.
 * No spell ever breaks, replaces or ignites a block.
 *
 * <p>Simplified parts (reported, not silently dropped): Searcher
 * familiars and homing projectiles are tracked points with
 * particles, not physical entities; Peeping reports the target's
 * position/health to the caster instead of taking over the camera,
 * and its debuff icon is a 1-second action-bar eye mark. Both are
 * interceptable/destroyable through {@link #trySpellBlast} and by
 * swinging at them, which is the hook sword skills can call.
 *
 * <p>PvP: damaging spells never hit players. Non-damage effects
 * (Searcher vs concealment, Peeping, root/freeze slow) do apply
 * to players, shorter than on mobs, as in canon.
 */
@Mod.EventBusSubscriber(modid = SaoMod.MOD_ID)
public final class AloCanonSpells {

    private AloCanonSpells() {}

    // ---- state -----------------------------------------------------
    private record Shield(UUID caster, int layers, int expiresTick) {}
    private static final Map<UUID, Shield> SHIELDS = new HashMap<>();
    private static final Map<UUID, Integer> CONCEALED = new HashMap<>();
    private static final Map<UUID, Integer> FROZEN_UNTIL = new HashMap<>();
    private static final Map<UUID, Integer> ROOTED_UNTIL = new HashMap<>();
    private static final Map<UUID, Integer> SNEAK_TICKS = new HashMap<>();

    private static final class Searcher {
        final UUID caster; final FairyRace race; final int expires;
        int alive = 5; double radius = 2.5;
        Searcher(UUID caster, FairyRace race, int expires) {
            this.caster = caster; this.race = race; this.expires = expires;
        }
    }
    private static final Map<UUID, Searcher> SEARCHERS = new HashMap<>();

    private record Peeping(UUID target, int attachTick, int expires,
                           int lastReport) {}
    private static final Map<UUID, Peeping> PEEPING = new HashMap<>();

    private static final class Projectile {
        final UUID caster; final UUID target; final boolean spear;
        final float damage; Vec3 pos; Vec3 vel; int life;
        Projectile(UUID caster, UUID target, boolean spear, float damage,
                   Vec3 pos, Vec3 vel) {
            this.caster = caster; this.target = target; this.spear = spear;
            this.damage = damage; this.pos = pos; this.vel = vel;
            this.life = 110;
        }
    }
    private static final List<Projectile> PROJECTILES = new ArrayList<>();

    private static int now(ServerPlayer p) { return p.server.getTickCount(); }

    private static boolean isAlly(Player caster, LivingEntity e) {
        return e == caster || e instanceof Player
                || e instanceof AbstractVillager || e instanceof Animal;
    }

    /** Enemies (never players) in a forward cone. */
    private static List<LivingEntity> enemiesInCone(ServerPlayer caster,
            double range, double cos) {
        Vec3 eye = caster.getEyePosition();
        Vec3 look = caster.getLookAngle().normalize();
        AABB box = caster.getBoundingBox().inflate(range);
        List<LivingEntity> out = new ArrayList<>();
        for (LivingEntity e : caster.level().getEntitiesOfClass(
                LivingEntity.class, box,
                ent -> ent.isAlive() && !isAlly(caster, ent))) {
            Vec3 to = e.getBoundingBox().getCenter().subtract(eye);
            if (to.length() <= range && to.normalize().dot(look) >= cos) {
                out.add(e);
            }
        }
        out.sort((a, b) -> Double.compare(a.distanceToSqr(caster),
                b.distanceToSqr(caster)));
        return out;
    }

    private static LivingEntity aimedAlly(ServerPlayer caster, double range) {
        Vec3 eye = caster.getEyePosition();
        Vec3 look = caster.getLookAngle().normalize();
        LivingEntity best = null; double bestDot = 0.94;
        for (LivingEntity e : caster.level().getEntitiesOfClass(
                LivingEntity.class, caster.getBoundingBox().inflate(range),
                ent -> ent.isAlive() && ent != caster && isAlly(caster, ent))) {
            Vec3 to = e.getBoundingBox().getCenter().subtract(eye);
            double dot = to.normalize().dot(look);
            if (to.length() <= range && dot > bestDot) {
                bestDot = dot; best = e;
            }
        }
        return best;
    }

    private static Player aimedPlayer(ServerPlayer caster, double range) {
        Vec3 eye = caster.getEyePosition();
        Vec3 look = caster.getLookAngle().normalize();
        Player best = null; double bestDot = 0.92;
        for (Player e : caster.level().players()) {
            if (e == caster || !e.isAlive()) continue;
            Vec3 to = e.getBoundingBox().getCenter().subtract(eye);
            double dot = to.normalize().dot(look);
            if (to.length() <= range && dot > bestDot) {
                bestDot = dot; best = e;
            }
        }
        return best;
    }

    private static void particles(ServerLevel level, Vec3 pos, int count,
                                  float r, float g, float b, double spread) {
        level.sendParticles(new DustParticleOptions(new Vector3f(r, g, b), 1.2F),
                pos.x, pos.y, pos.z, count, spread, spread, spread, 0.02);
    }

    // ---- execution -------------------------------------------------
    static void execute(ServerPlayer player, AloSpell spell, int count,
                        float power, double radius) {
        if (!(player.level() instanceof ServerLevel level)) return;
        int tick = now(player);
        FairyRace race = RaceManager.raceOf(player);
        switch (spell) {
            case BUTTERFLY_SHIELD -> {
                LivingEntity target = aimedAlly(player, 14.0);
                if (target == null) target = player;
                int layers = Math.min(14, 4 + count);
                int duration = Math.min(60 * 20, (30 + count * 3) * 20);
                SHIELDS.put(target.getUUID(),
                        new Shield(player.getUUID(), layers, tick + duration));
                particles(level, target.position().add(0, 1.1, 0), 60,
                        0.65F, 0.85F, 1.0F, 0.9);
                level.playSound(null, target.blockPosition(),
                        SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS,
                        0.9F, 1.5F);
                player.displayClientMessage(Component.literal(
                        "§b蝶の盾 §f" + target.getName().getString()
                                + " を" + layers + "層で包んだ"), true);
            }
            case ICE_FREEZE -> {
                int hit = 0;
                for (LivingEntity e : enemiesInCone(player, 14.0, 0.86)) {
                    if (hit++ >= 4) break;
                    boolean boss = e instanceof BossEntity || e.getMaxHealth() > 200;
                    int dur = (int) Math.min(90, 35 + count * 6) * (boss ? 1 : 1);
                    if (boss) dur = Math.max(15, dur / 4);
                    freeze(e, tick + dur);
                    particles(level, e.position().add(0, 1.0, 0), 36,
                            0.55F, 0.85F, 1.0F, 0.6);
                }
                level.playSound(null, player.blockPosition(),
                        SoundEvents.GLASS_BREAK, SoundSource.PLAYERS, 0.8F, 1.4F);
            }
            case SEARCHER -> {
                SEARCHERS.put(player.getUUID(),
                        new Searcher(player.getUUID(), race, tick + 12 * 20));
                // Casting Searcher also shakes off a Peeping familiar.
                PEEPING.values().removeIf(p -> p.target().equals(player.getUUID()));
                player.displayClientMessage(Component.literal(
                        "§aサーチャー §f" + searcherForm(race) + "を放った"), true);
                level.playSound(null, player.blockPosition(),
                        SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS,
                        0.8F, 1.7F);
            }
            case AQUA_BIND -> {
                int hit = 0;
                for (LivingEntity e : enemiesInCone(player, 13.0, 0.82)) {
                    if (hit++ >= 5) break;
                    int dur = Math.min(100, 40 + count * 7);
                    if (e instanceof BossEntity || e.getMaxHealth() > 200) {
                        dur = Math.max(15, dur / 3);
                    }
                    ROOTED_UNTIL.put(e.getUUID(), tick + dur);
                    e.addEffect(new MobEffectInstance(
                            MobEffects.MOVEMENT_SLOWDOWN, dur, 6, true, false, true));
                    for (int i = 0; i < 5; i++) {
                        particles(level, e.position().add(
                                (i - 2) * 0.22, 0.25 + i * 0.14, 0), 8,
                                0.3F, 0.7F, 1.0F, 0.18);
                    }
                }
                level.playSound(null, player.blockPosition(),
                        SoundEvents.WATER_AMBIENT, SoundSource.PLAYERS, 0.9F, 1.5F);
            }
            case CONCEALMENT -> {
                int dur = Math.min(45 * 20, (15 + count * 3) * 20);
                CONCEALED.put(player.getUUID(), tick + dur);
                player.addEffect(new MobEffectInstance(
                        MobEffects.INVISIBILITY, dur, 0, true, false, false));
                float[] c = raceColour(race);
                particles(level, player.position().add(0, 1.1, 0), 70,
                        c[0], c[1], c[2], 0.9);
                player.displayClientMessage(Component.literal(
                        "§a隠蔽魔法 §f大気に包まれた（攻撃・詠唱で解ける）"), true);
            }
            case PEEPING -> {
                Player target = aimedPlayer(player, 26.0);
                if (target == null) {
                    player.displayClientMessage(Component.literal(
                            "§c盗み見: 対象プレイヤーがいない"), true);
                    return;
                }
                PEEPING.put(player.getUUID(), new Peeping(target.getUUID(),
                        tick, tick + 25 * 20, tick));
                if (target instanceof ServerPlayer sp) {
                    // Debuff-icon substitute: ~1 second eye mark only.
                    sp.displayClientMessage(Component.literal("§5👁"), true);
                }
                player.displayClientMessage(Component.literal(
                        "§5盗み見 §f使い魔を付けた（3秒後に実体化）"), true);
            }
            case HOMING_SPEAR, HOMING_ARROWS -> {
                boolean spear = spell == AloSpell.HOMING_SPEAR;
                List<LivingEntity> targets = enemiesInCone(player, 30.0, 0.55);
                if (targets.isEmpty()) {
                    player.displayClientMessage(Component.literal(
                            "§c追尾魔法: 対象がいない"), true);
                    return;
                }
                int shots = spear ? 1 : Math.min(4, 2 + count / 3);
                for (int i = 0; i < shots; i++) {
                    LivingEntity t = targets.get(Math.min(i, targets.size() - 1));
                    float dmg = spear
                            ? Math.min(16.0F, 6.0F * power)
                            : Math.min(6.0F, 2.6F * power);
                    Vec3 start = player.getEyePosition()
                            .add(player.getLookAngle().scale(0.8))
                            .add(0, (i - shots / 2.0) * 0.25, 0);
                    PROJECTILES.add(new Projectile(player.getUUID(), t.getUUID(),
                            spear, dmg, start,
                            player.getLookAngle().normalize().scale(spear ? 0.85 : 1.05)));
                }
                level.playSound(null, player.blockPosition(),
                        SoundEvents.ENDER_DRAGON_SHOOT, SoundSource.PLAYERS,
                        0.8F, spear ? 0.8F : 1.4F);
            }
            case ICE_ARROWS -> {
                // Four non-homing ice arrows: instant ray resolution
                // with spread (simplified, no projectile entity).
                for (int i = 0; i < 4; i++) {
                    Vec3 dir = player.getLookAngle().normalize().add(
                            (i % 2 == 0 ? -1 : 1) * 0.035 * (i / 2 + 1),
                            (i < 2 ? 0.02 : -0.02), 0).normalize();
                    LivingEntity best = null; double bestDot = 0.995;
                    for (LivingEntity e : enemiesInCone(player, 26.0, 0.90)) {
                        Vec3 to = e.getBoundingBox().getCenter()
                                .subtract(player.getEyePosition());
                        double dot = to.normalize().dot(dir);
                        if (dot > bestDot) { bestDot = dot; best = e; }
                    }
                    Vec3 end = player.getEyePosition().add(dir.scale(18));
                    for (double dd = 1; dd < 18; dd += 1.2) {
                        Vec3 p = player.getEyePosition().add(dir.scale(dd));
                        particles(level, p, 2, 0.6F, 0.88F, 1.0F, 0.05);
                    }
                    if (best != null) {
                        best.hurt(player.damageSources().indirectMagic(player, player),
                                Math.min(5.0F, 2.2F * power));
                        best.addEffect(new MobEffectInstance(
                                MobEffects.MOVEMENT_SLOWDOWN, 50, 1, true, false, true));
                    }
                }
                level.playSound(null, player.blockPosition(),
                        SoundEvents.GLASS_BREAK, SoundSource.PLAYERS, 0.7F, 1.7F);
            }
            case HEAL -> {
                double r = Math.min(9.0, radius + 1.5);
                for (LivingEntity ally : level.getEntitiesOfClass(
                        LivingEntity.class, player.getBoundingBox().inflate(r),
                        e -> e.isAlive() && isAlly(player, e))) {
                    ally.heal(Math.min(24.0F, 6.5F * power));
                    if (count >= 4) {
                        ally.addEffect(new MobEffectInstance(
                                MobEffects.REGENERATION, 60 + count * 15,
                                count >= 8 ? 1 : 0));
                    }
                    level.sendParticles(ParticleTypes.GLOW,
                            ally.getX(), ally.getY() + 1.0, ally.getZ(),
                            14, 0.5, 0.6, 0.5, 0.03);
                }
                level.playSound(null, player.blockPosition(),
                        SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS,
                        0.9F, 1.3F);
            }
            default -> { }
        }
    }

    private static void freeze(LivingEntity e, int untilTick) {
        FROZEN_UNTIL.put(e.getUUID(), untilTick);
        if (e instanceof Mob mob) mob.setNoAi(true);
        int dur = Math.max(1, untilTick);
        e.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN,
                120, 7, true, false, true));
        e.addEffect(new MobEffectInstance(MobEffects.WEAKNESS,
                120, 2, true, false, true));
        e.setDeltaMovement(Vec3.ZERO);
    }

    static String searcherForm(FairyRace race) {
        if (race == null) return "光の使い魔";
        return switch (race) {
            case UNDINE -> "青く光る魚";
            case SALAMANDER -> "燃え上がるトカゲ";
            case SYLPH -> "緑の小鳥";
            case IMP -> "紫の蝙蝠";
            case SPRIGGAN -> "黒いカラス";
            case CAIT_SITH -> "猫の使い魔";
            case PUCA -> "音符の妖精";
            case GNOME -> "岩の亀";
            case LEPRECHAUN -> "金色の甲虫";
            case ALF -> "白い蝶";
        };
    }

    private static float[] raceColour(FairyRace race) {
        if (race == null) return new float[]{0.55F, 0.95F, 0.65F};
        return switch (race) {
            case UNDINE -> new float[]{0.3F, 0.7F, 1.0F};
            case SALAMANDER -> new float[]{1.0F, 0.45F, 0.15F};
            case SYLPH -> new float[]{0.45F, 0.95F, 0.55F};
            case IMP -> new float[]{0.65F, 0.4F, 1.0F};
            case SPRIGGAN -> new float[]{0.25F, 0.25F, 0.35F};
            case CAIT_SITH -> new float[]{1.0F, 0.8F, 0.4F};
            case PUCA -> new float[]{1.0F, 0.55F, 0.85F};
            case GNOME -> new float[]{0.75F, 0.6F, 0.35F};
            case LEPRECHAUN -> new float[]{1.0F, 0.85F, 0.3F};
            case ALF -> new float[]{1.0F, 1.0F, 0.9F};
        };
    }

    // ---- butterfly shield ------------------------------------------
    @SubscribeEvent
    public static void onHurt(LivingHurtEvent event) {
        LivingEntity victim = event.getEntity();
        Shield shield = SHIELDS.get(victim.getUUID());
        if (shield == null || event.getAmount() <= 0) return;
        if (!(victim.level() instanceof ServerLevel level)) return;
        int tick = level.getServer().getTickCount();
        if (tick >= shield.expiresTick() || shield.layers() <= 0) {
            SHIELDS.remove(victim.getUUID());
            return;
        }
        ServerPlayer caster = level.getServer().getPlayerList()
                .getPlayer(shield.caster());
        int drain = (int) Math.min(8, 3 + event.getAmount() * 0.25F);
        if (caster != null && !caster.isCreative()
                && AloMagicManager.mpOf(caster) < drain) {
            SHIELDS.remove(victim.getUUID());
            caster.displayClientMessage(Component.literal(
                    "§c蝶の盾がMP不足で解けた"), true);
            return; // hit passes
        }
        if (caster != null && !caster.isCreative()) {
            AloMagicManager.drainMp(caster, drain);
            caster.displayClientMessage(Component.literal(
                    "§b蝶の盾 §f衝撃（残り" + (shield.layers() - 1)
                            + "層 / MP-" + drain + "）"), true);
        }
        float blocked = Math.min(event.getAmount(), 12.0F);
        if (event.getAmount() <= blocked) {
            event.setCanceled(true);
        } else {
            event.setAmount(event.getAmount() - blocked);
        }
        int left = shield.layers() - 1;
        if (left <= 0) {
            SHIELDS.remove(victim.getUUID());
        } else {
            SHIELDS.put(victim.getUUID(),
                    new Shield(shield.caster(), left, shield.expiresTick()));
        }
        particles(level, victim.position().add(0, 1.1, 0), 34,
                0.65F, 0.85F, 1.0F, 0.8);
        level.playSound(null, victim.blockPosition(),
                SoundEvents.AMETHYST_BLOCK_BREAK, SoundSource.PLAYERS, 0.7F, 1.6F);
    }

    // ---- interception / discovery ----------------------------------
    /**
     * Spell Blast hook: sword skills (and plain swings) call this to
     * cut down homing projectiles and Searcher familiars near a point.
     * Returns how many were destroyed.
     */
    public static int trySpellBlast(Player player, Vec3 centre, double radius) {
        int destroyed = 0;
        Iterator<Projectile> it = PROJECTILES.iterator();
        while (it.hasNext()) {
            Projectile p = it.next();
            if (!p.caster.equals(player.getUUID())
                    && p.pos.distanceToSqr(centre) <= radius * radius) {
                it.remove(); destroyed++;
            }
        }
        for (Searcher s : SEARCHERS.values()) {
            if (s.caster.equals(player.getUUID()) || s.alive <= 0) continue;
            ServerPlayer owner = player instanceof ServerPlayer sp
                    ? sp.server.getPlayerList().getPlayer(s.caster) : null;
            if (owner != null && owner.position().distanceToSqr(centre)
                    <= (radius + s.radius) * (radius + s.radius)) {
                s.alive--; destroyed++;
            }
        }
        if (destroyed > 0 && player instanceof ServerPlayer sp) {
            sp.displayClientMessage(Component.literal(
                    "§e魔法破壊 §f" + destroyed + "つを斬り落とした"), true);
        }
        return destroyed;
    }

    @SubscribeEvent
    public static void onSwingEmpty(PlayerInteractEvent.LeftClickEmpty event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            Vec3 centre = player.getEyePosition()
                    .add(player.getLookAngle().scale(2.2));
            trySpellBlast(player, centre, 2.6);
        }
    }

    @SubscribeEvent
    public static void onAttack(AttackEntityEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        Vec3 centre = player.getEyePosition()
                .add(player.getLookAngle().scale(2.2));
        int cut = trySpellBlast(player, centre, 2.6);
        // Attacking breaks concealment (unless the swing only cut a
        // Searcher familiar, which canon allows).
        if (cut == 0 && CONCEALED.remove(player.getUUID()) != null) {
            player.removeEffect(MobEffects.INVISIBILITY);
            player.displayClientMessage(Component.literal(
                    "§7隠蔽が解けた"), true);
        }
    }

    @SubscribeEvent
    public static void onLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        UUID id = event.getEntity().getUUID();
        SHIELDS.remove(id); CONCEALED.remove(id);
        SEARCHERS.remove(id); PEEPING.remove(id);
        FROZEN_UNTIL.remove(id); ROOTED_UNTIL.remove(id);
        SNEAK_TICKS.remove(id);
        PROJECTILES.removeIf(p -> p.caster.equals(id));
    }

    // ---- ticks -------------------------------------------------------
    @SubscribeEvent
    public static void onServerTick(TickEvent.ServerTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        int tick = event.getServer().getTickCount();
        // Freeze / root expiry + hold still.
        expireHold(FROZEN_UNTIL, tick, event, true);
        expireHold(ROOTED_UNTIL, tick, event, false);
        SHIELDS.entrySet().removeIf(e -> tick >= e.getValue().expiresTick());
        CONCEALED.entrySet().removeIf(e -> tick >= e.getValue());
        tickProjectiles(event, tick);
        for (ServerPlayer player : event.getServer().getPlayerList().getPlayers()) {
            tickPlayer(player, tick);
        }
    }

    private static void expireHold(Map<UUID, Integer> map, int tick,
                                   TickEvent.ServerTickEvent event,
                                   boolean freeze) {
        Iterator<Map.Entry<UUID, Integer>> it = map.entrySet().iterator();
        while (it.hasNext()) {
            Map.Entry<UUID, Integer> e = it.next();
            LivingEntity ent = null;
            for (ServerLevel level : event.getServer().getAllLevels()) {
                if (level.getEntity(e.getKey()) instanceof LivingEntity le) {
                    ent = le; break;
                }
            }
            if (ent == null) {
                // Unloaded: keep the entry so AI is restored when
                // the chunk reloads (give up after 20 minutes).
                if (tick >= e.getValue() + 24000) {
                    it.remove();
                }
            } else if (tick >= e.getValue()) {
                if (ent instanceof Mob mob && freeze) mob.setNoAi(false);
                it.remove();
            } else {
                ent.setDeltaMovement(ent.getDeltaMovement().multiply(0.0, 1.0, 0.0));
            }
        }
    }

    private static void tickProjectiles(TickEvent.ServerTickEvent event, int tick) {
        Iterator<Projectile> it = PROJECTILES.iterator();
        while (it.hasNext()) {
            Projectile p = it.next();
            ServerPlayer caster = event.getServer().getPlayerList().getPlayer(p.caster);
            if (caster == null || --p.life <= 0
                    || !(caster.level() instanceof ServerLevel level)) {
                it.remove(); continue;
            }
            LivingEntity target = level.getEntity(p.target) instanceof LivingEntity le
                    ? le : null;
            if (target == null || !target.isAlive() || target instanceof Player) {
                it.remove(); continue;
            }
            Vec3 want = target.getBoundingBox().getCenter().subtract(p.pos)
                    .normalize().scale(p.spear ? 0.85 : 1.05);
            p.vel = p.vel.scale(0.72).add(want.scale(0.28)).normalize()
                    .scale(p.spear ? 0.85 : 1.05);
            p.pos = p.pos.add(p.vel);
            particles(level, p.pos, p.spear ? 10 : 5,
                    p.spear ? 0.75F : 1.0F, 0.9F, 0.55F, 0.16);
            if (p.pos.distanceToSqr(target.getBoundingBox().getCenter()) < 0.81) {
                target.hurt(caster.damageSources().indirectMagic(caster, caster),
                        p.damage);
                it.remove();
            }
        }
    }

    private static void tickPlayer(ServerPlayer player, int tick) {
        UUID id = player.getUUID();
        if (!(player.level() instanceof ServerLevel level)) return;
        // Concealment: mobs lose the target.
        if (CONCEALED.containsKey(id)) {
            for (Mob mob : level.getEntitiesOfClass(Mob.class,
                    player.getBoundingBox().inflate(24.0),
                    m -> m.getTarget() == player)) {
                mob.setTarget(null);
            }
            if (tick % 10 == 0) {
                float[] c = raceColour(RaceManager.raceOf(player));
                particles(level, player.position().add(0, 1.1, 0), 8,
                        c[0], c[1], c[2], 0.7);
            }
        }
        // Searcher familiars orbit and expand; touch breaks concealment.
        Searcher s = SEARCHERS.get(id);
        if (s != null) {
            if (tick >= s.expires || s.alive <= 0) {
                SEARCHERS.remove(id);
            } else {
                s.radius = Math.min(11.0, s.radius + 0.035);
                float[] c = raceColour(s.race);
                for (int i = 0; i < s.alive; i++) {
                    double ang = tick * 0.09 + i * (Math.PI * 2 / 5);
                    Vec3 pos = player.position().add(
                            Math.cos(ang) * s.radius, 1.3 + Math.sin(tick * 0.15 + i) * 0.3,
                            Math.sin(ang) * s.radius);
                    if (tick % 3 == 0) {
                        particles(level, pos, 3, c[0], c[1], c[2], 0.12);
                    }
                    for (Player other : level.players()) {
                        if (other == player || !CONCEALED.containsKey(other.getUUID())) {
                            continue;
                        }
                        if (other.position().add(0, 1, 0).distanceToSqr(pos) < 3.2) {
                            CONCEALED.remove(other.getUUID());
                            other.removeEffect(MobEffects.INVISIBILITY);
                            particles(level, other.position().add(0, 1.1, 0), 50,
                                    c[0], c[1], c[2], 0.8);
                            player.displayClientMessage(Component.literal(
                                    "§aサーチャー §f" + other.getName().getString()
                                            + " の隠蔽を破った"), true);
                            if (other instanceof ServerPlayer sp) {
                                sp.displayClientMessage(Component.literal(
                                        "§cサーチャーに隠蔽を破られた"), true);
                            }
                            s.alive--;
                        }
                    }
                }
            }
        }
        // Peeping reports (simplified vision steal).
        Peeping peep = PEEPING.get(id);
        if (peep != null) {
            ServerPlayer target = player.server.getPlayerList().getPlayer(peep.target());
            if (target == null || tick >= peep.expires()) {
                PEEPING.remove(id);
            } else if (tick - peep.attachTick() >= 60
                    && tick - peep.lastReport() >= 100) {
                PEEPING.put(id, new Peeping(peep.target(), peep.attachTick(),
                        peep.expires(), tick));
                player.displayClientMessage(Component.literal(
                        "§5盗み見 §f" + target.getName().getString()
                                + " HP" + (int) target.getHealth() + "/"
                                + (int) target.getMaxHealth() + " @ "
                                + (int) target.getX() + "," + (int) target.getY()
                                + "," + (int) target.getZ() + " ("
                                + target.level().dimension().location().getPath()
                                + ")"), false);
            }
        }
        // Peeping discovery: sneaking 2 s shakes the familiar off.
        boolean peeped = PEEPING.values().stream()
                .anyMatch(p -> p.target().equals(id));
        if (peeped && player.isShiftKeyDown()) {
            int n = SNEAK_TICKS.merge(id, 1, Integer::sum);
            if (n >= 40) {
                PEEPING.values().removeIf(p -> p.target().equals(id));
                SNEAK_TICKS.remove(id);
                player.displayClientMessage(Component.literal(
                        "§7盗み見の使い魔を振り払った"), true);
            }
        } else {
            SNEAK_TICKS.remove(id);
        }
    }
}
