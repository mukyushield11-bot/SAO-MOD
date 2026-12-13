package com.example.saomod.race;

/**
 * fix158: ALO fairy races. The nine selectable races; ALF is kept as
 * the reserved rebirth target （グランドクエスト攻略後の転生先） and is
 * not selectable yet. Appearance change is wings only, in the race
 * colour (client/FairyWingLayer).
 */
public enum FairyRace {
    SYLPH("sylph", "シルフ", "風妖精族", 0x7CFF6B, 300,
            "飛行速度と聴力、風魔法",
            "飛行が長く速い。G: 風の突進＋周囲ノックバック"),
    SALAMANDER("salamander", "サラマンダー", "火妖精族", 0xFF5A2A, 200,
            "武器と攻撃、火魔法",
            "火耐性・攻撃力上昇。G: 炎の爆発（周囲を炎上）"),
    SPRIGGAN("spriggan", "スプリガン", "影妖精族", 0x8A5CFF, 200,
            "トレジャーハントと幻惑、幻影魔法",
            "幸運。G: 幻影（透明化＋速度）"),
    CAIT_SITH("cait_sith", "ケットシー", "猫妖精族", 0xFFC93C, 220,
            "俊敏・テイミング・視力",
            "速度・跳躍。G: 近くの動物をテイム＋周囲発光（視力）"),
    UNDINE("undine", "ウンディーネ", "水妖精族", 0x3CC8FF, 200,
            "回復魔法と水中活動、水魔法",
            "水中呼吸・水中再生。G: 自分と味方を回復"),
    GNOME("gnome", "ノーム", "土妖精族", 0xC88A3C, 160,
            "耐久力と採掘、土魔法",
            "耐性・採掘速度・ノックバック耐性。G: 大地の衝撃"),
    LEPRECHAUN("leprechaun", "レプラコーン", "工匠妖精族", 0xFF8AC8, 200,
            "武器生産と細工",
            "経験値ボーナス。G: 手持ちアイテムを修理"),
    IMP("imp", "インプ", "闇妖精族", 0x5C6CFF, 260,
            "暗視・暗中飛行",
            "暗視、夜は飛行が長い。G: 闇の突進＋周囲盲目"),
    PUCA("puca", "プーカ", "音楽妖精族", 0xFF6CE0, 200,
            "歌唱・楽器演奏",
            "幸運。G: 歌で味方全員にバフ"),
    /** Reserved: rebirth target after the Grand Quest. Not selectable. */
    ALF("alf", "アルフ", "光妖精族", 0xFFF2B0, 1200,
            "伝説の高位妖精（転生先として保留）",
            "まだ選択できない");

    public final String id;
    public final String displayName;
    public final String title;
    /** Wing colour (RGB). */
    public final int colour;
    /** Flight gauge capacity in ticks (20 = 1 s). */
    public final int flightTicks;
    public final String trait;
    public final String ability;

    FairyRace(String id, String displayName, String title, int colour,
              int flightTicks, String trait, String ability) {
        this.id = id;
        this.displayName = displayName;
        this.title = title;
        this.colour = colour;
        this.flightTicks = flightTicks;
        this.trait = trait;
        this.ability = ability;
    }

    public boolean selectable() {
        return this != ALF;
    }

    public static FairyRace byId(String id) {
        if (id == null) {
            return null;
        }
        for (FairyRace race : values()) {
            if (race.id.equals(id) || race.displayName.equals(id)) {
                return race;
            }
        }
        return null;
    }
}
