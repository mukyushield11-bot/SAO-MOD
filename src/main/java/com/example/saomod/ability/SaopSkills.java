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
            case "DAGGER", "KNIFE" -> AbilityManager.swordSkill(player, now, 5 * 20, "フェイタル・スラッシュ", p -> {
                AbilityManager.dash(p, 1.3, 0.2);
                AbilityManager.coneDamage(p, 6.0, 0.6, 12.0F, ParticleTypes.CRIT);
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
