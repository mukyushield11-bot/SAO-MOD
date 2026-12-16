package com.example.saomod.entity;

import com.example.saomod.ModItems;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.LeapAtTargetGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;

/**
 * fix290: 昆虫・節足動物 104種 (user-supplied
 * SAO-MobKit-Insect104_0_f9fl.zip, 26 families x 4 tiers).
 * Supplied 256px textures are used byte-identical, never
 * altered; geo / animation / mob.json values are copied
 * as-is (JSON minified only) and drawn by the in-house
 * GeoMobRenderer (no GeckoLib dependency, same as fix288).
 * Stats / sizes / XP come from the supplied .mob.json;
 * armour / knockback resistance / on-hit effects are
 * placeholders by tier and name. No natural-spawn placement:
 * Aincrad floor pools + spawn eggs.
 */
public class InsectMobEntity extends Monster {

    public enum Kind {
        // GENERATED fix290 (tools/gen_fix290_insects.py);
        // fix339: named (tier3) hitboxes enlarged to 3x base
        // (width/height below; model scale unchanged).
        MK_WOLF_1424EC1832("mk_wolf_1424ec1832", 3, 0, 21.0, 4.0, 0.34, 7, 0.9F, 0.9F, 0x303010, 0xF0D050, 0),
        MK_WOLF_3F6B8C6B38("mk_wolf_3f6b8c6b38", 3, 1, 30.0, 5.0, 0.357, 14, 0.954F, 0.954F, 0x303010, 0xF0F050, 0),
        MK_WOLF_DBEE9199BA("mk_wolf_dbee9199ba", 3, 2, 37.0, 6.0, 0.323, 21, 1.008F, 1.008F, 0x303010, 0xD09010, 0),
        MK_WOLF_F828622915("mk_wolf_f828622915", 3, 3, 72.0, 9.0, 0.347, 84, 2.7F, 2.7F, 0x301010, 0xF0F050, 0),
        MK_WOLF_8D59006E1F("mk_wolf_8d59006e1f", 11, 0, 32.0, 4.0, 0.36, 11, 1.5F, 0.8F, 0x103030, 0x305070, 0),
        MK_WOLF_EF1FC8B7F2("mk_wolf_ef1fc8b7f2", 11, 1, 45.0, 5.0, 0.378, 22, 1.59F, 0.848F, 0x103030, 0x507070, 0),
        MK_WOLF_DE0113DB1A("mk_wolf_de0113db1a", 11, 2, 56.0, 5.0, 0.342, 33, 1.68F, 0.896F, 0x305050, 0x101030, 0),
        MK_WOLF_DFDF77481C("mk_wolf_dfdf77481c", 11, 3, 109.0, 8.0, 0.367, 132, 4.5F, 2.4F, 0xB0F0F0, 0x305070, 0),
        MK_BEE_2EFCB4A637("mk_bee_2efcb4a637", 12, 0, 37.0, 7.0, 0.3, 12, 0.9F, 1.7F, 0x509030, 0x90D050, 0),
        MK_BEE_A017EE409D("mk_bee_a017ee409d", 12, 1, 52.0, 8.0, 0.315, 24, 0.954F, 1.802F, 0x509030, 0xB0F070, 0),
        MK_BEE_BBEA728F9C("mk_bee_bbea728f9c", 12, 2, 65.0, 10.0, 0.285, 36, 1.008F, 1.904F, 0x103010, 0x90D050, 0),
        MK_BEE_12981A7697("mk_bee_12981a7697", 12, 3, 126.0, 14.0, 0.306, 144, 2.7F, 5.1F, 0x509030, 0xB0F070, 0),
        MK_WOLF_6A7C18F718("mk_wolf_6a7c18f718", 13, 0, 44.0, 5.0, 0.24, 12, 1.0F, 0.8F, 0x301010, 0x705030, 0),
        MK_WOLF_088F574DB4("mk_wolf_088f574db4", 13, 1, 62.0, 6.0, 0.252, 24, 1.06F, 0.848F, 0x301010, 0x705030, 1),
        MK_WOLF_439C4804A1("mk_wolf_439c4804a1", 13, 2, 78.0, 7.0, 0.228, 36, 1.12F, 0.896F, 0x301010, 0x905030, 1),
        MK_WOLF_1A8F776CB8("mk_wolf_1a8f776cb8", 13, 3, 151.0, 10.0, 0.245, 144, 3.0F, 2.4F, 0x101010, 0x503030, 0),
        MK_SPIDER_2D874F8D20("mk_spider_2d874f8d20", 16, 0, 46.0, 7.0, 0.32, 14, 1.6F, 1.1F, 0x301030, 0x705090, 0),
        MK_SPIDER_CF694D880D("mk_spider_cf694d880d", 16, 1, 64.0, 9.0, 0.336, 28, 1.696F, 1.166F, 0x301030, 0x503070, 0),
        MK_SPIDER_5E3D8A21EA("mk_spider_5e3d8a21ea", 16, 2, 80.0, 10.0, 0.304, 42, 1.792F, 1.232F, 0x101030, 0x503050, 1),
        MK_SPIDER_B2BB27AEC5("mk_spider_b2bb27aec5", 16, 3, 155.0, 15.0, 0.326, 168, 4.8F, 3.3F, 0x503050, 0x101010, 0),
        MK_BEE_401E0A43F4("mk_bee_401e0a43f4", 18, 0, 36.0, 5.0, 0.3, 15, 1.2F, 1.0F, 0x703090, 0x301030, 1),
        MK_BEE_2C766B0BEB("mk_bee_2c766b0beb", 18, 1, 50.0, 6.0, 0.315, 30, 1.272F, 1.06F, 0x9050B0, 0x301030, 1),
        MK_BEE_97B058F5C8("mk_bee_97b058f5c8", 18, 2, 63.0, 8.0, 0.285, 45, 1.344F, 1.12F, 0x703090, 0x301030, 1),
        MK_BEE_CB96E1153A("mk_bee_cb96e1153a", 18, 3, 122.0, 11.0, 0.306, 180, 3.6F, 3.0F, 0x703090, 0x70F050, 1),
        MK_WOLF_7F1A74B4EF("mk_wolf_7f1a74b4ef", 19, 0, 47.0, 6.0, 0.22, 15, 0.9F, 0.7F, 0x701030, 0xB03050, 0),
        MK_WOLF_C680F808AE("mk_wolf_c680f808ae", 19, 1, 66.0, 8.0, 0.231, 30, 0.954F, 0.742F, 0xD05050, 0x703030, 0),
        MK_WOLF_B2A781A122("mk_wolf_b2a781a122", 19, 2, 82.0, 9.0, 0.209, 45, 1.008F, 0.784F, 0x501030, 0xB03050, 1),
        MK_WOLF_1CB6A30FC4("mk_wolf_1cb6a30fc4", 19, 3, 159.0, 13.0, 0.224, 180, 2.7F, 2.1F, 0x701030, 0xD05050, 0),
        MK_SPIDER_BA37218457("mk_spider_ba37218457", 21, 0, 53.0, 8.0, 0.28, 16, 1.4F, 1.0F, 0x503010, 0x907030, 0),
        MK_SPIDER_A2EBA67495("mk_spider_a2eba67495", 21, 1, 74.0, 10.0, 0.294, 32, 1.484F, 1.06F, 0x503010, 0xB07030, 0),
        MK_SPIDER_676B493C8F("mk_spider_676b493c8f", 21, 2, 93.0, 12.0, 0.266, 48, 1.568F, 1.12F, 0x303010, 0x907030, 0),
        MK_SPIDER_6CA9362AC7("mk_spider_6ca9362ac7", 21, 3, 181.0, 18.0, 0.286, 192, 4.2F, 3.0F, 0x907030, 0x303010, 0),
        MK_SPIDER_8FE9795583("mk_spider_8fe9795583", 24, 0, 64.0, 9.0, 0.26, 18, 1.1F, 0.9F, 0x303010, 0x907050, 0),
        MK_SPIDER_7EC5AE3A1B("mk_spider_7ec5ae3a1b", 24, 1, 90.0, 10.0, 0.273, 36, 1.166F, 0.954F, 0x303010, 0x705030, 0),
        MK_SPIDER_568DB4C79F("mk_spider_568db4c79f", 24, 2, 113.0, 13.0, 0.247, 54, 1.232F, 1.008F, 0x301010, 0xB09070, 0),
        MK_SPIDER_EA0B40F3A3("mk_spider_ea0b40f3a3", 24, 3, 219.0, 18.0, 0.265, 216, 3.3F, 2.7F, 0x301010, 0x705030, 0),
        MK_BEE_2D1E6EAE4B("mk_bee_2d1e6eae4b", 26, 0, 63.0, 8.0, 0.24, 19, 1.2F, 1.0F, 0x503010, 0xD09010, 0),
        MK_BEE_ECF5B2171A("mk_bee_ecf5b2171a", 26, 1, 88.0, 9.0, 0.252, 38, 1.272F, 1.06F, 0x503010, 0xD09010, 0),
        MK_BEE_308DDB69BF("mk_bee_308ddb69bf", 26, 2, 110.0, 11.0, 0.228, 57, 1.344F, 1.12F, 0x503010, 0xB07010, 0),
        MK_BEE_C8D078ADB0("mk_bee_c8d078adb0", 26, 3, 213.0, 16.0, 0.245, 228, 3.6F, 3.0F, 0xD09010, 0x503010, 0),
        MK_WOLF_59E203D014("mk_wolf_59e203d014", 27, 0, 70.0, 10.0, 0.2, 19, 1.3F, 1.1F, 0x907030, 0xD09050, 0),
        MK_WOLF_127A5D75B7("mk_wolf_127a5d75b7", 27, 1, 98.0, 12.0, 0.21, 38, 1.378F, 1.166F, 0xF0B070, 0xB07050, 0),
        MK_WOLF_FF54F18D89("mk_wolf_ff54f18d89", 27, 2, 122.0, 14.0, 0.19, 57, 1.456F, 1.232F, 0x907030, 0xD09050, 0),
        MK_WOLF_20887A7150("mk_wolf_20887a7150", 27, 3, 237.0, 21.0, 0.204, 228, 3.9F, 3.3F, 0x907030, 0xF0B070, 0),
        MK_WOLF_AC3B11CB98("mk_wolf_ac3b11cb98", 31, 0, 58.0, 8.0, 0.34, 21, 1.0F, 1.0F, 0x301010, 0x905030, 0),
        MK_WOLF_BB5CA5A4E2("mk_wolf_bb5ca5a4e2", 31, 1, 81.0, 10.0, 0.357, 42, 1.06F, 1.06F, 0x301010, 0xF0B070, 0),
        MK_WOLF_C63CCDD3D0("mk_wolf_c63ccdd3d0", 31, 2, 102.0, 12.0, 0.323, 63, 1.12F, 1.12F, 0x301010, 0xD09050, 1),
        MK_WOLF_C9C3965858("mk_wolf_c9c3965858", 31, 3, 198.0, 17.0, 0.347, 252, 3.0F, 3.0F, 0x703010, 0x101010, 0),
        MK_WOLF_5C16C16496("mk_wolf_5c16c16496", 32, 0, 71.0, 7.0, 0.2, 22, 1.2F, 0.9F, 0x905030, 0x303010, 0),
        MK_WOLF_2464F02119("mk_wolf_2464f02119", 32, 1, 100.0, 9.0, 0.21, 44, 1.272F, 0.954F, 0x905030, 0x303010, 0),
        MK_WOLF_D78F1AEABB("mk_wolf_d78f1aeabb", 32, 2, 125.0, 11.0, 0.19, 66, 1.344F, 1.008F, 0x705030, 0x301010, 0),
        MK_WOLF_74D1543A32("mk_wolf_74d1543a32", 32, 3, 242.0, 15.0, 0.204, 264, 3.6F, 2.7F, 0x905030, 0x301010, 0),
        MK_BEE_D5F7DA1F1D("mk_bee_d5f7da1f1d", 38, 0, 72.0, 12.0, 0.26, 25, 1.2F, 1.1F, 0x303050, 0x101010, 4),
        MK_BEE_B7075BEEF2("mk_bee_b7075beef2", 38, 1, 101.0, 14.0, 0.273, 50, 1.272F, 1.166F, 0x101010, 0x505050, 4),
        MK_BEE_A0869500CB("mk_bee_a0869500cb", 38, 2, 126.0, 17.0, 0.247, 75, 1.344F, 1.232F, 0x101010, 0x303050, 4),
        MK_BEE_1A7DA4E5F4("mk_bee_1a7da4e5f4", 38, 3, 244.0, 25.0, 0.265, 300, 3.6F, 3.3F, 0x101010, 0x303050, 4),
        MK_SPIDER_1936025088("mk_spider_1936025088", 39, 0, 87.0, 12.0, 0.32, 25, 1.6F, 1.2F, 0x101010, 0x303050, 0),
        MK_SPIDER_6A8046659F("mk_spider_6a8046659f", 39, 1, 122.0, 14.0, 0.336, 50, 1.696F, 1.272F, 0x101010, 0x303050, 0),
        MK_SPIDER_01A889539D("mk_spider_01a889539d", 39, 2, 152.0, 17.0, 0.304, 75, 1.792F, 1.344F, 0x101010, 0x303050, 0),
        MK_SPIDER_05E1C351F2("mk_spider_05e1c351f2", 39, 3, 295.0, 25.0, 0.326, 300, 4.8F, 3.6F, 0x101010, 0x303050, 0),
        MK_SPIDER_5B4E36654F("mk_spider_5b4e36654f", 42, 0, 88.0, 11.0, 0.3, 27, 1.6F, 1.2F, 0x303050, 0x7090B0, 2),
        MK_SPIDER_890A4E4FEC("mk_spider_890a4e4fec", 42, 1, 123.0, 13.0, 0.315, 54, 1.696F, 1.272F, 0x303050, 0x7090B0, 2),
        MK_SPIDER_A803E03C0E("mk_spider_a803e03c0e", 42, 2, 154.0, 16.0, 0.285, 81, 1.792F, 1.344F, 0x103030, 0x507090, 3),
        MK_SPIDER_FA858A90A2("mk_spider_fa858a90a2", 42, 3, 300.0, 23.0, 0.306, 324, 4.8F, 3.6F, 0x103030, 0x7090B0, 2),
        MK_BEE_3BA4903111("mk_bee_3ba4903111", 53, 0, 88.0, 10.0, 0.28, 32, 1.3F, 1.1F, 0x705050, 0x303030, 0),
        MK_BEE_C2DF5932FA("mk_bee_c2df5932fa", 53, 1, 124.0, 12.0, 0.294, 64, 1.378F, 1.166F, 0x707070, 0x303030, 0),
        MK_BEE_C48D16A54C("mk_bee_c48d16a54c", 53, 2, 155.0, 14.0, 0.266, 96, 1.456F, 1.232F, 0x505050, 0x909090, 0),
        MK_BEE_72D91D5969("mk_bee_72d91d5969", 53, 3, 300.0, 21.0, 0.286, 384, 3.9F, 3.3F, 0x705050, 0x101010, 0),
        MK_BEE_50A25DAFEA("mk_bee_50a25dafea", 54, 0, 107.0, 12.0, 0.24, 33, 1.3F, 1.2F, 0x303030, 0x505070, 0),
        MK_BEE_A105589BCF("mk_bee_a105589bcf", 54, 1, 150.0, 14.0, 0.252, 66, 1.378F, 1.272F, 0x303030, 0x507070, 0),
        MK_BEE_7687DEBAF2("mk_bee_7687debaf2", 54, 2, 188.0, 17.0, 0.228, 99, 1.456F, 1.344F, 0x505050, 0x103030, 0),
        MK_BEE_EE71817A7E("mk_bee_ee71817a7e", 54, 3, 365.0, 25.0, 0.245, 396, 3.9F, 3.6F, 0x505070, 0x103030, 0),
        MK_SPIDER_B302CBA1AE("mk_spider_b302cba1ae", 57, 0, 113.0, 14.0, 0.28, 34, 1.4F, 1.1F, 0x505010, 0xB09010, 4),
        MK_SPIDER_CAF67138DB("mk_spider_caf67138db", 57, 1, 158.0, 17.0, 0.294, 68, 1.484F, 1.166F, 0x505010, 0xB09010, 4),
        MK_SPIDER_9A5401766D("mk_spider_9a5401766d", 57, 2, 197.0, 20.0, 0.266, 102, 1.568F, 1.232F, 0x303010, 0x907010, 4),
        MK_SPIDER_1722C205D5("mk_spider_1722c205d5", 57, 3, 383.0, 30.0, 0.286, 408, 4.2F, 3.3F, 0x303010, 0xB09010, 4),
        MK_KNIGHT_3D2A6D5597("mk_knight_3d2a6d5597", 73, 0, 136.0, 15.0, 0.28, 42, 1.1F, 1.0F, 0x505030, 0xD0D0B0, 0),
        MK_KNIGHT_CDA8E7AA24("mk_knight_cda8e7aa24", 73, 1, 191.0, 18.0, 0.294, 84, 1.166F, 1.06F, 0x505030, 0xF0F0D0, 0),
        MK_KNIGHT_B8BAE83B95("mk_knight_b8bae83b95", 73, 2, 239.0, 22.0, 0.266, 126, 1.232F, 1.12F, 0x303030, 0xF0F0F0, 0),
        MK_KNIGHT_FD953D4031("mk_knight_fd953d4031", 73, 3, 463.0, 32.0, 0.286, 504, 3.3F, 3.0F, 0x303030, 0xD0D0B0, 0),
        MK_WOLF_72B85D3BB0("mk_wolf_72b85d3bb0", 75, 0, 140.0, 17.0, 0.34, 43, 1.3F, 1.5F, 0x303010, 0x707030, 0),
        MK_WOLF_C5010F9E3F("mk_wolf_c5010f9e3f", 75, 1, 197.0, 21.0, 0.357, 86, 1.378F, 1.59F, 0x303010, 0x907050, 0),
        MK_WOLF_6DC32DDCBC("mk_wolf_6dc32ddcbc", 75, 2, 246.0, 25.0, 0.323, 129, 1.456F, 1.68F, 0x705030, 0x301010, 0),
        MK_WOLF_428FF0EAFE("mk_wolf_428ff0eafe", 75, 3, 478.0, 36.0, 0.347, 516, 3.9F, 4.5F, 0x301010, 0x707030, 0),
        MK_BEE_BFAC07B0B3("mk_bee_bfac07b0b3", 82, 0, 134.0, 14.0, 0.32, 47, 1.3F, 1.1F, 0xD0B030, 0x503010, 0),
        MK_BEE_0664032A0D("mk_bee_0664032a0d", 82, 1, 188.0, 17.0, 0.336, 94, 1.378F, 1.166F, 0xD0B030, 0x503010, 0),
        MK_BEE_8FEF7CE88F("mk_bee_8fef7ce88f", 82, 2, 235.0, 20.0, 0.304, 141, 1.456F, 1.232F, 0xB09030, 0x303010, 1),
        MK_BEE_DB07FD0AC5("mk_bee_db07fd0ac5", 82, 3, 456.0, 29.0, 0.326, 564, 3.9F, 3.3F, 0xD0B030, 0x303010, 0),
        MK_BEE_C6186615F7("mk_bee_c6186615f7", 84, 0, 140.0, 16.0, 0.36, 48, 1.0F, 1.0F, 0x101030, 0x305090, 0),
        MK_BEE_74843D8793("mk_bee_74843d8793", 84, 1, 197.0, 19.0, 0.378, 96, 1.06F, 1.06F, 0x101030, 0x5050B0, 0),
        MK_BEE_E09996F7A2("mk_bee_e09996f7a2", 84, 2, 246.0, 23.0, 0.342, 144, 1.12F, 1.12F, 0x101030, 0x7090D0, 0),
        MK_BEE_DEAD1BB6AD("mk_bee_dead1bb6ad", 84, 3, 477.0, 34.0, 0.367, 576, 3.0F, 3.0F, 0x101030, 0x305090, 0),
        MK_WOLF_2396300645("mk_wolf_2396300645", 91, 0, 170.0, 20.0, 0.34, 51, 1.4F, 1.4F, 0x101030, 0x7030D0, 0),
        MK_WOLF_4047689A42("mk_wolf_4047689a42", 91, 1, 238.0, 23.0, 0.357, 102, 1.484F, 1.484F, 0x9050F0, 0x101030, 0),
        MK_WOLF_A7D3C44669("mk_wolf_a7d3c44669", 91, 2, 298.0, 28.0, 0.323, 153, 1.568F, 1.568F, 0x301070, 0x7030D0, 1),
        MK_WOLF_D72E3BAA78("mk_wolf_d72e3baa78", 91, 3, 578.0, 41.0, 0.347, 612, 4.2F, 4.2F, 0x50F0F0, 0x9050F0, 0),
        MK_SPIDER_1E3847ED73("mk_spider_1e3847ed73", 94, 0, 179.0, 21.0, 0.34, 53, 1.7F, 1.3F, 0x301010, 0xF05070, 0),
        MK_SPIDER_F380197D56("mk_spider_f380197d56", 94, 1, 251.0, 25.0, 0.357, 106, 1.802F, 1.378F, 0x301010, 0xF07090, 0),
        MK_SPIDER_BF0FF6FCEE("mk_spider_bf0ff6fcee", 94, 2, 314.0, 30.0, 0.323, 159, 1.904F, 1.456F, 0x301010, 0xF05070, 1),
        MK_SPIDER_262568878D("mk_spider_262568878d", 94, 3, 610.0, 44.0, 0.347, 636, 5.1F, 3.9F, 0x701030, 0x101010, 0),
        MK_BEE_12D9D3AC77("mk_bee_12d9d3ac77", 96, 0, 190.0, 22.0, 0.32, 54, 1.6F, 1.4F, 0x303070, 0x101030, 0),
        MK_BEE_33AA945CA7("mk_bee_33aa945ca7", 96, 1, 265.0, 26.0, 0.336, 108, 1.696F, 1.484F, 0x303070, 0x101030, 0),
        MK_BEE_C4D54D483F("mk_bee_c4d54d483f", 96, 2, 332.0, 32.0, 0.304, 162, 1.792F, 1.568F, 0x303050, 0x5050B0, 0),
        MK_BEE_35DF71097F("mk_bee_35df71097f", 96, 3, 645.0, 46.0, 0.326, 648, 4.8F, 4.2F, 0x303070, 0x101030, 0)
        // END GENERATED
        ;

        private final String id;
        private final int floor;
        private final int tier;
        private final double hp;
        private final double attack;
        private final double speed;
        private final int xp;
        private final float width;
        private final float height;
        private final int eggBg;
        private final int eggSpot;
        private final int flags;

        /** On-hit poison (毒針 / 毒蝶 family). */
        public static final int FLAG_POISON = 1;
        /** On-hit slow (樹氷蜘蛛 family). */
        public static final int FLAG_SLOW = 2;
        /** On-hit fire (硫黄蠍 / 爆弾甲虫 family). */
        public static final int FLAG_FIRE = 4;

        Kind(String id, int floor, int tier, double hp,
             double attack, double speed, int xp, float width,
             float height, int eggBg, int eggSpot, int flags) {
            this.id = id;
            this.floor = floor;
            this.tier = tier;
            this.hp = hp;
            this.attack = attack;
            this.speed = speed;
            this.xp = xp;
            this.width = width;
            this.height = height;
            this.eggBg = eggBg;
            this.eggSpot = eggSpot;
            this.flags = flags;
        }

        public String id() { return id; }
        /** MobKit resource id (geo/animation/texture). */
        public String packId() { return id; }
        public int floor() { return floor; }
        public int tier() { return tier; }
        public double hp() { return hp; }
        public double attack() { return attack; }
        public double speed() { return speed; }
        public int xp() { return xp; }
        public float width() { return width; }
        public float height() { return height; }
        public int eggBg() { return eggBg; }
        public int eggSpot() { return eggSpot; }
        public boolean isLord() { return tier >= 3; }
        public boolean hasFlag(int flag) {
            return (flags & flag) != 0;
        }

        /** Placeholder armour: 硬殻-tier and named are tougher. */
        public double armor() {
            return switch (tier) {
                case 1 -> 1.0;
                case 2 -> 4.0;
                case 3 -> 6.0;
                default -> 0.0;
            };
        }
    }

    /** Ticks the client attack pose plays for (synced). */
    public static final int ATTACK_TICKS = 12;

    private static final EntityDataAccessor<Integer> DATA_ATTACK_TICKS =
            SynchedEntityData.defineId(InsectMobEntity.class,
                    EntityDataSerializers.INT);

    private final Kind kind;

    public InsectMobEntity(EntityType<? extends Monster> type,
                           Level level, Kind kind) {
        super(type, level);
        this.kind = kind;
        this.xpReward = kind.xp();
    }

    public Kind kind() {
        return kind;
    }

    public int getAttackTicks() {
        return entityData.get(DATA_ATTACK_TICKS);
    }

    @Override
    protected void defineSynchedData() {
        super.defineSynchedData();
        entityData.define(DATA_ATTACK_TICKS, 0);
    }

    public static AttributeSupplier.Builder attributes(Kind kind) {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, kind.hp())
                .add(Attributes.ATTACK_DAMAGE, kind.attack())
                .add(Attributes.MOVEMENT_SPEED, kind.speed())
                .add(Attributes.ARMOR, kind.armor())
                .add(Attributes.FOLLOW_RANGE,
                        kind.isLord() ? 48.0 : 40.0)
                .add(Attributes.KNOCKBACK_RESISTANCE,
                        kind.tier() * 0.12);
    }

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(0, new FloatGoal(this));
        // Arthropods pounce the last few blocks.
        this.goalSelector.addGoal(1, new LeapAtTargetGoal(this, 0.35F));
        this.goalSelector.addGoal(2,
                new MeleeAttackGoal(this, 1.05, true));
        this.goalSelector.addGoal(5,
                new WaterAvoidingRandomStrollGoal(this, 0.8));
        this.goalSelector.addGoal(6, new LookAtPlayerGoal(this,
                Player.class, 12.0F));
        this.goalSelector.addGoal(7, new RandomLookAroundGoal(this));
        this.targetSelector.addGoal(1, new HurtByTargetGoal(this));
        this.targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(
                this, Player.class, true));
    }

    @Override
    public void tick() {
        super.tick();
        if (level().isClientSide) {
            return;
        }
        if (getAttackTicks() > 0) {
            entityData.set(DATA_ATTACK_TICKS, getAttackTicks() - 1);
        }
    }

    @Override
    public boolean doHurtTarget(Entity target) {
        boolean hit = super.doHurtTarget(target);
        if (hit && !level().isClientSide) {
            entityData.set(DATA_ATTACK_TICKS, ATTACK_TICKS);
            if (target instanceof LivingEntity living) {
                // Placeholder on-hit effects by family name.
                if (kind.hasFlag(Kind.FLAG_POISON)) {
                    living.addEffect(new MobEffectInstance(
                            MobEffects.POISON,
                            kind.isLord() ? 140 : 80,
                            kind.isLord() ? 1 : 0));
                }
                if (kind.hasFlag(Kind.FLAG_SLOW)) {
                    living.addEffect(new MobEffectInstance(
                            MobEffects.MOVEMENT_SLOWDOWN, 80, 1));
                }
                if (kind.hasFlag(Kind.FLAG_FIRE)) {
                    living.setSecondsOnFire(kind.isLord() ? 6 : 3);
                }
            }
        }
        return hit;
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        boolean hurt = super.hurt(source, amount);
        // Same-family arthropods nearby join in (pack alert).
        if (hurt && !level().isClientSide
                && source.getEntity() instanceof LivingEntity attacker
                && attacker.isAlive()) {
            for (InsectMobEntity other : level().getEntitiesOfClass(
                    InsectMobEntity.class, getBoundingBox().inflate(16.0),
                    e -> e != this && e.isAlive()
                            && e.kind().floor() == kind.floor()
                            && e.getTarget() == null)) {
                other.setTarget(attacker);
            }
        }
        return hurt;
    }

    @Override
    protected void dropCustomDeathLoot(DamageSource source, int looting,
                                       boolean recentlyHit) {
        super.dropCustomDeathLoot(source, looting, recentlyHit);
        spawnAtLocation(new ItemStack(Items.STRING,
                1 + random.nextInt(2 + looting)));
        if (random.nextFloat() < 0.35F + kind.tier() * 0.1F) {
            spawnAtLocation(new ItemStack(Items.SPIDER_EYE,
                    1 + random.nextInt(1 + looting)));
        }
        if (random.nextFloat() < 0.5F || kind.isLord()) {
            com.example.saomod.currency.ColManager
                    .rewardFromCredits(this, source,
                            (kind.isLord() ? 10 : 1 + kind.tier())
                                    + random.nextInt(3 + looting),
                            false);
        }
        if (kind.isLord()) {
            spawnAtLocation(new ItemStack(Items.GOLD_NUGGET,
                    2 + random.nextInt(3 + looting)));
        }
    }

    @Override
    protected SoundEvent getAmbientSound() {
        return SoundEvents.SPIDER_AMBIENT;
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return SoundEvents.SPIDER_HURT;
    }

    @Override
    protected SoundEvent getDeathSound() {
        return SoundEvents.SPIDER_DEATH;
    }
}
