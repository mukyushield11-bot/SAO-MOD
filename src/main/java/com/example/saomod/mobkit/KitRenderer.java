package com.example.saomod.mobkit;

import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import software.bernie.geckolib.model.GeoModel;
import software.bernie.geckolib.renderer.GeoEntityRenderer;
import software.bernie.geckolib.renderer.layer.AutoGlowingGeoLayer;
import com.example.saomod.mobkit.KitMobs.Creature;

@Mod.EventBusSubscriber(modid="saomod",bus=Mod.EventBusSubscriber.Bus.MOD,value=Dist.CLIENT)
public class KitRenderer extends GeoEntityRenderer<Creature> {
    public KitRenderer(EntityRendererProvider.Context context){
        super(context,new Model());
        addRenderLayer(new AutoGlowingGeoLayer<>(this));
    }
    @SubscribeEvent public static void register(EntityRenderersEvent.RegisterRenderers e){
        for (var s:KitMobs.ALL) e.registerEntityRenderer(s.type().get(),KitRenderer::new);
    }
    static class Model extends GeoModel<Creature>{
        @Override public ResourceLocation getModelResource(Creature mob){
            return new ResourceLocation("saomod","geo/"+mob.id+".geo.json");
        }
        @Override public ResourceLocation getTextureResource(Creature mob){
            return new ResourceLocation("saomod","textures/entity/"+mob.id+".png");
        }
        @Override public ResourceLocation getAnimationResource(Creature mob){
            return new ResourceLocation("saomod","animations/"+mob.id+".animation.json");
        }
    }
}
