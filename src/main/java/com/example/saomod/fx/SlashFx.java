package com.example.saomod.fx;

import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

/**
 * fix453: ソードスキル演出の共通基盤。マザーズ・ロザリオ／
 * ヴォーパル・ストライク級の「光の軌跡」で全ソードスキルを
 * 描くための部品集で、マイクラの四角煙（CLOUD / SMOKE /
 * EXPLOSION）は使わない。
 *
 * <p>部品は4つ: 三日月状の斬撃弧 {@link #arc}、ロザリオ式の
 * 突き線 {@link #thrust}、光の輪 {@link #ring}、十字バースト
 * {@link #burst}。どれも「濃い外縁＋主色＋白い芯」の3層を
 * 密に並べて線として読ませ、END_ROD の火花と SWEEP_ATTACK の
 * 薙ぎスプライトを要所にだけ添える。サーバー側パーティクル
 * なので全クライアントに見える。プロトコル変更なし。
 */
public final class SlashFx {

    /** ソードスキルの主色: 淡いシアンの光。 */
    public static final DustParticleOptions SKILL =
            new DustParticleOptions(new Vector3f(0.30F, 0.80F, 1.0F), 1.35F);
    /** 外縁の濃い青。 */
    public static final DustParticleOptions SKILL_DEEP =
            new DustParticleOptions(new Vector3f(0.10F, 0.40F, 0.95F), 1.7F);
    /** 白い芯。 */
    public static final DustParticleOptions CORE =
            new DustParticleOptions(new Vector3f(0.92F, 0.99F, 1.0F), 0.95F);

    private SlashFx() {}

    /** 斬撃弧（既定色）。variant で向きが変わる:
     *  0=右下がり斜め / 1=左下がり斜め / 2=水平薙ぎ / 3=垂直。
     *  crossed=true で鏡像の弧を重ねて十字斬りにする。 */
    public static void arc(ServerLevel level, Vec3 centre, Vec3 facing,
                           int variant, double scale, boolean crossed) {
        arc(level, centre, facing, variant, scale, crossed,
                SKILL, SKILL_DEEP);
    }

    /** 斬撃弧（色指定。スターバーストの武器色など）。 */
    public static void arc(ServerLevel level, Vec3 centre, Vec3 facing,
                           int variant, double scale, boolean crossed,
                           DustParticleOptions main,
                           DustParticleOptions deep) {
        Vec3 flat = flatFacing(facing);
        Vec3 side = new Vec3(-flat.z, 0, flat.x);
        Vec3 up = new Vec3(0, 1, 0);
        // u: 斬り進む向き / v: 三日月の膨らむ向き（どちらも
        // facing に垂直な面内）。
        Vec3 u;
        Vec3 v;
        switch (Math.floorMod(variant, 4)) {
            case 1 -> {
                u = side.scale(-0.8).add(up.scale(-0.6));
                v = side.scale(-0.6).add(up.scale(0.8));
            }
            case 2 -> {
                u = side;
                v = up;
            }
            case 3 -> {
                u = up.scale(-1.0);
                v = side;
            }
            default -> {
                u = side.scale(0.8).add(up.scale(-0.6));
                v = side.scale(0.6).add(up.scale(0.8));
            }
        }
        double radius = 1.35 * scale;
        int steps = Math.max(14, (int) Math.round(22 * scale));
        for (int i = 0; i <= steps; i++) {
            double t = i / (double) steps;
            double angle = (t - 0.5) * 2.0;
            double taper = Math.sin(t * Math.PI);
            Vec3 pos = centre
                    .add(u.scale(Math.sin(angle) * radius))
                    .add(v.scale((Math.cos(angle) - Math.cos(1.0))
                            * radius * 0.9))
                    .add(flat.scale(taper * 0.30 * scale));
            // 3層の帯: 外縁（濃）→主色→芯（白）。両端は細る。
            Vec3 outer = pos.add(v.scale(-0.17 * scale * taper));
            level.sendParticles(deep, outer.x, outer.y, outer.z,
                    1, 0.01, 0.01, 0.01, 0.0);
            level.sendParticles(main, pos.x, pos.y, pos.z,
                    1, 0.01, 0.01, 0.01, 0.0);
            if (i % 2 == 0) {
                Vec3 core = pos.add(v.scale(0.13 * scale * taper));
                level.sendParticles(CORE, core.x, core.y, core.z,
                        1, 0.01, 0.01, 0.01, 0.0);
            }
            if (i % 5 == 2) {
                level.sendParticles(ParticleTypes.END_ROD,
                        pos.x, pos.y, pos.z, 1, 0.03, 0.03, 0.03, 0.01);
            }
            if (i == steps / 4 || i == steps / 2
                    || i == steps * 3 / 4) {
                level.sendParticles(ParticleTypes.SWEEP_ATTACK,
                        pos.x, pos.y, pos.z, 1, 0.0, 0.0, 0.0, 0.0);
            }
        }
        if (crossed) {
            arc(level, centre, facing, variant + 1, scale * 0.92,
                    false, main, deep);
        }
    }


    /** fix462 B/E用アクセント: マゼンタ。 */
    public static final DustParticleOptions ACCENT =
            new DustParticleOptions(new Vector3f(1.0F, 0.30F, 0.85F), 1.25F);
    /** fix462 B用アクセント: 金。 */
    public static final DustParticleOptions GOLD =
            new DustParticleOptions(new Vector3f(1.0F, 0.85F, 0.25F), 1.15F);

    /**
     * fix462: 連撃演出。橋本が全部良いと言ったA〜Eを重ね、
     * 連撃数が多いほど・後半の打ほど要素が増える。
     * A三日月ネオン=常時 / B幾何(途切れ弧+菱形)=3連以上2打目〜 /
     * Cリボンスパイラル=5連以上3打目〜 / D衝撃リング+十字=
     * 最終打(8連以上は中盤にも) / E二色交差=8連以上5打目〜。
     * 単発・2連は余白を残して静かに、11連/16連は全部入り。
     */
    public static void combo(ServerLevel level, Vec3 centre, Vec3 facing,
                             int hitIndex, int totalHits, double scale,
                             boolean finalHit) {
        combo(level, centre, facing, hitIndex, totalHits, scale,
                finalHit, SKILL, SKILL_DEEP, ACCENT);
    }

    public static void combo(ServerLevel level, Vec3 centre, Vec3 facing,
                             int hitIndex, int totalHits, double scale,
                             boolean finalHit, DustParticleOptions main,
                             DustParticleOptions deep,
                             DustParticleOptions alt) {
        int hit = Math.max(1, hitIndex + 1);
        double grown = scale * (1.0 + Math.min(0.22, hit * 0.014));
        // A: ミニマル・ネオン三日月（常時、最終打は十字）。
        arc(level, centre, facing, hitIndex, grown,
                finalHit && totalHits >= 3, main, deep);
        overlay(level, centre, facing, hitIndex, totalHits, grown,
                finalHit, main, deep, alt);
    }

    /** B〜Eの上乗せだけ（ロザリオ/スター・スプラッシュ等の
     *  専用演出にも重ねる用）。 */
    public static void overlay(ServerLevel level, Vec3 centre,
                               Vec3 facing, int hitIndex, int totalHits,
                               double scale, boolean finalHit,
                               DustParticleOptions main,
                               DustParticleOptions deep,
                               DustParticleOptions alt) {
        int hit = Math.max(1, hitIndex + 1);
        int total = Math.max(1, totalHits);
        Vec3 flat = flatFacing(facing);
        Vec3 side = new Vec3(-flat.z, 0, flat.x);
        // B: エキセントリック幾何。
        if (total >= 3 && hit >= 2) {
            geometric(level, centre, flat, side, hitIndex, scale, alt);
        }
        // C: リボン・スパイラル（打数で点数と巻きが増える）。
        if (total >= 5 && hit >= 3) {
            ribbon(level, centre, flat, side, hit, scale, main, alt);
        }
        // E: 二色交差軌跡。
        if (total >= 8 && hit >= 5) {
            Vec3 off = centre.add(side.scale(hitIndex % 2 == 0
                    ? -0.35 : 0.35)).add(0, 0.12, 0);
            arc(level, off, facing, hitIndex + 1, scale * 0.92,
                    false, alt, deep);
        }
        // D: 衝撃リング＋十字（最終打、8連以上は中盤の山場にも）。
        if ((finalHit && total >= 2)
                || (total >= 8 && hit == total / 2)) {
            ring(level, centre.add(0, -0.85 * scale, 0),
                    1.35 * scale, main);
            burst(level, centre, facing, scale * 0.8);
        }
    }

    /** B: 途切れた平行弧2本＋菱形。非対称にずらす。 */
    private static void geometric(ServerLevel level, Vec3 centre,
                                  Vec3 flat, Vec3 side, int hitIndex,
                                  double scale,
                                  DustParticleOptions alt) {
        for (int k = 0; k < 2; k++) {
            DustParticleOptions col = k == 0 ? alt : GOLD;
            double rad = (1.55 + k * 0.38) * scale;
            double phase = hitIndex * 0.7 + k * 1.9;
            int steps = 26;
            for (int i = 0; i <= steps; i++) {
                double t = i / (double) steps;
                if (t > 0.42 && t < 0.58) {
                    continue; // 途切れ
                }
                double a = phase + (t - 0.5) * 3.6;
                Vec3 pos = centre.add(side.scale(Math.cos(a) * rad))
                        .add(0, Math.sin(a) * rad * 0.88, 0)
                        .add(flat.scale(0.18 * scale));
                level.sendParticles(col, pos.x, pos.y, pos.z,
                        1, 0.01, 0.01, 0.01, 0.0);
                if (i % 4 == 0) {
                    level.sendParticles(CORE, pos.x, pos.y, pos.z,
                            1, 0.01, 0.01, 0.01, 0.0);
                }
            }
        }
        int diamonds = Math.min(3, 1 + hitIndex / 3);
        for (int d = 0; d < diamonds; d++) {
            double a = hitIndex * 1.3 + d * 2.1;
            Vec3 c = centre.add(side.scale(Math.cos(a) * 1.8 * scale))
                    .add(0, Math.sin(a) * 1.25 * scale, 0)
                    .add(flat.scale(0.25 * scale));
            diamond(level, c, side, 0.20 * scale,
                    d % 2 == 0 ? alt : GOLD);
        }
    }

    private static void diamond(ServerLevel level, Vec3 c, Vec3 side,
                                double r, DustParticleOptions col) {
        Vec3[] pts = {c.add(0, r, 0), c.add(side.scale(r * 0.55)),
                c.add(0, -r, 0), c.add(side.scale(-r * 0.55))};
        for (int e = 0; e < 4; e++) {
            Vec3 a = pts[e];
            Vec3 b = pts[(e + 1) % 4];
            for (int i = 0; i <= 3; i++) {
                Vec3 pos = a.lerp(b, i / 3.0);
                level.sendParticles(col, pos.x, pos.y, pos.z,
                        1, 0.01, 0.01, 0.01, 0.0);
            }
        }
    }

    /** C: 身体を巻く帯。2本が位相違いで流れ、打数で密になる。 */
    private static void ribbon(ServerLevel level, Vec3 centre,
                               Vec3 flat, Vec3 side, int hit,
                               double scale, DustParticleOptions main,
                               DustParticleOptions alt) {
        int steps = Math.min(44, 20 + hit * 2);
        for (int k = 0; k < 2; k++) {
            DustParticleOptions col = k == 0 ? main : alt;
            for (int i = 0; i <= steps; i++) {
                double t = i / (double) steps;
                double a = t * Math.PI * 2.7 + k * Math.PI
                        + hit * 0.55;
                double rad = (0.55 + t * 0.95) * scale;
                Vec3 pos = centre.add(side.scale(Math.cos(a) * rad))
                        .add(flat.scale(Math.sin(a) * rad * 0.55))
                        .add(0, (-1.05 + t * 2.1) * scale, 0);
                level.sendParticles(col, pos.x, pos.y, pos.z,
                        1, 0.01, 0.01, 0.01, 0.0);
                if (i % 5 == 0) {
                    level.sendParticles(CORE, pos.x, pos.y, pos.z,
                            1, 0.01, 0.01, 0.01, 0.0);
                }
            }
        }
    }

    /** 突き線（既定色）。thickness は平行線の間隔で、
     *  ヴォーパル級の重突きは太くする。 */
    public static void thrust(ServerLevel level, Vec3 from, Vec3 to,
                              double thickness) {
        thrust(level, from, to, thickness, SKILL);
    }

    /** 突き線（色指定）。ロザリオ式に主色＋白芯＋平行線で描く。 */
    public static void thrust(ServerLevel level, Vec3 from, Vec3 to,
                              double thickness,
                              DustParticleOptions main) {
        Vec3 dir = to.subtract(from);
        double length = dir.length();
        if (length < 0.01) {
            return;
        }
        dir = dir.scale(1.0 / length);
        Vec3 perp = dir.cross(new Vec3(0, 1, 0));
        if (perp.lengthSqr() < 0.001) {
            perp = new Vec3(1, 0, 0);
        }
        perp = perp.normalize();
        Vec3 perpUp = perp.cross(dir).normalize();
        int steps = Math.max(8, Math.min(48,
                (int) Math.round(length / 0.22)));
        for (int i = 0; i <= steps; i++) {
            Vec3 pos = from.lerp(to, i / (double) steps);
            level.sendParticles(main, pos.x, pos.y, pos.z,
                    1, 0.01, 0.01, 0.01, 0.0);
            if (i % 2 == 0) {
                level.sendParticles(CORE, pos.x, pos.y, pos.z,
                        1, 0.01, 0.01, 0.01, 0.0);
                if (thickness > 0.0) {
                    Vec3 a = pos.add(perp.scale(thickness));
                    Vec3 b = pos.add(perp.scale(-thickness));
                    Vec3 c = pos.add(perpUp.scale(thickness));
                    Vec3 d = pos.add(perpUp.scale(-thickness));
                    level.sendParticles(main, a.x, a.y, a.z,
                            1, 0.01, 0.01, 0.01, 0.0);
                    level.sendParticles(main, b.x, b.y, b.z,
                            1, 0.01, 0.01, 0.01, 0.0);
                    level.sendParticles(CORE, c.x, c.y, c.z,
                            1, 0.01, 0.01, 0.01, 0.0);
                    level.sendParticles(CORE, d.x, d.y, d.z,
                            1, 0.01, 0.01, 0.01, 0.0);
                }
            }
        }
        level.sendParticles(ParticleTypes.END_ROD,
                to.x, to.y, to.z, 6, 0.08, 0.08, 0.08, 0.03);
    }

    /** 光の輪。centre の高さに水平に描く。四角煙系
     *  （CLOUD / SMOKE / LARGE_SMOKE / EXPLOSION）が渡されたら
     *  ソードスキルの光に差し替える。 */
    public static void ring(ServerLevel level, Vec3 centre,
                            double radius, ParticleOptions particle) {
        ParticleOptions main = isSquareSmoke(particle) ? SKILL : particle;
        int steps = Math.max(24, (int) Math.round(radius * 10));
        for (int i = 0; i < steps; i++) {
            double angle = Math.PI * 2 * i / steps;
            double x = centre.x + Math.cos(angle) * radius;
            double z = centre.z + Math.sin(angle) * radius;
            level.sendParticles(main, x, centre.y, z,
                    1, 0.01, 0.02, 0.01, 0.0);
            if (i % 2 == 0) {
                double inner = radius * 0.88;
                level.sendParticles(CORE,
                        centre.x + Math.cos(angle) * inner,
                        centre.y + 0.06,
                        centre.z + Math.sin(angle) * inner,
                        1, 0.01, 0.01, 0.01, 0.0);
            }
            if (i % 6 == 0) {
                level.sendParticles(ParticleTypes.END_ROD, x,
                        centre.y + 0.05, z, 1, 0.02, 0.02, 0.02, 0.01);
            }
        }
    }

    /** 十字バースト: facing に垂直な面で斜め十字の光条を描く。 */
    public static void burst(ServerLevel level, Vec3 centre,
                             Vec3 facing, double scale) {
        Vec3 flat = flatFacing(facing);
        Vec3 side = new Vec3(-flat.z, 0, flat.x);
        int steps = Math.max(6, (int) Math.round(9 * scale));
        for (int i = -steps; i <= steps; i++) {
            double f = i / (double) steps;
            Vec3 downRight = centre.add(side.scale(f * scale))
                    .add(0, -f * scale * 1.15, 0);
            Vec3 downLeft = centre.add(side.scale(-f * scale))
                    .add(0, -f * scale * 1.15, 0);
            level.sendParticles(SKILL, downRight.x, downRight.y,
                    downRight.z, 1, 0.01, 0.01, 0.01, 0.0);
            level.sendParticles(SKILL, downLeft.x, downLeft.y,
                    downLeft.z, 1, 0.01, 0.01, 0.01, 0.0);
            if (i % 2 == 0) {
                level.sendParticles(CORE, downRight.x, downRight.y,
                        downRight.z, 1, 0.01, 0.01, 0.01, 0.0);
                level.sendParticles(CORE, downLeft.x, downLeft.y,
                        downLeft.z, 1, 0.01, 0.01, 0.01, 0.0);
            }
        }
        level.sendParticles(ParticleTypes.END_ROD,
                centre.x, centre.y, centre.z,
                12, 0.15, 0.15, 0.15, 0.04);
    }

    private static boolean isSquareSmoke(ParticleOptions particle) {
        return particle == ParticleTypes.CLOUD
                || particle == ParticleTypes.SMOKE
                || particle == ParticleTypes.LARGE_SMOKE
                || particle == ParticleTypes.EXPLOSION
                || particle == ParticleTypes.EXPLOSION_EMITTER;
    }

    private static Vec3 flatFacing(Vec3 facing) {
        Vec3 flat = new Vec3(facing.x, 0, facing.z);
        if (flat.lengthSqr() < 0.001) {
            flat = new Vec3(0, 0, 1);
        }
        return flat.normalize();
    }
}
