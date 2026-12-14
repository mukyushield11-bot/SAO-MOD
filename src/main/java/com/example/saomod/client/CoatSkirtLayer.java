package com.example.saomod.client;

import com.example.saomod.ModArmorItems;
import com.example.saomod.SaoMod;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.registries.ForgeRegistries;

/**
 * fix333: coat skirt for the four long coats (ブラックワームコート /
 * コート・オブ・ミッドナイト / ノクターナルコート /
 * スノーウルフファーコート). The supplied pack includes a layer_2
 * texture for the part of the coat hanging over the legs, but
 * vanilla only draws layer_2 for the leggings slot, so this layer
 * draws the legs of the outer armor model with the coat's layer_2
 * texture while the coat is worn on the chest. It sits outside the
 * leggings model, so it covers whatever leggings are worn under it.
 */
public class CoatSkirtLayer
        extends RenderLayer<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> {

    private final HumanoidModel<AbstractClientPlayer> skirtModel;

    public CoatSkirtLayer(
            RenderLayerParent<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> parent,
            ModelPart outerArmorRoot) {
        super(parent);
        this.skirtModel = new HumanoidModel<>(outerArmorRoot);
    }

    @Override
    public void render(PoseStack pose, MultiBufferSource buffers, int packedLight,
                       AbstractClientPlayer player, float limbSwing,
                       float limbSwingAmount, float partialTick, float ageInTicks,
                       float netHeadYaw, float headPitch) {
        ItemStack chest = player.getItemBySlot(EquipmentSlot.CHEST);
        if (chest.isEmpty() || !ModArmorItems.hasCoatSkirt(chest.getItem())) {
            return;
        }
        ResourceLocation id = ForgeRegistries.ITEMS.getKey(chest.getItem());
        if (id == null) {
            return;
        }
        ResourceLocation texture = new ResourceLocation(SaoMod.MOD_ID,
                "textures/models/armor/" + id.getPath() + "_layer_2.png");
        // Follow the player model's pose, then keep only the legs.
        getParentModel().copyPropertiesTo(skirtModel);
        skirtModel.head.visible = false;
        skirtModel.hat.visible = false;
        skirtModel.body.visible = false;
        skirtModel.rightArm.visible = false;
        skirtModel.leftArm.visible = false;
        skirtModel.rightLeg.visible = true;
        skirtModel.leftLeg.visible = true;
        VertexConsumer consumer = buffers.getBuffer(
                RenderType.armorCutoutNoCull(texture));
        skirtModel.renderToBuffer(pose, consumer, packedLight,
                OverlayTexture.NO_OVERLAY, 1.0F, 1.0F, 1.0F, 1.0F);
    }
}
