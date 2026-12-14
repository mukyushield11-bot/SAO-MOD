package com.example.saomod.client;

import com.example.saomod.item.GunItem;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.client.extensions.common.IClientItemExtensions;

/**
 * fix99: third-person gun ADS pose -- right hand on the grip, left
 * hand supporting the handguard, both arms raised toward the aim
 * direction (reference screenshot: gun held on the right side, left
 * arm reaching across to support it).
 *
 * <p>Registered from {@code GunItem.initializeClient}, so this class
 * is only ever loaded on the client. The custom {@link
 * HumanoidModel.ArmPose} is two-handed: while the gun is being used
 * (right-click hold = ADS) vanilla only calls poseRightArm (or
 * poseLeftArm for left-handed players), so the transformer sets
 * BOTH arms and the support arm is not overwritten afterwards.
 * GunItem returns {@code UseAnim.NONE} while ADS so PlayerRenderer
 * falls through to this extension instead of the bow pose.
 */
public final class GunAdsPose implements IClientItemExtensions {

    /** Two-handed ADS pose; the transformer poses both arms. */
    public static final HumanoidModel.ArmPose GUN_ADS =
            HumanoidModel.ArmPose.create("SAOMOD_GUN_ADS", true,
                    GunAdsPose::applyAdsPose);

    private static void applyAdsPose(HumanoidModel<?> model,
                                     LivingEntity entity,
                                     HumanoidArm arm) {
        // Grip arm = the hand holding the gun, support arm = the other.
        HumanoidArm mainArm = entity instanceof Player player
                ? player.getMainArm() : HumanoidArm.RIGHT;
        ModelPart grip = mainArm == HumanoidArm.RIGHT
                ? model.rightArm : model.leftArm;
        ModelPart support = mainArm == HumanoidArm.RIGHT
                ? model.leftArm : model.rightArm;
        float side = mainArm == HumanoidArm.RIGHT ? 1.0F : -1.0F;
        float headX = model.head.xRot;
        float headY = model.head.yRot;
        // Angles follow vanilla animateCrossbowHold, the proven
        // two-handed alignment where both hands meet the held item:
        // grip hand raised to shoulder height and angled inward,
        // support hand reaching across to the handguard. Following
        // the aim pitch via head.xRot.
        //
        // fix475: ADS gun sat at head height, away from the body
        // (screenshot image-1bc1921e.png). Lower it toward
        // cheek/shoulder height and pull it toward the body centre:
        // SR / anti-materiel plan B (moderate), every other gun
        // plan C (stronger), per the approved preview. LMG is
        // implemented in Arc Strike -- leave its angles exactly as
        // they were. Reload (pose reused off ADS) also keeps the
        // old angles; only a real ADS use state is offset. The
        // support arm follows the grip arm's shift so both hands
        // stay on the gun.
        float lower = 0.0F;   // +xRot: arms (and gun) come down
        float centre = 0.0F;  // grip yRot inward, support follows
        ItemStack held = entity.getMainHandItem();
        if (!(held.getItem() instanceof GunItem)) {
            held = entity.getOffhandItem();
        }
        if (entity.isUsingItem() && entity.getUseItem() == held
                && held.getItem() instanceof GunItem gun) {
            switch (gun.gunClass()) {
                case SNIPER, ANTIMATERIEL -> {
                    lower = 0.18F;
                    centre = 0.18F;
                }
                case LMG, LIGHTBLADE -> {
                    // Arc Strike owns LMG; light blades never ADS.
                }
                default -> {
                    lower = 0.30F;
                    centre = 0.32F;
                }
            }
        }
        grip.xRot = -1.37F + lower + headX;
        grip.yRot = headY - (0.30F + centre) * side;
        grip.zRot = 0.0F;
        support.xRot = -1.50F + lower * 0.9F + headX;
        support.yRot = headY + (0.60F - centre) * side;
        support.zRot = 0.0F;
        // fix256: cocking in third person (local player only; the
        // cycle is client-side, so other players' cocking is not
        // synced). The support arm pulls down/back toward the
        // receiver and returns, the grip arm dips slightly.
        if (entity == Minecraft.getInstance().player) {
            float cock = ClientSetup.cockPullThirdPerson();
            if (cock > 0.01F) {
                // fix304: larger, matching the first-person cycle.
                support.xRot += 0.85F * cock;
                support.yRot -= side * 0.45F * cock;
                grip.xRot += 0.25F * cock;
                grip.zRot = side * 0.18F * cock;
            }
            // fix306: reload motion in third person -- support
            // arm pulls back (bolt/pump/rack) or drops (magazine
            // swap shows as pull), grip arm drops for the lever
            // swing, both arms cant with the gun.
            float[] reload = ClientSetup.reloadThirdPerson();
            if (reload[0] > 0.01F || reload[1] > 0.01F
                    || Math.abs(reload[2]) > 0.01F) {
                support.xRot += 0.80F * reload[0];
                support.yRot -= side * 0.40F * reload[0];
                support.zRot = side * 0.30F * reload[2];
                grip.xRot += 0.65F * reload[1]
                        + 0.15F * Math.abs(reload[2]);
                grip.zRot = side * 0.35F * reload[2];
            }
        }
    }

    @Override
    public HumanoidModel.ArmPose getArmPose(LivingEntity entity,
                                            InteractionHand hand,
                                            ItemStack stack) {
        if (stack.getItem() instanceof GunItem gun
                && gun.gunClass() != GunItem.GunClass.LIGHTBLADE
                && ((entity.isUsingItem()
                        && entity.getUsedItemHand() == hand
                        && entity.getUseItem() == stack
                        // fix385: 二丁拳銃はADS不可能 -- no
                        // two-handed ADS pose for dual pistols
                        // (the reload pose below still applies).
                        && !(entity instanceof Player player
                                && GunItem.isDualPistols(player)))
                    // fix306: keep the two-handed pose while the
                    // local player reloads, even off ADS, so the
                    // action motion reads in third person.
                    || (entity == Minecraft.getInstance().player
                        && hand == InteractionHand.MAIN_HAND
                        && ClientSetup.isReloadingLocal()))) {
            return GUN_ADS;
        }
        return null; // default ITEM pose while not aiming
    }
}
