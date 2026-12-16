package com.example.saomod.item;

import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Tier;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

/**
 * fix127: ハンマー (スミス/ブロンズ/アイアン/ソリンゲン). Not really a
 * weapon: attack power is low (2-3, set in ModSaopItems) and its main
 * job is smithing -- fix342: put the item + material on
 * Lisbeth's anvil (shown on top of it) and right-click the
 * anvil with the hammer in hand; 3 strikes of the forging
 * motion make the item, wearing the hammer by 1 durability.
 * The sword
 * skill is a heavy slam that needs a long, strong charge
 * ({@link #CHARGE_TICKS} = 2 s instead of the usual 0.6 s; gated in
 * AbilityManager.handleChargeRelease, effect in SaopSkills).
 */
public class HammerItem extends AbilitySwordItem {

    /** Right-click charge needed for the hammer slam (2 s). */
    public static final int CHARGE_TICKS = 40;

    /** fix373: 雷槌ミョルニル only -- hits call down lightning. */
    private final boolean thunder;

    public HammerItem(Tier tier, int attack, float speed, Properties properties) {
        this(tier, attack, speed, properties, false);
    }

    public HammerItem(Tier tier, int attack, float speed,
                      Properties properties, boolean thunder) {
        // damage (attack - 1) + tier 0 + base 1 = displayed attack.
        super(tier, attack - 1, speed, properties);
        this.thunder = thunder;
    }

    public boolean isThunder() {
        return thunder;
    }

    @Override
    public boolean isFoil(ItemStack stack) {
        return thunder || super.isFoil(stack);
    }

    /** fix373: ミョルニルで殴ると30%で相手に落雷（見た目＋追加
     *  ダメージ6＋鈍足）。落雷自体はvisualOnlyで地形・火災なし。 */
    @Override
    public boolean hurtEnemy(ItemStack stack, LivingEntity target,
                             LivingEntity attacker) {
        boolean result = super.hurtEnemy(stack, target, attacker);
        if (thunder && !target.level().isClientSide
                && attacker instanceof ServerPlayer player
                && target.isAlive()
                && player.getRandom().nextFloat() < 0.30F) {
            strikeLightning(player, target);
        }
        return result;
    }

    /** Shared by the on-hit proc and SaopSkills' thunder slam. */
    public static void strikeLightning(ServerPlayer player,
                                       LivingEntity target) {
        LightningBolt bolt = EntityType.LIGHTNING_BOLT.create(
                player.serverLevel());
        if (bolt != null) {
            bolt.moveTo(target.getX(), target.getY(), target.getZ());
            bolt.setVisualOnly(true);
            player.serverLevel().addFreshEntity(bolt);
        }
        player.serverLevel().sendParticles(ParticleTypes.ELECTRIC_SPARK,
                target.getX(), target.getY() + 1.0, target.getZ(),
                24, 0.4, 0.6, 0.4, 0.08);
        player.serverLevel().playSound(null, target.blockPosition(),
                SoundEvents.LIGHTNING_BOLT_THUNDER, SoundSource.PLAYERS,
                0.7F, 1.2F);
        target.hurt(player.damageSources().lightningBolt(), 6.0F);
    }

    /** Charge feedback: gathering sparks while winding up, a clear
     *  signal when the full 2 s charge is ready to release. */
    @Override
    public void onUseTick(Level level, LivingEntity entity, ItemStack stack,
                          int remainingTicks) {
        if (level.isClientSide || !(entity instanceof ServerPlayer player)) {
            return;
        }
        int usedTicks = CHARGE_USE_DURATION - remainingTicks;
        if (usedTicks == CHARGE_TICKS) {
            player.serverLevel().playSound(null, player.blockPosition(),
                    SoundEvents.ANVIL_USE, SoundSource.PLAYERS, 0.8F, 1.4F);
            player.serverLevel().sendParticles(ParticleTypes.CRIT,
                    player.getX(), player.getY() + 1.6, player.getZ(),
                    20, 0.4, 0.4, 0.4, 0.05);
        } else if (usedTicks > 0 && usedTicks < CHARGE_TICKS
                && usedTicks % 10 == 0) {
            player.serverLevel().sendParticles(ParticleTypes.CRIT,
                    player.getX(), player.getY() + 1.4, player.getZ(),
                    4, 0.3, 0.3, 0.3, 0.02);
        }
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level,
                                List<Component> tooltip, TooltipFlag flag) {
        super.appendHoverText(stack, level, tooltip, flag);
        tooltip.add(Component.literal("鍛冶道具。アインクラッドの鍛冶台でのSAO武器クラフトに必要")
                .withStyle(ChatFormatting.GOLD));
        tooltip.add(Component.literal(
                "（金床にアイテムと素材を置き、ハンマーで右クリック。3回叩くと作成・耐久-1）")
                .withStyle(ChatFormatting.DARK_GRAY));
        tooltip.add(Component.literal(
                "ソードスキル「鍛冶撃」: 2秒強く溜めて叩く重撃")
                .withStyle(ChatFormatting.DARK_PURPLE));
        if (thunder) {
            tooltip.add(Component.literal(
                    "雷槌: 殴ると30%で落雷（追加ダメージ6）。鍛冶撃は雷を纏い威力上昇")
                    .withStyle(ChatFormatting.YELLOW));
        }
    }
}
