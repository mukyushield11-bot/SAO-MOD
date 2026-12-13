package com.example.saomod.mixin;

import com.mojang.datafixers.util.Pair;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.Climate;
import net.minecraft.world.level.biome.OverworldBiomeBuilder;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.function.Consumer;

/**
 * 妖精バイオーム (saomod:fairy_forest) をオーバーワールドの
 * マルチノイズ・バイオーム配置に追加する (fix159)。
 * 温暖で湿潤な内陸の「変わり種 (weirdness 正)」側に置くので、
 * ジャングルや花の森の近くの気候帯に時々現れる。
 */
@Mixin(OverworldBiomeBuilder.class)
public class OverworldBiomeBuilderMixin {
    private static final ResourceKey<Biome> FAIRY_FOREST =
            ResourceKey.create(Registries.BIOME, new ResourceLocation("saomod", "fairy_forest"));

    @Inject(method = "addBiomes", at = @At("TAIL"))
    private void saomod$addFairyForest(Consumer<Pair<Climate.ParameterPoint, ResourceKey<Biome>>> consumer,
                                       CallbackInfo ci) {
        consumer.accept(Pair.of(Climate.parameters(
                Climate.Parameter.span(0.2F, 0.55F),        // temperature 温暖
                Climate.Parameter.span(0.3F, 1.0F),         // humidity 湿潤
                Climate.Parameter.span(0.03F, 0.3F),        // continentalness 内陸寄り
                Climate.Parameter.span(-0.375F, 0.05F),     // erosion 低め (平坦〜丘)
                Climate.Parameter.point(0.0F),              // depth 地表
                Climate.Parameter.span(0.26666668F, 0.93333334F), // weirdness 変わり種側
                0.0F), FAIRY_FOREST));
    }
}
