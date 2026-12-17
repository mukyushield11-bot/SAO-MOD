package com.example.saomod.client;

import java.util.EnumMap;
import java.util.Map;
import net.minecraft.resources.ResourceLocation;
import com.example.saomod.SaoMod;
import com.example.saomod.entity.LeopardEntity;
import com.example.saomod.entity.LeopardVariant;
import software.bernie.geckolib.model.GeoModel;

/** fix536: per-variant geo/animation/texture, assets unmodified. */
public class LeopardModel extends GeoModel<LeopardEntity> {
    private static final Map<LeopardVariant, ResourceLocation> MODELS =
            new EnumMap<>(LeopardVariant.class);
    private static final Map<LeopardVariant, ResourceLocation> ANIMATIONS =
            new EnumMap<>(LeopardVariant.class);
    private static final Map<LeopardVariant, ResourceLocation> TEXTURES =
            new EnumMap<>(LeopardVariant.class);
    static {
        for (LeopardVariant v : LeopardVariant.values()) {
            MODELS.put(v, new ResourceLocation(SaoMod.MOD_ID,
                    "geo/entity/" + v.id + ".geo.json"));
            ANIMATIONS.put(v, new ResourceLocation(SaoMod.MOD_ID,
                    "animations/entity/" + v.id + ".animation.json"));
            TEXTURES.put(v, new ResourceLocation(SaoMod.MOD_ID,
                    "textures/entity/" + v.id + ".png"));
        }
    }
    @Override public ResourceLocation getModelResource(LeopardEntity entity) {
        return MODELS.get(entity.variant());
    }
    @Override public ResourceLocation getTextureResource(LeopardEntity entity) {
        return TEXTURES.get(entity.variant());
    }
    @Override public ResourceLocation getAnimationResource(LeopardEntity entity) {
        return ANIMATIONS.get(entity.variant());
    }
}
