package com.example.saomod.equipment;

import com.example.saomod.ModArmorItems;
import com.example.saomod.SaoMod;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.food.FoodData;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.LivingDamageEvent;
import net.minecraftforge.event.entity.living.LivingHurtEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/**
 * fix482: 《デバッグ》イモータル装備のセット効果。ボスの攻撃
 * パターンを死なずに観察するためのデバッグ装備で、ユーザーが
 * プレビューのおすすめ案を全て確定した:
 *
 * <ul>
 *   <li>発動は4部位全部装備した時だけ。1個でも外すと即解除。</li>
 *   <li>防御力の数値盛りではなく最終ダメージを0にする方式
 *       （防御力は上限80%軽減で、固定・割合・貫通ダメージだと
 *       死ぬため）。ボス攻撃・落下・炎・溶岩・爆発・毒・
 *       ウィザーの継続ダメージまで全部0。</li>
 *   <li>奈落・/kill（無敵貫通）はそのまま死ぬ（脱出用）。</li>
 *   <li>状態異常は受ける（鈍足等も観察できる）。</li>
 *   <li>再生能力Vを常時付与し、満腹度＋隠し満腹度を常に
 *       満タンに維持する。</li>
 * </ul>
 *
 * <p>ダメージ0化は {@link LivingHurtEvent}（防具・盾ブロック後の
 * 実ダメージ）で量だけ0にする。イベント自体はキャンセルしない
 * ので、赤フラッシュ・吹き飛ばし・被弾音・状態異常の付与は
 * 通常通り起き、攻撃が当たったかどうかと吹き飛ばし量が観察
 * できる。優先度は最高にして、他の被ダメージ補正（強化・
 * スキル軽減・青薔薇カウンタ等）が0化前の量で動かないように
 * する。後段のハンドラが固定値を足し戻す経路（体術バフの
 * 素手ボーナス等）に備え、{@link LivingDamageEvent} の最終段
 * でも0にする二重ガード。判定は全てサーバー側。
 */
@Mod.EventBusSubscriber(modid = SaoMod.MOD_ID)
public final class DebugImmortalArmor {

    /** 再生能力V = amplifier 4。 */
    private static final int REGEN_AMPLIFIER = 4;
    /** 付与の長さ。残りが半分を切ったら付け直すので、外した後の
     *  残りは最大でも1秒（付け直し直後に外した場合）。 */
    private static final int REGEN_DURATION = 20;

    private DebugImmortalArmor() {
    }

    /** 4部位全部がイモータル装備か。 */
    public static boolean isFullSet(Player player) {
        return player.getItemBySlot(EquipmentSlot.HEAD)
                        .is(ModArmorItems.DEBUG_IMMORTAL_HELMET.get())
                && player.getItemBySlot(EquipmentSlot.CHEST)
                        .is(ModArmorItems.DEBUG_IMMORTAL_CHESTPLATE.get())
                && player.getItemBySlot(EquipmentSlot.LEGS)
                        .is(ModArmorItems.DEBUG_IMMORTAL_LEGGINGS.get())
                && player.getItemBySlot(EquipmentSlot.FEET)
                        .is(ModArmorItems.DEBUG_IMMORTAL_BOOTS.get());
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onLivingHurt(LivingHurtEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)
                || event.getAmount() <= 0.0F
                || event.getSource()
                        .is(DamageTypeTags.BYPASSES_INVULNERABILITY)
                || !isFullSet(player)) {
            return;
        }
        event.setAmount(0.0F);
    }

    /** 最終ガード: 後段で固定値が足し戻されてもHPは減らさない。 */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onLivingDamage(LivingDamageEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)
                || event.getAmount() <= 0.0F
                || event.getSource()
                        .is(DamageTypeTags.BYPASSES_INVULNERABILITY)
                || !isFullSet(player)) {
            return;
        }
        event.setAmount(0.0F);
    }

    @SubscribeEvent
    public static void onPlayerTick(TickEvent.PlayerTickEvent event) {
        if (event.phase != TickEvent.Phase.END
                || !(event.player instanceof ServerPlayer player)
                || !player.isAlive()
                || !isFullSet(player)) {
            return;
        }
        MobEffectInstance regen =
                player.getEffect(MobEffects.REGENERATION);
        if (regen == null
                || regen.getAmplifier() < REGEN_AMPLIFIER
                || (regen.getAmplifier() == REGEN_AMPLIFIER
                        && regen.getDuration() < REGEN_DURATION / 2)) {
            // ambient=true / パーティクルなし / アイコン表示あり。
            player.addEffect(new MobEffectInstance(
                    MobEffects.REGENERATION, REGEN_DURATION,
                    REGEN_AMPLIFIER, true, false, true));
        }
        FoodData food = player.getFoodData();
        if (food.getFoodLevel() < 20) {
            food.setFoodLevel(20);
        }
        if (food.getSaturationLevel() < 20.0F) {
            food.setSaturation(20.0F);
        }
        if (food.getExhaustionLevel() > 0.0F) {
            food.setExhaustion(0.0F);
        }
    }
}
