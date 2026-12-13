package com.example.saomod.mixin;

import com.example.saomod.item.DishItem;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ResultSlot;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * fix226: 料理の解放判定。料理スキル（満腹／肉食など）のランクが
 * 足りない料理は、クラフト結果スロットから取り出せない（素材は
 * 消費されない）。判定はサーバー側だけ行い、クライアント側の
 * 予測は従来通り通す（取り出そうとするとサーバーが差し戻し、
 * 理由がアクションバーに出る）。結果スロット以外には影響しない。
 */
@Mixin(Slot.class)
public class SlotMixin {

    @Inject(method = "mayPickup", at = @At("HEAD"), cancellable = true)
    private void saomod$dishUnlock(Player player,
                                   CallbackInfoReturnable<Boolean> cir) {
        if (!((Object) this instanceof ResultSlot)
                || !(player instanceof ServerPlayer serverPlayer)) {
            return;
        }
        ItemStack result = ((Slot) (Object) this).getItem();
        if (result.getItem() instanceof DishItem dish
                && !dish.canCraft(player)) {
            dish.denyMessage(serverPlayer);
            cir.setReturnValue(false);
        }
    }
}
