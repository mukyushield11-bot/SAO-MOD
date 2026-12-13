package com.example.saomod.item;

import com.example.saomod.SaoMod;
import com.example.saomod.ability.SkillTree;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/**
 * fix226: 料理。料理カテゴリの通常スキルを上げるほど作れる料理の
 * 種類が増える。各料理スキル（満腹／回復／保存／栄養／甘味／調味／
 * 携帯／毒味／肉食／魚食）のランク1とランク3で1品ずつ解放され、
 * ランク5では1回のクラフトで2個できる。基本の2品は誰でも作れる。
 *
 * <p>解放判定はクラフト結果スロット側（SlotMixin）でサーバーが
 * 行うので、ランクが足りない料理は結果を取り出せず、素材も
 * 消費されない。食べること自体は誰でもできる（もらった料理も
 * 食べられる）。クリエイティブは判定なし（テスト用）。
 */
@Mod.EventBusSubscriber(modid = SaoMod.MOD_ID)
public class DishItem extends Item {

    /** 解放に必要な料理スキル。null は誰でも作れる基本料理。 */
    @Nullable
    public final SkillTree.NormalSkill skill;
    /** 解放に必要なランク（1 or 3）。基本料理は0。 */
    public final int requiredRank;
    /** 0=なし、1=毒・空腹・吐き気を消す、2=悪効果を全部消す。 */
    private final int clearMode;

    public DishItem(Properties properties,
                    @Nullable SkillTree.NormalSkill skill,
                    int requiredRank, int clearMode) {
        super(properties);
        this.skill = skill;
        this.requiredRank = requiredRank;
        this.clearMode = clearMode;
    }

    /** このプレイヤーがこの料理を作れるか（サーバー判定用）。 */
    public boolean canCraft(Player player) {
        if (skill == null || player.isCreative()) {
            return true;
        }
        return SkillTree.normalSkillRank(player, skill) >= requiredRank;
    }

    private static final Map<UUID, Long> LAST_DENY_MESSAGE =
            new HashMap<>();

    /** 作れないときに理由をアクションバーへ（連打で荒れないよう間引く）。 */
    public void denyMessage(ServerPlayer player) {
        long now = player.level().getGameTime();
        Long last = LAST_DENY_MESSAGE.get(player.getUUID());
        if (last != null && now - last < 40) {
            return;
        }
        LAST_DENY_MESSAGE.put(player.getUUID(), now);
        player.displayClientMessage(Component.literal(
                "《" + skill.displayName(requiredRank)
                        + "》になると作れるようになる"), true);
    }

    @Override
    public void appendHoverText(ItemStack stack,
                                @Nullable Level level,
                                List<Component> tooltip,
                                TooltipFlag flag) {
        if (skill == null) {
            tooltip.add(Component.literal("誰でも作れる基本料理")
                    .withStyle(ChatFormatting.GRAY));
        } else {
            tooltip.add(Component.literal(
                    "《" + skill.displayName(requiredRank)
                            + "》で作れるようになる"
                            + "（" + skill.displayName(5)
                            + "で2個作れる）")
                    .withStyle(ChatFormatting.GRAY));
        }
        if (clearMode == 1) {
            tooltip.add(Component.literal("食べると毒・空腹・吐き気が消える")
                    .withStyle(ChatFormatting.DARK_GREEN));
        } else if (clearMode == 2) {
            tooltip.add(Component.literal("食べると悪効果が全部消える")
                    .withStyle(ChatFormatting.DARK_GREEN));
        }
    }

    @Override
    public ItemStack finishUsingItem(ItemStack stack, Level level,
                                     LivingEntity entity) {
        ItemStack result = super.finishUsingItem(stack, level, entity);
        if (!level.isClientSide && clearMode > 0) {
            if (clearMode == 1) {
                entity.removeEffect(MobEffects.POISON);
                entity.removeEffect(MobEffects.HUNGER);
                entity.removeEffect(MobEffects.CONFUSION);
            } else {
                for (MobEffectInstance instance
                        : List.copyOf(entity.getActiveEffects())) {
                    MobEffect effect = instance.getEffect();
                    if (effect.getCategory()
                            == MobEffectCategory.HARMFUL) {
                        entity.removeEffect(effect);
                    }
                }
            }
        }
        return result;
    }

    /** ランク5の料理スキルでは1回のクラフトで2個できる。 */
    @SubscribeEvent
    public static void onCrafted(PlayerEvent.ItemCraftedEvent event) {
        Player player = event.getEntity();
        if (player.level().isClientSide || player.isCreative()) {
            return;
        }
        ItemStack crafted = event.getCrafting();
        if (crafted.getItem() instanceof DishItem dish
                && dish.skill != null
                && SkillTree.normalSkillRank(player, dish.skill)
                        >= SkillTree.NormalSkill.MAX_RANK) {
            ItemStack extra = new ItemStack(dish, crafted.getCount());
            if (!player.getInventory().add(extra)) {
                player.drop(extra, false);
            }
        }
    }
}
