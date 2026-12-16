package com.example.saomod.underworld;

import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.BowItem;
import net.minecraft.world.item.CrossbowItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.TieredItem;
import net.minecraft.world.item.TridentItem;
import net.minecraft.world.level.Level;

/** fix512: Underworld entry/exit rules (user-confirmed).
 *  Other-dimension items cannot be brought in: on entry the
 *  whole inventory auto-deposits into medicuboid storage and
 *  only UW-local belongings are carried. On exit the reverse.
 *  UW items leave only via the cathedral-top system console,
 *  transferred to the last-used medicuboid (delivered on exit).
 *  At the final battle only weapons return from storage. */
public final class UwManager {
    private UwManager() {}

    public static boolean enter(ServerPlayer player, BlockPos medicuboidPos) {
        ServerLevel uw = UwDimension.level(player.server);
        if (uw == null) {
            player.sendSystemMessage(Component.literal(
                    "\u00a7cアンダーワールドが見つからない"));
            return false;
        }
        UwStorage storage = UwStorage.get(player.server);
        CompoundTag t = storage.of(player.getUUID());
        if (t.getBoolean("inUw")) {
            player.sendSystemMessage(Component.literal(
                    "\u00a7cすでにアンダーワールドにいる"));
            return false;
        }
        t.putString("medicuboidDim",
                player.level().dimension().location().toString());
        t.putLong("medicuboidPos", medicuboidPos.asLong());
        // Deposit everything carried (equipment included).
        t.put("stored", player.getInventory().save(new ListTag()));
        player.getInventory().clearContent();
        // Restore UW-local belongings (starter clothes first time).
        ListTag uwInv = UwStorage.list(t, "uwInv");
        if (uwInv.isEmpty() && !t.getBoolean("visited")) {
            player.getInventory().armor.set(2,
                    new ItemStack(Items.LEATHER_CHESTPLATE));
            player.getInventory().add(new ItemStack(Items.BREAD, 3));
            player.getInventory().add(new ItemStack(Items.WOODEN_SWORD));
        } else {
            player.getInventory().load(uwInv);
        }
        t.putBoolean("visited", true);
        t.putBoolean("inUw", true);
        storage.touch();
        UwDimension.ensureCathedral(uw);
        BlockPos a = UwDimension.arrival();
        player.teleportTo(uw, a.getX() + 0.5, a.getY(), a.getZ() + 0.5,
                180.0F, 0.0F);
        player.sendSystemMessage(Component.literal(
                "\u00a7d《アンダーワールド》 持ち物はメディキュボイドに預けた"));
        return true;
    }

    /** Exit to the last-used medicuboid, restoring the deposit
     *  plus anything exported through the system console. */
    public static boolean exit(ServerPlayer player, boolean death) {
        UwStorage storage = UwStorage.get(player.server);
        CompoundTag t = storage.of(player.getUUID());
        if (!t.getBoolean("inUw")) return false;
        t.put("uwInv", player.getInventory().save(new ListTag()));
        player.getInventory().clearContent();
        player.getInventory().load(UwStorage.list(t, "stored"));
        t.remove("stored");
        t.putBoolean("inUw", false);
        t.putBoolean("finalBattle", false);
        // Console exports are delivered at the medicuboid.
        ListTag export = UwStorage.list(t, "export");
        for (int i = 0; i < export.size(); i++) {
            ItemStack stack = ItemStack.of(export.getCompound(i));
            if (!stack.isEmpty() && !player.getInventory().add(stack)) {
                player.drop(stack, false);
            }
        }
        t.remove("export");
        storage.touch();
        ResourceKey<Level> dim = ResourceKey.create(Registries.DIMENSION,
                new ResourceLocation(t.getString("medicuboidDim")));
        ServerLevel dest = player.server.getLevel(dim);
        if (dest == null) dest = player.server.overworld();
        BlockPos pos = BlockPos.of(t.getLong("medicuboidPos"));
        player.teleportTo(dest, pos.getX() + 0.5, pos.getY() + 1.0,
                pos.getZ() + 0.5, player.getYRot(), 0.0F);
        player.sendSystemMessage(Component.literal(death
                ? "\u00a7c天命が尽きた。メディキュボイドへ強制帰還"
                : "\u00a7b《ログアウト》 メディキュボイドへ帰還"));
        return true;
    }

    /** System console: export all carried UW items to the
     *  last-used medicuboid (delivered on exit). Selection UI
     *  is a later stage; for now everything carried is sent. */
    public static void consoleExport(ServerPlayer player) {
        UwStorage storage = UwStorage.get(player.server);
        CompoundTag t = storage.of(player.getUUID());
        ListTag export = UwStorage.list(t, "export");
        int count = 0;
        for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
            ItemStack stack = player.getInventory().getItem(i);
            if (!stack.isEmpty()) {
                export.add(stack.save(new CompoundTag()));
                player.getInventory().setItem(i, ItemStack.EMPTY);
                count++;
            }
        }
        t.put("export", export);
        storage.touch();
        player.sendSystemMessage(Component.literal(
                "\u00a7bシステム・コンソール: " + count
                + "種をメディキュボイドへ転送した"));
    }

    /** Final battle: only weapons return from the deposit. */
    public static void finalBattle(ServerPlayer player) {
        UwStorage storage = UwStorage.get(player.server);
        CompoundTag t = storage.of(player.getUUID());
        if (!t.getBoolean("inUw")) {
            player.sendSystemMessage(Component.literal(
                    "\u00a7cアンダーワールドでのみ有効"));
            return;
        }
        ListTag stored = UwStorage.list(t, "stored");
        ListTag keep = new ListTag();
        int returned = 0;
        for (int i = 0; i < stored.size(); i++) {
            CompoundTag entry = stored.getCompound(i);
            ItemStack stack = ItemStack.of(entry);
            if (isWeapon(stack) && player.getInventory().add(stack)) {
                returned++;
            } else {
                keep.add(entry);
            }
        }
        t.put("stored", keep);
        t.putBoolean("finalBattle", true);
        storage.touch();
        player.sendSystemMessage(Component.literal(
                "\u00a7d《最終決戦》 武器" + returned + "種が戻った"));
    }

    private static boolean isWeapon(ItemStack stack) {
        if (stack.isEmpty()) return false;
        var item = stack.getItem();
        if (item instanceof TieredItem || item instanceof BowItem
                || item instanceof CrossbowItem
                || item instanceof TridentItem) {
            return true;
        }
        String name = item.getClass().getSimpleName().toLowerCase();
        return name.contains("gun") || name.contains("sword")
                || name.contains("katana") || name.contains("rapier")
                || name.contains("lance") || name.contains("spear")
                || name.contains("scythe") || name.contains("dagger")
                || name.contains("light");
    }
}
