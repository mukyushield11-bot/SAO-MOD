package com.example.saomod.ability;

import com.example.saomod.ModSaopItems;
import com.example.saomod.SaoMod;
import com.example.saomod.item.GunItem;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ShieldItem;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.LivingEntityUseItemEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/**
 * Sword skills by weapon category for SAOP weapons and light blades.
 * Activated by right-click charge release (see ChargeAbilityItem), except
 * throwing weapons whose right-click throws: their シングルシュート stays
 * on the X key. Skills lunge toward the nearest enemy or animal (fix260, system assist),
 * except the ranged シングルシュート. Cooldowns placeholder 5-10 s,
 * creative = no cooldown (handled in AbilityManager.swordSkill).
 *
 * fix116: 片手直剣は武器ごとの階層スキル (下の straightSwordTier)。
 * バニラ剣 (木/石/鉄/ダイヤ/ネザライト) にも同じ右長押し溜めを
 * イベントで付ける (vanilla sword has no use action of its own).
 */
@Mod.EventBusSubscriber(modid = SaoMod.MOD_ID)
public class SaopSkills {

    // ---- fix116: 片手直剣ソードスキル階層 ----

    /** Straight-sword skill tier by item id, or null when the held item
     *  is not one of the listed straight swords. Vanilla swords are
     *  included by their minecraft: ids. スタウトブランド/斬馬刀 are
     *  大剣枠 (GREATSWORD category), not here. マクアフィテル keeps
     *  its dedicated skill (handled earlier). リベレイター alone
     *  (fix152, no shield) is ヴォーパル・ストライク below; with
     *  リベレイターの盾 equipped, AbilityManager routes the charge
     *  to 神聖剣 instead and never reaches this tier. */
    private static String straightSwordTier(ItemStack stack) {
        ResourceLocation id = BuiltInRegistries.ITEM.getKey(stack.getItem());
        if (id == null) {
            return null;
        }
        return switch (id.getPath()) {
            // ソニックリープ: スモール/ショート/ブロンズ + 木/石の剣
            case "small_sword", "short_sword", "bronze_sword",
                    "wooden_sword", "stone_sword" -> "SONIC_LEAP";
            // バーチカル・アーク: スチールブレード/鉄の剣/アニール
            case "steel_blade", "iron_sword", "anneal_blade" ->
                    "VERTICAL_ARC";
            // シャープネイル: エルブン/イヴェンタイド/ウォルプータ/ダイヤ
            case "elven_stout_sword", "sword_of_eventide",
                    "sword_of_volupta", "diamond_sword" -> "SHARP_NAIL";
            // バーチカル・スクエア: ネザライト/クイーンズ/ムラマサF9
            case "netherite_sword", "queens_knightsword",
                    "muramasa_f9_pink" -> "VERTICAL_SQUARE";
            // ヴォーパル・ストライク: エリュシデータ/ダークリパルサー
            // (二刀流の組み合わせはスターバーストが優先, handled first)
            // + リベレイター単体 (fix152; 盾と両方装備では神聖剣).
            case "elucidator", "dark_repulser", "liberator_sword",
                    "excalibur" ->
                    "VORPAL_STRIKE";
            default -> null;
        };
    }

    private static boolean isVanillaStraightSword(ItemStack stack) {
        ResourceLocation id = BuiltInRegistries.ITEM.getKey(stack.getItem());
        return id != null && "minecraft".equals(id.getNamespace())
                && straightSwordTier(stack) != null;
    }

    /** Vanilla swords have no use action, so start the same bow-like
     *  charge the mod swords use. Sword + shield still blocks like
     *  vanilla (plain right-hold raises the shield; sneak + right-hold
     *  charges the skill), matching ChargeAbilityItem fix102. */
    @SubscribeEvent
    public static void onVanillaSwordRightClick(
            PlayerInteractEvent.RightClickItem event) {
        Player player = event.getEntity();
        if (event.getHand() != InteractionHand.MAIN_HAND
                || player.isUsingItem()
                || !isVanillaStraightSword(event.getItemStack())) {
            return;
        }
        if (!player.isShiftKeyDown()
                && player.getOffhandItem().getItem() instanceof ShieldItem) {
            return;
        }
        player.startUsingItem(event.getHand());
        event.setCancellationResult(InteractionResult.CONSUME);
        event.setCanceled(true);
    }

    /** Give the vanilla sword a charge duration (its own is 0). */
    @SubscribeEvent
    public static void onVanillaSwordUseStart(
            LivingEntityUseItemEvent.Start event) {
        if (event.getEntity() instanceof Player
                && isVanillaStraightSword(event.getItem())) {
            event.setDuration(72000);
        }
    }

    /** Charge-complete feedback at the threshold tick, same as
     *  ChargeAbilityItem.chargeOnUseTick. */
    @SubscribeEvent
    public static void onVanillaSwordUseTick(
            LivingEntityUseItemEvent.Tick event) {
        if (!(event.getEntity() instanceof ServerPlayer player)
                || !isVanillaStraightSword(event.getItem())) {
            return;
        }
        if (72000 - event.getDuration() == AbilityManager.CHARGE_MIN_TICKS) {
            player.serverLevel().playSound(null, player.blockPosition(),
                    SoundEvents.EXPERIENCE_ORB_PICKUP, SoundSource.PLAYERS,
                    0.7F, 1.6F);
            player.serverLevel().sendParticles(ParticleTypes.END_ROD,
                    player.getX(), player.getY() + 1.2, player.getZ(),
                    12, 0.4, 0.6, 0.4, 0.02);
        }
    }

    /** Release: activate if charged long enough (handleChargeRelease
     *  checks the threshold), unless the sword was swapped away. */
    @SubscribeEvent
    public static void onVanillaSwordUseStop(
            LivingEntityUseItemEvent.Stop event) {
        if (!(event.getEntity() instanceof ServerPlayer player)
                || !player.isAlive()
                || !isVanillaStraightSword(event.getItem())
                || player.getMainHandItem().getItem()
                        != event.getItem().getItem()) {
            return;
        }
        AbilityManager.handleChargeRelease(player, 72000 - event.getDuration());
    }

    /** fix116 straight-sword tier skills. Damage/cooldowns placeholder. */
    private static boolean straightSwordSkill(ServerPlayer player, int now,
                                              String tier) {
        return switch (tier) {
            // 上段突進技: rush about 10 m (system-assist lunge to an
            // enemy within 12 m, upward when the target/look is above),
            // then slash. No enemy: dash forward/up along the look.
            case "SONIC_LEAP" -> AbilityManager.swordSkill(player, now,
                    5 * 20, "ソニックリープ", p -> {
                        AbilityManager.dash(p, 1.6, 0.35);
                        p.fallDistance = 0.0F;
                        AbilityManager.skillConeDamage(p, 7.0, 0.75, 12.0F,
                                ParticleTypes.CRIT);
                        AbilityManager.sound(p,
                                SoundEvents.PLAYER_ATTACK_SWEEP, 1.0F, 1.7F);
                    });
            // 2連撃: 斬り下ろし -> 斬り上げ (V字の軌跡).
            case "VERTICAL_ARC" -> {
                boolean ok = AbilityManager.multiHitCombo(player, now,
                        6 * 20, "ソードスキル「バーチカル・アーク」",
                        2, 7.0F, 8);
                if (ok) {
                    slashArc(player, 2);
                }
                yield ok;
            }
            // 3連撃: 斬り上げ -> 薙ぎ払い -> 斬り下ろし.
            case "SHARP_NAIL" -> {
                boolean ok = AbilityManager.multiHitCombo(player, now,
                        7 * 20, "ソードスキル「シャープネイル」",
                        3, 6.0F, 8);
                if (ok) {
                    slashArc(player, 3);
                }
                yield ok;
            }
            // 垂直4連撃: 斬り下ろし -> 斬り下ろし -> 斬り上げ -> 斬り下ろし.
            case "VERTICAL_SQUARE" -> {
                boolean ok = AbilityManager.multiHitCombo(player, now,
                        8 * 20, "ソードスキル「バーチカル・スクエア」",
                        4, 6.0F, 8);
                if (ok) {
                    slashArc(player, 4);
                }
                yield ok;
            }
            // 単発重攻撃: long thrust, reach over twice the blade,
            // spear-class power. No lunge: the thrust itself reaches.
            case "VORPAL_STRIKE" -> AbilityManager.swordSkill(player, now,
                    8 * 20, "ヴォーパル・ストライク", p -> {
                        AbilityManager.dash(p, 0.6, 0.1);
                        net.minecraft.world.phys.Vec3 dir = p.getLookAngle();
                        net.minecraft.world.phys.Vec3 start =
                                p.getEyePosition();
                        for (double d = 1.0; d <= 9.0; d += 0.5) {
                            net.minecraft.world.phys.Vec3 pos =
                                    start.add(dir.scale(d));
                            p.serverLevel().sendParticles(
                                    ParticleTypes.CRIT, pos.x, pos.y, pos.z,
                                    2, 0.05, 0.05, 0.05, 0.0);
                        }
                        AbilityManager.skillConeDamage(p, 9.0, 0.97, 22.0F,
                                ParticleTypes.CRIT);
                        AbilityManager.sound(p,
                                SoundEvents.PLAYER_ATTACK_CRIT, 1.0F, 0.8F);
                    }, false);
            default -> false;
        };
    }

    /** Vertical slash-arc particles in front, one arc per combo hit
     *  (alternating down/up so V字 / 3連 / 4連 read differently). */
    private static void slashArc(ServerPlayer player, int arcs) {
        net.minecraft.world.phys.Vec3 dir = player.getLookAngle();
        net.minecraft.world.phys.Vec3 side =
                dir.cross(new net.minecraft.world.phys.Vec3(0, 1, 0));
        if (side.lengthSqr() > 0.001) {
            side = side.normalize();
        }
        for (int a = 0; a < arcs; a++) {
            double offset = (a - (arcs - 1) / 2.0) * 0.45;
            boolean down = a % 2 == 0;
            for (int i = 0; i < 8; i++) {
                double f = i / 7.0;
                double y = down ? 2.3 - f * 1.9 : 0.4 + f * 1.9;
                net.minecraft.world.phys.Vec3 pos = player.position()
                        .add(dir.x * 2.2 + side.x * offset, y,
                                dir.z * 2.2 + side.z * offset);
                player.serverLevel().sendParticles(ParticleTypes.CRIT,
                        pos.x, pos.y, pos.z, 2, 0.08, 0.08, 0.08, 0.0);
            }
        }
    }

    // ---- fix117: レイピアソードスキル階層 ----

    /** Rapier skill tier by item id, or null when not a listed rapier.
     *  ランベントライト (unique) keeps its own dedicated
     *  スター・スプラッシュ 8連撃 in AbilityManager (fix120). */
    private static String rapierTier(ItemStack stack) {
        ResourceLocation id = BuiltInRegistries.ITEM.getKey(stack.getItem());
        if (id == null) {
            return null;
        }
        return switch (id.getPath()) {
            // リニアー: プレーン/アイアン + 木/石のレイピア
            case "plain_rapier", "iron_rapier",
                    "wooden_rapier", "stone_rapier" -> "LINEAR";
            // パラレル・スティング: スチール/ガーズ + 鉄のレイピア
            case "steel_rapier", "guards_rapier",
                    "vanilla_iron_rapier" -> "PARALLEL_STING";
            // ニュートロン: ウィンドフルーレ/タラン村 + ダイヤのレイピア
            case "wind_fleuret", "taran_village_rapier",
                    "diamond_rapier" -> "NEUTRON";
            // フラッシング・ペネトレイター: シバルリック/ウィントリー
            // + ネザライトのレイピア (助走が必要)
            case "chivalric_rapier", "wintry_stroke",
                    "netherite_rapier" -> "FLASHING_PENETRATOR";
            default -> null;
        };
    }

    /** フラッシング・ペネトレイター run-up: sprint distance (blocks)
     *  accumulated while holding a top-tier rapier. Charging slows the
     *  player, so the run-up is banked before/during the charge and
     *  decays quickly once sprinting stops. */
    private static final double RUNUP_REQUIRED = 8.0;
    private static final Map<UUID, Double> RUNUP = new HashMap<>();
    private static final Map<UUID, net.minecraft.world.phys.Vec3> LAST_POS =
            new HashMap<>();

    @SubscribeEvent
    public static void onRapierRunupTick(TickEvent.PlayerTickEvent event) {
        if (event.phase != TickEvent.Phase.END
                || !(event.player instanceof ServerPlayer player)) {
            return;
        }
        UUID id = player.getUUID();
        net.minecraft.world.phys.Vec3 pos = player.position();
        net.minecraft.world.phys.Vec3 last = LAST_POS.put(id, pos);
        boolean topRapier = "FLASHING_PENETRATOR".equals(
                rapierTier(player.getMainHandItem()));
        if (!topRapier || !player.isAlive()) {
            RUNUP.remove(id);
            return;
        }
        double banked = RUNUP.getOrDefault(id, 0.0);
        if (player.isSprinting() && last != null) {
            double dx = pos.x - last.x;
            double dz = pos.z - last.z;
            banked = Math.min(RUNUP_REQUIRED * 1.5,
                    banked + Math.sqrt(dx * dx + dz * dz));
        } else if (!player.isUsingItem()) {
            // Not sprinting and not charging: run-up fades fast.
            banked = Math.max(0.0, banked - 0.4);
        }
        RUNUP.put(id, banked);
    }

    /** fix117 rapier tier skills. Damage/cooldowns placeholder. */
    private static boolean rapierSkill(ServerPlayer player, int now,
                                       String tier) {
        return switch (tier) {
            // 基本技: 体の中心に構え、捻りを入れてまっすぐ突く.
            case "LINEAR" -> AbilityManager.swordSkill(player, now,
                    5 * 20, "リニアー", p -> {
                        AbilityManager.dash(p, 1.5, 0.15);
                        AbilityManager.skillConeDamage(p, 8.0, 0.92, 11.0F,
                                ParticleTypes.CRIT);
                    });
            // 2連突き: 上下二か所を突く.
            case "PARALLEL_STING" -> {
                boolean ok = AbilityManager.multiHitCombo(player, now,
                        6 * 20, "ソードスキル「パラレル・スティング」",
                        2, 7.0F, 3);
                if (ok) {
                    thrustTrail(player, 0.6);
                    thrustTrail(player, 1.5);
                }
                yield ok;
            }
            // 4連突き -> 一回転 -> 一突きの5連撃。技の出が速い
            // (short interval).
            case "NEUTRON" -> {
                boolean ok = AbilityManager.multiHitCombo(player, now,
                        7 * 20, "ソードスキル「ニュートロン」",
                        5, 5.0F, 2);
                if (ok) {
                    AbilityManager.ring(player, player.position(), 2.5,
                            ParticleTypes.CRIT);
                    thrustTrail(player, 1.2);
                }
                yield ok;
            }
            // 最上位細剣技: 光の尾を発しながら突進する貫通突き。
            // 発動には十分な助走 (sprint 8 blocks banked) が必要.
            case "FLASHING_PENETRATOR" -> {
                double banked = RUNUP.getOrDefault(player.getUUID(), 0.0);
                if (!player.isCreative() && banked < RUNUP_REQUIRED) {
                    player.displayClientMessage(Component.literal(
                            "フラッシング・ペネトレイターには助走が必要"
                                    + "（疾走 " + (int) banked + " / "
                                    + (int) RUNUP_REQUIRED + "m）"), true);
                    AbilityManager.sound(player,
                            SoundEvents.NOTE_BLOCK_BASS.value(), 0.7F, 0.6F);
                    yield false;
                }
                RUNUP.remove(player.getUUID());
                yield AbilityManager.swordSkill(player, now,
                        10 * 20, "フラッシング・ペネトレイター", p -> {
                            AbilityManager.dash(p, 2.4, 0.12);
                            thrustTrail(p, 1.2);
                            AbilityManager.skillConeDamage(p, 12.0, 0.93, 24.0F,
                                    ParticleTypes.END_ROD);
                            AbilityManager.ring(p, p.position(), 2.0,
                                    ParticleTypes.END_ROD);
                            AbilityManager.sound(p,
                                    SoundEvents.PLAYER_ATTACK_CRIT, 1.0F, 2.0F);
                        }, false);
            }
            default -> false;
        };
    }

    /** Straight thrust particle line at the given height. */
    private static void thrustTrail(ServerPlayer player, double height) {
        net.minecraft.world.phys.Vec3 dir = player.getLookAngle();
        net.minecraft.world.phys.Vec3 start =
                player.position().add(0, height, 0);
        for (double d = 0.5; d <= 4.0; d += 0.5) {
            net.minecraft.world.phys.Vec3 pos = start.add(dir.scale(d));
            player.serverLevel().sendParticles(ParticleTypes.CRIT,
                    pos.x, pos.y, pos.z, 1, 0.03, 0.03, 0.03, 0.0);
        }
    }

    // ---- fix119: 刀ソードスキル割当 ----

    /** Katana skill by item id, or null when not one of the 8 katana
     *  from fix118. Assignment (user, 2026-12-13): カタナ/村正/正宗 =
     *  絶空; the other five take 辻風/幻月/浮舟/緋扇/旋車 by name:
     *  童子切安綱 = 辻風 (demon-slayer, swift wind), 鬼丸国綱 = 緋扇
     *  (oni, scarlet fan), 三日月宗近 = 幻月 (crescent moon),
     *  大典太光世 = 旋車 (spinning wheel), 数珠丸恒次 = 浮舟
     *  (prayer beads, floating boat). ノダチ keeps 居合斬り below. */
    private static String katanaSkillName(ItemStack stack) {
        ResourceLocation id = BuiltInRegistries.ITEM.getKey(stack.getItem());
        if (id == null) {
            return null;
        }
        return switch (id.getPath()) {
            case "katana", "muramasa", "masamune" -> "ZEKKU";
            case "dojigiri_yasutsuna" -> "TSUJIKAZE";
            case "onimaru_kunitsuna" -> "HIOOGI";
            case "mikazuki_munechika" -> "GENGETSU";
            case "odenta_mitsuyo" -> "SENKURUMA";
            case "juzumaru_tsunetsugu" -> "UKIFUNE";
            default -> null;
        };
    }

    /** fix119 katana skills. Damage/cooldowns placeholder. */
    private static boolean katanaSkill(ServerPlayer player, int now,
                                       String skill) {
        return switch (skill) {
            // 絶空: single heavy iaido slash (シルヴァリー刀形態 is the
            // stronger buffed version: 34 + buffs, CD 12 s).
            case "ZEKKU" -> AbilityManager.swordSkill(player, now,
                    10 * 20, "絶空", p -> {
                        AbilityManager.dash(p, 1.9, 0.12);
                        AbilityManager.skillConeDamage(p, 9.0, 0.88, 26.0F,
                                ParticleTypes.CRIT);
                        slashArc(p, 1);
                        AbilityManager.sound(p,
                                SoundEvents.PLAYER_ATTACK_CRIT, 1.0F, 0.9F);
                    });
            // 辻風: wind-swift rush slash; bonus vs undead （童子切）.
            case "TSUJIKAZE" -> AbilityManager.swordSkill(player, now,
                    7 * 20, "辻風", p -> {
                        AbilityManager.dash(p, 2.2, 0.15);
                        net.minecraft.world.phys.Vec3 dir = p.getLookAngle();
                        for (LivingEntity t : AbilityManager.skillTargets(p, 10.0, true)) {
                            net.minecraft.world.phys.Vec3 to =
                                    t.position().subtract(p.position());
                            if (to.lengthSqr() > 0.01
                                    && to.normalize().dot(dir) >= 0.80) {
                                float dmg = 18.0F + (t.getMobType()
                                        == net.minecraft.world.entity.MobType.UNDEAD
                                        ? 8.0F : 0.0F);
                                AbilityManager.damage(p, t, dmg);
                                AbilityManager.knockback(t, p.position(), 0.5);
                            }
                        }
                        AbilityManager.ring(p, p.position().add(dir.scale(3.0)),
                                2.4, ParticleTypes.CLOUD);
                        AbilityManager.sound(p,
                                SoundEvents.PLAYER_ATTACK_SWEEP, 1.0F, 1.9F);
                    });
            // 緋扇: wide scarlet fan sweep that sets enemies ablaze.
            case "HIOOGI" -> AbilityManager.swordSkill(player, now,
                    8 * 20, "緋扇", p -> {
                        net.minecraft.world.phys.Vec3 dir = p.getLookAngle();
                        for (LivingEntity t : AbilityManager.skillTargets(p, 7.0, true)) {
                            net.minecraft.world.phys.Vec3 to =
                                    t.position().subtract(p.position());
                            if (to.lengthSqr() > 0.01
                                    && to.normalize().dot(dir) >= 0.35) {
                                AbilityManager.damage(p, t, 16.0F);
                                t.setSecondsOnFire(4);
                                AbilityManager.knockback(t, p.position(), 0.7);
                            }
                        }
                        AbilityManager.ring(p, p.position().add(dir.scale(2.5)),
                                3.4, ParticleTypes.FLAME);
                        AbilityManager.sound(p,
                                SoundEvents.PLAYER_ATTACK_SWEEP, 1.0F, 1.2F);
                    });
            // 幻月: three crescent slashes.
            case "GENGETSU" -> {
                boolean ok = AbilityManager.multiHitCombo(player, now,
                        9 * 20, "ソードスキル「幻月」", 3, 7.0F, 8);
                if (ok) {
                    slashArc(player, 3);
                    AbilityManager.ring(player, player.position(), 2.6,
                            ParticleTypes.END_ROD);
                }
                yield ok;
            }
            // 旋車: spinning wheel slash all around.
            case "SENKURUMA" -> AbilityManager.swordSkill(player, now,
                    9 * 20, "旋車", p -> {
                        for (LivingEntity t : AbilityManager.skillTargets(p, 5.5, true)) {
                            AbilityManager.damage(p, t, 15.0F);
                            AbilityManager.knockback(t, p.position(), 0.9);
                        }
                        AbilityManager.ring(p, p.position(), 3.0,
                                ParticleTypes.SWEEP_ATTACK);
                        AbilityManager.ring(p, p.position(), 5.0,
                                ParticleTypes.SWEEP_ATTACK);
                        AbilityManager.sound(p,
                                SoundEvents.PLAYER_ATTACK_SWEEP, 1.0F, 0.8F);
                    });
            // 浮舟: rising slash that launches enemies; prayer mends
            // the wielder a little when it connects.
            case "UKIFUNE" -> AbilityManager.swordSkill(player, now,
                    8 * 20, "浮舟", p -> {
                        AbilityManager.dash(p, 1.4, 0.3);
                        net.minecraft.world.phys.Vec3 dir = p.getLookAngle();
                        boolean hit = false;
                        for (LivingEntity t : AbilityManager.skillTargets(p, 6.0, true)) {
                            net.minecraft.world.phys.Vec3 to =
                                    t.position().subtract(p.position());
                            if (to.lengthSqr() > 0.01
                                    && to.normalize().dot(dir) >= 0.45) {
                                AbilityManager.damage(p, t, 14.0F);
                                t.setDeltaMovement(dir.x * 0.3, 0.95,
                                        dir.z * 0.3);
                                t.hurtMarked = true;
                                t.fallDistance = 0.0F;
                                hit = true;
                            }
                        }
                        if (hit) {
                            p.heal(2.0F);
                        }
                        AbilityManager.ring(p, p.position().add(dir.scale(2.0)),
                                2.2, ParticleTypes.END_ROD);
                        AbilityManager.sound(p,
                                SoundEvents.PLAYER_ATTACK_CRIT, 1.0F, 1.4F);
                    });
            default -> false;
        };
    }

    // ---- fix121: 曲刀ソードスキル割当 ----

    /** Curved-blade skill by item id, or null when not one of the 5
     *  curved blades. Assignment (user, 2026-12-13, 適当に): basic
     *  シミター/カトラス = リーパー, 突進技 タルワール/
     *  サーベル・オブ・サンタラム・ナイツ = フェル・クレセント,
     *  最上位 ペール・エッジ = トレブル・サイズ. */
    private static String curvedSkillName(ItemStack stack) {
        ResourceLocation id = BuiltInRegistries.ITEM.getKey(stack.getItem());
        if (id == null) {
            return null;
        }
        return switch (id.getPath()) {
            case "scimitar", "cutlass" -> "REAPER";
            case "talwar", "saber_of_santaram_knights" -> "FELL_CRESCENT";
            case "pale_edge" -> "TREBLE_SCYTHE";
            default -> null;
        };
    }

    /** fix121 curved-blade skills. Damage/cooldowns placeholder. */
    private static boolean curvedSkill(ServerPlayer player, int now,
                                       String skill) {
        return switch (skill) {
            // リーパー: 片手用曲刀の基本技。剣を振りかぶって斬る
            // (single overhead slash in front).
            case "REAPER" -> AbilityManager.swordSkill(player, now,
                    5 * 20, "リーパー", p -> {
                        AbilityManager.skillConeDamage(p, 6.0, 0.55, 11.0F,
                                ParticleTypes.SWEEP_ATTACK);
                        slashArc(p, 1);
                        AbilityManager.sound(p,
                                SoundEvents.PLAYER_ATTACK_SWEEP, 1.0F, 1.1F);
                    });
            // フェル・クレセント: 曲刀の上位スキルである突進技。
            // 4 m の距離を 0.4 秒で詰めて斬撃を放つ (fast dash slash;
            // the system-assist lunge covers the approach, the action
            // dashes through the target on arrival).
            case "FELL_CRESCENT" -> AbilityManager.swordSkill(player, now,
                    6 * 20, "フェル・クレセント", p -> {
                        AbilityManager.dash(p, 1.8, 0.1);
                        AbilityManager.skillConeDamage(p, 6.0, 0.6, 14.0F,
                                ParticleTypes.SWEEP_ATTACK);
                        AbilityManager.ring(p,
                                p.position().add(p.getLookAngle().scale(2.5)),
                                2.6, ParticleTypes.SWEEP_ATTACK);
                        AbilityManager.sound(p,
                                SoundEvents.PLAYER_ATTACK_SWEEP, 1.0F, 1.8F);
                    });
            // トレブル・サイズ: 3連続範囲攻撃。こまのように回転
            // しながら左から右へ3回斬る (three spinning AoE hits
            // all around, widening rings; invuln frames reset per hit
            // like the combo mechanism).
            case "TREBLE_SCYTHE" -> AbilityManager.swordSkill(player, now,
                    9 * 20, "トレブル・サイズ", p -> {
                        java.util.List<LivingEntity> targets =
                                AbilityManager.skillTargets(p, 5.0, true);
                        for (int hit = 0; hit < 3; hit++) {
                            for (LivingEntity t : targets) {
                                if (t.isAlive()) {
                                    t.invulnerableTime = 0;
                                    AbilityManager.damage(p, t, 6.0F);
                                }
                            }
                            AbilityManager.ring(p, p.position(),
                                    2.5 + hit, ParticleTypes.SWEEP_ATTACK);
                        }
                        for (LivingEntity t : targets) {
                            if (t.isAlive()) {
                                AbilityManager.knockback(t, p.position(), 0.7);
                            }
                        }
                        AbilityManager.sound(p,
                                SoundEvents.PLAYER_ATTACK_SWEEP, 1.0F, 0.9F);
                    });
            default -> false;
        };
    }

    // ---- fix123: 大剣ソードスキル割当 ----

    /** Greatsword skill by item id, or null when not a listed
     *  greatsword-frame weapon. Assignment (user, 2026-12-13, 適当に):
     *  スタウトブランド = カスケード (basic single overhead),
     *  斬馬刀 = トーレント (knockback), ノダチ = バックラッシュ
     *  (spinning horizontal; ノダチ is KATANA category but 大剣枠
     *  here, so this routing beats the 居合斬り fallback),
     *  グレートソード = カタラクト (2 overhead), オブジェクト・
     *  イレイザー・ツール = アバランシュ (dash overhead, strongest;
     *  fix352: moved from the deleted greatsword object_eraser).
     *  サイクロン goes to 夜空の剣 (canon: Kirito uses it with the
     *  one-hand 夜空の剣) on sneak + right-charge, so it never
     *  conflicts with 武装完全支配術 on plain right-charge. */
    private static String greatswordSkillName(ItemStack stack) {
        ResourceLocation id = BuiltInRegistries.ITEM.getKey(stack.getItem());
        if (id == null) {
            return null;
        }
        return switch (id.getPath()) {
            case "stout_brand" -> "CASCADE";
            case "zanbatou" -> "TORRENT";
            case "nodachi" -> "BACKLASH";
            case "greatsword" -> "CATARACT";
            // fix414: An Incarnate of the Radius = アバランシュ.
            case "an_incarnate_of_the_radius" -> "AVALANCHE";
            case "object_eraser_tool" -> "AVALANCHE";
            default -> null;
        };
    }

    /** fix123 greatsword skills. fix448: 大振り・長溜め・高火力
     *  (溜め1.5秒は AbilityManager.GREATSWORD_CHARGE_TICKS)。
     *  威力約1.6倍・範囲拡大・CD延長。数値は仮置き。 */
    private static boolean greatswordSkill(ServerPlayer player, int now,
                                           String skill) {
        return switch (skill) {
            // カスケード: 単発上段斬り。大振りで前方を広く薙ぐ.
            case "CASCADE" -> AbilityManager.swordSkill(player, now,
                    8 * 20, "カスケード", p -> {
                        AbilityManager.skillConeDamage(p, 8.0, 0.35, 26.0F,
                                ParticleTypes.SWEEP_ATTACK);
                        greatSlashArc(p, 1);
                        AbilityManager.ring(p,
                                p.position().add(p.getLookAngle().scale(3.0)),
                                3.6, ParticleTypes.SWEEP_ATTACK);
                        AbilityManager.sound(p,
                                SoundEvents.PLAYER_ATTACK_SWEEP, 1.0F, 0.6F);
                    });
            // トーレント: ノックバック用。柄での打撃で相手を弾き飛ばす
            // (damage up too, huge knockback in a wide front arc).
            case "TORRENT" -> AbilityManager.swordSkill(player, now,
                    9 * 20, "トーレント", p -> {
                        net.minecraft.world.phys.Vec3 dir = p.getLookAngle();
                        for (LivingEntity t : AbilityManager.skillTargets(p, 7.0, true)) {
                            net.minecraft.world.phys.Vec3 to =
                                    t.position().subtract(p.position());
                            if (to.lengthSqr() > 0.01
                                    && to.normalize().dot(dir) >= 0.1) {
                                AbilityManager.damage(p, t, 10.0F);
                                AbilityManager.knockback(t, p.position(), 2.8);
                            }
                        }
                        AbilityManager.ring(p,
                                p.position().add(dir.scale(2.5)), 3.4,
                                ParticleTypes.CLOUD);
                        AbilityManager.sound(p,
                                SoundEvents.PLAYER_ATTACK_KNOCKBACK, 1.0F, 0.55F);
                    });
            // バックラッシュ: 右の背中を向けた体勢から反時計回りに
            // 回転しつつ水平斬り (all around; enemies behind take more).
            case "BACKLASH" -> AbilityManager.swordSkill(player, now,
                    10 * 20, "バックラッシュ", p -> {
                        net.minecraft.world.phys.Vec3 dir = p.getLookAngle();
                        for (LivingEntity t : AbilityManager.skillTargets(p, 7.5, true)) {
                            net.minecraft.world.phys.Vec3 to =
                                    t.position().subtract(p.position());
                            boolean behind = to.lengthSqr() > 0.01
                                    && to.normalize().dot(dir) < 0.0;
                            AbilityManager.damage(p, t, behind ? 32.0F : 20.0F);
                            AbilityManager.knockback(t, p.position(), 1.2);
                        }
                        AbilityManager.ring(p, p.position(), 6.0,
                                ParticleTypes.SWEEP_ATTACK);
                        AbilityManager.sound(p,
                                SoundEvents.PLAYER_ATTACK_SWEEP, 1.0F, 0.8F);
                    });
            // カタラクト: 2連撃。上段斬りを大振りで連続で繰り出す
            // (間隔も広げて重さを出す).
            case "CATARACT" -> {
                boolean ok = AbilityManager.multiHitCombo(player, now,
                        11 * 20, "ソードスキル「カタラクト」", 2, 16.0F, 13);
                if (ok) {
                    greatSlashArc(player, 2);
                }
                yield ok;
            }
            // アバランシュ: 上段ダッシュ技。突進して斬り下ろす.
            case "AVALANCHE" -> AbilityManager.swordSkill(player, now,
                    13 * 20, "アバランシュ", p -> {
                        AbilityManager.dash(p, 1.9, 0.25);
                        AbilityManager.skillConeDamage(p, 9.0, 0.4, 38.0F,
                                ParticleTypes.CRIT);
                        greatSlashArc(p, 1);
                        AbilityManager.ring(p,
                                p.position().add(p.getLookAngle().scale(3.5)),
                                4.0, ParticleTypes.CLOUD);
                        AbilityManager.sound(p,
                                SoundEvents.PLAYER_ATTACK_CRIT, 1.0F, 0.5F);
                    });
            default -> false;
        };
    }

    /** fix448: 大剣用の大きな斬撃弧 (slashArc より遠く・高く・太く). */
    private static void greatSlashArc(ServerPlayer player, int arcs) {
        net.minecraft.world.phys.Vec3 dir = player.getLookAngle();
        net.minecraft.world.phys.Vec3 side =
                dir.cross(new net.minecraft.world.phys.Vec3(0, 1, 0));
        if (side.lengthSqr() > 0.001) {
            side = side.normalize();
        }
        for (int a = 0; a < arcs; a++) {
            double offset = (a - (arcs - 1) / 2.0) * 0.9;
            boolean down = a % 2 == 0;
            for (int i = 0; i < 14; i++) {
                double f = i / 13.0;
                double y = down ? 3.4 - f * 3.0 : 0.4 + f * 3.0;
                net.minecraft.world.phys.Vec3 pos = player.position()
                        .add(dir.x * 3.2 + side.x * offset, y,
                                dir.z * 3.2 + side.z * offset);
                player.serverLevel().sendParticles(ParticleTypes.CRIT,
                        pos.x, pos.y, pos.z, 3, 0.12, 0.12, 0.12, 0.0);
                player.serverLevel().sendParticles(
                        ParticleTypes.SWEEP_ATTACK,
                        pos.x, pos.y, pos.z, 1, 0.05, 0.05, 0.05, 0.0);
            }
        }
    }

    // ---- fix139: 槍ソードスキル割当 ----

    /** Lance skill by item id, or null when not one of the 4 lances
     *  (plus ギルティソーン, a sword since fix378 but keeping its
     *  dedicated skill). Assignment (user, 2026-12-13, 適当に):
     *  basic スマートランス/ガードランス = フェイタル・スラスト,
     *  クロススピア/十文字槍 = ヘリカル・トワイス,
     *  ギルティソーン = リヴォーブ・アーツ
     *  (advancing spin into an overhead slam, strongest). */
    private static String lanceSkillName(ItemStack stack) {
        ResourceLocation id = BuiltInRegistries.ITEM.getKey(stack.getItem());
        if (id == null) {
            return null;
        }
        return switch (id.getPath()) {
            case "smart_lance", "guard_lance" -> "FATAL_THRUST";
            case "cross_spear", "jumonji_yari" -> "HELICAL_TWICE";
            case "guilty_thorn" -> "REVOVE_ARTS";
            default -> null;
        };
    }

    /** fix139 lance skills. Damage/cooldowns placeholder. */
    private static boolean lanceSkill(ServerPlayer player, int now,
                                      String skill) {
        return switch (skill) {
            // フェイタル・スラスト: 一歩踏み込みながら強力な突き。
            // 直後、槍の先端に無数の衝撃波が発生 (step-in thrust,
            // then shockwave rings burst from the spear tip).
            case "FATAL_THRUST" -> AbilityManager.swordSkill(player, now,
                    7 * 20, "フェイタル・スラスト", p -> {
                        AbilityManager.dash(p, 1.2, 0.15);
                        AbilityManager.skillConeDamage(p, 10.0, 0.95, 16.0F,
                                ParticleTypes.CRIT);
                        net.minecraft.world.phys.Vec3 tip = p.position()
                                .add(p.getLookAngle().scale(4.0))
                                .add(0.0, 1.2, 0.0);
                        for (double r = 0.8; r <= 3.2; r += 0.8) {
                            AbilityManager.ring(p, tip, r,
                                    ParticleTypes.CLOUD);
                        }
                        AbilityManager.sound(p,
                                SoundEvents.PLAYER_ATTACK_CRIT, 1.0F, 0.9F);
                    });
            // ヘリカル・トワイス: 体を捻って一瞬の溜めを作り、
            // 前進しながら回転攻撃を繰り出す (twist, then advance
            // with two spinning hits all around).
            case "HELICAL_TWICE" -> AbilityManager.swordSkill(player, now,
                    8 * 20, "ヘリカル・トワイス", p -> {
                        AbilityManager.dash(p, 1.5, 0.1);
                        java.util.List<LivingEntity> targets =
                                AbilityManager.skillTargets(p, 5.0, true);
                        for (int hit = 0; hit < 2; hit++) {
                            for (LivingEntity t : targets) {
                                if (t.isAlive()) {
                                    t.invulnerableTime = 0;
                                    AbilityManager.damage(p, t, 7.0F);
                                }
                            }
                            AbilityManager.ring(p, p.position(),
                                    3.0 + hit * 1.5,
                                    ParticleTypes.SWEEP_ATTACK);
                        }
                        AbilityManager.sound(p,
                                SoundEvents.PLAYER_ATTACK_SWEEP, 1.0F, 1.2F);
                    });
            // リヴォーブ・アーツ: 回転攻撃をしながら前進し、最後に
            // 槍を振りかぶって叩き付ける (advancing spin x3, then an
            // overhead slam in front with knockback).
            case "REVOVE_ARTS" -> AbilityManager.swordSkill(player, now,
                    10 * 20, "リヴォーブ・アーツ", p -> {
                        AbilityManager.dash(p, 1.6, 0.1);
                        java.util.List<LivingEntity> targets =
                                AbilityManager.skillTargets(p, 5.5, true);
                        for (int hit = 0; hit < 3; hit++) {
                            for (LivingEntity t : targets) {
                                if (t.isAlive()) {
                                    t.invulnerableTime = 0;
                                    AbilityManager.damage(p, t, 6.0F);
                                }
                            }
                            AbilityManager.ring(p, p.position(),
                                    2.5 + hit, ParticleTypes.SWEEP_ATTACK);
                        }
                        // 叩き付け: final slam in front.
                        net.minecraft.world.phys.Vec3 dir =
                                p.getLookAngle();
                        for (LivingEntity t : targets) {
                            if (!t.isAlive()) {
                                continue;
                            }
                            net.minecraft.world.phys.Vec3 to =
                                    t.position().subtract(p.position());
                            if (to.lengthSqr() > 0.01
                                    && to.normalize().dot(dir) >= 0.3) {
                                t.invulnerableTime = 0;
                                AbilityManager.damage(p, t, 12.0F);
                                AbilityManager.knockback(t, p.position(),
                                        1.4);
                            }
                        }
                        AbilityManager.ring(p,
                                p.position().add(dir.scale(3.0)), 3.0,
                                ParticleTypes.CLOUD);
                        AbilityManager.sound(p,
                                SoundEvents.PLAYER_ATTACK_CRIT, 1.0F, 0.6F);
                    });
            default -> false;
        };
    }

    /** fix123: 夜空の剣 サイクロン (旋回斬り). Sneak + right-charge
     *  only, called from AbilityManager before 武装完全支配術, so
     *  plain right-charge / X memory are untouched. */
    public static boolean nightSkyCyclone(ServerPlayer player, int now) {
        return AbilityManager.swordSkill(player, now, 9 * 20, "サイクロン",
                p -> {
                    for (LivingEntity t : AbilityManager.skillTargets(p, 5.5, true)) {
                        AbilityManager.damage(p, t, 16.0F);
                        AbilityManager.knockback(t, p.position(), 0.9);
                    }
                    AbilityManager.ring(p, p.position(), 3.0,
                            ParticleTypes.SWEEP_ATTACK);
                    AbilityManager.ring(p, p.position(), 5.0,
                            ParticleTypes.SWEEP_ATTACK);
                    AbilityManager.sound(p,
                            SoundEvents.PLAYER_ATTACK_SWEEP, 1.0F, 1.3F);
                });
    }

    // ---- fix125: 斧ソードスキル 蒼風斬 ----

    /** fix125 axe skill: ザッカライト流《蒼風斬》. Single diagonal
     *  slash with two variations (user, 2026-12-13): plain right-charge
     *  = 右上から斬り下ろす重い斜め斬り; sneak + right-charge =
     *  左下からの斬り上げで抜き打ち (fast rising draw slash with a
     *  dash and a launch, shorter cooldown). Assigned to the AXE
     *  category （ハーシュ・ハチェット); SCYTHE keeps
     *  ワールウィンド, HAMMER is fix127 鍛冶撃. Damage/cooldowns placeholder. */
    private static boolean axeSkill(ServerPlayer player, int now) {
        boolean drawSlash = player.isShiftKeyDown();
        return AbilityManager.swordSkill(player, now,
                (drawSlash ? 5 : 7) * 20,
                drawSlash ? "蒼風斬（抜き打ち）" : "蒼風斬", p -> {
                    if (drawSlash) {
                        // 抜き打ち: dash in low, slash up from lower-left.
                        AbilityManager.dash(p, 1.6, 0.2);
                        net.minecraft.world.phys.Vec3 dir = p.getLookAngle();
                        for (LivingEntity t : AbilityManager.skillTargets(p, 7.0, true)) {
                            net.minecraft.world.phys.Vec3 to =
                                    t.position().subtract(p.position());
                            if (to.lengthSqr() > 0.01
                                    && to.normalize().dot(dir) >= 0.5) {
                                AbilityManager.damage(p, t, 15.0F);
                                t.setDeltaMovement(dir.x * 0.4, 0.7,
                                        dir.z * 0.4);
                                t.hurtMarked = true;
                                t.fallDistance = 0.0F;
                            }
                        }
                        diagonalArc(p, true);
                        AbilityManager.sound(p,
                                SoundEvents.PLAYER_ATTACK_CRIT, 1.0F, 1.5F);
                    } else {
                        // 右上から斬り下ろす単発斜め斬り (heavy).
                        AbilityManager.skillConeDamage(p, 6.5, 0.5, 18.0F,
                                ParticleTypes.SWEEP_ATTACK);
                        diagonalArc(p, false);
                        AbilityManager.sound(p,
                                SoundEvents.PLAYER_ATTACK_SWEEP, 1.0F, 0.8F);
                    }
                });
    }

    /** Diagonal slash-arc particles in front: upper-right to
     *  lower-left when rising=false （斬り下ろし）, lower-left to
     *  upper-right when rising=true （斬り上げ）. Blue wind trail
     *  （蒼風） via END_ROD + SWEEP_ATTACK. */
    private static void diagonalArc(ServerPlayer player, boolean rising) {
        net.minecraft.world.phys.Vec3 dir = player.getLookAngle();
        net.minecraft.world.phys.Vec3 side =
                dir.cross(new net.minecraft.world.phys.Vec3(0, 1, 0));
        if (side.lengthSqr() > 0.001) {
            side = side.normalize();
        }
        for (int i = 0; i < 12; i++) {
            double f = i / 11.0;
            double along = rising ? f : 1.0 - f;
            double lateral = (along - 0.5) * 3.2;
            double y = 0.3 + along * 2.2;
            net.minecraft.world.phys.Vec3 pos = player.position()
                    .add(dir.x * 2.4 + side.x * lateral, y,
                            dir.z * 2.4 + side.z * lateral);
            player.serverLevel().sendParticles(ParticleTypes.SWEEP_ATTACK,
                    pos.x, pos.y, pos.z, 1, 0.05, 0.05, 0.05, 0.0);
            player.serverLevel().sendParticles(ParticleTypes.END_ROD,
                    pos.x, pos.y, pos.z, 1, 0.05, 0.05, 0.05, 0.01);
        }
    }

    /** fix127 hammer skill: 鍛冶撃. After the long 2 s wind-up the
     *  hammer slams the ground in front: heavy AoE damage around the
     *  impact point, big knockback + launch and brief slowness. No
     *  lunge (the player plants and swings) and no terrain damage.
     *  Damage/cooldown placeholder. */
    private static boolean hammerSkill(ServerPlayer player, int now) {
        // fix373: 雷槌ミョルニルは雷を纏う鍛冶撃（威力20→32、
        // 当たった敵全員に落雷＋着弾点にも落雷）。
        boolean thunder = player.getMainHandItem().is(ModSaopItems.MJOLNIR.get());
        return AbilityManager.swordSkill(player, now, 12 * 20,
                thunder ? "雷槌撃" : "鍛冶撃",
                p -> {
                    net.minecraft.world.phys.Vec3 look = p.getLookAngle();
                    net.minecraft.world.phys.Vec3 flat =
                            new net.minecraft.world.phys.Vec3(
                                    look.x, 0, look.z);
                    if (flat.lengthSqr() > 0.001) {
                        flat = flat.normalize();
                    }
                    net.minecraft.world.phys.Vec3 impact = p.position()
                            .add(flat.scale(2.5));
                    for (LivingEntity t : AbilityManager.skillTargets(p, 7.0,
                            true)) {
                        if (t.position().distanceToSqr(impact) > 16.0) {
                            continue; // outside the 4 m slam radius
                        }
                        AbilityManager.damage(p, t, thunder ? 32.0F : 20.0F);
                        if (thunder) {
                            com.example.saomod.item.HammerItem
                                    .strikeLightning(p, t);
                        }
                        AbilityManager.knockback(t, impact, 1.2);
                        net.minecraft.world.phys.Vec3 v =
                                t.getDeltaMovement();
                        t.setDeltaMovement(v.x, 0.55, v.z);
                        t.hurtMarked = true;
                        AbilityManager.effect(t,
                                net.minecraft.world.effect.MobEffects
                                        .MOVEMENT_SLOWDOWN, 40, 1);
                    }
                    AbilityManager.ring(p, impact, 2.0,
                            ParticleTypes.CLOUD);
                    AbilityManager.ring(p, impact, 3.8,
                            ParticleTypes.CLOUD);
                    p.serverLevel().sendParticles(ParticleTypes.EXPLOSION,
                            impact.x, impact.y + 0.5, impact.z,
                            3, 0.6, 0.3, 0.6, 0.0);
                    if (thunder) {
                        AbilityManager.ring(p, impact, 3.0,
                                ParticleTypes.ELECTRIC_SPARK);
                        AbilityManager.sound(p,
                                SoundEvents.LIGHTNING_BOLT_THUNDER,
                                1.0F, 0.9F);
                    }
                    AbilityManager.sound(p, SoundEvents.ANVIL_LAND,
                            1.0F, 0.6F);
                    AbilityManager.sound(p,
                            SoundEvents.GENERIC_EXPLODE, 0.5F, 0.7F);
                }, false);
    }

    /** X key entry point for throwing weapons only （シングルシュート）. */
    public static boolean tryThrowingSwordSkill(ServerPlayer player, int now) {
        ResourceLocation id = BuiltInRegistries.ITEM.getKey(player.getMainHandItem().getItem());
        if (id == null || !"THROWING".equals(ModSaopItems.CATEGORY.get(id.getPath()))) {
            return false;
        }
        return singleShoot(player, now);
    }

    private static boolean singleShoot(ServerPlayer player, int now) {
        return AbilityManager.swordSkill(player, now, 5 * 20, "シングルシュート", p -> {
            AbilityManager.skillConeDamage(p, 20.0, 0.98, 8.0F, ParticleTypes.CRIT);
        }, false);
    }

    public static boolean trySwordSkill(ServerPlayer player, int now) {
        // スターバーストストリーム ONLY for エリュシデータ +
        // ダークリパルサー (fix16). Other dual-wield pairs keep the
        // main-hand category skill below. (handleChargeRelease already
        // routes the pair first; kept for direct callers.)
        if (DualWield.isStarburstPair(player)) {
            return AbilityManager.starburstStream(player, now);
        }
        // fix161: アイテムNBTで付けられたソードスキル（概念レジストリ
        // SwordSkill）があればそれを優先。タグが無いアイテムは従来の
        // カテゴリ／階層割当のまま（既存割当は不変）。
        if (SwordSkill.assigned(player.getMainHandItem()) != null) {
            return SwordSkill.tryAssigned(player, now);
        }
        // fix116: 片手直剣階層 (バニラ剣・ムラマサF9含む) が
        // カテゴリ共通スキルより優先。メイトチョッパー専用は下。
        String tier = straightSwordTier(player.getMainHandItem());
        if (tier != null) {
            return straightSwordSkill(player, now, tier);
        }
        // fix117: レイピア階層 (素材レイピア含む).
        String rapier = rapierTier(player.getMainHandItem());
        if (rapier != null) {
            return rapierSkill(player, now, rapier);
        }
        // fix119: 刀8振りの割当スキル (ノダチは下の居合斬り).
        String katana = katanaSkillName(player.getMainHandItem());
        if (katana != null) {
            return katanaSkill(player, now, katana);
        }
        // fix121: 曲刀5種の割当スキル.
        String curved = curvedSkillName(player.getMainHandItem());
        if (curved != null) {
            return curvedSkill(player, now, curved);
        }
        // fix123: 大剣枠の割当スキル (ノダチ含む).
        String greatsword = greatswordSkillName(player.getMainHandItem());
        if (greatsword != null) {
            return greatswordSkill(player, now, greatsword);
        }
        // fix139: 槍4種の割当スキル (剣のギルティソーン含む fix378).
        String lance = lanceSkillName(player.getMainHandItem());
        if (lance != null) {
            return lanceSkill(player, now, lance);
        }
        if (player.getMainHandItem().getItem() instanceof GunItem gun
                && gun.gunClass() == GunItem.GunClass.LIGHTBLADE) {
            return AbilityManager.swordSkill(player, now, 6 * 20, "フォトン・スラッシュ", p -> {
                AbilityManager.dash(p, 1.4, 0.2);
                AbilityManager.skillConeDamage(p, 7.0, 0.7, 14.0F, ParticleTypes.END_ROD);
                AbilityManager.sound(p, SoundEvents.BEACON_AMBIENT, 0.8F, 2.0F);
            });
        }
        // fix115: メイトチョッパー専用スキル ラピッドバイト (中級突進技),
        // instead of the dagger-category ケイナイン below.
        if (player.getMainHandItem().is(ModSaopItems.MATE_CHOPPER.get())) {
            return AbilityManager.rapidBite(player, now);
        }
        ResourceLocation id = BuiltInRegistries.ITEM.getKey(player.getMainHandItem().getItem());
        if (id == null) {
            return false;
        }
        String category = ModSaopItems.CATEGORY.get(id.getPath());
        if (category == null) {
            return false;
        }
        return switch (category) {
            // fix117: listed rapiers are routed by tier above; fallback.
            case "RAPIER" -> rapierSkill(player, now, "LINEAR");
            // fix115: 短剣/ナイフ全体のソードスキルはケイナイン
            // (下段からの突き上げ技): rush in low and thrust upward,
            // launching enemies in front into the air.
            case "DAGGER", "KNIFE" -> AbilityManager.swordSkill(player, now, 5 * 20, "ケイナイン", p -> {
                AbilityManager.dash(p, 1.3, 0.1);
                net.minecraft.world.phys.Vec3 dir = p.getLookAngle();
                for (LivingEntity t : AbilityManager.skillTargets(p, 5.5, true)) {
                    net.minecraft.world.phys.Vec3 to =
                            t.position().subtract(p.position());
                    if (to.lengthSqr() > 0.01
                            && to.normalize().dot(dir) >= 0.5) {
                        AbilityManager.damage(p, t, 12.0F);
                        // 突き上げ: launch upward, slight forward push.
                        t.setDeltaMovement(dir.x * 0.35, 0.85, dir.z * 0.35);
                        t.hurtMarked = true;
                        t.fallDistance = 0.0F;
                    }
                }
                // Rising slash arc from low to high in front.
                for (int i = 0; i < 10; i++) {
                    double f = i / 9.0;
                    net.minecraft.world.phys.Vec3 pos = p.position()
                            .add(dir.x * (1.2 + f * 1.6), 0.2 + f * 2.2,
                                    dir.z * (1.2 + f * 1.6));
                    p.serverLevel().sendParticles(ParticleTypes.CRIT,
                            pos.x, pos.y, pos.z, 2, 0.15, 0.15, 0.15, 0.0);
                }
                AbilityManager.sound(p, SoundEvents.PLAYER_ATTACK_CRIT, 1.0F, 1.6F);
            });
            // fix121: listed curved blades are routed by assignment
            // above; fallback for any other CURVED-category item.
            case "CURVED" -> curvedSkill(player, now, "REAPER");
            case "KATANA" -> AbilityManager.swordSkill(player, now, 8 * 20, "居合斬り", p -> {
                AbilityManager.dash(p, 1.8, 0.1);
                AbilityManager.skillConeDamage(p, 9.0, 0.85, 16.0F, ParticleTypes.CRIT);
            });
            // fix123: listed greatswords routed above; fallback カスケード.
            case "GREATSWORD" -> greatswordSkill(player, now, "CASCADE");
            // fix125: 斧はザッカライト流《蒼風斬》 (single diagonal
            // slash; sneak = 抜き打ち斬り上げ). 鎚・鎌は従来通り.
            case "AXE" -> axeSkill(player, now);
            // fix127: ハンマーは2秒強く溜めて叩く重撃「鍛冶撃」
            // (charge gate in AbilityManager). 鎌はワールウィンド維持.
            case "HAMMER" -> hammerSkill(player, now);
            case "SCYTHE" ->
                    AbilityManager.swordSkill(player, now, 10 * 20, "ワールウィンド", p -> {
                        for (LivingEntity t : AbilityManager.skillTargets(p, 6.0, true)) {
                            AbilityManager.damage(p, t, 14.0F);
                            AbilityManager.knockback(t, p.position(), 0.9);
                        }
                        AbilityManager.ring(p, p.position(), 5.0, ParticleTypes.SWEEP_ATTACK);
                        AbilityManager.sound(p, SoundEvents.PLAYER_ATTACK_SWEEP, 1.0F, 0.7F);
                    });
            // fix132: フラグ・オブ・バラーは設置型でソードスキルなし。
            case "FLAG" -> false;
            // fix139: listed lances routed above; fallback フェイタル・スラスト.
            case "LANCE" -> lanceSkill(player, now, "FATAL_THRUST");
            case "THROWING" -> singleShoot(player, now);
            // fix116: listed straight swords are routed by tier above;
            // this is only a fallback for other SWORD-category items.
            default -> straightSwordSkill(player, now, "VORPAL_STRIKE");
        };
    }
}
