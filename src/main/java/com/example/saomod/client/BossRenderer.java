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
            case XRPHAN, SKULL_REAPER, ABYSSAL_HORROR -> 2.0F;
            case INCARNATE -> 2.5F;
            case FATAL_SCYTHE, GLEAM_EYES, KAGACHI, SWORD_GOLEM -> 1.5F;
            case ILLFANG, NICHOLAS -> 1.0F;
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
            case XRPHAN -> 1.45F;        // ~2.7 blocks tall, ~8 long
            case ILLFANG -> 1.1F;        // ~2.6 tall (hitbox 2.6)
            case FATAL_SCYTHE -> 1.6F;   // ~4.0 tall (hitbox 4.0)
            case INCARNATE -> 2.2F;      // ~6.0 tall (hitbox 6.0)
            case SKULL_REAPER -> 1.8F;   // ~2.3 tall, ~8.8 long (hitbox 3.0)
            case GLEAM_EYES -> 1.35F;    // ~3.5 tall (hitbox 3.5)
            case NICHOLAS -> 1.15F;      // ~3.0 tall (hitbox 3.0)
            case KAGACHI -> 1.4F;        // ~3.5 tall (hitbox 3.5)
            case ABYSSAL_HORROR -> 1.7F; // ~4.0 tall (hitbox 4.0)
            case SWORD_GOLEM -> 1.65F;   // ~5.0 tall (hitbox 5.0)
        };
        poseStack.scale(s, s, s);
    }
}
