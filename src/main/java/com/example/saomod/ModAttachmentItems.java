package com.example.saomod;

import com.example.saomod.item.GunAttachmentItem;
import com.example.saomod.item.GunOptic;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.world.item.Item;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

/**
 * fix171: GGO gun attachments (five slots; the laser sight was
 * removed in fix183). Sold by the 総督府 item merchant for
 * credits; effects are applied in GunItem.
 * All numbers are placeholders.
 *
 * <p>fix376: effect text checked against GunItem (suppressor
 * range -5% etc. were missing) and each attachment now names the
 * genres it suits.
 *
 * <p>fix476: the optic slot is now the ten sights of GunOptic
 * (default every gun is iron sights; magnification comes only
 * from the fitted optic, with real per-class compatibility).
 * The old red_dot_sight / variable_scope items stay registered
 * so existing stacks do not vanish, but they are no longer sold
 * or in the creative tab (excluded from ALL): a fitted legacy
 * optic reads as its nearest new equivalent
 * (EquipmentData.legacyOptic) and comes back out as that item.
 */
public class ModAttachmentItems {
    public static final DeferredRegister<Item> ITEMS =
            DeferredRegister.create(ForgeRegistries.ITEMS, SaoMod.MOD_ID);
    public static final List<RegistryObject<Item>> ALL = new ArrayList<>();

    // 照準器 (fix476: 10種。デフォルトは全銃アイアンサイト)
    public static final RegistryObject<Item> HCOG_CLASSIC = optic(
            GunOptic.HCOG_CLASSIC, "全武器（近距離）",
            "1倍。枠が細く視界クリア、ADS中の拡散-8%");
    public static final RegistryObject<Item> HOLO_SIGHT = optic(
            GunOptic.HOLO_SIGHT, "全武器（近距離）",
            "1倍。円＋ドットで狙いやすい、ADS中の拡散-8%");
    public static final RegistryObject<Item> VARIABLE_HOLO_SIGHT = optic(
            GunOptic.VARIABLE_HOLO_SIGHT, "全武器（近〜中距離）",
            "1〜2倍可変（最小/最大のみ）、ADS中の拡散-8%");
    public static final RegistryObject<Item> HCOG_BRUISER = optic(
            GunOptic.HCOG_BRUISER, "全武器（AR・SMGの近〜中距離）",
            "2倍、ADS中の拡散-8%、息止め可");
    public static final RegistryObject<Item> DIGITAL_THREAT_SIGHT = optic(
            GunOptic.DIGITAL_THREAT_SIGHT, "SMG・SG・ピストル（近距離）",
            "1倍。ADS中だけ敵を強調表示（壁越しなし）、拡散-8%");
    public static final RegistryObject<Item> HCOG_RANGER = optic(
            GunOptic.HCOG_RANGER, "AR・LMG・マークスマン(BR)・SR・AMR",
            "3倍。円形マスク＋息止め、ADS中の拡散-8%、射程+10%");
    public static final RegistryObject<Item> VARIABLE_AOG = optic(
            GunOptic.VARIABLE_AOG, "AR・LMG・マークスマン(BR)・SR・AMR",
            "2〜4倍可変（最小/最大のみ）、拡散-8%、射程+10%");
    public static final RegistryObject<Item> SNIPER_SCOPE_6X = optic(
            GunOptic.SNIPER_SCOPE_6X, "SR・AMR（遠距離）",
            "6倍。ミルドット＋息止め、ADS中の拡散-8%、射程+10%");
    public static final RegistryObject<Item> VARIABLE_SNIPER_SCOPE = optic(
            GunOptic.VARIABLE_SNIPER_SCOPE, "SR・AMR（遠距離）",
            "4〜8倍可変（最小/最大のみ）、拡散-8%、射程+10%");
    public static final RegistryObject<Item> DIGITAL_THREAT_SNIPER_SCOPE =
            optic(GunOptic.DIGITAL_THREAT_SNIPER_SCOPE,
                    "SR・AMR（遠距離）",
                    "4〜10倍可変。ADS中だけ敵を強調表示（壁越しなし）",
                    "ADS中の拡散-8%、射程+10%");

    // fix476: 旧照準器（登録だけ残す。販売・クリエイティブには出さず、
    // 装着済みは近い新照準器として読み替える）
    public static final RegistryObject<Item> RED_DOT_SIGHT = legacy(
            "red_dot_sight", GunOptic.HCOG_CLASSIC);
    public static final RegistryObject<Item> VARIABLE_SCOPE = legacy(
            "variable_scope", GunOptic.VARIABLE_SNIPER_SCOPE);

    // 銃口
    public static final RegistryObject<Item> SUPPRESSOR = attachment(
            "suppressor", GunAttachmentItem.Slot.MUZZLE, 30,
            "HG・SMG・AR・BR・SR（静かに撃ちたい時）",
            "発射音が小さく、拡散-8%・反動-10%",
            "威力-3%、射程-5%");
    public static final RegistryObject<Item> COMPENSATOR = attachment(
            "compensator", GunAttachmentItem.Slot.MUZZLE, 24,
            "AR・BR・LMG・SG（反動の大きい銃）",
            "反動-30%",
            "拡散+5%");

    // 下部
    public static final RegistryObject<Item> VERTICAL_GRIP = attachment(
            "vertical_grip", GunAttachmentItem.Slot.UNDERBARREL, 16,
            "SMG・AR・LMG・SG（動きながら撃つ）",
            "反動-18%、移動中の拡散-15%（静止時-5%）",
            "バレットサークルの中心ずれ-25%");
    public static final RegistryObject<Item> BIPOD = attachment(
            "bipod", GunAttachmentItem.Slot.UNDERBARREL, 26,
            "SR・AMR・LMG・BR（据えて撃つ）",
            "しゃがみ・静止時の拡散-38%",
            "それ以外は拡散+8%");

    // マガジン
    public static final RegistryObject<Item> EXTENDED_MAGAZINE = attachment(
            "extended_magazine", GunAttachmentItem.Slot.MAGAZINE, 28,
            "SMG・AR・LMG・HG（弾数が欲しい）",
            "弾倉+50%",
            "リロード時間+10%");
    public static final RegistryObject<Item> QUICKDRAW_MAGAZINE = attachment(
            "quickdraw_magazine", GunAttachmentItem.Slot.MAGAZINE, 24,
            "HG・SMG・AR・SG（回転重視）",
            "リロード時間-30%");

    // ストック
    public static final RegistryObject<Item> TACTICAL_STOCK = attachment(
            "tactical_stock", GunAttachmentItem.Slot.STOCK, 26,
            "AR・BR・SR・AMR・LMG（精度重視）",
            "反動-15%、ADS中の拡散-6%",
            "バレットサークルの中心ずれ-15%");
    public static final RegistryObject<Item> LIGHTWEIGHT_STOCK = attachment(
            "lightweight_stock", GunAttachmentItem.Slot.STOCK, 18,
            "HG・SMG・AR・SG（機動力重視）",
            "リロード時間-10%",
            "移動中の拡散-6%");

    private static RegistryObject<Item> optic(
            GunOptic optic, String recommended,
            String... effectLines) {
        RegistryObject<Item> obj = ITEMS.register(optic.id(),
                () -> new GunAttachmentItem(
                        GunAttachmentItem.Slot.OPTIC, optic.price(),
                        recommended, optic, effectLines));
        ALL.add(obj);
        return obj;
    }

    /** fix476: pre-fix476 optic item, kept registered for old
     *  saves but excluded from ALL (shop / creative tab). */
    private static RegistryObject<Item> legacy(String id,
                                               GunOptic asOptic) {
        return ITEMS.register(id,
                () -> new GunAttachmentItem(
                        GunAttachmentItem.Slot.OPTIC, asOptic.price(),
                        "旧照準器（" + asOptic.label() + "として扱う）",
                        asOptic,
                        "旧仕様の照準器。" + asOptic.label()
                                + "として扱われる"));
    }

    private static RegistryObject<Item> attachment(
            String id, GunAttachmentItem.Slot slot, int price,
            String recommended, String... effectLines) {
        RegistryObject<Item> obj = ITEMS.register(id,
                () -> new GunAttachmentItem(slot, price, recommended,
                        effectLines));
        ALL.add(obj);
        return obj;
    }
}
