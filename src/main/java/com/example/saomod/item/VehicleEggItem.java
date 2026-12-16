package com.example.saomod.item;

import com.example.saomod.entity.VehicleEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.registries.RegistryObject;

/**
 * fix496: spawn egg for the GGO rental vehicles. Forge spawn
 * eggs only accept Mob types and vehicles are plain entities,
 * so this places the vehicle directly (test / creative use;
 * in game they are rented at the Glocken terminal).
 */
public class VehicleEggItem extends Item {

    private final RegistryObject<EntityType<VehicleEntity>> type;

    public VehicleEggItem(
            RegistryObject<EntityType<VehicleEntity>> type,
            Properties properties) {
        super(properties);
        this.type = type;
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        if (!(context.getLevel() instanceof ServerLevel level)) {
            return InteractionResult.SUCCESS;
        }
        BlockPos pos = context.getClickedPos();
        Direction face = context.getClickedFace();
        Vec3 spawn = Vec3.atBottomCenterOf(
                face == Direction.UP ? pos.above() : pos.relative(face));
        VehicleEntity vehicle = type.get().create(level);
        if (vehicle == null) {
            return InteractionResult.FAIL;
        }
        Player player = context.getPlayer();
        vehicle.moveTo(spawn.x, spawn.y, spawn.z,
                player != null ? player.getYRot() : 0.0F, 0.0F);
        if (!level.addFreshEntity(vehicle)) {
            return InteractionResult.FAIL;
        }
        ItemStack stack = context.getItemInHand();
        if (player == null || !player.isCreative()) {
            stack.shrink(1);
        }
        return InteractionResult.CONSUME;
    }
}
