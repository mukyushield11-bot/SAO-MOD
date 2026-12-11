package com.example.saomod.client;

import com.example.saomod.SaoMod;
import com.example.saomod.client.model.BossModel;
import com.example.saomod.entity.BossEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.resources.ResourceLocation;

/**
 * Boss renderer: one instance per boss kind, each with its custom
 * {@link BossModel}. Scale is chosen so the model's visual height roughly
 * matches the entity hitbox height (model feet at y=24, see BossModel);
 * long bosses (wyrm, skull reaper) intentionally extend past the hitbox.
 */
public class BossRenderer extends MobRenderer<BossEntity, BossModel> {

    private final BossEntity.Kind kind;

    public BossRenderer(EntityRendererProvider.Context context, BossEntity.Kind kind) {
        super(context, new BossModel(kind), shadowRadius(kind));
        this.kind = kind;
    }

    private static float shadowRadius(BossEntity.Kind kind) {
        return switch (kind) {
            case ABYSSAL_HORROR -> 3.2F;
            case INCARNATE -> 3.0F;
            case XRPHAN, SKULL_REAPER -> 2.6F;
            case FATAL_SCYTHE, GLEAM_EYES, KAGACHI, SWORD_GOLEM -> 2.1F;
            case ILLFANG, NICHOLAS -> 1.4F;
        };
    }

    @Override
    public ResourceLocation getTextureLocation(BossEntity entity) {
        return new ResourceLocation(SaoMod.MOD_ID,
                "textures/entity/" + BossEntity.bossId(entity.kind()) + ".png");
    }

    @Override
    protected void scale(BossEntity entity, PoseStack poseStack, float partialTickTime) {
        float s = switch (kind) {
            case XRPHAN -> 1.9F;         // fix8 bigger: ~3.6 tall, ~10.5 long
            case ILLFANG -> 1.45F;       // ~3.4 tall (hitbox 3.4)
            case FATAL_SCYTHE -> 2.2F;   // ~5.4 tall (hitbox 5.4)
            case INCARNATE -> 2.7F;      // ~7.2 tall (hitbox 7.2)
            case SKULL_REAPER -> 2.3F;   // ~2.9 tall, ~11 long (hitbox 3.8)
            case GLEAM_EYES -> 1.75F;    // ~4.5 tall (hitbox 4.5)
            case NICHOLAS -> 1.45F;      // ~3.8 tall (hitbox 3.8)
            case KAGACHI -> 1.8F;        // ~4.5 tall (hitbox 4.5)
            case ABYSSAL_HORROR -> 2.6F; // ~5.9 tall (hitbox 5.6), much wider
            case SWORD_GOLEM -> 2.1F;    // ~6.4 tall (hitbox 6.4)
        };
        poseStack.scale(s, s, s);
    }
}
