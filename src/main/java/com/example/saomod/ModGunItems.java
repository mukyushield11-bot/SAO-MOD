package com.example.saomod;

import com.example.saomod.item.GunItem;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import net.minecraft.world.item.Item;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

/** GGO guns (sheet 40 + individual 21 + drawn 8, minus existing hecate_ii) and ammo. Generated data table.
 * fix253 balance: guns weakened (damage down ~35-40%, auto fire slower);
 * swords strengthened instead (ModItems / ModSaopItems / AbilityManager).
 * fix494 full-auto: SMG/LMG interval 4->3, AR 5->4, BR 9->5 ticks
 * (hold left click = continuous fire; damage/magazine unchanged). */
public class ModGunItems {
    public static final DeferredRegister<Item> ITEMS =
            DeferredRegister.create(ForgeRegistries.ITEMS, SaoMod.MOD_ID);
    public static final List<RegistryObject<Item>> ALL_GUNS = new ArrayList<>();
    public static final List<RegistryObject<Item>> ALL_AMMO = new ArrayList<>();

    public static final RegistryObject<Item> AMMO_556 = ammo("ammo_556");
    public static final RegistryObject<Item> AMMO_762_NATO = ammo("ammo_762_nato");
    public static final RegistryObject<Item> AMMO_762X39 = ammo("ammo_762x39");
    public static final RegistryObject<Item> AMMO_545 = ammo("ammo_545");
    public static final RegistryObject<Item> AMMO_9MM = ammo("ammo_9mm");
    public static final RegistryObject<Item> AMMO_45ACP = ammo("ammo_45acp");
    public static final RegistryObject<Item> AMMO_57 = ammo("ammo_57");
    public static final RegistryObject<Item> AMMO_46 = ammo("ammo_46");
    public static final RegistryObject<Item> AMMO_12GAUGE = ammo("ammo_12gauge");
    public static final RegistryObject<Item> AMMO_50BMG = ammo("ammo_50bmg");
    public static final RegistryObject<Item> AMMO_338 = ammo("ammo_338");
    public static final RegistryObject<Item> AMMO_RARE = ammo("ammo_rare");
    public static final RegistryObject<Item> AMMO_40MM = ammo("ammo_40mm");
    public static final RegistryObject<Item> ENERGY_CELL = ammo("energy_cell");

    public static final RegistryObject<Item> HK416C = gun("hk416c", GunItem.GunClass.ASSAULT_RIFLE, 4.5F, 4, 3.0F, 1, 64.0, "ammo_556");
    public static final RegistryObject<Item> HK416D = gun("hk416d", GunItem.GunClass.ASSAULT_RIFLE, 4.5F, 4, 3.0F, 1, 64.0, "ammo_556");
    public static final RegistryObject<Item> NEGEV = gun("negev", GunItem.GunClass.LMG, 4.0F, 3, 5.0F, 1, 64.0, "ammo_556");
    public static final RegistryObject<Item> STRIZH = gun("strizh", GunItem.GunClass.HANDGUN, 4.0F, 7, 2.5F, 1, 48.0, "ammo_9mm");
    public static final RegistryObject<Item> M60E3 = gun("m60e3", GunItem.GunClass.LMG, 4.0F, 3, 5.0F, 1, 64.0, "ammo_762_nato");
    public static final RegistryObject<Item> MINIMI = gun("minimi", GunItem.GunClass.LMG, 4.0F, 3, 5.0F, 1, 64.0, "ammo_556");
    public static final RegistryObject<Item> FN_MAG = gun("fn_mag", GunItem.GunClass.LMG, 4.0F, 3, 5.0F, 1, 64.0, "ammo_762_nato");
    public static final RegistryObject<Item> M240B = gun("m240b", GunItem.GunClass.LMG, 4.0F, 3, 5.0F, 1, 64.0, "ammo_762_nato");
    public static final RegistryObject<Item> G36K = gun("g36k", GunItem.GunClass.ASSAULT_RIFLE, 4.5F, 4, 3.0F, 1, 64.0, "ammo_556");
    public static final RegistryObject<Item> SCAR_L = gun("scar_l", GunItem.GunClass.ASSAULT_RIFLE, 4.5F, 4, 3.0F, 1, 64.0, "ammo_556");
    public static final RegistryObject<Item> HK21 = gun("hk21", GunItem.GunClass.LMG, 4.0F, 3, 5.0F, 1, 64.0, "ammo_762_nato");
    public static final RegistryObject<Item> MSG90 = gun("msg90", GunItem.ActionType.SEMI_AUTO, GunItem.GunClass.SNIPER, 16.0F, 30, 0.4F, 1, 128.0, "ammo_762_nato");
    public static final RegistryObject<Item> XM8 = gun("xm8", GunItem.GunClass.ASSAULT_RIFLE, 4.5F, 4, 3.0F, 1, 64.0, "ammo_556");
    public static final RegistryObject<Item> MP7A1 = gun("mp7a1", GunItem.GunClass.SMG, 3.0F, 3, 4.0F, 1, 40.0, "ammo_46");
    public static final RegistryObject<Item> HK53 = gun("hk53", GunItem.GunClass.ASSAULT_RIFLE, 4.5F, 4, 3.0F, 1, 64.0, "ammo_556");
    public static final RegistryObject<Item> K1 = gun("k1", GunItem.GunClass.ASSAULT_RIFLE, 4.5F, 4, 3.0F, 1, 64.0, "ammo_556");
    public static final RegistryObject<Item> AKS74U = gun("aks74u", GunItem.GunClass.ASSAULT_RIFLE, 4.5F, 4, 3.0F, 1, 64.0, "ammo_545");
    public static final RegistryObject<Item> AK47 = gun("ak47", GunItem.GunClass.ASSAULT_RIFLE, 4.5F, 4, 3.0F, 1, 64.0, "ammo_762x39");
    public static final RegistryObject<Item> VZ61_SKORPION = gun("vz61_skorpion", GunItem.GunClass.SMG, 3.0F, 3, 4.0F, 1, 40.0, "ammo_9mm");
    public static final RegistryObject<Item> L86A2 = gun("l86a2", GunItem.GunClass.LMG, 4.0F, 3, 5.0F, 1, 64.0, "ammo_556");
    public static final RegistryObject<Item> COLT_DOUBLE_EAGLE = gun("colt_double_eagle", GunItem.GunClass.HANDGUN, 4.0F, 7, 2.5F, 1, 48.0, "ammo_45acp");
    public static final RegistryObject<Item> SKS_CARBINE = gun("sks_carbine", GunItem.GunClass.BATTLE_RIFLE, 7.0F, 5, 2.0F, 1, 80.0, "ammo_762x39");
    public static final RegistryObject<Item> UTS15 = gun("uts15", GunItem.GunClass.SHOTGUN, 1.0F, 18, 6.0F, 6, 24.0, "ammo_12gauge");
    public static final RegistryObject<Item> SAVAGE_110BA = gun("savage_110ba", GunItem.GunClass.SNIPER, 16.0F, 30, 0.4F, 1, 128.0, "ammo_338");
    public static final RegistryObject<Item> STEYR_AUG = gun("steyr_aug", GunItem.GunClass.ASSAULT_RIFLE, 4.5F, 4, 3.0F, 1, 64.0, "ammo_556");
    public static final RegistryObject<Item> SAR21 = gun("sar21", GunItem.GunClass.ASSAULT_RIFLE, 4.5F, 4, 3.0F, 1, 64.0, "ammo_556");
    public static final RegistryObject<Item> GR9 = gun("gr9", GunItem.GunClass.LMG, 4.0F, 3, 5.0F, 1, 64.0, "ammo_556");
    public static final RegistryObject<Item> FN_FAL = gun("fn_fal", GunItem.GunClass.BATTLE_RIFLE, 7.0F, 5, 2.0F, 1, 80.0, "ammo_762_nato");
    public static final RegistryObject<Item> M24 = gun("m24", GunItem.GunClass.SNIPER, 16.0F, 30, 0.4F, 1, 128.0, "ammo_762_nato");
    public static final RegistryObject<Item> MG3 = gun("mg3", GunItem.GunClass.LMG, 4.0F, 3, 5.0F, 1, 64.0, "ammo_762_nato");
    public static final RegistryObject<Item> GLOCK21 = gun("glock21", GunItem.GunClass.HANDGUN, 4.0F, 7, 2.5F, 1, 48.0, "ammo_45acp");
    public static final RegistryObject<Item> KSG = gun("ksg", GunItem.GunClass.SHOTGUN, 1.0F, 18, 6.0F, 6, 24.0, "ammo_12gauge");
    public static final RegistryObject<Item> XM177E2 = gun("xm177e2", GunItem.GunClass.ASSAULT_RIFLE, 4.5F, 4, 3.0F, 1, 64.0, "ammo_556");
    public static final RegistryObject<Item> AKS74 = gun("aks74", GunItem.GunClass.ASSAULT_RIFLE, 4.5F, 4, 3.0F, 1, 64.0, "ammo_545");
    public static final RegistryObject<Item> G3A3ZF = gun("g3a3zf", GunItem.GunClass.BATTLE_RIFLE, 7.0F, 5, 2.0F, 1, 80.0, "ammo_762_nato");
    public static final RegistryObject<Item> TYPE100_SMG = gun("type100_smg", GunItem.GunClass.SMG, 3.0F, 3, 4.0F, 1, 40.0, "ammo_9mm");
    public static final RegistryObject<Item> LEE_ENFIELD_NO4_MK1T = gun("lee_enfield_no4_mk1t", GunItem.GunClass.SNIPER, 16.0F, 30, 0.4F, 1, 128.0, "ammo_rare");
    public static final RegistryObject<Item> SIG_SG550 = gun("sig_sg550", GunItem.GunClass.ASSAULT_RIFLE, 4.5F, 4, 3.0F, 1, 64.0, "ammo_556");
    public static final RegistryObject<Item> M16A2 = gun("m16a2", GunItem.GunClass.ASSAULT_RIFLE, 4.5F, 4, 3.0F, 1, 64.0, "ammo_556");
    public static final RegistryObject<Item> AR57 = gun("ar57", GunItem.GunClass.SMG, 3.0F, 3, 4.0F, 1, 40.0, "ammo_57");
    public static final RegistryObject<Item> FAMAS = gun("famas", GunItem.GunClass.ASSAULT_RIFLE, 4.5F, 4, 3.0F, 1, 64.0, "ammo_556");
    public static final RegistryObject<Item> FIVE_SEVEN = gun("five_seven", GunItem.GunClass.HANDGUN, 4.0F, 7, 2.5F, 1, 48.0, "ammo_57");
    public static final RegistryObject<Item> GALIL = gun("galil", GunItem.GunClass.ASSAULT_RIFLE, 4.5F, 4, 3.0F, 1, 64.0, "ammo_556");
    public static final RegistryObject<Item> ITHACA_M37 = gun("ithaca_m37", GunItem.GunClass.SHOTGUN, 1.0F, 18, 6.0F, 6, 24.0, "ammo_12gauge");
    public static final RegistryObject<Item> KTR09 = gun("ktr09", GunItem.GunClass.ASSAULT_RIFLE, 4.5F, 4, 3.0F, 1, 64.0, "ammo_762x39");
    public static final RegistryObject<Item> M107A1 = gun("m107a1", GunItem.ActionType.SEMI_AUTO, GunItem.GunClass.ANTIMATERIEL, 26.0F, 45, 0.4F, 1, 160.0, "ammo_50bmg");
    public static final RegistryObject<Item> M14_EBR = gun("m14_ebr", GunItem.GunClass.BATTLE_RIFLE, 7.0F, 5, 2.0F, 1, 80.0, "ammo_762_nato");
    public static final RegistryObject<Item> M40A3 = gun("m40a3", GunItem.GunClass.SNIPER, 16.0F, 30, 0.4F, 1, 128.0, "ammo_762_nato");
    public static final RegistryObject<Item> M4A1 = gun("m4a1", GunItem.GunClass.ASSAULT_RIFLE, 4.5F, 4, 3.0F, 1, 64.0, "ammo_556");
    public static final RegistryObject<Item> M870_BREACHER = gun("m870_breacher", GunItem.GunClass.SHOTGUN, 1.0F, 18, 6.0F, 6, 24.0, "ammo_12gauge");
    public static final RegistryObject<Item> MP5 = gun("mp5", GunItem.GunClass.SMG, 3.0F, 3, 4.0F, 1, 40.0, "ammo_9mm");
    public static final RegistryObject<Item> MP_PISTOL = gun("mp_pistol", GunItem.GunClass.HANDGUN, 4.0F, 7, 2.5F, 1, 48.0, "ammo_9mm");
    public static final RegistryObject<Item> MURAMASA_F9_PINK = gun("muramasa_f9_pink", GunItem.GunClass.LIGHTBLADE, 12.0F, 0, 0F, 0, 0.0, "energy_cell");
    public static final RegistryObject<Item> NOSADA_N2 = gun("nosada_n2", GunItem.GunClass.LIGHTBLADE, 12.0F, 0, 0F, 0, 0.0, "energy_cell");
    public static final RegistryObject<Item> PKM = gun("pkm", GunItem.GunClass.LMG, 4.0F, 3, 5.0F, 1, 64.0, "ammo_rare");
    public static final RegistryObject<Item> PP19_BISON = gun("pp19_bison", GunItem.GunClass.SMG, 3.0F, 3, 4.0F, 1, 40.0, "ammo_9mm");
    public static final RegistryObject<Item> PTRD1941 = gun("ptrd1941", GunItem.GunClass.ANTIMATERIEL, 26.0F, 45, 0.4F, 1, 160.0, "ammo_rare");
    public static final RegistryObject<Item> R93_TACTICAL2 = gun("r93_tactical2", GunItem.GunClass.SNIPER, 16.0F, 30, 0.4F, 1, 128.0, "ammo_338");
    public static final RegistryObject<Item> STM556 = gun("stm556", GunItem.GunClass.ASSAULT_RIFLE, 4.5F, 4, 3.0F, 1, 64.0, "ammo_556");
    public static final RegistryObject<Item> VSS = gun("vss", GunItem.ActionType.SEMI_AUTO, GunItem.GunClass.SNIPER, 16.0F, 30, 0.4F, 1, 128.0, "ammo_rare");
    public static final RegistryObject<Item> P90 = gun("p90", GunItem.GunClass.SMG, 3.0F, 3, 4.0F, 1, 40.0, "ammo_57");
    public static final RegistryObject<Item> P90_LLENN = gun("p90_llenn", GunItem.GunClass.SMG, 3.0F, 3, 4.0F, 1, 40.0, "ammo_57");
    public static final RegistryObject<Item> MGL_140 = gun("mgl_140", GunItem.GunClass.GRENADE_LAUNCHER, 12.0F, 30, 2.0F, 1, 64.0, "ammo_40mm");
    public static final RegistryObject<Item> TYPE89_RIFLE = gun("type89_rifle", GunItem.GunClass.ASSAULT_RIFLE, 4.5F, 4, 3.0F, 1, 64.0, "ammo_556");
    public static final RegistryObject<Item> HK45 = gun("hk45", GunItem.GunClass.HANDGUN, 4.0F, 7, 2.5F, 1, 48.0, "ammo_45acp");
    public static final RegistryObject<Item> XDM = gun("xdm", GunItem.GunClass.HANDGUN, 4.0F, 7, 2.5F, 1, 48.0, "ammo_9mm");
    public static final RegistryObject<Item> AC_556F = gun("ac_556f", GunItem.GunClass.ASSAULT_RIFLE, 4.5F, 4, 3.0F, 1, 64.0, "ammo_556");
    public static final RegistryObject<Item> SCAR_H = gun("scar_h", GunItem.GunClass.BATTLE_RIFLE, 7.0F, 5, 2.0F, 1, 80.0, "ammo_762_nato");

    /** fix258: all guns grouped by category (GunClass declaration
     *  order: ハンドガン -> SMG -> AR -> バトルライフル ->
     *  ショットガン -> スナイパー -> 対物 -> LMG -> グレネード ->
     *  光剣), registration order kept inside each category. Used by
     *  the creative tab and the Glocken weapon merchant so the
     *  categories read as groups instead of a shuffled list. */
    public static List<RegistryObject<Item>> gunsByCategory() {
        List<RegistryObject<Item>> sorted = new ArrayList<>(ALL_GUNS);
        sorted.sort(Comparator.comparingInt(obj ->
                obj.get() instanceof GunItem gun
                        ? gun.gunClass().ordinal() : Integer.MAX_VALUE));
        return sorted;
    }

    private static RegistryObject<Item> ammo(String id) {
        RegistryObject<Item> obj = ITEMS.register(id, () -> new Item(new Item.Properties()));
        ALL_AMMO.add(obj);
        return obj;
    }

    private static RegistryObject<Item> gun(String id, GunItem.GunClass cls, float damage,
            int intervalTicks, float spreadDeg, int pellets, double range, String ammoId) {
        RegistryObject<Item> obj = ITEMS.register(id, () -> new GunItem(
                new Item.Properties().durability(1024), cls, damage, intervalTicks,
                spreadDeg, pellets, range, ammoId));
        ALL_GUNS.add(obj);
        return obj;
    }

    /** fix306: explicit action type, for guns whose action differs
     *  from the class default (semi-auto snipers: MSG90 / VSS /
     *  M107A1 -- the other snipers and anti-materiel rifles are
     *  bolt-action, all shotguns are pump-action). */
    private static RegistryObject<Item> gun(String id,
            GunItem.ActionType action, GunItem.GunClass cls, float damage,
            int intervalTicks, float spreadDeg, int pellets, double range, String ammoId) {
        RegistryObject<Item> obj = ITEMS.register(id, () -> new GunItem(
                new Item.Properties().durability(1024), cls, action, damage,
                intervalTicks, spreadDeg, pellets, range, ammoId));
        ALL_GUNS.add(obj);
        return obj;
    }
}
