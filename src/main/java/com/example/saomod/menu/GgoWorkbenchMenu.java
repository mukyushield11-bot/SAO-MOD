package com.example.saomod.menu;

import com.example.saomod.ModBlocks;
import com.example.saomod.ModMenus;
import com.example.saomod.equipment.EquipmentData;
import com.example.saomod.ggo.GunSkin;
import com.example.saomod.item.GunAttachmentItem;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

/**
 * fix171: 総督府 equipment workbench UI. One equipment slot + five
 * gun-attachment slots (AttachmentSlots, shared with ステイシアの窓)
 * + player inventory. Attachment swapping only -- fix296 removed
 * the enhance / repair buttons.
 */
public class GgoWorkbenchMenu extends AbstractContainerMenu {

    /** Slot layout, shared with GgoWorkbenchScreen. fix272:
     *  the user's sketch (image-9d6d58af.png) -- a dedicated
     *  gun window in the centre (the 3D gun lives there), the
     *  attachment slots around that window (optic above it,
     *  stock upper-left, magazine lower-left, muzzle right,
     *  underbarrel below it) and the inventory as one wide
     *  strip along the bottom. fix314: the equipment slot
     *  itself sits in its own panel to the LEFT of the
     *  inventory strip (user: 装備はインベントリの左に置く);
     *  the centre window is display-only (3D gun preview,
     *  drag to rotate it a full 360 degrees). */
    public static final int EQUIP_X = 42;
    public static final int EQUIP_Y = 206;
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

    private final AttachmentSlots attachments =
            new AttachmentSlots(stack -> true, () -> {
            });
    private final ContainerLevelAccess access;
    /** fix188: opened from the inventory G tab / ステイシアの窓 GGO
     *  icon instead of a placed workbench block. No block or range
     *  requirement. */
    private final boolean portable;
    /** fix317: opened for the sword-skill set tab while
     *  GGOカスタマイズ is still locked (シノン未開放): the
     *  equipment / attachment slots refuse every edit, only
     *  the skill-set panel works. */
    private final boolean attachmentsLocked;
    /** fix317: open straight onto the ソードスキル tab. */
    private final boolean openSkillTab;

    /** Client constructor (menu type factory, pos + portable flag
     *  sent by server). */
    public GgoWorkbenchMenu(int windowId, Inventory inventory,
                            FriendlyByteBuf data) {
        this(windowId, inventory, ContainerLevelAccess.create(
                inventory.player.level(), data.readBlockPos()),
                data.readBoolean(), data.readBoolean(),
                data.readBoolean());
    }

    /** Server constructor (placed workbench block). */
    public GgoWorkbenchMenu(int windowId, Inventory inventory,
                            ContainerLevelAccess access) {
        this(windowId, inventory, access, false, false, false);
    }

    /** Server constructor. */
    public GgoWorkbenchMenu(int windowId, Inventory inventory,
                            ContainerLevelAccess access, boolean portable,
                            boolean attachmentsLocked,
                            boolean openSkillTab) {
        super(ModMenus.GGO_WORKBENCH.get(), windowId);
        this.access = access;
        this.portable = portable;
        this.attachmentsLocked = attachmentsLocked;
        this.openSkillTab = openSkillTab;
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

    public boolean attachmentsLocked() {
        return attachmentsLocked;
    }

    public boolean openSkillTab() {
        return openSkillTab;
    }

    /** fix317: while locked, no click may touch the equipment
     *  / attachment slots (the skill-set tab is the only
     *  working part of the screen). */
    @Override
    public void clicked(int slotId, int button,
                        net.minecraft.world.inventory.ClickType clickType,
                        Player player) {
        if (attachmentsLocked && slotId >= 0 && slotId < INV_START) {
            return;
        }
        super.clicked(slotId, button, clickType, player);
    }

    /** fix355: skin swatch buttons (id = GunSkin ordinal) from
     *  the customize screen. Vanilla menu-button packet, so no
     *  protocol change. Server re-validates: GGOカスタマイズ
     *  unlocked, equipment slot holds a gun, valid skin. */
    @Override
    public boolean clickMenuButton(Player player, int id) {
        if (attachmentsLocked) {
            return false;
        }
        if (!GunSkin.apply(equipmentStack(), id)) {
            return false;
        }
        attachments.container().setChanged();
        slots.get(SLOT_EQUIPMENT).setChanged();
        broadcastChanges();
        return true;
    }

    @Override
    public boolean canDragTo(Slot slot) {
        return !attachmentsLocked || slot.index >= INV_START;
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
        if (attachmentsLocked) {
            return ItemStack.EMPTY;
        }
        Slot slot = slots.get(index);
        if (!slot.hasItem()) {
            return ItemStack.EMPTY;
        }
        ItemStack stack = slot.getItem();
        ItemStack copy = stack.copy();
        if (index < INV_START) {
            // fix476: Hécate II's fixed attachments cannot be
            // shift-clicked out either (the gun itself can).
            if (index >= SLOT_FIRST_ATTACHMENT
                    && EquipmentData.isHecateII(equipmentStack())) {
                return ItemStack.EMPTY;
            }
            // Equipment / attachment -> player inventory. Taking an
            // attachment out uninstalls it (AttachmentSlots writes
            // the gun NBT back on the change).
            if (!moveItemStackTo(stack, INV_START, slots.size(), true)) {
                return ItemStack.EMPTY;
            }
        } else if (stack.getItem() instanceof GunAttachmentItem attachment
                && EquipmentData.canAttach(equipmentStack(),
                        stack.getItem())) {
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
