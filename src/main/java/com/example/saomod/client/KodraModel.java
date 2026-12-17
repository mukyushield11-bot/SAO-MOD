package com.example.saomod.client;

import java.util.EnumMap;
import java.util.Map;
import net.minecraft.resources.ResourceLocation;
import com.example.saomod.SaoMod;
import com.example.saomod.entity.KodraEntity;
import com.example.saomod.entity.KodraVariant;
import software.bernie.geckolib.model.GeoModel;

public class KodraModel extends GeoModel<KodraEntity> {
    private static final ResourceLocation ANIMATION = new ResourceLocation(SaoMod.MOD_ID, "animations/entity/kodra.animation.json");
    private static final Map<KodraVariant, ResourceLocation> MODELS = new EnumMap<>(KodraVariant.class);
    private static final Map<KodraVariant, ResourceLocation> TEXTURES = new EnumMap<>(KodraVariant.class);
    static {
        for (KodraVariant v : KodraVariant.values()) {
            MODELS.put(v,new ResourceLocation(SaoMod.MOD_ID,"geo/entity/"+v.id+".geo.json"));
            TEXTURES.put(v,new ResourceLocation(SaoMod.MOD_ID,"textures/entity/"+v.id+".png"));
        }
    }
    @Override public ResourceLocation getModelResource(KodraEntity entity) { return MODELS.get(entity.variant()); }
    @Override public ResourceLocation getTextureResource(KodraEntity entity) { return TEXTURES.get(entity.variant()); }
    @Override public ResourceLocation getAnimationResource(KodraEntity entity) { return ANIMATION; }
}
