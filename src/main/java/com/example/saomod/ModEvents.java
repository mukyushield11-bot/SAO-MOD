package com.example.saomod;

import com.example.saomod.item.BlueRoseSwordItem;
import com.example.saomod.item.GunItem;
import com.example.saomod.item.HammerItem;
import com.example.saomod.item.RedRoseSwordItem;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraftforge.event.AnvilUpdateEvent;
import net.minecraftforge.event.entity.living.LivingHurtEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.server.ServerStoppedEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid = SaoMod.MOD_ID)
public class ModEvents {

    private record Processing(Item a, Item b, Item result) {}

    private static List<Processing> processingRecipes() {
        return List.of(
                new Processing(ModItems.GIGAS_CEDAR_LOG.get(), Items.DARK_OAK_LOG,
                        ModItems.GIGAS_CEDAR_INGOT.get()),
                new Processing(ModItems.LARGE_MIRROR.get(), Items.DIAMOND,
                        ModItems.LARGE_MIRROR_INGOT.get()),
                new Processing(Items.IRON_INGOT, ModItems.BLACK_LILY.get(),
                        ModItems.BLACK_IRON_INGOT.get()),
                new Processing(ModItems.FRAGRANT_OLIVE_LOG.get(), Items.GOLD_INGOT,
                        ModItems.FRAGRANT_OLIVE_SWORD.get()),
                new Processing(ModItems.LAMBENT_LIGHT.get(), ModItems.SA_CORE.get(),
                        ModItems.RADIANT_LIGHT.get()),
                new Processing(ModItems.HECATE_II.get(), ModItems.SA_CORE.get(),
                        ModItems.ANNIHILATE_RAY.get()),
                new Processing(ModItems.SWEEP_SABER.get(), ModItems.SA_CORE.get(),
                        ModItems.VERDURAS_ANIMA.get()));
    }

    /** Dedicated processing only works at Lisbeth's anvil (player must be near one). */
    private static boolean nearLisbethAnvil(Player player) {
        Level level = player.level();
        BlockPos center = player.blockPosition();
        for (BlockPos pos : BlockPos.betweenClosed(center.offset(-4, -3, -4), center.offset(4, 3, 4))) {
            if (level.getBlockState(pos).is(ModBlocks.LISBETH_ANVIL.get())) {
                return true;
            }
        }
        return false;
    }

    /** fix127: ハンマーは鍛冶道具。加工にはインベントリ (手持ち含む)
     *  にハンマーが必要で、消費はされない。 */
    private static boolean hasHammer(Player player) {
        var inventory = player.getInventory();
        for (ItemStack stack : inventory.items) {
            if (stack.getItem() instanceof HammerItem) {
                return true;
            }
        }
        for (ItemStack stack : inventory.offhand) {
            if (stack.getItem() instanceof HammerItem) {
                return true;
            }
        }
        return false;
    }

    @SubscribeEvent
    public static void onAnvilUpdate(AnvilUpdateEvent event) {
        ItemStack left = event.getLeft();
        ItemStack right = event.getRight();
        if (left.isEmpty() || right.isEmpty()) {
            return;
        }
        for (Processing recipe : processingRecipes()) {
            boolean match = (left.is(recipe.a()) && right.is(recipe.b()))
                    || (left.is(recipe.b()) && right.is(recipe.a()));
            if (match) {
                if (!nearLisbethAnvil(event.getPlayer())) {
                    return;
                }
                // fix127: processing is hammer work -- a hammer must be
                // carried (not consumed). Creative is exempt, like the
                // no-cooldown rule.
                Player player = event.getPlayer();
                if (player != null && !player.isCreative()
                        && !hasHammer(player)) {
                    player.displayClientMessage(Component.literal(
                            "加工にはハンマーが必要（インベントリに持つ）"),
                            true);
                    return;
                }
                event.setOutput(new ItemStack(recipe.result()));
                event.setCost(1);
                event.setMaterialCost(1);
                return;
            }
        }
    }

    /** fix22: ステイシアの窓の保管アイテムは死亡後も保持する
     *  (persistent data is not copied to the respawned player by
     *  default, so copy the tag explicitly -- one copy, no dupe). */
    @SubscribeEvent
    public static void onPlayerClone(PlayerEvent.Clone event) {
        var original = event.getOriginal().getPersistentData();
        if (original.contains(com.example.saomod.menu.StaciaMenu.TAG)) {
            event.getEntity().getPersistentData().put(
                    com.example.saomod.menu.StaciaMenu.TAG,
                    original.getCompound(
                            com.example.saomod.menu.StaciaMenu.TAG).copy());
        }
    }

    /** fix12: per-player gun state must not leak across worlds/sessions. */
    @SubscribeEvent
    public static void onPlayerLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        GunItem.clearPlayer(event.getEntity().getUUID());
    }

    @SubscribeEvent
    public static void onServerStopped(ServerStoppedEvent event) {
        GunItem.clearAll();
    }

    /**
     * Blue Rose -> Red Rose transformation.
     * Counter = damage dealt while holding it + damage taken while holding it
     * (HP consumption counts through damage taken, so it is not double-counted).
     */
    @SubscribeEvent
    public static void onLivingHurt(LivingHurtEvent event) {
        if (event.getEntity().level().isClientSide) {
            return;
        }
        float amount = event.getAmount();
        if (amount <= 0) {
            return;
        }
        // Damage dealt by a player holding the Blue Rose Sword.
        if (event.getSource().getEntity() instanceof Player attacker) {
            addCounter(attacker, amount);
        }
        // Damage taken by a player holding the Blue Rose Sword.
        if (event.getEntity() instanceof Player victim) {
            addCounter(victim, amount);
        }
    }

    private static void addCounter(Player player, float amount) {
        ItemStack stack = player.getMainHandItem();
        if (!stack.is(ModItems.BLUE_ROSE_SWORD.get())) {
            return;
        }
        float counter = BlueRoseSwordItem.getCounter(stack) + amount;
        if (counter >= BlueRoseSwordItem.THRESHOLD) {
            ItemStack red = new ItemStack(ModItems.RED_ROSE_SWORD.get());
            if (stack.hasTag()) {
                red.setTag(stack.getTag().copy());
            }
            BlueRoseSwordItem.setCounter(red, 0.0F);
            red.getOrCreateTag().putLong(RedRoseSwordItem.TAG_REVERT_TIME,
                    player.level().getGameTime() + RedRoseSwordItem.DURATION_TICKS);
            red.setDamageValue(stack.getDamageValue());
            player.setItemInHand(InteractionHand.MAIN_HAND, red);
        } else {
            BlueRoseSwordItem.setCounter(stack, counter);
        }
    }
}
