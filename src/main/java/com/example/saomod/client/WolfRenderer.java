package com.example.saomod.client;

import com.example.saomod.SaoMod;
import com.example.saomod.entity.FieldMobEntity;
import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.vertex.PoseStack;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.HoglinModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.model.RabbitModel;
import net.minecraft.client.model.WolfModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

/**
 * fix279: supplied-sheet monster renderer (wolves / boars / rabbits /
 * kobold warrior). The PNG files are byte-identical copies of the
 * user-supplied sheets, never recoloured, resized or repainted (no
 * added eyes). Sheets use vanilla texture layouts (wolf 64x32,
 * rabbit 64x32, hoglin 128x64, player skin 64x64), so the exact
 * vanilla body-layer geometry is baked and wrapped in a generic
 * model that animates parts by name; only supplied pixels show.
 * Until the texture ZIP is uploaded a plain snow texture is drawn
 * instead of purple-black.
 */
public class WolfRenderer extends
        LivingEntityRenderer<FieldMobEntity, WolfRenderer.SheetModel> {

    private static final ResourceLocation FALLBACK_TEXTURE =
            new ResourceLocation("minecraft", "textures/block/snow.png");

    private final FieldMobEntity.Kind kind;
    private Boolean sheetPresent;

    public WolfRenderer(EntityRendererProvider.Context context,
                        FieldMobEntity.Kind kind) {
        super(context, new SheetModel(context, kind), shadow(kind));
        this.kind = kind;
    }

    private static float shadow(FieldMobEntity.Kind kind) {
        return switch (kind) {
            case RED_FANG_RUGUL, GRADO_FOREST_TYRANT -> 0.85F;
            case HORN_RABBIT, SNOW_RABBIT, BLADE_RABBIT,
                    GOLDEN_RABBIT -> 0.4F;
            case KOBOLD_WARRIOR -> 0.55F;
            default -> 0.65F;
        };
    }

    @Override
    public ResourceLocation getTextureLocation(FieldMobEntity entity) {
        return sheetPresent()
                ? new ResourceLocation(SaoMod.MOD_ID,
                        "textures/entity/" + kind.id() + ".png")
                : FALLBACK_TEXTURE;
    }

    private int expectedWidth() {
        return switch (kind) {
            case FRENZY_BOAR, FLAME_BOAR, ARMORED_BOAR,
                    GRADO_FOREST_TYRANT -> 128;
            default -> 64;
        };
    }

    /** True once the supplied sheet (not an older texture) is in jar. */
    private boolean sheetPresent() {
        if (sheetPresent == null) {
            sheetPresent = false;
            try {
                var resource = Minecraft.getInstance()
                        .getResourceManager()
                        .getResource(new ResourceLocation(SaoMod.MOD_ID,
                                "textures/entity/" + kind.id() + ".png"));
                if (resource.isPresent()) {
                    try (var in = resource.get().open();
                         NativeImage image = NativeImage.read(in)) {
                        sheetPresent = image.getWidth()
                                == expectedWidth();
                    }
                }
            } catch (Exception ignored) {
                sheetPresent = false;
            }
        }
        return sheetPresent;
    }

    @Override
    protected void scale(FieldMobEntity entity, PoseStack pose,
                         float partialTick) {
        float s = switch (kind) {
            case NIGHT_WOLF -> 1.05F;
            case FROST_WOLF -> 1.10F;
            case RED_FANG_RUGUL -> 1.35F;
            case GRADO_FOREST_TYRANT -> 1.30F;
            case ARMORED_BOAR -> 1.08F;
            case BLADE_RABBIT -> 1.10F;
            case KOBOLD_WARRIOR -> 0.95F;
            default -> 1.0F;
        };
        pose.scale(s, s, s);
    }

    /** Vanilla body layer wrapped with name-based animation. */
    public static class SheetModel extends EntityModel<FieldMobEntity> {
        private final ModelPart root;
        private final Map<String, ModelPart> parts = new HashMap<>();
        private final FieldMobEntity.Kind kind;

        SheetModel(EntityRendererProvider.Context context,
                   FieldMobEntity.Kind kind) {
            this.kind = kind;
            // Humanoid/Player createBodyLayer are not public in
            // vanilla; bake the registered player layer instead.
            this.root = kind == FieldMobEntity.Kind.KOBOLD_WARRIOR
                    ? context.bakeLayer(ModelLayers.PLAYER)
                    : (switch (kind) {
                        case FRENZY_BOAR, FLAME_BOAR, ARMORED_BOAR,
                                GRADO_FOREST_TYRANT ->
                                HoglinModel.createBodyLayer();
                        case HORN_RABBIT, SNOW_RABBIT, BLADE_RABBIT,
                                GOLDEN_RABBIT ->
                                RabbitModel.createBodyLayer();
                        default -> WolfModel.createBodyLayer();
                    }).bakeRoot();
            collect(root);
        }

        // ModelPart.children is private in vanilla; walk the known
        // part names of the wolf / rabbit / hoglin / player layers
        // via hasChild/getChild instead.
        private static final String[] PART_NAMES = {
                "head", "real_head", "hat", "body", "jacket", "tail",
                "mane", "nose", "right_arm", "left_arm",
                "right_sleeve", "left_sleeve", "right_leg", "left_leg",
                "right_pants", "left_pants", "right_front_leg",
                "left_front_leg", "right_hind_leg", "left_hind_leg",
                "right_ear", "left_ear", "ear_right", "ear_left"};

        private void collect(ModelPart part) {
            for (String name : PART_NAMES) {
                if (part.hasChild(name)) {
                    ModelPart child = part.getChild(name);
                    parts.putIfAbsent(name, child);
                    collect(child);
                }
            }
        }

        @Override
        public void setupAnim(FieldMobEntity entity, float limbSwing,
                              float limbSwingAmount, float ageInTicks,
                              float netHeadYaw, float headPitch) {
            float swing = Mth.cos(limbSwing * 0.6662F)
                    * 1.4F * limbSwingAmount;
            float attack = entity.getAttackTicks() > 0
                    ? Mth.sin((FieldMobEntity.ATTACK_TICKS
                            - entity.getAttackTicks())
                            / (float) FieldMobEntity.ATTACK_TICKS
                            * Mth.PI)
                    : 0.0F;
            parts.forEach((name, part) -> {
                String n = name.toLowerCase();
                if (n.contains("leg") || n.contains("arm")) {
                    boolean left = n.contains("left")
                            || n.startsWith("l_") || n.endsWith("_l");
                    boolean front = n.contains("front")
                            || n.contains("arm");
                    part.xRot = ((left == front) ? swing : -swing)
                            - (n.contains("arm") ? attack * 1.6F : 0.0F);
                } else if (n.equals("head") || n.equals("real_head")) {
                    part.xRot = headPitch * Mth.DEG_TO_RAD
                            + attack * 0.5F;
                    part.yRot = netHeadYaw * Mth.DEG_TO_RAD;
                } else if (n.contains("ear")) {
                    part.xRot = -0.1F + Mth.sin(ageInTicks * 0.1F)
                            * 0.05F;
                } else if (n.contains("tail")) {
                    part.yRot = Mth.sin(ageInTicks * 0.15F) * 0.3F;
                }
            });
            // Hoglin head is a child group; keep its base pose and
            // add the attack dip on top via the head entry above.
            if (kind == FieldMobEntity.Kind.KOBOLD_WARRIOR) {
                ModelPart rightArm = parts.get("right_arm");
                if (rightArm != null) {
                    rightArm.xRot -= attack * 1.2F;
                }
            }
        }

        @Override
        public void renderToBuffer(PoseStack pose,
                com.mojang.blaze3d.vertex.VertexConsumer buffer,
                int packedLight, int packedOverlay,
                float red, float green, float blue, float alpha) {
            root.render(pose, buffer, packedLight, packedOverlay,
                    red, green, blue, alpha);
        }
    }
}
