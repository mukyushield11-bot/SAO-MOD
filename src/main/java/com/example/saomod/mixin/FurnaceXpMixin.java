package com.example.saomod.mixin;

import com.example.saomod.ability.SkillTree;
import it.unimi.dsi.fastutil.objects.Object2IntOpenHashMap;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.item.crafting.AbstractCookingRecipe;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.AbstractFurnaceBlockEntity;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * fix227: 《精錬》かまど（溶鉱炉・燻製器含む）で焼いた物を
 * 取り出すときの経験値が、確率で2倍になる（精錬1=50%→5=100%）。
 * バニラの経験値オーブはそのまま出て、当たったときだけ同じ分の
 * 経験値を追加で渡す（合計2倍）。基礎経験値はバニラと同じ計算
 * （レシピ経験値×個数の合計、小数部は確率で切り上げ）で求める。
 */
@Mixin(AbstractFurnaceBlockEntity.class)
public class FurnaceXpMixin {

    // fix241: SRG name as alias so the shadow matches in the
    // production jar (official name only exists in dev).
    @Shadow(aliases = "f_58320_")
    private Object2IntOpenHashMap<ResourceLocation> recipesUsed;

    @Inject(method = "awardUsedRecipesAndPopExperience",
            at = @At("HEAD"))
    private void saomod$smeltXpDouble(ServerPlayer player,
                                      CallbackInfo ci) {
        if (SkillTree.smeltDoubleChance(player) <= 0) {
            return;
        }
        Level level = ((BlockEntity) (Object) this).getLevel();
        if (level == null) {
            return;
        }
        float total = 0.0F;
        for (var entry : recipesUsed.object2IntEntrySet()) {
            var recipe = level.getRecipeManager()
                    .byKey(entry.getKey());
            if (recipe.isPresent()
                    && recipe.get() instanceof AbstractCookingRecipe
                            cooking) {
                total += entry.getIntValue() * cooking.getExperience();
            }
        }
        int base = Mth.floor(total);
        float fraction = total - base;
        if (fraction > 0.0F
                && player.getRandom().nextFloat() < fraction) {
            base++;
        }
        SkillTree.applySmeltXpBonus(player, base);
    }
}
