package com.example.saomod.fx;

import com.example.saomod.SaoMod;
import com.example.saomod.ability.DualWield;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.entity.living.LivingDamageEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.joml.Vector3f;

/**
 * fix393: 剣で切ったときの赤い斬撃エフェクト（参考画像の
 * SAO風ダメージ演出）。実際にダメージが通った近接の斬撃だけに、
 * 胴体を斜めに走る明るい赤の斬撃線＋周囲へ飛び散る暗赤の
 * 破片・飛沫を出す。ダメージが大きいほど／トドメほど派手。
 *
 * <p>判定は LivingDamageEvent（防具・盾ブロック後の実ダメージ）
 * なので、盾で完全に防がれた斬撃や無効化された攻撃では出ない。
 * 攻撃側はプレイヤーに限らず剣を持つMOB（ユウキ等）も対象。
 * 飛び道具・銃・鞭・斧/ハンマー/槍/鎌は対象外
 * ({@link DualWield#isSwordLike} 準拠)。遠距離の範囲ダメージで
 * 画面中が赤くならないよう、攻撃者から6m以内の命中だけ。
 * サーバー側パーティクルなので全クライアントに見える。
 * プロトコル変更なし。
 */
@Mod.EventBusSubscriber(modid = SaoMod.MOD_ID)
public final class SlashHitEffect {

    /** 明るい赤: 斬撃線のコア。 */
    private static final DustParticleOptions SLASH_CORE =
            new DustParticleOptions(new Vector3f(1.0F, 0.16F, 0.14F), 1.7F);
    /** 赤: 破片の主色。 */
    private static final DustParticleOptions SHARD_RED =
            new DustParticleOptions(new Vector3f(0.82F, 0.05F, 0.07F), 1.35F);
    /** 暗赤: 大きめの破片・飛沫。 */
    private static final DustParticleOptions SHARD_DARK =
            new DustParticleOptions(new Vector3f(0.48F, 0.02F, 0.05F), 1.6F);
    /** 淡い赤: 小さな飛沫のアクセント。 */
    private static final DustParticleOptions DROP_PALE =
            new DustParticleOptions(new Vector3f(1.0F, 0.38F, 0.34F), 1.1F);

    /** 攻撃者からこの距離以内の命中だけ演出する。 */
    private static final double MAX_RANGE_SQR = 6.0 * 6.0;

    private SlashHitEffect() {}

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onLivingDamage(LivingDamageEvent event) {
        float amount = event.getAmount();
        if (amount <= 0.0F || event.isCanceled()) {
            return;
        }
        LivingEntity target = event.getEntity();
        if (target.level().isClientSide || target instanceof ArmorStand
                || target.isInvisible()) {
            return;
        }
        // Direct melee only: the attacker itself is the direct entity
        // (projectiles / thrown weapons / gun hitscan are excluded).
        if (!(event.getSource().getEntity() instanceof LivingEntity attacker)
                || event.getSource().getDirectEntity() != attacker
                || attacker == target) {
            return;
        }
        if (!DualWield.isSwordLike(attacker.getMainHandItem())
                && !DualWield.isSwordLike(attacker.getOffhandItem())) {
            return;
        }
        if (attacker.distanceToSqr(target) > MAX_RANGE_SQR) {
            return;
        }
        boolean killingBlow = amount >= target.getHealth();
        slash((ServerLevel) target.level(), attacker, target,
                amount, killingBlow);
    }

    private static void slash(ServerLevel level, LivingEntity attacker,
                              LivingEntity target, float amount,
                              boolean killingBlow) {
        RandomSource random = level.random;
        // 0..1: 大ダメージほど派手。トドメは最大。
        double intensity = killingBlow ? 1.0
                : Math.min(1.0, 0.25 + amount / 28.0);
        double scale = Math.max(0.7,
                Math.min(2.4, target.getBbWidth() * 1.15));
        double height = target.getBbHeight();
        Vec3 centre = target.position().add(0.0, height * 0.58, 0.0);

        // Attacker -> target axis; the slash plane faces the attacker.
        Vec3 dir = target.position().subtract(attacker.position());
        dir = new Vec3(dir.x, 0.0, dir.z);
        if (dir.lengthSqr() < 1.0E-4) {
            Vec3 look = attacker.getLookAngle();
            dir = new Vec3(look.x, 0.0, look.z);
        }
        dir = dir.normalize();
        Vec3 side = new Vec3(-dir.z, 0.0, dir.x);
        // Surface point toward the attacker so the streak sits on
        // the body instead of inside it.
        Vec3 surface = centre.subtract(
                dir.scale(target.getBbWidth() * 0.42));

        // 1) 斬撃線: 胴体を斜めに走る明るい赤の筋。向きは毎回
        //    ランダム（右下がり／左下がり）。
        double sign = random.nextBoolean() ? 1.0 : -1.0;
        double half = 0.72 * scale;
        int streak = 13;
        for (int i = 0; i < streak; i++) {
            double f = i / (double) (streak - 1) - 0.5; // -0.5..0.5
            Vec3 pos = surface
                    .add(side.scale(f * 2.0 * half))
                    .add(0.0, -sign * f * 1.5 * half, 0.0)
                    .add(dir.scale(-Math.cos(f * Math.PI) * 0.10));
            // count=0: offset params become the particle velocity.
            Vec3 vel = side.scale(sign * 0.05)
                    .add(0.0, -0.045, 0.0)
                    .add(dir.scale(0.03));
            level.sendParticles(SLASH_CORE, pos.x, pos.y, pos.z,
                    0, vel.x, vel.y, vel.z, 1.0);
            if (i % 3 == 1) {
                level.sendParticles(SHARD_RED, pos.x, pos.y, pos.z,
                        0, vel.x * 1.6, vel.y, vel.z * 1.6, 1.0);
            }
        }

        // 2) 破片・飛沫: fix462で激減（連撃で画面が赤い四角で
        //    埋まる「わちゃわちゃ」対策）。線で読ませる。
        int shards = (int) Math.round(5 + intensity * 7);
        for (int i = 0; i < shards; i++) {
            Vec3 pos = centre
                    .add(side.scale((random.nextDouble() - 0.5)
                            * 1.15 * scale))
                    .add(0.0, (random.nextDouble() - 0.5)
                            * Math.min(height, 2.2) * 0.62, 0.0)
                    .subtract(dir.scale(target.getBbWidth()
                            * (0.15 + random.nextDouble() * 0.30)));
            double speed = 0.10 + random.nextDouble() * 0.24
                    + intensity * 0.10;
            Vec3 vel = dir.scale(speed)
                    .add(side.scale((random.nextDouble() - 0.5) * 0.30))
                    .add(0.0, (random.nextDouble() - 0.32) * 0.22, 0.0);
            DustParticleOptions type = switch (random.nextInt(4)) {
                case 0 -> SHARD_DARK;
                case 1 -> DROP_PALE;
                default -> SHARD_RED;
            };
            level.sendParticles(type, pos.x, pos.y, pos.z,
                    0, vel.x, vel.y, vel.z, 1.0);
        }

        // 3) 垂れる飛沫: 斬撃線の下から小さく落ちる暗赤の粒。
        int drops = (int) Math.round(3 + intensity * 4);
        for (int i = 0; i < drops; i++) {
            double f = random.nextDouble() - 0.5;
            Vec3 pos = surface
                    .add(side.scale(f * 1.7 * half))
                    .add(0.0, -sign * f * 1.3 * half
                            - random.nextDouble() * 0.25, 0.0);
            Vec3 vel = dir.scale(0.04 + random.nextDouble() * 0.08)
                    .add(0.0, -0.10 - random.nextDouble() * 0.12, 0.0);
            level.sendParticles(random.nextBoolean()
                            ? SHARD_DARK : DROP_PALE,
                    pos.x, pos.y, pos.z, 0, vel.x, vel.y, vel.z, 1.0);
        }
    }
}
