package com.example.saomod;

import com.example.saomod.entity.ThrownWeaponEntity;
import com.example.saomod.item.BlueRoseSwordItem;
import com.example.saomod.equipment.EquipmentData;
import com.example.saomod.item.GunItem;
import com.example.saomod.item.RedRoseSwordItem;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraftforge.event.entity.living.LivingDropsEvent;
import net.minecraftforge.event.entity.living.LivingHurtEvent;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.server.ServerStoppedEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid = SaoMod.MOD_ID)
public class ModEvents {

    // fix131: 加工レシピは専用UI (menu/LisbethAnvilMenu) へ移行。
    // バニラ金床UIでの加工・インベントリ所持ハンマー判定は廃止。

    /** fix22: ステイシアの窓の保管アイテムは死亡後も保持する
     *  (persistent data is not copied to the respawned player by
     *  default, so copy the tag explicitly -- one copy, no dupe). */
    @SubscribeEvent
    public static void onPlayerClone(PlayerEvent.Clone event) {
        var original = event.getOriginal().getPersistentData();
        // fix158: fairy race survives death; fix165: wings + level too.
        for (String key : new String[] {
                com.example.saomod.race.RaceManager.TAG,
                com.example.saomod.race.RaceManager.TAG_WINGS,
                com.example.saomod.race.RaceManager.TAG_WINGS_ON,
                com.example.saomod.race.RaceManager.TAG_WING_XP,
                com.example.saomod.race.RaceManager.TAG_WING_FLIGHT,
                com.example.saomod.aincrad.Aincrad.TAG_UNLOCKED,
                // fix221: boss-cleared floor awaiting gate activation.
                com.example.saomod.aincrad.Aincrad.TAG_CLEARED,
                // fix182: skill tree (learned / sets / unique progress).
                com.example.saomod.ability.SkillTree.TAG,
                // fix269: GGOカスタマイズ unlock survives death.
                com.example.saomod.ggo.GgoCustomize.TAG,
                // fix490: Col balance + history survive death.
                com.example.saomod.currency.ColManager.TAG,
                com.example.saomod.currency.ColManager
                        .HISTORY_TAG,
                // ALO magic system (MP / mastery / learned / spell slots) survives death.
                com.example.saomod.magic.AloMagicManager.TAG}) {
            if (original.contains(key)) {
                event.getEntity().getPersistentData().put(key,
                        original.get(key).copy());
            }
        }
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
        // fix487: weapon plus level, attack +1% per level
        // (+100 = x2.0). The weapon is the thrown stack for a
        // returning throwing weapon, otherwise the main hand
        // (melee / sword skills / light-blade spin dive). Guns
        // and 神器 read plus 0 in EquipmentData, armour/shield
        // plus values are invalidated, and GunItem suppresses
        // the multiplier for its own shots so a light blade in
        // the main hand never boosts the offhand pistol.
        float amount = event.getAmount();
        // Only direct weapon hits count: melee / sword skills
        // (direct entity = the player) and returning throwing
        // weapons (direct entity = the thrown stack). Arrows,
        // explosions and other player-attributed damage never
        // inherit the held weapon's plus level (Codex review).
        if (event.getSource().getEntity() instanceof Player attacker
                && !EquipmentData.isPlusSuppressed(
                        attacker.getUUID())
                && (event.getSource().getDirectEntity() == attacker
                        || event.getSource().getDirectEntity()
                                instanceof ThrownWeaponEntity)) {
            ItemStack weapon =
                    event.getSource().getDirectEntity()
                                    instanceof ThrownWeaponEntity thrown
                            ? thrown.getItemStack()
                            : attacker.getMainHandItem();
            amount *= EquipmentData.damageMultiplier(weapon);
        }
        event.setAmount(amount);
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

    /**
     * fix487: 強化結晶 drops (rates provisional). SAO monsters
     * killed by a player drop 1 at 10% (+2% per Looting level);
     * boss-class (max HP 500+) always drop 3-5. Dungeon chests
     * also carry them (Aincrad.fillDungeonChest).
     */
    @SubscribeEvent
    public static void onLivingDrops(LivingDropsEvent event) {
        if (event.getEntity().level().isClientSide
                || !(event.getSource().getEntity()
                        instanceof Player killer)) {
            return;
        }
        ResourceLocation id = ForgeRegistries.ENTITY_TYPES.getKey(
                event.getEntity().getType());
        if (id == null || !SaoMod.MOD_ID.equals(id.getNamespace())
                || event.getEntity().getType().getCategory()
                        != MobCategory.MONSTER) {
            return;
        }
        int count;
        if (event.getEntity().getMaxHealth() >= 500.0F) {
            count = 3 + event.getEntity().getRandom().nextInt(3);
        } else {
            int looting = EnchantmentHelper.getItemEnchantmentLevel(
                    Enchantments.MOB_LOOTING,
                    killer.getMainHandItem());
            float chance = 0.10F + 0.02F * looting;
            if (event.getEntity().getRandom().nextFloat() >= chance) {
                return;
            }
            count = 1;
        }
        event.getDrops().add(new ItemEntity(
                event.getEntity().level(),
                event.getEntity().getX(), event.getEntity().getY(),
                event.getEntity().getZ(),
                new ItemStack(ModItems.ENHANCE_CRYSTAL.get(), count)));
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
