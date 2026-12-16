package com.example.saomod.underworld;

import com.example.saomod.SaoMod;
import com.example.saomod.entity.SaoCharacterEntity;
import com.example.saomod.network.ModNetwork;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.npc.Villager;
import net.minecraftforge.event.entity.living.LivingAttackEvent;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.network.PacketDistributor;

/** fix512: UW death = forced return to the medicuboid (no
 *  real death); attacking a resident/NPC is a Taboo Index
 *  violation -- the white face records it (no pursuit). */
@Mod.EventBusSubscriber(modid = SaoMod.MOD_ID)
public final class UwEvents {
    private UwEvents() {}

    @SubscribeEvent
    public static void onDeath(LivingDeathEvent event) {
        if (event.getEntity() instanceof ServerPlayer player
                && UwDimension.isUw(player.level())) {
            event.setCanceled(true);
            player.setHealth(player.getMaxHealth());
            player.getFoodData().setFoodLevel(20);
            UwManager.exit(player, true);
        }
    }

    @SubscribeEvent
    public static void onAttack(LivingAttackEvent event) {
        if (event.getSource().getEntity() instanceof ServerPlayer player
                && UwDimension.isUw(player.level())
                && (event.getEntity() instanceof Villager
                        || event.getEntity() instanceof SaoCharacterEntity)) {
            event.setCanceled(true);
            UwStorage storage = UwStorage.get(player.server);
            CompoundTag t = storage.of(player.getUUID());
            int count = t.getInt("taboo") + 1;
            t.putInt("taboo", count);
            storage.touch();
            ModNetwork.CHANNEL.send(
                    PacketDistributor.PLAYER.with(() -> player),
                    new ModNetwork.OpenTabooPacket(count));
        }
    }
}
