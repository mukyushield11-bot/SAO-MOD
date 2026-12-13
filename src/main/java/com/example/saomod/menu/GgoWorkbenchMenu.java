package com.example.saomod.menu;

import com.example.saomod.ModBlocks;
import com.example.saomod.ModItems;
import com.example.saomod.ModMenus;
import com.example.saomod.equipment.EquipmentData;
import com.example.saomod.item.GunAttachmentItem;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

/**
 * fix171: 総督府 equipment workbench UI. One equipment slot + five
 * gun-attachment slots (AttachmentSlots, shared with ステイシアの窓)
 * + player inventory. Buttons: enhance (+1 level, credits) and
 * repair (full, credits). Attachment swapping is free here and in
 * ステイシアの窓; enhancement/repair only at this facility.
 * All costs are placeholders; creative is free.
 */
public class GgoWorkbenchMenu extends AbstractContainerMenu {

    /** Slot layout, shared with GgoWorkbenchScreen. fix272:
     *  the user's sketch (image-9d6d58af.png) -- a dedicated
     *  gun window in the centre (the 3D gun lives there), the
     *  attachment slots around that window (optic above it,
     *  stock upper-left, magazine lower-left, muzzle right,
     *  underbarrel below it) and the inventory as one wide
     *  strip along the bottom. */
    public static final int EQUIP_X = 182;
    public static final int EQUIP_Y = 88;
    /** Per GunAttachmentItem.Slot ordinal: optic, muzzle,
     *  underbarrel, magazine, stock. */
    public static final int[][] ATTACH_POS = {
            {182, 26}, {316, 88}, {238, 146}, {48, 108}, {48, 62}};
    public static final int INV_X = 109;
    public static final int INV_Y = 178;

    public static final int SLOT_EQUIPMENT = AttachmentSlots.EQUIPMENT;
    public static final int SLOT_FIRST_ATTACHMENT =
            AttachmentSlots.FIRST_ATTACHMENT;
    private static final int INV_START = AttachmentSlots.COUNT;

    public static final int BUTTON_ENHANCE = 0;
    public static final int BUTTON_REPAIR = 1;

    private final AttachmentSlots attachments =
            new AttachmentSlots(stack -> true, () -> {
            });
    private final ContainerLevelAccess access;
    /** fix188: opened from the inventory G tab / ステイシアの窓 GGO
     *  icon instead of a placed workbench block. No block or range
     *  requirement; enhance / repair still cost credits. */
    private final boolean portable;

    /** Client constructor (menu type factory, pos + portable flag
     *  sent by server). */
    public GgoWorkbenchMenu(int windowId, Inventory inventory,
                            FriendlyByteBuf data) {
        this(windowId, inventory, ContainerLevelAccess.create(
                inventory.player.level(), data.readBlockPos()),
                data.readBoolean());
    }

    /** Server constructor (placed workbench block). */
    public GgoWorkbenchMenu(int windowId, Inventory inventory,
                            ContainerLevelAccess access) {
        this(windowId, inventory, access, false);
    }

    /** Server constructor. */
    public GgoWorkbenchMenu(int windowId, Inventory inventory,
                            ContainerLevelAccess access, boolean portable) {
        super(ModMenus.GGO_WORKBENCH.get(), windowId);
        this.access = access;
        this.portable = portable;
        addSlot(attachments.equipmentSlot(EQUIP_X, EQUIP_Y));
        for (GunAttachmentItem.Slot slot : GunAttachmentItem.Slot.values()) {
            int[] pos = ATTACH_POS[slot.ordinal()];
            addSlot(attachments.attachmentSlot(slot, pos[0], pos[1]));
        }
        for (int row = 0; row < 3; row++) {
            for (int col = 0; col < 9; col++) {
                addSlot(new Slot(inventory, col + row * 9 + 9,
                        INV_X + col * 18, INV_Y + row * 18));
            }
        }
        for (int col = 0; col < 9; col++) {
            addSlot(new Slot(inventory, col,
                    INV_X + col * 18, INV_Y + 58));
        }
    }

    public ItemStack equipmentStack() {
        return attachments.equipment();
    }

    @Override
    public boolean clickMenuButton(Player player, int id) {
        if (player.level().isClientSide || !stillValid(player)) {
            return false;
        }
        ItemStack stack = equipmentStack();
        if (id == BUTTON_ENHANCE) {
            if (!EquipmentData.canEnhance(stack)) {
                message(player, "強化できる装備を置いてね");
                return true;
            }
            int cost = EquipmentData.enhanceCost(stack);
            if (cost < 0) {
                message(player, "すでに最大強化 +"
                        + EquipmentData.MAX_ENHANCE);
                return true;
            }
            if (!payCredits(player, cost)) {
                message(player, "クレジットが足りない（必要: " + cost + "）");
                return true;
            }
            int level = EquipmentData.enhanceLevel(stack) + 1;
            EquipmentData.setEnhanceLevel(stack, level);
            access.execute((level2, pos) -> level2.playSound(null, pos,
                    SoundEvents.ANVIL_USE, SoundSource.BLOCKS, 0.8F, 1.3F));
            message(player, stack.getHoverName().getString()
                    + " を +" + level + " に強化した");
            broadcastChanges();
            return true;
        }
        if (id == BUTTON_REPAIR) {
            int cost = EquipmentData.repairCost(stack);
            if (cost < 0) {
                message(player, "修理の必要がない");
                return true;
            }
            if (!payCredits(player, cost)) {
                message(player, "クレジットが足りない（必要: " + cost + "）");
                return true;
            }
            stack.setDamageValue(0);
            access.execute((level, pos) -> level.playSound(null, pos,
                    SoundEvents.ANVIL_USE, SoundSource.BLOCKS, 0.8F, 1.1F));
            message(player, stack.getHoverName().getString()
                    + " を修理した");
            broadcastChanges();
            return true;
        }
        return false;
    }

    private static void message(Player player, String text) {
        player.displayClientMessage(Component.literal(text), true);
    }

    /** Take credits from the player inventory (creative: free). */
    private static boolean payCredits(Player player, int cost) {
        if (player.isCreative()) {
            return true;
        }
        int held = 0;
        for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
            ItemStack s = player.getInventory().getItem(i);
            if (s.is(ModItems.CREDIT.get())) {
                held += s.getCount();
            }
        }
        if (held < cost) {
            return false;
        }
        int remaining = cost;
        for (int i = 0; i < player.getInventory().getContainerSize()
                && remaining > 0; i++) {
            ItemStack s = player.getInventory().getItem(i);
            if (s.is(ModItems.CREDIT.get())) {
                int take = Math.min(remaining, s.getCount());
                s.shrink(take);
                remaining -= take;
            }
        }
        return true;
    }

    @Override
    public void removed(Player player) {
        super.removed(player); // vanilla carried-stack return/drop
        // Equipment goes back to the player; the attachment view is
        // dropped silently (installed attachments live in the gun).
        attachments.clearAttachmentView();
        clearContainer(player, attachments.container());
    }

    @Override
    public boolean stillValid(Player player) {
        if (portable) {
            return player.isAlive();
        }
        return access.evaluate((level, pos) ->
                level.getBlockState(pos).is(ModBlocks.GGO_WORKBENCH.get())
                        && player.distanceToSqr(pos.getX() + 0.5,
                                pos.getY() + 0.5, pos.getZ() + 0.5) <= 64.0,
                true);
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        Slot slot = slots.get(index);
        if (!slot.hasItem()) {
            return ItemStack.EMPTY;
        }
        ItemStack stack = slot.getItem();
        ItemStack copy = stack.copy();
        if (index < INV_START) {
            // Equipment / attachment -> player inventory. Taking an
            // attachment out uninstalls it (AttachmentSlots writes
            // the gun NBT back on the change).
            if (!moveItemStackTo(stack, INV_START, slots.size(), true)) {
                return ItemStack.EMPTY;
            }
        } else if (stack.getItem() instanceof GunAttachmentItem attachment
                && EquipmentData.isAttachableGun(equipmentStack())) {
            int target = SLOT_FIRST_ATTACHMENT + attachment.slot().ordinal();
            if (slots.get(target).hasItem()
                    || !moveItemStackTo(stack, target, target + 1, false)) {
                return ItemStack.EMPTY;
            }
        } else {
            if (slots.get(SLOT_EQUIPMENT).hasItem()
                    || !moveItemStackTo(stack, SLOT_EQUIPMENT,
                            SLOT_EQUIPMENT + 1, false)) {
                return ItemStack.EMPTY;
            }
        }
        if (stack.isEmpty()) {
            slot.setByPlayer(ItemStack.EMPTY);
        } else {
            slot.setChanged();
        }
        return copy;
    }
}
