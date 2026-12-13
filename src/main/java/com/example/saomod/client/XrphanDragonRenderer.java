package com.example.saomod.client;

import com.example.saomod.entity.BossEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.EnderDragonRenderer;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.boss.enderdragon.EnderDragon;

/**
 * fix84: ゼーファン reset -- the user asked to scrap every custom look
 * (sprite cutout, blue rig dragon, face tweaks) and "bring out the
 * Minecraft Ender Dragon". So this renderer delegates to the vanilla
 * {@link EnderDragonRenderer} (vanilla model + vanilla dragon.png
 * texture, wing flap, neck/tail latency curve, hurt flash and death
 * dissolve included) fed with a client-only fake {@link EnderDragon}
 * that is never added to the world.
 *
 * Only the appearance changes: BossEntity keeps its HP, attack,
 * freezing-breath special, boss bar, drops and spawn rules. The fake
 * dragon is ticked once per boss tick (position synced first) so its
 * latency-position history -- which drives the vanilla neck/tail
 * curve and body pitch -- follows the boss's actual flight path.
 * It is silent, so no vanilla flap/growl sounds are added.
 *
 * Note: the vanilla dragon visual (wingspan ~24 blocks) is much
 * larger than the boss hitbox (5.5 x 6.5), same as the old rig was;
 * shouldRender inflates the culling box so the wings do not pop out
 * at the screen edge.
 */
public class XrphanDragonRenderer extends EntityRenderer<BossEntity> {

    private static final ResourceLocation DRAGON_TEXTURE =
            new ResourceLocation("minecraft", "textures/entity/enderdragon/dragon.png");

    private final EnderDragonRenderer dragonRenderer;
    /** Client-only fake dragon, never spawned; recreated per level. */
    private EnderDragon fake;
    private int lastTick = Integer.MIN_VALUE;

    public XrphanDragonRenderer(EntityRendererProvider.Context context) {
        super(context);
        this.dragonRenderer = new EnderDragonRenderer(context);
        // Vanilla EnderDragonRenderer shadow radius.
        this.shadowRadius = 3.0F;
    }

    @Override
    public ResourceLocation getTextureLocation(BossEntity entity) {
        return DRAGON_TEXTURE;
    }

    @Override
    public boolean shouldRender(BossEntity entity, Frustum frustum,
                                double camX, double camY, double camZ) {
        // Vanilla dragon visual far exceeds the boss hitbox; cull
        // against an inflated box so wings/tail stay visible, and
        // allow a longer view distance than the hitbox would give.
        if (entity.distanceToSqr(camX, camY, camZ) >= 256.0 * 256.0) {
            return false;
        }
        return frustum.isVisible(entity.getBoundingBox().inflate(16.0, 8.0, 16.0));
    }

    @Override
    public void render(BossEntity entity, float entityYaw, float partialTick,
                       PoseStack pose, MultiBufferSource buffers, int packedLight) {
        ClientLevel level = Minecraft.getInstance().level;
        if (level == null) {
            return;
        }
        if (fake == null || fake.level() != level) {
            fake = new EnderDragon(EntityType.ENDER_DRAGON, level);
            fake.setSilent(true);
            fake.setNoGravity(true);
            lastTick = Integer.MIN_VALUE;
        }
        // Advance the fake one tick per boss tick, at the boss position,
        // so flapTime and the latency history track the real flight.
        // A large tick gap (chunk reload / dimension change) just
        // resyncs instead of replaying hundreds of ticks.
        if (entity.tickCount != lastTick) {
            if (lastTick == Integer.MIN_VALUE
                    || entity.tickCount - lastTick > 20
                    || entity.tickCount < lastTick) {
                lastTick = entity.tickCount - 1;
            }
            while (lastTick < entity.tickCount) {
                fake.setPos(entity.getX(), entity.getY(), entity.getZ());
                fake.setYRot(entity.getYRot());
                fake.tickCount = lastTick;
                fake.tick();
                lastTick++;
            }
        }
        // Sync render-time state: interpolated position/yaw, hurt flash,
        // death dissolve, health fraction (model jaw/phase safety).
        fake.setPos(Mth.lerp(partialTick, entity.xo, entity.getX()),
                Mth.lerp(partialTick, entity.yo, entity.getY()),
                Mth.lerp(partialTick, entity.zo, entity.getZ()));
        fake.setYRot(entityYaw);
        fake.yRotO = entityYaw;
        fake.setXRot(entity.getXRot());
        fake.xRotO = entity.getXRot();
        fake.hurtTime = entity.hurtTime;
        fake.deathTime = entity.deathTime;
        fake.dragonDeathTime = entity.deathTime;
        float fraction = entity.getMaxHealth() > 0.0F
                ? entity.getHealth() / entity.getMaxHealth() : 1.0F;
        fake.setHealth(Math.max(1.0F, fake.getMaxHealth() * fraction));
        dragonRenderer.render(fake, entityYaw, partialTick, pose, buffers, packedLight);
    }
}
