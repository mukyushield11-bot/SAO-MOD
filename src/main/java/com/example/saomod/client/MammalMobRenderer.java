package com.example.saomod.client;

import com.example.saomod.SaoMod;
import com.example.saomod.entity.MammalMobEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

/**
 * fix291: 獣・哺乳類 renderer. The supplied 64x64 textures are
 * fur-pattern sheets (opaque rows 0-47) used byte-identical,
 * never altered and with no added eyes, so a code-built
 * quadruped model (wolf / boar / rabbit proportions by the
 * manifest template_kind) samples the fur area. Until the
 * texture ZIP is uploaded a plain snow texture is drawn
 * instead of purple-black.
 */
public class MammalMobRenderer extends
        LivingEntityRenderer<MammalMobEntity,
                MammalMobRenderer.MammalModel> {

    private static final ResourceLocation FALLBACK_TEXTURE =
            new ResourceLocation("minecraft", "textures/block/snow.png");

    private final MammalMobEntity.Kind kind;
    private final ResourceLocation texture;
    private Boolean texturePresent;

    public MammalMobRenderer(EntityRendererProvider.Context context,
                             MammalMobEntity.Kind kind) {
        super(context, new MammalModel(kind),
                (switch (kind.template()) {
                    case BOAR -> 0.75F;
                    case RABBIT -> 0.4F;
                    default -> 0.65F;
                }) * kind.scale());
        this.kind = kind;
        this.texture = new ResourceLocation(SaoMod.MOD_ID,
                "textures/entity/" + kind.id() + ".png");
    }

    @Override
    public ResourceLocation getTextureLocation(MammalMobEntity entity) {
        if (texturePresent == null) {
            texturePresent = Minecraft.getInstance().getResourceManager()
                    .getResource(texture).isPresent();
        }
        return texturePresent ? texture : FALLBACK_TEXTURE;
    }

    @Override
    protected void scale(MammalMobEntity entity, PoseStack pose,
                         float partialTick) {
        float s = kind.scale();
        if (s != 1.0F) {
            pose.scale(s, s, s);
        }
    }

    /** Quadruped model; all UVs stay in the opaque fur rows. */
    public static class MammalModel
            extends EntityModel<MammalMobEntity> {
        private final ModelPart root;
        private final ModelPart head;
        private final ModelPart tail;
        private final ModelPart earRight;
        private final ModelPart earLeft;
        private final ModelPart legRightFront;
        private final ModelPart legLeftFront;
        private final ModelPart legRightHind;
        private final ModelPart legLeftHind;

        MammalModel(MammalMobEntity.Kind kind) {
            MeshDefinition mesh = new MeshDefinition();
            PartDefinition rootDef = mesh.getRoot();
            boolean boar = kind.template()
                    == MammalMobEntity.Template.BOAR;
            boolean rabbit = kind.template()
                    == MammalMobEntity.Template.RABBIT;
            // Body (front is -Z, ground is y=24).
            if (boar) {
                rootDef.addOrReplaceChild("body", CubeListBuilder.create()
                        .texOffs(0, 0).addBox(-5.5F, 10.0F, -8.0F,
                                11.0F, 9.0F, 16.0F),
                        PartPose.ZERO);
            } else if (rabbit) {
                rootDef.addOrReplaceChild("body", CubeListBuilder.create()
                        .texOffs(0, 0).addBox(-3.5F, 14.0F, -5.0F,
                                7.0F, 7.0F, 10.0F),
                        PartPose.ZERO);
            } else {
                rootDef.addOrReplaceChild("body", CubeListBuilder.create()
                        .texOffs(0, 0).addBox(-4.5F, 11.0F, -7.0F,
                                9.0F, 8.0F, 14.0F),
                        PartPose.ZERO);
            }
            // Head with snout and ears.
            PartDefinition headDef = rootDef.addOrReplaceChild("head",
                    CubeListBuilder.create(), PartPose.offset(0.0F,
                            boar ? 12.0F : rabbit ? 15.0F : 13.0F,
                            boar ? -8.0F : rabbit ? -5.0F : -7.0F));
            if (boar) {
                headDef.addOrReplaceChild("skull", CubeListBuilder.create()
                        .texOffs(0, 24).addBox(-4.0F, -4.0F, -6.0F,
                                8.0F, 8.0F, 6.0F), PartPose.ZERO);
                headDef.addOrReplaceChild("snout", CubeListBuilder.create()
                        .texOffs(32, 24).addBox(-2.5F, 0.0F, -9.0F,
                                5.0F, 4.0F, 3.0F), PartPose.ZERO);
            } else if (rabbit) {
                headDef.addOrReplaceChild("skull", CubeListBuilder.create()
                        .texOffs(0, 24).addBox(-3.0F, -3.0F, -5.0F,
                                6.0F, 6.0F, 5.0F), PartPose.ZERO);
                headDef.addOrReplaceChild("snout", CubeListBuilder.create()
                        .texOffs(32, 24).addBox(-1.5F, 0.0F, -7.0F,
                                3.0F, 2.5F, 2.0F), PartPose.ZERO);
            } else {
                headDef.addOrReplaceChild("skull", CubeListBuilder.create()
                        .texOffs(0, 24).addBox(-3.5F, -4.0F, -7.0F,
                                7.0F, 7.0F, 7.0F), PartPose.ZERO);
                headDef.addOrReplaceChild("snout", CubeListBuilder.create()
                        .texOffs(32, 24).addBox(-2.0F, -1.0F, -10.0F,
                                4.0F, 3.0F, 3.0F), PartPose.ZERO);
            }
            float earH = rabbit ? 8.0F : 3.0F;
            float earY = rabbit ? -11.0F : boar ? -7.0F : -7.0F;
            headDef.addOrReplaceChild("ear_right", CubeListBuilder.create()
                    .texOffs(48, 0).addBox(-3.0F, earY, -2.0F,
                            2.0F, earH, 1.0F), PartPose.ZERO);
            headDef.addOrReplaceChild("ear_left", CubeListBuilder.create()
                    .texOffs(48, 0).addBox(1.0F, earY, -2.0F,
                            2.0F, earH, 1.0F), PartPose.ZERO);
            // Tail.
            PartDefinition tailDef = rootDef.addOrReplaceChild("tail",
                    CubeListBuilder.create(), PartPose.offset(0.0F,
                            boar ? 11.0F : rabbit ? 15.0F : 12.0F,
                            boar ? 8.0F : rabbit ? 5.0F : 7.0F));
            if (rabbit) {
                tailDef.addOrReplaceChild("tail_box",
                        CubeListBuilder.create().texOffs(48, 12)
                                .addBox(-2.0F, -2.0F, 0.0F,
                                        4.0F, 4.0F, 3.0F),
                        PartPose.ZERO);
            } else {
                tailDef.addOrReplaceChild("tail_box",
                        CubeListBuilder.create().texOffs(48, 12)
                                .addBox(-1.5F, 0.0F, 0.0F, 3.0F, 3.0F,
                                        boar ? 5.0F : 8.0F),
                        PartPose.ZERO);
            }
            // Legs (pivot at the top so they swing).
            float legTop = boar ? 19.0F : rabbit ? 20.0F : 19.0F;
            float legLen = 24.0F - legTop;
            float legW = boar ? 3.5F : rabbit ? 2.5F : 3.0F;
            float legX = boar ? 3.5F : rabbit ? 2.2F : 3.0F;
            float frontZ = boar ? -6.0F : rabbit ? -3.5F : -5.0F;
            float hindZ = boar ? 4.0F : rabbit ? 2.0F : 3.0F;
            addLeg(rootDef, "leg_right_front", -legX, legTop, frontZ,
                    legW, legLen);
            addLeg(rootDef, "leg_left_front", legX, legTop, frontZ,
                    legW, legLen);
            addLeg(rootDef, "leg_right_hind", -legX, legTop, hindZ,
                    legW, legLen);
            addLeg(rootDef, "leg_left_hind", legX, legTop, hindZ,
                    legW, legLen);

            this.root = LayerDefinition.create(mesh, 64, 64).bakeRoot();
            this.head = root.getChild("head");
            this.tail = root.getChild("tail");
            this.earRight = head.getChild("ear_right");
            this.earLeft = head.getChild("ear_left");
            this.legRightFront = root.getChild("leg_right_front");
            this.legLeftFront = root.getChild("leg_left_front");
            this.legRightHind = root.getChild("leg_right_hind");
            this.legLeftHind = root.getChild("leg_left_hind");
        }

        private static void addLeg(PartDefinition rootDef, String name,
                                   float x, float y, float z,
                                   float w, float len) {
            rootDef.addOrReplaceChild(name, CubeListBuilder.create()
                    .texOffs(48, 24).addBox(-w / 2.0F, 0.0F, -w / 2.0F,
                            w, len, w),
                    PartPose.offset(x, y, z));
        }

        @Override
        public void setupAnim(MammalMobEntity entity, float limbSwing,
                              float limbSwingAmount, float ageInTicks,
                              float netHeadYaw, float headPitch) {
            float swing = Mth.cos(limbSwing * 0.6662F)
                    * 1.4F * limbSwingAmount;
            float attack = entity.getAttackTicks() > 0
                    ? Mth.sin((MammalMobEntity.ATTACK_TICKS
                            - entity.getAttackTicks())
                            / (float) MammalMobEntity.ATTACK_TICKS
                            * Mth.PI)
                    : 0.0F;
            legRightFront.xRot = swing;
            legLeftHind.xRot = swing;
            legLeftFront.xRot = -swing;
            legRightHind.xRot = -swing;
            head.xRot = headPitch * Mth.DEG_TO_RAD + attack * 0.5F;
            head.yRot = netHeadYaw * Mth.DEG_TO_RAD;
            earRight.xRot = -0.1F + Mth.sin(ageInTicks * 0.1F) * 0.05F;
            earLeft.xRot = earRight.xRot;
            tail.yRot = Mth.sin(ageInTicks * 0.15F) * 0.3F;
            tail.xRot = entity.kind().template()
                    == MammalMobEntity.Template.WOLF ? -0.4F : 0.2F;
        }

        @Override
        public void renderToBuffer(PoseStack pose, VertexConsumer buffer,
                                   int packedLight, int packedOverlay,
                                   float red, float green, float blue,
                                   float alpha) {
            root.render(pose, buffer, packedLight, packedOverlay,
                    red, green, blue, alpha);
        }
    }
}
