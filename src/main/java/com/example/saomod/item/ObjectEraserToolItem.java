package com.example.saomod.item;

import com.example.saomod.SaoMod;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.Tier;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.entity.player.AttackEntityEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/**
 * fix185: オブジェクト・イレイザー・ツール. Creative-only admin
 * sword (no recipe, no loot/trade source -- creative tab only).
 * While held the blade is permanently wreathed in flame particles.
 * A creative player's hit erases the target outright: the kill is
 * applied from AttackEntityEvent (before vanilla damage/invulnerability
 * checks), so it works on bosses, armored mobs and even other
 * creative players. In survival hands it is just a strong greatsword
 * (category GREATSWORD, アバランシュ charge skill included).
 */
@Mod.EventBusSubscriber(modid = SaoMod.MOD_ID)
public class ObjectEraserToolItem extends AbilitySwordItem {

    public ObjectEraserToolItem(Tier tier, Properties properties) {
        // damage 9 + tier 0 + base 1 = attack 10, greatsword speed.
        super(tier, 9, -2.8F, properties.rarity(Rarity.EPIC)
                .stacksTo(1).fireResistant());
    }

    @SubscribeEvent
    public static void onAttackEntity(AttackEntityEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)
                || !player.isCreative()
                || !(player.getMainHandItem().getItem()
                        instanceof ObjectEraserToolItem)
                || !(event.getTarget() instanceof LivingEntity target)
                || target == player || !target.isAlive()) {
            return;
        }
        event.setCanceled(true);
        eraseTarget(player, target);
    }

    /**
     * fix416: shared erase effect (also used by An Incarnate of the
     * Radius against Aincrad boss monsters in survival).
     */
    static void eraseTarget(ServerPlayer player, LivingEntity target) {
        DamageSource source = player.damageSources().playerAttack(player);
        target.invulnerableTime = 0;
        // Attribute the kill (drops/XP/advancements) to the wielder,
        // then erase: genericKill bypasses armor/invulnerability, and
        // the setHealth/die fallback covers anything that still
        // refuses to die (creative players, boss invuln phases).
        target.hurt(source, 1.0F);
        if (target.isAlive()) {
            target.invulnerableTime = 0;
            target.hurt(player.damageSources().genericKill(),
                    Float.MAX_VALUE);
        }
        if (target.isAlive()) {
            target.setHealth(0.0F);
            target.die(source);
        }
        ServerLevel level = player.serverLevel();
        Vec3 pos = target.position().add(0.0, target.getBbHeight() * 0.5, 0.0);
        level.sendParticles(ParticleTypes.FLAME, pos.x, pos.y, pos.z,
                40, 0.4, 0.6, 0.4, 0.08);
        level.sendParticles(ParticleTypes.LARGE_SMOKE, pos.x, pos.y, pos.z,
                16, 0.3, 0.5, 0.3, 0.03);
        level.playSound(null, pos.x, pos.y, pos.z,
                SoundEvents.FIRECHARGE_USE, SoundSource.PLAYERS, 1.0F, 0.7F);
    }

    /** Permanent flame wreath along the blade while held in a hand. */
    @Override
    public void inventoryTick(ItemStack stack, Level level, Entity entity,
                              int slot, boolean selected) {
        super.inventoryTick(stack, level, entity, slot, selected);
        if (!(level instanceof ServerLevel server)
                || !(entity instanceof Player player)
                || (player.getMainHandItem() != stack
                        && player.getOffhandItem() != stack)
                || (level.getGameTime() & 1L) != 0L) {
            return;
        }
        boolean mainHand = player.getMainHandItem() == stack;
        Vec3 look = player.getLookAngle();
        // Hand anchor beside the body, blade reaching up-forward.
        Vec3 side = new Vec3(-look.z, 0.0, look.x).normalize()
                .scale(mainHand ? -0.45 : 0.45);
        Vec3 grip = player.position().add(side)
                .add(0.0, player.getBbHeight() * 0.62, 0.0);
        Vec3 bladeDir = look.scale(0.55).add(0.0, 0.85, 0.0).normalize();
        for (int i = 0; i < 3; i++) {
            double t = 0.35 + level.random.nextDouble() * 1.35;
            Vec3 p = grip.add(bladeDir.scale(t));
            server.sendParticles(ParticleTypes.FLAME,
                    p.x, p.y, p.z, 1, 0.05, 0.05, 0.05, 0.01);
            if (i == 0) {
                server.sendParticles(ParticleTypes.SMALL_FLAME,
                        p.x, p.y, p.z, 1, 0.08, 0.08, 0.08, 0.005);
            }
        }
    }

    @Override
    public boolean hurtEnemy(ItemStack stack, LivingEntity target,
                             LivingEntity attacker) {
        return true; // indestructible tool: no durability loss
    }

    @Override
    public boolean mineBlock(ItemStack stack, Level level, BlockState state,
                             BlockPos pos, LivingEntity entity) {
        return true;
    }

    @Override
    public boolean isFoil(ItemStack stack) {
        return true;
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level,
                                List<Component> tooltip, TooltipFlag flag) {
        super.appendHoverText(stack, level, tooltip, flag);
        tooltip.add(Component.literal("クリエイティブ限定")
                .withStyle(ChatFormatting.RED));
        tooltip.add(Component.literal("刀身は常に炎を纏う。殴った対象を消し去る")
                .withStyle(ChatFormatting.DARK_GRAY));
    }
}
