package com.example.saomod.block;

import com.example.saomod.ModBlockEntities;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.NonNullList;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;

/**
 * fix491: one display fixture (pedestal / rack / wall mount /
 * showcase). Holds 1-3 displayed stacks exactly as they were
 * handed over (+値 / 耐久 / 名前 / 銃スキン・アタッチメント・残弾 /
 * シルヴァリー形態 all live in the stack NBT, so nothing is
 * copied or normalised). Multi-block fixtures keep everything
 * on the anchor block; extension blocks only remember where
 * their anchor is.
 *
 * <p>Price / reserved are the shop hooks for リズベット武具店:
 * a priced slot shows its コル price on the nameplate, and a
 * reserved slot refuses insert/remove until the shop releases
 * it. Owner is the placer; only the owner (or creative) may
 * rearrange a display, so a shop fixture placed by generation
 * (no owner) is locked against players.
 */
public class WeaponDisplayBlockEntity extends BlockEntity {

    public static final int MAX_SLOTS = 3;

    private final NonNullList<ItemStack> items =
            NonNullList.withSize(MAX_SLOTS, ItemStack.EMPTY);
    private final long[] prices = new long[MAX_SLOTS];
    private final boolean[] reserved = new boolean[MAX_SLOTS];

    @Nullable
    private UUID owner;
    private boolean flipped;
    /** Extension blocks only: position of the anchor block. */
    @Nullable
    private BlockPos anchorPos;
    /** Transient guard while the whole fixture is being removed. */
    private boolean removing;

    public WeaponDisplayBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.WEAPON_DISPLAY.get(), pos, state);
    }

    public WeaponDisplayBlock.Kind kind() {
        return getBlockState().getBlock() instanceof WeaponDisplayBlock block
                ? block.kind() : WeaponDisplayBlock.Kind.PEDESTAL;
    }

    public boolean isExtension() {
        return kind() == WeaponDisplayBlock.Kind.EXTENSION;
    }

    @Nullable
    public BlockPos anchorPos() {
        return anchorPos;
    }

    public void setAnchorPos(@Nullable BlockPos anchorPos) {
        this.anchorPos = anchorPos;
        sync();
    }

    @Nullable
    public UUID owner() {
        return owner;
    }

    public void setOwner(@Nullable UUID owner) {
        this.owner = owner;
        sync();
    }

    public boolean flipped() {
        return flipped;
    }

    public void setFlipped(boolean flipped) {
        this.flipped = flipped;
        sync();
    }

    public boolean removing() {
        return removing;
    }

    public void setRemoving(boolean removing) {
        this.removing = removing;
    }

    public int slotCount() {
        return kind().slots;
    }

    public ItemStack getItem(int slot) {
        return slot >= 0 && slot < MAX_SLOTS
                ? items.get(slot) : ItemStack.EMPTY;
    }

    public void setItem(int slot, ItemStack stack) {
        if (slot < 0 || slot >= MAX_SLOTS) {
            return;
        }
        items.set(slot, stack == null ? ItemStack.EMPTY : stack);
        // A different stack is a different listing: price and
        // reservation never carry over a swap.
        prices[slot] = 0L;
        reserved[slot] = false;
        sync();
    }

    public long price(int slot) {
        return slot >= 0 && slot < MAX_SLOTS ? prices[slot] : 0L;
    }

    /** Shop hook: price shown on the nameplate (0 = not for sale). */
    public void setPrice(int slot, long price) {
        if (slot >= 0 && slot < MAX_SLOTS) {
            prices[slot] = Math.max(0L, price);
            sync();
        }
    }

    public boolean reserved(int slot) {
        return slot >= 0 && slot < MAX_SLOTS && reserved[slot];
    }

    /** Shop hook: lock a slot while a buyer is being served. */
    public void setReserved(int slot, boolean value) {
        if (slot >= 0 && slot < MAX_SLOTS) {
            reserved[slot] = value;
            sync();
        }
    }

    public boolean isEmpty() {
        for (ItemStack stack : items) {
            if (!stack.isEmpty()) {
                return false;
            }
        }
        return true;
    }

    /** First empty usable slot, or -1. */
    public int firstEmptySlot() {
        for (int slot = 0; slot < slotCount(); slot++) {
            if (items.get(slot).isEmpty() && !reserved[slot]) {
                return slot;
            }
        }
        return -1;
    }

    public void sync() {
        setChanged();
        if (level != null && !level.isClientSide) {
            level.sendBlockUpdated(worldPosition, getBlockState(),
                    getBlockState(), 3);
        }
    }

    @Override
    public AABB getRenderBoundingBox() {
        // Wide / tall fixtures draw past their anchor block.
        return new AABB(worldPosition).inflate(3.0, 3.0, 3.0);
    }

    @Override
    protected void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag);
        ListTag list = new ListTag();
        for (int slot = 0; slot < MAX_SLOTS; slot++) {
            if (!items.get(slot).isEmpty()) {
                CompoundTag entry = new CompoundTag();
                entry.putByte("slot", (byte) slot);
                items.get(slot).save(entry);
                if (prices[slot] > 0L) {
                    entry.putLong("price", prices[slot]);
                }
                if (reserved[slot]) {
                    entry.putBoolean("reserved", true);
                }
                list.add(entry);
            }
        }
        tag.put("items", list);
        // Slot metadata survives even on an empty slot (a shop
        // may reserve a slot before stocking it).
        tag.putLongArray("prices", prices.clone());
        int reservedBits = 0;
        for (int slot = 0; slot < MAX_SLOTS; slot++) {
            if (reserved[slot]) {
                reservedBits |= 1 << slot;
            }
        }
        tag.putInt("reservedBits", reservedBits);
        if (owner != null) {
            tag.putUUID("owner", owner);
        }
        tag.putBoolean("flipped", flipped);
        if (anchorPos != null) {
            tag.putLong("anchor", anchorPos.asLong());
        }
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        for (int slot = 0; slot < MAX_SLOTS; slot++) {
            items.set(slot, ItemStack.EMPTY);
            prices[slot] = 0L;
            reserved[slot] = false;
        }
        ListTag list = tag.getList("items", Tag.TAG_COMPOUND);
        for (int i = 0; i < list.size(); i++) {
            CompoundTag entry = list.getCompound(i);
            int slot = entry.getByte("slot");
            if (slot >= 0 && slot < MAX_SLOTS) {
                items.set(slot, ItemStack.of(entry));
                prices[slot] = Math.max(0L, entry.getLong("price"));
                reserved[slot] = entry.getBoolean("reserved");
            }
        }
        long[] savedPrices = tag.getLongArray("prices");
        for (int slot = 0; slot < Math.min(MAX_SLOTS,
                savedPrices.length); slot++) {
            prices[slot] = Math.max(0L, savedPrices[slot]);
        }
        int reservedBits = tag.getInt("reservedBits");
        for (int slot = 0; slot < MAX_SLOTS; slot++) {
            reserved[slot] = (reservedBits & (1 << slot)) != 0;
        }
        owner = tag.hasUUID("owner") ? tag.getUUID("owner") : null;
        flipped = tag.getBoolean("flipped");
        anchorPos = tag.contains("anchor")
                ? BlockPos.of(tag.getLong("anchor")) : null;
    }

    @Override
    public CompoundTag getUpdateTag() {
        CompoundTag tag = new CompoundTag();
        saveAdditional(tag);
        return tag;
    }

    @Nullable
    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }
}
