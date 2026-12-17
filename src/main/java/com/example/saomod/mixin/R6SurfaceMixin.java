package com.example.saomod.mixin;

import com.example.saomod.aincrad.Aincrad;
import com.example.saomod.aincrad.R6Map;
import net.minecraft.server.level.WorldGenRegion;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.levelgen.FlatLevelSource;
import net.minecraft.world.level.levelgen.RandomState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(FlatLevelSource.class)
public abstract class R6SurfaceMixin {
    @Inject(method="buildSurface", at=@At("TAIL"), require=1)
    private void saomod$r6(WorldGenRegion region, StructureManager structures,
                           RandomState random, ChunkAccess chunk, CallbackInfo ci) {
        if (Aincrad.isAincrad(region.getLevel())) R6Map.generate(chunk);
    }
}
