# アインクラッド 階層ボス監査＋仮置き一覧（2026-12-17）

作成: Claude Code（実装担当）／対象: ローカル `~/workspace/minecraft-mod/`（gitではない。リモートとの差分は未確認）
状態: **ローカル変更のみ・push未・Actions未・実機未確認**

## 0. 結論サマリ
- 階層ボスの決まり方（`Aincrad.summonFloorBoss`）:
  `floor==100` → `RadiusBossEntity` ／ `Aincrad.bossTypeFor(floor)` が非null → 専用ボス ／ それ以外 → `KitMobs.bossForFloor(floor)`（MobKitカタログの「階層ボス」）。
- **専用実装 10層**（1, 10, 35, 55, 74, 75, 85, 90, 95, 100）
- **KitMobs仮置き 90層**（上記以外すべて。カタログに1〜100層すべての「階層ボス」があるため）
- **未配置 0層**（コード上。ただしKitボスのgeo/テクスチャはローカルに無いものが多い → §4）
- ボス名表示は全経路が lang（`entity.saomod.<id>`）経由: 頭上HPバー `EnemyHpBar`・ターゲットHUD `TargetInfoHud` は `getDisplayName()`、出現メッセージ「《名前》が出現した」は `getType().getDescription()`。バニラBossBarは未使用（fix259で撤去済み）。
  - 変更前: Kitボス100体は **en_us/ja_jp とも日本語**。専用ボスは en_us=英語 / **ja_jp=日本語**。
  - 変更後: Kitボス100体＋専用ボス11エントリを **en_us/ja_jp とも英語** に統一（langのみ変更）。

## 1. 原作11体＋ソードゴーレム＋アビッサルホラー（変更禁止・仮置き対象外）

モデル/テクスチャ/挙動は一切触っていない。名前は「ja_jpが日本語だったもののみ、既存en_usの英語表記をそのままコピー」。

| 層 | ボス | 現状の実装 | テクスチャ/モデル | 名前（変更前 ja_jp → 変更後） |
|---|---|---|---|---|
| 1 | Illfang the Kobold Lord | 専用 `IllfangEntity`（+ルイン・コボルト・センチネル3体） | 橋本ZIP版 GeckoLib Illfang-01（fix526）✅ | イルファング・ザ・コボルト・ロード → Illfang Kobold Lord |
| 4 | Wythege the Hippocampus | **未実装**。4層はKit仮置き「Nero the Floodgate Warden」 | 橋本テクスチャ未着 | （該当entityなし） |
| 5 | Fuscus the Vacant Colossus | **専用なし**。Kitカタログ `mk_wolf_9a767f749b` が同名で配置 | MobKitのモデル。**橋本指示のテクスチャか未確認**（ローカルにgeo/PNG無し） | フスクス・ザ・ヴェイカントコロッサス → Fuscus the Vacant Colossus（名前のみ） |
| 6 | The Irrational Cube | **未実装**。6層はKit仮置き「Marc the Hundred-Chest Devourer」 | 橋本テクスチャ未着 | （該当entityなし） |
| 10 | Kagachi the Samurai Lord | 専用 `BossEntity(KAGACHI)` | 旧方式 BossRenderer rig（fix20の橋本画像ベース／fix46-47「承認済みリファレンス」）。橋本ZIP版への差し替えは未 | カガチ・ザ・サムライロード → Kagachi Samurai Lord |
| 35 | 背教者ニコラス（イベント） | 専用 `BossEntity(NICHOLAS)`。**35層の階層ボスとしても配置**＋巨大モミのイベント湧き（fix440） | 旧方式 rig（fix20/49）。ZIP版差し替え未 | 背教者ニコラス → Nicholas Renegade |
| 55 | ゼーファン（X'rphan, イベント） | 専用 `FrostWyrmEntity`。**55層の階層ボスとしても配置**＋氷竜の巣 | 橋本ZIP版 GeckoLib FrostWyrm-01（fix524）✅ | ゼーファン・ザ・ホワイトウィルム → Xrphan White Wyrm |
| 74 | The Gleam Eyes | 専用 `BossEntity(GLEAM_EYES)` | 旧方式 rig（fix20/49）。ZIP版差し替え未 | ザ・グリーム・アイズ → Gleam Eyes |
| 75 | The Skull Reaper | 専用 `SkullReaperEntity` | 橋本ZIP版 GeckoLib SkullReaper-01（fix523）✅ | ザ・スカル・リーパー → Skull Reaper |
| 91 | Dorzel the Chaos Drake | **未実装**。91層はKit仮置き「Void the Rift Beast」 | 橋本テクスチャ未着 | （該当entityなし） |
| 100 | An Incarnate of the Radius | 専用 `RadiusBossEntity`（`radius` / `an_incarnate_of_the_radius` の2 id） | 橋本ZIP版 GeckoLib Radius-08（fix520）✅ | アン・インカーネイト・オブ・ザ・ラディウス → An Incarnate of the Radius（2 id とも） |
| 85 | Sword Golem（橋本作成予定） | 専用 `BossEntity(SWORD_GOLEM)`。85層ボス＋シルヴァリー杖の味方召喚 | 旧方式 rig（fix20/49/77-83）。橋本版待ち | ソードゴーレム → Sword Golem |
| 95 | Abyssal Horror（橋本作成予定） | 専用 `BossEntity(ABYSSAL_HORROR)`。95層ボス＋水中自然湧き | 旧方式 rig（fix20）。橋本版待ち | アビッサルホラー → Abyssal Horror |

原作ボスで橋本テクスチャ待ちの **未実装は 4層 Wythege / 6層 Irrational Cube / 91層 Dorzel の3体**（＋5層 Fuscus はテクスチャ要確認）。
これらの層は当面 Kit ボスのまま仮置き。原作名を Kit ボスに付け替えることは**していない**（橋本テクスチャでない見た目に原作名を付けないため）。

## 2. 層ごとの一覧（100層）

凡例: **専用**＝専用entity / **専用(原作)**＝§1の保護対象 / **仮置き**＝KitMobsカタログボスを流用（想像ボス本実装待ち・プレビュー承認前）/ **仮置き(原作待ち)**＝原作ボスの層だがテクスチャ未着でKit流用中
仮置き元 = KitMobs entity id（テクスチャ `textures/entity/<id>.png`, geo `geo/<id>.geo.json`）

| 層 | 状態 | 表示名（英語, 今回統一後） | 旧表示名（日本語） | 仮置き元 / 実体 |
|---|---|---|---|---|
| 1 | 専用(原作) | Illfang Kobold Lord | イルファング・ザ・コボルト・ロード | IllfangEntity（Kit `mk_knight_63f14b25da` は未使用の重複） |
| 2 | 仮置き | Baran the General Taurus | バラン・ザ・ジェネラルトーラス | mk_wolf_1d61b7fb66 |
| 3 | 仮置き | Orm the Thousand-Bough Elder King | 千枝の老王オルム | mk_wolf_717582b2d7 |
| 4 | 仮置き(原作待ち: Wythege) | Nero the Floodgate Warden | 水門の番人ネロ | mk_knight_8ebdf573d7 |
| 5 | 仮置き(原作名・テクスチャ要確認) | Fuscus the Vacant Colossus | フスクス・ザ・ヴェイカントコロッサス | mk_wolf_9a767f749b |
| 6 | 仮置き(原作待ち: Irrational Cube) | Marc the Hundred-Chest Devourer | 百箱喰らいマルク | mk_wolf_9a7039a074 |
| 7 | 仮置き | Shigure the Hazy Moon Blade Demon | 朧月の剣鬼シグレ | mk_knight_8a952a41e4 |
| 8 | 仮置き | Belladonna the Poison Bloom Consort | 毒花妃ベラドンナ | mk_tree_db5f8751e5 |
| 9 | 仮置き | Gald the Mountain Breaker | 崩山のガルド | mk_wolf_ce1393730c |
| 10 | 専用(原作) | Kagachi Samurai Lord | カガチ・ザ・サムライロード | BossEntity KAGACHI（Kit `mk_dragon_1e254d283e` Agnis the Twin-Headed Dragon は未使用） |
| 11 | 仮置き | Sarga the Reed Hunter King | 葦の狩王サルガ | mk_wolf_38d1cbc91c |
| 12 | 仮置き | Kamala the Green Blade Empress | 緑刃の女帝カマラ | mk_wolf_22c55d8d83 |
| 13 | 仮置き | Miseria the Spore Mother | 胞子の母ミセリア | mk_wolf_c49fb7b655 |
| 14 | 仮置き | Dross the Bog-Bottom Giant | 沼底の巨人ドロス | mk_knight_6e64941e01 |
| 15 | 仮置き | Selene of the Mirror Lake | 鏡湖のセレーネ | mk_wolf_0ba339041e |
| 16 | 仮置き | Arachnea the Great Spider | 大蜘蛛アラクネア | mk_spider_2254f1185c |
| 17 | 仮置き | Barba the Drowned City Admiral | 溺都提督バルバ | mk_wolf_fdb1c14d07 |
| 18 | 仮置き | Rosalia the Thorn Princess | 茨姫ロザリア | mk_wolf_3e13e48844 |
| 19 | 仮置き | Grat the Black Bog Maw | 黒沼の大顎グラト | mk_wolf_17155e86f1 |
| 20 | 仮置き | Levia the Cataract Dragon King | 瀑布竜王レヴィア | mk_dragon_eaac1101e6 |
| 21 | 仮置き | Zahak the Sand Sea Scorpion | 砂海の大蠍ザハク | mk_spider_bda3af7cb4 |
| 22 | 仮置き | Kasim the Bandit King | 盗賊王カシム | mk_knight_3b6b83c83c |
| 23 | 仮置き | Halit the White Salt Titan | 白塩の巨神ハリト | mk_wolf_8bb01c5e8f |
| 24 | 仮置き | Driga the Tunneling Dragon | 穿孔竜ドリガ | mk_dragon_29007a4faa |
| 25 | 仮置き | Borg the Castle-Breaker General | 城砕きの将軍ボルグ | mk_wolf_4296be028b |
| 26 | 仮置き | Rames the Fallen Sun King | 太陽の亡王ラメス | mk_wolf_3f152fe6fb |
| 27 | 仮置き | Ifris the Mirage Sand Djinn | 幻砂の魔人イフリス | mk_knight_e8b18bee18 |
| 28 | 仮置き | Medula the Stone-Eyed | 石眼のメドゥーラ | mk_wolf_65ea5b95b9 |
| 29 | 仮置き | Sabik the Meteor Astrologer | 流星の占星官サビク | mk_wolf_ffc537200c |
| 30 | 仮置き | Rau the Eclipse Lion King | 日蝕の獅子王ラウ | mk_wolf_dacdb37acf |
| 31 | 仮置き | Matra the Mine Ant Queen | 坑道の蟻后マトラ | mk_spider_1f89f8101e |
| 32 | 仮置き | Cog the Thousand-Axle Gear King | 千軸の歯車王コグ | mk_wolf_f7c9fd52a4 |
| 33 | 仮置き | Emeria the Crystal-Crowned | 晶冠のエメリア | mk_wolf_487c864306 |
| 34 | 仮置き | Lobus the Deep River Crusher | 深河の怪腕ロブス | mk_wolf_50885b7661 |
| 35 | 専用(原作・イベント) | Nicholas Renegade | 背教者ニコラス | BossEntity NICHOLAS（Kit `mk_wolf_52f5f1e837` Vorn the Grand Blacksmith は未使用） |
| 36 | 仮置き | Regza the Primeval Tyrant | 太古の暴君レグザ | mk_wolf_c4090f324e |
| 37 | 仮置き | Bastion the Iron Prison Warden | 鉄獄長バスティオン | mk_wolf_2f0d98d5a3 |
| 38 | 仮置き | Granz the Black Smoke Engine | 黒煙機関グランツ | mk_wolf_11d78d05e5 |
| 39 | 仮置き | Onyx the Black Mirror Swordmaster | 黒鏡の剣豪オニクス | mk_wolf_b2b961d8b6 |
| 40 | 仮置き | Asterio the Labyrinth Emperor | 迷宮皇アステリオ | mk_wolf_10d46aec2d |
| 41 | 仮置き | Skoll the Blizzard Fang | 吹雪の牙スコル | mk_wolf_a971a856a7 |
| 42 | 仮置き | Helga of the Frozen Boughs | 凍枝のヘルガ | mk_wolf_9080df514c |
| 43 | 仮置き | Nord the White Whale of the Ice Lake | 氷湖の白鯨ノルド | mk_fish_2e60a2b7be |
| 44 | 仮置き | Bram the Frost Wall General | 霜壁将軍ブラム | mk_wolf_f1e065c351 |
| 45 | 仮置き | Jotun the Avalanche King | 雪崩王ヨトゥン | mk_wolf_68b2a2001b |
| 46 | 仮置き | Eira the Icicle Queen | 氷柱の女王エイラ | mk_wolf_cf0698d8fb |
| 47 | 仮置き | Hati the Polar Night Moon Wolf | 極夜の月狼ハティ | mk_wolf_bd8410b9ac |
| 48 | 仮置き | Roal the Frozen Sea Admiral | 氷海提督ロアル | mk_wolf_2efb16136a |
| 49 | 仮置き | Skadi the Silver Dragon Consort | 白銀の竜妃スカディ | mk_dragon_e195158f83 |
| 50 | 仮置き | Albion the Divine Beast of the Heavenly Peak | 天嶺の神獣アルビオン | mk_wolf_f43118131d |
| 51 | 仮置き | Kerba the Scorched Earth Hound | 焦土の猟犬ケルバ | mk_wolf_98f36f0e95 |
| 52 | 仮置き | Gamel the Lava Giant Tortoise | 熔岩巨亀ガメル | mk_wolf_bc60c70287 |
| 53 | 仮置き | Ash the Cinder Tree King | 灰燼の樹王アッシュ | mk_tree_582242ea35 |
| 54 | 仮置き | Valve the Steam Giant | 蒸気巨人バルブ | mk_knight_8cce0154ce |
| 55 | 専用(原作・イベント) | Xrphan White Wyrm | ゼーファン・ザ・ホワイトウィルム | FrostWyrmEntity（Kit `mk_wolf_5643c6fc42` Arda the Crimson Flame Castellan は未使用） |
| 56 | 仮置き | Nem the Death Knell Cremator | 弔鐘の火葬人ネム | mk_knight_04993ee985 |
| 57 | 仮置き | Nagal the Underworld Serpent | 黄泉蛇ナーガル | mk_wolf_1201806d79 |
| 58 | 仮置き | Feros the Searing Iron King | 灼鉄王フェロス | mk_wolf_3518d3ca8a |
| 59 | 仮置き | Varga the Flame Wing | 焔翼のヴァルガ | mk_bird_741c98b6c6 |
| 60 | 仮置き | Vespa the Eruption Dragon | 噴火竜ヴェスパ | mk_dragon_d6a651dbda |
| 61 | 仮置き | Coralia the Coral Princess | 珊瑚姫コラリア | mk_wolf_7e8c865f8a |
| 62 | 仮置き | Ragna the Pirate King | 海賊王ラグナ | mk_knight_80c422d592 |
| 63 | 仮置き | The Kraken of the Abyssal Sea | 海淵のクラーケン | mk_wolf_34befdeb7b |
| 64 | 仮置き | Nept the King of the Roaring Tide | 潮騒の王ネプト | mk_wolf_cc12bca94a |
| 65 | 仮置き | Tritos the Sea God's Priest | 海神官トリトス | mk_wolf_306828b7fa |
| 66 | 仮置き | Sirena the Sky-Soaring Diva | 天翔の歌姫シレナ | mk_wolf_38e02fe14a |
| 67 | 仮置き | Zephyro the Wing Blade | 翼刃のゼフィロ | mk_bird_5404cebef6 |
| 68 | 仮置き | Garda the Thunderbolt Roc | 迅雷の怪鳥ガルダ | mk_bird_016b51703a |
| 69 | 仮置き | Orsea the Twin Wings of the Heaven Gate | 天門の双翼オルセア | mk_bird_0a4a6585e4 |
| 70 | 仮置き（嵐竜雲宮の山頂アリーナに湧く） | Tempesta the Sky Storm Dragon | 天嵐竜テンペスタ | mk_dragon_241f48a172 |
| 71 | 仮置き | Mort the Bone Mound Knight | 骨塚の騎士モルト | mk_knight_101ee8e376 |
| 72 | 仮置き | Vlad the Count of Mist | 霧の伯爵ヴラド | mk_wolf_c3ad64ba4e |
| 73 | 仮置き | Liber the Bone Flute Player | 骨笛の奏者リベル | mk_knight_5fd55350d6 |
| 74 | 専用(原作) | Gleam Eyes | ザ・グリーム・アイズ | BossEntity GLEAM_EYES（Kit `mk_wolf_1c0d6c4234` は未使用の重複） |
| 75 | 専用(原作) | Skull Reaper | ザ・スカル・リーパー | SkullReaperEntity（Kit `mk_wolf_e2adadd4d3` は未使用の重複） |
| 76 | 仮置き | Hexe the Witch of the Cursed Forest | 呪森の魔女ヘクセ | mk_wolf_011cae4f78 |
| 77 | 仮置き | Dullahan the Lord of Condemnation | 断罪卿デュラハン | mk_wolf_97ff461ac0 |
| 78 | 仮置き | Mamol the Duke of Greed | 強欲公マモル | mk_wolf_c6aa72aa87 |
| 79 | 仮置き | Orcus the Necromancer King | 死術王オルクス | mk_wolf_b47642997f |
| 80 | 仮置き | Thanat the King of the Underworld Gate | 冥門の王タナト | mk_wolf_a95c9de8d5 |
| 81 | 仮置き | Arc the Holy General of the White Gate | 白門の聖将アルク | mk_wolf_e360cbcdab |
| 82 | 仮置き | Lucia the Queen of the Crown of Light | 光冠の女王ルチア | mk_wolf_666671cd21 |
| 83 | 仮置き | Bellum the Guardian of the Holy Bell | 聖鐘の守護者ベルム | mk_wolf_54f55b1725 |
| 84 | 仮置き | Orion the Star Sea Wanderer | 星海の旅人オリオン | mk_knight_44ced62924 |
| 85 | 専用(橋本作成予定) | Sword Golem | ソードゴーレム | BossEntity SWORD_GOLEM（Kit `mk_wolf_35c65547e7` Justia the Lord of the Scales は未使用） |
| 86 | 仮置き | Azar the Fallen King of Twilight | 黄昏の堕天王アザル | mk_wolf_bdbac41658 |
| 87 | 仮置き | Mirage the Master of Myriad Mirrors | 万鏡の主ミラージュ | mk_wolf_275dae00a1 |
| 88 | 仮置き | Urano the Celestial Sphere King | 天球王ウラノ | mk_wolf_dffb5d1019 |
| 89 | 仮置き | Hakuoh the Progenitor of Divine Beasts | 神獣の祖ハクオウ | mk_wolf_549064176a |
| 90 | 専用（原作保護リスト外） | Fatal Scythe | ザ・フェイタルサイズ | BossEntity FATAL_SCYTHE（Kit `mk_bird_0a2bb1a96e` Seraph the Six-Winged Arbiter は未使用） |
| 91 | 仮置き(原作待ち: Dorzel) | Void the Rift Beast | 裂界獣ヴォイド | mk_wolf_ae8dc7bd42 |
| 92 | 仮置き | Yggr the Inverted Tree King | 倒樹王ユグル | mk_tree_2094fce7c4 |
| 93 | 仮置き | Takt the Silent Conductor | 無声の指揮者タクト | mk_wolf_9a65a8a373 |
| 94 | 仮置き | Rubeus the Duke of Scarlet Crystal | 緋晶公ルベウス | mk_wolf_718befe791 |
| 95 | 専用(橋本作成予定) | Abyssal Horror | アビッサルホラー | BossEntity ABYSSAL_HORROR（Kit `mk_knight_e85f7aa1de` Chronos the Keeper of Time は未使用） |
| 96 | 仮置き | Gravia the Star Devourer | 星を呑むものグラビア | mk_wolf_9071ab157b |
| 97 | 仮置き | Lethe the Nameless King | 名無き王レーテ | mk_wolf_3410642b4d |
| 98 | 仮置き | Apollos the Doomsday Knight General | 終末騎将アポロス | mk_wolf_3e99aeeec0 |
| 99 | 仮置き | Alphaomega the Twin Pole Dragon | 双極竜アルファオメガ | mk_dragon_a429659d64 |
| 100 | 専用(原作) | An Incarnate of the Radius | アン・インカーネイト・オブ・ザ・ラディウス | RadiusBossEntity（Kit `mk_wolf_db5360c531` は未使用の重複） |

※「仮置き」の英語名は今回 Claude が日本語カタログ名から付けた**仮の英訳**。想像ボスを本実装する時（プレビュー→橋本OK後）に名前ごと差し替える前提。

## 3. 今回の変更内容（langのみ・コード変更なし）
- `src/main/resources/assets/saomod/lang/en_us.json`: Kit階層ボス100エントリ `entity.saomod.mk_*` を日本語→英語。
- `src/main/resources/assets/saomod/lang/ja_jp.json`: 同じKit階層ボス100エントリ＋専用ボス11エントリ（xrphan_white_wyrm / illfang_kobold_lord / fatal_scythe / radius / an_incarnate_of_the_radius / skull_reaper / gleam_eyes / nicholas_renegade / kagachi_samurai_lord / abyssal_horror / sword_golem）を日本語→英語（専用ボスは既存en_usの値をそのままコピー）。
- en_us の専用ボス名は既に英語なので**触っていない**。
- 変更していないもの（意図的）:
  - `KitMobs.java` の `Spec.name`（日本語のまま）: キーワードドロップ（氷→雪玉など）、`WorldTree`、テイム時のハート名（`TameSwitchManager`）が日本語名で判定しているため。また `KitMobs.java` は生成ファイル（手編集禁止の注記あり）。
  - Java/モデル/テクスチャ/ボス出現・討伐・次層解放ロジック: 一切変更なし。バイナリ新規・変更なし。
  - スポーンエッグ名（`item.saomod.*_spawn_egg`、ja_jpは日本語のまま）、ルイン・コボルト・センチネル（ボスの護衛、ボス本体ではない）、味方召喚ゴーレムのカスタム名「ソードゴーレム（味方）」（`AbilityManager`、Literal）。
  - 「《〇〇》が出現した」「ボス部屋が封鎖された！」などUI文言（日本語のまま、中のボス名だけ英語になる）。

## 4. 未確認事項・気づき（報告のみ・修正していない）
1. **Kitボスのアセットがローカルにほぼ無い**: ローカルの `geo/`・`textures/entity/` にある `mk_*` は108体分のみ（主にbee/knight系）。仮置き90層のKitボスの geo/PNG はローカルに見当たらない。リモート（GitHub）には橋本ZIPで入っている想定だが、`gh` が権限承認待ちで**未確認**。リモート側で欠けていれば該当層はボスが見えない/ミッシングテクスチャになる。
2. **5層 Fuscus**: Kitカタログに同名ボスがあるが、テクスチャが橋本指示のものかは判断できず。名前の英語化のみ実施。
3. **en_us の専用ボス英語名が原作表記と少し違う**（既に英語なので触っていない）: `Illfang Kobold Lord`（原作 Illfang the Kobold Lord）/ `Kagachi Samurai Lord`（Kagachi the Samurai Lord）/ `Nicholas Renegade`（Nicholas the Renegade）/ `Gleam Eyes`（The Gleam Eyes）/ `Skull Reaper`（The Skull Reaper）/ `Xrphan White Wyrm`（X'rphan the White Wyrm）/ `Fatal Scythe`（The Fatal Scythe）。統一するかは橋本判断待ち。
4. **35層ニコラス・55層ゼーファン**は「イベントボス」指定だが、現状は各層の**階層ボスとしても**配置されている（`bossTypeFor`）。意図的な可能性があるため変更していない。
5. **90層 Fatal Scythe** は原作保護リスト外の専用ボス。「想像で実装してよい層」扱いで差し替え対象になり得るが、今回は現状維持。
6. ボス部屋の封鎖（`isLockedBossFloor`）は専用ボス層＋100層のみ。Kit仮置き層は封鎖されない（fix398の仕様どおり、変更なし）。
7. Kit重複エントリ（1/10/35/55/74/75/85/90/95/100層のKitボス）は登録はされているが階層ボスとしては呼ばれない。
8. ローカルには JDK/コンパイル確認不要の変更のみ（Java未変更）。lang JSON は値の文字列置換のみ（`"`・`\` を含まないASCII）なので構文は保たれている。Pythonでの JSON パース検証は実行権限が無く未実施。

## 5. 次のステップ（提案）
- 4/6/91層: 橋本テクスチャ着弾後に専用実装（Wythege / Irrational Cube / Dorzel）。
- 仮置き層の想像ボス: 層ごとにプレビュー→橋本OK→本実装（名前も英語で確定）。
- 原作表記の "the" 統一（§4-3）の要否を橋本に確認。
