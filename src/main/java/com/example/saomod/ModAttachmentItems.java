package com.example.saomod;

import com.example.saomod.item.GunAttachmentItem;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.world.item.Item;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

/**
 * fix171: GGO gun attachments (11 kinds, five slots). Sold by the
 * 総督府 item merchant for credits; effects are applied in GunItem.
 * All numbers are placeholders.
 */
public class ModAttachmentItems {
    public static final DeferredRegister<Item> ITEMS =
            DeferredRegister.create(ForgeRegistries.ITEMS, SaoMod.MOD_ID);
    public static final List<RegistryObject<Item>> ALL = new ArrayList<>();

    // 照準器
    public static final RegistryObject<Item> RED_DOT_SIGHT = attachment(
            "red_dot_sight", GunAttachmentItem.Slot.OPTIC, 18,
            "ドットサイト化。ADS拡散-8%（高倍率スコープの銃はドットに変わる）");
    public static final RegistryObject<Item> VARIABLE_SCOPE = attachment(
            "variable_scope", GunAttachmentItem.Slot.OPTIC, 42,
            "高倍率スコープ化（円形スコープ・倍率2段階・息止め）。射程+10%");

    // 銃口
    public static final RegistryObject<Item> SUPPRESSOR = attachment(
            "suppressor", GunAttachmentItem.Slot.MUZZLE, 30,
            "発射音が小さく、拡散-8%・反動-10%。威力-3%");
    public static final RegistryObject<Item> COMPENSATOR = attachment(
            "compensator", GunAttachmentItem.Slot.MUZZLE, 24,
            "反動-30%。拡散+5%");

    // 下部
    public static final RegistryObject<Item> VERTICAL_GRIP = attachment(
            "vertical_grip", GunAttachmentItem.Slot.UNDERBARREL, 16,
            "反動-18%。移動中の拡散とバレットサークルのずれが減る");
    public static final RegistryObject<Item> LASER_SIGHT = attachment(
            "laser_sight", GunAttachmentItem.Slot.UNDERBARREL, 22,
            "腰だめ拡散-28%（ADS時は-5%）。バレットサークルのずれも減る");
    public static final RegistryObject<Item> BIPOD = attachment(
            "bipod", GunAttachmentItem.Slot.UNDERBARREL, 26,
            "しゃがみ・静止時の拡散-38%。移動中は拡散+8%");

    // マガジン
    public static final RegistryObject<Item> EXTENDED_MAGAZINE = attachment(
            "extended_magazine", GunAttachmentItem.Slot.MAGAZINE, 28,
            "弾倉+50%。リロード+10%");
    public static final RegistryObject<Item> QUICKDRAW_MAGAZINE = attachment(
            "quickdraw_magazine", GunAttachmentItem.Slot.MAGAZINE, 24,
            "リロード-30%");

    // ストック
    public static final RegistryObject<Item> TACTICAL_STOCK = attachment(
            "tactical_stock", GunAttachmentItem.Slot.STOCK, 26,
            "反動-15%。ADS拡散-6%、バレットサークルのずれが減る");
    public static final RegistryObject<Item> LIGHTWEIGHT_STOCK = attachment(
            "lightweight_stock", GunAttachmentItem.Slot.STOCK, 18,
            "リロード-10%。移動中の拡散が少し減る");

    private static RegistryObject<Item> attachment(
            String id, GunAttachmentItem.Slot slot, int price,
            String description) {
        RegistryObject<Item> obj = ITEMS.register(id,
                () -> new GunAttachmentItem(slot, price, description));
        ALL.add(obj);
        return obj;
    }
}
