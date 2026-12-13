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
                add("mk_tree_0509a0785d", 1.3f, 2.4f, 46, 7, 0.2, 8);
        add("mk_tree_dc8639df37", 1.378f, 2.544f, 64, 9, 0.21, 16);
        add("mk_tree_10b6656e98", 1.456f, 2.688f, 83, 11, 0.188, 24);
        add("mk_tree_1c9c0d7e5b", 1.794f, 3.312f, 165, 15, 0.2, 96);
        add("mk_tree_3f27050653", 1.2f, 1.8f, 44, 10, 0.18, 11);
        add("mk_tree_d2c456b96a", 1.272f, 1.908f, 62, 12, 0.189, 22);
        add("mk_tree_7011cbc2ac", 1.344f, 2.016f, 80, 14, 0.169, 33);
        add("mk_tree_db81776b92", 1.656f, 2.484f, 160, 20, 0.18, 132);
        add("mk_tree_879cc2ce23", 1.1f, 1.2f, 52, 9, 0.26, 13);
        add("mk_tree_09639f67af", 1.166f, 1.272f, 72, 11, 0.273, 26);
        add("mk_tree_93d9dfc576", 1.232f, 1.344f, 93, 13, 0.244, 39);
        add("mk_tree_183e6a8267", 1.518f, 1.656f, 186, 19, 0.26, 156);
        add("mk_tree_c17a33ec3a", 0.9f, 1.4f, 45, 6, 0.22, 13);
        add("mk_tree_297ea56714", 0.954f, 1.484f, 63, 7, 0.231, 26);
        add("mk_tree_c0a22d8527", 1.008f, 1.568f, 81, 9, 0.207, 39);
        add("mk_tree_02c726e770", 1.242f, 1.932f, 162, 13, 0.22, 156);
        add("mk_tree_47198670f8", 1.3f, 2.4f, 157, 16, 0.18, 33);
        add("mk_tree_b565eba604", 1.378f, 2.544f, 220, 20, 0.189, 66);
        add("mk_tree_a5da43fef8", 1.456f, 2.688f, 282, 24, 0.169, 99);
        add("mk_tree_9fab6d9733", 1.794f, 3.312f, 565, 34, 0.18, 396);
        add("mk_tree_92f3d3569d", 1.4f, 1.6f, 163, 17, 0.3, 42);
        add("mk_tree_f9a3b7bad1", 1.484f, 1.696f, 228, 20, 0.315, 84);
        add("mk_tree_516921948b", 1.568f, 1.792f, 293, 24, 0.282, 126);
        add("mk_tree_e0f01b7a90", 1.932f, 2.208f, 587, 35, 0.3, 504);
        add("mk_wolf_78407f15de", 1.3f, 2.5f, 195, 20, 0.18, 45);
        add("mk_wolf_9a067fa22b", 1.378f, 2.65f, 273, 24, 0.189, 90);
        add("mk_wolf_edd83829a5", 1.456f, 2.8f, 351, 29, 0.169, 135);
        add("mk_wolf_2962746b58", 1.794f, 3.45f, 701, 43, 0.18, 540);
        add("mk_tree_f54d4ed743", 1.3f, 2.5f, 230, 23, 0.18, 53);
        add("mk_tree_0e97c735f0", 1.378f, 2.65f, 321, 27, 0.189, 106);
        add("mk_tree_84fd7b3507", 1.456f, 2.8f, 413, 33, 0.169, 159);
        add("mk_tree_b64bffae46", 1.794f, 3.45f, 827, 48, 0.18, 636);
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
