package com.example.saomod;

import com.example.saomod.item.GunAttachmentItem;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.world.item.Item;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

/**
 * fix171: GGO gun attachments (10 kinds, five slots; the laser
 * sight was removed in fix183). Sold by the 総督府 item merchant
 * for credits; effects are applied in GunItem.
 * All numbers are placeholders.
 *
 * <p>fix376: effect text checked against GunItem (suppressor
 * range -5% etc. were missing) and each attachment now names the
 * genres it suits. Compatibility is unchanged -- every attachment
 * fits every genre except the light blade; the genre list in the
 * tooltip is advice, not a restriction.
 */
public class ModAttachmentItems {
    public static final DeferredRegister<Item> ITEMS =
            DeferredRegister.create(ForgeRegistries.ITEMS, SaoMod.MOD_ID);
    public static final List<RegistryObject<Item>> ALL = new ArrayList<>();

    // 照準器
    public static final RegistryObject<Item> RED_DOT_SIGHT = attachment(
            "red_dot_sight", GunAttachmentItem.Slot.OPTIC, 18,
            "HG・SMG・AR・BR・SG・LMG（近〜中距離）",
            "ADSがドットサイト化、ADS中の拡散-8%",
            "SR・AMRは高倍率スコープがドットに変わる");
    public static final RegistryObject<Item> VARIABLE_SCOPE = attachment(
            "variable_scope", GunAttachmentItem.Slot.OPTIC, 42,
            "SR・AMR・BR・AR（遠距離）",
            "ADSが高倍率スコープ化（円形・倍率2段階・息止め）",
            "ADS中の拡散-8%、射程+10%");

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
