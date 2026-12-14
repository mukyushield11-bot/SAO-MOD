package com.example.saomod.ability;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;

/**
 * fix161: ソードスキル全概念レジストリ。
 *
 * <p>ユーザーが提示したソードスキル一覧（片手剣20・細剣13・両手剣6・
 * 短剣3・曲刀3・カタナ6・体術5・二刀流4・OSS3・その他9＝72技）を
 * すべて定義として登録する。既存の割当・専用実装はそのまま維持し
 * （{@code dedicated=true} の技は従来経路が優先される）、未割当の技も
 * ここに定義があるので、後からアイテムへ付けるだけで使える。
 *
 * <p>付け方（後日用）:
 * <ul>
 *   <li>コードから: {@code SwordSkill.NOVA_ASCENSION.assign(stack)} —
 *       アイテムNBT {@code saomod:sword_skill} に技IDを書く。
 *       右長押し溜め離しで {@link #tryAssigned} が発動する
 *       （SaopSkills.trySwordSkill の冒頭、スターバースト対だけ優先）。
 *       NBTが無いアイテムは従来のカテゴリ／階層割当のまま。</li>
 *   <li>直接実行: {@code SwordSkill.execute(player, now, skill)}。
 *       専用実装がある技でも、ここでは汎用実行（連撃数・種別に応じた
 *       汎用モーション）になる。専用演出が要る技は dedicated 経路を使う。</li>
 *   <li>検索: {@link #byId} / {@link #byName} / {@link #byCategory} /
 *       {@link #all}。一覧は SWORD_SKILLS.md。</li>
 * </ul>
 *
 * <p>数値（ダメージ・CD・射程）は仮置き。連撃間隔は fix150 の方針通り
 * 「何連撃か分かる速度」（通常8tick、細剣は速く3tick、二刀流4tick）。
 */
public enum SwordSkill {

    // ===== 片手剣 (20) =====
    SLANT("slant", "スラント", Category.ONE_HAND_SWORD, Kind.SLASH, 1, false,
            "単発斜め斬り。右上から斬り下ろし／左下から斬り上げ（抜き打ち可）",
            0, "UW: ザッカライト流《蒼風斬》"),
    HORIZONTAL("horizontal", "ホリゾンタル", Category.ONE_HAND_SWORD,
            Kind.SLASH, 1, false, "単発水平斬り（抜き打ち可）",
            0, "UW: ノルキア流《水輪斬》"),
    HORIZONTAL_ARC("horizontal_arc", "ホリゾンタル・アーク",
            Category.ONE_HAND_SWORD, Kind.MULTI, 2, false,
            "2連撃。左から斬る→右から斬る"),
    HORIZONTAL_SQUARE("horizontal_square", "ホリゾンタル・スクエア",
            Category.ONE_HAND_SWORD, Kind.MULTI, 4, false,
            "4連撃。右→左→一回転して左→右から左上へ",
            150, "UW: ノルキア流《水輪斬・氷雨》"),
    VERTICAL("vertical", "バーチカル", Category.ONE_HAND_SWORD,
            Kind.SLASH, 1, false, "単発の垂直斬り（振りかぶって振り下ろす）",
            0, "UW: ノルキア流《雷閃斬》"),
    VERTICAL_ARC("vertical_arc", "バーチカル・アーク",
            Category.ONE_HAND_SWORD, Kind.MULTI, 2, true,
            "2連撃。斬り下ろし→斬り上げ、軌跡はV字"),
    VERTICAL_SQUARE("vertical_square", "バーチカル・スクエア",
            Category.ONE_HAND_SWORD, Kind.MULTI, 4, true,
            "垂直4連撃", 150, "UW: ノルキア流《雷閃斬・繚乱》"),
    RAGE_SPIKE("rage_spike", "レイジスパイク", Category.ONE_HAND_SWORD,
            Kind.DASH, 1, false, "下段突進技。低い体勢から約10m突進して突く",
            50, ""),
    SONIC_LEAP("sonic_leap", "ソニックリープ", Category.ONE_HAND_SWORD,
            Kind.DASH, 1, true, "上段突進技。約10m突進して斬る（上方向可）"),
    VORPAL_STRIKE("vorpal_strike", "ヴォーパル・ストライク",
            Category.ONE_HAND_SWORD, Kind.THRUST, 1, true,
            "単発重攻撃。刀身の倍以上の射程の突き", 950, ""),
    SNAKE_BITE("snake_bite", "スネークバイト", Category.ONE_HAND_SWORD,
            Kind.MULTI, 2, false, "2連撃。右へ斬り即座に左へ切り返す"),
    SHARP_NAIL("sharp_nail", "シャープネイル", Category.ONE_HAND_SWORD,
            Kind.MULTI, 3, true, "3連撃。斬り上げ→薙ぎ払い→斬り下ろし"),
    SAVAGE_FULCRUM("savage_fulcrum", "サベージ・フルクラム",
            Category.ONE_HAND_SWORD, Kind.MULTI, 3, false,
            "3連撃。水平斬り→跳ね上げて切り裂く→垂直斬り下ろし"),
    DEADLY_SINS("deadly_sins", "デッドリー・シンズ",
            Category.ONE_HAND_SWORD, Kind.MULTI, 7, false, "7連撃"),
    HOWLING_OCTAVE("howling_octave", "ハウリング・オクターブ",
            Category.ONE_HAND_SWORD, Kind.MULTI, 8, false,
            "8連撃。高速5連突き→斬り下ろし→斬り上げ→全力の上段斬り"),
    NOVA_ASCENSION("nova_ascension", "ノヴァ・アセンション",
            Category.ONE_HAND_SWORD, Kind.MULTI, 10, false,
            "最上位ソードスキル。10連撃、1撃目の上段斬りが非常に速い"),
    LIGHTNING_FALL("lightning_fall", "ライトニング・フォール",
            Category.ONE_HAND_SWORD, Kind.AOE, 1, false,
            "重範囲攻撃。前方宙返りして逆手の剣を真下に突き下ろす"),
    SERRATION_WAVE("serration_wave", "セレーション・ウェーブ",
            Category.ONE_HAND_SWORD, Kind.AOE, 1, false,
            "範囲攻撃。剣を地面に打ち下ろし鋸刃の光が放射状に広がり足止め"),
    SPINNING_SHIELD("spinning_shield", "スピニング・シールド",
            Category.ONE_HAND_SWORD, Kind.DEFENSE, 0, false,
            "防御技。剣を体の前で風車のように回転させ盾にする"),
    METEOR_BREAK("meteor_break", "メテオブレイク",
            Category.ONE_HAND_SWORD, Kind.MULTI, 7, false,
            "7連撃。斬撃と体当たり（肩）の複合", 0, "体術スキルも必要"),

    // ===== 細剣 (13) =====
    LINEAR("linear", "リニアー", Category.RAPIER, Kind.THRUST, 1, true,
            "基本技。体の中心に構え捻りを入れつつまっすぐ突く"),
    STREAK("streak", "ストリーク", Category.RAPIER, Kind.THRUST, 1,
            false, "斜め上への突き技"),
    OBLIQUE("oblique", "オブリーク", Category.RAPIER, Kind.THRUST, 1,
            false, "単発下段突き。範囲は狭いが威力はリニアーより上"),
    FOLIUM("folium", "フォーリウム", Category.RAPIER, Kind.SLASH, 1,
            false, "斬撃技。弧を描いて斬り上げ頂点で反転して右下へ抜ける",
            150, ""),
    PARALLEL_STING("parallel_sting", "パラレル・スティング",
            Category.RAPIER, Kind.MULTI, 2, true, "2連突き。上下二か所を突く"),
    DIAGONAL_STING("diagonal_sting", "ダイアゴナル・スティング",
            Category.RAPIER, Kind.MULTI, 2, false, "上下2連突き"),
    TRIANGULAR("triangular", "トライアンギュラー", Category.RAPIER,
            Kind.MULTI, 3, false, "3連突き"),
    QUADRUPLE_PAIN("quadruple_pain", "カドラプル・ペイン",
            Category.RAPIER, Kind.MULTI, 4, false, "4連突き"),
    NEUTRON("neutron", "ニュートロン", Category.RAPIER, Kind.MULTI, 5,
            true, "4連突き→一回転→一突きの5連撃。技の出が速い"),
    CRUCIFIXION("crucifixion", "クルーシフィクション", Category.RAPIER,
            Kind.MULTI, 6, false, "6連突き。縦3→横3で十字を描く"),
    STAR_SPLASH("star_splash", "スター・スプラッシュ", Category.RAPIER,
            Kind.MULTI, 8, true,
            "8連撃。中段3突き→下段切り払い往復→斜め斬り上げ→上段2突き"),
    SHOOTING_STAR("shooting_star", "シューティングスター",
            Category.RAPIER, Kind.DASH, 1, false,
            "突進技。上方にも突進できる"),
    FLASHING_PENETRATOR("flashing_penetrator",
            "フラッシング・ペネトレイター", Category.RAPIER, Kind.DASH, 1,
            true, "最上位細剣技。光の尾を発し突進して攻撃（助走が必要）"),

    // ===== 両手剣 (6) =====
    AVALANCHE("avalanche", "アバランシュ", Category.GREATSWORD,
            Kind.DASH, 1, true, "上段ダッシュ技。突進して斬り下ろす",
            0, "UW: ハイ・ノルキア流《天山烈波》"),
    CASCADE("cascade", "カスケード", Category.GREATSWORD, Kind.SLASH, 1,
            true, "単発上段斬り"),
    CATARACT("cataract", "カタラクト", Category.GREATSWORD, Kind.MULTI,
            2, true, "2連撃。上段斬りを連続で繰り出す"),
    CYCLONE("cyclone", "サイクロン", Category.GREATSWORD, Kind.AOE, 1,
            true, "旋回斬り。水平に斬る／斜めに斬り上げる",
            0, "UW: セルルト流《輪渦》。夜空の剣でも使用可"),
    BACKLASH("backlash", "バックラッシュ", Category.GREATSWORD,
            Kind.AOE, 1, true, "単発技。反時計回りに回転しつつ水平斬り",
            0, "UW: バルティオ流《逆浪》"),
    TORRENT("torrent", "トーレント", Category.GREATSWORD, Kind.SLASH, 1,
            true, "ノックバック用。柄の打撃で相手を弾き飛ばす"),

    // ===== 短剣 (3) =====
    CANINE("canine", "ケイナイン", Category.DAGGER, Kind.THRUST, 1, true,
            "下段からの突き上げ技"),
    FAD_EDGE("fad_edge", "ファッドエッジ", Category.DAGGER, Kind.MULTI,
            4, false, "4連撃。短剣を右脇に引きつけ手首を返して発動"),
    RAPID_BITE("rapid_bite", "ラピッドバイト", Category.DAGGER,
            Kind.MULTI, 5, true, "短剣の中級突進技（メイトチョッパー専用実装）"),

    // ===== 曲刀 (3) =====
    REAPER("reaper", "リーパー", Category.CURVED, Kind.SLASH, 1, true,
            "片手用曲刀の基本技。剣を振りかぶって斬る"),
    FELL_CRESCENT("fell_crescent", "フェル・クレセント",
            Category.CURVED, Kind.DASH, 1, true,
            "曲刀の上位突進技。4mを0.4秒で詰めて斬撃"),
    TREBLE_SCYTHE("treble_scythe", "トレブル・サイズ", Category.CURVED,
            Kind.AOE, 3, true, "3連続範囲攻撃。回転しながら左から右へ3回斬る"),

    // ===== カタナ (6) =====
    ZEKKU("zekku", "絶空", Category.KATANA, Kind.SLASH, 1, true,
            "抜刀術。左腰に構え半身から踏み込んで放つ"),
    TSUJIKAZE("tsujikaze", "辻風", Category.KATANA, Kind.MULTI, 2, true,
            "垂直斬り→水平斬りの2連撃。鎌鼬の遠距離ダメージ"),
    GENGETSU_KATANA("gengetsu_katana", "幻月", Category.KATANA,
            Kind.SLASH, 1, true,
            "単発技。同じモーションから斬り下ろし／斬り上げがランダム発動"),
    UKIFUNE("ukifune", "浮舟", Category.KATANA, Kind.SLASH, 1, true,
            "切っ先を地面すれすれに滑らせ斬り上げ、相手を宙に浮かせ封じる"),
    HIOOGI("hioogi", "緋扇", Category.KATANA, Kind.MULTI, 3, true,
            "三段突き。上段下段の神速の二段突き→一拍溜めて中段突き"),
    SENKURUMA("senkuruma", "旋車", Category.KATANA, Kind.AOE, 1, true,
            "重範囲攻撃。跳躍して体を捻り着地と同時に周囲360度を薙ぎ払う"),

    // ===== 体術 (5) =====
    SENDA("senda", "閃打", Category.MARTIAL, Kind.THRUST, 1, false,
            "体術基本技。拳で相手を突く"),
    GENGETSU_MARTIAL("gengetsu_martial", "弦月", Category.MARTIAL,
            Kind.SLASH, 1, false, "後方宙返りしながら蹴る"),
    SUIGETSU("suigetsu", "水月", Category.MARTIAL, Kind.SLASH, 1, false,
            "単発水平蹴り。中段の回し蹴り"),
    EMBRACER("embracer", "エンブレイサー", Category.MARTIAL,
            Kind.THRUST, 1, false, "零距離技。手刀を相手に突き刺す"),
    KUURIN("kuurin", "空輪", Category.MARTIAL, Kind.DISARM, 0, false,
            "指をCの形にそろえ敵の武器を指で挟んで奪い取る", 100, ""),

    // ===== 二刀流 (4) =====
    DOUBLE_CIRCULAR("double_circular", "ダブルサーキュラー",
            Category.DUAL_WIELD, Kind.MULTI, 2, false,
            "突進→右手の剣を左下から斬り上げ→左手の剣で攻撃"),
    STARBURST_STREAM("starburst_stream", "スターバースト・ストリーム",
            Category.DUAL_WIELD, Kind.MULTI, 16, true,
            "二刀流上位剣技。16連撃（エリュシデータ＋ダークリパルサー専用実装）"),
    THE_ECLIPSE("the_eclipse", "ジ・イクリプス", Category.DUAL_WIELD,
            Kind.MULTI, 27, false, "二刀流最上位剣技。27連撃"),
    CROSS_BLOCK("cross_block", "クロス・ブロック", Category.DUAL_WIELD,
            Kind.DEFENSE, 0, false, "武器防御スキル。二本の剣を交差させ受け止める"),

    // ===== オリジナル・ソードスキル OSS (3) =====
    STARRY_TEAR("starry_tear", "スターリィ・ティアー", Category.OSS,
            Kind.MULTI, 5, false, "アスナのOSS。レイピア5連撃、星形の頂点を突く"),
    VOLCANIC_BLAZER("volcanic_blazer", "ヴォルカニック・ブレイザー",
            Category.OSS, Kind.MULTI, 8, false,
            "ユージーンのOSS。8連撃（詳細不明）"),
    MOTHERS_ROSARIO("mothers_rosario", "マザーズ・ロザリオ",
            Category.OSS, Kind.MULTI, 11, true,
            "ユウキのOSS。11連撃：高速3突き（相手の攻撃をはじく）→溜めて大突き→横ステップして6突き→飛び上がって大突き"),

    // ===== その他 (9) =====
    EXPLODE_ARROW("explode_arrow", "エクスプロード・アロー",
            Category.OTHER, Kind.RANGED, 5, false,
            "両手長弓。火矢を連続して放つ（ALO）"),
    DOUBLE_CLEAVE("double_cleave", "ダブル・クリーブ", Category.OTHER,
            Kind.MULTI, 2, false, "片手斧水平2連撃"),
    WHIRLWIND("whirlwind", "ワールウィンド", Category.OTHER, Kind.AOE, 1,
            true, "多段ヒット可能な両手斧ソードスキル。旋風のように回転"),
    SWIFT_LUNGE("swift_lunge", "スイフト・ランジ", Category.OTHER,
            Kind.DASH, 1, false, "両手槍単発直線突き。最速クラス"),
    ACUTE_VAULT("acute_vault", "アキュート・ヴォールト", Category.OTHER,
            Kind.DASH, 1, false, "クロー突進技。縦回転しつつ突進して切り裂く"),
    SINGLE_SHOOT("single_shoot", "シングルシュート", Category.OTHER,
            Kind.RANGED, 1, true, "投剣基本技（Xキー）"),
    THREATFUL_ROAR("threatful_roar", "スレットフル・ロアー",
            Category.OTHER, Kind.TAUNT, 0, true,
            "盾挑発技。盾を構えている間、周囲の敵のヘイトを自分に集める（fix173専用実装）"),
    NAMING_IMPACT("naming_impact", "ナミング・インパクト",
            Category.OTHER, Kind.STUN_AOE, 1, false,
            "トーラス族固有。ハンマーを地面に打ち下ろし周囲をスタン"),
    NAMING_DETONATION("naming_detonation", "ナミング・デトネーション",
            Category.OTHER, Kind.STUN_AOE, 1, false,
            "ナミング・インパクトの上位技。効果範囲が広い"),

    // ===== 既存の専用・カテゴリ技（提示リスト外、現行割当の維持用） =====
    IAIDO("iaido", "居合斬り", Category.KATANA, Kind.DASH, 1, true,
            "刀カテゴリ共通（ノダチはバックラッシュ優先）"),
    SOUFUZAN("soufuzan", "蒼風斬", Category.OTHER, Kind.SLASH, 1, true,
            "斧：ザッカライト流《蒼風斬》。スニークで抜き打ち斬り上げ"),
    KAJIGEKI("kajigeki", "鍛冶撃", Category.OTHER, Kind.AOE, 1, true,
            "ハンマー：2秒強く溜めて叩く重撃"),
    FATAL_THRUST("fatal_thrust", "フェイタル・スラスト", Category.OTHER,
            Kind.THRUST, 1, true, "槍：踏み込み突き＋先端の衝撃波"),
    HELICAL_TWICE("helical_twice", "ヘリカル・トワイス", Category.OTHER,
            Kind.AOE, 2, true, "槍：前進しながら回転攻撃2回"),
    REVOVE_ARTS("revove_arts", "リヴォーブ・アーツ", Category.OTHER,
            Kind.AOE, 4, true, "槍：回転前進→叩き付け"),
    PHOTON_SLASH("photon_slash", "フォトン・スラッシュ", Category.OTHER,
            Kind.DASH, 1, true, "光剣（ノサダN2）"),
    HORIZONTAL_SLASH("horizontal_slash", "水平斬り", Category.OTHER,
            Kind.AOE, 1, true, "スウィープセイバー専用"),
    DIVINE_SWORD("divine_sword", "神聖剣", Category.OTHER, Kind.DEFENSE,
            0, true, "リベレイター剣＋盾：20秒カウンター状態（盾→剣で反撃、モーション中無敵）");

    /** 武器カテゴリ（提示リストの分類）。 */
    public enum Category {
        ONE_HAND_SWORD("片手剣"), RAPIER("細剣"), GREATSWORD("両手剣"),
        DAGGER("短剣"), CURVED("曲刀"), KATANA("カタナ"),
        MARTIAL("体術"), DUAL_WIELD("二刀流"), OSS("OSS"),
        OTHER("その他");

        public final String label;

        Category(String label) {
            this.label = label;
        }
    }

    /** 汎用実行の型。専用実装がある技は従来経路が優先される。 */
    public enum Kind {
        SLASH, THRUST, MULTI, DASH, AOE, DEFENSE, TAUNT, RANGED,
        DISARM, STUN_AOE
    }

    /** アイテムNBTキー。後からアイテムに付けるための割当タグ。 */
    public static final String NBT_KEY = "saomod:sword_skill";

    public final String id;
    public final String displayName;
    public final Category category;
    public final Kind kind;
    /** 連撃数（防御・挑発・奪取は0）。 */
    public final int hits;
    /** 専用実装（現行割当）があるか。falseでも汎用実行は可能。 */
    public final boolean dedicated;
    public final String description;
    /** 必要熟練度（提示リスト記載分のみ、0=記載なし）。 */
    public final int requiredProficiency;
    /** UW名称・条件などの注記。 */
    public final String note;
    /** 仮数値: 1撃ダメージ。 */
    public final float damagePerHit;
    /** 仮数値: クールタイム（秒）。 */
    public final int cooldownSeconds;
    /** 仮数値: 射程／範囲（m）。 */
    public final double range;
    /** 連撃間隔（tick）。細剣は速く、他は数えられる速度。 */
    public final int intervalTicks;

    SwordSkill(String id, String displayName, Category category, Kind kind,
               int hits, boolean dedicated, String description) {
        this(id, displayName, category, kind, hits, dedicated, description,
                0, "");
    }

    SwordSkill(String id, String displayName, Category category, Kind kind,
               int hits, boolean dedicated, String description,
               int requiredProficiency, String note) {
        this.id = id;
        this.displayName = displayName;
        this.category = category;
        this.kind = kind;
        this.hits = hits;
        this.dedicated = dedicated;
        this.description = description;
        this.requiredProficiency = requiredProficiency;
        this.note = note;
        // fix448: 大剣技（サイクロン等、汎用実行分）は大振り・
        // 高火力。溜め1.5秒は AbilityManager 側。
        boolean greatsword = category == Category.GREATSWORD;
        this.damagePerHit = defaultDamage(kind, hits)
                * (greatsword ? 1.7F : 1.0F);
        this.cooldownSeconds = defaultCooldown(kind, hits)
                + (greatsword ? 3 : 0);
        this.range = defaultRange(kind) + (greatsword ? 2.0 : 0.0);
        this.intervalTicks = category == Category.RAPIER ? 3
                : category == Category.DUAL_WIELD ? 4
                : category == Category.DAGGER ? 6
                : greatsword ? 14 : 8;
    }

    private static float defaultDamage(Kind kind, int hits) {
        if (hits <= 0) {
            return 0.0F;
        }
        if (hits == 1) {
            return kind == Kind.THRUST ? 14.0F : 15.0F;
        }
        if (hits <= 2) {
            return 7.0F;
        }
        if (hits <= 4) {
            return 6.0F;
        }
        if (hits <= 8) {
            return 5.0F;
        }
        if (hits <= 11) {
            return 4.0F;
        }
        return 3.0F;
    }

    private static int defaultCooldown(Kind kind, int hits) {
        return switch (kind) {
            case DEFENSE -> 12;
            case TAUNT -> 10;
            case AOE, STUN_AOE -> 9;
            default -> Math.min(12, 5 + hits / 2);
        };
    }

    private static double defaultRange(Kind kind) {
        return switch (kind) {
            case THRUST -> 8.0;
            case DASH -> 7.0;
            case AOE, STUN_AOE, TAUNT -> 5.5;
            case RANGED -> 20.0;
            default -> 6.5;
        };
    }

    // ---- レジストリ検索 ----

    public static List<SwordSkill> all() {
        return List.of(values());
    }

    public static SwordSkill byId(String id) {
        if (id == null) {
            return null;
        }
        String key = id.trim().toLowerCase(Locale.ROOT);
        for (SwordSkill skill : values()) {
            if (skill.id.equals(key)) {
                return skill;
            }
        }
        return null;
    }

    public static SwordSkill byName(String name) {
        if (name == null) {
            return null;
        }
        for (SwordSkill skill : values()) {
            if (skill.displayName.equals(name.trim())) {
                return skill;
            }
        }
        return null;
    }

    public static List<SwordSkill> byCategory(Category category) {
        List<SwordSkill> out = new ArrayList<>();
        for (SwordSkill skill : values()) {
            if (skill.category == category) {
                out.add(skill);
            }
        }
        return out;
    }

    // ---- アイテムへの割当（後日用） ----

    /** この技をアイテムに付ける（NBT）。右長押しで発動するようになる。 */
    public ItemStack assign(ItemStack stack) {
        stack.getOrCreateTag().putString(NBT_KEY, id);
        return stack;
    }

    /** アイテムに付けられた技。無ければ null（＝従来割当のまま）。 */
    public static SwordSkill assigned(ItemStack stack) {
        if (stack == null || stack.isEmpty() || !stack.hasTag()) {
            return null;
        }
        CompoundTag tag = stack.getTag();
        return tag != null && tag.contains(NBT_KEY)
                ? byId(tag.getString(NBT_KEY)) : null;
    }

    public static void clearAssignment(ItemStack stack) {
        if (stack != null && stack.hasTag()) {
            stack.getTag().remove(NBT_KEY);
        }
    }

    /** 主手アイテムに付けられた技があれば汎用実行する。 */
    public static boolean tryAssigned(ServerPlayer player, int now) {
        SwordSkill skill = assigned(player.getMainHandItem());
        return skill != null && execute(player, now, skill);
    }

    // ---- 汎用実行 ----

    /**
     * 技を汎用モーションで実行する。専用実装がある技の現行割当は
     * 従来経路（SaopSkills / AbilityManager）が優先され、ここは
     * 「後からアイテムに付けた場合」の実行系。数値は仮置き。
     */
    public static boolean execute(ServerPlayer player, int now,
                                  SwordSkill skill) {
        int cooldown = skill.cooldownSeconds * 20;
        String name = "ソードスキル「" + skill.displayName + "」";
        if (skill == MOTHERS_ROSARIO) {
            // fix325: 専用演出（高速3突き→溜め大突き→横ステップ
            // 6突き→跳躍大突き）で実行する。汎用MULTIの等間隔
            // 連撃にしない。
            return AbilityManager.mothersRosarioSet(player, now, cooldown);
        }
        return switch (skill.kind) {
            case MULTI -> {
                boolean ok = AbilityManager.multiHitCombo(player, now,
                        cooldown, name, Math.max(1, skill.hits),
                        skill.damagePerHit, skill.intervalTicks);
                if (ok && skill.category == Category.DUAL_WIELD) {
                    AbilityManager.skillGlow(player,
                            6 + skill.hits * skill.intervalTicks + 8, 3);
                }
                yield ok;
            }
            case AOE, STUN_AOE -> AbilityManager.swordSkill(player, now,
                    cooldown, skill.displayName, p -> {
                        for (LivingEntity t : AbilityManager.skillTargets(p,
                                skill.range, true)) {
                            AbilityManager.damage(p, t,
                                    skill.damagePerHit
                                            * Math.max(1, skill.hits));
                            AbilityManager.knockback(t, p.position(), 0.8);
                            if (skill.kind == Kind.STUN_AOE) {
                                AbilityManager.effect(t,
                                        MobEffects.MOVEMENT_SLOWDOWN,
                                        60, 3);
                                AbilityManager.effect(t,
                                        MobEffects.WEAKNESS, 60, 1);
                            }
                            if (skill == SERRATION_WAVE) {
                                AbilityManager.effect(t,
                                        MobEffects.MOVEMENT_SLOWDOWN,
                                        80, 2);
                            }
                        }
                        AbilityManager.ring(p, p.position(), skill.range,
                                ParticleTypes.SWEEP_ATTACK);
                        AbilityManager.sound(p,
                                SoundEvents.PLAYER_ATTACK_SWEEP, 1.0F, 0.8F);
                    });
            case DEFENSE -> AbilityManager.swordSkill(player, now, cooldown,
                    skill.displayName, p -> {
                        AbilityManager.effect(p, MobEffects.DAMAGE_RESISTANCE,
                                100, 1);
                        AbilityManager.ring(p, p.position(), 1.6,
                                ParticleTypes.CRIT);
                        AbilityManager.sound(p, SoundEvents.SHIELD_BLOCK,
                                1.0F, 1.2F);
                    }, false);
            case TAUNT -> AbilityManager.swordSkill(player, now, cooldown,
                    skill.displayName, p -> {
                        for (LivingEntity t : AbilityManager.enemies(p,
                                16.0, true)) {
                            if (t instanceof Mob mob) {
                                mob.setTarget(p);
                            }
                        }
                        AbilityManager.effect(p, MobEffects.DAMAGE_RESISTANCE,
                                100, 0);
                        AbilityManager.ring(p, p.position(), 2.5,
                                ParticleTypes.ANGRY_VILLAGER);
                        AbilityManager.sound(p, SoundEvents.RAVAGER_ROAR,
                                0.8F, 1.2F);
                    }, false);
            case RANGED -> AbilityManager.swordSkill(player, now, cooldown,
                    skill.displayName, p -> {
                        AbilityManager.skillConeDamage(p, skill.range, 0.98,
                                skill.damagePerHit
                                        * Math.max(1, skill.hits),
                                skill == EXPLODE_ARROW
                                        ? ParticleTypes.FLAME
                                        : ParticleTypes.CRIT);
                        if (skill == EXPLODE_ARROW) {
                            for (LivingEntity t : AbilityManager.skillTargets(p,
                                    skill.range, true)) {
                                t.setSecondsOnFire(4);
                            }
                        }
                    }, false);
            case DISARM -> AbilityManager.swordSkill(player, now, cooldown,
                    skill.displayName, p -> {
                        for (LivingEntity t : AbilityManager.enemies(p,
                                4.0, false)) {
                            ItemStack held = t.getMainHandItem();
                            if (!held.isEmpty()) {
                                ItemEntity drop = new ItemEntity(
                                        p.serverLevel(), p.getX(),
                                        p.getY() + 0.5, p.getZ(),
                                        held.copy());
                                drop.setPickUpDelay(10);
                                p.serverLevel().addFreshEntity(drop);
                                t.setItemInHand(
                                        net.minecraft.world.InteractionHand
                                                .MAIN_HAND, ItemStack.EMPTY);
                                break;
                            }
                        }
                        AbilityManager.sound(p,
                                SoundEvents.PLAYER_ATTACK_SWEEP, 1.0F, 1.8F);
                    });
            // SLASH / THRUST / DASH: 単発（突進系は深く踏み込む）。
            default -> AbilityManager.swordSkill(player, now, cooldown,
                    skill.displayName, p -> {
                        AbilityManager.dash(p,
                                skill.kind == Kind.DASH ? 1.8 : 0.9, 0.15);
                        AbilityManager.skillConeDamage(p, skill.range,
                                skill.kind == Kind.THRUST ? 0.92 : 0.6,
                                skill.damagePerHit, ParticleTypes.CRIT);
                        AbilityManager.sound(p,
                                SoundEvents.PLAYER_ATTACK_SWEEP, 1.0F, 1.3F);
                    });
        };
    }
}
