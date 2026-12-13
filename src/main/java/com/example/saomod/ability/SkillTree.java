package com.example.saomod.ability;

import com.example.saomod.ModSaopItems;
import com.example.saomod.SaoMod;
import com.example.saomod.WeaponCategories;
import com.example.saomod.item.GunItem;
import com.example.saomod.entity.ThrownWeaponEntity;
import com.example.saomod.network.ModNetwork;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.entity.projectile.ThrownTrident;
import net.minecraft.world.item.AxeItem;
import net.minecraft.world.item.BowItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.PickaxeItem;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.item.ShieldItem;
import net.minecraft.world.item.SwordItem;
import net.minecraft.world.item.TridentItem;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.LivingEntityUseItemEvent;
import net.minecraftforge.event.entity.player.PlayerEvent.BreakSpeed;
import net.minecraftforge.event.level.BlockEvent;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.event.entity.living.LivingHurtEvent;
import net.minecraftforge.event.entity.living.ShieldBlockEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.network.PacketDistributor;

/**
 * fix182: スキルツリー + 動作別ソードスキルセット + ユニークスキル.
 *
 * <p>ソードスキルは武器固定ではなく「自分にセット」する形になった
 * （未セットの動作は従来の武器割当のまま）。セットはステイシアの窓の
 * SKILLページで行い、動作スロットは 通常 / 走り / ジャンプ・空中 /
 * スニーク / 落下中 の5つ。溜め開始〜離すまでの動作を記録し
 * （優先度 落下&gt;空中&gt;走り&gt;スニーク&gt;通常）。fix191:
 * 通常スロットだけ右長押し離し、それ以外の動作は左クリックで
 * その動作にセットされた技が発動する。武器カテゴリが合わない技は
 * 発動せず従来割当に落ちる。神器の武装完全支配術や専用武器
 * （マクアフィテル等）の経路は従来通り優先される。
 *
 * <p>習得はカテゴリ別ツリー: カテゴリ内の並び順が前提条件で、
 * 熟練度（fix201: プレイヤー依存・カテゴリ別・最大2000。そのカテゴリの
 * 武器を使って敵に当てると上昇し、撃破で追加。神器シリーズと銃には
 * 熟練度がなく、ユニークアイテムは割り振り直したカテゴリ
 * （エリュシデータ=片手剣、ランベントライト=細剣、スウィープセイバー=
 * 曲刀、ヴァリアブル・シックル=投擲など）の熟練度を参照する。
 * 投擲武器は投げて敵に当たると投擲の熟練度が上がる）が
 * 必要値に達すると自動で習得する。習得時はシステムログが全員に流れる。
 * 熟練度はSAOメニュー（E）のProfile > Skills >「熟練度/スキルPT」で確認できる（fix205）。
 *
 * <p>通常スキル（戦闘/料理/採取/制作）は熟練度ではなくスキルポイントを
 * 割り振る（fix201）。マイクラのレベルが上がるたびに1pt獲得し
 * （到達済み最高レベルを超えた分だけ。レベルを下げて上げ直しても
 * 稼げない。導入時点で既にレベルがある分は初回にまとめて付与）、
 * ステイシアの窓でランク（最大5）に割り振る。振り直しは不可（仮置き）。
 * 二刀流カテゴリの技はユニークスキル《二刀流》解放が前提。
 * クリエイティブでは習得状態によらずセット・発動できる（テスト用）。
 *
 * <p>ユニークスキル解放条件（ユーザー決定、設計メモ
 * SKILL_TREE_DESIGN.md + その後の変更を反映）:
 * <ul>
 *   <li>《二刀流》武器で敵の飛び道具を10回弾く（fix172パリィ）</li>
 *   <li>《神聖剣》敵から味方への攻撃を盾で50回防ぐ
 *       （スレットフル・ロアーで味方狙いの敵のヘイトを奪った後の
 *       ブロック、飛び道具も数える）</li>
 *   <li>《暗黒剣》HP10%以下でボス撃破</li>
 *   <li>《手裏剣術》投擲武器で敵100体撃破（戻ってくる投擲も含む）</li>
 *   <li>《抜刀術》刀カテゴリのソードスキルで敵100体撃破</li>
 *   <li>《無限槍》槍カテゴリのソードスキルで敵100体撃破</li>
 * </ul>
 * 解放時は虹色のシステムメッセージが全員に流れる。進捗は
 * ステイシアの窓のSKILLページで確認できる。状態はプレイヤーの
 * persistent data（死亡保持、ModEventsのcloneコピー対象）。
 */
@Mod.EventBusSubscriber(modid = SaoMod.MOD_ID)
public final class SkillTree {

    /** Persistent-data compound key (copied on clone in ModEvents). */
    public static final String TAG = "saomod_skill_tree";

    /** 動作スロット。溜め中の動作で発動技が変わる。 */
    public enum MotionSlot {
        NORMAL("通常", 0),
        SPRINT("走り", 2),
        AIR("ジャンプ・空中", 3),
        SNEAK("スニーク", 1),
        FALL("落下中", 4);

        public final String label;
        /** Capture priority while charging (higher wins). */
        final int priority;

        MotionSlot(String label, int priority) {
            this.label = label;
            this.priority = priority;
        }
    }

    /** ユニークスキルと解放条件。 */
    public enum UniqueSkill {
        DUAL_WIELD("dual_wield", "二刀流", 10,
                "武器で敵の飛び道具を10回弾く"),
        HOLY_SWORD("holy_sword", "神聖剣", 50,
                "敵から味方への攻撃を盾で50回防ぐ"),
        DARK_SWORD("dark_sword", "暗黒剣", 1,
                "HP10%以下でボスを撃破する"),
        SHURIKEN("shuriken", "手裏剣術", 100,
                "投擲武器で敵を100体倒す"),
        IAIDO("iaido_unique", "抜刀術", 100,
                "刀のソードスキルで敵を100体倒す"),
        INFINITE_SPEAR("infinite_spear", "無限槍", 100,
                "槍のソードスキルで敵を100体倒す");

        public final String id;
        public final String displayName;
        public final int target;
        public final String condition;

        UniqueSkill(String id, String displayName, int target,
                    String condition) {
            this.id = id;
            this.displayName = displayName;
            this.target = target;
            this.condition = condition;
        }
    }

    /** fix201: 熟練度カテゴリ（プレイヤー依存、武器カテゴリ別）。
     *  神器シリーズと銃には熟練度がないのでここに無い。 */
    public enum ProficiencyCategory {
        ONE_HAND_SWORD("片手剣"), RAPIER("細剣"), GREATSWORD("両手剣"),
        DAGGER("短剣"), CURVED("曲刀"), KATANA("カタナ"),
        MARTIAL("体術"), DUAL_WIELD("二刀流"), SPEAR("槍"),
        AXE("斧"), HAMMER("ハンマー"), SCYTHE("鎌"),
        THROWING("投擲"), BOW("弓"), SHIELD("盾");

        public final String label;

        ProficiencyCategory(String label) {
            this.label = label;
        }
    }

    /** fix201: 通常スキル。スキルポイントを割り振ってランクを上げる
     *  （最大5、1ランク=1pt）。効果は仮置き。 */
    public enum NormalSkill {
        WEAPON_DEFENSE("weapon_defense", "武器防御", "戦闘系",
                "受けるダメージ -2%/ランク"),
        SEARCHING("searching", "索敵", "戦闘系",
                "スニーク中、周囲の敵が発光する（範囲はランクで拡大）"),
        FIRST_AID("first_aid", "応急手当", "戦闘系",
                "HP30%以下で再生が付く"),
        COOKING("cooking", "料理", "料理系",
                "食べ物の満腹度・隠し満腹度が増える"),
        INGREDIENT("ingredient", "食材知識", "料理系",
                "食べ物を食べると少し回復する"),
        PRESERVATION("preservation", "保存食", "料理系",
                "食べ物が減らないことがある"),
        MINING("mining", "採掘", "採取系",
                "ツルハシの採掘速度 +10%/ランク"),
        LUMBER("lumber", "木こり", "採取系",
                "斧で原木を切る速度 +15%/ランク"),
        GATHERING("gathering", "採集", "採取系",
                "葉を壊すとリンゴが落ちることがある"),
        SMITHING("smithing", "鍛冶", "制作系",
                "リズベットの金床でハンマーが減らないことがある"),
        REPAIR("repair", "修理", "制作系",
                "持っている道具が少しずつ直る"),
        ENHANCE("enhance", "強化", "制作系",
                "（仮）強化施設の効果は今後。割り振りだけ先行");

        public final String id;
        public final String displayName;
        public final String group;
        public final String description;
        public static final int MAX_RANK = 5;

        NormalSkill(String id, String displayName, String group,
                    String description) {
            this.id = id;
            this.displayName = displayName;
            this.group = group;
            this.description = description;
        }
    }

    /** 熟練度の最大値（fix201、ユーザー指定）。 */
    public static final int MAX_PROFICIENCY = 2000;
    /** 熟練度の仮置き数値: 命中 / 投擲命中 / 撃破 / ボス撃破。 */
    private static final int PROF_PER_HIT = 2;
    private static final int PROF_PER_THROW_HIT = 3;
    private static final int PROF_PER_KILL = 10;
    private static final int PROF_PER_BOSS = 100;
    /** 命中加算の間隔（連撃で一気に稼げないように、カテゴリ別）。 */
    private static final int PROF_HIT_COOLDOWN = 10;
    /** ソードスキル撃破とみなす発動後の猶予（10秒）。 */
    private static final int SKILL_KILL_WINDOW = 200;
    /** ヘイトを奪ってから「味方を守った」と数える猶予（10秒）。 */
    private static final int PROTECT_WINDOW = 200;

    private SkillTree() {}

    // ------------------------------------------------------------------
    // Persistent state
    // ------------------------------------------------------------------

    private static CompoundTag data(Player player) {
        CompoundTag root = player.getPersistentData();
        if (!root.contains(TAG)) {
            root.put(TAG, new CompoundTag());
        }
        CompoundTag tag = root.getCompound(TAG);
        if (!tag.getBoolean("skill_points_init")) {
            // fix201: 導入時点で既にあるレベル分を初回にまとめて付与。
            tag.putBoolean("skill_points_init", true);
            tag.putInt("skill_points", tag.getInt("skill_points")
                    + Math.max(0, player.experienceLevel));
            tag.putInt("max_level_awarded",
                    Math.max(0, player.experienceLevel));
        }
        if (!tag.getBoolean("init")) {
            tag.putBoolean("init", true);
            // 各カテゴリの基本技は最初から習得済み（ログなし）。
            // 二刀流（ユニーク前提）とOSS（上位技）は除く。
            for (SwordSkill.Category category
                    : SwordSkill.Category.values()) {
                if (category == SwordSkill.Category.DUAL_WIELD
                        || category == SwordSkill.Category.OSS) {
                    continue;
                }
                List<SwordSkill> skills = SwordSkill.byCategory(category);
                if (!skills.isEmpty()) {
                    learnedTag(tag).add(StringTag.valueOf(skills.get(0).id));
                }
            }
        }
        return tag;
    }

    private static ListTag learnedTag(CompoundTag tag) {
        if (!tag.contains("learned")) {
            tag.put("learned", new ListTag());
        }
        return tag.getList("learned", 8);
    }

    public static boolean isLearned(Player player, SwordSkill skill) {
        if (player.isCreative()) {
            return true; // テスト用: クリエイティブは全技セット可
        }
        ListTag learned = learnedTag(data(player));
        for (int i = 0; i < learned.size(); i++) {
            if (learned.getString(i).equals(skill.id)) {
                return true;
            }
        }
        return false;
    }

    private static boolean isLearnedRaw(CompoundTag tag, SwordSkill skill) {
        ListTag learned = learnedTag(tag);
        for (int i = 0; i < learned.size(); i++) {
            if (learned.getString(i).equals(skill.id)) {
                return true;
            }
        }
        return false;
    }

    public static int proficiency(Player player,
                                  ProficiencyCategory category) {
        return Math.min(MAX_PROFICIENCY,
                Math.max(0, data(player).getInt("prof_" + category.name())));
    }

    /** 未使用スキルポイント。 */
    public static int skillPoints(Player player) {
        return Math.max(0, data(player).getInt("skill_points"));
    }

    /** 通常スキルのランク（0〜5）。 */
    public static int normalSkillRank(Player player, NormalSkill skill) {
        return Math.min(NormalSkill.MAX_RANK,
                Math.max(0, data(player).getInt("rank_" + skill.id)));
    }

    /** ツリー内の位置（カテゴリ内の並び順、0始まり）。 */
    public static int treeIndex(SwordSkill skill) {
        return SwordSkill.byCategory(skill.category).indexOf(skill);
    }

    /** 前提技（カテゴリ内の1つ前）。無ければ null。 */
    public static SwordSkill prerequisite(SwordSkill skill) {
        List<SwordSkill> skills = SwordSkill.byCategory(skill.category);
        int index = skills.indexOf(skill);
        return index > 0 ? skills.get(index - 1) : null;
    }

    /** 習得に必要な熟練度（仮置き、最大2000スケール。カテゴリ内の
     *  並び順で段階的に上がり、提示リスト記載の必要熟練度があれば
     *  その値も下限にする）。 */
    public static int requiredProficiency(SwordSkill skill) {
        int count = SwordSkill.byCategory(skill.category).size();
        int index = treeIndex(skill);
        int cap = Math.min(1800, 300 * Math.max(0, count - 1));
        int base = count <= 1 ? 0
                : (int) Math.round(index * (double) cap / (count - 1));
        if (skill.category == SwordSkill.Category.OSS) {
            base = Math.max(base, 600 + index * 300);
        }
        if (skill.requiredProficiency > 0) {
            base = Math.max(base,
                    Math.min(MAX_PROFICIENCY, skill.requiredProficiency));
        }
        return Math.min(MAX_PROFICIENCY, base);
    }

    /** ソードスキルの熟練度カテゴリ（その他は技ごとに槍/斧/投擲等へ
     *  割り振り直す。OSSは片手剣/細剣の高い方で判定）。 */
    public static ProficiencyCategory proficiencyCategoryOf(
            SwordSkill skill) {
        return switch (skill.category) {
            case ONE_HAND_SWORD -> ProficiencyCategory.ONE_HAND_SWORD;
            case RAPIER -> ProficiencyCategory.RAPIER;
            case GREATSWORD -> ProficiencyCategory.GREATSWORD;
            case DAGGER -> ProficiencyCategory.DAGGER;
            case CURVED -> ProficiencyCategory.CURVED;
            case KATANA -> ProficiencyCategory.KATANA;
            case MARTIAL -> ProficiencyCategory.MARTIAL;
            case DUAL_WIELD -> ProficiencyCategory.DUAL_WIELD;
            case OSS -> ProficiencyCategory.ONE_HAND_SWORD;
            case OTHER -> switch (skill.id) {
                case "fatal_thrust", "helical_twice", "revove_arts",
                        "swift_lunge" -> ProficiencyCategory.SPEAR;
                case "soufuzan", "double_cleave" ->
                        ProficiencyCategory.AXE;
                case "kajigeki", "naming_impact", "naming_detonation" ->
                        ProficiencyCategory.HAMMER;
                case "whirlwind" -> ProficiencyCategory.SCYTHE;
                case "single_shoot" -> ProficiencyCategory.THROWING;
                case "threatful_roar" -> ProficiencyCategory.SHIELD;
                case "explode_arrow" -> ProficiencyCategory.BOW;
                case "acute_vault" -> ProficiencyCategory.DAGGER;
                case "iaido" -> ProficiencyCategory.KATANA;
                default -> ProficiencyCategory.ONE_HAND_SWORD;
            };
        };
    }

    /** 熟練度判定に使う値（OSSは片手剣/細剣の高い方）。 */
    public static int effectiveProficiency(Player player,
                                           SwordSkill skill) {
        if (skill.category == SwordSkill.Category.OSS) {
            return Math.max(
                    proficiency(player,
                            ProficiencyCategory.ONE_HAND_SWORD),
                    proficiency(player, ProficiencyCategory.RAPIER));
        }
        return proficiency(player, proficiencyCategoryOf(skill));
    }

    public static boolean hasUnique(Player player, UniqueSkill unique) {
        return player.isCreative()
                || data(player).getBoolean("unique_" + unique.id);
    }

    private static boolean hasUniqueRaw(CompoundTag tag,
                                        UniqueSkill unique) {
        return tag.getBoolean("unique_" + unique.id);
    }

    public static int uniqueProgress(Player player, UniqueSkill unique) {
        return data(player).getInt("progress_" + unique.id);
    }

    /** 動作スロットにセットされた技。無ければ null。 */
    public static SwordSkill setSkill(Player player, MotionSlot slot) {
        String id = data(player).getString("set_" + slot.name());
        return id.isEmpty() ? null : SwordSkill.byId(id);
    }

    // ------------------------------------------------------------------
    // Setting (from the ステイシアの窓 SKILL page, server-validated)
    // ------------------------------------------------------------------

    public static void handleSetPacket(ServerPlayer player, int slotOrdinal,
                                       String skillId) {
        MotionSlot[] slots = MotionSlot.values();
        if (slotOrdinal < 0 || slotOrdinal >= slots.length) {
            return;
        }
        MotionSlot slot = slots[slotOrdinal];
        CompoundTag tag = data(player);
        if (skillId == null || skillId.isEmpty()) {
            tag.remove("set_" + slot.name());
        } else {
            SwordSkill skill = SwordSkill.byId(skillId);
            if (skill == null || !isLearned(player, skill)) {
                player.displayClientMessage(Component.literal(
                        "まだ習得していないソードスキルはセットできない"),
                        true);
                sync(player);
                return;
            }
            if (skill.category == SwordSkill.Category.DUAL_WIELD
                    && !hasUnique(player, UniqueSkill.DUAL_WIELD)) {
                player.displayClientMessage(Component.literal(
                        "二刀流の技はユニークスキル《二刀流》の解放が必要"),
                        true);
                sync(player);
                return;
            }
            tag.putString("set_" + slot.name(), skill.id);
            player.displayClientMessage(Component.literal(
                    slot.label + "に《" + skill.displayName + "》をセット"),
                    true);
        }
        sync(player);
    }

    /** fix201: スキルポイント割り振り（SAOメニュー、サーバー検証）。
     *  1ランク=1pt、最大5。クリエイティブは消費なし（テスト用）。 */
    public static void handleAllocatePacket(ServerPlayer player,
                                            int skillOrdinal) {
        NormalSkill[] skills = NormalSkill.values();
        if (skillOrdinal < 0 || skillOrdinal >= skills.length) {
            return;
        }
        NormalSkill skill = skills[skillOrdinal];
        CompoundTag tag = data(player);
        int rank = normalSkillRank(player, skill);
        if (rank >= NormalSkill.MAX_RANK) {
            player.displayClientMessage(Component.literal(
                    "《" + skill.displayName + "》は最大ランク"), true);
            sync(player);
            return;
        }
        if (!player.isCreative()) {
            int points = skillPoints(player);
            if (points <= 0) {
                player.displayClientMessage(Component.literal(
                        "スキルポイントが足りない（レベルアップで獲得）"),
                        true);
                sync(player);
                return;
            }
            tag.putInt("skill_points", points - 1);
        }
        tag.putInt("rank_" + skill.id, rank + 1);
        player.displayClientMessage(Component.literal(
                "スキル《" + skill.displayName + "》ランク "
                        + (rank + 1) + "（未使用pt "
                        + skillPoints(player) + "）"), true);
        sync(player);
    }

    /** Send the owner's skill state to their client (SKILL page). */
    public static void sync(ServerPlayer player) {
        CompoundTag tag = data(player);
        List<String> learned = new ArrayList<>();
        ListTag learnedTag = learnedTag(tag);
        for (int i = 0; i < learnedTag.size(); i++) {
            learned.add(learnedTag.getString(i));
        }
        String[] sets = new String[MotionSlot.values().length];
        for (MotionSlot slot : MotionSlot.values()) {
            sets[slot.ordinal()] = tag.getString("set_" + slot.name());
        }
        int[] progress = new int[UniqueSkill.values().length];
        boolean[] uniques = new boolean[UniqueSkill.values().length];
        for (UniqueSkill unique : UniqueSkill.values()) {
            progress[unique.ordinal()] = uniqueProgress(player, unique);
            uniques[unique.ordinal()] = hasUniqueRaw(tag, unique);
        }
        int[] prof = new int[ProficiencyCategory.values().length];
        for (ProficiencyCategory category
                : ProficiencyCategory.values()) {
            prof[category.ordinal()] = proficiency(player, category);
        }
        int[] ranks = new int[NormalSkill.values().length];
        for (NormalSkill skill : NormalSkill.values()) {
            ranks[skill.ordinal()] = normalSkillRank(player, skill);
        }
        ModNetwork.CHANNEL.send(PacketDistributor.PLAYER.with(() -> player),
                new ModNetwork.SkillSyncPacket(String.join(",", learned),
                        sets, progress, uniques, prof,
                        skillPoints(player), ranks));
    }

    @SubscribeEvent
    public static void onLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            data(player); // 初期習得の付与
            sync(player);
        }
    }

    // ------------------------------------------------------------------
    // Motion capture + activation
    // ------------------------------------------------------------------

    private record CapturedMotion(MotionSlot slot, int tick) {}

    private static final Map<UUID, CapturedMotion> CAPTURED =
            new HashMap<>();
    private static final Set<UUID> CHARGING = new HashSet<>();
    /** fix191: last non-NORMAL motion + tick, so a left click made
     *  just before landing / stopping sprint still counts when the
     *  packet arrives a tick or two later. */
    private static final Map<UUID, CapturedMotion> RECENT_MOTION =
            new HashMap<>();

    /** Current motion slot (fix191: shared by the client left-click
     *  prediction and the server validation, so both agree on what
     *  counts as 通常 vs 走り / 空中 / スニーク / 落下中). */
    public static MotionSlot motionOf(Player player) {
        if (!player.onGround()) {
            if (player.fallDistance > 3.0F
                    && player.getDeltaMovement().y < -0.1) {
                return MotionSlot.FALL;
            }
            return MotionSlot.AIR;
        }
        if (player.isSprinting()) {
            return MotionSlot.SPRINT;
        }
        if (player.isShiftKeyDown()) {
            return MotionSlot.SNEAK;
        }
        return MotionSlot.NORMAL;
    }

    /** Record the motion while the charge is held (highest priority
     *  motion during the charge decides the slot on release). */
    @SubscribeEvent
    public static void onServerTick(TickEvent.ServerTickEvent event) {
        if (event.phase != TickEvent.Phase.END) {
            return;
        }
        int now = event.getServer().getTickCount();
        for (ServerPlayer player
                : event.getServer().getPlayerList().getPlayers()) {
            // fix201: レベルアップでスキルポイント（到達済み最高
            // レベルを超えた分だけ。下げて上げ直しても稼げない）。
            CompoundTag tag = data(player);
            if (player.experienceLevel
                    > tag.getInt("max_level_awarded")) {
                int gained = player.experienceLevel
                        - tag.getInt("max_level_awarded");
                tag.putInt("max_level_awarded", player.experienceLevel);
                tag.putInt("skill_points",
                        tag.getInt("skill_points") + gained);
                player.displayClientMessage(Component.literal(
                        "スキルポイント +" + gained + "（未使用 "
                                + skillPoints(player)
                                + "、ステイシアの窓で割り振り）"), true);
                sync(player);
            }
            // fix201: 通常スキルの常時効果（1秒ごと）。
            if (now % 20 == 0) {
                int firstAid = normalSkillRank(player,
                        NormalSkill.FIRST_AID);
                if (firstAid > 0 && player.isAlive()
                        && player.getHealth()
                                <= player.getMaxHealth() * 0.3F) {
                    player.addEffect(new MobEffectInstance(
                            MobEffects.REGENERATION, 40,
                            firstAid >= 4 ? 1 : 0, false, false));
                }
                int searching = normalSkillRank(player,
                        NormalSkill.SEARCHING);
                if (searching > 0 && player.isShiftKeyDown()) {
                    double radius = 12.0 + searching * 4.0;
                    for (LivingEntity mob : player.serverLevel()
                            .getEntitiesOfClass(LivingEntity.class,
                                    player.getBoundingBox()
                                            .inflate(radius),
                                    e -> e != player && e.isAlive()
                                            && AbilityManager
                                                    .isHostile(e))) {
                        mob.addEffect(new MobEffectInstance(
                                MobEffects.GLOWING, 30, 0, false, false));
                    }
                }
                int repair = normalSkillRank(player, NormalSkill.REPAIR);
                if (repair > 0 && now % 200 == 0) {
                    ItemStack held = player.getMainHandItem();
                    if (held.isDamageableItem()
                            && held.getDamageValue() > 0) {
                        held.setDamageValue(Math.max(0,
                                held.getDamageValue() - repair));
                    }
                }
            }
            MotionSlot currentMotion = motionOf(player);
            if (currentMotion != MotionSlot.NORMAL) {
                RECENT_MOTION.put(player.getUUID(),
                        new CapturedMotion(currentMotion, now));
            }
            if (player.isUsingItem()) {
                MotionSlot motion = motionOf(player);
                CapturedMotion prev = CAPTURED.get(player.getUUID());
                if (!CHARGING.contains(player.getUUID()) || prev == null
                        || motion.priority > prev.slot().priority) {
                    CAPTURED.put(player.getUUID(),
                            new CapturedMotion(motion, now));
                } else {
                    CAPTURED.put(player.getUUID(),
                            new CapturedMotion(prev.slot(), now));
                }
                CHARGING.add(player.getUUID());
            } else {
                CHARGING.remove(player.getUUID());
            }
            // 《神聖剣》: 盾を構えている間、耐性I。
            if (hasUniqueRaw(data(player), UniqueSkill.HOLY_SWORD)
                    && player.isBlocking()
                    && player.getUseItem().getItem()
                            instanceof ShieldItem) {
                player.addEffect(new MobEffectInstance(
                        MobEffects.DAMAGE_RESISTANCE, 30, 0, false, false));
            }
        }
    }

    /** Motion captured during the current/last charge (fix191: the
     *  right-hold release only fires sword skills for NORMAL). */
    public static MotionSlot capturedSlot(ServerPlayer player, int now) {
        CapturedMotion captured = CAPTURED.get(player.getUUID());
        return captured != null && now - captured.tick() <= 40
                ? captured.slot() : motionOf(player);
    }

    /** fix191: validate a client-reported left-click motion slot.
     *  Accepts the slot when the server still sees a non-NORMAL motion
     *  or saw that exact motion within the last 5 ticks (landing /
     *  sprint-stop packet latency); otherwise null. */
    public static MotionSlot validateLeftClickSlot(ServerPlayer player,
                                                   int slotOrdinal,
                                                   int now) {
        MotionSlot[] slots = MotionSlot.values();
        if (slotOrdinal < 0 || slotOrdinal >= slots.length) {
            return null;
        }
        MotionSlot slot = slots[slotOrdinal];
        if (slot == MotionSlot.NORMAL) {
            return null;
        }
        MotionSlot current = motionOf(player);
        if (current != MotionSlot.NORMAL) {
            return current;
        }
        CapturedMotion recent = RECENT_MOTION.get(player.getUUID());
        return recent != null && recent.slot() == slot
                && now - recent.tick() <= 5 ? slot : null;
    }

    /**
     * 動作スロットにセットされた技を発動する。未セット／カテゴリ不一致
     * なら false を返し、従来の武器割当に落ちる。
     */
    public static boolean tryMotionSkill(ServerPlayer player, int now) {
        return tryMotionSkill(player, now, capturedSlot(player, now));
    }

    /** fix191: explicit-slot form for left-click activation. */
    public static boolean tryMotionSkill(ServerPlayer player, int now,
                                         MotionSlot slot) {
        SwordSkill skill = setSkill(player, slot);
        if (skill == null || !isLearned(player, skill)
                || !canUseWithHeld(player, skill)) {
            return false;
        }
        boolean ok = SwordSkill.execute(player, now, skill);
        if (ok) {
            noteSkillUsed(player, skill);
        }
        return ok;
    }

    /** Weapon-category match for a set skill. */
    public static boolean canUseWithHeld(Player player,
                                         SwordSkill skill) {
        String weapon = weaponCategoryId(player.getMainHandItem());
        return switch (skill.category) {
            case ONE_HAND_SWORD -> "SWORD".equals(weapon)
                    || "LIGHTBLADE".equals(weapon);
            case RAPIER -> "RAPIER".equals(weapon);
            case GREATSWORD -> "GREATSWORD".equals(weapon);
            case DAGGER -> "DAGGER".equals(weapon)
                    || "KNIFE".equals(weapon);
            case CURVED -> "CURVED".equals(weapon);
            case KATANA -> "KATANA".equals(weapon);
            case MARTIAL -> true;
            case DUAL_WIELD -> DualWield.isDualWielding(player)
                    && hasUnique(player, UniqueSkill.DUAL_WIELD);
            case OSS -> "SWORD".equals(weapon) || "RAPIER".equals(weapon)
                    || "CURVED".equals(weapon) || "KATANA".equals(weapon);
            case OTHER -> otherCanUse(player, skill, weapon);
        };
    }

    private static boolean otherCanUse(Player player,
                                       SwordSkill skill, String weapon) {
        return switch (skill.id) {
            case "fatal_thrust", "helical_twice", "revove_arts",
                    "swift_lunge" -> "LANCE".equals(weapon);
            case "soufuzan", "double_cleave" -> "AXE".equals(weapon);
            case "kajigeki", "naming_impact", "naming_detonation" ->
                    "HAMMER".equals(weapon);
            case "whirlwind" -> "SCYTHE".equals(weapon)
                    || "AXE".equals(weapon);
            case "single_shoot" -> "THROWING".equals(weapon);
            case "threatful_roar" -> player.getMainHandItem().getItem()
                    instanceof ShieldItem
                    || player.getOffhandItem().getItem()
                            instanceof ShieldItem;
            case "divine_sword" -> "SWORD".equals(weapon);
            case "explode_arrow" -> player.getMainHandItem().getItem()
                    instanceof BowItem;
            case "acute_vault" -> "DAGGER".equals(weapon)
                    || "KNIFE".equals(weapon);
            case "photon_slash", "horizontal_slash" ->
                    "SWORD".equals(weapon) || "LIGHTBLADE".equals(weapon);
            case "iaido" -> "KATANA".equals(weapon);
            default -> weapon != null;
        };
    }

    /** SAOP category id of a held stack (vanilla mapped in), or null. */
    public static String weaponCategoryId(ItemStack stack) {
        if (stack == null || stack.isEmpty()) {
            return null;
        }
        ResourceLocation id =
                BuiltInRegistries.ITEM.getKey(stack.getItem());
        if (id != null) {
            String category = ModSaopItems.CATEGORY.get(id.getPath());
            if (category != null && SaoMod.MOD_ID.equals(id.getNamespace())) {
                return category;
            }
            if ("nosada_n2".equals(id.getPath())
                    || "muramasa_f9_pink".equals(id.getPath())) {
                return "LIGHTBLADE";
            }
        }
        if (stack.getItem() instanceof SwordItem) {
            return "SWORD";
        }
        if (stack.getItem() instanceof AxeItem) {
            return "AXE";
        }
        if (stack.getItem() instanceof TridentItem) {
            return "LANCE";
        }
        if (stack.getItem() instanceof ShieldItem) {
            return "SHIELD";
        }
        return null;
    }

    /**
     * fix201: アイテムの熟練度カテゴリ。神器シリーズと銃は null
     * （熟練度なし）。ユニークアイテムは個別の熟練度を持たず、
     * 割り振り直したカテゴリを参照する（エリュシデータ=片手剣など）。
     * 光剣（ノサダN2/ムラマサF9）は銃ではなく片手剣扱い。
     */
    public static ProficiencyCategory proficiencyCategoryOfStack(
            ItemStack stack) {
        if (stack == null || stack.isEmpty()
                || WeaponCategories.isShinki(stack)) {
            return null;
        }
        ResourceLocation id =
                BuiltInRegistries.ITEM.getKey(stack.getItem());
        String path = id != null && SaoMod.MOD_ID.equals(id.getNamespace())
                ? id.getPath() : null;
        if (path != null) {
            // ユニークアイテムの割り振り直し。
            ProficiencyCategory unique = switch (path) {
                case "elucidator", "dark_repulser", "macuahuitl",
                        "liberator_sword" ->
                        ProficiencyCategory.ONE_HAND_SWORD;
                case "lambent_light" -> ProficiencyCategory.RAPIER;
                case "sweep_saber" -> ProficiencyCategory.CURVED;
                case "variable_sickle" -> ProficiencyCategory.THROWING;
                case "liberator_shield" -> ProficiencyCategory.SHIELD;
                default -> null;
            };
            if (unique != null) {
                return unique;
            }
            if ("nosada_n2".equals(path)
                    || "muramasa_f9_pink".equals(path)) {
                return ProficiencyCategory.ONE_HAND_SWORD;
            }
            String category = ModSaopItems.CATEGORY.get(path);
            if (category != null) {
                return switch (category) {
                    case "SWORD", "LIGHTBLADE" ->
                            ProficiencyCategory.ONE_HAND_SWORD;
                    case "RAPIER" -> ProficiencyCategory.RAPIER;
                    case "GREATSWORD" -> ProficiencyCategory.GREATSWORD;
                    case "DAGGER", "KNIFE" -> ProficiencyCategory.DAGGER;
                    case "CURVED" -> ProficiencyCategory.CURVED;
                    case "KATANA" -> ProficiencyCategory.KATANA;
                    case "LANCE" -> ProficiencyCategory.SPEAR;
                    case "AXE" -> ProficiencyCategory.AXE;
                    case "HAMMER" -> ProficiencyCategory.HAMMER;
                    case "SCYTHE" -> ProficiencyCategory.SCYTHE;
                    case "THROWING" -> ProficiencyCategory.THROWING;
                    case "SHIELD" -> ProficiencyCategory.SHIELD;
                    default -> null; // FLAGなど
                };
            }
        }
        if (stack.getItem() instanceof GunItem) {
            return null; // 銃に熟練度はない
        }
        if (stack.getItem() instanceof SwordItem) {
            return ProficiencyCategory.ONE_HAND_SWORD;
        }
        if (stack.getItem() instanceof AxeItem) {
            return ProficiencyCategory.AXE;
        }
        if (stack.getItem() instanceof TridentItem) {
            return ProficiencyCategory.SPEAR;
        }
        if (stack.getItem() instanceof BowItem) {
            return ProficiencyCategory.BOW;
        }
        if (stack.getItem() instanceof ShieldItem) {
            return ProficiencyCategory.SHIELD;
        }
        return null;
    }

    /**
     * fix201: 攻撃が当たったときの熟練度カテゴリ。投擲は投げた
     * アイテムで判定し（戻ってくる投擲も含む）、二刀流は両手とも
     * 熟練度のある剣のときだけ二刀流に入る。神器・銃は null。
     */
    private static ProficiencyCategory proficiencyCategoryForHit(
            ServerPlayer player, net.minecraft.world.entity.Entity direct) {
        if (direct instanceof ThrownWeaponEntity thrown) {
            return proficiencyCategoryOfStack(thrown.getItemStack());
        }
        if (direct instanceof ThrownTrident) {
            return ProficiencyCategory.SPEAR;
        }
        if (direct instanceof AbstractArrow) {
            return proficiencyCategoryOfStack(player.getMainHandItem());
        }
        if (direct != player) {
            return null;
        }
        if (DualWield.isDualWielding(player)
                && proficiencyCategoryOfStack(player.getMainHandItem())
                        != null
                && proficiencyCategoryOfStack(player.getOffhandItem())
                        != null) {
            return ProficiencyCategory.DUAL_WIELD;
        }
        if (player.getMainHandItem().isEmpty()) {
            return ProficiencyCategory.MARTIAL;
        }
        return proficiencyCategoryOfStack(player.getMainHandItem());
    }

    // ------------------------------------------------------------------
    // Learning + acquisition log
    // ------------------------------------------------------------------

    private static void gainProficiency(ServerPlayer player,
                                        ProficiencyCategory category,
                                        int amount) {
        if (category == null || amount <= 0) {
            return;
        }
        CompoundTag tag = data(player);
        String key = "prof_" + category.name();
        int before = Math.min(MAX_PROFICIENCY, tag.getInt(key));
        int after = Math.min(MAX_PROFICIENCY, before + amount);
        if (after == before) {
            return; // 最大2000
        }
        tag.putInt(key, after);
        checkLearning(player);
        sync(player);
    }

    private static final Map<String, Integer> LAST_PROF_HIT =
            new HashMap<>();

    /** fix201: 命中で熟練度（カテゴリ別に間隔を空ける）。 */
    private static void gainProficiencyOnHit(ServerPlayer player,
                                             LivingEntity victim,
                                             net.minecraft.world.entity
                                                     .Entity direct) {
        if (!AbilityManager.isHostile(victim)) {
            return;
        }
        ProficiencyCategory category =
                proficiencyCategoryForHit(player, direct);
        if (category == null) {
            return; // 神器・銃など
        }
        int now = player.server.getTickCount();
        String key = player.getUUID() + ":" + category.name();
        Integer last = LAST_PROF_HIT.get(key);
        if (last != null && now - last < PROF_HIT_COOLDOWN) {
            return;
        }
        LAST_PROF_HIT.put(key, now);
        gainProficiency(player, category,
                category == ProficiencyCategory.THROWING
                        ? PROF_PER_THROW_HIT : PROF_PER_HIT);
    }

    /** Learn every skill whose prerequisite + proficiency are met. */
    private static void checkLearning(ServerPlayer player) {
        CompoundTag tag = data(player);
        boolean changed = true;
        while (changed) {
            changed = false;
            for (SwordSkill skill : SwordSkill.values()) {
                if (isLearnedRaw(tag, skill)) {
                    continue;
                }
                if (skill.category == SwordSkill.Category.DUAL_WIELD
                        && !hasUniqueRaw(tag, UniqueSkill.DUAL_WIELD)) {
                    continue;
                }
                SwordSkill prereq = prerequisite(skill);
                if (prereq != null && !isLearnedRaw(tag, prereq)) {
                    continue;
                }
                if (effectiveProficiency(player, skill)
                        < requiredProficiency(skill)) {
                    continue;
                }
                learnedTag(tag).add(StringTag.valueOf(skill.id));
                changed = true;
                broadcastSkillLearned(player, skill);
            }
        }
    }

    /** 入手ログ: ソードスキル習得を全員に流す。 */
    private static void broadcastSkillLearned(ServerPlayer player,
                                              SwordSkill skill) {
        Component message = Component.literal("[SYSTEM] ")
                .withStyle(ChatFormatting.AQUA)
                .append(Component.literal(player.getGameProfile().getName())
                        .withStyle(ChatFormatting.WHITE))
                .append(Component.literal(" がソードスキル《")
                        .withStyle(ChatFormatting.GRAY))
                .append(Component.literal(skill.displayName)
                        .withStyle(ChatFormatting.YELLOW))
                .append(Component.literal("》を習得しました")
                        .withStyle(ChatFormatting.GRAY));
        player.server.getPlayerList().broadcastSystemMessage(message, false);
        player.serverLevel().playSound(null, player.blockPosition(),
                SoundEvents.PLAYER_LEVELUP, SoundSource.PLAYERS, 0.7F, 1.4F);
    }

    private static final ChatFormatting[] RAINBOW = {
            ChatFormatting.RED, ChatFormatting.GOLD, ChatFormatting.YELLOW,
            ChatFormatting.GREEN, ChatFormatting.AQUA, ChatFormatting.BLUE,
            ChatFormatting.LIGHT_PURPLE};

    /** 虹色テキスト（1文字ずつ色を回す）。 */
    public static MutableComponent rainbow(String text) {
        MutableComponent out = Component.empty();
        for (int i = 0; i < text.length(); i++) {
            out.append(Component.literal(text.substring(i, i + 1))
                    .withStyle(RAINBOW[i % RAINBOW.length],
                            ChatFormatting.BOLD));
        }
        return out;
    }

    /** ユニークスキル解放: 虹色システムメッセージを全員に流す。 */
    private static void unlockUnique(ServerPlayer player,
                                     UniqueSkill unique) {
        CompoundTag tag = data(player);
        if (hasUniqueRaw(tag, unique)) {
            return;
        }
        tag.putBoolean("unique_" + unique.id, true);
        Component message = Component.literal("[SYSTEM] ")
                .withStyle(ChatFormatting.AQUA, ChatFormatting.BOLD)
                .append(Component.literal(player.getGameProfile().getName())
                        .withStyle(ChatFormatting.WHITE, ChatFormatting.BOLD))
                .append(Component.literal(" がユニークスキル ")
                        .withStyle(ChatFormatting.GRAY))
                .append(rainbow("《" + unique.displayName + "》"))
                .append(Component.literal(" を習得しました！")
                        .withStyle(ChatFormatting.GRAY));
        player.server.getPlayerList().broadcastSystemMessage(message, false);
        player.serverLevel().playSound(null, player.blockPosition(),
                SoundEvents.UI_TOAST_CHALLENGE_COMPLETE,
                SoundSource.PLAYERS, 1.0F, 1.0F);
        player.serverLevel().sendParticles(ParticleTypes.END_ROD,
                player.getX(), player.getY() + 1.2, player.getZ(),
                60, 0.6, 0.9, 0.6, 0.08);
        if (unique == UniqueSkill.DUAL_WIELD) {
            checkLearning(player); // 二刀流ツリーの基本技が開く
        }
        sync(player);
    }

    private static void addProgress(ServerPlayer player,
                                    UniqueSkill unique, int amount) {
        CompoundTag tag = data(player);
        if (hasUniqueRaw(tag, unique)) {
            return;
        }
        String key = "progress_" + unique.id;
        int value = Math.min(unique.target, tag.getInt(key) + amount);
        tag.putInt(key, value);
        if (value >= unique.target) {
            unlockUnique(player, unique);
        } else {
            sync(player);
        }
    }

    // ------------------------------------------------------------------
    // Progress hooks
    // ------------------------------------------------------------------

    /** fix172パリィ成功 → 《二刀流》進捗。 */
    public static void onParry(ServerPlayer player) {
        addProgress(player, UniqueSkill.DUAL_WIELD, 1);
    }

    private record ProtectRecord(UUID tankId, int expireTick) {}

    /** 味方狙いだった敵 mob -> ヘイトを奪った盾役。 */
    private static final Map<UUID, ProtectRecord> PROTECTING =
            new HashMap<>();

    /** スレットフル・ロアーが味方狙いの敵のヘイトを奪った。 */
    public static void noteTauntSteal(ServerPlayer tank, Mob mob,
                                      Player ally) {
        if (ally == tank) {
            return;
        }
        PROTECTING.put(mob.getUUID(), new ProtectRecord(tank.getUUID(),
                tank.server.getTickCount() + PROTECT_WINDOW));
    }

    /** 盾ブロック（飛び道具含む）→ 味方を守ったか判定して《神聖剣》。 */
    @SubscribeEvent
    public static void onShieldBlock(ShieldBlockEvent event) {
        if (event.getBlockedDamage() <= 0
                || !(event.getEntity() instanceof ServerPlayer player)
                || !(event.getDamageSource().getEntity()
                        instanceof Mob attacker)) {
            return;
        }
        int now = player.server.getTickCount();
        ProtectRecord record = PROTECTING.get(attacker.getUUID());
        boolean stoleFromAlly = record != null
                && record.tankId().equals(player.getUUID())
                && now <= record.expireTick();
        boolean aimedAtAlly = attacker.getTarget() instanceof Player target
                && target != player;
        if (stoleFromAlly || aimedAtAlly) {
            addProgress(player, UniqueSkill.HOLY_SWORD, 1);
        }
    }

    private record RecentSkill(SwordSkill skill, String weaponCategory,
                               int tick) {}

    private static final Map<UUID, RecentSkill> RECENT_SKILL =
            new HashMap<>();

    /** ソードスキル発動の記録（抜刀術/無限槍の撃破判定用）。 */
    public static void noteSkillUsed(ServerPlayer player, SwordSkill skill) {
        RECENT_SKILL.put(player.getUUID(), new RecentSkill(skill,
                weaponCategoryId(player.getMainHandItem()),
                player.server.getTickCount()));
    }

    /** AbilityManager.swordSkill から名前で記録する。 */
    public static void noteSkillUsedByName(ServerPlayer player, String name) {
        SwordSkill skill = SwordSkill.byName(name);
        if (skill != null) {
            noteSkillUsed(player, skill);
        }
    }

    private static boolean isSpearSkill(SwordSkill skill) {
        return skill != null && switch (skill.id) {
            case "fatal_thrust", "helical_twice", "revove_arts",
                    "swift_lunge" -> true;
            default -> false;
        };
    }

    @SubscribeEvent
    public static void onLivingDeath(LivingDeathEvent event) {
        LivingEntity victim = event.getEntity();
        if (victim.level().isClientSide
                || !(event.getSource().getEntity()
                        instanceof ServerPlayer killer)
                || !AbilityManager.isHostile(victim)) {
            return;
        }
        boolean boss = AbilityManager.isBoss(victim);
        // 《暗黒剣》: HP10%以下でボス撃破。
        if (boss && killer.getHealth()
                <= killer.getMaxHealth() * 0.10F) {
            addProgress(killer, UniqueSkill.DARK_SWORD, 1);
        }
        // 《手裏剣術》: 投擲武器（戻ってくる投擲含む）で撃破。
        if (event.getSource().getDirectEntity()
                instanceof ThrownWeaponEntity) {
            addProgress(killer, UniqueSkill.SHURIKEN, 1);
        }
        // 《抜刀術》《無限槍》: 対応カテゴリのソードスキル発動直後の撃破。
        RecentSkill recent = RECENT_SKILL.get(killer.getUUID());
        if (recent != null
                && killer.server.getTickCount() - recent.tick()
                        <= SKILL_KILL_WINDOW
                && event.getSource().getDirectEntity() == killer) {
            if ("KATANA".equals(recent.weaponCategory())
                    && recent.skill().category
                            == SwordSkill.Category.KATANA) {
                addProgress(killer, UniqueSkill.IAIDO, 1);
            }
            if ("LANCE".equals(recent.weaponCategory())
                    && isSpearSkill(recent.skill())) {
                addProgress(killer, UniqueSkill.INFINITE_SPEAR, 1);
            }
        }
        // 熟練度（fix201: 当てた武器のカテゴリ。神器・銃はなし）。
        gainProficiency(killer,
                proficiencyCategoryForHit(killer,
                        event.getSource().getDirectEntity()),
                boss ? PROF_PER_BOSS : PROF_PER_KILL);
    }

    /** ユニークスキルの常時補正（仮置き）＋fix201 熟練度/武器防御。 */
    @SubscribeEvent
    public static void onLivingHurt(LivingHurtEvent event) {
        if (event.getEntity().level().isClientSide
                || event.getAmount() <= 0) {
            return;
        }
        // 通常スキル《武器防御》: 受けるダメージ -2%/ランク。
        if (event.getEntity() instanceof ServerPlayer victim) {
            int defense = normalSkillRank(victim,
                    NormalSkill.WEAPON_DEFENSE);
            if (defense > 0) {
                event.setAmount(event.getAmount()
                        * (1.0F - 0.02F * defense));
            }
        }
        if (!(event.getSource().getEntity()
                instanceof ServerPlayer attacker)) {
            return;
        }
        // fix201: 武器を使って敵に当てると熟練度が上がる
        // （投擲は投げて当たったとき。神器・銃は上がらない）。
        gainProficiencyOnHit(attacker, event.getEntity(),
                event.getSource().getDirectEntity());
        CompoundTag tag = data(attacker);
        float multiplier = 1.0F;
        String weapon = weaponCategoryId(attacker.getMainHandItem());
        if (hasUniqueRaw(tag, UniqueSkill.DARK_SWORD)
                && attacker.getHealth()
                        <= attacker.getMaxHealth() * 0.5F) {
            multiplier *= 1.3F; // 瀕死ほど強い
        }
        if (hasUniqueRaw(tag, UniqueSkill.IAIDO)
                && "KATANA".equals(weapon)) {
            multiplier *= 1.2F;
        }
        if (hasUniqueRaw(tag, UniqueSkill.INFINITE_SPEAR)
                && "LANCE".equals(weapon)) {
            multiplier *= 1.2F;
        }
        if (hasUniqueRaw(tag, UniqueSkill.SHURIKEN)
                && event.getSource().getDirectEntity()
                        instanceof ThrownWeaponEntity) {
            multiplier *= 1.3F;
        }
        if (multiplier != 1.0F) {
            event.setAmount(event.getAmount() * multiplier);
        }
    }

    // ------------------------------------------------------------------
    // fix201: 通常スキル効果（料理/採取/制作）
    // ------------------------------------------------------------------

    /** 料理系: 食べ終わったときの追加効果。 */
    @SubscribeEvent
    public static void onUseItemFinish(
            LivingEntityUseItemEvent.Finish event) {
        if (!(event.getEntity() instanceof ServerPlayer player)
                || !event.getItem().isEdible()) {
            return;
        }
        int cooking = normalSkillRank(player, NormalSkill.COOKING);
        if (cooking > 0) {
            player.getFoodData().eat(cooking / 2, cooking * 0.5F);
        }
        int ingredient = normalSkillRank(player, NormalSkill.INGREDIENT);
        if (ingredient > 0) {
            player.heal(ingredient * 0.5F);
        }
        int preservation = normalSkillRank(player,
                NormalSkill.PRESERVATION);
        if (preservation > 0
                && player.getRandom().nextFloat() < preservation * 0.04F) {
            ItemStack back = event.getItem().copy();
            back.setCount(1);
            if (!player.getInventory().add(back)) {
                player.drop(back, false);
            }
        }
    }

    /** 採取系: 採掘・木こりの速度。 */
    @SubscribeEvent
    public static void onBreakSpeed(BreakSpeed event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) {
            return;
        }
        ItemStack held = player.getMainHandItem();
        int mining = normalSkillRank(player, NormalSkill.MINING);
        if (mining > 0 && held.getItem() instanceof PickaxeItem) {
            event.setNewSpeed(event.getNewSpeed()
                    * (1.0F + 0.10F * mining));
        }
        int lumber = normalSkillRank(player, NormalSkill.LUMBER);
        if (lumber > 0 && held.getItem() instanceof AxeItem
                && event.getState().is(BlockTags.LOGS)) {
            event.setNewSpeed(event.getNewSpeed()
                    * (1.0F + 0.15F * lumber));
        }
    }

    /** 採取系《採集》: 葉からリンゴ。 */
    @SubscribeEvent
    public static void onBlockBreak(BlockEvent.BreakEvent event) {
        if (!(event.getPlayer() instanceof ServerPlayer player)
                || player.isCreative()
                || !event.getState().is(BlockTags.LEAVES)) {
            return;
        }
        int gathering = normalSkillRank(player, NormalSkill.GATHERING);
        if (gathering > 0
                && player.getRandom().nextFloat() < gathering * 0.03F) {
            Block.popResource(player.serverLevel(), event.getPos(),
                    new ItemStack(Items.APPLE));
        }
    }
}
