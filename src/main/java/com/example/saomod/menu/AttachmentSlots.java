package com.example.saomod.menu;

import com.example.saomod.equipment.EquipmentData;
import com.example.saomod.item.GunAttachmentItem;
import java.util.function.Predicate;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

/**
 * fix171: equipment slot + five gun-attachment slots, shared by
 * ステイシアの窓 (StaciaMenu) and the 総督府 equipment workbench
 * (GgoWorkbenchMenu).
 *
 * <p>The attachment slots are a <em>view</em> of the gun's NBT, not
 * storage: putting an attachment in installs it (NBT written, the
 * slot stack is the installed item), taking it out uninstalls it
 * (NBT cleared, the stack in hand is the real item again). When the
 * equipment stack is swapped or removed, the slots are silently
 * cleared and repopulated from the new gun -- installed attachments
 * travel inside the gun, so clearing the view neither loses nor
 * duplicates them. Callers must therefore never clearContainer()
 * the attachment slots into the player's inventory; use
 * {@link #clearAttachmentView()} first (workbench) or just drop the
 * menu (Stacia, where the equipment itself is persisted).
 */
public class AttachmentSlots {

    public static final int EQUIPMENT = 0;
    public static final int FIRST_ATTACHMENT = 1;
    public static final int COUNT = 1 + GunAttachmentItem.Slot.values().length;

    private final SimpleContainer container = new SimpleContainer(COUNT);
    private final Predicate<ItemStack> equipmentPredicate;
    private final Runnable onEquipmentChanged;
    private boolean syncing;
    private ItemStack lastEquipment = ItemStack.EMPTY;

    public AttachmentSlots(Predicate<ItemStack> equipmentPredicate,
                           Runnable onEquipmentChanged) {
        this.equipmentPredicate = equipmentPredicate;
        this.onEquipmentChanged = onEquipmentChanged;
        container.addListener(c -> onChanged());
    }

    public SimpleContainer container() {
        return container;
    }

    public ItemStack equipment() {
        return container.getItem(EQUIPMENT);
    }

    /** Load the initial equipment (Stacia stored item) and populate
     *  the attachment view from it. */
    public void setInitialEquipment(ItemStack stack) {
        syncing = true;
        container.setItem(EQUIPMENT, stack);
        populateFromEquipment();
        syncing = false;
        lastEquipment = equipment();
    }

    public Slot equipmentSlot(int x, int y) {
        return new Slot(container, EQUIPMENT, x, y) {
            @Override
            public boolean mayPlace(ItemStack stack) {
                return equipmentPredicate.test(stack);
            }

            @Override
            public int getMaxStackSize() {
                return 1;
            }

            @Override
            public int getMaxStackSize(ItemStack stack) {
                return 1;
            }
        };
    }

    public Slot attachmentSlot(GunAttachmentItem.Slot slot, int x, int y) {
        return new Slot(container, FIRST_ATTACHMENT + slot.ordinal(), x, y) {
            @Override
            public boolean mayPlace(ItemStack stack) {
                // fix476: optic compatibility per gun class, and
                // Hécate II's fixed set takes nothing.
                return EquipmentData.canAttach(equipment(),
                                stack.getItem())
                        && stack.getItem() instanceof GunAttachmentItem a
                        && a.slot() == slot;
            }

            @Override
            public boolean mayPickup(
                    net.minecraft.world.entity.player.Player player) {
                // fix476: Hécate II's attachments are fixed and
                // cannot be taken out.
                return !EquipmentData.isHecateII(equipment());
            }

            @Override
            public int getMaxStackSize() {
                return 1;
            }

            @Override
            public int getMaxStackSize(ItemStack stack) {
                return 1;
            }
        };
    }

    /** Drop the attachment view stacks (they live in the gun's NBT).
     *  Call before returning the equipment to the player on close. */
    public void clearAttachmentView() {
        syncing = true;
        for (int i = FIRST_ATTACHMENT; i < COUNT; i++) {
            container.setItem(i, ItemStack.EMPTY);
        }
        syncing = false;
    }

    private void onChanged() {
        if (syncing) {
            return;
        }
        ItemStack equipment = equipment();
        if (equipment != lastEquipment) {
            // Equipment swapped / removed / inserted: the old gun keeps
            // its attachments in its own NBT; show the new gun's set.
            lastEquipment = equipment;
            syncing = true;
            populateFromEquipment();
            syncing = false;
            onEquipmentChanged.run();
            return;
        }
        // Attachment slot edited: write the view back into the gun.
        if (EquipmentData.isAttachableGun(equipment)) {
            for (GunAttachmentItem.Slot slot
                    : GunAttachmentItem.Slot.values()) {
                ItemStack stack = container.getItem(
                        FIRST_ATTACHMENT + slot.ordinal());
                EquipmentData.setAttachment(equipment, slot,
                        stack.isEmpty() ? null : stack.getItem());
            }
            onEquipmentChanged.run();
        }
    }

    private void populateFromEquipment() {
        ItemStack equipment = equipment();
        for (GunAttachmentItem.Slot slot : GunAttachmentItem.Slot.values()) {
            GunAttachmentItem attachment =
                    EquipmentData.attachment(equipment, slot);
            container.setItem(FIRST_ATTACHMENT + slot.ordinal(),
                    attachment == null ? ItemStack.EMPTY
                            : new ItemStack(attachment));
        }
    }
}
