#!/usr/bin/env python3
"""fix330: merge every MobKit pack registration into one KitMobs.java.

Each delivered pack ZIP carries its own KitMobs.java registering only
that pack, so uploading packs one after another overwrote the file
and un-registered the earlier packs (repo HEAD had only the last
uploaded pack). This script reads all pack ZIPs in ~/workspace/
your_files, dedupes by entity id, drops Insect104 (already
registered as InsectMobEntity with the same ids in fix290) and
regenerates:

  src/main/java/com/example/saomod/mobkit/KitMobs.java
      all remaining 1,196 kit entities with name / category /
      floor / area / variant metadata, per-category drop table,
      floor-boss flag, forFloor()/bossForFloor() placement API
  assets/saomod/lang/ja_jp.json + en_us.json
      entity names for every kit id

Idempotent: same ZIPs -> same output.
"""
import glob
import json
import os
import pathlib
import re
import zipfile

ROOT = pathlib.Path(__file__).resolve().parent.parent
YOUR = pathlib.Path.home() / "workspace" / "your_files"

# pack file stem -> category is taken from mob.json; insect is the
# one pack already integrated under the same entity ids (fix290).
SKIP_PACKS = {"SAO-MobKit-Insect104"}


def pack_zips():
    packs = {}
    for z in sorted(glob.glob(str(YOUR / "SAO-MobKit-*.zip"))):
        base = os.path.basename(z)
        m = re.match(r"(SAO-MobKit-[A-Za-z0-9]+?)(?:-part\d+)?\.zip", base)
        packs.setdefault(m.group(1), []).append(z)
    out = {}
    for name, zs in packs.items():
        full = [z for z in zs if "-part" not in z]
        out[name] = full if full else zs
    return out


def load_monsters():
    monsters = {}
    for name, zs in sorted(pack_zips().items()):
        if name in SKIP_PACKS:
            continue
        stats = {}
        meta = {}
        for z in zs:
            zf = zipfile.ZipFile(z)
            for n in zf.namelist():
                if n.endswith("KitMobs.java"):
                    src = zf.read(n).decode("utf-8", "ignore")
                    for m in re.finditer(
                            r'add\("(mk_[^"]+)",\s*([\d.]+)f,\s*([\d.]+)f,'
                            r'\s*([\d.]+),\s*([\d.]+),\s*([\d.]+),\s*(\d+)\)',
                            src):
                        stats[m.group(1)] = m.groups()[1:]
                elif n.endswith(".mob.json"):
                    o = json.loads(zf.read(n))
                    meta[o["id"]] = o
        assert set(stats) == set(meta), (name, len(stats), len(meta))
        for mid, o in meta.items():
            assert mid not in monsters, mid
            w, h, hp, dmg, spd, xp = stats[mid]
            src = o["source"]
            monsters[mid] = dict(
                id=mid, name=o["name"], category=src["category"],
                floor=int(src["floor"]), area=src["area"],
                variant=int(src["variant"]), width=float(w),
                height=float(h), hp=float(hp), damage=float(dmg),
                speed=float(spd), xp=int(xp))
    return monsters


def java_str(s):
    return '"' + s.replace("\\", "\\\\").replace('"', '\\"') + '"'


def num(v):
    return str(int(v)) if float(v) == int(v) else repr(float(v))


TEMPLATE_HEAD = '''package com.example.saomod.mobkit;

import com.example.saomod.ModItems;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraftforge.event.entity.EntityAttributeCreationEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;
import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.core.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.core.animation.AnimatableManager;
import software.bernie.geckolib.core.animation.AnimationController;
import software.bernie.geckolib.core.animation.RawAnimation;
import software.bernie.geckolib.util.GeckoLibUtil;

/**
 * fix330: every MobKit pack merged into ONE registration table.
 *
 * <p>Each delivered pack ZIP carried its own KitMobs.java that
 * registered only that pack, so uploading the packs one after
 * another overwrote this file and silently un-registered every
 * earlier pack (the repository ended up with only the last
 * uploaded pack). This file is generated by
 * tools/gen_fix330_kitmobs.py from all pack ZIPs: 1,196 kit
 * entities (all 16 packs / 1,300 catalog monsters minus the
 * Insect104 pack, which fix290 already registered under the same
 * entity ids as InsectMobEntity). Do not hand-edit the add()
 * table; re-run the generator. Uploading a single pack's src/
 * over this file would break it again -- pack uploads must skip
 * KitMobs.java / KitRenderer.java from now on.
 *
 * <p>Each spec carries the catalog placement metadata (name /
 * category / floor / area / variant) so Aincrad can place every
 * monster on its own floor, and Creature drops are set per
 * category / variant / floor (see dropCustomDeathLoot).
 */
public final class KitMobs {
    private static final DeferredRegister<EntityType<?>> TYPES =
            DeferredRegister.create(ForgeRegistries.ENTITY_TYPES, "saomod");

    public record Spec(String id, RegistryObject<EntityType<Creature>> type,
                       String name, String category, int floor,
                       String area, int variant, double hp,
                       double damage, double speed, int xp) {
        public boolean isBoss() {
            return "階層ボス".equals(category);
        }
    }

    public static final List<Spec> ALL = new ArrayList<>();
    private static final Map<String, Spec> BY_ID = new HashMap<>();

    static {
'''

TEMPLATE_TAIL = '''    }

    private static void add(String id, float width, float height,
                            double hp, double damage, double speed,
                            int xp, String name, String category,
                            int floor, String area, int variant) {
        RegistryObject<EntityType<Creature>> type = TYPES.register(id,
                () -> EntityType.Builder.<Creature>of(
                                (t, l) -> new Creature(t, l, id, xp),
                                MobCategory.MONSTER)
                        .sized(width, height)
                        .clientTrackingRange(10)
                        .build("saomod:" + id));
        Spec spec = new Spec(id, type, name, category, floor, area,
                variant, hp, damage, speed, xp);
        ALL.add(spec);
        BY_ID.put(id, spec);
    }

    public static void bind(IEventBus bus) {
        TYPES.register(bus);
        bus.addListener(KitMobs::attributes);
    }

    private static void attributes(EntityAttributeCreationEvent event) {
        for (Spec s : ALL) {
            AttributeSupplier.Builder b = Monster
                    .createMonsterAttributes()
                    .add(Attributes.MAX_HEALTH, s.hp())
                    .add(Attributes.ATTACK_DAMAGE, s.damage())
                    .add(Attributes.MOVEMENT_SPEED, s.speed())
                    .add(Attributes.FOLLOW_RANGE,
                            s.isBoss() ? 64.0 : 40.0)
                    .add(Attributes.ARMOR, s.isBoss() ? 8.0
                            : s.variant() == 3 ? 6.0
                            : s.variant() == 2 ? 4.0 : 0.0)
                    .add(Attributes.KNOCKBACK_RESISTANCE,
                            s.isBoss() ? 0.8
                                    : s.variant() == 3 ? 0.4 : 0.0);
            event.put(s.type().get(), b.build());
        }
    }

    /** Spec by entity id, or null for non-kit ids. */
    public static Spec spec(String id) {
        return BY_ID.get(id);
    }

    /** Non-boss kit monsters whose catalog floor is {@code floor}. */
    public static List<Spec> forFloor(int floor) {
        List<Spec> out = new ArrayList<>();
        for (Spec s : ALL) {
            if (s.floor() == floor && !s.isBoss()) {
                out.add(s);
            }
        }
        return out;
    }

    /** The catalog floor boss of {@code floor}, or null. */
    public static Spec bossForFloor(int floor) {
        for (Spec s : ALL) {
            if (s.floor() == floor && s.isBoss()) {
                return s;
            }
        }
        return null;
    }

    public static class Creature extends Monster implements GeoEntity {
        final String id;
        private final AnimatableInstanceCache cache =
                GeckoLibUtil.createInstanceCache(this);
        private final RawAnimation idle;
        private final RawAnimation walk;
        private final RawAnimation attack;

        public Creature(EntityType<? extends Monster> type, Level level,
                        String id, int xp) {
            super(type, level);
            this.id = id;
            this.xpReward = xp;
            String prefix = "animation." + id + ".";
            idle = RawAnimation.begin().thenLoop(prefix + "idle");
            walk = RawAnimation.begin().thenLoop(prefix + "walk");
            attack = RawAnimation.begin().thenPlay(prefix + "attack");
        }

        public String kitId() {
            return id;
        }

        public Spec spec() {
            return BY_ID.get(id);
        }

        public boolean isFloorBoss() {
            Spec s = spec();
            return s != null && s.isBoss();
        }

        @Override
        protected void registerGoals() {
            goalSelector.addGoal(0, new FloatGoal(this));
            goalSelector.addGoal(2, new MeleeAttackGoal(this, 1.0, true));
            goalSelector.addGoal(5,
                    new WaterAvoidingRandomStrollGoal(this, 0.8));
            targetSelector.addGoal(1,
                    new NearestAttackableTargetGoal<>(this, Player.class, true));
        }

        @Override
        public boolean doHurtTarget(Entity target) {
            if (!level().isClientSide) {
                triggerAnim("motion", "attack");
            }
            return super.doHurtTarget(target);
        }

        @Override
        public boolean canBreatheUnderwater() {
            Spec s = spec();
            return s != null && "水棲生物".equals(s.category());
        }

        @Override
        public boolean causeFallDamage(float fallDistance,
                                       float multiplier,
                                       DamageSource source) {
            Spec s = spec();
            // Winged / floating categories glide instead of
            // taking fall damage (kit AI is land melee; no true
            // flight yet -- disclosed simplification).
            if (s != null && ("鳥・飛行生物".equals(s.category())
                    || "ドラゴン".equals(s.category())
                    || "精霊".equals(s.category())
                    || "神獣・天使".equals(s.category()))) {
                return false;
            }
            return super.causeFallDamage(fallDistance, multiplier, source);
        }

        @Override
        public boolean removeWhenFarAway(double distanceToClosestPlayer) {
            return !isFloorBoss()
                    && super.removeWhenFarAway(distanceToClosestPlayer);
        }

        /**
         * fix330: drop table for every kit monster. Credits scale
         * with catalog floor and variant (bosses pay out big and
         * always drop an SA core); the material follows the
         * category, with a name-keyword rare material on top
         * (氷 -> snowball, 炎 -> magma cream, ...). Numbers are
         * placeholders for balance tuning.
         */
        @Override
        protected void dropCustomDeathLoot(DamageSource source,
                                           int looting,
                                           boolean recentlyHit) {
            super.dropCustomDeathLoot(source, looting, recentlyHit);
            Spec s = spec();
            if (s == null) {
                return;
            }
            int floor = s.floor();
            int variant = s.variant();
            if (s.isBoss()) {
                spawnAtLocation(new ItemStack(ModItems.SA_CORE.get(),
                        floor >= 50 && random.nextFloat() < 0.5F ? 2 : 1));
                spawnAtLocation(new ItemStack(ModItems.CREDIT.get(),
                        100 + floor * 5 + random.nextInt(50 + floor)));
                spawnAtLocation(new ItemStack(Items.DIAMOND,
                        1 + random.nextInt(2 + looting)));
                if (floor >= 60 && random.nextFloat() < 0.35F) {
                    spawnAtLocation(new ItemStack(
                            Items.NETHERITE_SCRAP, 1));
                }
                return;
            }
            double mult = variant == 3 ? 4.0
                    : variant == 2 ? 2.0 : variant == 1 ? 1.5 : 1.0;
            int credits = Math.max(1, (int) Math.round(
                    (2 + floor / 5.0) * mult))
                    + random.nextInt(2 + looting);
            spawnAtLocation(new ItemStack(ModItems.CREDIT.get(), credits));
            int n = 1 + random.nextInt(2 + looting)
                    + (variant == 3 ? 2 : variant == 2 ? 1 : 0);
            switch (s.category()) {
                case "獣・哺乳類" -> {
                    spawnAtLocation(new ItemStack(Items.LEATHER, n));
                    if (random.nextFloat() < 0.5F) {
                        spawnAtLocation(new ItemStack(Items.BONE,
                                1 + random.nextInt(2)));
                    }
                }
                case "鳥・飛行生物" -> {
                    spawnAtLocation(new ItemStack(Items.FEATHER,
                            n + 1));
                    if (random.nextFloat() < 0.6F) {
                        spawnAtLocation(new ItemStack(Items.CHICKEN, 1));
                    }
                    if (variant == 3) {
                        spawnAtLocation(new ItemStack(
                                Items.PHANTOM_MEMBRANE, 1));
                    }
                }
                case "水棲生物" -> {
                    spawnAtLocation(new ItemStack(
                            random.nextBoolean() ? Items.COD
                                    : Items.SALMON, n));
                    if (random.nextFloat() < 0.4F) {
                        spawnAtLocation(new ItemStack(
                                Items.PRISMARINE_SHARD, 1));
                    }
                    if (variant == 3 && random.nextFloat() < 0.3F) {
                        spawnAtLocation(new ItemStack(
                                Items.NAUTILUS_SHELL, 1));
                    }
                }
                case "爬虫類・両生類" -> {
                    spawnAtLocation(new ItemStack(Items.LEATHER, n));
                    if (random.nextFloat() < 0.3F) {
                        spawnAtLocation(new ItemStack(
                                Items.SCUTE, 1));
                    }
                }
                case "植物・菌類" -> {
                    spawnAtLocation(new ItemStack(Items.WHEAT_SEEDS, n));
                    spawnAtLocation(new ItemStack(
                            random.nextBoolean() ? Items.SUGAR_CANE
                                    : Items.BROWN_MUSHROOM, n));
                    if (variant == 3
                            && random.nextFloat() < 0.25F) {
                        spawnAtLocation(new ItemStack(
                                Items.GOLDEN_APPLE, 1));
                    }
                }
                case "アンデッド" -> {
                    spawnAtLocation(new ItemStack(
                            Items.ROTTEN_FLESH, n));
                    if (random.nextFloat() < 0.5F) {
                        spawnAtLocation(new ItemStack(Items.BONE, 1));
                    }
                    if (variant == 3
                            && random.nextFloat() < 0.3F) {
                        spawnAtLocation(new ItemStack(
                                Items.GOLD_INGOT, 1));
                    }
                }
                case "ゴーレム・機械" -> {
                    spawnAtLocation(new ItemStack(Items.IRON_NUGGET,
                            n + 1));
                    if (random.nextFloat() < 0.5F) {
                        spawnAtLocation(new ItemStack(Items.REDSTONE,
                                1 + random.nextInt(2)));
                    }
                    if (variant >= 2
                            && random.nextFloat() < 0.4F) {
                        spawnAtLocation(new ItemStack(
                                Items.IRON_INGOT, 1));
                    }
                    if (variant == 3
                            && random.nextFloat() < 0.15F) {
                        spawnAtLocation(new ItemStack(
                                Items.NETHERITE_SCRAP, 1));
                    }
                }
                case "ドラゴン" -> {
                    spawnAtLocation(new ItemStack(
                            Items.PHANTOM_MEMBRANE, n));
                    if (random.nextFloat() < 0.35F) {
                        spawnAtLocation(new ItemStack(
                                Items.DRAGON_BREATH, 1));
                    }
                    if (variant == 3
                            && random.nextFloat() < 0.2F) {
                        spawnAtLocation(new ItemStack(
                                Items.END_CRYSTAL, 1));
                    }
                }
                case "悪魔・魔獣" -> {
                    spawnAtLocation(new ItemStack(
                            Items.BLAZE_POWDER, n));
                    if (random.nextFloat() < 0.35F) {
                        spawnAtLocation(new ItemStack(
                                Items.GHAST_TEAR, 1));
                    }
                    if (random.nextFloat() < 0.4F) {
                        spawnAtLocation(new ItemStack(
                                Items.NETHER_WART, 1));
                    }
                }
                case "神獣・天使" -> {
                    spawnAtLocation(new ItemStack(Items.FEATHER, n));
                    spawnAtLocation(new ItemStack(Items.GOLD_NUGGET,
                            n));
                    if (random.nextFloat() < 0.4F) {
                        spawnAtLocation(new ItemStack(
                                Items.GLOWSTONE_DUST, 1));
                    }
                    if (variant == 3
                            && random.nextFloat() < 0.05F) {
                        spawnAtLocation(new ItemStack(
                                Items.TOTEM_OF_UNDYING, 1));
                    }
                }
                case "精霊" -> {
                    spawnAtLocation(new ItemStack(
                            Items.GLOWSTONE_DUST, n));
                    if (random.nextFloat() < 0.5F) {
                        spawnAtLocation(new ItemStack(
                                Items.AMETHYST_SHARD, 1));
                    }
                    if (variant == 3
                            && random.nextFloat() < 0.2F) {
                        spawnAtLocation(new ItemStack(
                                Items.ECHO_SHARD, 1));
                    }
                }
                case "擬態・異形" -> {
                    spawnAtLocation(new ItemStack(Items.GOLD_NUGGET,
                            n + 1));
                    if (random.nextFloat() < 0.35F) {
                        spawnAtLocation(new ItemStack(Items.EMERALD, 1));
                    }
                    if (variant == 3
                            && random.nextFloat() < 0.25F) {
                        spawnAtLocation(new ItemStack(Items.DIAMOND, 1));
                    }
                }
                case "亜人・戦士" -> {
                    spawnAtLocation(new ItemStack(Items.IRON_NUGGET,
                            n));
                    if (random.nextFloat() < 0.5F) {
                        spawnAtLocation(new ItemStack(Items.ARROW,
                                1 + random.nextInt(3)));
                    }
                    if (variant == 3
                            && random.nextFloat() < 0.3F) {
                        spawnAtLocation(new ItemStack(
                                Items.GOLD_INGOT, 1));
                    }
                }
                case "スライム" -> spawnAtLocation(new ItemStack(
                        Items.SLIME_BALL, n
                                + (variant == 3 ? 2 : 0)));
                default -> {
                    // Unknown category: credits above still drop.
                }
            }
            // Name-keyword rare material (25%).
            if (random.nextFloat() < 0.25F) {
                Item rare = keywordDrop(s.name());
                if (rare != null) {
                    spawnAtLocation(new ItemStack(rare, 1));
                }
            }
        }

        private static Item keywordDrop(String name) {
            if (name.contains("氷") || name.contains("雪")
                    || name.contains("霜") || name.contains("凍")) {
                return Items.SNOWBALL;
            }
            if (name.contains("炎") || name.contains("溶岩")
                    || name.contains("火山") || name.contains("灼")) {
                return Items.MAGMA_CREAM;
            }
            if (name.contains("毒")) {
                return Items.SPIDER_EYE;
            }
            if (name.contains("雷")) {
                return Items.COPPER_INGOT;
            }
            if (name.contains("金")) {
                return Items.GOLD_NUGGET;
            }
            if (name.contains("鉄") || name.contains("鋼")
                    || name.contains("銀")) {
                return Items.IRON_NUGGET;
            }
            if (name.contains("晶") || name.contains("結晶")
                    || name.contains("宝石")) {
                return Items.AMETHYST_SHARD;
            }
            if (name.contains("骨")) {
                return Items.BONE;
            }
            if (name.contains("血")) {
                return Items.REDSTONE;
            }
            if (name.contains("闇") || name.contains("影")
                    || name.contains("夜")) {
                return Items.INK_SAC;
            }
            if (name.contains("塩")) {
                return Items.WHITE_DYE;
            }
            if (name.contains("メタル")) {
                return Items.IRON_NUGGET;
            }
            return null;
        }

        @Override
        public void registerControllers(
                AnimatableManager.ControllerRegistrar controllers) {
            controllers.add(new AnimationController<Creature>(
                    this, "motion", 3,
                    state -> state.setAndContinue(
                            state.isMoving() ? walk : idle))
                    .triggerableAnim("attack", attack));
        }

        @Override
        public AnimatableInstanceCache getAnimatableInstanceCache() {
            return cache;
        }
    }
}
'''


def main():
    monsters = load_monsters()
    rows = sorted(monsters.values(),
                  key=lambda m: (m["floor"], m["category"],
                                 m["variant"], m["name"]))
    assert len(rows) == 1196, len(rows)
    bosses = [m for m in rows if m["category"] == "階層ボス"]
    assert len(bosses) == 100
    assert {m["floor"] for m in bosses} == set(range(1, 101))
    per_floor = {}
    for m in rows:
        if m["category"] != "階層ボス":
            per_floor[m["floor"]] = per_floor.get(m["floor"], 0) + 1
    # 12 catalog field monsters per floor minus that floor's
    # insect family (registered separately in fix290)
    assert all(4 <= per_floor.get(f, 0) <= 12 for f in range(1, 101)), \
        {f: per_floor.get(f, 0) for f in range(1, 101)
         if not 4 <= per_floor.get(f, 0) <= 12}

    lines = [TEMPLATE_HEAD]
    for m in rows:
        lines.append(
                f'        add({java_str(m["id"])}, {num(m["width"])}F, '
                f'{num(m["height"])}F, {num(m["hp"])}, '
                f'{num(m["damage"])}, {num(m["speed"])}, {m["xp"]}, '
                f'{java_str(m["name"])}, {java_str(m["category"])}, '
                f'{m["floor"]}, {java_str(m["area"])}, '
                f'{m["variant"]});\n')
    lines.append(TEMPLATE_TAIL)
    out = ROOT / "src/main/java/com/example/saomod/mobkit/KitMobs.java"
    out.write_text("".join(lines), encoding="utf-8")
    print("KitMobs.java", len(rows), "entities,",
          len(bosses), "floor bosses")

    for lang in ("ja_jp", "en_us"):
        path = (ROOT / "src/main/resources/assets/saomod/lang"
                / f"{lang}.json")
        data = json.loads(path.read_text(encoding="utf-8"))
        for m in rows:
            data[f'entity.saomod.{m["id"]}'] = m["name"]
        path.write_text(json.dumps(data, ensure_ascii=False, indent=2)
                        + "\n", encoding="utf-8")
        print(lang, len(data), "entries")


if __name__ == "__main__":
    main()
