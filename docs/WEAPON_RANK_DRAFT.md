# 武器ランク表案（プレビュー・未実装）

2026-12-16 橋本確定事項＋おすすめ仮置き。実装はまだしていない。
直したい武器はこの表のランク欄を書き換えて返してくれればよい。

## 確定規則

- ランクは E < D < C < B < A < S < EX の7段階、武器ごとに付ける
- 神器14本全部 EX
- ユニーク全部 S、ただしギルティソーンだけ A（ユニーク表示はそのまま）、槍ユニーク4種（ゲイ・ボルグ／スピア・ザ・グングニル／ゲイ・ジャルグ／ゲイ・ボウ）は EX
- 素材シリーズ: E=木 / D=石 / C=鉄 / B=金 / A=ダイヤ+ネザライト

## 仮置きのおすすめ方針

- SAOシリーズ・GGO銃・光剣は最上位でも A 止まり（Sはユニーク、EXは神器＋槍ユニーク4種だけの格を守る）
- 素材レイピア5種は素材規則通り（木E/石D/鉄C/ダイヤ・ネザライトA）
- 盾もランク対象。リベレイターの盾=S、別世界の勇者の盾=A、丸盾6種は素材規則通り
- 根拠は現行コードの数値（SAO: damageBonus、表示攻撃力=1+bonus／投擲ダメージ／銃クラス・ダメージ）。同クラス銃はコード上同数値のため同ランク。数値が無い所はカテゴリ内相対。

## ランク別件数（全210種）

| ランク | 件数 | 内訳 |
|---|---|---|
| EX | 18 | 神器シリーズ 14、槍ユニーク 4 |
| S | 11 | ユニークアイテム 10、盾 1 |
| A | 48 | ユニークアイテム 1、素材シリーズ 14、素材レイピア 2、盾 1、SAOシリーズ 25、GGOシリーズ 3、光剣 2 |
| B | 40 | 素材シリーズ 7、SAOシリーズ 15、GGOシリーズ 18 |
| C | 48 | 素材シリーズ 7、素材レイピア 1、SAOシリーズ 8、GGOシリーズ 32 |
| D | 31 | 素材シリーズ 7、素材レイピア 1、SAOシリーズ 9、GGOシリーズ 14 |
| E | 14 | 素材シリーズ 6、素材レイピア 1、SAOシリーズ 7 |

確定 64種 / 仮置き 146種。

## 神器シリーズ（14種）

| 武器 | ID | ランク | 確定/仮置き | 根拠 |
|---|---|---|---|---|
| 夜空の剣 | `night_sky_sword` | EX | 確定 | 神器は全部EX |
| 青薔薇の剣 | `blue_rose_sword` | EX | 確定 | 神器は全部EX |
| 赤薔薇の剣 | `red_rose_sword` | EX | 確定 | 神器は全部EX |
| 金木犀の剣 | `fragrant_olive_sword` | EX | 確定 | 神器は全部EX |
| 時穿剣 | `time_piercing_sword` | EX | 確定 | 神器は全部EX |
| 天穿剣 | `heaven_piercing_sword` | EX | 確定 | 神器は全部EX |
| 熾焔弓 | `scorching_flame_bow` | EX | 確定 | 神器は全部EX |
| 黒百合の剣 | `black_lily_sword` | EX | 確定 | 神器は全部EX |
| 雙翼刃 | `twin_wing_blade` | EX | 確定 | 神器は全部EX |
| 霜麟鞭 | `frost_scale_whip` | EX | 確定 | 神器は全部EX |
| ラディアント・ライト | `radiant_light` | EX | 確定 | 神器は全部EX |
| アニヒレート・レイ | `annihilate_ray` | EX | 確定 | 神器は全部EX |
| ヴァーデュラス・アニマ | `verduras_anima` | EX | 確定 | 神器は全部EX |
| シルヴァリー・エタニティ | `silvary_eternity` | EX | 確定 | 神器は全部EX |

## ユニークアイテム（15種）

| 武器 | ID | ランク | 確定/仮置き | 根拠 |
|---|---|---|---|---|
| エリュシデータ | `elucidator` | S | 確定 | ユニークはS |
| ダークリパルサー | `dark_repulser` | S | 確定 | ユニークはS |
| ランベントライト | `lambent_light` | S | 確定 | ユニークはS |
| スウィープセイバー | `sweep_saber` | S | 確定 | ユニークはS |
| リベレイター | `liberator_sword` | S | 確定 | ユニークはS |
| マクアフィテル | `macuahuitl` | S | 確定 | ユニークはS |
| ヴァリアブル・シックル | `variable_sickle` | S | 確定 | ユニークはS |
| エクスキャリバー | `excalibur` | S | 確定 | ユニークはS |
| An Incarnate of the Radius | `an_incarnate_of_the_radius` | S | 確定 | ユニークはS |
| ゲイ・ボルグ | `gae_bolg` | EX | 確定 | 槍ユニークはEX（橋本確定） |
| スピア・ザ・グングニル | `spear_the_gungnir` | EX | 確定 | 槍ユニークはEX（橋本確定） |
| ゲイ・ジャルグ | `gae_jarg` | EX | 確定 | 槍ユニークはEX（橋本確定） |
| ゲイ・ボウ | `gae_bow` | EX | 確定 | 槍ユニークはEX（橋本確定） |
| デスガンのレイピア | `death_gun_rapier` | S | 確定 | ユニークはS |
| ギルティソーン | `guilty_thorn` | A | 確定 | ユニーク表示のままA(確定例外) |

## 素材シリーズ（35種）

| 武器 | ID | ランク | 確定/仮置き | 根拠 |
|---|---|---|---|---|
| ダイヤの槍 | `diamond_spear` | A | 確定 | ダイヤ素材 |
| ネザライトの槍 | `netherite_spear` | A | 確定 | ネザライト素材 |
| ダイヤの大鎌 | `diamond_scythe` | A | 確定 | ダイヤ素材 |
| ネザライトの大鎌 | `netherite_scythe` | A | 確定 | ネザライト素材 |
| ダイヤのダガー | `diamond_dagger` | A | 確定 | ダイヤ素材 |
| ネザライトのダガー | `netherite_dagger` | A | 確定 | ネザライト素材 |
| ダイヤの大剣 | `diamond_greatsword` | A | 確定 | ダイヤ素材 |
| ネザライトの大剣 | `netherite_greatsword` | A | 確定 | ネザライト素材 |
| ダイヤのブーメラン | `diamond_boomerang` | A | 確定 | ダイヤ素材 |
| ネザライトのブーメラン | `netherite_boomerang` | A | 確定 | ネザライト素材 |
| ダイヤの刀 | `diamond_katana` | A | 確定 | ダイヤ素材 |
| ネザライトの刀 | `netherite_katana` | A | 確定 | ネザライト素材 |
| 金の槍 | `golden_spear` | B | 確定 | 金素材 |
| 金の大鎌 | `golden_scythe` | B | 確定 | 金素材 |
| 金のダガー | `golden_dagger` | B | 確定 | 金素材 |
| 金の大剣 | `golden_greatsword` | B | 確定 | 金素材 |
| 金のブーメラン | `golden_boomerang` | B | 確定 | 金素材 |
| 金の刀 | `golden_katana` | B | 確定 | 金素材 |
| 鉄の槍 | `iron_spear` | C | 確定 | 鉄素材 |
| 鉄の大鎌 | `vanilla_iron_scythe` | C | 確定 | 鉄素材 |
| 鉄のダガー | `iron_dagger` | C | 確定 | 鉄素材 |
| 鉄の大剣 | `iron_greatsword` | C | 確定 | 鉄素材 |
| 鉄のブーメラン | `iron_boomerang` | C | 確定 | 鉄素材 |
| 鉄の刀 | `iron_katana` | C | 確定 | 鉄素材 |
| 石の槍 | `stone_spear` | D | 確定 | 石素材 |
| 石の大鎌 | `stone_scythe` | D | 確定 | 石素材 |
| 石のダガー | `stone_dagger` | D | 確定 | 石素材 |
| 石の大剣 | `stone_greatsword` | D | 確定 | 石素材 |
| 石のブーメラン | `stone_boomerang` | D | 確定 | 石素材 |
| 石の刀 | `stone_katana` | D | 確定 | 石素材 |
| 木の槍 | `wooden_spear` | E | 確定 | 木素材 |
| 木の大鎌 | `wooden_scythe` | E | 確定 | 木素材 |
| 木のダガー | `wooden_dagger` | E | 確定 | 木素材 |
| 木の大剣 | `wooden_greatsword` | E | 確定 | 木素材 |
| 木の刀 | `wooden_katana` | E | 確定 | 木素材 |

## 素材シリーズ・丸盾（6種）

| 武器 | ID | ランク | 確定/仮置き | 根拠 |
|---|---|---|---|---|
| ダイヤの丸盾 | `diamond_round_shield` | A | 仮置き | ダイヤ素材・素材規則通り(盾を対象にする前提) |
| ネザライトの丸盾 | `netherite_round_shield` | A | 仮置き | ネザライト素材・素材規則通り(盾を対象にする前提) |
| 金の丸盾 | `golden_round_shield` | B | 仮置き | 金素材・素材規則通り(盾を対象にする前提) |
| 鉄の丸盾 | `iron_round_shield` | C | 仮置き | 鉄素材・素材規則通り(盾を対象にする前提) |
| 石の丸盾 | `stone_round_shield` | D | 仮置き | 石素材・素材規則通り(盾を対象にする前提) |
| 木の丸盾 | `wooden_round_shield` | E | 仮置き | 木素材・素材規則通り(盾を対象にする前提) |

## 素材レイピア（5種）

| 武器 | ID | ランク | 確定/仮置き | 根拠 |
|---|---|---|---|---|
| ダイヤのレイピア | `diamond_rapier` | A | 仮置き | ダイヤ素材・素材規則通り |
| ネザライトのレイピア | `netherite_rapier` | A | 仮置き | ネザライト素材・素材規則通り |
| 鉄のレイピア | `vanilla_iron_rapier` | C | 仮置き | 鉄素材・素材規則通り |
| 石のレイピア | `stone_rapier` | D | 仮置き | 石素材・素材規則通り |
| 木のレイピア | `wooden_rapier` | E | 仮置き | 木素材・素材規則通り |

## 盾（2種）

| 武器 | ID | ランク | 確定/仮置き | 根拠 |
|---|---|---|---|---|
| リベレイターの盾 | `liberator_shield` | S | 仮置き | リベレイターの対・耐久1024 |
| 別世界の勇者の盾 | `otherworld_hero_shield` | A | 仮置き | 耐久1561(仮) |

## SAOシリーズ・片手直剣（9種）

| 武器 | ID | ランク | 確定/仮置き | 根拠 |
|---|---|---|---|---|
| クイーンズ・ナイトソード | `queens_knightsword` | A | 仮置き | bonus8・非ユニーク最上位 |
| エルブン・スタウト・ソード | `elven_stout_sword` | B | 仮置き | bonus7 |
| ソード・オブ・イヴェンタイド | `sword_of_eventide` | B | 仮置き | bonus7 |
| ソード・オブ・ウォルプータ | `sword_of_volupta` | B | 仮置き | bonus7 |
| スチールブレイド | `steel_blade` | C | 仮置き | bonus6 |
| アニールブレード | `anneal_blade` | C | 仮置き | bonus6 |
| ブロンズソード | `bronze_sword` | D | 仮置き | bonus5 |
| スモールソード | `small_sword` | E | 仮置き | bonus5・初期剣 |
| ショートソード | `short_sword` | E | 仮置き | bonus5・初期剣 |

## SAOシリーズ・大剣（3種）

| 武器 | ID | ランク | 確定/仮置き | 根拠 |
|---|---|---|---|---|
| スタウトブランド | `stout_brand` | A | 仮置き | bonus9 |
| 斬馬刀 | `zanbatou` | A | 仮置き | bonus9 |
| グレートソード | `greatsword` | A | 仮置き | bonus10 |

## SAOシリーズ・レイピア（8種）

| 武器 | ID | ランク | 確定/仮置き | 根拠 |
|---|---|---|---|---|
| シバルリック・レイピア | `chivalric_rapier` | A | 仮置き | bonus7・カテゴリ最上位 |
| ウィントリー・ストローク | `wintry_stroke` | A | 仮置き | bonus7・カテゴリ最上位 |
| ウインドフルーレ | `wind_fleuret` | B | 仮置き | bonus6 |
| タラン村のレイピア | `taran_village_rapier` | B | 仮置き | bonus6 |
| スチール・レイピア | `steel_rapier` | C | 仮置き | bonus5 |
| ガーズレイピア | `guards_rapier` | C | 仮置き | bonus5 |
| アイアン・レイピア | `iron_rapier` | D | 仮置き | bonus4 |
| プレーン・レイピア | `plain_rapier` | E | 仮置き | bonus4・最下位 |

## SAOシリーズ・短剣・ナイフ（8種）

| 武器 | ID | ランク | 確定/仮置き | 根拠 |
|---|---|---|---|---|
| メイトチョッパー | `mate_chopper` | A | 仮置き | 攻撃3→10育成・専用スキル |
| キッチンナイフ | `kitchen_knife` | C | 仮置き | bonus6 |
| インサイシヴ・キッチンナイフ | `incisive_kitchen_knife` | C | 仮置き | bonus6 |
| ナム・ダガー | `nam_dagger` | D | 仮置き | bonus5 |
| ディルク・オブ・アゴニー | `dirk_of_agony` | D | 仮置き | bonus5 |
| イーボン・ダガー | `ebon_dagger` | D | 仮置き | bonus5 |
| ソードブレイカー | `sword_breaker` | D | 仮置き | bonus5 |
| テーブルナイフ | `table_knife` | E | 仮置き | bonus5・食卓用 |

## SAOシリーズ・曲刀（5種）

| 武器 | ID | ランク | 確定/仮置き | 根拠 |
|---|---|---|---|---|
| シミター | `scimitar` | B | 仮置き | bonus7 |
| サーベル・オブ・サンタラム・ナイツ | `saber_of_santaram_knights` | B | 仮置き | bonus7 |
| カトラス | `cutlass` | B | 仮置き | bonus7 |
| タルワール | `talwar` | B | 仮置き | bonus7 |
| ペール・エッジ | `pale_edge` | B | 仮置き | bonus7 |

## SAOシリーズ・刀（9種）

| 武器 | ID | ランク | 確定/仮置き | 根拠 |
|---|---|---|---|---|
| ノダチ | `nodachi` | A | 仮置き | bonus8 |
| 童子切安綱 | `dojigiri_yasutsuna` | A | 仮置き | bonus8・天下五剣 |
| 鬼丸国綱 | `onimaru_kunitsuna` | A | 仮置き | bonus8・天下五剣 |
| 三日月宗近 | `mikazuki_munechika` | A | 仮置き | bonus8・天下五剣 |
| 大典太光世 | `odenta_mitsuyo` | A | 仮置き | bonus8・天下五剣 |
| 数珠丸恒次 | `juzumaru_tsunetsugu` | A | 仮置き | bonus8・天下五剣 |
| 村正 | `muramasa` | A | 仮置き | bonus8・銘刀 |
| 正宗 | `masamune` | A | 仮置き | bonus8・銘刀 |
| カタナ | `katana` | B | 仮置き | bonus7・無銘(鉄×2+棒) |

## SAOシリーズ・斧・槍（5種）

| 武器 | ID | ランク | 確定/仮置き | 根拠 |
|---|---|---|---|---|
| ハーシュ・ハチェット | `harsh_hatchet` | A | 仮置き | bonus9 |
| クロススピア | `cross_spear` | A | 仮置き | bonus8 |
| 十文字槍 | `jumonji_yari` | A | 仮置き | bonus8 |
| スマートランス | `smart_lance` | B | 仮置き | bonus7 |
| ガードランス | `guard_lance` | B | 仮置き | bonus7 |

## SAOシリーズ・ハンマー（5種）

| 武器 | ID | ランク | 確定/仮置き | 根拠 |
|---|---|---|---|---|
| 雷槌ミョルニル | `mjolnir` | A | 仮置き | 攻撃14・落雷 |
| アイアン・ハンマー | `iron_hammer` | D | 仮置き | 攻撃3・鍛冶道具 |
| ソリンゲン・ハンマー | `solingen_hammer` | D | 仮置き | 攻撃3・鍛冶道具 |
| スミスハンマー | `smith_hammer` | E | 仮置き | 攻撃2・鍛冶道具 |
| ブロンズ・ハンマー | `bronze_hammer` | E | 仮置き | 攻撃2・鍛冶道具 |

## SAOシリーズ・大鎌（1種）

| 武器 | ID | ランク | 確定/仮置き | 根拠 |
|---|---|---|---|---|
| アイアン・サイズ | `iron_scythe` | A | 仮置き | bonus10 |

## SAOシリーズ・投擲（11種）

| 武器 | ID | ランク | 確定/仮置き | 根拠 |
|---|---|---|---|---|
| 漆黒のスローイングダガー | `jet_black_throwing_dagger` | A | 仮置き | 投擲9・盲目 |
| チャクラム | `chakram` | A | 仮置き | 投擲12・戻り貫通4 |
| シルバーエクリプス・ブーメラン | `silver_eclipse_boomerang` | A | 仮置き | 投擲10・特殊ブーメラン |
| クリムゾンファング・ブーメラン | `crimson_fang_boomerang` | A | 仮置き | 投擲12・特殊ブーメラン |
| アズールタロン・ブーメラン | `azure_talon_boomerang` | A | 仮置き | 投擲10・特殊ブーメラン |
| スパイン・オブ・シュマルゴア | `spine_of_shumarugoa` | B | 仮置き | 投擲7・毒 |
| ブーメラン | `boomerang` | B | 仮置き | 投擲9・戻り貫通1 |
| 投擲用ピック | `throwing_pick` | C | 仮置き | 投擲5 |
| スローイングダガー | `throwing_dagger` | C | 仮置き | 投擲6 |
| 一番安い投げナイフ | `cheapest_throwing_knife` | D | 仮置き | 投擲4 |
| 石ころ | `pebble` | E | 仮置き | 投擲2 |

## GGOシリーズ・AR（22種）

| 武器 | ID | ランク | 確定/仮置き | 根拠 |
|---|---|---|---|---|
| HK416C | `hk416c` | C | 仮置き | AR・ダメージ4.5 |
| HK416D | `hk416d` | C | 仮置き | AR・ダメージ4.5 |
| G36K | `g36k` | C | 仮置き | AR・ダメージ4.5 |
| SCAR-L | `scar_l` | C | 仮置き | AR・ダメージ4.5 |
| XM8 | `xm8` | C | 仮置き | AR・ダメージ4.5 |
| HK53 | `hk53` | C | 仮置き | AR・ダメージ4.5 |
| K1 | `k1` | C | 仮置き | AR・ダメージ4.5 |
| AKS-74u | `aks74u` | C | 仮置き | AR・ダメージ4.5 |
| AK-47 | `ak47` | C | 仮置き | AR・ダメージ4.5 |
| Steyr AUG | `steyr_aug` | C | 仮置き | AR・ダメージ4.5 |
| SAR21 | `sar21` | C | 仮置き | AR・ダメージ4.5 |
| XM177E2 | `xm177e2` | C | 仮置き | AR・ダメージ4.5 |
| AKS-74 | `aks74` | C | 仮置き | AR・ダメージ4.5 |
| SIG SG550 | `sig_sg550` | C | 仮置き | AR・ダメージ4.5 |
| M16A2 | `m16a2` | C | 仮置き | AR・ダメージ4.5 |
| FA-MAS（ファマス） | `famas` | C | 仮置き | AR・ダメージ4.5 |
| Galil（ガリル） | `galil` | C | 仮置き | AR・ダメージ4.5 |
| KTR-09 | `ktr09` | C | 仮置き | AR・ダメージ4.5 |
| M4A1 | `m4a1` | C | 仮置き | AR・ダメージ4.5 |
| STM-556 | `stm556` | C | 仮置き | AR・ダメージ4.5 |
| 89式小銃 | `type89_rifle` | C | 仮置き | AR・ダメージ4.5 |
| AC-556F | `ac_556f` | C | 仮置き | AR・ダメージ4.5 |

## GGOシリーズ・LMG（10種）

| 武器 | ID | ランク | 確定/仮置き | 根拠 |
|---|---|---|---|---|
| Negev（ネゲヴ） | `negev` | C | 仮置き | LMG・ダメージ4 |
| M60E3 | `m60e3` | C | 仮置き | LMG・ダメージ4 |
| Minimi（ミニミ） | `minimi` | C | 仮置き | LMG・ダメージ4 |
| FN MAG | `fn_mag` | C | 仮置き | LMG・ダメージ4 |
| M240B | `m240b` | C | 仮置き | LMG・ダメージ4 |
| HK21 | `hk21` | C | 仮置き | LMG・ダメージ4 |
| L86A2 | `l86a2` | C | 仮置き | LMG・ダメージ4 |
| GR-9 | `gr9` | C | 仮置き | LMG・ダメージ4 |
| MG3 | `mg3` | C | 仮置き | LMG・ダメージ4 |
| PKM | `pkm` | C | 仮置き | LMG・ダメージ4 |

## GGOシリーズ・拳銃（7種）

| 武器 | ID | ランク | 確定/仮置き | 根拠 |
|---|---|---|---|---|
| Strizh（ストリージ） | `strizh` | D | 仮置き | 拳銃・ダメージ4 |
| Colt Double Eagle | `colt_double_eagle` | D | 仮置き | 拳銃・ダメージ4 |
| Glock 21 | `glock21` | D | 仮置き | 拳銃・ダメージ4 |
| FN Five-seveN（ファイブセブン） | `five_seven` | D | 仮置き | 拳銃・ダメージ4 |
| M&Pピストル | `mp_pistol` | D | 仮置き | 拳銃・ダメージ4 |
| HK45 | `hk45` | D | 仮置き | 拳銃・ダメージ4 |
| XDM | `xdm` | D | 仮置き | 拳銃・ダメージ4 |

## GGOシリーズ・狙撃銃（7種）

| 武器 | ID | ランク | 確定/仮置き | 根拠 |
|---|---|---|---|---|
| MSG90 | `msg90` | B | 仮置き | 狙撃銃・ダメージ16 |
| Savage 110BA | `savage_110ba` | B | 仮置き | 狙撃銃・ダメージ16 |
| M24 | `m24` | B | 仮置き | 狙撃銃・ダメージ16 |
| Lee-Enfield No.4 Mk.1 | `lee_enfield_no4_mk1t` | B | 仮置き | 狙撃銃・ダメージ16 |
| M40A3 | `m40a3` | B | 仮置き | 狙撃銃・ダメージ16 |
| R93タクティカル2 | `r93_tactical2` | B | 仮置き | 狙撃銃・ダメージ16 |
| VSS | `vss` | B | 仮置き | 狙撃銃・ダメージ16 |

## GGOシリーズ・SMG（8種）

| 武器 | ID | ランク | 確定/仮置き | 根拠 |
|---|---|---|---|---|
| P90〈レン仕様〉 | `p90_llenn` | B | 仮置き | SMG・ダメージ3・レン仕様で一段上 |
| MP7A1 | `mp7a1` | D | 仮置き | SMG・ダメージ3 |
| Vz61 Skorpion（スコーピオン） | `vz61_skorpion` | D | 仮置き | SMG・ダメージ3 |
| Type 100 SMG（百式機関短銃） | `type100_smg` | D | 仮置き | SMG・ダメージ3 |
| AR-57 | `ar57` | D | 仮置き | SMG・ダメージ3 |
| MP5 | `mp5` | D | 仮置き | SMG・ダメージ3 |
| PP-19 Bison（ビゾン） | `pp19_bison` | D | 仮置き | SMG・ダメージ3 |
| P90 | `p90` | D | 仮置き | SMG・ダメージ3 |

## GGOシリーズ・バトルライフル（5種）

| 武器 | ID | ランク | 確定/仮置き | 根拠 |
|---|---|---|---|---|
| SKS Carbine | `sks_carbine` | B | 仮置き | バトルライフル・ダメージ7 |
| FN FAL | `fn_fal` | B | 仮置き | バトルライフル・ダメージ7 |
| G3A3ZF | `g3a3zf` | B | 仮置き | バトルライフル・ダメージ7 |
| M14 EBR | `m14_ebr` | B | 仮置き | バトルライフル・ダメージ7 |
| SCAR-H | `scar_h` | B | 仮置き | バトルライフル・ダメージ7 |

## GGOシリーズ・ショットガン（4種）

| 武器 | ID | ランク | 確定/仮置き | 根拠 |
|---|---|---|---|---|
| UTS-15 | `uts15` | B | 仮置き | ショットガン・1×6ペレット |
| KSG | `ksg` | B | 仮置き | ショットガン・1×6ペレット |
| イサカM37 | `ithaca_m37` | B | 仮置き | ショットガン・1×6ペレット |
| M870ブリーチャー | `m870_breacher` | B | 仮置き | ショットガン・1×6ペレット |

## GGOシリーズ・対物ライフル（3種）

| 武器 | ID | ランク | 確定/仮置き | 根拠 |
|---|---|---|---|---|
| M107A1 | `m107a1` | A | 仮置き | 対物ライフル・ダメージ26 |
| PTRD1941 | `ptrd1941` | A | 仮置き | 対物ライフル・ダメージ26 |
| Ultima Ratio Hécate II | `hecate_ii` | A | 仮置き | 対物ライフル・ダメージ26 |

## 光剣（2種）

| 武器 | ID | ランク | 確定/仮置き | 根拠 |
|---|---|---|---|---|
| ムラマサF9〈ピンク光刃〉 | `muramasa_f9_pink` | A | 仮置き | 光剣・ダメージ12 |
| ノサダN2 | `nosada_n2` | A | 仮置き | 光剣・ダメージ12 |

## GGOシリーズ・グレネードランチャー（1種）

| 武器 | ID | ランク | 確定/仮置き | 根拠 |
|---|---|---|---|---|
| MGL-140 | `mgl_140` | B | 仮置き | グレネードランチャー・ダメージ12 |

## ランク対象外（案）

| 武器 | ID | 理由 |
|---|---|---|
| フラグ・オブ・バラー | `flag_of_valor` | 設置型オブジェクト・武器ではない |
| オブジェクト・イレイザー・ツール | `object_eraser_tool` | クリエイティブ専用管理ツール |

弾薬・素材・防具・アタッチメントはこの表の対象外。

## 未確定の選択肢（おすすめ付き）

1. SAO/GGOはA止まりでいいか（おすすめ: A止まり。S=ユニーク・EX=神器の格が崩れない）
2. ランクは表示＋相場のみか、性能補正も付けるか（おすすめ: 表示＋相場のみ。性能は武器数値と+値強化で既に付いている）
3. 防具にもランクを付けるか（おすすめ: 付けるなら素材規則を流用。今回は武器だけ先に確定）
