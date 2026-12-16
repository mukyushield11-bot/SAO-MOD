package com.example.saomod.block;

import com.example.saomod.ModBlockEntities;
import com.example.saomod.shop.ShopManager;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;

/**
 * fix492: player shop flag (吊り型・店旗). Hangs on a wall
 * bracket or from a ceiling; the cloth itself is drawn by
 * ShopFlagRenderer (sway + coin emblem + shop-name plate) and
 * has no collision. The flag owns a rectangular shop range
 * (extents west/east/north/south/up/down from the flag, total
 * width/depth at most 100, height at most 32) that the owner
 * sets with sliders while a translucent range box is shown;
 * confirming hides the box. Priced displays (fix491) inside
 * the range that belong to the flag owner are the shop stock:
 * other players buy them by right-clicking, and NPC customers
 * visit in the daytime (see shop.ShopManager). One player may
 * place many flags (a shopping street); nearby open shops
 * raise each other's footfall.
 */
public class ShopFlagBlockEntity extends BlockEntity {

    public static final int MAX_WIDTH = 100;
    public static final int MAX_HEIGHT = 32;

    @Nullable
    private UUID owner;
    private String ownerName = "";
    private String shopName = "お店";
    /** DyeColor id 0..15. */
    private int color = 14; // red
    private int west = 8;
    private int east = 8;
    private int north = 8;
    private int south = 8;
    private int up = 4;
    private int down = 4;
    private boolean confirmed;
    private boolean open;
    /** Col owed to the owner from sales while they were offline. */
    private long pendingCol;
    /** NPC sales bookkeeping (per in-game day). */
    private long npcDay = -1L;
    private int npcSoldToday;
    /** Game time of the next NPC customer visit attempt. */
    private long nextCustomerTick;

    // Transient edit session (not saved): while the owner edits
    // the range the shop is closed; cancelling restores this.
    @Nullable
    private transient UUID editingBy;
    private transient boolean openBeforeEdit;
    private transient int[] extentsBeforeEdit;
    private transient String nameBeforeEdit;

    public ShopFlagBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.SHOP_FLAG.get(), pos, state);
    }

    @Override
    public void onLoad() {
        super.onLoad();
        ShopManager.register(this);
    }

    @Override
    public void setRemoved() {
        ShopManager.unregister(this);
        super.setRemoved();
    }

    @Nullable
    public UUID owner() {
        return owner;
    }

    public String ownerName() {
        return ownerName;
    }

    public void setOwner(UUID owner, String ownerName) {
        this.owner = owner;
        this.ownerName = ownerName == null ? "" : ownerName;
        if (shopName == null || shopName.isBlank()
                || shopName.equals("お店")) {
            shopName = this.ownerName + "の店";
        }
        sync();
    }

    public String shopName() {
        return shopName;
    }

    public void setShopName(String name) {
        shopName = name == null || name.isBlank()
                ? "お店" : name.substring(0,
                        Math.min(24, name.length()));
        sync();
    }

    public int color() {
        return color;
    }

    public void setColor(int color) {
        this.color = Math.max(0, Math.min(15, color));
        sync();
    }

    /** west, east, north, south, up, down. */
    public int[] extents() {
        return new int[] {west, east, north, south, up, down};
    }

    public void setExtents(int[] e) {
        west = clamp(e[0], 0, MAX_WIDTH - 1);
        east = clamp(e[1], 0, MAX_WIDTH - 1 - west);
        north = clamp(e[2], 0, MAX_WIDTH - 1);
        south = clamp(e[3], 0, MAX_WIDTH - 1 - north);
        up = clamp(e[4], 0, MAX_HEIGHT - 1);
        down = clamp(e[5], 0, MAX_HEIGHT - 1 - up);
        sync();
    }

    private static int clamp(int v, int lo, int hi) {
        return Math.max(lo, Math.min(hi, v));
    }

    public boolean confirmed() {
        return confirmed;
    }

    public void setConfirmed(boolean confirmed) {
        this.confirmed = confirmed;
        sync();
    }

    public boolean open() {
        return open && confirmed && editingBy == null;
    }

    public boolean openFlag() {
        return open;
    }

    public void setOpen(boolean open) {
        this.open = open;
        sync();
    }

    public BlockPos minPos() {
        return worldPosition.offset(-west, -down, -north);
    }

    public BlockPos maxPos() {
        return worldPosition.offset(east, up, south);
    }

    public boolean contains(BlockPos pos) {
        return pos.getX() >= worldPosition.getX() - west
                && pos.getX() <= worldPosition.getX() + east
                && pos.getZ() >= worldPosition.getZ() - north
                && pos.getZ() <= worldPosition.getZ() + south
                && pos.getY() >= worldPosition.getY() - down
                && pos.getY() <= worldPosition.getY() + up;
    }

    public long pendingCol() {
        return pendingCol;
    }

    public void addPendingCol(long amount) {
        pendingCol = Math.max(0L, pendingCol + amount);
        sync();
    }

    public void clearPendingCol() {
        pendingCol = 0L;
        sync();
    }

    public long npcDay() {
        return npcDay;
    }

    public int npcSoldToday() {
        return npcSoldToday;
    }

    public void recordNpcSale(long day) {
        if (day != npcDay) {
            npcDay = day;
            npcSoldToday = 0;
        }
        npcSoldToday++;
        sync();
    }

    public void resetNpcDay(long day) {
        if (day != npcDay) {
            npcDay = day;
            npcSoldToday = 0;
            sync();
        }
    }

    public long nextCustomerTick() {
        return nextCustomerTick;
    }

    public void setNextCustomerTick(long tick) {
        nextCustomerTick = tick;
        setChanged();
    }

    // ---------------------------------------------------- edit session

    @Nullable
    public UUID editingBy() {
        return editingBy;
    }

    public void beginEdit(UUID player) {
        if (player.equals(editingBy)) {
            return; // keep the original cancel snapshot
        }
        editingBy = player;
        openBeforeEdit = open;
        extentsBeforeEdit = extents();
        nameBeforeEdit = shopName;
        sync();
    }

    public void endEdit(boolean keep) {
        if (!keep && extentsBeforeEdit != null) {
            setExtents(extentsBeforeEdit);
            shopName = nameBeforeEdit;
            open = openBeforeEdit;
        }
        editingBy = null;
        extentsBeforeEdit = null;
        sync();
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
        return new AABB(worldPosition).inflate(2.0, 2.0, 2.0);
    }

    @Override
    protected void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag);
        if (owner != null) {
            tag.putUUID("owner", owner);
        }
        tag.putString("ownerName", ownerName);
        tag.putString("shopName", shopName);
        tag.putInt("color", color);
        tag.putIntArray("extents", extents());
        tag.putBoolean("confirmed", confirmed);
        tag.putBoolean("open", open);
        tag.putLong("pendingCol", pendingCol);
        tag.putLong("npcDay", npcDay);
        tag.putInt("npcSoldToday", npcSoldToday);
        tag.putLong("nextCustomerTick", nextCustomerTick);
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        owner = tag.hasUUID("owner") ? tag.getUUID("owner") : null;
        ownerName = tag.getString("ownerName");
        shopName = tag.getString("shopName");
        if (shopName.isBlank()) {
            shopName = "お店";
        }
        color = Math.max(0, Math.min(15, tag.getInt("color")));
        int[] e = tag.getIntArray("extents");
        if (e.length == 6) {
            west = e[0];
            east = e[1];
            north = e[2];
            south = e[3];
            up = e[4];
            down = e[5];
        }
        confirmed = tag.getBoolean("confirmed");
        open = tag.getBoolean("open");
        pendingCol = Math.max(0L, tag.getLong("pendingCol"));
        npcDay = tag.getLong("npcDay");
        npcSoldToday = tag.getInt("npcSoldToday");
        nextCustomerTick = tag.getLong("nextCustomerTick");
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
