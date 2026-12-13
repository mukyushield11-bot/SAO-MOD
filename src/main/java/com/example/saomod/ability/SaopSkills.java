package com.example.saomod.ability;

import com.example.saomod.ModSaopItems;
import com.example.saomod.item.GunItem;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.LivingEntity;

/**
 * Sword skills by weapon category for SAOP weapons and light blades.
 * Activated by right-click charge release (see ChargeAbilityItem), except
 * throwing weapons whose right-click throws: their シングルシュート stays
 * on the X key. Skills lunge toward the nearest enemy (system assist),
 * except the ranged シングルシュート. Cooldowns placeholder 5-10 s,
 * creative = no cooldown (handled in AbilityManager.swordSkill).
 */
public class SaopSkills {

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
            AbilityManager.coneDamage(p, 20.0, 0.98, 8.0F, ParticleTypes.CRIT);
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
        if (player.getMainHandItem().getItem() instanceof GunItem gun
                && gun.gunClass() == GunItem.GunClass.LIGHTBLADE) {
            return AbilityManager.swordSkill(player, now, 6 * 20, "フォトン・スラッシュ", p -> {
                AbilityManager.dash(p, 1.4, 0.2);
                AbilityManager.coneDamage(p, 7.0, 0.7, 14.0F, ParticleTypes.END_ROD);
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
            case "RAPIER" -> AbilityManager.swordSkill(player, now, 5 * 20, "リニアー", p -> {
                AbilityManager.dash(p, 1.5, 0.15);
                AbilityManager.coneDamage(p, 8.0, 0.92, 11.0F, ParticleTypes.CRIT);
            });
            // fix115: 短剣/ナイフ全体のソードスキルはケイナイン
            // (下段からの突き上げ技): rush in low and thrust upward,
            // launching enemies in front into the air.
            case "DAGGER", "KNIFE" -> AbilityManager.swordSkill(player, now, 5 * 20, "ケイナイン", p -> {
                AbilityManager.dash(p, 1.3, 0.1);
                net.minecraft.world.phys.Vec3 dir = p.getLookAngle();
                for (LivingEntity t : AbilityManager.enemies(p, 5.5, true)) {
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
            case "CURVED" -> AbilityManager.swordSkill(player, now, 7 * 20, "フェル・クレセント", p -> {
                for (LivingEntity t : AbilityManager.enemies(p, 5.0, true)) {
                    AbilityManager.damage(p, t, 10.0F);
                    AbilityManager.knockback(t, p.position(), 0.6);
                }
                AbilityManager.ring(p, p.position(), 4.0, ParticleTypes.SWEEP_ATTACK);
            });
            case "KATANA" -> AbilityManager.swordSkill(player, now, 8 * 20, "居合斬り", p -> {
                AbilityManager.dash(p, 1.8, 0.1);
                AbilityManager.coneDamage(p, 9.0, 0.85, 16.0F, ParticleTypes.CRIT);
            });
            case "AXE", "HAMMER", "GREATSWORD", "SCYTHE" ->
                    AbilityManager.swordSkill(player, now, 10 * 20, "ワールウィンド", p -> {
                        for (LivingEntity t : AbilityManager.enemies(p, 6.0, true)) {
                            AbilityManager.damage(p, t, 14.0F);
                            AbilityManager.knockback(t, p.position(), 0.9);
                        }
                        AbilityManager.ring(p, p.position(), 5.0, ParticleTypes.SWEEP_ATTACK);
                        AbilityManager.sound(p, SoundEvents.PLAYER_ATTACK_SWEEP, 1.0F, 0.7F);
                    });
            case "LANCE", "FLAG" -> AbilityManager.swordSkill(player, now, 7 * 20, "フェイタル・スラスト", p -> {
                AbilityManager.dash(p, 1.2, 0.15);
                AbilityManager.coneDamage(p, 10.0, 0.95, 14.0F, ParticleTypes.CRIT);
            });
            case "THROWING" -> singleShoot(player, now);
            default -> AbilityManager.swordSkill(player, now, 6 * 20, "ヴォーパル・ストライク", p -> {
                AbilityManager.dash(p, 1.4, 0.2);
                AbilityManager.coneDamage(p, 7.0, 0.8, 13.0F, ParticleTypes.CRIT);
            });
        };
    }
}
