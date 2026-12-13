package com.example.saomod.menu;

import com.example.saomod.ModMenus;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import com.example.saomod.equipment.EquipmentData;
import com.example.saomod.item.GunAttachmentItem;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

/**
 * fix22 ステイシアの窓: one inspection slot + the player inventory.
 * fix171: five gun-attachment slots under the detail panels --
 * attachments swap here as well as at the 総督府 workbench
 * (AttachmentSlots; the slots view the gun's NBT).
 *
 * <p>The slot holds a real item (max 1). The server copy is the single
 * source of truth: it is loaded from the player's persistent data when
 * the window opens and written back on <em>every</em> change (container
 * listener), not only on close, so logout / dimension change / death
 * cannot lose or duplicate it. {@code PlayerEvent.Clone} copies the tag
 * to the respawned player (see ModEvents), i.e. the item survives death
 * inside the window -- deliberate, SAO menu storage behaviour.
 * The carried (cursor) stack is left to vanilla
 * {@link AbstractContainerMenu#removed(Player)} handling.
 */
public class StaciaMenu extends AbstractContainerMenu {

    public static final String TAG = "saomod_stacia_item";

    /** Slot / inventory layout, shared with StaciaScreen. */
    public static final int SLOT_X = 52;
    public static final int SLOT_Y = 94;
    // fix171: attachment row under the right-hand detail panels.
    public static final int ATTACH_X = 186;
    public static final int ATTACH_Y = 152;
    public static final int ATTACH_DX = 36;
    public static final int INV_X = 109;
    public static final int INV_Y = 178;

    public static final int SLOT_EQUIPMENT = AttachmentSlots.EQUIPMENT;
    public static final int SLOT_FIRST_ATTACHMENT =
            AttachmentSlots.FIRST_ATTACHMENT;
    private static final int INV_START = AttachmentSlots.COUNT;

    private final AttachmentSlots attachments =
            new AttachmentSlots(stack -> true, this::save);
    private final ServerPlayer serverPlayer; // null on the client

    /** Client constructor (menu type factory). */
    public StaciaMenu(int windowId, Inventory inventory) {
        this(windowId, inventory, null);
    }

    /** Server constructor: loads the stored item from persistent data. */
    public StaciaMenu(int windowId, Inventory inventory, ServerPlayer player) {
        super(ModMenus.STACIA.get(), windowId);
        this.serverPlayer = player;
        if (player != null) {
            CompoundTag data = player.getPersistentData();
            if (data.contains(TAG)) {
                ItemStack stored = ItemStack.of(data.getCompound(TAG));
                if (stored.getCount() > 1) {
                    stored.setCount(1); // slot holds exactly one item
                }
                // Also populates the attachment view from the gun.
                attachments.setInitialEquipment(stored);
            }
            // Write back on every change, not only on close (Codex review:
            // a stale menu must never overwrite newer state, and logout /
            // dimension change must not depend on removed() running).
            // AttachmentSlots calls save() on equipment/attachment edits.
        }
        addSlot(attachments.equipmentSlot(SLOT_X, SLOT_Y));
        for (GunAttachmentItem.Slot slot : GunAttachmentItem.Slot.values()) {
            addSlot(attachments.attachmentSlot(slot,
                    ATTACH_X + slot.ordinal() * ATTACH_DX, ATTACH_Y));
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

    private void save() {
        if (serverPlayer == null) {
            return;
        }
        ItemStack stack = attachments.equipment();
        CompoundTag data = serverPlayer.getPersistentData();
        if (stack.isEmpty()) {
            data.remove(TAG);
        } else {
            data.put(TAG, stack.save(new CompoundTag()));
        }
    }

    /** The inspected item (client: synced slot contents). */
    public ItemStack staciaStack() {
        return attachments.equipment();
    }

    @Override
    public void removed(Player player) {
        // No save() here: the container listener already wrote every
        // change through, and a stale menu closing after a new one
        // opened must not overwrite newer state (Codex review).
        super.removed(player); // vanilla carried-stack return/drop
    }

    @Override
    public boolean stillValid(Player player) {
        return true; // menu window, no block to stay near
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
            // Inspection / attachment slot -> player inventory.
            // Taking an attachment out uninstalls it.
            if (!moveItemStackTo(stack, INV_START, slots.size(), true)) {
                return ItemStack.EMPTY;
            }
        } else if (stack.getItem() instanceof GunAttachmentItem attachment
                && EquipmentData.isAttachableGun(staciaStack())) {
            // Player inventory -> matching attachment slot (install).
            int target = SLOT_FIRST_ATTACHMENT + attachment.slot().ordinal();
            if (slots.get(target).hasItem()
                    || !moveItemStackTo(stack, target, target + 1, false)) {
                return ItemStack.EMPTY;
            }
        } else {
            // Player inventory -> inspection slot: exactly one item.
            // moveItemStackTo does not reliably respect a slot's max
            // stack size for empty slots, so split explicitly.
            if (slots.get(SLOT_EQUIPMENT).hasItem()) {
                return ItemStack.EMPTY;
            }
            slots.get(SLOT_EQUIPMENT).setByPlayer(stack.split(1));
        }
        if (stack.isEmpty()) {
            slot.setByPlayer(ItemStack.EMPTY);
        } else {
            slot.setChanged();
        }
        return copy;
    }

}
