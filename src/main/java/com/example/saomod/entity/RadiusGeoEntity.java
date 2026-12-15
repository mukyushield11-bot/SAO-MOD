package com.example.saomod.entity;

import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.level.Level;
import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.core.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.core.animation.AnimatableManager;
import software.bernie.geckolib.core.animation.AnimationController;
import software.bernie.geckolib.core.animation.RawAnimation;
import software.bernie.geckolib.util.GeckoLibUtil;

/**
 * GeckoLib-model Radius (saomod:radius), built from the four
 * approved view images (geo/entity/radius.geo.json). All AI and
 * the seven skills are inherited from RadiusBossEntity; this
 * class only adds GeckoLib animation driven by the synced state.
 * The KitMobs Radius (mk_wolf_db5360c531) and the baked-mesh
 * an_incarnate_of_the_radius are untouched.
 */
public class RadiusGeoEntity extends RadiusBossEntity implements GeoEntity {

    private final AnimatableInstanceCache cache =
            GeckoLibUtil.createInstanceCache(this);

    private static final RawAnimation IDLE = RawAnimation.begin()
            .thenLoop("animation.radius.idle");
    private static final RawAnimation COMBO1 = RawAnimation.begin()
            .thenPlay("animation.radius.combo1");
    private static final RawAnimation COMBO2 = RawAnimation.begin()
            .thenPlay("animation.radius.combo2");
    private static final RawAnimation COMBO3 = RawAnimation.begin()
            .thenPlay("animation.radius.combo3");
    private static final RawAnimation RECOVERY = RawAnimation.begin()
            .thenLoop("animation.radius.recovery");
    private static final RawAnimation EYE_LASER = RawAnimation.begin()
            .thenLoop("animation.radius.eye_laser");
    private static final RawAnimation BRANCH_STAB = RawAnimation.begin()
            .thenPlay("animation.radius.branch_stab");

    public RadiusGeoEntity(EntityType<? extends Monster> type, Level level) {
        super(type, level);
    }

    @Override
    public void registerControllers(
            AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new AnimationController<RadiusGeoEntity>(
                this, "motion", 3, state -> {
                    float age = stateAge(0.0F);
                    RawAnimation anim = switch (getState()) {
                        case STATE_COMBO -> age < 20 ? COMBO1
                                : age < 38 ? COMBO2 : COMBO3;
                        case STATE_HEAL -> RECOVERY;
                        case STATE_LASER -> EYE_LASER;
                        case STATE_BRANCH -> BRANCH_STAB;
                        default -> IDLE;
                    };
                    return state.setAndContinue(anim);
                }));
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return cache;
    }
}
