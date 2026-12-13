# ソードスキル概念レジストリ（fix161）

提示リスト72技＋既存専用・カテゴリ技9技を `SwordSkill` enum に定義として登録。既存割当は維持（専用実装あり＝従来経路優先）。未割当の技も、後からアイテムNBT `saomod:sword_skill` に技IDを付ける（`SwordSkill.X.assign(stack)`）だけで右長押し発動できる。数値は仮置き。


## 片手剣

| ID | 技名 | 型 | 連撃 | 専用実装 |
|---|---|---|---|---|
| `slant` | スラント | SLASH | 1 | なし（汎用実行可） |
| `horizontal` | ホリゾンタル | SLASH | 1 | なし（汎用実行可） |
| `horizontal_arc` | ホリゾンタル・アーク | MULTI | 2 | なし（汎用実行可） |
| `horizontal_square` | ホリゾンタル・スクエア | MULTI | 4 | なし（汎用実行可） |
| `vertical` | バーチカル | SLASH | 1 | なし（汎用実行可） |
| `vertical_arc` | バーチカル・アーク | MULTI | 2 | あり（現行割当） |
| `vertical_square` | バーチカル・スクエア | MULTI | 4 | あり（現行割当） |
| `rage_spike` | レイジスパイク | DASH | 1 | なし（汎用実行可） |
| `sonic_leap` | ソニックリープ | DASH | 1 | あり（現行割当） |
| `vorpal_strike` | ヴォーパル・ストライク | THRUST | 1 | あり（現行割当） |
| `snake_bite` | スネークバイト | MULTI | 2 | なし（汎用実行可） |
| `sharp_nail` | シャープネイル | MULTI | 3 | あり（現行割当） |
| `savage_fulcrum` | サベージ・フルクラム | MULTI | 3 | なし（汎用実行可） |
| `deadly_sins` | デッドリー・シンズ | MULTI | 7 | なし（汎用実行可） |
| `howling_octave` | ハウリング・オクターブ | MULTI | 8 | なし（汎用実行可） |
| `nova_ascension` | ノヴァ・アセンション | MULTI | 10 | なし（汎用実行可） |
| `lightning_fall` | ライトニング・フォール | AOE | 1 | なし（汎用実行可） |
| `serration_wave` | セレーション・ウェーブ | AOE | 1 | なし（汎用実行可） |
| `spinning_shield` | スピニング・シールド | DEFENSE | 0 | なし（汎用実行可） |
| `meteor_break` | メテオブレイク | MULTI | 7 | なし（汎用実行可） |

## 細剣

| ID | 技名 | 型 | 連撃 | 専用実装 |
|---|---|---|---|---|
| `linear` | リニアー | THRUST | 1 | あり（現行割当） |
| `streak` | ストリーク | THRUST | 1 | なし（汎用実行可） |
| `oblique` | オブリーク | THRUST | 1 | なし（汎用実行可） |
| `folium` | フォーリウム | SLASH | 1 | なし（汎用実行可） |
| `parallel_sting` | パラレル・スティング | MULTI | 2 | あり（現行割当） |
| `diagonal_sting` | ダイアゴナル・スティング | MULTI | 2 | なし（汎用実行可） |
| `triangular` | トライアンギュラー | MULTI | 3 | なし（汎用実行可） |
| `quadruple_pain` | カドラプル・ペイン | MULTI | 4 | なし（汎用実行可） |
| `neutron` | ニュートロン | MULTI | 5 | あり（現行割当） |
| `crucifixion` | クルーシフィクション | MULTI | 6 | なし（汎用実行可） |
| `star_splash` | スター・スプラッシュ | MULTI | 8 | あり（現行割当） |
| `shooting_star` | シューティングスター | DASH | 1 | なし（汎用実行可） |
| `flashing_penetrator` | フラッシング・ペネトレイター | DASH | 1 | あり（現行割当） |

## 両手剣

| ID | 技名 | 型 | 連撃 | 専用実装 |
|---|---|---|---|---|
| `avalanche` | アバランシュ | DASH | 1 | あり（現行割当） |
| `cascade` | カスケード | SLASH | 1 | あり（現行割当） |
| `cataract` | カタラクト | MULTI | 2 | あり（現行割当） |
| `cyclone` | サイクロン | AOE | 1 | あり（現行割当） |
| `backlash` | バックラッシュ | AOE | 1 | あり（現行割当） |
| `torrent` | トーレント | SLASH | 1 | あり（現行割当） |

## 短剣

| ID | 技名 | 型 | 連撃 | 専用実装 |
|---|---|---|---|---|
| `canine` | ケイナイン | THRUST | 1 | あり（現行割当） |
| `fad_edge` | ファッドエッジ | MULTI | 4 | なし（汎用実行可） |
| `rapid_bite` | ラピッドバイト | MULTI | 5 | あり（現行割当） |

## 曲刀

| ID | 技名 | 型 | 連撃 | 専用実装 |
|---|---|---|---|---|
| `reaper` | リーパー | SLASH | 1 | あり（現行割当） |
| `fell_crescent` | フェル・クレセント | DASH | 1 | あり（現行割当） |
| `treble_scythe` | トレブル・サイズ | AOE | 3 | あり（現行割当） |

## カタナ

| ID | 技名 | 型 | 連撃 | 専用実装 |
|---|---|---|---|---|
| `zekku` | 絶空 | SLASH | 1 | あり（現行割当） |
| `tsujikaze` | 辻風 | MULTI | 2 | あり（現行割当） |
| `gengetsu_katana` | 幻月 | SLASH | 1 | あり（現行割当） |
| `ukifune` | 浮舟 | SLASH | 1 | あり（現行割当） |
| `hioogi` | 緋扇 | MULTI | 3 | あり（現行割当） |
| `senkuruma` | 旋車 | AOE | 1 | あり（現行割当） |

## 体術

| ID | 技名 | 型 | 連撃 | 専用実装 |
|---|---|---|---|---|
| `senda` | 閃打 | THRUST | 1 | なし（汎用実行可） |
| `gengetsu_martial` | 弦月 | SLASH | 1 | なし（汎用実行可） |
| `suigetsu` | 水月 | SLASH | 1 | なし（汎用実行可） |
| `embracer` | エンブレイサー | THRUST | 1 | なし（汎用実行可） |
| `kuurin` | 空輪 | DISARM | 0 | なし（汎用実行可） |

## 二刀流

| ID | 技名 | 型 | 連撃 | 専用実装 |
|---|---|---|---|---|
| `double_circular` | ダブルサーキュラー | MULTI | 2 | なし（汎用実行可） |
| `starburst_stream` | スターバースト・ストリーム | MULTI | 16 | あり（現行割当） |
| `the_eclipse` | ジ・イクリプス | MULTI | 27 | なし（汎用実行可） |
| `cross_block` | クロス・ブロック | DEFENSE | 0 | なし（汎用実行可） |

## OSS

| ID | 技名 | 型 | 連撃 | 専用実装 |
|---|---|---|---|---|
| `starry_tear` | スターリィ・ティアー | MULTI | 5 | なし（汎用実行可） |
| `volcanic_blazer` | ヴォルカニック・ブレイザー | MULTI | 8 | なし（汎用実行可） |
| `mothers_rosario` | マザーズ・ロザリオ | MULTI | 11 | あり（現行割当） |

## その他

| ID | 技名 | 型 | 連撃 | 専用実装 |
|---|---|---|---|---|
| `explode_arrow` | エクスプロード・アロー | RANGED | 5 | なし（汎用実行可） |
| `double_cleave` | ダブル・クリーブ | MULTI | 2 | なし（汎用実行可） |
| `whirlwind` | ワールウィンド | AOE | 1 | あり（現行割当） |
| `swift_lunge` | スイフト・ランジ | DASH | 1 | なし（汎用実行可） |
| `acute_vault` | アキュート・ヴォールト | DASH | 1 | なし（汎用実行可） |
| `single_shoot` | シングルシュート | RANGED | 1 | あり（現行割当） |
| `threatful_roar` | スレットフル・ロアー | TAUNT | 0 | あり（盾構え中ヘイト収集、fix173） |
| `naming_impact` | ナミング・インパクト | STUN_AOE | 1 | なし（汎用実行可） |
| `naming_detonation` | ナミング・デトネーション | STUN_AOE | 1 | なし（汎用実行可） |

## カタナ

| ID | 技名 | 型 | 連撃 | 専用実装 |
|---|---|---|---|---|
| `iaido` | 居合斬り | DASH | 1 | あり（現行割当） |

## その他

| ID | 技名 | 型 | 連撃 | 専用実装 |
|---|---|---|---|---|
| `soufuzan` | 蒼風斬 | SLASH | 1 | あり（現行割当） |
| `kajigeki` | 鍛冶撃 | AOE | 1 | あり（現行割当） |
| `fatal_thrust` | フェイタル・スラスト | THRUST | 1 | あり（現行割当） |
| `helical_twice` | ヘリカル・トワイス | AOE | 2 | あり（現行割当） |
| `revove_arts` | リヴォーブ・アーツ | AOE | 4 | あり（現行割当） |
| `photon_slash` | フォトン・スラッシュ | DASH | 1 | あり（現行割当） |
| `horizontal_slash` | 水平斬り | AOE | 1 | あり（現行割当） |
| `divine_sword` | 神聖剣 | DEFENSE | 0 | あり（現行割当） |
