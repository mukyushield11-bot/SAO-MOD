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
                add("mk_wolf_82750f82fe", 0.65f, 1.95f, 34, 5, 0.27, 8);
        add("mk_wolf_c92ca6c45a", 0.689f, 2.067f, 46, 6, 0.284, 16);
        add("mk_wolf_e40dcf0a39", 0.728f, 2.184f, 58, 8, 0.254, 24);
        add("mk_wolf_634c7921eb", 1.95f, 5.85f, 116, 11, 0.27, 96);
        add("mk_wolf_f50034bf67", 0.75f, 1.9f, 66, 8, 0.21, 13);
        add("mk_wolf_f136c2fe79", 0.795f, 2.014f, 90, 10, 0.221, 26);
        add("mk_wolf_e2aa7c11a2", 0.84f, 2.128f, 113, 12, 0.197, 39);
        add("mk_wolf_4d77be5a35", 2.25f, 5.7f, 226, 17, 0.21, 156);
        add("mk_knight_ba95f47c43", 0.65f, 1.95f, 67, 8, 0.28, 14);
        add("mk_knight_dbd0520b7d", 0.689f, 2.067f, 91, 10, 0.294, 28);
        add("mk_knight_bcd263169d", 0.728f, 2.184f, 114, 12, 0.263, 42);
        add("mk_knight_f95f322b67", 1.95f, 5.85f, 228, 18, 0.28, 168);
        add("mk_wolf_34235b5176", 0.7f, 0.95f, 80, 9, 0.34, 19);
        add("mk_wolf_a731de326c", 0.742f, 1.007f, 107, 11, 0.357, 38);
        add("mk_wolf_c3c4a8e226", 0.784f, 1.064f, 135, 13, 0.32, 57);
        add("mk_wolf_6de45b178b", 2.1f, 2.85f, 271, 19, 0.34, 228);
        add("mk_wolf_a9b9f1f7b0", 0.7f, 1.95f, 94, 10, 0.22, 19);
        add("mk_wolf_237122d415", 0.742f, 2.067f, 126, 12, 0.231, 38);
        add("mk_wolf_ce2dfed22f", 0.784f, 2.184f, 159, 15, 0.207, 57);
        add("mk_wolf_970e1c3ddb", 2.1f, 5.85f, 318, 21, 0.22, 228);
        add("mk_wolf_6f2c6bac7c", 0.7f, 1.95f, 98, 11, 0.24, 21);
        add("mk_wolf_48dbdede79", 0.742f, 2.067f, 132, 13, 0.252, 42);
        add("mk_wolf_ae50b205b9", 0.784f, 2.184f, 166, 15, 0.226, 63);
        add("mk_wolf_eecc3d2c1a", 2.1f, 5.85f, 332, 22, 0.24, 252);
        add("mk_knight_bb81ab94f4", 0.8f, 0.85f, 108, 12, 0.3, 24);
        add("mk_knight_0ea1de6ce8", 0.848f, 0.901f, 145, 14, 0.315, 48);
        add("mk_knight_b9682283dd", 0.896f, 0.952f, 183, 17, 0.282, 72);
        add("mk_knight_b23c49814e", 2.4f, 2.55f, 366, 25, 0.3, 288);
        add("mk_knight_844ef24d1a", 0.85f, 2.0f, 126, 12, 0.22, 24);
        add("mk_knight_debab30fdb", 0.901f, 2.12f, 170, 14, 0.231, 48);
        add("mk_knight_94d7c208a2", 0.952f, 2.24f, 214, 17, 0.207, 72);
        add("mk_knight_2087436c8b", 2.55f, 6.0f, 427, 25, 0.22, 288);
        add("mk_wolf_aafe985fa0", 0.7f, 1.95f, 121, 12, 0.24, 24);
        add("mk_wolf_76d33e8dc3", 0.742f, 2.067f, 164, 14, 0.252, 48);
        add("mk_wolf_e9d2b09d6c", 0.784f, 2.184f, 206, 18, 0.226, 72);
        add("mk_wolf_a7a3d93b39", 2.1f, 5.85f, 412, 25, 0.24, 288);
        add("mk_knight_9aaec27c13", 0.8f, 2.05f, 148, 15, 0.25, 28);
        add("mk_knight_4148b9bf9a", 0.848f, 2.173f, 200, 18, 0.263, 56);
        add("mk_knight_a118689a74", 0.896f, 2.296f, 252, 21, 0.235, 84);
        add("mk_knight_ef4f347576", 2.4f, 6.15f, 505, 31, 0.25, 336);
        add("mk_wolf_a12e0271a3", 0.75f, 2.0f, 149, 14, 0.26, 30);
        add("mk_wolf_ac53688e10", 0.795f, 2.12f, 201, 17, 0.273, 60);
        add("mk_wolf_0b0ee7f7a0", 0.84f, 2.24f, 253, 20, 0.244, 90);
        add("mk_wolf_99f63b93d7", 2.25f, 6.0f, 506, 29, 0.26, 360);
        add("mk_knight_319bd3776a", 0.7f, 1.0f, 160, 16, 0.36, 34);
        add("mk_knight_d8c13e2b7c", 0.742f, 1.06f, 215, 19, 0.378, 68);
        add("mk_knight_396244dab6", 0.784f, 1.12f, 271, 23, 0.338, 102);
        add("mk_knight_ba71541f10", 2.1f, 3.0f, 543, 33, 0.36, 408);
        add("mk_wolf_7b2e55a217", 0.72f, 1.95f, 166, 16, 0.23, 34);
        add("mk_wolf_67632c274a", 0.763f, 2.067f, 224, 19, 0.242, 68);
        add("mk_wolf_8c659e6df0", 0.806f, 2.184f, 282, 23, 0.216, 102);
        add("mk_wolf_0b499ff485", 2.16f, 5.85f, 563, 33, 0.23, 408);
        add("mk_dragon_1c01026513", 0.8f, 2.05f, 182, 17, 0.27, 35);
        add("mk_dragon_69a4fac03a", 0.848f, 2.173f, 246, 20, 0.284, 70);
        add("mk_dragon_7c09e6b27b", 0.896f, 2.296f, 310, 25, 0.254, 105);
        add("mk_dragon_e646c505a3", 2.4f, 6.15f, 620, 36, 0.27, 420);
        add("mk_knight_923f5fc413", 0.7f, 1.98f, 206, 19, 0.29, 41);
        add("mk_knight_383d950aa7", 0.742f, 2.099f, 278, 23, 0.304, 82);
        add("mk_knight_c78d5a2d37", 0.784f, 2.218f, 350, 27, 0.273, 123);
        add("mk_knight_5b62a92cca", 2.1f, 5.94f, 699, 40, 0.29, 492);
        add("mk_knight_e432fb4934", 0.55f, 0.7f, 183, 16, 0.36, 42);
        add("mk_knight_9b9ce03f7e", 0.583f, 0.742f, 247, 19, 0.378, 84);
        add("mk_knight_4fc5c5dbe2", 0.616f, 0.784f, 311, 23, 0.338, 126);
        add("mk_knight_f407328b7e", 1.65f, 2.1f, 622, 34, 0.36, 504);
        add("mk_knight_52414ea1af", 0.65f, 1.95f, 201, 18, 0.28, 42);
        add("mk_knight_efda71443f", 0.689f, 2.067f, 271, 22, 0.294, 84);
        add("mk_knight_464015a66e", 0.728f, 2.184f, 341, 26, 0.263, 126);
        add("mk_knight_747ad8acb2", 1.95f, 5.85f, 683, 38, 0.28, 504);
        add("mk_knight_5e00dfb471", 0.85f, 1.85f, 216, 18, 0.34, 43);
        add("mk_knight_22d3b3eb10", 0.901f, 1.961f, 292, 22, 0.357, 86);
        add("mk_knight_95332b23a0", 0.952f, 2.072f, 367, 26, 0.32, 129);
        add("mk_knight_33b5356d3b", 2.55f, 5.55f, 734, 38, 0.34, 516);
        add("mk_knight_9837d10b53", 0.95f, 2.6f, 238, 20, 0.33, 43);
        add("mk_knight_eaa0ff262b", 1.007f, 2.756f, 321, 24, 0.347, 86);
        add("mk_knight_0ab7335e0a", 1.064f, 2.912f, 405, 29, 0.31, 129);
        add("mk_knight_1a61025c1d", 2.85f, 7.8f, 809, 43, 0.33, 516);
        add("mk_knight_e0a95d2716", 0.85f, 1.95f, 233, 21, 0.26, 44);
        add("mk_knight_f16dfb01db", 0.901f, 2.067f, 315, 26, 0.273, 88);
        add("mk_knight_5745fd5816", 0.952f, 2.184f, 396, 31, 0.244, 132);
        add("mk_knight_50a415bb3b", 2.55f, 5.85f, 793, 45, 0.26, 528);
        add("mk_knight_4d6911bac4", 0.75f, 1.95f, 225, 18, 0.25, 45);
        add("mk_knight_17dda7895f", 0.795f, 2.067f, 303, 22, 0.263, 90);
        add("mk_knight_135e2013b2", 0.84f, 2.184f, 382, 27, 0.235, 135);
        add("mk_knight_c2e09d2899", 2.25f, 5.85f, 764, 39, 0.25, 540);
        add("mk_wolf_8907ef9d0a", 0.8f, 2.1f, 250, 23, 0.25, 45);
        add("mk_wolf_1a4cc5130b", 0.848f, 2.226f, 338, 27, 0.263, 90);
        add("mk_wolf_595c1d0442", 0.896f, 2.352f, 426, 33, 0.235, 135);
        add("mk_wolf_87b0a2b740", 2.4f, 6.3f, 851, 47, 0.25, 540);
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
