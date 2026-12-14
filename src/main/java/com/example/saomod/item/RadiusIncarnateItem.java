package com.example.saomod.item;

import com.example.saomod.SaoMod;
import com.example.saomod.aincrad.Aincrad;
import com.example.saomod.entity.BossEntity;
import com.example.saomod.mobkit.KitMobs;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Tier;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import net.minecraftforge.event.entity.player.AttackEntityEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/**
 * fix416: 「An Incarnate of the Radius」(ユニークアイテム).
 * fix426: 大剣ではなく片手剣扱い (カテゴリSWORD).
 * fix429: ただしオフハンド・二刀流不可 (メインハンド専用.
 * 両手剣枠ではないので盾などオフハンド全体は無効にならない).
 * Same erase effect as the Object Eraser Tool, but usable in
 * survival -- and only against Aincrad boss monsters: the canonical
 * BossEntity roster (allied Sword Golem summons excluded) and the
 * catalog kit floor bosses, while inside Aincrad. Character/NPC
 * entities (Heathcliff, Yuuki, Oberon, Death Gun, ...) are never
 * valid targets, and neither are players, normal mobs or vanilla
 * bosses. Against anything else it is just a one-handed sword
 * (attack 12 placeholder, アバランシュ charge skill).
 */
@Mod.EventBusSubscriber(modid = SaoMod.MOD_ID)
public class RadiusIncarnateItem extends AbilitySwordItem {

    public RadiusIncarnateItem(Tier tier, Properties properties) {
        // Same numbers as fix414 (weapon damageBonus 12, speed -2.8).
        super(tier, 12, -2.8F, properties);
    }

    /** Aincrad boss monster only; characters/NPCs never qualify. */
    static boolean isAincradBossMonster(LivingEntity target) {
        if (!Aincrad.isAincrad(target.level())) {
            return false;
        }
        if (target instanceof BossEntity boss) {
            return !boss.isAlliedSummon();
        }
        return target instanceof KitMobs.Creature kit && kit.isFloorBoss();
    }

    @SubscribeEvent
    public static void onAttackEntity(AttackEntityEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)
                || !(player.getMainHandItem().getItem()
                        instanceof RadiusIncarnateItem)
                || !(event.getTarget() instanceof LivingEntity target)
                || target == player || !target.isAlive()
                || !isAincradBossMonster(target)) {
            return;
        }
        // No creative check: survival players erase Aincrad bosses
        // exactly like the Object Eraser Tool erases anything.
        event.setCanceled(true);
        ObjectEraserToolItem.eraseTarget(player, target);
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level,
                                List<Component> tooltip, TooltipFlag flag) {
        super.appendHoverText(stack, level, tooltip, flag);
        tooltip.add(Component.literal(
                "アインクラッドのボスモンスターを殴ると消し去る")
                .withStyle(ChatFormatting.AQUA));
        tooltip.add(Component.literal(
                "サバイバルでも有効。それ以外には通常の片手剣")
                .withStyle(ChatFormatting.DARK_GRAY));
    }
}
