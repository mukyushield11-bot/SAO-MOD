package com.example.saomod.aincrad;

import java.util.ArrayList;
import java.util.BitSet;
import java.util.List;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;

/**
 * fix223: which Aincrad floors have already been generated.
 *
 * <p>The map is built on the first teleport to a floor only.
 * Once a floor is recorded here, later teleports never rebuild
 * (reload) it again -- not even when a newer MOD version changes
 * the generation marker block under the transfer gate, which
 * used to trigger a one-time rebuild (and overwrite player
 * builds) on the next visit. The record lives in the Aincrad
 * dimension's data storage, so it survives restarts.
 *
 * <p>It also remembers the most recently visited floors whose
 * transfer-gate chunks are kept force-loaded (see
 * {@link Aincrad#ensureFloor}), so flying back to a floor you
 * just came from does not reload its chunks from disk either.
 * Only a few floors are kept loaded; older ones are released.
 */
public class AincradFloorData extends SavedData {
    private static final String DATA_NAME = "saomod_aincrad_floors";

    /** How many recently visited floors stay force-loaded. */
    static final int KEPT_LOADED_FLOORS = 3;

    /** Bit (floor - 1) set = that floor has been generated. */
    private final BitSet generated = new BitSet(100);
    /** fix307: floors already converted to the peripheral-gate
     *  layout (no centre plaza / one arrival gate on floors 2+),
     *  so the one-time retrofit never repeats. */
    private final BitSet peripheralLayout = new BitSet(100);
    /** Recently visited floors, oldest first (gate chunks forced). */
    private final List<Integer> recent = new ArrayList<>();

    public static AincradFloorData get(ServerLevel level) {
        return level.getDataStorage().computeIfAbsent(
                AincradFloorData::load, AincradFloorData::new, DATA_NAME);
    }

    public boolean isGenerated(int floor) {
        return floor >= 1 && floor <= 100 && generated.get(floor - 1);
    }

    public void markGenerated(int floor) {
        if (floor >= 1 && floor <= 100 && !generated.get(floor - 1)) {
            generated.set(floor - 1);
            setDirty();
        }
    }

    /** fix307: has this floor had the peripheral-gate retrofit? */
    public boolean hasPeripheralLayout(int floor) {
        return floor >= 1 && floor <= 100
                && peripheralLayout.get(floor - 1);
    }

    public void markPeripheralLayout(int floor) {
        if (floor >= 1 && floor <= 100
                && !peripheralLayout.get(floor - 1)) {
            peripheralLayout.set(floor - 1);
            setDirty();
        }
    }

    /**
     * Note a visit to {@code floor}: it becomes the most recent
     * kept-loaded floor. Returns the floors that fell out of the
     * kept-loaded set and should have their chunks released.
     */
    public List<Integer> touchRecent(int floor) {
        recent.remove(Integer.valueOf(floor));
        recent.add(floor);
        List<Integer> evicted = new ArrayList<>();
        while (recent.size() > KEPT_LOADED_FLOORS) {
            evicted.add(recent.remove(0));
        }
        setDirty();
        return evicted;
    }

    // ------------------------------------------------------------ NBT

    private static AincradFloorData load(CompoundTag tag) {
        AincradFloorData data = new AincradFloorData();
        data.generated.or(BitSet.valueOf(tag.getLongArray("generated")));
        data.peripheralLayout.or(
                BitSet.valueOf(tag.getLongArray("peripheral_layout")));
        for (int floor : tag.getIntArray("recent")) {
            if (floor >= 1 && floor <= 100
                    && !data.recent.contains(floor)) {
                data.recent.add(floor);
            }
        }
        return data;
    }

    @Override
    public CompoundTag save(CompoundTag tag) {
        tag.putLongArray("generated", generated.toLongArray());
        tag.putLongArray("peripheral_layout",
                peripheralLayout.toLongArray());
        tag.putIntArray("recent",
                recent.stream().mapToInt(Integer::intValue).toArray());
        return tag;
    }
}
