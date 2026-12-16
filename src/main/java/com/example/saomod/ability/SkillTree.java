package com.example.saomod.ability;

import com.example.saomod.ModItems;
import com.example.saomod.ModSaopItems;
import com.example.saomod.SaoMod;
import com.example.saomod.WeaponCategories;
import com.example.saomod.item.GunItem;
import com.example.saomod.entity.SaoCharacterEntity;
import com.example.saomod.entity.ThrownWeaponEntity;
import com.example.saomod.network.ModNetwork;
import java.util.ArrayDeque;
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
import net.minecraft.util.Mth;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.projectile.FishingHook;
import net.minecraft.world.entity.player.Player;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.entity.projectile.ThrownTrident;
import net.minecraft.world.item.AxeItem;
import net.minecraft.world.item.BowItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.PickaxeItem;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.item.ShieldItem;
import net.minecraft.world.item.SwordItem;
import net.minecraft.world.item.TridentItem;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.EntityJoinLevelEvent;
import net.minecraftforge.fml.util.ObfuscationReflectionHelper;
import java.lang.reflect.Field;
import net.minecraftforge.event.entity.living.LivingEntityUseItemEvent;
import net.minecraftforge.event.entity.player.PlayerEvent.BreakSpeed;
import net.minecraftforge.event.entity.player.PlayerXpEvent;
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
 * SKILLページで行い、動作スロットは 通常 / 走り / 空中・落下 /
 * スニーク の4つ（fix270: 落下と空中は同じ動作として一つに
 * 統合）。溜め開始〜離すまでの動作を記録し
 * （優先度 空中・落下&gt;走り&gt;スニーク&gt;通常）。fix191:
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
 * 熟練度の数値一覧は表示しない（fix207。習得判定には内部で使う）。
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
        // fix270: 落下も空中と同じ動作枠（ジャンプ上昇中も
        // 落下中もこの枠にセットした技が出る）。
        AIR("空中・落下", 3),
        SNEAK("スニーク", 1);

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

    /** fix237: 実績（特定の相手を倒すと解除、虹色ログ）。
     *  ユニークスキルとは別枠で、解除状態は persistent data の
     *  achievement_<id> に保存する（死亡保持）。 */
    public enum Achievement {
        HEATHCLIFF_DEFEATED("heathcliff_defeated",
                "ゲームクリアおめでとう", "ヒースクリフを倒す"),
        YUUKI_DEFEATED("yuuki_defeated",
                "ぶつからなきゃ伝わらないことだってあるよ",
                "ユウキを倒す（ソードスキル《マザーズ・ロザリオ》開放）"),
        // fix337: 銃のとどめでエンダードラゴンを倒す。
        THE_END("the_end", "THE END",
                "エンダードラゴンを銃で倒す（Ultima Ratio Hécate IIドロップ）"),
        // fix337: 180度振り向いて後ろの敵を倒す。
        CHECK_SIX("check_six", "どんな時もチェックシックスよ",
                "180度振り向いて後ろの敵を倒す"),
        // fix401: 世界樹最上階の妖精王オベイロンを倒す。
        ID_HEATHCLIFF("id_heathcliff", "ID ヒースクリフ",
                "オベイロンを倒す");

        public final String id;
        public final String title;
        public final String condition;

        Achievement(String id, String title, String condition) {
            this.id = id;
            this.title = title;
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
     *  （最大5、1ランク=1pt）。効果は仮置き。
     *  fix216: 名前は「伐採」「採掘」のような2文字にし、
     *  戦闘／料理／採取／制作の各5個・計20個だけにした。
     *  fix218: ランクの丸5個は消した。
     *  fix219: 代わりに名前へ数字を付ける（伐採1・伐採2…）。
     *  狩猟はアイテムドロップ増加、釣りは入れ食い（どちらも
     *  ランク＝エンチャントレベル、既存とは大きい方だけ）。
     *  fix222: 全カテゴリ各10個・計40個に戻した。既存20種の
     *  ordinalを保つため追加20種は末尾に置く（表示はカテゴリ内で
     *  既存5個→追加5個）。名前は2文字＋数字のまま。
     *  fix227: 制作だけ10枠を超えて14枠のツリーに再編した。
     *  修理は削除（割り振っていたSPは返却）。制作系5段階
     *  （かけだし10%／いっぱし15%／うできき20%／たつじん25%／
     *  マスタースミス40%でクラフト素材が残る、各1ランクだけ）を
     *  追加し、付呪は付与に改名（Bキーで手持ちにランダム付与、
     *  ランクが上がるほど良いエンチャントが付きやすい）、
     *  精錬はかまど／アインクラッドの炉の経験値が確率で2倍
     *  （精錬1=50%→精錬5=100%）。前提の連鎖は
     *  かけだし→精錬1→付与1→鍛冶1→いっぱし→精錬2→付与2→
     *  うできき→精錬3→付与3→たつじん→精錬4→付与4→
     *  マスタースミス→精錬5→付与5（prerequisiteSkill参照）。
     * fix229: 採取も10枠を超えて23枠のツリーに再編した。
     * 採掘/伐採/釣りはかけだし→いっぱし→うできき→たつじん→
     * マスターの5段階（各1SP・前提順）。採掘は石・鉱石に
     * 効率強化＋幸運（段階＝レベル、常時）、伐採は木材に
     * 効率強化（常時）、釣りはBキーで入れ食い（効果1分だけ）。
     * 3系統全部取り切ると採取マスター（常時、効率強化5＋
     * 幸運5＋入れ食い5＋宝釣り5が自分に付く）。旧《採掘》
     * 《伐採》《釣り》のランクは段階へ移行して非表示にする。
     * fix234: 採集・狩猟・採石・宝石・農業・薬草・洞窟と、
     * 制作の強化・木工・裁縫・細工・錬金・防具を削除した
     * （割り振っていたSPは返却）。採取は採掘／伐採／釣り／
     * 採取マスターのみ（16枠・4行）、制作は制作系／精錬／
     * 付与／鍛冶のみ（8枠・4行）。
     * fix230: 戦闘も10枠を超え、10種×5段階=合計50枠にした。
     * 各種は段階1→2→3→4→5の連鎖で、SAOメニューでは
     * 防御1〜防御5、索敵1〜索敵5…と50行に展開する
     * （各段階1SP、各種最大5、戦闘全体で最大50SP）。
     * 保存ランク＝解放済み段階数なので既存データはそのまま
     * 移行でき、効果・Bキーバフのレベルも従来通りランクで効く。
     * 《治癒》は《バトルヒーリングスキル》に改名した。 */
    public enum NormalSkill {
        WEAPON_DEFENSE("weapon_defense", "防御", "戦闘",
                "受けるダメージ -2%/ランク／Bキー: 防護バフ",
                "防護"),
        SEARCHING("searching", "索敵", "戦闘",
                "スニーク中、周囲の敵が発光する（範囲はランクで拡大）"
                        + "／Bキー: 幸運＋索敵拡大バフ",
                "幸運＋索敵拡大"),
        FIRST_AID("first_aid", "応急", "戦闘",
                "HP30%以下で再生が付く／Bキー: 追加体力バフ",
                "追加体力"),
        COOKING("cooking", "満腹", "料理",
                "食べ物の満腹度・隠し満腹度が増える"
                        + "／Bキー: 満腹度回復バフ／ランク1・3で作れる料理が増える",
                "満腹度回復"),
        INGREDIENT("ingredient", "回復", "料理",
                "食べ物を食べると少し回復する／Bキー: 再生バフ／ランク1・3で作れる料理が増える",
                "再生"),
        PRESERVATION("preservation", "保存", "料理",
                "食べ物が減らないことがある"
                        + "／Bキー: 満腹度減少無効バフ／ランク1・3で作れる料理が増える",
                "満腹度減少無効"),
        MINING("mining", "採掘", "採取",
                "石・鉱石をツルハシで掘る速度 +10%/ランク"
                        + "／Bキー: 効率強化（ランク、ツルハシ）",
                "効率強化"),
        LUMBER("lumber", "伐採", "採取",
                "斧で原木を切る速度 +15%/ランク"
                        + "／Bキー: 効率強化（ランク、斧・原木）",
                "効率強化"),
        SMITHING("smithing", "鍛冶", "制作",
                "アインクラッドの鍛冶台でハンマーが減らないことがある"
                        + "／武器強化の成功率+2%/ランク（常時）"
                        + "／Bキー: 耐久力バフ（両手の道具）",
                "耐久力"),
        ACROBATICS("acrobatics", "軽業", "戦闘",
                "落下ダメージ -8%/ランク／Bキー: 跳躍バフ",
                "跳躍"),
        HIDING("hiding", "隠密", "戦闘",
                "スニーク中の移動速度が上がる／Bキー: 透明化バフ",
                "透明化"),
        NUTRITION("nutrition", "栄養", "料理",
                "食事で追加体力が付く／Bキー: 追加体力バフ／ランク1・3で作れる料理が増える",
                "追加体力"),
        SWEETS("sweets", "甘味", "料理",
                "甘い物で移動速度が上がる／Bキー: 移動速度バフ／ランク1・3で作れる料理が増える",
                "移動速度"),
        FISHING("fishing", "釣り", "採取",
                "Bキー: 入れ食い（ランク）"
                        + "。竿の入れ食いとは大きい方だけ",
                "入れ食い"),
        ENCHANTING("enchanting", "付与", "制作",
                "Bキー: 手持ちのアイテムにランダムにエンチャントを付与"
                        + "（ランクが上がるほど良い物が付きやすい）"
                        + "／経験値オーブ +5%/ランク",
                "ランダム付与"),
        SMELTING("smelting", "精錬", "制作",
                "かまど・アインクラッドの炉で焼いた物の経験値が確率で2倍"
                        + "（1=50%→5=100%）／炎ダメージ -5%/ランク"
                        + "／Bキー: 耐火バフ",
                "耐火"),
        // fix222: 追加20種（全カテゴリ各10個）。idはfix211のものを
        // 再利用する。fix216で返却済みの人はランク0から、未ログインで
        // 返却前だった人は旧ランクがそのまま残る（data()参照）。
        LIGHT_ARMOR("light_armor", "軽装", "戦闘",
                "飛び道具ダメージ -4%/ランク／Bキー: 耐性バフ",
                "耐性"),
        HEAVY_ARMOR("heavy_armor", "重装", "戦闘",
                "爆発ダメージ -5%/ランク／Bキー: 爆発防護バフ",
                "爆発防護"),
        SHIELD_DEFENSE("shield_defense", "盾御", "戦闘",
                "盾で構えている間の被ダメージ -4%/ランク"
                        + "／Bキー: 盾防護バフ",
                "盾防護"),
        MARTIAL_ARTS("martial_arts", "体術", "戦闘",
                "素手の攻撃 +5%/ランク"
                        + "／Bキー: ダメージ増加バフ（素手）",
                "ダメージ増加"),
        BATTLE_HEALING("battle_healing", "バトルヒーリングスキル", "戦闘",
                "10秒間被弾しないと少しずつ回復する"
                        + "／Bキー: 再生バフ",
                "再生"),
        SEASONING("seasoning", "調味", "料理",
                "食事で隠し満腹度が増える"
                        + "／Bキー: 隠し満腹度回復バフ／ランク1・3で作れる料理が増える",
                "隠し満腹度回復"),
        PORTABLE_FOOD("portable_food", "携帯", "料理",
                "食事で満腹度が減りにくくなる"
                        + "／Bキー: 満腹度減少無効バフ／ランク1・3で作れる料理が増える",
                "満腹度減少無効"),
        POISON_TASTING("poison_tasting", "毒味", "料理",
                "食事で毒・空腹・吐き気が消えることがある"
                        + "／Bキー: 毒無効バフ／ランク1・3で作れる料理が増える",
                "毒無効"),
        MEAT_COOKING("meat_cooking", "肉食", "料理",
                "肉を食べると回復＋攻撃力上昇"
                        + "／Bキー: 攻撃力バフ／ランク1・3で作れる料理が増える",
                "攻撃力"),
        FISH_COOKING("fish_cooking", "魚食", "料理",
                "魚を食べると水中呼吸が付く"
                        + "／Bキー: 水中呼吸バフ／ランク1・3で作れる料理が増える",
                "水中呼吸"),
        // fix227: 制作系5段階（各1ランクだけ、名前の数字なし）。
        // クラフト時に素材が残る確率が段階で上がる。Bキーバフの
        // 対象にはならない常時効果。
        CRAFT_NOVICE("craft_novice", "制作かけだし", "制作",
                "クラフトしたとき10%で使用した素材が残る／アインクラッドの鍛冶台：木素材の加工可（ギガスシダーインゴット）",
                "素材残り10%"),
        CRAFT_JOURNEYMAN("craft_journeyman", "制作いっぱし", "制作",
                "クラフトしたとき15%で使用した素材が残る／アインクラッドの鍛冶台：石素材の加工可",
                "素材残り15%"),
        CRAFT_SKILLED("craft_skilled", "制作うできき", "制作",
                "クラフトしたとき20%で使用した素材が残る／アインクラッドの鍛冶台：鉄・金素材の加工可（黒鉄インゴット／金木犀の剣）",
                "素材残り20%"),
        CRAFT_MASTER("craft_master", "制作たつじん", "制作",
                "クラフトしたとき25%で使用した素材が残る／アインクラッドの鍛冶台：ダイヤ・ネザライト素材の加工可（大鏡インゴット）",
                "素材残り25%"),
        MASTER_SMITH("master_smith", "マスタースミス", "制作",
                "クラフトしたとき40%で使用した素材が残る／アインクラッドの鍛冶台の加工すべて使用可能（SAコア神器化含む）",
                "素材残り40%"),
        // fix229: 採取3系統×5段階＋採取マスター（各1ランクだけ、
        // 名前の数字なし）。採掘/伐採/採取マスターは常時効果で
        // Bキーバフの対象外、釣りだけBキーで効果1分。
        MINING_KAKEDASHI("mining_kakedashi", "採掘かけだし", "採取",
                "石・鉱石に効率強化1＋幸運1（常時、道具のエンチャントとは大きい方だけ）",
                "効率強化1＋幸運1"),
        MINING_IPPASHI("mining_ippashi", "採掘いっぱし", "採取",
                "石・鉱石に効率強化2＋幸運2（常時、道具のエンチャントとは大きい方だけ）",
                "効率強化2＋幸運2"),
        MINING_UDEKIKI("mining_udekiki", "採掘うできき", "採取",
                "石・鉱石に効率強化3＋幸運3（常時、道具のエンチャントとは大きい方だけ）",
                "効率強化3＋幸運3"),
        MINING_TATSUJIN("mining_tatsujin", "採掘たつじん", "採取",
                "石・鉱石に効率強化4＋幸運4（常時、道具のエンチャントとは大きい方だけ）",
                "効率強化4＋幸運4"),
        MINING_MASTER("mining_master", "採掘マスター", "採取",
                "石・鉱石に効率強化5＋幸運5（常時、道具のエンチャントとは大きい方だけ）",
                "効率強化5＋幸運5"),
        LUMBER_KAKEDASHI("lumber_kakedashi", "伐採かけだし", "採取",
                "木材（原木）に効率強化1（常時、斧、道具の効率強化とは大きい方だけ）",
                "効率強化1"),
        LUMBER_IPPASHI("lumber_ippashi", "伐採いっぱし", "採取",
                "木材（原木）に効率強化2（常時、斧、道具の効率強化とは大きい方だけ）",
                "効率強化2"),
        LUMBER_UDEKIKI("lumber_udekiki", "伐採うできき", "採取",
                "木材（原木）に効率強化3（常時、斧、道具の効率強化とは大きい方だけ）",
                "効率強化3"),
        LUMBER_TATSUJIN("lumber_tatsujin", "伐採たつじん", "採取",
                "木材（原木）に効率強化4（常時、斧、道具の効率強化とは大きい方だけ）",
                "効率強化4"),
        LUMBER_MASTER("lumber_master", "伐採マスター", "採取",
                "木材（原木）に効率強化5（常時、斧、道具の効率強化とは大きい方だけ）",
                "効率強化5"),
        FISHING_KAKEDASHI("fishing_kakedashi", "釣りかけだし", "採取",
                "Bキー: 入れ食い1（効果1分、竿の入れ食いとは大きい方だけ）",
                "入れ食い1"),
        FISHING_IPPASHI("fishing_ippashi", "釣りいっぱし", "採取",
                "Bキー: 入れ食い2（効果1分、竿の入れ食いとは大きい方だけ）",
                "入れ食い2"),
        FISHING_UDEKIKI("fishing_udekiki", "釣りうできき", "採取",
                "Bキー: 入れ食い3（効果1分、竿の入れ食いとは大きい方だけ）",
                "入れ食い3"),
        FISHING_TATSUJIN("fishing_tatsujin", "釣りたつじん", "採取",
                "Bキー: 入れ食い4（効果1分、竿の入れ食いとは大きい方だけ）",
                "入れ食い4"),
        FISHING_MASTER("fishing_master", "釣りマスター", "採取",
                "Bキー: 入れ食い5（効果1分、竿の入れ食いとは大きい方だけ）",
                "入れ食い5"),
        GATHERING_MASTER("gathering_master", "採取マスター", "採取",
                "常時、効率強化5＋幸運5＋入れ食い5＋宝釣り5が自分に付く"
                        + "（道具のエンチャントとは大きい方だけ）"
                        + "／前提: 採掘マスター・伐採マスター・釣りマスター全部",
                "効率強化5＋幸運5＋入れ食い5＋宝釣り5");

        public final String id;
        public final String displayName;
        public final String group;
        public final String description;
        /** fix210: Bキーで発動する弱エンチャント風バフの名前。
         *  レベルはランク（1〜5）。既存エンチャントとは重複せず
         *  大きい方だけが効く（例: 剣のダメージ増加5＋バフ5でも
         *  合計10にはならず5のまま）。 */
        public final String buffLabel;
        public static final int MAX_RANK = 5;

        NormalSkill(String id, String displayName, String group,
                    String description, String buffLabel) {
            this.id = id;
            this.displayName = displayName;
            this.group = group;
            this.description = description;
            this.buffLabel = buffLabel;
        }

        /** fix227: 制作系5段階は1ランクだけ、他は5ランク。
         *  fix229: 採取の段階ノードも1ランクだけ。 */
        public int maxRank() {
            return isStage() ? 1 : MAX_RANK;
        }

        /** fix229: 段階ノード（制作系／採取3系統／採取マスター）。 */
        public boolean isStage() {
            return isCraftStage() || isGatheringStage();
        }

        /** fix229: 採取の段階ノードか。 */
        public boolean isGatheringStage() {
            return id.startsWith("mining_") || id.startsWith("lumber_")
                    || id.startsWith("fishing_")
                    || this == GATHERING_MASTER;
        }

        /** fix229: 旧《採掘》《伐採》《釣り》は段階へ移行済みで
         *  メニュー・バフ対象に出さない（保存データ移行用に残す）。 */
        public boolean isHidden() {
            return this == MINING || this == LUMBER || this == FISHING;
        }

        /** fix227: 制作かけだし〜マスタースミスの5段階か。 */
        public boolean isCraftStage() {
            return switch (this) {
                case CRAFT_NOVICE, CRAFT_JOURNEYMAN, CRAFT_SKILLED,
                        CRAFT_MASTER, MASTER_SMITH -> true;
                default -> false;
            };
        }

        /** fix230: 戦闘は10種×5段階=50枠（段階を個別行に展開）。 */
        public boolean isCombat() {
            return "戦闘".equals(group);
        }

        /** fix219: 名前に数字を付ける（伐採1・採掘2…）。
         *  未解放（ランク0）は次に開く1として表示する。
         *  fix227: 制作系5段階は名前そのまま（数字なし）。 */
        public String displayName(int rank) {
            return isStage() ? displayName
                    : displayName
                            + Math.max(1, Math.min(MAX_RANK, rank));
        }

        /** fix219: バフ名にもレベルを付ける（入れ食い1等）。 */
        public String buffLabel(int level) {
            return isStage() ? buffLabel
                    : buffLabel
                            + Math.max(1, Math.min(MAX_RANK, level));
        }
    }

    /** fix230: 戦闘スキルの構成（10種×5段階=合計50枠）。 */
    public static final int COMBAT_SKILL_TYPES = 10;
    public static final int COMBAT_SKILL_STAGES =
            NormalSkill.MAX_RANK;
    public static final int COMBAT_SKILL_TOTAL =
            COMBAT_SKILL_TYPES * COMBAT_SKILL_STAGES;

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
    /** fix210: スキルバフの再使用待ち（発動から120秒、仮置き）。
     *  効果時間は20〜40秒（レベル=ランクで延長）。同時に効くのは
     *  1つだけ。クリエイティブは再使用待ちなし・レベル5（テスト用）。 */
    public static final int BUFF_COOLDOWN_TICKS = 120 * 20;

    public static int buffDurationTicks(int level) {
        return (20 + 5 * Math.max(0, level - 1)) * 20;
    }

    /** fix229: 釣りだけ効果1分（ユーザー指定）。 */
    public static int buffDurationTicks(NormalSkill skill, int level) {
        return skill.id.startsWith("fishing_")
                ? 60 * 20 : buffDurationTicks(level);
    }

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
        if (!tag.getBoolean("fix227_craft_tree")) {
            // fix227: 修理スキル削除。割り振っていたSPを返却し、
            // ordinalがずれるのでバフ対象／発動中は解除する。
            // 他スキルの保存ランク（rank_<id>）はそのまま残る。
            tag.putBoolean("fix227_craft_tree", true);
            int repairRank = Math.max(0, tag.getInt("rank_repair"));
            if (repairRank > 0) {
                tag.putInt("skill_points",
                        tag.getInt("skill_points") + repairRank);
                tag.remove("rank_repair");
            }
            tag.putInt("buff_selected", 0);
            tag.putInt("buff_active", -1);
            tag.putLong("buff_until", 0L);
        }
        if (!tag.getBoolean("fix229_gathering_tree")) {
            // fix229: 旧《採掘》《伐採》《釣り》のランクを
            // かけだし〜マスターの段階へ1対1で移行する（SP返却
            // ではなく同数の段階が開く）。旧ランクは消し、旧スキルが
            // バフ対象／発動中なら解除する。
            tag.putBoolean("fix229_gathering_tree", true);
            String[][] chains = {
                    {"mining", "mining_kakedashi", "mining_ippashi",
                            "mining_udekiki", "mining_tatsujin",
                            "mining_master"},
                    {"lumber", "lumber_kakedashi", "lumber_ippashi",
                            "lumber_udekiki", "lumber_tatsujin",
                            "lumber_master"},
                    {"fishing", "fishing_kakedashi", "fishing_ippashi",
                            "fishing_udekiki", "fishing_tatsujin",
                            "fishing_master"}};
            for (String[] chain : chains) {
                int old = Math.min(5,
                        Math.max(0, tag.getInt("rank_" + chain[0])));
                for (int i = 1; i <= old; i++) {
                    tag.putInt("rank_" + chain[i], 1);
                }
                tag.remove("rank_" + chain[0]);
            }
            int selected = tag.getInt("buff_selected");
            int active = tag.getInt("buff_active");
            NormalSkill[] all = NormalSkill.values();
            if ((selected >= 0 && selected < all.length
                            && all[selected].isHidden())
                    || (active >= 0 && active < all.length
                            && all[active].isHidden())) {
                tag.putInt("buff_selected", 0);
                tag.putInt("buff_active", -1);
                tag.putLong("buff_until", 0L);
            }
        }
        if (!tag.getBoolean("fix234_skill_trim")) {
            // fix234: 採取の採集〜洞窟（7種）と制作の強化〜防具
            // （6種）を削除。割り振っていたSPを返却し、保存ランク
            // を消す。enumのordinalがずれるのでバフ対象／発動中は
            // 解除する。他スキルの保存ランク（rank_<id>）は不変。
            tag.putBoolean("fix234_skill_trim", true);
            int refund = 0;
            for (String id : new String[] {"gathering", "hunting",
                    "quarrying", "gem_mining", "farming", "herbalism",
                    "cave_exploration", "enhance", "carpentry",
                    "sewing", "jewelry", "alchemy",
                    "armor_maintenance"}) {
                refund += Math.min(5,
                        Math.max(0, tag.getInt("rank_" + id)));
                tag.remove("rank_" + id);
            }
            if (refund > 0) {
                tag.putInt("skill_points",
                        tag.getInt("skill_points") + refund);
            }
            tag.putInt("buff_selected", 0);
            tag.putInt("buff_active", -1);
            tag.putLong("buff_until", 0L);
        }
        if (!tag.getBoolean("fix222_skill_restore")) {
            // fix222: fix216で消した20種を全カテゴリ各10個として
            // 復活させた。fix216のSP返却を既に受けた人はランクが
            // 消えているので0から。返却前だった人は旧ランクを
            // そのまま残す（返却はしない）。旧ordinalで保存された
            // バフ対象／発動中は並びが違うので解除する。
            tag.putBoolean("fix216_skill_refund", true);
            tag.putBoolean("fix222_skill_restore", true);
            tag.putInt("buff_selected", 0);
            tag.putInt("buff_active", -1);
            tag.putLong("buff_until", 0L);
        }
        if (!tag.getBoolean("fix270_air_fall_merge")) {
            // fix270: 落下枠を空中枠へ統合。空中が空きで落下に
            // セットがあった人は、その技を空中・落下枠へ引き継ぐ
            // （両方セット済みなら空中側を優先）。旧落下キーは消す。
            tag.putBoolean("fix270_air_fall_merge", true);
            if (tag.getString("set_AIR").isEmpty()
                    && !tag.getString("set_FALL").isEmpty()) {
                tag.putString("set_AIR", tag.getString("set_FALL"));
            }
            tag.remove("set_FALL");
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
        return Math.min(skill.maxRank(),
                Math.max(0, data(player).getInt("rank_" + skill.id)));
    }

    // ------------------------------------------------------------------
    // fix227: 制作ツリー（前提・表示順・制作系／精錬の確率）
    // ------------------------------------------------------------------

    /** 制作系5段階（かけだし→マスタースミスの順）。 */
    public static final NormalSkill[] CRAFT_STAGES = {
            NormalSkill.CRAFT_NOVICE, NormalSkill.CRAFT_JOURNEYMAN,
            NormalSkill.CRAFT_SKILLED, NormalSkill.CRAFT_MASTER,
            NormalSkill.MASTER_SMITH};

    /** 制作系の段階ごとの素材が残る確率（%）。 */
    private static final int[] CRAFT_REFUND_CHANCE =
            {10, 15, 20, 25, 40};

    /**
     * fix372: 所有する制作系の最高段階（0=未解放〜5=マスター
     * スミス）。fix377で金床加工は素材グレード制
     * （木／石／鉄・金／ダイヤ・ネザライト／すべて）。
     */
    public static int craftStage(Player player) {
        int stage = 0;
        for (int i = 0; i < CRAFT_STAGES.length; i++) {
            if (normalSkillRank(player, CRAFT_STAGES[i]) > 0) {
                stage = i + 1;
            }
        }
        return stage;
    }

    /** fix372: マスタースミスか（金床の加工はすべて使用可能）。 */
    public static boolean isMasterSmith(Player player) {
        return normalSkillRank(player, NormalSkill.MASTER_SMITH) > 0;
    }

    /** fix372: 制作段階の表示名（0=未解放）。 */
    public static String craftStageName(int stage) {
        return stage <= 0 ? "未解放"
                : CRAFT_STAGES[Math.min(stage, CRAFT_STAGES.length) - 1]
                        .displayName(1);
    }

    /** 精錬ランクごとの経験値2倍の確率（%、精錬1→5）。 */
    private static final int[] SMELT_DOUBLE_CHANCE =
            {50, 65, 80, 90, 100};

    /** クラフト時に素材が残る確率（%、所有する最高段階）。 */
    public static int craftRefundChance(Player player) {
        int chance = 0;
        for (int i = 0; i < CRAFT_STAGES.length; i++) {
            if (normalSkillRank(player, CRAFT_STAGES[i]) > 0) {
                chance = CRAFT_REFUND_CHANCE[i];
            }
        }
        return chance;
    }

    /** fix229: 採取3系統の段階（かけだし→マスターの順）。 */
    public static final NormalSkill[] MINING_STAGES = {
            NormalSkill.MINING_KAKEDASHI, NormalSkill.MINING_IPPASHI,
            NormalSkill.MINING_UDEKIKI, NormalSkill.MINING_TATSUJIN,
            NormalSkill.MINING_MASTER};
    public static final NormalSkill[] LUMBER_STAGES = {
            NormalSkill.LUMBER_KAKEDASHI, NormalSkill.LUMBER_IPPASHI,
            NormalSkill.LUMBER_UDEKIKI, NormalSkill.LUMBER_TATSUJIN,
            NormalSkill.LUMBER_MASTER};
    public static final NormalSkill[] FISHING_STAGES = {
            NormalSkill.FISHING_KAKEDASHI, NormalSkill.FISHING_IPPASHI,
            NormalSkill.FISHING_UDEKIKI, NormalSkill.FISHING_TATSUJIN,
            NormalSkill.FISHING_MASTER};

    /** fix229: 所有する最高段階（0〜5）。段階＝エンチャントレベル。 */
    public static int gatheringStage(Player player,
                                     NormalSkill[] stages) {
        int stage = 0;
        for (int i = 0; i < stages.length; i++) {
            if (normalSkillRank(player, stages[i]) > 0) {
                stage = i + 1;
            }
        }
        return stage;
    }

    /** fix229: 採取マスターか（常時 効率5/幸運5/入れ食い5/宝釣り5）。 */
    public static boolean isGatheringMaster(Player player) {
        return normalSkillRank(player,
                NormalSkill.GATHERING_MASTER) > 0;
    }

    /** fix229: 釣り段階ノードのレベル（かけだし=1〜マスター=5）。
     *  釣り段階でなければ0。 */
    public static int fishingStageLevel(NormalSkill skill) {
        for (int i = 0; i < FISHING_STAGES.length; i++) {
            if (FISHING_STAGES[i] == skill) {
                return i + 1;
            }
        }
        return 0;
    }

    /** 精錬の経験値2倍の確率（%、未解放は0）。 */
    public static int smeltDoubleChance(Player player) {
        int rank = normalSkillRank(player, NormalSkill.SMELTING);
        return rank <= 0 ? 0 : SMELT_DOUBLE_CHANCE[rank - 1];
    }

    /**
     * fix227: 精錬の経験値2倍判定。かまど（FurnaceXpMixin）と
     * アインクラッドの炉（LisbethFurnaceMenu）から、焼いた物を受け取る
     * ときの基礎経験値と一緒に呼ぶ。当たれば同じ分を追加で渡す
     * （合計2倍）。クリエイティブでは判定しない。
     */
    public static void applySmeltXpBonus(ServerPlayer player,
                                         int baseXp) {
        if (baseXp <= 0 || player.isCreative()) {
            return;
        }
        int chance = smeltDoubleChance(player);
        if (chance > 0
                && player.getRandom().nextInt(100) < chance) {
            player.giveExperiencePoints(baseXp);
            player.displayClientMessage(Component.literal(
                    "《" + NormalSkill.SMELTING.displayName(
                                    normalSkillRank(player,
                                            NormalSkill.SMELTING))
                            + "》経験値2倍！"), true);
        }
    }

    /**
     * fix227: 通常スキルの前提。nextRank（次に上げるランク）に
     * 必要な前提スキル。無ければ null。制作の連鎖は
     * かけだし→精錬1→付与1→鍛冶1→いっぱし→精錬2→付与2→
     * うできき→精錬3→付与3→たつじん→精錬4→付与4→
     * マスタースミス→精錬5→付与5。既に割り振り済みの
     * ランクは前提を満たしていなくても剥奪しない（次のランクを
     * 上げるときだけ判定する）。
     */
    public static NormalSkill prerequisiteSkill(NormalSkill skill,
                                                int nextRank) {
        return switch (skill) {
            // 精錬n は制作系の第n段階が前提。
            case SMELTING -> nextRank >= 1 && nextRank <= 5
                    ? CRAFT_STAGES[nextRank - 1] : null;
            // 付与n は精錬n が前提。
            case ENCHANTING -> nextRank >= 1 && nextRank <= 5
                    ? NormalSkill.SMELTING : null;
            // 鍛冶1 は付与1 が前提（2以降は前提なし）。
            case SMITHING -> nextRank == 1
                    ? NormalSkill.ENCHANTING : null;
            case CRAFT_NOVICE -> null;
            // いっぱしは鍛冶1、うできき以降は付与2/3/4が前提。
            case CRAFT_JOURNEYMAN -> NormalSkill.SMITHING;
            case CRAFT_SKILLED, CRAFT_MASTER, MASTER_SMITH ->
                    NormalSkill.ENCHANTING;
            // fix234: 枝スキル（強化〜防具）は削除済み。
            // fix229: 採取3系統は前の段階が前提（かけだしは前提なし）。
            case MINING_IPPASHI -> NormalSkill.MINING_KAKEDASHI;
            case MINING_UDEKIKI -> NormalSkill.MINING_IPPASHI;
            case MINING_TATSUJIN -> NormalSkill.MINING_UDEKIKI;
            case MINING_MASTER -> NormalSkill.MINING_TATSUJIN;
            case LUMBER_IPPASHI -> NormalSkill.LUMBER_KAKEDASHI;
            case LUMBER_UDEKIKI -> NormalSkill.LUMBER_IPPASHI;
            case LUMBER_TATSUJIN -> NormalSkill.LUMBER_UDEKIKI;
            case LUMBER_MASTER -> NormalSkill.LUMBER_TATSUJIN;
            case FISHING_IPPASHI -> NormalSkill.FISHING_KAKEDASHI;
            case FISHING_UDEKIKI -> NormalSkill.FISHING_IPPASHI;
            case FISHING_TATSUJIN -> NormalSkill.FISHING_UDEKIKI;
            case FISHING_MASTER -> NormalSkill.FISHING_TATSUJIN;
            // 採取マスターは3系統全部（残り2つは
            // extraPrerequisites で判定する）。
            case GATHERING_MASTER -> NormalSkill.MINING_MASTER;
            default -> null;
        };
    }

    /** fix229: 前提が複数あるスキルの追加前提（採取マスター用）。 */
    public static NormalSkill[] extraPrerequisites(NormalSkill skill) {
        return skill == NormalSkill.GATHERING_MASTER
                ? new NormalSkill[] {NormalSkill.LUMBER_MASTER,
                        NormalSkill.FISHING_MASTER}
                : new NormalSkill[0];
    }

    /** 前提スキルに必要なランク（前提が無ければ0）。 */
    public static int prerequisiteRank(NormalSkill skill,
                                       int nextRank) {
        if (prerequisiteSkill(skill, nextRank) == null) {
            return 0;
        }
        return switch (skill) {
            // 付与n は精錬n。
            case ENCHANTING -> nextRank;
            // うできき=付与2、たつじん=付与3、マスター=付与4。
            case CRAFT_SKILLED -> 2;
            case CRAFT_MASTER -> 3;
            case MASTER_SMITH -> 4;
            default -> 1;
        };
    }

    /** SAOメニューでの表示順（制作はツリーの連鎖順、他はenum順）。 */
    public static int normalSkillOrder(NormalSkill skill) {
        return switch (skill) {
            case CRAFT_NOVICE -> 0;
            case SMELTING -> 1;
            case ENCHANTING -> 2;
            case SMITHING -> 3;
            case CRAFT_JOURNEYMAN -> 4;
            case CRAFT_SKILLED -> 5;
            case CRAFT_MASTER -> 6;
            case MASTER_SMITH -> 7;
            // fix229/234: 採取は3系統の段階順→採取マスター
            // （計16枠、旧採掘/伐採/釣りは非表示）。
            case MINING_KAKEDASHI -> 0;
            case MINING_IPPASHI -> 1;
            case MINING_UDEKIKI -> 2;
            case MINING_TATSUJIN -> 3;
            case MINING_MASTER -> 4;
            case LUMBER_KAKEDASHI -> 5;
            case LUMBER_IPPASHI -> 6;
            case LUMBER_UDEKIKI -> 7;
            case LUMBER_TATSUJIN -> 8;
            case LUMBER_MASTER -> 9;
            case FISHING_KAKEDASHI -> 10;
            case FISHING_IPPASHI -> 11;
            case FISHING_UDEKIKI -> 12;
            case FISHING_TATSUJIN -> 13;
            case FISHING_MASTER -> 14;
            case GATHERING_MASTER -> 15;
            default -> 100 + skill.ordinal();
        };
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

    /** fix465: 武器種別ごとのセットキー。主手の武器カテゴリ
     *  （SWORD / RAPIER / KATANA ...、素手は EMPTY、神器は
     *  SHINKI）。セットはこのキーごとに別々に保存される。 */
    public static String weaponSetKey(Player player) {
        if (WeaponCategories.isShinki(player.getMainHandItem())) {
            return "SHINKI";
        }
        String weapon = weaponCategoryId(player.getMainHandItem());
        return weapon != null ? weapon : "EMPTY";
    }

    private static String setTagKey(String weaponKey, MotionSlot slot) {
        return "set_" + weaponKey + "_" + slot.name();
    }

    /** 動作スロットにセットされた技（今の武器種別分）。
     *  無ければ null。fix465以前の共通セットは、今の武器で
     *  使える技のときだけ引き継ぐ（刀でマザーズ・ロザリオ
     *  のような付け違いは発動しない）。 */
    public static SwordSkill setSkill(Player player, MotionSlot slot) {
        CompoundTag tag = data(player);
        String id = tag.getString(
                setTagKey(weaponSetKey(player), slot));
        if (!id.isEmpty()) {
            return SwordSkill.byId(id);
        }
        SwordSkill legacy = SwordSkill.byId(
                tag.getString("set_" + slot.name()));
        return legacy != null && canUseWithHeld(player, legacy)
                ? legacy : null;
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
        String weaponKey = weaponSetKey(player);
        if (skillId == null || skillId.isEmpty()) {
            tag.remove(setTagKey(weaponKey, slot));
            // 共通セットの引き継ぎ分も消す（外したのに戻らない）。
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
            // fix465: 今持っている武器に付けられない技は
            // セット自体を拒否する（カスタマイズでも非表示）。
            if (!canUseWithHeld(player, skill)) {
                player.displayClientMessage(Component.literal(
                        "《" + skill.displayName
                                + "》は今の武器には付けられない"),
                        true);
                sync(player);
                return;
            }
            tag.putString(setTagKey(weaponKey, slot), skill.id);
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
        handleAllocatePacket(player, skillOrdinal, 0);
    }

    /**
     * fix230: 段階指定の割り振り。戦闘は50行（10種×5段階）から
     * 段階を指定してクリックするので、指定段階が「次に開く段階」
     * （現在ランク+1）でなければ開けない（前段階が前提）。
     * targetStage=0 は従来通り次のランクを開く。
     */
    public static void handleAllocatePacket(ServerPlayer player,
                                            int skillOrdinal,
                                            int targetStage) {
        NormalSkill[] skills = NormalSkill.values();
        if (skillOrdinal < 0 || skillOrdinal >= skills.length) {
            return;
        }
        NormalSkill skill = skills[skillOrdinal];
        if (skill.isHidden()) {
            return; // fix229: 移行済みの旧スキルには割り振れない
        }
        CompoundTag tag = data(player);
        int rank = normalSkillRank(player, skill);
        if (targetStage > 0 && targetStage != rank + 1) {
            player.displayClientMessage(Component.literal(
                    targetStage <= rank
                            ? "《" + skill.displayName(targetStage)
                                    + "》は習得済"
                            : "前提《"
                                    + skill.displayName(targetStage - 1)
                                    + "》を先に解放して"), true);
            sync(player);
            return;
        }
        if (rank >= skill.maxRank()) {
            player.displayClientMessage(Component.literal(
                    "《" + skill.displayName(rank) + "》は最大ランク"), true);
            sync(player);
            return;
        }
        // fix227: 制作ツリーの前提（クリエイティブはテスト用に免除）。
        NormalSkill prereq = prerequisiteSkill(skill, rank + 1);
        if (prereq != null && !player.isCreative()
                && normalSkillRank(player, prereq)
                        < prerequisiteRank(skill, rank + 1)) {
            player.displayClientMessage(Component.literal(
                    "前提《" + prereq.displayName(
                                    prerequisiteRank(skill, rank + 1))
                            + "》が必要"), true);
            sync(player);
            return;
        }
        // fix229: 採取マスターの追加前提（伐採/釣りマスター）。
        if (!player.isCreative()) {
            for (NormalSkill extra : extraPrerequisites(skill)) {
                if (normalSkillRank(player, extra) <= 0) {
                    player.displayClientMessage(Component.literal(
                            "前提《" + extra.displayName(1)
                                    + "》が必要"), true);
                    sync(player);
                    return;
                }
            }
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
                "スキル《" + skill.displayName(rank + 1)
                        + "》になった（未使用pt "
                        + skillPoints(player) + "）"), true);
        sync(player);
    }


    // ------------------------------------------------------------------
    // fix210: スキルバフ（弱エンチャント風、時間制限＋再使用待ち）
    // ------------------------------------------------------------------

    /** Bキーで発動する対象として選ばれている通常スキル。 */
    public static NormalSkill selectedBuffSkill(Player player) {
        int ordinal = data(player).getInt("buff_selected");
        NormalSkill[] skills = NormalSkill.values();
        return ordinal >= 0 && ordinal < skills.length
                ? skills[ordinal] : NormalSkill.WEAPON_DEFENSE;
    }

    /** 現在効いているバフのスキル。無ければ null（期限切れも null）。 */
    public static NormalSkill activeBuffSkill(Player player) {
        CompoundTag tag = data(player);
        if (player.level().getGameTime() >= tag.getLong("buff_until")) {
            return null;
        }
        int ordinal = tag.getInt("buff_active");
        NormalSkill[] skills = NormalSkill.values();
        return ordinal >= 0 && ordinal < skills.length
                ? skills[ordinal] : null;
    }

    /** 現在効いているバフのレベル（発動時のランク、1〜5）。 */
    public static int activeBuffLevel(Player player) {
        return activeBuffSkill(player) == null ? 0
                : Math.min(NormalSkill.MAX_RANK,
                        Math.max(1, data(player).getInt("buff_level")));
    }

    /** 指定スキルが今バフとして効いているならレベル、違えば0。 */
    public static int buffLevel(Player player, NormalSkill skill) {
        return activeBuffSkill(player) == skill
                ? activeBuffLevel(player) : 0;
    }

    private static long buffCooldownUntil(Player player,
                                          NormalSkill skill) {
        return data(player).getLong("buff_cd_" + skill.id);
    }

    /** fix229: Bキーバフの対象にできるか。常時効果の段階ノード
     *  （制作系・採掘・伐採・採取マスター）と移行済み旧スキルは
     *  対象外。釣り段階は所有する最高段階だけ（クリエイティブは
     *  釣りマスターだけ）対象にする。 */
    public static boolean isBuffSelectable(Player player,
                                           NormalSkill skill) {
        if (skill.isHidden() || skill.isCraftStage()
                || skill.id.startsWith("mining_")
                || skill.id.startsWith("lumber_")
                || skill == NormalSkill.GATHERING_MASTER) {
            return false;
        }
        int fishing = fishingStageLevel(skill);
        if (fishing > 0) {
            return player.isCreative()
                    ? skill == NormalSkill.FISHING_MASTER
                    : fishing == gatheringStage(player, FISHING_STAGES);
        }
        return player.isCreative()
                || normalSkillRank(player, skill) > 0;
    }

    /** fix229: バフのレベル。釣り段階は段階（1〜5）、他はランク。
     *  クリエイティブは最大（釣りは入れ食い5）。 */
    public static int buffLevelFor(Player player, NormalSkill skill) {
        int fishing = fishingStageLevel(skill);
        if (fishing > 0) {
            return player.isCreative() ? 5 : fishing;
        }
        return player.isCreative() ? skill.maxRank()
                : normalSkillRank(player, skill);
    }

    /** fix210: Bキー（action 0=発動、1=Shift+Bで対象を次の
     *  解放済みスキルへ切替）。サーバー検証。 */
    public static void handleBuffPacket(ServerPlayer player, int action) {
        CompoundTag tag = data(player);
        long now = player.level().getGameTime();
        if (action == 1) {
            NormalSkill[] skills = NormalSkill.values();
            int start = selectedBuffSkill(player).ordinal();
            for (int i = 1; i <= skills.length; i++) {
                NormalSkill next = skills[(start + i) % skills.length];
                // fix227: 制作系5段階は常時効果なのでバフ対象外。
                // fix229: 採掘/伐採段階・採取マスターも常時効果で
                // 対象外。釣り段階は所有する最高段階だけ対象
                // （入れ食いのレベルは段階で決まる）。旧スキルも対象外。
                if (isBuffSelectable(player, next)) {
                    tag.putInt("buff_selected", next.ordinal());
                    long cd = Math.max(0,
                            buffCooldownUntil(player, next) - now);
                    int nextLevel = buffLevelFor(player, next);
                    player.displayClientMessage(Component.literal(
                            "バフ対象: 《" + next.displayName(nextLevel)
                                    + "》 " + next.buffLabel(nextLevel)
                                    + (cd > 0
                                            ? "（再使用まで "
                                                    + (cd + 19) / 20 + "秒）"
                                            : "（Bキーで発動）")), true);
                    sync(player);
                    return;
                }
            }
            player.displayClientMessage(Component.literal(
                    "解放済みの通常スキルがない"
                            + "（SAOメニューのSkillsでSP割り振り）"), true);
            sync(player);
            return;
        }
        NormalSkill skill = selectedBuffSkill(player);
        int rank = normalSkillRank(player, skill);
        if (rank <= 0 && !player.isCreative()) {
            player.displayClientMessage(Component.literal(
                    "《" + skill.displayName(rank) + "》は未解放"
                            + "（Shift+Bで対象切替）"), true);
            sync(player);
            return;
        }
        if (activeBuffSkill(player) == skill) {
            long left = Math.max(0, tag.getLong("buff_until") - now);
            player.displayClientMessage(Component.literal(
                    "《" + skill.displayName(rank) + "》バフ発動中（残り "
                            + (left + 19) / 20 + "秒）"), true);
            sync(player);
            return;
        }
        long cooldown = buffCooldownUntil(player, skill) - now;
        if (cooldown > 0 && !player.isCreative()) {
            player.displayClientMessage(Component.literal(
                    "《" + skill.displayName(rank) + "》は再使用待ち（残り "
                            + (cooldown + 19) / 20 + "秒）"), true);
            sync(player);
            return;
        }
        int level = buffLevelFor(player, skill);
        // fix227: 付与は時間バフではなく、その場で手持ちに
        // ランダム付与する（失敗したら再使用待ちは消費しない）。
        if (skill == NormalSkill.ENCHANTING) {
            if (!applyRandomEnchant(player, level)) {
                sync(player);
                return;
            }
            tag.putLong("buff_cd_" + skill.id,
                    now + (player.isCreative()
                            ? 0 : BUFF_COOLDOWN_TICKS));
            player.level().playSound(null, player.blockPosition(),
                    SoundEvents.ENCHANTMENT_TABLE_USE,
                    SoundSource.PLAYERS, 0.8F, 1.2F);
            sync(player);
            return;
        }
        int duration = buffDurationTicks(skill, level);
        tag.putInt("buff_active", skill.ordinal());
        tag.putInt("buff_level", level);
        tag.putLong("buff_until", now + duration);
        tag.putLong("buff_cd_" + skill.id,
                now + (player.isCreative() ? 0 : BUFF_COOLDOWN_TICKS));
        applyBuffEffects(player, skill, level);
        // fix219: 釣りは投げ済みの浮きにも入れ食いを効かせる。
        // fix229: 釣り段階ノード（効果1分）でも同じ。
        if (fishingStageLevel(skill) > 0 && player.fishing != null) {
            applyLure(player.fishing, level);
        }
        player.level().playSound(null, player.blockPosition(),
                SoundEvents.ENCHANTMENT_TABLE_USE, SoundSource.PLAYERS,
                0.6F, 1.4F);
        player.displayClientMessage(Component.literal(
                "《" + skill.displayName(level) + "》バフ: "
                        + skill.buffLabel(level) + "（" + duration / 20
                        + "秒、既存エンチャントとは大きい方だけ）"),
                true);
        sync(player);
    }

    /**
     * fix227: 《付与》Bキーで手持ち（メインハンド）にランダムな
     * エンチャントを1つ付ける。エンチャントテーブル／金床／
     * エンチャント本の経路を封じた代替。ランクが上がるほど
     * レアなエンチャントと高いレベルが付きやすい
     * （付与1=弱い物だけ・レベル1、付与5=宝物級も・最大レベルまで）。
     * 呪いは付かない。既に付いている物はレベルが上がる方向にだけ
     * 選ばれる。付けられなければ false（再使用待ちは消費しない）。
     */
    private static boolean applyRandomEnchant(ServerPlayer player,
                                              int rank) {
        ItemStack stack = player.getMainHandItem();
        if (stack.isEmpty() || stack.is(Items.ENCHANTED_BOOK)) {
            player.displayClientMessage(Component.literal(
                    "付与したいアイテムを手に持って"), true);
            return false;
        }
        Map<Enchantment, Integer> existing =
                EnchantmentHelper.getEnchantments(stack);
        List<Enchantment> candidates = new ArrayList<>();
        List<Double> weights = new ArrayList<>();
        double total = 0.0;
        for (Enchantment enchantment
                : BuiltInRegistries.ENCHANTMENT) {
            if (enchantment.isCurse()
                    || !enchantment.canEnchant(stack)
                    || existing.getOrDefault(enchantment, 0)
                            >= enchantment.getMaxLevel()) {
                continue;
            }
            // 宝物級（修繕など）は付与4から。
            if (enchantment.isTreasureOnly() && rank < 4) {
                continue;
            }
            boolean compatible = true;
            for (Enchantment other : existing.keySet()) {
                if (other != enchantment
                        && !enchantment.isCompatibleWith(other)) {
                    compatible = false;
                    break;
                }
            }
            if (!compatible) {
                continue;
            }
            double weight = switch (enchantment.getRarity()) {
                case COMMON -> 10.0;
                case UNCOMMON -> 5.0 * (1.0 + 0.5 * (rank - 1));
                case RARE -> 2.0 * (1.0 + 1.5 * (rank - 1));
                case VERY_RARE -> 1.0 * (1.0 + 3.0 * (rank - 1));
            };
            candidates.add(enchantment);
            weights.add(weight);
            total += weight;
        }
        if (candidates.isEmpty()) {
            player.displayClientMessage(Component.literal(
                    "このアイテムには付けられるエンチャントがない"),
                    true);
            return false;
        }
        double roll = player.getRandom().nextDouble() * total;
        Enchantment chosen = candidates.get(candidates.size() - 1);
        for (int i = 0; i < candidates.size(); i++) {
            roll -= weights.get(i);
            if (roll <= 0.0) {
                chosen = candidates.get(i);
                break;
            }
        }
        int cap = Math.min(chosen.getMaxLevel(), Math.max(1, rank));
        int level = cap;
        float levelRoll = player.getRandom().nextFloat();
        if (levelRoll >= 0.75F) {
            level = Math.max(1, cap - 2);
        } else if (levelRoll >= 0.5F) {
            level = Math.max(1, cap - 1);
        }
        int before = existing.getOrDefault(chosen, 0);
        int after = Math.min(chosen.getMaxLevel(),
                Math.max(level, before + 1));
        Map<Enchantment, Integer> updated = new HashMap<>(existing);
        updated.put(chosen, after);
        EnchantmentHelper.setEnchantments(updated, stack);
        player.displayClientMessage(Component.literal(
                "《" + NormalSkill.ENCHANTING.displayName(rank)
                        + "》").append(chosen.getFullname(after))
                        .append(Component.literal(" を付与した")), true);
        return true;
    }

    /** 効果（ポーション系）で表すバフ。バニラの効果マージは
     *  高いレベルが勝つので、ポーション等とは重複しない。 */
    private static void applyBuffEffects(ServerPlayer player,
                                         NormalSkill skill, int level) {
        switch (skill) {
            case SEARCHING -> player.addEffect(new MobEffectInstance(
                    MobEffects.LUCK, 60, level - 1, false, false));
            case FIRST_AID -> player.addEffect(new MobEffectInstance(
                    MobEffects.ABSORPTION, 60, level - 1, false, false));
            case INGREDIENT -> player.addEffect(new MobEffectInstance(
                    MobEffects.REGENERATION, 60,
                    level >= 5 ? 1 : 0, false, false));
            // fix211: 追加通常スキルのバフ（ポーション系）。
            // バニラの効果マージで高いレベルが勝つので、
            // ポーション等とは重複しない。
            case ACROBATICS -> player.addEffect(new MobEffectInstance(
                    MobEffects.JUMP, 60,
                    level >= 4 ? 1 : 0, false, false));
            case HIDING -> player.addEffect(new MobEffectInstance(
                    MobEffects.INVISIBILITY, 60, 0, false, false));
            case NUTRITION -> player.addEffect(new MobEffectInstance(
                    MobEffects.ABSORPTION, 60,
                    level >= 4 ? 1 : 0, false, false));
            case SWEETS -> player.addEffect(new MobEffectInstance(
                    MobEffects.MOVEMENT_SPEED, 60,
                    level >= 4 ? 1 : 0, false, false));
            case SMELTING -> player.addEffect(new MobEffectInstance(
                    MobEffects.FIRE_RESISTANCE, 60, 0, false, false));
            // fix222: 追加20種のポーション系バフ。
            case LIGHT_ARMOR -> player.addEffect(new MobEffectInstance(
                    MobEffects.DAMAGE_RESISTANCE, 60,
                    level >= 4 ? 1 : 0, false, false));
            case BATTLE_HEALING ->
                    player.addEffect(new MobEffectInstance(
                            MobEffects.REGENERATION, 60,
                            level >= 5 ? 1 : 0, false, false));
            case MEAT_COOKING -> player.addEffect(
                    new MobEffectInstance(MobEffects.DAMAGE_BOOST, 60,
                            level >= 4 ? 1 : 0, false, false));
            case FISH_COOKING -> player.addEffect(
                    new MobEffectInstance(MobEffects.WATER_BREATHING,
                            60, 0, false, false));
            default -> {
            }
        }
    }

    /** 死亡でバフは切れる（再使用待ちと対象選択は残る）。 */
    @SubscribeEvent
    public static void onPlayerDeath(LivingDeathEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            CompoundTag tag = data(player);
            tag.putLong("buff_until", 0L);
            sync(player);
        }
    }

    /** Send the owner's skill state to their client (SKILL page). */
    public static void sync(ServerPlayer player) {
        CompoundTag tag = data(player);
        List<String> learned = new ArrayList<>();
        ListTag learnedTag = learnedTag(tag);
        for (int i = 0; i < learnedTag.size(); i++) {
            learned.add(learnedTag.getString(i));
        }
        // fix465: 武器種別ごとのセットを "KEY=id;KEY2=id2"
        // 形式でまとめて送る（パケット形式は不変）。共通
        // セット（旧）は "*=id" として含める。
        String[] sets = new String[MotionSlot.values().length];
        for (MotionSlot slot : MotionSlot.values()) {
            StringBuilder encoded = new StringBuilder();
            String legacy = tag.getString("set_" + slot.name());
            if (!legacy.isEmpty()) {
                encoded.append("*=").append(legacy);
            }
            for (String key : tag.getAllKeys()) {
                String prefix = "set_";
                String suffix = "_" + slot.name();
                if (key.startsWith(prefix) && key.endsWith(suffix)
                        && key.length() > prefix.length()
                                + suffix.length()) {
                    String id = tag.getString(key);
                    if (!id.isEmpty()) {
                        if (encoded.length() > 0) {
                            encoded.append(';');
                        }
                        encoded.append(key.substring(prefix.length(),
                                key.length() - suffix.length()))
                                .append('=').append(id);
                    }
                }
            }
            sets[slot.ordinal()] = encoded.toString();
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
        // fix210: バフ状態（対象/発動中/レベル/残り/再使用待ち）。
        long now = player.level().getGameTime();
        NormalSkill active = activeBuffSkill(player);
        NormalSkill selected = selectedBuffSkill(player);
        int buffRemaining = active == null ? 0
                : (int) Math.max(0, tag.getLong("buff_until") - now);
        int buffCooldown = (int) Math.max(0,
                buffCooldownUntil(player, selected) - now);
        ModNetwork.CHANNEL.send(PacketDistributor.PLAYER.with(() -> player),
                new ModNetwork.SkillSyncPacket(String.join(",", learned),
                        sets, progress, uniques, prof,
                        skillPoints(player), ranks,
                        selected.ordinal(),
                        active == null ? -1 : active.ordinal(),
                        activeBuffLevel(player),
                        buffRemaining, buffCooldown));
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
    /** fix210: 耐久力バフ用に両手アイテムの耐久値変化を追う
     *  （アイテム参照が変わったらリセット）。 */
    private record HeldDamage(ItemStack main, int mainDamage,
                              ItemStack off, int offDamage) {}
    private static final Map<UUID, HeldDamage> HELD_DAMAGE =
            new HashMap<>();
    /** fix222: 《回復》用に最後に被弾したtickを覚える。 */
    private static final Map<UUID, Integer> LAST_HURT_TICK =
            new HashMap<>();

    /** Current motion slot (fix191: shared by the client left-click
     *  prediction and the server validation, so both agree on what
     *  counts as 通常 vs 走り / 空中・落下 / スニーク). */
    public static MotionSlot motionOf(Player player) {
        if (!player.onGround()) {
            // fix270: 上昇中も落下中も同じ空中・落下枠。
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
                                + "、SAOメニューのSkillsで割り振り）"), true);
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
                boolean searchingBuff = buffLevel(player,
                        NormalSkill.SEARCHING) > 0;
                if (searching > 0
                        && (player.isShiftKeyDown() || searchingBuff)) {
                    double radius = (12.0 + searching * 4.0)
                            * (searchingBuff ? 1.5 : 1.0);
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
                // fix211: 追加通常スキルの常時効果。
                if (normalSkillRank(player, NormalSkill.HIDING) > 0
                        && player.isShiftKeyDown()) {
                    player.addEffect(new MobEffectInstance(
                            MobEffects.MOVEMENT_SPEED, 40, 0,
                            false, false));
                }
                // fix222: 《バトルヒーリングスキル》10秒被弾なしで少しずつ回復。
                int battleHealing = normalSkillRank(player,
                        NormalSkill.BATTLE_HEALING);
                if (battleHealing > 0 && player.isAlive()
                        && player.getHealth() < player.getMaxHealth()
                        && now - LAST_HURT_TICK.getOrDefault(
                                player.getUUID(), -100000) >= 200
                        && now % 100 == 0) {
                    player.heal(0.2F * battleHealing);
                }
            }
            // fix210: スキルバフの期限・周期効果・耐久力。
            tickBuff(player, now);
            trackCheckSixTurn(player, now);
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

    private static String itemPath(ItemStack stack) {
        ResourceLocation id = BuiltInRegistries.ITEM
                .getKey(stack.getItem());
        return id == null ? "" : id.getPath();
    }

    /** fix210: バフの期限切れ通知と1秒ごとの周期効果。
     *  耐久力バフは両手アイテムの耐久値が増えた分を、既存の
     *  耐久力エンチャントを超えた分だけの確率で払い戻す
     *  （最大値方式: 既存3＋バフ5なら実効5、既存5以上なら無効）。 */
    private static void tickBuff(ServerPlayer player, int now) {
        CompoundTag tag = data(player);
        long gameTime = player.level().getGameTime();
        NormalSkill active = activeBuffSkill(player);
        if (active == null && tag.getLong("buff_until") > 0
                && gameTime >= tag.getLong("buff_until")) {
            tag.putLong("buff_until", 0L);
            int ordinal = tag.getInt("buff_active");
            if (ordinal >= 0
                    && ordinal < NormalSkill.values().length) {
                player.displayClientMessage(Component.literal(
                        "《" + NormalSkill.values()[ordinal].displayName(
                                        normalSkillRank(player,
                                                NormalSkill.values()[ordinal]))
                                + "》バフ終了"), true);
            }
            sync(player);
        }
        // 耐久力: 変化追跡は常時（バフ開始直後の誤払い戻し防止）。
        ItemStack main = player.getMainHandItem();
        ItemStack off = player.getOffhandItem();
        HeldDamage prev = HELD_DAMAGE.get(player.getUUID());
        if (prev != null && !player.isCreative()
                && buffLevel(player, NormalSkill.SMITHING) > 0) {
            refundUnbreaking(player, prev.main(), main,
                    prev.mainDamage());
            refundUnbreaking(player, prev.off(), off,
                    prev.offDamage());
        }
        HELD_DAMAGE.put(player.getUUID(), new HeldDamage(main,
                main.getDamageValue(), off, off.getDamageValue()));
        if (active == null || now % 20 != 0 || !player.isAlive()) {
            return;
        }
        int level = activeBuffLevel(player);
        applyBuffEffects(player, active, level);
        switch (active) {
            case COOKING -> {
                if (now % 100 == 0) {
                    player.getFoodData().eat(0, 0.5F * level);
                }
            }
            case PRESERVATION, PORTABLE_FOOD ->
                    player.getFoodData().setExhaustion(0.0F);
            // fix222: 調味=隠し満腹度、毒味=毒・空腹・吐き気無効。
            case SEASONING -> {
                if (now % 100 == 0) {
                    player.getFoodData().eat(0, 0.5F * level);
                }
            }
            case POISON_TASTING -> {
                player.removeEffect(MobEffects.POISON);
                player.removeEffect(MobEffects.HUNGER);
                player.removeEffect(MobEffects.CONFUSION);
            }
            // fix227: 付与は即時付与（時間バフなし）、修理は削除。
            default -> {
            }
        }
    }

    private static void refundUnbreaking(ServerPlayer player,
                                         ItemStack before,
                                         ItemStack after,
                                         int beforeDamage) {
        if (before != after || !after.isDamageableItem()) {
            return;
        }
        int gained = after.getDamageValue() - beforeDamage;
        if (gained <= 0) {
            return;
        }
        int existing = EnchantmentHelper.getItemEnchantmentLevel(
                Enchantments.UNBREAKING, after);
        int effective = Math.max(existing,
                buffLevel(player, NormalSkill.SMITHING));
        if (effective <= existing) {
            return;
        }
        // バニラの消費確率 1/(Lv+1) を実効Lvまで下げる分だけ払い戻す。
        float refundChance = 1.0F
                - (existing + 1.0F) / (effective + 1.0F);
        int refund = 0;
        for (int i = 0; i < gained; i++) {
            if (player.getRandom().nextFloat() < refundChance) {
                refund++;
            }
        }
        if (refund > 0) {
            after.setDamageValue(Math.max(0,
                    after.getDamageValue() - refund));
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

    /** Weapon-category match for a set skill. fix399: 神器では
     *  セット技は発動できない（例外のラディアント／シルヴァリーも
     *  専用技だけ。夜空の剣サイクロンは削除済み）。 */
    public static boolean canUseWithHeld(Player player,
                                         SwordSkill skill) {
        if (WeaponCategories.isShinki(player.getMainHandItem())) {
            return false;
        }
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
            case MARTIAL -> player.getMainHandItem().isEmpty();
            case DUAL_WIELD -> DualWield.isDualWielding(player)
                    && hasUnique(player, UniqueSkill.DUAL_WIELD);
            // fix465: OSSは技ごとに武器固定。マザーズ・
            // ロザリオは片手剣のみ（刀・細剣・曲刀では不可。
            // マクアフィテル／ラディアントの専用経路は別）。
            case OSS -> switch (skill.id) {
                case "mothers_rosario" -> "SWORD".equals(weapon);
                case "starry_tear" -> "RAPIER".equals(weapon);
                case "volcanic_blazer" ->
                        "GREATSWORD".equals(weapon);
                default -> false;
            };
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
            default -> false;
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
                        "liberator_sword", "excalibur",
                        "guilty_thorn",
                        // fix426: Radius は片手剣熟練度.
                        "an_incarnate_of_the_radius" ->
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
    // Learning (fix215: manual unlock, no sword-skill log;
    // achievement log is unique skills only)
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
        // fix215: 熟練度が到達しても自動では開放しない。
        // SAOメニュー（E）/ステイシアの窓で自分でクリックして
        // 開放するまで未習得のまま（ログも流れない）。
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

    /**
     * fix215: ソードスキルの手動開放。熟練度が到達しても自動では
     * 開放せず、プレイヤーがSAOメニュー（E）のソードスキル一覧
     * （またはステイシアの窓SKILLページ）でクリックしたときだけ
     * 習得になる。習得ログは流さない（実績ログはユニークスキル
     * だけ。unlockUnique の虹色メッセージは従来通り）。
     * 前提技・ユニーク前提・必要熟練度はサーバーで検証する。
     */
    public static void handleUnlockSwordSkillPacket(ServerPlayer player,
                                                    String skillId) {
        SwordSkill skill = skillId == null ? null
                : SwordSkill.byId(skillId);
        if (skill == null) {
            return;
        }
        CompoundTag tag = data(player);
        if (isLearnedRaw(tag, skill)) {
            sync(player);
            return;
        }
        if (skill.category == SwordSkill.Category.DUAL_WIELD
                && !hasUniqueRaw(tag, UniqueSkill.DUAL_WIELD)) {
            player.displayClientMessage(Component.literal(
                    "二刀流の技はユニークスキル《二刀流》の解放が必要"),
                    true);
            sync(player);
            return;
        }
        if (skill == SwordSkill.MOTHERS_ROSARIO) {
            // fix237: マザーズ・ロザリオは熟練度では開かない。
            // ユウキを倒したときだけ開放される（既習得者は保持）。
            player.displayClientMessage(Component.literal(
                    "《マザーズ・ロザリオ》はユウキを倒すと開放される"),
                    true);
            sync(player);
            return;
        }
        SwordSkill prereq = prerequisite(skill);
        if (prereq != null && !isLearnedRaw(tag, prereq)) {
            player.displayClientMessage(Component.literal(
                    "前提技《" + prereq.displayName + "》を先に解放して"),
                    true);
            sync(player);
            return;
        }
        if (effectiveProficiency(player, skill)
                < requiredProficiency(skill)) {
            player.displayClientMessage(Component.literal(
                    "まだ熟練度が到達していない"), true);
            sync(player);
            return;
        }
        learnedTag(tag).add(StringTag.valueOf(skill.id));
        // ログは流さない。本人へのアクションバー表示だけ。
        player.displayClientMessage(Component.literal(
                "ソードスキル《" + skill.displayName + "》を解放した"),
                true);
        player.serverLevel().playSound(null, player.blockPosition(),
                SoundEvents.PLAYER_LEVELUP, SoundSource.PLAYERS,
                0.7F, 1.4F);
        sync(player);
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
        // fix215: 二刀流ツリーの技も自動では開かない。
        // ユニーク解放後、熟練度が到達していれば一覧で
        // クリックして自分で開放する。
        sync(player);
    }

    /** fix237: 実績解除済みか。 */
    public static boolean hasAchievement(Player player,
                                         Achievement achievement) {
        return data(player).getBoolean("achievement_" + achievement.id);
    }

    /** fix237: 実績解除。虹色タイトルのシステムメッセージを
     *  全員に流す（ユニークスキル解放と同じ形式）。既に解除済み
     *  なら何もせず false。 */
    private static boolean grantAchievement(ServerPlayer player,
                                            Achievement achievement) {
        CompoundTag tag = data(player);
        if (tag.getBoolean("achievement_" + achievement.id)) {
            return false;
        }
        tag.putBoolean("achievement_" + achievement.id, true);
        Component message = Component.literal("[SYSTEM] ")
                .withStyle(ChatFormatting.AQUA, ChatFormatting.BOLD)
                .append(Component.literal(player.getGameProfile().getName())
                        .withStyle(ChatFormatting.WHITE, ChatFormatting.BOLD))
                .append(Component.literal(" が実績 ")
                        .withStyle(ChatFormatting.GRAY))
                .append(rainbow("《" + achievement.title + "》"))
                .append(Component.literal(" を解除しました！")
                        .withStyle(ChatFormatting.GRAY));
        player.server.getPlayerList().broadcastSystemMessage(message, false);
        player.serverLevel().playSound(null, player.blockPosition(),
                SoundEvents.UI_TOAST_CHALLENGE_COMPLETE,
                SoundSource.PLAYERS, 1.0F, 1.0F);
        player.serverLevel().sendParticles(ParticleTypes.END_ROD,
                player.getX(), player.getY() + 1.2, player.getZ(),
                60, 0.6, 0.9, 0.6, 0.08);
        sync(player);
        return true;
    }

    /** fix237: ユウキ撃破で《マザーズ・ロザリオ》を開放する。
     *  熟練度・前提技は不要（実績報酬）。既習得なら何もしない。 */
    private static void unlockMothersRosario(ServerPlayer player) {
        CompoundTag tag = data(player);
        if (isLearnedRaw(tag, SwordSkill.MOTHERS_ROSARIO)) {
            return;
        }
        learnedTag(tag).add(StringTag.valueOf(
                SwordSkill.MOTHERS_ROSARIO.id));
        player.displayClientMessage(Component.literal(
                "ソードスキル《マザーズ・ロザリオ》を開放した"),
                true);
        sync(player);
    }

    /** fix337/fix340: 実績《THE END》＋ヘカートⅡドロップ。
     *  銃のとどめでエンダードラゴン
     *  を倒したとき GunItem.hurtTarget から呼ばれる（銃ダメージは
     *  playerAttack ソースなので LivingDeathEvent では近接と
     *  区別できない。光剣は射撃しないので対象外）。 */
    public static void onGunKillEnderDragon(ServerPlayer player) {
        grantAchievement(player, Achievement.THE_END);
        // fix340: THE END が解放される条件（銃でエンダードラゴンを
        // 倒す）を満たすたびにヘカートⅡを1個ドロップする。
        // ドラゴンの死亡位置は空中／奈落のことがあるため、拾い
        // 損ねないよう倒したプレイヤーの足元に落とす。
        player.spawnAtLocation(new ItemStack(ModItems.HECATE_II.get()));
        player.displayClientMessage(Component.literal(
                "Ultima Ratio Hécate IIをドロップした"), true);
    }

    // fix337: 実績《どんな時もチェックシックスよ》。
    // 10tick（0.5秒）以内に150度以上（≒180度フリック）振り向いたら
    // 「振り向き」として記録し、その後40tick（2秒）以内に、振り向く
    // 前は後ろ（向きから120度以上ずれ）にいた敵を倒すと解除。
    // ゆっくり180度回る通常戦闘では発動しない。テレポート等の
    // 位置ジャンプ・次元移動では履歴を捨てる。
    private record YawSample(float yaw, int tick, double x, double y,
                             double z, String dimension) {}

    private record CheckSixTurn(float preTurnYaw, int expireTick) {}

    private static final Map<UUID, ArrayDeque<YawSample>> YAW_HISTORY =
            new HashMap<>();
    private static final Map<UUID, CheckSixTurn> CHECK_SIX_TURNS =
            new HashMap<>();

    private static void trackCheckSixTurn(ServerPlayer player, int now) {
        UUID id = player.getUUID();
        if (!player.isAlive()
                || hasAchievement(player, Achievement.CHECK_SIX)) {
            YAW_HISTORY.remove(id);
            CHECK_SIX_TURNS.remove(id);
            return;
        }
        String dimension = player.level().dimension().location()
                .toString();
        ArrayDeque<YawSample> history = YAW_HISTORY.computeIfAbsent(id,
                k -> new ArrayDeque<>());
        YawSample last = history.peekLast();
        if (last != null && (!last.dimension().equals(dimension)
                || player.distanceToSqr(last.x(), last.y(), last.z())
                        > 64.0)) {
            history.clear();
            CHECK_SIX_TURNS.remove(id);
        }
        history.addLast(new YawSample(player.getYRot(), now,
                player.getX(), player.getY(), player.getZ(),
                dimension));
        while (!history.isEmpty()
                && now - history.peekFirst().tick() > 10) {
            history.pollFirst();
        }
        YawSample oldest = history.peekFirst();
        if (oldest == null || now - oldest.tick() < 2) {
            return;
        }
        float turned = Math.abs(Mth.wrapDegrees(
                player.getYRot() - oldest.yaw()));
        CheckSixTurn active = CHECK_SIX_TURNS.get(id);
        if (turned >= 150.0F
                && (active == null || now > active.expireTick())) {
            CHECK_SIX_TURNS.put(id,
                    new CheckSixTurn(oldest.yaw(), now + 40));
        }
    }

    /** fix337: 振り向き直後の撃破か（敵が振り向く前の後ろに
     *  いたか）を判定して実績《どんな時もチェックシックスよ》。 */
    private static void checkCheckSix(ServerPlayer killer,
                                      LivingEntity victim) {
        CheckSixTurn turn = CHECK_SIX_TURNS.get(killer.getUUID());
        if (turn == null) {
            return;
        }
        if (killer.server.getTickCount() > turn.expireTick()) {
            CHECK_SIX_TURNS.remove(killer.getUUID());
            return;
        }
        double dx = victim.getX() - killer.getX();
        double dz = victim.getZ() - killer.getZ();
        if (dx * dx + dz * dz < 0.25) {
            return;
        }
        // Minecraft yaw: 0=南(+z), 90=西(-x), 180=北(-z), -90=東(+x)。
        float victimYaw = (float) Math.toDegrees(Math.atan2(-dx, dz));
        float behind = Math.abs(Mth.wrapDegrees(
                victimYaw - turn.preTurnYaw()));
        if (behind >= 120.0F) {
            CHECK_SIX_TURNS.remove(killer.getUUID());
            grantAchievement(killer, Achievement.CHECK_SIX);
        }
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
                        instanceof ServerPlayer killer)) {
            return;
        }
        // fix237: 実績。ヒースクリフ／ユウキは中立MOB（Monsterでは
        // ない）ので isHostile 判定の前に処理する。オベイロン
        // （fix401）も同じキャラクター実体なのでここで処理する。
        // 倒した本人だけが
        // 解除する（環境死・他MOBの撃破では解除しない）。
        if (victim instanceof SaoCharacterEntity character) {
            if (character.kind() == SaoCharacterEntity.Kind.HEATHCLIFF) {
                grantAchievement(killer,
                        Achievement.HEATHCLIFF_DEFEATED);
            } else if (character.kind()
                    == SaoCharacterEntity.Kind.YUUKI) {
                grantAchievement(killer, Achievement.YUUKI_DEFEATED);
                unlockMothersRosario(killer);
            } else if (character.kind()
                    == SaoCharacterEntity.Kind.OBERON) {
                // fix401: 実績《ID ヒースクリフ》。
                grantAchievement(killer, Achievement.ID_HEATHCLIFF);
            }
            return;
        }
        if (!AbilityManager.isHostile(victim)) {
            return;
        }
        // fix337: 180度振り向いて後ろの敵を倒す。
        checkCheckSix(killer, victim);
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

    /** fix219: 釣りバフ＝入れ食い（ランク）。投げた浮きの
     *  入れ食いレベルを、竿の入れ食いとバフの大きい方にする。
     *  fix229: 釣り段階バフ（効果1分）と、採取マスターの常時
     *  入れ食い5＋宝釣り5も同じ方式（大きい方だけ）。 */
    private static Field lureSpeedField;
    private static Field luckField;

    private static void applyLuck(FishingHook hook, int level) {
        try {
            if (luckField == null) {
                luckField = ObfuscationReflectionHelper.findField(
                        FishingHook.class, "f_37096_");
            }
            int current = luckField.getInt(hook);
            if (level > current) {
                luckField.setInt(hook, level);
            }
        } catch (ReflectiveOperationException | RuntimeException e) {
            // 宝釣りが効かないだけで落とさない。
        }
    }

    private static void applyLure(FishingHook hook, int level) {
        try {
            if (lureSpeedField == null) {
                lureSpeedField = ObfuscationReflectionHelper.findField(
                        FishingHook.class, "f_37097_");
            }
            int current = lureSpeedField.getInt(hook);
            if (level > current) {
                lureSpeedField.setInt(hook, level);
            }
        } catch (ReflectiveOperationException | RuntimeException e) {
            // 入れ食いが効かないだけで落とさない。
        }
    }

    @SubscribeEvent
    public static void onFishingHookJoin(EntityJoinLevelEvent event) {
        if (event.getLevel().isClientSide
                || !(event.getEntity() instanceof FishingHook hook)
                || !(hook.getPlayerOwner()
                        instanceof ServerPlayer owner)) {
            return;
        }
        int level = 0;
        NormalSkill active = activeBuffSkill(owner);
        if (active != null && fishingStageLevel(active) > 0) {
            level = activeBuffLevel(owner);
        }
        if (isGatheringMaster(owner)) {
            // fix229: 採取マスターは常時 入れ食い5＋宝釣り5。
            level = Math.max(level, 5);
            applyLuck(hook, 5);
        }
        if (level > 0) {
            applyLure(hook, level);
        }
    }

    /** fix211: 付与の経験値オーブ増加。 */
    @SubscribeEvent
    public static void onPickupXp(PlayerXpEvent.PickupXp event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) {
            return;
        }
        float bonus = 0.05F * normalSkillRank(player,
                NormalSkill.ENCHANTING);
        if (bonus > 0 && event.getOrb().value > 0) {
            event.getOrb().value += Math.max(1,
                    Math.round(event.getOrb().value * bonus));
        }
    }

    /** バニラのダメージ増加の追加ダメージ（Lv1で+1、以降+0.5）。 */
    private static float sharpnessBonus(int level) {
        return level <= 0 ? 0.0F : 0.5F * level + 0.5F;
    }

    /** ユニークスキルの常時補正（仮置き）＋fix201 熟練度/武器防御。 */
    @SubscribeEvent
    public static void onLivingHurt(LivingHurtEvent event) {
        if (event.getEntity().level().isClientSide
                || event.getAmount() <= 0) {
            return;
        }
        // 通常スキル《防御》: 受けるダメージ -2%/ランク。
        if (event.getEntity() instanceof ServerPlayer victim) {
            LAST_HURT_TICK.put(victim.getUUID(),
                    victim.server.getTickCount());
            int defense = normalSkillRank(victim,
                    NormalSkill.WEAPON_DEFENSE);
            if (defense > 0) {
                event.setAmount(event.getAmount()
                        * (1.0F - 0.02F * defense));
            }
            // fix211: 軽業／精錬の被ダメージ軽減。
            float reduction = 0.0F;
            if (event.getSource().is(DamageTypeTags.IS_FALL)) {
                reduction += 0.08F * normalSkillRank(victim,
                        NormalSkill.ACROBATICS);
            }
            if (event.getSource().is(DamageTypeTags.IS_FIRE)) {
                reduction += 0.05F * normalSkillRank(victim,
                        NormalSkill.SMELTING);
            }
            // fix222: 軽装=飛び道具、重装=爆発、盾御=構え中。
            if (event.getSource().is(DamageTypeTags.IS_PROJECTILE)) {
                reduction += 0.04F * normalSkillRank(victim,
                        NormalSkill.LIGHT_ARMOR);
            }
            if (event.getSource().is(DamageTypeTags.IS_EXPLOSION)) {
                reduction += 0.05F * normalSkillRank(victim,
                        NormalSkill.HEAVY_ARMOR);
            }
            if (victim.isBlocking()) {
                reduction += 0.04F * normalSkillRank(victim,
                        NormalSkill.SHIELD_DEFENSE);
            }
            if (reduction > 0.0F) {
                event.setAmount(event.getAmount()
                        * (1.0F - Math.min(0.60F, reduction)));
            }
            // fix210: 防護バフ。既存の防護EPFと大きい方だけが効く
            // よう、バニラの魔法吸収（EPF/25軽減）が後段で掛かる
            // 前に比率を補正する。防具を貫通するダメージには無効。
            int protectionBuff = buffLevel(victim,
                    NormalSkill.WEAPON_DEFENSE);
            if (event.getSource().is(DamageTypeTags.IS_EXPLOSION)) {
                protectionBuff = Math.max(protectionBuff,
                        buffLevel(victim, NormalSkill.HEAVY_ARMOR));
            }
            if (victim.isBlocking()) {
                protectionBuff = Math.max(protectionBuff,
                        buffLevel(victim, NormalSkill.SHIELD_DEFENSE));
            }
            if (protectionBuff > 0
                    && !event.getSource().is(
                            DamageTypeTags.BYPASSES_ARMOR)) {
                int existing = EnchantmentHelper.getDamageProtection(
                        victim.getArmorSlots(), event.getSource());
                int effective = Math.max(existing, protectionBuff);
                if (effective > existing) {
                    float before = 1.0F
                            - Math.min(existing, 20) / 25.0F;
                    float after = 1.0F
                            - Math.min(effective, 20) / 25.0F;
                    if (before > 0.0F) {
                        event.setAmount(event.getAmount()
                                * after / before);
                    }
                }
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
        // fix222: 体術（素手）。バフはダメージ増加そのもの。
        if (attacker.getMainHandItem().isEmpty()
                && event.getSource().getDirectEntity() == attacker) {
            multiplier *= 1.0F + 0.05F * normalSkillRank(attacker,
                    NormalSkill.MARTIAL_ARTS);
            int martialBuff = buffLevel(attacker,
                    NormalSkill.MARTIAL_ARTS);
            if (martialBuff > 0) {
                event.setAmount(event.getAmount()
                        + sharpnessBonus(martialBuff));
            }
        }
        if (multiplier != 1.0F) {
            event.setAmount(event.getAmount() * multiplier);
        }
    }

    // ------------------------------------------------------------------
    // fix201: 通常スキル効果（料理/採取/制作）
    // ------------------------------------------------------------------

    /** 料理: 食べ終わったときの追加効果。 */
    @SubscribeEvent
    public static void onUseItemFinish(
            LivingEntityUseItemEvent.Finish event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) {
            return;
        }
        if (itemPath(event.getItem()).contains("potion")) {
            return;
        }
        if (!event.getItem().isEdible()) {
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
        String food = itemPath(event.getItem());
        int nutrition = normalSkillRank(player,
                NormalSkill.NUTRITION);
        if (nutrition > 0) {
            player.addEffect(new MobEffectInstance(
                    MobEffects.ABSORPTION, 200,
                    nutrition >= 4 ? 1 : 0, false, false));
        }
        // fix222: 料理の追加5種。
        int seasoning = normalSkillRank(player,
                NormalSkill.SEASONING);
        if (seasoning > 0) {
            player.getFoodData().eat(0, seasoning * 0.4F);
        }
        int portable = normalSkillRank(player,
                NormalSkill.PORTABLE_FOOD);
        if (portable > 0) {
            player.getFoodData().setExhaustion(Math.max(0.0F,
                    player.getFoodData().getExhaustionLevel()
                            - portable));
        }
        int poisonTasting = normalSkillRank(player,
                NormalSkill.POISON_TASTING);
        if (poisonTasting > 0 && player.getRandom().nextFloat()
                < poisonTasting * 0.2F) {
            player.removeEffect(MobEffects.POISON);
            player.removeEffect(MobEffects.HUNGER);
            player.removeEffect(MobEffects.CONFUSION);
        }
        if (food.contains("beef") || food.contains("porkchop")
                || food.contains("chicken") || food.contains("mutton")
                || food.contains("rabbit")) {
            int meat = normalSkillRank(player,
                    NormalSkill.MEAT_COOKING);
            if (meat > 0) {
                player.heal(meat * 0.5F);
                player.addEffect(new MobEffectInstance(
                        MobEffects.DAMAGE_BOOST, 100 + 40 * meat,
                        meat >= 4 ? 1 : 0, false, false));
            }
        }
        if (food.contains("cod") || food.contains("salmon")
                || food.contains("tropical_fish")
                || food.contains("pufferfish")) {
            int fish = normalSkillRank(player,
                    NormalSkill.FISH_COOKING);
            if (fish > 0) {
                player.addEffect(new MobEffectInstance(
                        MobEffects.WATER_BREATHING,
                        200 + 100 * fish, 0, false, false));
            }
        }
        int sweets = normalSkillRank(player, NormalSkill.SWEETS);
        if (sweets > 0 && (food.contains("cake")
                || food.contains("cookie") || food.contains("pie")
                || food.contains("honey")
                || food.contains("sweet_berries"))) {
            player.addEffect(new MobEffectInstance(
                    MobEffects.MOVEMENT_SPEED, 100 + 40 * sweets,
                    sweets >= 4 ? 1 : 0, false, false));
        }
    }

    /** fix222: 石系ブロックか（鉱石は除く）。 */
    private static boolean isStoneBlock(
            net.minecraft.world.level.block.state.BlockState state) {
        String path = BuiltInRegistries.BLOCK.getKey(state.getBlock())
                .getPath();
        return !path.contains("_ore")
                && (path.contains("stone") || path.contains("deepslate")
                        || path.contains("tuff")
                        || path.contains("andesite")
                        || path.contains("diorite")
                        || path.contains("granite")
                        || path.contains("blackstone")
                        || path.contains("basalt")
                        || path.contains("netherrack")
                        || path.contains("end_stone")
                        || path.contains("cobblestone"));
    }

    /** fix222: 鉱石ブロックか。 */
    private static boolean isOreBlock(
            net.minecraft.world.level.block.state.BlockState state) {
        String path = BuiltInRegistries.BLOCK.getKey(state.getBlock())
                .getPath();
        return path.contains("_ore") || path.equals("ancient_debris");
    }

    /** 採取: 採掘・伐採の速度。 */
    @SubscribeEvent
    public static void onBreakSpeed(BreakSpeed event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) {
            return;
        }
        ItemStack held = player.getMainHandItem();
        // fix229: 旧《採掘》《伐採》の%速度は廃止し、段階の
        // 効率強化（常時、下の最大値方式）に置き換えた。
        // fix210: 効率強化バフ。道具の効率強化と大きい方だけ
        // （バニラの加算 Lv^2+1 の差分だけ足す）。
        int efficiencyBuff = 0;
        boolean master = isGatheringMaster(player);
        if (held.getItem() instanceof PickaxeItem) {
            // fix229: 採掘段階は石・鉱石に効率強化（段階、常時）。
            // 採取マスターは効率強化5。
            if (isStoneBlock(event.getState())
                    || isOreBlock(event.getState())) {
                efficiencyBuff = Math.max(
                        gatheringStage(player, MINING_STAGES),
                        master ? 5 : 0);
            }
        } else if (held.getItem() instanceof AxeItem
                && event.getState().is(BlockTags.LOGS)) {
            // fix229: 伐採段階は原木に効率強化（段階、常時）。
            efficiencyBuff = Math.max(
                    gatheringStage(player, LUMBER_STAGES),
                    master ? 5 : 0);
        }
        if (efficiencyBuff > 0
                && held.getDestroySpeed(event.getState()) > 1.0F) {
            int existing = EnchantmentHelper.getItemEnchantmentLevel(
                    Enchantments.BLOCK_EFFICIENCY, held);
            int effective = Math.max(existing, efficiencyBuff);
            if (effective > existing) {
                int bonus = effective * effective + 1
                        - (existing > 0 ? existing * existing + 1 : 0);
                event.setNewSpeed(event.getNewSpeed() + bonus);
            }
        }
    }

    /** 採取: 採掘段階／採取マスターの幸運（常時）。道具の幸運を
     *  超えた分だけ上乗せ（最大値方式）。 */
    @SubscribeEvent
    public static void onBlockBreak(BlockEvent.BreakEvent event) {
        if (!(event.getPlayer() instanceof ServerPlayer player)
                || player.isCreative()) {
            return;
        }
        int fortuneExisting = EnchantmentHelper
                .getItemEnchantmentLevel(Enchantments.BLOCK_FORTUNE,
                        player.getMainHandItem());
        // 鉱石の追加ドロップ。幸運は道具の幸運を超えた分だけ。
        if (isOreBlock(event.getState())) {
            // fix229: 採掘段階／採取マスターの幸運（常時）。
            // 道具の幸運を超えた分だけ、追加ドロップで上乗せする
            // （最大値方式。シルクタッチ・古代の残骸は対象外）。
            int fortuneSkill = Math.max(
                    gatheringStage(player, MINING_STAGES),
                    isGatheringMaster(player) ? 5 : 0);
            int fortuneExcessOre = Math.max(0,
                    fortuneSkill - fortuneExisting);
            if (fortuneExcessOre > 0
                    && player.getMainHandItem().getItem()
                            instanceof PickaxeItem
                    && EnchantmentHelper.getItemEnchantmentLevel(
                            Enchantments.SILK_TOUCH,
                            player.getMainHandItem()) <= 0
                    && !event.getState().is(Blocks.ANCIENT_DEBRIS)
                    && player.getRandom().nextFloat()
                            < Math.min(0.75F,
                                    fortuneExcessOre * 0.15F)) {
                try {
                    LootParams.Builder params = new LootParams.Builder(
                            player.serverLevel())
                            .withParameter(LootContextParams.ORIGIN,
                                    Vec3.atCenterOf(event.getPos()))
                            .withParameter(LootContextParams.TOOL,
                                    player.getMainHandItem())
                            .withParameter(
                                    LootContextParams.BLOCK_STATE,
                                    event.getState());
                    for (ItemStack drop
                            : event.getState().getDrops(params)) {
                        if (!drop.isEmpty()) {
                            Block.popResource(player.serverLevel(),
                                    event.getPos(),
                                    drop.copyWithCount(1));
                        }
                    }
                } catch (RuntimeException e) {
                    // 追加ドロップに失敗しても掘削自体は止めない。
                }
            }
        }
    }
}
