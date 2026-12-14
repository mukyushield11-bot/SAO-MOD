package com.example.saomod.mobkit;

import java.util.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.*;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraftforge.event.entity.EntityAttributeCreationEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.*;
import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.core.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.core.animation.*;
import software.bernie.geckolib.util.GeckoLibUtil;

public final class KitMobs {
    private static final DeferredRegister<EntityType<?>> TYPES =
        DeferredRegister.create(ForgeRegistries.ENTITY_TYPES,"saomod");
    record Spec(String id, RegistryObject<EntityType<Creature>> type, double hp, double damage, double speed) {}
    static final List<Spec> ALL = new ArrayList<>();
    static {
                add("mk_dragon_86b00d939d", 5.1f, 6.6f, 77, 10, 0.34, 22);
        add("mk_dragon_4731af40e4", 5.406f, 6.996f, 104, 12, 0.357, 44);
        add("mk_dragon_6f9f4991b0", 5.712f, 7.392f, 131, 14, 0.32, 66);
        add("mk_dragon_1fc097e918", 7.038f, 9.108f, 262, 20, 0.34, 264);
        add("mk_dragon_6f0ca08c5a", 4.5f, 7.2f, 104, 10, 0.3, 32);
        add("mk_dragon_4f6c2ae548", 4.77f, 7.632f, 140, 12, 0.315, 64);
        add("mk_dragon_9c07d654fb", 5.04f, 8.064f, 177, 14, 0.282, 96);
        add("mk_dragon_80295f1f98", 6.21f, 9.936f, 354, 20, 0.3, 384);
        add("mk_dragon_8df2c20978", 6.3f, 5.7f, 138, 14, 0.2, 36);
        add("mk_dragon_0a5dd3a7a5", 6.678f, 6.042f, 186, 16, 0.21, 72);
        add("mk_dragon_619b322011", 7.056f, 6.384f, 234, 19, 0.188, 108);
        add("mk_dragon_c36f9dd187", 8.694f, 7.866f, 469, 27, 0.2, 432);
        add("mk_dragon_0997acb0ed", 5.4f, 7.5f, 161, 15, 0.3, 42);
        add("mk_dragon_9506c13667", 5.724f, 7.95f, 217, 18, 0.315, 84);
        add("mk_dragon_bd0944b31e", 6.048f, 8.4f, 274, 21, 0.282, 126);
        add("mk_dragon_575eeba9b5", 7.452f, 10.35f, 547, 31, 0.3, 504);
        add("mk_dragon_fc8e427451", 5.4f, 7.5f, 173, 16, 0.27, 45);
        add("mk_dragon_322f9e8e49", 5.724f, 7.95f, 233, 18, 0.284, 90);
        add("mk_dragon_3523e16f9f", 6.048f, 8.4f, 293, 22, 0.254, 135);
        add("mk_dragon_e36886a76e", 7.452f, 10.35f, 587, 31, 0.27, 540);
        add("mk_dragon_b72e1da407", 6.3f, 6.3f, 208, 17, 0.21, 52);
        add("mk_dragon_1f10d577af", 6.678f, 6.678f, 281, 21, 0.221, 104);
        add("mk_dragon_1e3ed0390e", 7.056f, 7.056f, 354, 24, 0.197, 156);
        add("mk_dragon_f37cbf87f8", 8.694f, 8.694f, 707, 35, 0.21, 624);
        add("mk_dragon_4b25a37c7b", 4.8f, 8.1f, 233, 19, 0.32, 61);
        add("mk_dragon_db344bd94f", 5.088f, 8.586f, 314, 23, 0.336, 122);
        add("mk_dragon_4a53006329", 5.376f, 9.072f, 396, 27, 0.301, 183);
        add("mk_dragon_d8211e5a78", 6.624f, 11.178f, 792, 39, 0.32, 732);
        add("mk_dragon_1de4c4b48b", 6.0f, 8.1f, 260, 21, 0.28, 62);
        add("mk_dragon_61fc044693", 6.36f, 8.586f, 351, 24, 0.294, 124);
        add("mk_dragon_cfdedb8dbf", 6.72f, 9.072f, 442, 29, 0.263, 186);
        add("mk_dragon_c9965b6d51", 8.28f, 11.178f, 884, 41, 0.28, 744);
        add("mk_dragon_83c6f522f4", 5.1f, 7.2f, 275, 24, 0.36, 71);
        add("mk_dragon_1dc7098c60", 5.406f, 7.632f, 371, 28, 0.378, 142);
        add("mk_dragon_a75b45dd8c", 5.712f, 8.064f, 467, 33, 0.338, 213);
        add("mk_dragon_1d473a7c97", 7.038f, 9.936f, 934, 47, 0.36, 852);
        add("mk_dragon_b6f5b36a34", 6.6f, 6.6f, 312, 25, 0.21, 72);
        add("mk_dragon_23d0df1a4f", 6.996f, 6.996f, 421, 29, 0.221, 144);
        add("mk_dragon_337af2f13f", 7.392f, 7.392f, 530, 35, 0.197, 216);
        add("mk_dragon_e9e88725b4", 9.108f, 9.108f, 1061, 49, 0.21, 864);
        add("mk_dragon_81af5ee490", 4.8f, 7.8f, 316, 24, 0.31, 76);
        add("mk_dragon_32963b3595", 5.088f, 8.268f, 426, 28, 0.326, 152);
        add("mk_dragon_c8571a5d3a", 5.376f, 8.736f, 537, 34, 0.291, 228);
        add("mk_dragon_a507d26016", 6.624f, 10.764f, 1074, 48, 0.31, 912);
        add("mk_dragon_1b305a8ef3", 5.1f, 8.1f, 354, 27, 0.38, 82);
        add("mk_dragon_8d302c0a7f", 5.406f, 8.586f, 478, 32, 0.399, 164);
        add("mk_dragon_091a4b0a95", 5.712f, 9.072f, 602, 37, 0.357, 246);
        add("mk_dragon_b7463ddc30", 7.038f, 11.178f, 1204, 54, 0.38, 984);
        add("mk_dragon_5188635fc4", 5.4f, 7.8f, 396, 30, 0.3, 92);
        add("mk_dragon_13b39f7765", 5.724f, 8.268f, 535, 35, 0.315, 184);
        add("mk_dragon_cd2d08a7e0", 6.048f, 8.736f, 673, 42, 0.282, 276);
        add("mk_dragon_72f68f07c0", 7.452f, 10.764f, 1346, 60, 0.3, 1104);
        add("mk_dragon_0cd501680f", 4.8f, 7.8f, 426, 31, 0.34, 99);
        add("mk_dragon_622ad78372", 5.088f, 8.268f, 576, 36, 0.357, 198);
        add("mk_dragon_2a3f7d4d30", 5.376f, 8.736f, 725, 43, 0.32, 297);
        add("mk_dragon_c718b671ec", 6.624f, 10.764f, 1450, 61, 0.34, 1188);
        add("mk_dragon_8bfac140d1", 5.7f, 8.4f, 458, 32, 0.32, 102);
        add("mk_dragon_c92bd4e73f", 6.042f, 8.904f, 618, 38, 0.336, 204);
        add("mk_dragon_f8404c0bef", 6.384f, 9.408f, 779, 45, 0.301, 306);
        add("mk_dragon_52e658cacb", 7.866f, 11.592f, 1557, 64, 0.32, 1224);
        add("mk_dragon_ac6b548553", 4.8f, 8.4f, 509, 35, 0.36, 107);
        add("mk_dragon_26e2b05e41", 5.088f, 8.904f, 687, 41, 0.378, 214);
        add("mk_dragon_0874a645f2", 5.376f, 9.408f, 865, 48, 0.338, 321);
        add("mk_dragon_ca514fb760", 6.624f, 11.592f, 1731, 69, 0.36, 1284);
        add("mk_dragon_2617090adb", 5.4f, 8.1f, 541, 37, 0.31, 108);
        add("mk_dragon_84a3ae1499", 5.724f, 8.586f, 731, 43, 0.326, 216);
        add("mk_dragon_8d950848ca", 6.048f, 9.072f, 920, 51, 0.291, 324);
        add("mk_dragon_8a878ffe65", 7.452f, 11.178f, 1840, 73, 0.31, 1296);
        add("mk_dragon_90b057f52e", 6.3f, 8.4f, 596, 40, 0.29, 110);
        add("mk_dragon_bbf7802e55", 6.678f, 8.904f, 804, 47, 0.304, 220);
        add("mk_dragon_14ca59e8c1", 7.056f, 9.408f, 1013, 56, 0.273, 330);
        add("mk_dragon_fe19346909", 8.694f, 11.592f, 2025, 80, 0.29, 1320);
        add("mk_dragon_122edf3018", 6.6f, 9.0f, 668, 43, 0.33, 111);
        add("mk_dragon_b537905e25", 6.996f, 9.54f, 902, 51, 0.347, 222);
        add("mk_dragon_efa41c27b0", 7.392f, 10.08f, 1135, 60, 0.31, 333);
        add("mk_dragon_f1c578e859", 9.108f, 12.42f, 2271, 86, 0.33, 1332);
    }
    private static void add(String id,float width,float height,double hp,double damage,double speed,int xp) {
        var type = TYPES.register(id, () -> EntityType.Builder.<Creature>of(
            (t,l) -> new Creature(t,l,id,xp), MobCategory.MONSTER)
            .sized(width,height).clientTrackingRange(10).build("saomod:"+id));
        ALL.add(new Spec(id,type,hp,damage,speed));
    }
    public static void bind(IEventBus bus) {
        TYPES.register(bus);
        bus.addListener(KitMobs::attributes);
    }
    private static void attributes(EntityAttributeCreationEvent event) {
        for (Spec s : ALL) event.put(s.type().get(),Monster.createMonsterAttributes()
            .add(Attributes.MAX_HEALTH,s.hp()).add(Attributes.ATTACK_DAMAGE,s.damage())
            .add(Attributes.MOVEMENT_SPEED,s.speed()).build());
    }
    public static class Creature extends Monster implements GeoEntity {
        final String id;
        private final AnimatableInstanceCache cache=GeckoLibUtil.createInstanceCache(this);
        private final RawAnimation idle,walk,attack;
        public Creature(EntityType<? extends Monster> type,Level level,String id,int xp){
            super(type,level);
            this.id=id;
            xpReward=xp;
            String prefix="animation."+id+".";
            idle=RawAnimation.begin().thenLoop(prefix+"idle");
            walk=RawAnimation.begin().thenLoop(prefix+"walk");
            attack=RawAnimation.begin().thenPlay(prefix+"attack");
        }
        @Override protected void registerGoals(){
            goalSelector.addGoal(0,new FloatGoal(this));
            goalSelector.addGoal(2,new MeleeAttackGoal(this,1.0,true));
            goalSelector.addGoal(5,new WaterAvoidingRandomStrollGoal(this,.8));
            targetSelector.addGoal(1,new NearestAttackableTargetGoal<>(this,Player.class,true));
        }
        @Override public boolean doHurtTarget(Entity target){
            if (!level().isClientSide) triggerAnim("motion","attack");
            return super.doHurtTarget(target);
        }
        @Override public void registerControllers(AnimatableManager.ControllerRegistrar controllers){
            controllers.add(new AnimationController<Creature>(this,"motion",3,
                state -> state.setAndContinue(state.isMoving()?walk:idle)).triggerableAnim("attack",attack));
        }
        @Override public AnimatableInstanceCache getAnimatableInstanceCache(){return cache;}
    }
}
